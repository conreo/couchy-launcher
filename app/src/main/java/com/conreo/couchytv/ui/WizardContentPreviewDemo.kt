package com.conreo.couchytv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.conreo.couchytv.R
import kotlinx.coroutines.delay

private val DemoBackdrops = listOf(
    R.drawable.wizard_preview_bunny,
    R.drawable.wizard_preview_sintel,
    R.drawable.wizard_preview_steel,
)

@Composable
internal fun WizardContentPreviewBackdrops() {
    var slide by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(7_000L)
                slide = (slide + 1) % DemoBackdrops.size
            }
        }
    }
    Crossfade(DemoBackdrops[slide], Modifier.fillMaxSize(), tween(450), label = "Wizard backdrop") { backdrop ->
        Image(painterResource(backdrop), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}
