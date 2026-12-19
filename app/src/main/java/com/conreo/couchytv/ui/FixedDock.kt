package com.conreo.couchytv.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.FIXED_DOCK_OVERFLOW_LEVELS
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.fixedDockOverflowIndex
import com.conreo.couchytv.data.glassTintAlpha
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

internal val HomeLayoutLabels = listOf(R.string.mode_carousel, R.string.mode_grid, R.string.mode_dock, R.string.mode_fixed_dock)

@Composable
internal fun FixedDockAppsSeparator(cardWidth: Dp) {
    Spacer(
        Modifier.width(2.dp).height(cardWidth * 9f / 16f)
            .background(Color.White.copy(alpha = .35f)),
    )
}

@Composable
internal fun FixedDockAppsTile(
    cardWidth: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val height = cardWidth * 9f / 16f
    val glyphWidth = height * .64f
    val squareSize = glyphWidth / 4
    val squareRadius = LocalCornerRadius.current * (squareSize / height)
    val squareShape = remember(squareRadius) { SmoothCornerShape(squareRadius) }
    val label = stringResource(R.string.cat_all_apps)
    var focused by remember { mutableStateOf(false) }
    val focusScale by animateFloatAsState(
        targetValue = if (focused) APP_CARD_FOCUSED_SCALE else 1f,
        label = "Fixed dock Apps focus scale",
    )
    Box(
        Modifier.width(glyphWidth).height(height)
            .then(modifier)
            .semantics { contentDescription = label }
            .then(
                if (onClick != null) {
                    Modifier.onFocusChanged { focused = it.isFocused }
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick,
                        )
                } else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val tint = Color.White.copy(alpha = if (focused || onClick == null) 1f else .75f)
        Column(
            Modifier.size(glyphWidth).graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            },
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            repeat(3) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    repeat(3) {
                        Box(Modifier.size(squareSize).background(tint, squareShape))
                    }
                }
            }
        }
    }
}

@Composable
internal fun FixedDockArea(
    modifier: Modifier,
    apps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    cardWidth: Dp,
    gap: Dp,
    intro: Boolean,
    page: Int,
    onPage: (Int) -> Unit,
    firstAppModifier: Modifier,
    uninstallFocus: UninstallFocus?,
    widgets: (@Composable () -> Unit)?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    BoxWithConstraints(modifier) {
        val (columns, spacing) = fitDockRow(maxWidth, cardWidth, gap)
        val rows = remember(apps, columns) { apps.chunked(columns) }
        val currentPage = page.coerceIn(0, rows.lastIndex.coerceAtLeast(0))
        val active = rows.getOrNull(currentPage).orEmpty()
        val width = cardWidth * columns + spacing * (columns - 1)
        val height = cardWidth * 9f / 16f
        val previewSpace = (maxHeight - height - DockPanelPadding * 2 - gap * 2).coerceAtLeast(0.dp)
        // Match the regular dock's bottom clearance regardless of the overflow setting.
        val bottomSpace = fixedDockBottomPeekSpace(cardWidth).coerceAtMost(previewSpace)
        val peekHeight = fixedDockPeekHeight(cardWidth, config.fixedDockOverflowPercent)
        val topPeekHeight = peekHeight.coerceAtMost(previewSpace - bottomSpace)
        val bottomPeekHeight = peekHeight.coerceAtMost(bottomSpace)
        var focusColumn by remember { mutableIntStateOf(0) }
        val selectedColumn = focusColumn.coerceAtMost(active.lastIndex.coerceAtLeast(0))

        LaunchedEffect(page, currentPage) {
            if (page != currentPage) onPage(currentPage)
        }
        LaunchedEffect(uninstallFocus, apps, columns, currentPage, intro) {
            val target = uninstallFocus ?: return@LaunchedEffect
            if (!intro) return@LaunchedEffect
            val index = apps.indexOfFirst { it.pkg == target.position.packageName }
            if (index < 0) return@LaunchedEffect
            focusColumn = index % columns
            val targetPage = index / columns
            if (currentPage != targetPage) onPage(targetPage) else target.request()
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (widgets == null) Spacer(Modifier.weight(1f))
            else Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { widgets() }
            if (intro && active.isNotEmpty()) {
                FixedDockTrack(
                    page = currentPage,
                    rowCount = rows.size,
                    rowWidth = width,
                    cardHeight = height,
                    spacing = spacing,
                    gap = gap,
                    topPeek = topPeekHeight,
                    bottomPeek = bottomPeekHeight,
                    bottomSpace = bottomSpace,
                    tintPercent = config.glassTintPercent,
                ) { row, interactive ->
                    rows.getOrNull(row).orEmpty().forEachIndexed { index, app ->
                        key(app.pkg) {
                            val first = if (interactive && row == 0 && index == 0) firstAppModifier else Modifier
                            var focused by remember { mutableStateOf(false) }
                            val targetFocus = if (uninstallFocus == null && interactive && index == selectedColumn) {
                                val requester = remember { FocusRequester() }
                                LaunchedEffect(requester) {
                                    // Allow the incoming tile to attach and confirm it owns focus.
                                    repeat(6) {
                                        withFrameNanos {}
                                        if (focused) return@LaunchedEffect
                                        runCatching { requester.requestFocus() }
                                    }
                                }
                                Modifier.focusRequester(requester)
                            } else Modifier
                            AppCard(
                                app, isMoving = false, isHidden = app.pkg in config.hidden, accent = accent,
                                focusRingWidth = config.focusRingWidth, cardWidth = cardWidth, showLabel = config.showAppLabels,
                                modifier = first.then(targetFocus)
                                    .then(if (interactive) uninstallFocus?.modifierFor(app.pkg) ?: Modifier else Modifier)
                                    .onFocusChanged { focused = it.isFocused }
                                    // Keep focus in the dock while the incoming row is attaching.
                                    .focusProperties { canFocus = interactive || focused }
                                    .onPreviewKeyEvent { event ->
                                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        val direction = when (event.key) {
                                            Key.DirectionUp -> -1
                                            Key.DirectionDown -> 1
                                            else -> return@onPreviewKeyEvent false
                                        }
                                        if (!interactive) return@onPreviewKeyEvent true
                                        val target = row + direction
                                        if (target < 0) return@onPreviewKeyEvent false
                                        if (target in rows.indices) {
                                            focusColumn = index
                                            onPage(target)
                                        }
                                        true
                                    },
                                onLaunch = { if (interactive) onLaunch(app) },
                                onLongPress = if (interactive) ({ onMenu(app) }) else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A single track moves through the stationary glass and the two faded edges. */
@Composable
private fun FixedDockTrack(
    page: Int,
    rowCount: Int,
    rowWidth: Dp,
    cardHeight: Dp,
    spacing: Dp,
    gap: Dp,
    topPeek: Dp,
    bottomPeek: Dp,
    bottomSpace: Dp,
    tintPercent: Int,
    content: @Composable RowScope.(page: Int, interactive: Boolean) -> Unit,
) {
    val padding = DockPanelPadding
    val panelWidth = rowWidth + padding * 2
    val panelHeight = cardHeight + padding * 2
    val panelTop = if (rowCount > 1) topPeek + gap else 0.dp
    val bottomStart = panelTop + panelHeight + gap
    val trackHeight = bottomStart + if (rowCount > 1) bottomSpace else 0.dp
    val pitch = cardHeight + padding + gap
    val transition = updateTransition(page, label = "fixedDockPage")
    val position = transition.animateFloat(
        transitionSpec = { if (abs(targetState - initialState) > 1) snap() else tween(240) },
        label = "fixedDockPosition",
    ) { it.toFloat() }
    val visibleRows by remember(position) {
        derivedStateOf {
            (floor(position.value).toInt() - 1)..(ceil(position.value).toInt() + 1)
        }
    }

    Box(Modifier.width(panelWidth).height(trackHeight)) {
        Box(
            Modifier.offset(y = panelTop).fillMaxWidth().height(panelHeight)
                .launcherGlass(LocalCornerRadius.current + 14.dp, GlassPanel.Dock),
        )
        val trackWidth = Modifier.fillMaxWidth()
        val rowsModifier = if (rowCount == 1) {
            trackWidth.height(panelHeight).clipToBounds()
        } else {
            trackWidth.height(bottomStart + bottomPeek).clipToBounds()
                .fixedDockEdgeFade(topPeek, bottomStart, bottomPeek, tintPercent)
        }
        Box(rowsModifier) {
            // Compose the destination before it reaches the dock so D-pad focus can move to it.
            (visibleRows + page).distinct().filter { it in 0 until rowCount }.forEach { row ->
                key(row) {
                    Row(
                        Modifier.offset {
                            IntOffset(0, ((panelTop + padding).toPx() + pitch.toPx() * (row - position.value)).roundToInt())
                        }.padding(horizontal = padding),
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { content(row, row == page) }
                }
            }
        }
    }
}

private fun Modifier.fixedDockEdgeFade(topPeek: Dp, bottomStart: Dp, bottomPeek: Dp, tintPercent: Int): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val topHeight = topPeek.toPx()
        val bottomTop = bottomStart.toPx().coerceAtMost(size.height)
        val tint = Color.Black.copy(alpha = glassTintAlpha(tintPercent))
        // Mask the entire measured layer so a fractional preview height cannot leave an unmasked last pixel.
        val fade = Brush.verticalGradient(
            0f to if (topHeight > 0f) Color.Transparent else Color.Black,
            (topHeight / size.height).coerceIn(0f, 1f) to Color.Black,
            (bottomTop / size.height).coerceIn(0f, 1f) to Color.Black,
            1f to if (bottomPeek > 0.dp) Color.Transparent else Color.Black,
            endY = size.height.coerceAtLeast(1f),
        )
        onDrawWithContent {
            drawContent()
            if (topHeight > 0f) drawRect(tint, size = Size(size.width, topHeight), blendMode = BlendMode.SrcAtop)
            if (bottomPeek > 0.dp) {
                drawRect(
                    tint, topLeft = Offset(0f, bottomTop), size = Size(size.width, size.height - bottomTop),
                    blendMode = BlendMode.SrcAtop,
                )
            }
            drawRect(fade, blendMode = BlendMode.DstIn)
        }
    }

internal fun fixedDockBottomPeekSpace(cardWidth: Dp): Dp =
    cardWidth * 9f / 16f * DockBottomPeekFraction

internal fun fixedDockPeekHeight(cardWidth: Dp, percent: Int): Dp =
    cardWidth * 9f / 16f * (FIXED_DOCK_OVERFLOW_LEVELS[fixedDockOverflowIndex(percent)] / 100f)

@Composable
internal fun FixedDockPeek(
    apps: List<AppEntry>,
    cardWidth: Dp,
    gap: Dp,
    tintPercent: Int,
    peekHeight: Dp,
    above: Boolean,
) {
    if (apps.isEmpty() || peekHeight <= 0.dp) return
    val cardHeight = cardWidth * 9f / 16f
    val tint = Color.Black.copy(alpha = glassTintAlpha(tintPercent))
    val corner = LocalCornerRadius.current
    val shape = remember(corner) { SmoothCornerShape(corner) }
    val edge = if (above) Alignment.Bottom else Alignment.Top
    Row(
        Modifier.height(peekHeight).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val fade = if (above) Brush.verticalGradient(listOf(Color.Transparent, Color.Black))
                    else Brush.verticalGradient(listOf(Color.Black, Color.Transparent))
                onDrawWithContent {
                    drawContent()
                    drawRect(fade, blendMode = BlendMode.DstIn)
                }
            },
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (app in apps) {
            Box(Modifier.width(cardWidth).height(peekHeight).clipToBounds()) {
                // Shape the full-size card before cropping its edge into the preview.
                val crop = Modifier.fillMaxWidth().wrapContentHeight(edge, unbounded = true)
                    .height(cardHeight).clip(shape).drawWithCache {
                        onDrawWithContent {
                            drawContent()
                            drawRect(tint)
                        }
                    }
                if (app.banner != null) Image(app.banner, null, crop, contentScale = ContentScale.Crop)
                else Box(crop.background(app.tile), contentAlignment = Alignment.Center) {
                    app.icon?.let { Image(it, null, Modifier.size(44.dp)) }
                }
            }
        }
    }
}
