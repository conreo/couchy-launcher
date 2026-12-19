package com.conreo.couchytv.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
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

/** The wallpaper and widgets share the same selection logic and bounded memory cache. */
internal object TopShelfArtwork {
    data class Slide(val bitmap: Bitmap, val canRotate: Boolean = false)

    private data class Key(val publisher: String, val artwork: String, val slot: Int = 0)
    private data class Cached(val slide: Slide, val at: Long, val sharp: Boolean, val usedTmdb: Boolean)
    private data class Cycle(val size: Int, val usedTmdb: Boolean)
    private data class Choice(
        val link: String,
        val artwork: Artwork,
        val source: String,
        val logos: List<Uri> = emptyList(),
    )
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
    private val cycles = LruCache<Key, Cycle>(64)
    private val memory = object : LruCache<Key, Cached>(16 * 1024 * 1024) {
        override fun sizeOf(key: Key, value: Cached): Int = value.slide.bitmap.allocationByteCount
    }

    private fun key(packageName: String, program: AppPreviewProgram) = Key(
        digest(packageName),
        digest((listOf("full-hd-v5") + program.images.map(Uri::toString) + program.logo?.toString().orEmpty()).joinToString("\u0000")),
    )

    private fun root(context: Context) = File(context.cacheDir, "top-shelf-artwork")

    fun beginFeedRead(): Long = feedReads.incrementAndGet()

    fun clearCache(context: Context): Boolean = synchronized(lock) {
        clearedThroughFeedRead = feedReads.get()
        active.clear()
        memory.evictAll()
        cycles.evictAll()
        Cinemeta.clearCache()
        WikidataPreview.clearArtworkCache()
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
            cycles.snapshot().keys.filter { it.publisher == publisher && it.artwork !in keep }.forEach(cycles::remove)
            File(root(context), publisher).deleteRecursively() // Remove copies written by older versions.
        }
    }

    suspend fun load(
        context: Context, packageName: String, program: AppPreviewProgram, tmdbCredential: String?,
    ): Bitmap? = loadSlide(context, packageName, program, tmdbCredential, round = 0)?.bitmap

    suspend fun loadSlide(
        context: Context, packageName: String, program: AppPreviewProgram, tmdbCredential: String?, round: Int,
    ): Slide? {
        val key = key(packageName, program)
        val useTmdb = tmdbCredential != null
        val revisionAtLoad = synchronized(lock) {
            val size = cycles.get(key)?.takeIf { it.usedTmdb == useTmdb }?.size
            val slot = if (round == 0) 0 else size?.let { round.mod(it) + 1 }
            val cached = slot?.let { memory.get(key.copy(slot = it)) }
            if (cached != null && cached.usedTmdb == useTmdb &&
                System.currentTimeMillis() - cached.at in 0 until (if (cached.sharp) FRESH_MS else RETRY_LOW_MS)
            ) return cached.slide
            cacheRevision.value
        }

        // Both standard fields can contain art. Start with the best publisher image.
        val published = program.images.mapNotNull { uri ->
            decode(context, uri)?.let { Choice(uri.toString(), it, "publisher") }
        }.sortedWith(compareByDescending(artworkOrder) { it.artwork }).distinctBy { artworkIdentity(it.link) }
        val publisherBackdrops = published.filter { it.artwork.sharp }
        if (round == 0 && publisherBackdrops.isNotEmpty()) {
            val slide = render(context, publisherBackdrops.first(),
                publisherBackdrops.size > 1 || program.fallback != null)
            return rememberSlide(key, slide, true, useTmdb, revisionAtLoad)
        }

        val lookup = program.fallback
        val language = context.resources.configuration.locales[0].language
        val match = lookup?.let { Cinemeta.lookup(it, language) }
        val cinema = match?.preview?.artwork?.let { links ->
            decodeBackdrop(context, links.backdrop)?.let {
                Choice(links.backdrop, it, "cinemeta", listOfNotNull(links.logo?.let(Uri::parse), program.logo).distinct())
            }
        }
        val imdbId = match?.imdbId ?: lookup?.imdbId
        val wiki = if (lookup != null && imdbId != null && (round != 0 || cinema?.artwork?.sharp != true)) {
            WikidataPreview.backdropUrls(imdbId, lookup.film).mapNotNull { link ->
                decode(context, Uri.parse(link))?.takeIf { it.sharp }?.let {
                    Choice(link, it, "wikidata", listOfNotNull(program.logo))
                }
            }
        } else emptyList()
        val keyless = (publisherBackdrops + listOfNotNull(cinema?.takeIf { it.artwork.sharp }) + wiki)
            .distinctBy { artworkIdentity(it.link) }
        val tmdb = if (lookup != null && tmdbCredential != null && (keyless.isEmpty() || (round != 0 && keyless.size < 2))) {
            TrailerFallback.artwork(lookup.withCinemetaMatch(match), tmdbCredential, language)?.let { links ->
                decodeBackdrop(context, links.backdrop)?.let {
                    Choice(links.backdrop, it, "tmdb", listOfNotNull(links.logo?.let(Uri::parse), program.logo).distinct())
                }
            }
        } else null
        val sharp = (keyless + listOfNotNull(tmdb?.takeIf { it.artwork.sharp })).distinctBy { artworkIdentity(it.link) }
        val choices = sharp.ifEmpty {
            val upgraded = program.images.flatMap { uri ->
                listOfNotNull(tmdbArtworkVariant(uri.toString(), "original"), tmdbArtworkVariant(uri.toString(), "w1280"))
            }.distinct().mapNotNull { link -> decode(context, Uri.parse(link))?.let { Choice(link, it, "publisher") } }
            val logos = (cinema?.logos.orEmpty() + listOfNotNull(program.logo)).distinct()
            val landscape = (published + upgraded).filter { it.artwork.landscape }
                .sortedWith(compareByDescending(artworkOrder) { it.artwork })
                .distinctBy { artworkIdentity(it.link) }.map { it.copy(logos = logos) }
            landscape.ifEmpty {
                listOfNotNull(listOfNotNull(cinema, tmdb, published.firstOrNull())
                    .maxWithOrNull(compareBy(artworkOrder) { it.artwork }))
            }
        }
        if (choices.isEmpty()) return null
        val index = round.mod(choices.size)
        val choice = choices[index]
        // On the first pass, a keyless match can defer further discovery to the next pass.
        val canRotate = choices.size > 1 || (round == 0 && lookup != null && cinema?.artwork?.sharp == true)
        val slide = render(context, choice, canRotate)
        val cacheKey = if (round == 0) key else key.copy(slot = index + 1)
        val cycle = choices.size.takeIf { round != 0 }?.let { Cycle(it, useTmdb) }
        return rememberSlide(cacheKey, slide, choice.artwork.sharp, useTmdb, revisionAtLoad, cycle)
    }

    private suspend fun render(context: Context, choice: Choice, canRotate: Boolean): Slide {
        val art = choice.artwork
        val title = choice.logos.firstNotNullOfOrNull { decode(context, it, logo = true) }
        val bitmap = if (title != null) drawTitleLogo(art.bitmap, title.bitmap) else art.bitmap
        currentCoroutineContext().ensureActive()
        BetaDiagnostics.event("Preview artwork source=${choice.source} size=${art.width}x${art.height} logo=${title != null}")
        return Slide(bitmap, canRotate)
    }

    private fun rememberSlide(
        key: Key, slide: Slide, sharp: Boolean, useTmdb: Boolean, revision: Long, cycle: Cycle? = null,
    ): Slide? = synchronized(lock) {
        if (revision != cacheRevision.value) return null
        if (active[key.publisher]?.artwork?.contains(key.artwork) != false) {
            if (cycle != null) {
                val base = key.copy(slot = 0)
                if (cycles.put(base, cycle) != cycle) {
                    memory.snapshot().keys.filter {
                        it.publisher == key.publisher && it.artwork == key.artwork && it.slot != 0
                    }.forEach(memory::remove)
                }
            }
            memory.put(key, Cached(slide, System.currentTimeMillis(), sharp, useTmdb))
        }
        slide
    }

    private fun artworkIdentity(link: String): String =
        tmdbArtworkVariant(link, "original") ?: cinemetaLargeBackdrop(link) ?: link

    private suspend fun decodeBackdrop(context: Context, link: String): Artwork? {
        val original = decode(context, Uri.parse(link))
        if (original?.sharp == true) return original
        val larger = cinemetaLargeBackdrop(link) ?: tmdbArtworkVariant(link, "original")
        val alternate = larger?.let { decode(context, Uri.parse(it)) }
        return listOfNotNull(original, alternate).filter { it.landscape }.maxWithOrNull(artworkOrder)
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
