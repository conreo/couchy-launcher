package com.conreo.couchytv.data

import android.content.Context
import android.content.pm.PackageManager
import android.media.tv.TvContract.PreviewPrograms
import android.media.tv.TvContract.WatchNextPrograms
import android.media.tv.TvInputManager
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal const val READ_TV_LISTINGS = "android.permission.READ_TV_LISTINGS"
private const val MAX_SLIDES = 10

internal data class AppPreviewProgram(
    val images: List<Uri>,
    val trailer: Uri?,
    val fallback: TrailerLookup?,
    val logo: Uri? = null,
)

internal object TopShelf {
    private val projection = arrayOf(
        "package_name",
        PreviewPrograms.COLUMN_TYPE,
        PreviewPrograms.COLUMN_SEARCHABLE,
        PreviewPrograms.COLUMN_BROWSABLE,
        PreviewPrograms.COLUMN_THUMBNAIL_URI,
        PreviewPrograms.COLUMN_POSTER_ART_URI,
    )

    private val trailerProjection = projection + PreviewPrograms.COLUMN_PREVIEW_VIDEO_URI
    private val metadataProjection = projection + arrayOf(
        PreviewPrograms.COLUMN_TITLE,
        PreviewPrograms.COLUMN_RELEASE_DATE,
        PreviewPrograms.COLUMN_CONTENT_ID,
        PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID,
    )

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(READ_TV_LISTINGS) == PackageManager.PERMISSION_GRANTED

    suspend fun hasPreview(context: Context, packageName: String): Boolean = try {
        programs(context, packageName, includeTrailers = false, includeFallback = false, maxSlides = 1).isNotEmpty()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        false // A malformed or restricted provider row cannot qualify the app.
    }

    suspend fun programs(
        context: Context,
        packageName: String,
        includeTrailers: Boolean,
        includeFallback: Boolean,
        maxSlides: Int = MAX_SLIDES,
    ): List<AppPreviewProgram> {
        val job = currentCoroutineContext()
        if (!hasPermission(context)) return emptyList()
        // Let the system launcher handle ratings on devices with parental controls.
        if (runCatching { context.getSystemService(TvInputManager::class.java)?.isParentalControlsEnabled }
                .getOrNull() != false) return emptyList()

        val art = linkedMapOf<Uri, AppPreviewProgram>()
        val tables = listOf(
            PreviewPrograms.CONTENT_URI to "${PreviewPrograms.COLUMN_WEIGHT} DESC, _id ASC",
            WatchNextPrograms.CONTENT_URI to "${WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS} DESC, _id ASC",
        )
        val feedRead = if (maxSlides == MAX_SLIDES) TopShelfArtwork.beginFeedRead() else null
        var queriesRead = 0
        for ((table, order) in tables) {
            job.ensureActive()
            val uri = table.buildUpon().appendQueryParameter("package", packageName).build()
            fun query(columns: Array<String>) = try {
                context.contentResolver.query(uri, columns, null, null, order)
            } catch (_: RuntimeException) {
                null // An OEM provider may omit optional columns or restrict cross-package listings.
            }
            fun withLogo(columns: Array<String>) =
                query(columns + PreviewPrograms.COLUMN_LOGO_URI) ?: query(columns)
            val cursor = when {
                includeFallback -> withLogo(metadataProjection + PreviewPrograms.COLUMN_PREVIEW_VIDEO_URI)
                    ?: withLogo(metadataProjection)
                    ?: withLogo(trailerProjection)
                    ?: withLogo(projection)
                includeTrailers -> withLogo(trailerProjection) ?: withLogo(projection)
                else -> withLogo(projection)
            }
            if (cursor == null) continue
            cursor.use { rows ->
                queriesRead++
                val logoColumn = rows.getColumnIndex(PreviewPrograms.COLUMN_LOGO_URI)
                val providerIdColumn = rows.getColumnIndex(PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID)
                val titleColumn = rows.getColumnIndex(PreviewPrograms.COLUMN_TITLE)
                val releaseDateColumn = rows.getColumnIndex(PreviewPrograms.COLUMN_RELEASE_DATE)
                val contentIdColumn = rows.getColumnIndex(PreviewPrograms.COLUMN_CONTENT_ID)
                val trailerColumn = rows.getColumnIndex(PreviewPrograms.COLUMN_PREVIEW_VIDEO_URI)
                fun string(column: Int) = if (column >= 0) rows.getString(column) else null
                fun media(column: Int) = string(column)?.let(Uri::parse)?.takeIf {
                    isSupported(context, it, packageName)
                }
                var scanned = 0
                while (art.size < maxSlides && scanned++ < 80 && rows.moveToNext()) {
                    job.ensureActive()
                    if (rows.getString(0) != packageName || !isMovieOrShow(rows.getInt(1)) ||
                        rows.getInt(2) != 1 || rows.getInt(3) != 1
                    ) continue
                    val images = (4..5).mapNotNull(::media).distinct()
                    val primary = images.firstOrNull() ?: continue
                    if (primary in art) continue
                    val type = rows.getInt(1)
                    val fallback = if (includeFallback) {
                        trailerLookup(
                            packageName,
                            film = type == PreviewPrograms.TYPE_MOVIE,
                            episodic = type == PreviewPrograms.TYPE_TV_SEASON || type == PreviewPrograms.TYPE_TV_EPISODE,
                            contentId = string(contentIdColumn),
                            title = string(titleColumn),
                            releaseDate = string(releaseDateColumn),
                            providerId = string(providerIdColumn),
                        )
                    } else null
                    art[primary] = AppPreviewProgram(images, media(trailerColumn), fallback, media(logoColumn))
                }
            }
            if (art.size >= maxSlides) break
        }
        val programs = art.values.toList()
        // Capability probes and partial provider results cannot replace the last full feed.
        if (feedRead != null && (queriesRead == tables.size || programs.size == maxSlides)) {
            TopShelfArtwork.updateFeed(context, packageName, feedRead, programs)
        }
        return programs
    }

    private fun isMovieOrShow(type: Int): Boolean = when (type) {
        PreviewPrograms.TYPE_MOVIE, PreviewPrograms.TYPE_TV_SERIES,
        PreviewPrograms.TYPE_TV_SEASON, PreviewPrograms.TYPE_TV_EPISODE -> true
        else -> false
    }

    private fun isSupported(context: Context, uri: Uri, pkg: String): Boolean = when (uri.scheme) {
        "https" -> !uri.host.isNullOrBlank() && uri.userInfo == null
        "android.resource" -> uri.authority == pkg
        "content" -> uri.authority?.let {
            context.packageManager.resolveContentProvider(it, 0)?.packageName == pkg
        } == true
        else -> false
    }
}
