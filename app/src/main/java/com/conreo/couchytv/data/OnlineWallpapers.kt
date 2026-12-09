package com.conreo.couchytv.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.text.Html
import com.conreo.couchytv.R
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject

internal enum class WallpaperCollection(val category: String, val label: Int) {
    Landscapes("Featured pictures of landscapes", R.string.wallpaper_online_landscapes),
    Cityscapes("Featured pictures of cityscapes", R.string.wallpaper_online_cityscapes),
    Sunsets("Featured pictures of sunsets", R.string.wallpaper_online_sunsets),
    Space("Featured pictures of astronomy", R.string.mood_space),
}

internal data class OnlineWallpaper(
    val source: String,
    val thumbnail: String,
    val title: String,
    val credit: String,
    val height: Int,
)

internal object OnlineWallpapers {
    const val MAX_SELECTION = 12
    private const val MAX_IMAGE_BYTES = 24L * 1024 * 1024
    private const val MAX_PREVIEW_BYTES = 2L * 1024 * 1024
    private const val RETAINED_IMAGES = 32
    private val api = "https://commons.wikimedia.org/w/api.php".toHttpUrl()
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()
    private val writes = Mutex()

    data class Page(val photos: List<OnlineWallpaper>, val next: String?)

    fun isSource(source: String): Boolean {
        val url = source.toHttpUrlOrNull() ?: return false
        return url.isHttps && url.host == "upload.wikimedia.org" && url.port == 443 &&
            url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null &&
            url.pathSegments.take(2) == listOf("wikipedia", "commons") && url.pathSegments.size == 5 &&
            url.pathSegments.last().substringAfterLast('.').lowercase() in setOf("jpg", "jpeg", "png")
    }

    /** Largest TV resolution that can be obtained with a 16:9 crop and no upscaling. */
    fun targetHeight(width: Int, height: Int): Int? = when {
        width < height || width.toLong() * height > 64_000_000L -> null
        width >= 3840 && height >= 2160 -> 2160
        width >= 1920 && height >= 1080 -> 1080
        else -> null
    }

    suspend fun page(collection: WallpaperCollection, after: String?): Page = withContext(Dispatchers.IO) {
        val photos = linkedMapOf<String, OnlineWallpaper>()
        var cursor = after
        // Some Commons pages contain portrait formats, panoramas, and oversized originals.
        repeat(3) {
            val url = api.newBuilder()
                .addQueryParameter("action", "query")
                .addQueryParameter("format", "json")
                .addQueryParameter("formatversion", "2")
                .addQueryParameter("generator", "categorymembers")
                .addQueryParameter("gcmtitle", "Category:${collection.category}")
                .addQueryParameter("gcmtype", "file")
                .addQueryParameter("gcmnamespace", "6")
                .addQueryParameter("gcmlimit", "32")
                .addQueryParameter("prop", "imageinfo")
                .addQueryParameter("iiprop", "url|size|mime|extmetadata")
                .addQueryParameter("iiextmetadatafilter", "Artist|LicenseShortName")
                .addQueryParameter("iiurlwidth", "500")
                .apply { if (cursor != null) addQueryParameter("gcmcontinue", cursor) }
                .build()
            val json = JSONObject(bytes(url, MAX_PREVIEW_BYTES).decodeToString())
            if (json.has("error")) throw IOException("Commons catalog is unavailable")
            val entries = json.optJSONObject("query")?.optJSONArray("pages")
            if (entries != null) for (index in 0 until entries.length()) {
                val item = entries.optJSONObject(index)?.toPhoto() ?: continue
                photos[item.source] = item
            }
            cursor = json.optJSONObject("continue")?.optString("gcmcontinue")?.takeIf { it.isNotBlank() }
            if (cursor == null || photos.size >= 12) return@withContext Page(photos.values.toList(), cursor)
        }
        Page(photos.values.toList(), cursor)
    }

    private fun JSONObject.toPhoto(): OnlineWallpaper? {
        val data = optJSONArray("imageinfo")?.optJSONObject(0) ?: return null
        val width = data.optInt("width")
        val height = data.optInt("height")
        val target = targetHeight(width, height) ?: return null
        // Extreme panoramas would lose most of the composition in a TV crop.
        if (width.toLong() * 10 > height.toLong() * 24) return null
        if (data.optLong("size") !in 1..MAX_IMAGE_BYTES || data.optString("mime") !in setOf("image/jpeg", "image/png")) return null
        val source = data.optString("url").toHttpUrlOrNull()?.newBuilder()
            ?.query(null)?.fragment(null)?.build()?.toString() ?: return null
        if (!isSource(source)) return null
        val thumb = thumbnailUrl(data.optString("thumburl")) ?: return null
        val metadata = data.optJSONObject("extmetadata") ?: return null
        val license = metadata.optJSONObject("LicenseShortName")?.optString("value")?.trim().orEmpty()
        if (!license.startsWith("CC BY ") && !license.startsWith("CC BY-SA ") &&
            license !in setOf("CC0", "Public domain")) return null
        val creator = Html.fromHtml(
            metadata.optJSONObject("Artist")?.optString("value").orEmpty(), Html.FROM_HTML_MODE_COMPACT,
        ).toString().replace(Regex("\\s+"), " ").trim().take(100)
        val title = optString("title").removePrefix("File:").substringBeforeLast('.').take(140)
        if (title.isBlank()) return null
        return OnlineWallpaper(source, thumb.toString(), title, listOf(creator, license).filter(String::isNotBlank).joinToString(" · "), target)
    }

    private fun thumbnailUrl(value: String): HttpUrl? = value.toHttpUrlOrNull()?.takeIf {
        it.isHttps && it.host in setOf("thumb.wikimedia.org", "upload.wikimedia.org") && it.port == 443 &&
            it.username.isEmpty() && it.password.isEmpty() && it.pathSegments.take(3) == listOf("wikipedia", "commons", "thumb")
    }?.newBuilder()?.query(null)?.fragment(null)?.build()

    suspend fun thumbnail(source: String): ByteArray? =
        thumbnailUrl(source)?.let { bytes(it, MAX_PREVIEW_BYTES) }

    suspend fun prepare(
        context: Context,
        urls: List<String>,
        keep: List<String>,
        onProgress: (Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        require(urls.size in 1..MAX_SELECTION)
        writes.withLock {
            val directory = directory(context)
            try {
                urls.forEachIndexed { index, url ->
                    save(directory, url) { fraction ->
                        // Leave room for decoding and storing the current photo.
                        onProgress((index + fraction.coerceIn(0f, .98f)) / urls.size)
                    }
                    onProgress((index + 1f) / urls.size)
                }
            } finally {
                trim(directory, urls + keep)
            }
        }
    }

    suspend fun file(context: Context, source: String): File = withContext(Dispatchers.IO) {
        writes.withLock {
            val directory = directory(context)
            val target = save(directory, source)
            trim(directory, listOf(source))
            target
        }
    }

    private fun directory(context: Context) = File(context.filesDir, "online-wallpapers").apply {
        if (!isDirectory && !mkdirs()) throw IOException("Online wallpaper directory is unavailable")
    }

    private fun name(source: String) = MessageDigest.getInstance("SHA-256").digest(source.encodeToByteArray())
        .joinToString("") { "%02x".format(it) } + ".jpg"

    private fun trim(directory: File, keep: List<String>) {
        val protected = keep.filter(::isSource).map(::name).toSet()
        directory.listFiles { file -> file.extension == "jpg" }.orEmpty()
            .filterNot { it.name in protected }
            .sortedByDescending(File::lastModified)
            .drop((RETAINED_IMAGES - protected.size).coerceAtLeast(0))
            .forEach { it.delete() }
    }

    private suspend fun save(directory: File, source: String, onProgress: ((Float) -> Unit)? = null): File {
        if (!isSource(source)) throw IOException("Invalid online wallpaper source")
        val destination = File(directory, name(source))
        if (destination.isFile) {
            destination.setLastModified(System.currentTimeMillis())
            return destination
        }
        val original = File.createTempFile("download-", ".tmp", directory)
        val rendered = File(directory, "${original.name}.jpg.tmp")
        try {
            fetch(source.toHttpUrl(), MAX_IMAGE_BYTES) { input, contentLength ->
                original.outputStream().use { output ->
                    input.copyBounded(output, MAX_IMAGE_BYTES) { copied ->
                        if (contentLength > 0) onProgress?.invoke(copied.toFloat() / contentLength)
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            val image = ImageDecoder.decodeBitmap(ImageDecoder.createSource(original)) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val outHeight = targetHeight(width, height) ?: throw IOException("Wallpaper is smaller than 1080p")
                val outWidth = outHeight * 16 / 9
                val scale = maxOf(outWidth.toDouble() / width, outHeight.toDouble() / height)
                val scaledWidth = (width * scale).roundToInt().coerceAtLeast(outWidth)
                val scaledHeight = (height * scale).roundToInt().coerceAtLeast(outHeight)
                val left = (scaledWidth - outWidth) / 2
                val top = (scaledHeight - outHeight) / 2
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(scaledWidth, scaledHeight)
                decoder.setCrop(Rect(left, top, left + outWidth, top + outHeight))
            }
            try {
                if (!rendered.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 93, it) })
                    throw IOException("Could not save wallpaper")
            } finally {
                image.recycle()
            }
            currentCoroutineContext().ensureActive()
            if (!rendered.renameTo(destination)) throw IOException("Could not store wallpaper")
            return destination
        } finally {
            original.delete()
            rendered.delete()
        }
    }

    private suspend fun bytes(url: HttpUrl, limit: Long): ByteArray = fetch(url, limit) { input, _ ->
        ByteArrayOutputStream().use { output ->
            input.copyBounded(output, limit)
            output.toByteArray()
        }
    }

    private fun InputStream.copyBounded(output: OutputStream, limit: Long, onBytes: (Long) -> Unit = {}) {
        val buffer = ByteArray(64 * 1024)
        var remaining = limit
        while (true) {
            val count = read(buffer)
            if (count < 0) return
            remaining -= count
            if (remaining < 0) throw IOException("Online wallpaper response exceeds size limit")
            output.write(buffer, 0, count)
            onBytes(limit - remaining)
        }
    }

    private suspend fun <T> fetch(url: HttpUrl, limit: Long, read: (InputStream, Long) -> T): T =
        suspendCancellableCoroutine { continuation ->
            val request = Request.Builder().url(url)
                .header("User-Agent", "CouchyLauncher/1.0 (https://github.com/dikodahan/couchy-launcher)")
                .build()
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val value = response.use {
                            val body = it.body
                            if (!it.isSuccessful || body == null || body.contentLength() > limit)
                                throw IOException("Online wallpaper request failed (HTTP ${it.code})")
                            if (!continuation.isActive) return
                            body.byteStream().use { read(it, body.contentLength()) }
                        }
                        continuation.resume(value)
                    } catch (error: Exception) {
                        continuation.resumeWithException(error)
                    }
                }
            })
        }
}
