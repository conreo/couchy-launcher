package com.conreo.couchytv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.compose.foundation.BorderStroke
import com.conreo.couchytv.data.AppEntry

// Recreate the artwork draw nodes after Android dismisses a screensaver.
// Keep focusable controls and cached bitmaps outside the keyed content.
internal fun Modifier.trackBetaArtworkDraw(layer: String, generation: Int): Modifier =
    if (!com.conreo.couchytv.data.BetaDiagnostics.enabled) this else drawWithContent {
        drawContent()
        com.conreo.couchytv.data.BetaDiagnostics.artworkDrawn(layer, generation, size.width.toInt(), size.height.toInt())
    }

internal val LocalHomeArtworkGeneration = compositionLocalOf { 0 }

/** One immutable shader shared by every fallback tile. */
private val AppCardSheen = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = 0.10f),
        Color.Transparent,
        Color.Black.copy(alpha = 0.14f),
    )
)

internal val APP_FOCUS_RING_WIDTHS = listOf(2.dp, 3.dp, 4.dp)
internal const val APP_CARD_FOCUSED_SCALE = 1.06f

@Composable
fun AppCard(
    app: AppEntry,
    isMoving: Boolean,
    isHidden: Boolean,
    accent: Color,
    focusRingWidth: Int,
    cardWidth: androidx.compose.ui.unit.Dp = 190.dp,
    showLabel: Boolean = true,
    modifier: Modifier = Modifier,
    onLaunch: () -> Unit,
    onLongPress: (() -> Unit)?,
) {
    // Long-press handling. The launcher must never do BOTH actions, and the
    // trap is that releasing OK after a hold still arrives as a normal click
    // on the Surface (its own built-in handler) — which launched the app
    // behind the freshly opened menu. So instead of fighting the key events,
    // we detect the hold ourselves and then SUPPRESS the click that follows
    // it, using a short time window that expires on its own (a sticky flag
    // would eat the next legitimate press, since the release is delivered to
    // the menu's window and never comes back to this card).
    val corner = LocalCornerRadius.current
    val cardShape = remember(corner) { SmoothCornerShape(corner) }
    // Keep the non-composable style objects stable. On a 2017 TV this removes
    // avoidable allocations from the hottest navigation path.
    val cardColors = ClickableSurfaceDefaults.colors(
        containerColor = app.tile,
        focusedContainerColor = app.tile,
        contentColor = Color.White,
        focusedContentColor = Color.White,
    )
    val cardScale = remember { ClickableSurfaceDefaults.scale(focusedScale = APP_CARD_FOCUSED_SCALE) }
    val cardGlow = remember {
        ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = Color.Black.copy(alpha = 0.45f),
                elevation = 4.dp,
            )
        )
    }
    val ringWidth = APP_FOCUS_RING_WIDTHS[focusRingWidth.coerceIn(APP_FOCUS_RING_WIDTHS.indices)]
    val cardBorder = ClickableSurfaceDefaults.border(
        focusedBorder = Border(
            BorderStroke(if (isMoving) ringWidth + 1.dp else ringWidth, accent),
            shape = cardShape,
        )
    )
    val press = remember { TvTilePress() }

    val reportFocus = LocalAppContentPreviewFocus.current
    val focusModifier = if (reportFocus == null) Modifier else {
        val previewFocus = remember(app.pkg) { AppPreviewFocus(app.pkg) }
        DisposableEffect(reportFocus, previewFocus) {
            onDispose { reportFocus(previewFocus, false) }
        }
        Modifier.focusRequester(previewFocus.requester)
            .onFocusChanged { reportFocus(previewFocus, it.isFocused) }
    }

    // Focus: the card grows a touch, lifts on a soft tight shadow, and gains a
    // thin accent ring — crisp to read across a room.
    Surface(
        onClick = { press.click(onLaunch) },
        onLongClick = onLongPress?.let { { press.longClick(it) } },
        modifier = modifier.then(focusModifier).then(press.keyHandler(onLongPress)).width(cardWidth),
        shape = ClickableSurfaceDefaults.shape(cardShape),
        colors = cardColors,
        scale = cardScale,
        glow = cardGlow,
        border = cardBorder,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            val generation = LocalHomeArtworkGeneration.current
            key(generation) {
                if (app.banner != null) {
                    Image(
                        bitmap = app.banner,
                        contentDescription = app.label,
                        contentScale = ContentScale.Crop,
                        // The TV Surface already owns the focus transform layer. A
                        // second graphicsLayer here duplicated compositor work for
                        // every banner and consumed scarce layer memory.
                        modifier = Modifier.fillMaxSize().trackBetaArtworkDraw("app-banner", generation),
                    )
                } else {
                    // Banner-less apps: give the flat tile depth with a subtle sheen
                    // (light top, dark bottom) so it sits next to real banners.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(AppCardSheen)
                    )
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (app.icon != null) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp).trackBetaArtworkDraw("app-icon", generation),
                                )
                            }
                        }
                        if (showLabel) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (isHidden) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f))
                )
            }
            if (isMoving) ReorderChevrons(Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun ReorderChevrons(modifier: Modifier) {
    Canvas(modifier) {
        val arm = (size.minDimension * 0.065f).coerceIn(5.dp.toPx(), 9.dp.toPx())
        val inset = arm + 4.dp.toPx()
        val chevrons = listOf(
            Offset(center.x, inset) to Offset(0f, -1f),
            Offset(size.width - inset, center.y) to Offset(1f, 0f),
            Offset(center.x, size.height - inset) to Offset(0f, 1f),
            Offset(inset, center.y) to Offset(-1f, 0f),
        )
        for ((tip, direction) in chevrons) {
            val wing = Offset(-direction.y, direction.x) * arm
            val base = tip - direction * arm
            val path = Path().apply {
                moveTo(base.x + wing.x, base.y + wing.y)
                lineTo(tip.x, tip.y)
                lineTo(base.x - wing.x, base.y - wing.y)
            }
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(path, Color.Black.copy(alpha = 0.8f), style = Stroke(width = 6.dp.toPx(), cap = stroke.cap, join = stroke.join))
            drawPath(path, Color.White, style = stroke)
        }
    }
}

/** Some TV remotes report an OK hold as repeated key-down events. */
internal class TvTilePress {
    private var downAt = 0L
    private var lastKeyDown = 0L
    private var longPressAt = -1_000L

    fun click(onClick: () -> Unit) {
        if (SystemClock.uptimeMillis() - longPressAt > 1_000L) onClick()
    }

    fun longClick(onLongClick: () -> Unit) {
        longPressAt = SystemClock.uptimeMillis()
        onLongClick()
    }

    fun keyHandler(onLongClick: (() -> Unit)?): Modifier {
        if (onLongClick == null) return Modifier
        return Modifier.onPreviewKeyEvent { event ->
            val select = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
            if (!select) return@onPreviewKeyEvent false
            if (event.type != KeyEventType.KeyDown) {
                lastKeyDown = 0L
                return@onPreviewKeyEvent false
            }
            val now = SystemClock.uptimeMillis()
            if (lastKeyDown == 0L || now - lastKeyDown > 300L) {
                downAt = now
                lastKeyDown = now
                return@onPreviewKeyEvent false
            }
            lastKeyDown = now
            if (now - longPressAt > 1_000L && now - downAt >= 450L) longClick(onLongClick)
            true
        }
    }
}
