package com.conreo.couchytv.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

private const val MIN_WIDTH = 1920
private const val MIN_HEIGHT = 1080
private const val MAX_ART_BYTES = 8 * 1024 * 1024
private const val MAX_DISK_BYTES = 64L * 1024 * 1024
private const val FRESH_MS = 60 * 60 * 1000L
private const val RETRY_LOW_MS = 5 * 60 * 1000L
private val tmdbPath = Regex("/t/p/(w[0-9]+|original)/([a-zA-Z0-9_-]+\\.(?:jpe?g|png|webp))")

/** A known CDN file can be resized without sending a title, ID, or credential to a metadata API. */
internal fun tmdbArtworkVariant(link: String, size: String): String? {
    val url = runCatching { URI(link) }.getOrNull() ?: return null
    if (url.scheme != "https" || !url.host.equals("image.tmdb.org", ignoreCase = true) ||
        url.userInfo != null || url.port !in listOf(-1, 443)
    ) return null
    val match = tmdbPath.matchEntire(url.rawPath.orEmpty()) ?: return null
    if (match.groupValues[1] == size || match.groupValues[1] == "original") return null
    val width = match.groupValues[1].removePrefix("w").toIntOrNull() ?: return null
    val target = size.removePrefix("w").toIntOrNull()
    if (target != null && width >= target) return null
    return "https://image.tmdb.org/t/p/$size/${match.groupValues[2]}"
}

private data class Artwork(val bitmap: Bitmap, val width: Int, val height: Int) {
    val landscape get() = width > height
    val sharp get() = landscape && width >= MIN_WIDTH && height >= MIN_HEIGHT
}

private val artworkOrder = compareBy<Artwork>({ it.landscape }, { it.sharp }, { it.width.toLong() * it.height })

private fun Bitmap.asArtwork() = Artwork(this, width, height)

/** The wallpaper and its widgets share a disposable cache and the same artwork choice. */
internal object TopShelfArtwork {
    private data class Key(val publisher: String, val artwork: String)
    private data class Cached(val image: Bitmap, val at: Long, val sharp: Boolean, val usedTmdb: Boolean)
    private data class Feed(val read: Long, val artwork: Set<String>)

    private val artworkClient = OkHttpClient.Builder()
        .followSslRedirects(false)
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()
    private val lock = Any()
    private val feedReads = AtomicLong()
    private var clearedThroughFeedRead = 0L
    private val cacheRevision = MutableStateFlow(0L)
    val revision = cacheRevision.asStateFlow()
    private val active = mutableMapOf<String, Feed>()
    private val memory = object : LruCache<Key, Cached>(16 * 1024 * 1024) {
        override fun sizeOf(key: Key, value: Cached): Int = value.image.allocationByteCount
    }

    private fun key(packageName: String, program: AppPreviewProgram) = Key(
        digest(packageName),
        digest((listOf("full-hd-v4") + program.images.map(Uri::toString) + program.logo?.toString().orEmpty()).joinToString("\u0000")),
    )

    private fun root(context: Context) = File(context.cacheDir, "top-shelf-artwork")
    private fun directory(context: Context, publisher: String) = File(root(context), publisher)
    private fun file(context: Context, key: Key) = File(directory(context, key.publisher), "${key.artwork}.webp")

    fun beginFeedRead(): Long = feedReads.incrementAndGet()

    fun clearCache(context: Context): Boolean = synchronized(lock) {
        clearedThroughFeedRead = feedReads.get()
        active.clear()
        memory.evictAll()
        Cinemeta.clearCache()
        TrailerFallback.clearCache()
        val cleared = runCatching { root(context).deleteRecursively() }.getOrDefault(false)
        cacheRevision.value += 1
        cleared
    }

    fun updateFeed(context: Context, packageName: String, read: Long, programs: List<AppPreviewProgram>) {
        val publisher = digest(packageName)
        val keep = programs.take(10).mapTo(mutableSetOf()) { key(packageName, it).artwork }
        synchronized(lock) {
            if (read <= clearedThroughFeedRead || read < (active[publisher]?.read ?: 0)) return
            active[publisher] = Feed(read, keep)
            memory.snapshot().keys.filter { it.publisher == publisher && it.artwork !in keep }.forEach(memory::remove)
            retainTopShelfFiles(directory(context, publisher), keep)
            pruneBudget(context)
        }
    }

    suspend fun load(
        context: Context, packageName: String, program: AppPreviewProgram, tmdbCredential: String?,
    ): Bitmap? {
        val key = key(packageName, program)
        val now = System.currentTimeMillis()
        val (existing, oldFile, revisionAtLoad) = synchronized(lock) {
            val existing = memory.get(key)
            val file = file(context, key)
            Triple(existing, file.takeIf(File::isFile), cacheRevision.value)
        }
        val useTmdb = tmdbCredential != null
        if (existing != null && (existing.sharp || existing.usedTmdb == useTmdb) &&
            now - existing.at in 0 until (if (existing.sharp) FRESH_MS else RETRY_LOW_MS)
        ) {
            return existing.image
        }
        var diskFallback: Bitmap? = null
        oldFile?.let { saved ->
            val bitmap = runCatching { ImageDecoder.decodeBitmap(ImageDecoder.createSource(saved)) }.getOrNull()
            if (bitmap != null) {
                val sharp = bitmap.width >= MIN_WIDTH && bitmap.height >= MIN_HEIGHT && bitmap.width > bitmap.height
                if ((sharp || !useTmdb) && now - saved.lastModified() in 0 until
                    (if (sharp) FRESH_MS else RETRY_LOW_MS)
                ) {
                    synchronized(lock) {
                        if (key.artwork in active[key.publisher]?.artwork.orEmpty()) {
                            memory.put(key, Cached(bitmap, saved.lastModified(), sharp, usedTmdb = false))
                        }
                    }
                    return bitmap
                }
                diskFallback = bitmap
            }
        }

        // Read both publisher candidates before choosing a backdrop. A small thumbnail
        // must never hide a higher-resolution poster_art_uri from the same listing.
        val published = program.images.mapNotNull { decode(context, it) }.maxWithOrNull(artworkOrder)
        val (candidate, logos, source) = if (published?.sharp == true) {
            Triple(published, emptyList<Uri>(), "publisher")
        } else {
            val lookup = program.fallback
            val language = context.resources.configuration.locales[0].language
            val match = lookup?.let { Cinemeta.lookup(it, language) }
            val cinemeta = match?.preview?.artwork
            val cinemaArt = cinemeta?.let { decodeBackdrop(context, it.backdrop) }
            val cinemaLogos = listOfNotNull(cinemeta?.logo?.let(Uri::parse), program.logo).distinct()
            if (cinemaArt?.sharp == true) {
                Triple(cinemaArt, cinemaLogos, "cinemeta")
            } else {
                val tmdb = if (lookup != null && tmdbCredential != null) {
                    TrailerFallback.artwork(lookup.withCinemetaMatch(match), tmdbCredential, language)
                } else null
                val tmdbArt = tmdb?.let { decodeBackdrop(context, it.backdrop) }
                if (tmdbArt?.sharp == true) {
                    Triple(tmdbArt, listOfNotNull(tmdb.logo?.let(Uri::parse), program.logo).distinct(), "tmdb")
                } else {
                    // A larger CDN variant is still the same publisher image.
                    val upgraded = program.images.flatMap { uri ->
                        listOfNotNull(tmdbArtworkVariant(uri.toString(), "original"),
                            tmdbArtworkVariant(uri.toString(), "w1280"))
                    }.distinct().mapNotNull { decode(context, Uri.parse(it)) }.maxWithOrNull(artworkOrder)
                    val publisherBackdrop = listOfNotNull(published, upgraded).maxWithOrNull(artworkOrder)
                    val best = publisherBackdrop?.takeIf { it.landscape }
                        ?: listOfNotNull(cinemaArt, tmdbArt).maxWithOrNull(artworkOrder)
                        ?: publisherBackdrop
                    val logos = cinemaLogos.takeIf { best?.landscape == true }.orEmpty()
                    val source = when {
                        best != null && best === cinemaArt -> "cinemeta-fallback"
                        best != null && best === tmdbArt -> "tmdb-fallback"
                        else -> "publisher-fallback"
                    }
                    Triple(best, logos, source)
                }
            }
        }
        val previous = listOfNotNull(existing?.image, diskFallback).map(Bitmap::asArtwork).maxWithOrNull(artworkOrder)
        if (candidate == null || (previous != null && artworkOrder.compare(previous, candidate.bitmap.asArtwork()) > 0)) {
            return previous?.bitmap
        }
        val title = logos.firstNotNullOfOrNull { decode(context, it, logo = true) }
        val bitmap = if (title != null) drawTitleLogo(candidate.bitmap, title.bitmap) else candidate.bitmap
        currentCoroutineContext().ensureActive()
        BetaDiagnostics.event("Preview artwork source=$source size=${candidate.width}x${candidate.height} logo=${title != null}")
        synchronized(lock) {
            if (revisionAtLoad != cacheRevision.value) return null
            val newer = memory.get(key)
            if (newer != null && artworkOrder.compare(newer.image.asArtwork(), bitmap.asArtwork()) > 0) {
                return newer.image
            }
            if (key.artwork in active[key.publisher]?.artwork.orEmpty()) {
                memory.put(key, Cached(bitmap, System.currentTimeMillis(), candidate.sharp, useTmdb))
                store(context, key, bitmap)
            }
        }
        return bitmap
    }

    private suspend fun decodeBackdrop(context: Context, link: String): Artwork? {
        val original = decode(context, Uri.parse(link))
        if (original?.sharp == true) return original
        val larger = cinemetaLargeBackdrop(link) ?: tmdbArtworkVariant(link, "original")
        val alternate = larger?.let { decode(context, Uri.parse(it)) }
        return listOfNotNull(original, alternate).filter { it.landscape }.maxWithOrNull(artworkOrder)
    }

    private fun store(context: Context, key: Key, bitmap: Bitmap) {
        val destination = file(context, key)
        val folder = directory(context, key.publisher)
        if (!folder.isDirectory && !folder.mkdirs()) return
        val atomic = AtomicFile(destination)
        val output = runCatching { atomic.startWrite() }.getOrNull() ?: return
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        try {
            if (bitmap.compress(format, 90, output)) atomic.finishWrite(output) else atomic.failWrite(output)
        } catch (_: Exception) {
            atomic.failWrite(output)
        }
        pruneBudget(context)
    }

    private fun pruneBudget(context: Context) {
        val files = root(context).listFiles().orEmpty().flatMap { it.listFiles().orEmpty().asList() }
        var total = files.sumOf { it.length() }
        if (total <= MAX_DISK_BYTES) return
        for (file in files.sortedBy { it.lastModified() }) {
            val length = file.length()
            if (file.delete()) total -= length
            if (total <= MAX_DISK_BYTES) break
        }
    }

    private suspend fun decode(context: Context, uri: Uri, logo: Boolean = false): Artwork? {
        return try {
            val job = currentCoroutineContext()
            val source = if (uri.scheme == "https") {
                val url = uri.toString().toHttpUrlOrNull()?.takeIf {
                    it.isHttps && it.username.isEmpty() && it.password.isEmpty()
                } ?: return null
                val bytes = artworkClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    val body = response.body ?: return null
                    if (!response.isSuccessful || body.contentLength() > MAX_ART_BYTES) return null
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        val output = ByteArrayOutputStream()
                        while (true) {
                            job.ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (output.size() + count > MAX_ART_BYTES) return null
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                }
                ImageDecoder.createSource(ByteBuffer.wrap(bytes))
            } else ImageDecoder.createSource(context.contentResolver, uri)

            job.ensureActive()
            var width = 0
            var height = 0
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                width = info.size.width
                height = info.size.height
                val boundWidth = if (logo) 768f else 1920f
                val boundHeight = if (logo) 320f else 1080f
                val scale = minOf(1f, boundWidth / width, boundHeight / height)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
            }
            Artwork(bitmap, width, height)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun drawTitleLogo(backdrop: Bitmap, logo: Bitmap): Bitmap {
        val image = backdrop.copy(Bitmap.Config.ARGB_8888, true) ?: return backdrop
        val width = image.width.toFloat()
        val height = image.height.toFloat()
        val scale = minOf(width * .32f / logo.width, height * .20f / logo.height, 1f)
        val x = width * .06f
        val y = height * .08f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            setShadowLayer(height * .018f, 0f, 0f, Color.argb(190, 0, 0, 0))
        }
        Canvas(image).drawBitmap(logo, null, RectF(x, y, x + logo.width * scale, y + logo.height * scale), paint)
        return image
    }

    private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}

internal fun retainTopShelfFiles(folder: File, active: Set<String>) {
    folder.listFiles()?.forEach { image ->
        if (image.name.substringBefore('.') !in active) image.delete()
    }
}
