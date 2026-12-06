package com.conreo.couchytv.ui

import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.MoodVideoSearch
import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Catalog entries are landscape videos with verified 1080p-or-higher YouTube formats.
internal enum class Mood(val id: String, val label: Int, val videos: List<String>) {
    Fireplace("fireplace", R.string.mood_fireplace, listOf(
        "Hvtc9BWahMQ", "GEbQVdX-YZM", "PfXnnOh2Onw", "kt4Z2AA5Kj0", "3rWA1r2c3QY",
        "5uY3OMRulVo", "wp2GVCZgpPE", "23BQt7Vl5JE", "JIqsMGSdE_g",
    )),
    Aquarium("aquarium", R.string.mood_aquarium, listOf(
        "eYR5FWaCW2Q", "U0aeoqfJymM", "sGFWavb7er8", "bB5X-so0Blk", "seFTPugUJmg",
        "aaF-49vtAXw", "BJjedFmjpUU", "EspiqYdc7CY", "4MMdEf3YRSk", "OqFSck1sLjk",
    )),
    Christmas("christmas", R.string.mood_christmas, listOf(
        "iiiBXqh4pGY", "HXdQkUO3PYE", "HmHF6d4QlPE", "GJxVUuUgMe8", "0QM6QCnPXK8",
        "WM7dlrHRLhA", "AWKzr6n0ea0", "jUpU4dgG8u8", "4aQeiAR3M5w", "UEmggfQF_do",
    )),
    NewYear("new-year", R.string.mood_new_year, listOf(
        "z_68rcRkdog", "JOWpFV-6vak", "zI7-N1LDIo8", "n5jGyFDxLfM", "JV3CsPFKTWg",
        "U1dX8ysp_8I", "GSbwzLZvhno", "V_NNVG-ovb0", "y_hJHgiFazg",
    )),
    Thanksgiving("thanksgiving", R.string.mood_thanksgiving, listOf(
        "b_g5joepjz4", "Gfi_xcxDrN0", "b-UBiHM0ioE", "Sj8BYwLrmYg", "t6F6WhLc05c",
        "xZqaF8ZEzho", "LY6lv9r8xtw", "Yz89CJy0Y-E", "1DD7l3W0pZs",
    )),
    Dogs("dogs", R.string.mood_dogs, listOf(
        "4-XPlXE1Q2o", "WhNScdJI6F8", "f9Q97buhGjw", "3Z9r0blNEcY", "iucW5evsuLE",
        "qKxczUzKeRM", "vdPP1_jveeQ",
    )),
    Cats("cats", R.string.mood_cats, listOf(
        "bdkzmnKE6b8", "iKAewWqera8", "HONyzsodqiE", "oM6viZXunm0", "oV8vtpepyGY",
        "u5UXqm4tFSE", "wq7GFJ4cXZk", "CxX1O0oZec4",
    )),
    Horses("horses", R.string.mood_horses, listOf(
        "KliFN5I_ims", "DZWlxrnQXtk", "iikEpgWHzqI", "7rKUuuZdVR8", "uYqUADvLmSE",
        "ux9OU8oXsc4", "55R4ZZwqgWs", "Dyma1hUqgo4", "sRbr6dkSysE", "T1hOPrEgH_M",
    )),
    Rain("rain", R.string.mood_rain, listOf(
        "iLs04Z6uBqU", "vsIJhebJFQg", "1HcEkN_290Q", "49fErPmYx_Q", "cjrZwn7JQvc",
        "GErzDyMAP48", "k3tSYxXMisk", "hBGbt2CRDpA", "xGWjtWV8hQE", "yszGZwvLNvM",
    )),
    Ocean("ocean", R.string.mood_ocean, listOf(
        "DhT_yf7cTO4", "OOq2Fs58dcE", "PJ2nSADO5jI", "E-lbpHIkaTo", "xhqsgyC9Hwk",
        "6g2WIe-nN1o", "c5LLEnxjFkU", "MNGI-cLjT9w", "ZlRfRktP5Pg", "g7l3Q6cS_Qs",
    )),
    Forest("forest", R.string.mood_forest, listOf(
        "Qg5IYSiYh64", "0xHLQFLxbss", "VxJEI_1R8jY", "ssUSEPlielk", "fVcjaq8szSQ",
        "JI70V6UoC50", "Zk0Kh9Qxkxg", "hScqgBhhL_U", "bJqKN9Q2pR4", "fQRNsr9pdGU",
    )),
    Aurora("aurora", R.string.mood_aurora, listOf(
        "g4XVFIRcfa0", "T75IKSXVXlc", "p0-A9EWoMl4", "el-dfMpmOhs", "zyuC-C1trfA",
        "ncSljkJ7Y3M", "77HsHkOEnUI", "MCs0rYrX0_Y",
    )),
    Snow("snow", R.string.mood_snow, listOf(
        "vseq57FDxVQ", "cmq_9pxYFDs", "PKAT-tevvlk", "v4G6hAimtF0", "zFLdnQbW37Q",
        "Gp-7I2eX-uY", "QbK97O5hOsA", "yCmUAYTFmQQ", "7D2FAa8OYdE", "qJ_ftfSxWvo",
    )),
    Birds("birds", R.string.mood_birds, listOf(
        "GWYlRk637LI", "sJrxD77pEgM", "XnmgbZdcRl4", "2Oy4Fy8vIgw", "Z9TQUfPSqks",
        "UHy2DidjiBE", "sNSUAHO49Q8", "o5qImpBxzrI", "58EV6JdIPPE", "yBZRuh8Ywj8",
    ));

    companion object {
        fun fromId(id: String): Mood? = entries.firstOrNull { it.id == id }
    }
}

@Composable
internal fun MoodPicker(
    initialQuery: String,
    onSelect: (Mood) -> Unit,
    onSearchResults: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Keep the search at the top while the TV keyboard covers the lower grid rows.
        PositionDialogAboveKeyboard(resizeForKeyboard = false)
        Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(.88f)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsTitle(stringResource(R.string.mood_selector))
                val focus = initialFocus()
                MoodSearchInput(
                    onResults = onSearchResults,
                    initialQuery = initialQuery,
                    searchModifier = if (initialQuery.isNotBlank()) Modifier.focusRequester(focus) else Modifier,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 290.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(Mood.entries, key = Mood::id) { mood ->
                        val tile = Modifier.fillMaxWidth()
                        val modifier = if (initialQuery.isBlank() && mood == Mood.entries.first()) tile.focusRequester(focus) else tile
                        SettingsControl({ onSelect(mood) }, modifier, filled = true) { MoodTileContent(mood) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MoodSearchDialog(
    initialQuery: String,
    onSaveQuery: suspend (String) -> Unit,
    onResults: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PositionDialogAboveKeyboard()
        Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(.66f)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsTitle(stringResource(R.string.mood_search))
                val focus = initialFocus()
                MoodSearchInput(
                    onResults = onResults,
                    initialQuery = initialQuery,
                    inputModifier = Modifier.focusRequester(focus),
                    onSaveQuery = onSaveQuery,
                    onSaved = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun MoodSearchInput(
    onResults: (List<String>) -> Unit,
    initialQuery: String,
    inputModifier: Modifier = Modifier,
    searchModifier: Modifier = Modifier,
    onSaveQuery: (suspend (String) -> Unit)? = null,
    onSaved: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf(initialQuery.take(120)) }
    var focused by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<Int?>(null) }
    fun search() {
        if (query.isBlank() || searching) return
        val submittedQuery = query.trim()
        keyboard?.hide()
        searching = true
        status = R.string.mood_search_loading
        scope.launch {
            try {
                try {
                    onSaveQuery?.invoke(submittedQuery)
                } catch (_: IOException) {
                    status = R.string.mood_search_save_failed
                    return@launch
                }
                val videos = MoodVideoSearch.search(submittedQuery)
                if (videos.isEmpty()) status = R.string.mood_search_empty else onResults(videos)
            } catch (_: IOException) {
                status = R.string.mood_search_unavailable
            } finally {
                searching = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White)
            BasicTextField(
                value = query,
                onValueChange = {
                    query = it.take(120)
                    status = null
                },
                modifier = Modifier.weight(1f)
                    .then(inputModifier)
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { event ->
                        if (event.key != Key.DirectionCenter || searching) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyUp) keyboard?.show()
                        true
                    }
                    .settingsFieldFrame(focused),
                readOnly = searching,
                singleLine = true,
                textStyle = textStyle,
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                decorationBox = { field ->
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            Text(stringResource(R.string.mood_search_hint), color = Color.White.copy(alpha = .65f))
                        }
                        field()
                    }
                },
            )
            SettingsButton(
                onClick = ::search,
                modifier = searchModifier,
                enabled = query.isNotBlank() && !searching,
            ) {
                Text(stringResource(R.string.icon_pick_search_hint))
            }
            if (onSaveQuery != null) {
                SettingsButton(
                    onClick = {
                        val submittedQuery = query.trim()
                        keyboard?.hide()
                        searching = true
                        scope.launch {
                            try {
                                onSaveQuery(submittedQuery)
                                onSaved()
                            } catch (_: IOException) {
                                status = R.string.mood_search_save_failed
                            } finally {
                                searching = false
                            }
                        }
                    },
                    enabled = !searching,
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
        status?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun MoodTileContent(mood: Mood) {
    val (icon, accent) = when (mood) {
        Mood.Fireplace -> AppIcons.MoodFireplace to Color(0xFFFFA15C)
        Mood.Aquarium -> AppIcons.MoodAquarium to Color(0xFF70D8EF)
        Mood.Christmas -> AppIcons.MoodChristmas to Color(0xFF8BDB8F)
        Mood.NewYear -> AppIcons.MoodNewYear to Color(0xFFE5B6FF)
        Mood.Thanksgiving -> AppIcons.MoodThanksgiving to Color(0xFFF1BF67)
        Mood.Dogs -> AppIcons.MoodDogs to Color(0xFFCFB69D)
        Mood.Cats -> AppIcons.MoodCats to Color(0xFFF0A4C1)
        Mood.Horses -> AppIcons.MoodHorses to Color(0xFFD8A071)
        Mood.Rain -> AppIcons.MoodRain to Color(0xFF8DBCE8)
        Mood.Ocean -> AppIcons.MoodOcean to Color(0xFF60D8CF)
        Mood.Forest -> AppIcons.MoodForest to Color(0xFFA4D679)
        Mood.Aurora -> AppIcons.MoodAurora to Color(0xFF79E7AC)
        Mood.Snow -> AppIcons.WeatherSnow to Color(0xFFB9E5FF)
        Mood.Birds -> AppIcons.MoodBirds to Color(0xFFF7CF65)
    }
    val background = if (LocalContentColor.current.luminance() > .5f) accent.copy(alpha = .18f) else Color(0xFF28333E)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 11.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = accent)
        }
        Text(stringResource(mood.label), style = MaterialTheme.typography.titleSmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun MoodPlayback(videos: List<String>, muted: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var position by remember(videos) { mutableIntStateOf(0) }
    var failures by remember(videos) { mutableIntStateOf(0) }
    var playbackAttempt by remember(videos) { mutableIntStateOf(0) }
    var playing by remember(videos) { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(false) }
    var showDots by remember(videos) { mutableStateOf(true) }
    LaunchedEffect(videos, playbackAttempt, resumed) {
        showDots = resumed
        if (resumed) {
            snapshotFlow { playing }.first { it }
            delay(10_000)
            showDots = false
        }
    }
    fun advance(direction: Int) {
        playing = false
        position = (position + direction).mod(videos.size)
        playbackAttempt++
    }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            resumed = true
            try {
                awaitCancellation()
            } finally {
                resumed = false
                playing = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window, playing, resumed) {
            val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            if (playing && resumed) window?.addFlags(flag)
            onDispose { window?.clearFlags(flag) }
        }
        val focus = initialFocus()
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    val direction = when (event.key) {
                        Key.DirectionLeft -> if (rtl) 1 else -1
                        Key.DirectionRight -> if (rtl) -1 else 1
                        else -> return@onPreviewKeyEvent false
                    }
                    if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0 && videos.size > 1) {
                        failures = 0
                        advance(direction)
                    }
                    true
                }
                .focusable(),
        ) {
            if (resumed) key(playbackAttempt) {
                YouTubePreview(
                    videoId = videos[position], muted = muted, subtitleLanguage = null,
                    artwork = null, coverBrush = null, inline = true,
                    onPlaying = {}, onPlaybackChanged = { playing = it },
                    onFinished = { completed ->
                        failures = if (completed) 0 else failures + 1
                        if (failures >= videos.size) {
                            Actions.toast(context, context.getString(R.string.mood_playback_unavailable))
                            onDismiss()
                        } else advance(1)
                    },
                )
            }
            AnimatedVisibility(
                visible = showDots,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = androidx.compose.animation.EnterTransition.None,
                exit = fadeOut(tween(180)),
            ) {
                // The WebView supplies the live video under the glass, independent of the launcher wallpaper.
                PreviewPageDots(position, videos.size, sampleBackdrop = false)
            }
        }
    }
}
