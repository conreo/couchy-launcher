package com.conreo.couchytv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.GLASS_STYLE_LIQUID
import com.conreo.couchytv.data.LAYOUT_CAROUSEL
import com.conreo.couchytv.data.LAYOUT_DOCK
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.resolveGlassStyle
import kotlinx.coroutines.delay

private val DemoBackdrops = listOf(
    R.drawable.wizard_preview_bunny,
    R.drawable.wizard_preview_sintel,
    R.drawable.wizard_preview_steel,
)

@Composable
internal fun WizardContentPreviewDemo(config: LauncherConfig) {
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
    val accent = ACCENTS[config.accent.coerceIn(ACCENTS.indices)].color
    val shape = RoundedCornerShape(14.dp)
    val dock = config.layout == LAYOUT_DOCK
    val liquidGlass = resolveGlassStyle(config.glassStyle) == GLASS_STYLE_LIQUID
    val scrim = remember(config.scrimMode, config.glassTintPercent) {
        dimmingBrush(config.scrimMode, config.glassTintPercent)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.wizard_home_preview), style = MaterialTheme.typography.titleMedium)
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape)
                .border(2.dp, accent, shape),
        ) {
            Crossfade(DemoBackdrops[slide], Modifier.fillMaxSize(), tween(450), label = "Wizard backdrop") { backdrop ->
                Image(painterResource(backdrop), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            scrim?.let { Box(Modifier.fillMaxSize().background(it)) }
            if (config.showStatusBar) {
                Row(
                    Modifier.align(Alignment.TopEnd).padding(8.dp)
                        .then(if (config.statusBarGlass) {
                            Modifier.launcherGlass(10.dp, GlassPanel.Status, liquidGlass, config.glassTintPercent)
                        } else Modifier)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(AppIcons.Wifi, null, Modifier.size(12.dp), tint = Color.White)
                    Icon(AppIcons.Gear, null, Modifier.size(12.dp), tint = Color.White)
                    Text(if (config.h24) "20:30" else "8:30 PM", fontSize = 10.sp, color = Color.White)
                }
            }
            val appsAlignment = when (config.layout) {
                LAYOUT_DOCK -> Alignment.BottomCenter
                LAYOUT_CAROUSEL -> Alignment.Center
                else -> Alignment.TopCenter
            }
            val appShape = RoundedCornerShape(5.dp)
            val ring = APP_FOCUS_RING_WIDTHS[config.focusRingWidth.coerceIn(APP_FOCUS_RING_WIDTHS.indices)]
            Row(
                Modifier.align(appsAlignment)
                    .padding(start = 9.dp, end = 9.dp, top = 31.dp, bottom = 18.dp)
                    .fillMaxWidth()
                    .then(if (dock) {
                        Modifier.launcherGlass(9.dp, GlassPanel.Dock, liquidGlass, config.glassTintPercent)
                    } else Modifier)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    Modifier.weight(1f).aspectRatio(16f / 9f).background(Color(0xFF151515), appShape)
                        .border(ring, accent, appShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Netflix", color = Color(0xFFFF303A), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                listOf(
                    AppIcons.Play to Color(0xFF79445C),
                    AppIcons.Apps to Color(0xFF275665),
                    AppIcons.Gear to Color(0xFF425074),
                ).forEach { (icon, color) ->
                    Box(
                        Modifier.weight(1f).aspectRatio(16f / 9f).background(color, appShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, null, Modifier.size(16.dp), tint = Color.White)
                    }
                }
            }
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                    .background(Color.Black.copy(alpha = .52f), CircleShape)
                    .padding(horizontal = 5.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                repeat(DemoBackdrops.size) { index ->
                    Box(Modifier.size(4.dp).background(Color.White.copy(alpha = if (index == slide) 1f else .52f), CircleShape))
                }
            }
        }
        Text(stringResource(R.string.app_content_preview), style = MaterialTheme.typography.labelMedium, color = accent)
    }
}
