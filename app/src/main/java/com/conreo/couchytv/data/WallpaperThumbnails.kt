package com.conreo.couchytv.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

private const val THUMBNAIL_WIDTH = 384
private const val THUMBNAIL_HEIGHT = 216
private const val MAX_NETWORK_THUMBNAIL_BYTES = 12L * 1024 * 1024

/** Shared by the visible thumbnail tiles and the focused folder preview for one picker session. */
internal class WallpaperThumbnails {
    private val cache = object : LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val decoding = Semaphore(2)
    private val smbDecoding = Semaphore(1)

    suspend fun load(context: Context, source: String, uri: Uri?, photo: Boolean, profile: SmbProfile?): Bitmap? {
        val key = uri?.toString() ?: source
        cache.get(key)?.let { return it }
        return try {
            decoding.withPermit {
                cache.get(key) ?: withContext(Dispatchers.IO) {
                    val image = if (photo && uri?.scheme == "https") {
                        if (OnlineWallpapers.isSource(uri.toString())) {
                            decodeThumbnail(ImageDecoder.createSource(OnlineWallpapers.file(context, uri.toString())))
                        } else OnlineWallpapers.thumbnail(uri.toString())?.let {
                            decodeThumbnail(ImageDecoder.createSource(ByteBuffer.wrap(it)))
                        }
                    } else if (uri != null) {
                        context.localThumbnail(uri, photo)
                    } else if (profile != null && isSmbWallpaper(source)) {
                        smbDecoding.withPermit {
                            if (photo) context.withWallpaperPhotoFile(source, profile.setup, MAX_NETWORK_THUMBNAIL_BYTES) {
                                decodeThumbnail(ImageDecoder.createSource(it))
                            } else smbVideoThumbnail(profile, source)
                        }
                    } else null
                    image?.also { cache.put(key, it) }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null // Optional previews must never prevent selecting a file.
        }
    }
}

private suspend fun Context.localThumbnail(uri: Uri, photo: Boolean): Bitmap? {
    if (Build.VERSION.SDK_INT >= 29) {
        val image = try {
            suspendCancellableCoroutine<Bitmap> { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                try {
                    continuation.resume(contentResolver.loadThumbnail(uri, Size(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT), signal))
                } catch (error: Exception) {
                    continuation.resumeWithException(error)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            null
        }
        if (image != null) return image
    }
    return if (photo) decodeThumbnail(ImageDecoder.createSource(contentResolver, uri))
    else videoThumbnail { it.setDataSource(this, uri) }
}

private fun decodeThumbnail(source: ImageDecoder.Source): Bitmap =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val scale = minOf(1.0, THUMBNAIL_WIDTH.toDouble() / info.size.width, THUMBNAIL_HEIGHT.toDouble() / info.size.height)
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetSize(
            (info.size.width * scale).roundToInt().coerceAtLeast(1),
            (info.size.height * scale).roundToInt().coerceAtLeast(1),
        )
    }

private fun videoThumbnail(setSource: (MediaMetadataRetriever) -> Unit): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        setSource(retriever)
        retriever.getScaledFrameAtTime(-1L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT)
    } finally {
        retriever.release()
    }
}

private suspend fun smbVideoThumbnail(profile: SmbProfile, source: String): Bitmap? {
    val job = currentCoroutineContext()
    return SmbConnection(profile).use { connection ->
        connection.openVideo(source).use { file ->
            val length = file.length()
            val media = object : MediaDataSource() {
                private var remaining = MAX_NETWORK_THUMBNAIL_BYTES

                @Synchronized
                override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                    if (size == 0) return 0
                    if (position >= length) return -1
                    job.ensureActive()
                    if (size > remaining) throw IOException("Thumbnail read limit exceeded")
                    file.seek(position)
                    return file.read(buffer, offset, size).also { if (it > 0) remaining -= it }
                }

                override fun getSize() = length

                override fun close() = Unit // The enclosing scope owns the file and SMB session.
            }
            videoThumbnail { it.setDataSource(media) }
        }
    }
}
