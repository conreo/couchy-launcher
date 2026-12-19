package com.conreo.couchytv.ui

import android.net.Uri
import android.util.Log
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.conreo.couchytv.data.Cinemeta
import com.conreo.couchytv.data.AppPreviewProgram
import com.conreo.couchytv.data.TopShelf
import com.conreo.couchytv.data.TopShelfArtwork
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.TrailerFallback
import com.conreo.couchytv.data.publisherYouTubeId
import com.conreo.couchytv.data.withCinemetaMatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal class AppPreviewFocus(val packageName: String) {
    val requester = FocusRequester()
}

internal val LocalAppContentPreviewFocus = compositionLocalOf<((AppPreviewFocus, Boolean) -> Unit)?> { null }

internal data class AppPreviewSlide(
    val artwork: ImageBitmap,
    val trailer: Uri? = null,
    val youtubeId: String? = null,
    val finished: CompletableDeferred<Boolean>? = null,
    val manualTrailerAvailable: Boolean = false,
    val manualPlayback: Boolean = false,
)

private const val POSTER_INTERVAL_MS = 7_000L
private const val MISSING_TRAILER_MESSAGE_MS = 3_000L

internal enum class ManualTrailerStatus { Idle, Loading, Unavailable }

internal class AppPreviewDeck {
    private var requestId = 0
    internal var artworkRound = 0
    internal data class Selection(val index: Int, val requestId: Int, val playTrailer: Boolean = false)

    internal val selection = MutableStateFlow(Selection(0, requestId))
    var slide by mutableStateOf<AppPreviewSlide?>(null)
        internal set
    var manualTrailerStatus by mutableStateOf(ManualTrailerStatus.Idle)
        internal set
    var index by mutableIntStateOf(0)
        internal set
    var count by mutableIntStateOf(0)
        internal set

    fun move(delta: Int) {
        if (count < 2) return
        val next = (index + delta).mod(count)
        if (delta > 0 && next < index) artworkRound++
        index = next
        manualTrailerStatus = ManualTrailerStatus.Idle
        // Dispose the active native or web player even if artwork is still loading.
        slide = slide?.let { AppPreviewSlide(it.artwork) }
        selection.value = Selection(index, ++requestId)
    }

    fun playCurrentTrailer() {
        val current = slide?.takeIf { it.manualTrailerAvailable } ?: return
        slide = current.copy(manualTrailerAvailable = false)
        manualTrailerStatus = ManualTrailerStatus.Loading
        selection.value = Selection(index, ++requestId, playTrailer = true)
    }

    fun stopManualTrailer() {
        if (manualTrailerStatus == ManualTrailerStatus.Idle) return
        manualTrailerStatus = ManualTrailerStatus.Idle
        slide = slide?.let { AppPreviewSlide(it.artwork) }
        selection.value = Selection(index, ++requestId)
    }

    internal fun reset() {
        slide = null
        manualTrailerStatus = ManualTrailerStatus.Idle
        index = 0
        count = 0
        artworkRound = 0
        selection.value = Selection(0, ++requestId)
    }
}

@Composable
internal fun rememberAppContentPreview(
    packageName: String?,
    playTrailers: Boolean,
    tmdbCredential: String?,
    findMissingTrailers: Boolean,
): AppPreviewDeck? {
    if (packageName == null) return null
    return key(packageName) {
        val context = LocalContext.current.applicationContext
        val language = LocalContext.current.resources.configuration.locales[0].language
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val revision by TopShelfArtwork.revision.collectAsState()
        val deck = remember(playTrailers, tmdbCredential, findMissingTrailers, revision) { AppPreviewDeck() }
        LaunchedEffect(packageName, lifecycle, playTrailers, tmdbCredential, findMissingTrailers, language, revision) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    // Fast D-pad movement should never query or download artwork.
                    delay(400)
                    val programs = withContext(Dispatchers.IO) {
                        readPreview {
                            TopShelf.programs(context, packageName, includeTrailers = true, includeFallback = true)
                        }
                    }
                    val slides = programs.orEmpty().toMutableList()
                    BetaDiagnostics.event("App preview listings=${slides.size} publisherTrailers=${slides.count { it.trailer != null }} " +
                        "fallbackCandidates=${slides.count { it.fallback != null }}")
                    Log.d("CouchyPreview", "$packageName: ${slides.size} listings, " +
                        "${slides.count { it.trailer != null }} publisher trailers, " +
                        "${slides.count { it.fallback != null }} metadata candidates")
                    coroutineScope {
                        // Keep only one pending image, including the next round on wraparound.
                        var pending: Triple<AppPreviewProgram, Int, Deferred<TopShelfArtwork.Slide?>>? = null
                        fun loadArtwork(program: AppPreviewProgram, round: Int): Deferred<TopShelfArtwork.Slide?> {
                            pending?.takeIf { it.first == program && it.second == round }?.let { return it.third }
                            pending?.third?.cancel()
                            val load = async(Dispatchers.IO) {
                                readPreview { TopShelfArtwork.loadSlide(context, packageName, program, tmdbCredential, round) }
                            }
                            pending = Triple(program, round, load)
                            return load
                        }
                        deck.count = slides.size
                        deck.selection.collectLatest { selection ->
                            var manualRequested = selection.playTrailer
                            var singleItemAutoplayAttempted = false
                            var index = selection.index.coerceAtMost((slides.size - 1).coerceAtLeast(0))
                            while (slides.isNotEmpty()) {
                                val program = slides[index]
                                val image = loadArtwork(program, deck.artworkRound).await()
                                if (image == null) {
                                    slides.removeAt(index)
                                    deck.count = slides.size
                                    if (index == slides.size) index = 0
                                    continue
                                }
                                val trailer = program.trailer
                                val lookup = program.fallback
                                val hasTrailer = trailer != null || (lookup != null && findMissingTrailers)
                                val manual = manualRequested
                                val still = AppPreviewSlide(image.bitmap.asImageBitmap(), manualTrailerAvailable = !playTrailers && !manual)
                                deck.index = index
                                deck.slide = still
                                val next = (index + 1) % slides.size
                                val nextRound = deck.artworkRound + if (next == 0) 1 else 0
                                if (slides.size > 1) loadArtwork(slides[next], nextRound)
                                suspend fun play(uri: Uri? = null, youtubeId: String? = null): Boolean {
                                    val finished = CompletableDeferred<Boolean>()
                                    deck.slide = still.copy(
                                        trailer = uri, youtubeId = youtubeId, finished = finished, manualPlayback = manual,
                                    )
                                    val completed = finished.await()
                                    BetaDiagnostics.event("App preview trailer completed=$completed manual=$manual youtube=${youtubeId != null}")
                                    deck.slide = still
                                    return completed
                                }
                                var played = false
                                if (hasTrailer && (manual || (playTrailers && !singleItemAutoplayAttempted))) {
                                    if (!manual) {
                                        singleItemAutoplayAttempted = slides.size == 1
                                        delay(2_500)
                                    }
                                    val publisherId = trailer?.let { publisherYouTubeId(it.toString()) }
                                    played = when {
                                        publisherId != null -> play(youtubeId = publisherId)
                                        trailer != null -> play(uri = trailer)
                                        else -> false
                                    }
                                    if (!played && lookup != null && findMissingTrailers) {
                                        val match = readPreview { Cinemeta.lookup(lookup, language) }
                                        val ids = match?.preview?.trailers.orEmpty()
                                        for (id in ids) {
                                            if (id == publisherId) continue
                                            played = play(youtubeId = id)
                                            if (played) break
                                        }
                                        if (!played && tmdbCredential != null) {
                                            val backup = readPreview {
                                                TrailerFallback.youtubeTrailers(lookup.withCinemetaMatch(match), tmdbCredential)
                                            }.orEmpty()
                                            for (id in backup) {
                                                if (id == publisherId || id in ids) continue
                                                played = play(youtubeId = id)
                                                if (played) break
                                            }
                                        }
                                    }
                                }
                                var posterDelay = if (played && !manual) 1_000L else POSTER_INTERVAL_MS
                                if (manual) {
                                    manualRequested = false
                                    if (!played) {
                                        deck.manualTrailerStatus = ManualTrailerStatus.Unavailable
                                        delay(MISSING_TRAILER_MESSAGE_MS)
                                        posterDelay -= MISSING_TRAILER_MESSAGE_MS
                                    }
                                    deck.manualTrailerStatus = ManualTrailerStatus.Idle
                                    deck.slide = still.copy(manualTrailerAvailable = true)
                                }
                                if (slides.size == 1 && !image.canRotate) break
                                delay(posterDelay)
                                index = next
                                deck.artworkRound = nextRound
                            }
                            if (manualRequested) deck.manualTrailerStatus = ManualTrailerStatus.Unavailable
                            // Hold the last slide until navigation or lifecycle changes.
                            awaitCancellation()
                        }
                    }
                } finally {
                    deck.reset()
                }
            }
        }
        deck
    }
}

@Composable
internal fun AppContentPreviewWallpaper(
    slide: AppPreviewSlide,
    muteAutoplay: Boolean,
    coverBrush: Brush,
    subtitleLanguage: String?,
    onTrailerReady: () -> Unit,
) {
    val muted = muteAutoplay && !slide.manualPlayback
    val youtubeId = slide.youtubeId
    if (youtubeId != null) {
        key(slide.finished) {
            YouTubePreview(
                videoId = youtubeId,
                muted = muted,
                subtitleLanguage = subtitleLanguage,
                artwork = slide.artwork,
                coverBrush = coverBrush,
                onPlaying = onTrailerReady,
                onFinished = { slide.finished?.complete(it) },
            )
        }
    } else if (slide.trailer != null) {
        key(slide.finished) {
            VideoWallpaper(
                uri = slide.trailer.toString(),
                loop = false,
                coverBrush = coverBrush,
                coverArtwork = slide.artwork,
                glassActive = false,
                playOnce = true,
                muted = muted,
                subtitleLanguage = subtitleLanguage,
                onReady = { onTrailerReady() },
                onError = { slide.finished?.complete(false) },
                onEnded = { slide.finished?.complete(true) },
            )
        }
    } else {
        Crossfade(targetState = slide.artwork, animationSpec = tween(450), label = "appContentPreview") { artwork ->
            AppPreviewArtwork(artwork, coverBrush, Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun AppPreviewArtwork(artwork: ImageBitmap, matte: Brush, modifier: Modifier) {
    Box(modifier.background(matte)) {
        Image(artwork, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

private suspend fun <T> readPreview(block: suspend () -> T): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null // A provider or an individual image may be unavailable on this device.
}
