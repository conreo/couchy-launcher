package com.conreo.couchytv.ui

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.AppRepository
import com.conreo.couchytv.data.BuiltinAerials
import com.conreo.couchytv.data.DATE_FORMATS
import com.conreo.couchytv.data.GLASS_STYLE_LIQUID
import com.conreo.couchytv.data.WeatherRepository
import com.conreo.couchytv.data.WeatherRequest
import com.conreo.couchytv.data.WeatherData
import com.conreo.couchytv.data.WEATHER_DISPLAY_ICON
import com.conreo.couchytv.data.WIDGET_HEIGHTS_DP
import com.conreo.couchytv.data.WidgetBackground
import com.conreo.couchytv.data.localWallpaperPhotos
import com.conreo.couchytv.data.localWallpaperVideos
import com.conreo.couchytv.data.LAYOUT_CAROUSEL
import com.conreo.couchytv.data.LAYOUT_FIXED_DOCK
import com.conreo.couchytv.data.isDockLayout
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.SmbProfiles
import com.conreo.couchytv.data.TopShelf
import com.conreo.couchytv.data.TopShelfArtwork
import com.conreo.couchytv.data.WallpaperThumbnails
import com.conreo.couchytv.data.appsInDockOrder
import com.conreo.couchytv.data.isSmbWallpaper
import com.conreo.couchytv.data.resolveGlassStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun WizardHomePreview(
    config: LauncherConfig, apps: List<AppEntry>, step: WizardStage, isAppLocked: (String) -> Boolean,
) {
    val contentStep = step == WizardStage.Content
    val showDemoBackdrops = contentStep && config.appContentPreviewEnabled
    val context = LocalContext.current
    val accent = ACCENTS[config.accent.coerceIn(ACCENTS.indices)].color
    val dock = config.layout.isDockLayout()
    val rows = remember(config, apps) { AppRepository.categorize(apps, config).filter { it.second.isNotEmpty() } }
    val dockApps = remember(rows, config.dockOrder) { appsInDockOrder(rows, config.dockOrder) }
    val focusedApp = (if (dock) dockApps.firstOrNull() else rows.firstOrNull()?.second?.firstOrNull())
        ?.takeUnless { isAppLocked(it.pkg) }
    val liveArt by produceState<ImageBitmap?>(null, contentStep, config.appContentPreviewEnabled, focusedApp?.pkg) {
        value = null
        if (contentStep) return@produceState
        val app = focusedApp ?: return@produceState
        if (!config.appContentPreviewEnabled || !TopShelf.hasPermission(context)) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                val program = TopShelf.programs(context, app.pkg, includeTrailers = false, includeFallback = true, maxSlides = 1).firstOrNull()
                program?.let { TopShelfArtwork.load(context, app.pkg, it, config.appContentPreviewTmdbCredential.takeIf(String::isNotBlank))?.asImageBitmap() }
            } catch (error: CancellationException) { throw error }
            catch (_: Exception) { null }
        }
    }
    val art = liveArt.takeUnless { contentStep }
    val media by rememberWizardWallpaper(config)
    val video by produceState<String?>(null, config.useBuiltinAerials, config.builtinSource, config.aerialQuality,
        config.useVideoWallpaper, config.videoUri, config.videoUris, config.videoFolderUri, config.indexedVideoFiles, config.smbSetup) {
        value = null
        value = withContext(Dispatchers.IO) {
            try {
                when {
                    config.useBuiltinAerials -> BuiltinAerials.load(context, config.builtinSource, config.aerialQuality).firstOrNull()
                    config.useVideoWallpaper -> config.localWallpaperVideos(context).firstOrNull()
                    else -> null
                }
            } catch (failure: CancellationException) { throw failure }
            catch (_: Exception) { null }
        }
    }
    val request = WeatherRequest.from(config)
    val weather by produceState<WeatherData?>(null, request) {
        value = request?.let { withContext(Dispatchers.IO) { WeatherRepository.fetch(context.applicationContext, it).data } }
    }
    val wallpaper = WALLPAPERS[config.wallpaper.coerceIn(WALLPAPERS.indices)].brush()
    val scrim = remember(config.scrimMode, config.glassTintPercent) {
        dimmingBrush(config.scrimMode, config.glassTintPercent)
    }
    val liquidGlass = resolveGlassStyle(config.glassStyle) == GLASS_STYLE_LIQUID
    val cue = when (step) {
        WizardStage.Layout -> R.string.view_mode
        WizardStage.Wallpaper -> R.string.item_wallpaper
        WizardStage.Apps -> R.string.menu_reorder
        WizardStage.Status -> R.string.item_statusbar
        WizardStage.Weather -> R.string.item_weather
        WizardStage.Content -> R.string.app_content_preview
        WizardStage.SmartHome -> R.string.smart_home
        WizardStage.Widgets -> R.string.widgets
        else -> R.string.wizard_review_backup
    }
    val shape = RoundedCornerShape(14.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.wizard_home_preview), style = MaterialTheme.typography.titleMedium)
        BoxWithConstraints(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape)
                .background(wallpaper)
                .border(if (step == WizardStage.Wallpaper) 2.dp else 1.dp, accent, shape),
        ) {
            val previewWidth = maxWidth
            val screenWidth = LocalConfiguration.current.screenWidthDp
            val realWidth = screenWidth.dp / uiScaleFactor(config.uiScale, screenWidth)
            val previewScale = (previewWidth.value / realWidth.value).coerceIn(.15f, 1f)
            val gap = GAP_SIZES[config.spacing.coerceIn(GAP_SIZES.indices)]
            val card = iconCardWidth(config.iconScale, config.layout, realWidth, gap)
            val (columns, horizontalGap) = if (dock) fitDockRow(realWidth, card, gap)
                else fitRow(realWidth - GroupedAppsSideInset * 2, card, gap)
            val count = columns.coerceAtLeast(1)
            val padding = 9.dp
            val smallGap = horizontalGap * previewScale
            val rowGap = gap * previewScale
            val cardWidth = (card * previewScale)
                .coerceAtMost((previewWidth - padding * 2 - smallGap * (count - 1)) / count)
                .coerceAtLeast(1.dp)
            val corner = CORNER_RADII[config.cornerRadius.coerceIn(CORNER_RADII.indices)] * previewScale
            val ring = APP_FOCUS_RING_WIDTHS[config.focusRingWidth.coerceIn(APP_FOCUS_RING_WIDTHS.indices)]
            val selectedVideo = video
            when {
                showDemoBackdrops -> WizardContentPreviewBackdrops()
                art != null -> Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                selectedVideo != null -> VideoWallpaper(
                    selectedVideo, coverBrush = wallpaper, glassActive = false, coverArtwork = media,
                    remoteCache = config.useBuiltinAerials, useTextureSurface = true,
                )
                else -> media?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            scrim?.let { Box(Modifier.fillMaxSize().background(it)) }
            Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (config.showStatusBar || step in listOf(WizardStage.Status, WizardStage.Weather, WizardStage.SmartHome)) {
                    val highlight = step in listOf(WizardStage.Status, WizardStage.Weather, WizardStage.SmartHome)
                    val tray = RoundedCornerShape(12.dp)
                    Row(
                        Modifier.align(Alignment.End)
                            .then(if (config.statusBarGlass) {
                                Modifier.launcherGlass(12.dp, GlassPanel.Status, liquidGlass, config.glassTintPercent)
                            } else Modifier)
                            .border(if (highlight) 2.dp else 0.dp, if (highlight) accent else Color.Transparent, tray)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (config.weatherEnabled) {
                            val current = weather
                            Icon(current?.let { weatherIconFor(it.kind, it.isDay) } ?: AppIcons.WeatherPartlyCloudy, null, Modifier.size(13.dp))
                            val reading = if (current != null) weatherDisplayText(current, config.weatherDisplay)
                            else config.weatherCityLabel.takeIf { config.weatherDisplay != WEATHER_DISPLAY_ICON }
                            if (!reading.isNullOrBlank()) Text(
                                reading, Modifier.weight(.35f, fill = false), fontSize = 10.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (config.showTvInputs) Icon(AppIcons.TvInputs, null, Modifier.size(13.dp))
                        if (config.showVpnButton) Icon(AppIcons.Vpn, null, Modifier.size(13.dp))
                        if (config.showMoodButton) Icon(AppIcons.Mood, null, Modifier.size(13.dp))
                        Icon(AppIcons.Wifi, null, Modifier.size(13.dp))
                        if (config.homeAssistant.enabled) Icon(AppIcons.Home, null, Modifier.size(13.dp))
                        Icon(AppIcons.Gear, null, Modifier.size(13.dp))
                        val datePattern = DATE_FORMATS.getOrElse(config.dateFormat) { "" }
                        if (datePattern.isNotEmpty() && previewWidth >= 270.dp) {
                            Text(remember(context, datePattern) {
                                java.text.SimpleDateFormat(datePattern, context.resources.configuration.locales[0]).format(java.util.Date())
                            }, fontSize = 10.sp, maxLines = 1)
                        }
                        val clock = if (config.h24) "HH:mm" else "h:mm a"
                        Text(remember(clock, context) {
                            java.text.SimpleDateFormat(clock, context.resources.configuration.locales[0]).format(java.util.Date())
                        }, fontSize = 10.sp, maxLines = 1)
                    }
                }
                if (!dock || config.widgets.belowTray) {
                    PreviewWidgets(config, accent, step == WizardStage.Widgets, previewScale, liquidGlass)
                }
                if (dock || config.layout == LAYOUT_CAROUSEL) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                if (dock && !config.widgets.belowTray) {
                    PreviewWidgets(config, accent, step == WizardStage.Widgets, previewScale, liquidGlass)
                }
                val highlightApps = step == WizardStage.Layout || step == WizardStage.Apps
                val appShape = RoundedCornerShape(9.dp)
                val showAppsButton = config.layout == LAYOUT_FIXED_DOCK && config.fixedDockShowsApps
                val panelPadding = DockPanelPadding * previewScale
                Column(
                    (if (showAppsButton) Modifier.align(Alignment.CenterHorizontally) else Modifier.fillMaxWidth())
                        .then(if (dock) {
                            Modifier.launcherGlass(9.dp, GlassPanel.Dock, liquidGlass, config.glassTintPercent)
                        } else Modifier)
                        .border(if (highlightApps) 2.dp else 0.dp, if (highlightApps) accent else Color.Transparent, appShape),
                    verticalArrangement = Arrangement.spacedBy(rowGap),
                ) {
                    val dockCapacity = if (showAppsButton) count - 1 else count
                    val previewRows = if (dock) listOf("" to dockApps.take(dockCapacity)) else rows.take(2).map { (category, members) ->
                        category.name to members.take(count)
                    }
                    previewRows.forEach { (section, members) ->
                        if (section.isNotBlank() && config.showCategoryNames) Text(
                            section, Modifier.padding(horizontal = 4.dp), fontSize = 11.sp, maxLines = 1,
                        )
                        Row(
                            modifier = if (showAppsButton) {
                                Modifier.padding(panelPadding)
                            } else Modifier,
                            horizontalArrangement = Arrangement.spacedBy(smallGap),
                        ) {
                            CompositionLocalProvider(LocalCornerRadius provides corner) {
                                members.forEachIndexed { index, app ->
                                    val modifier = Modifier.focusProperties { canFocus = false }
                                    AppCard(
                                        app, isMoving = false, isHidden = app.pkg in config.hidden, accent = accent,
                                        focusRingWidth = config.focusRingWidth, cardWidth = cardWidth,
                                        showLabel = config.showAppLabels,
                                        modifier = if (step == WizardStage.Layout && index == 0 && app == focusedApp) {
                                            modifier.border(ring * previewScale, accent, SmoothCornerShape(corner))
                                        } else modifier,
                                        onLaunch = {}, onLongPress = null,
                                    )
                                }
                                if (showAppsButton) {
                                    FixedDockAppsSeparator(cardWidth)
                                    FixedDockAppsTile(cardWidth)
                                }
                            }
                        }
                    }
                }
                if (config.layout == LAYOUT_FIXED_DOCK && !config.fixedDockShowsApps && dockApps.size > count) {
                    val bottomSpace = fixedDockBottomPeekSpace(cardWidth)
                    Box(Modifier.fillMaxWidth().height(bottomSpace)) {
                        CompositionLocalProvider(LocalCornerRadius provides corner) {
                            FixedDockPeek(
                                dockApps.drop(count).take(count), cardWidth, smallGap, config.glassTintPercent,
                                fixedDockPeekHeight(cardWidth, config.fixedDockOverflowPercent).coerceAtMost(bottomSpace),
                                above = false,
                            )
                        }
                    }
                }
                if (config.layout == LAYOUT_CAROUSEL) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
            if (config.appContentPreviewTrailers && art != null) {
                Icon(AppIcons.Play, null, Modifier.align(Alignment.Center).size(30.dp))
            }
        }
        Text(stringResource(cue), style = MaterialTheme.typography.labelMedium, color = accent)
    }
}

@Composable
private fun PreviewWidgets(
    config: LauncherConfig, accent: Color, highlight: Boolean, previewScale: Float, liquidGlass: Boolean,
) {
    val widgets = config.widgets
    if (!widgets.enabled || (!widgets.hasWidgets && !highlight)) return
    val slotHeight = (WIDGET_HEIGHTS_DP[widgets.heightIndex] * previewScale).dp
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier.fillMaxWidth().launcherGlass(
            8.dp, GlassPanel.Widgets, widgets.background.usesLiquidGlass(liquidGlass),
            widgets.glassTintPercent.takeIf { widgets.background == WidgetBackground.Transparent } ?: config.glassTintPercent,
        )
            .border(if (highlight) 2.dp else 0.dp, if (highlight) accent else Color.Transparent, shape).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val rows = widgets.visibleSlots.chunked(widgets.columnCount)
        for (row in rows.filter { it.any { entry -> entry != null } || highlight }) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { entry ->
                    Box(Modifier.weight(1f).heightIn(min = slotHeight)
                        .background(Color.White.copy(alpha = .10f), shape).padding(3.dp),
                        contentAlignment = Alignment.Center) {
                        Text(stringResource(entry?.kind?.label ?: R.string.widget_empty),
                            fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberWizardWallpaper(config: LauncherConfig): androidx.compose.runtime.State<ImageBitmap?> {
    val context = LocalContext.current
    val thumbnails = remember { WallpaperThumbnails() }
    val photo = config.useCustomWallpaper
    return produceState<ImageBitmap?>(null, config.photoFiles, config.photoFolderUri, config.smbSetup, photo) {
        value = null
        if (!photo) return@produceState
        val source = withContext(Dispatchers.IO) {
            try { config.localWallpaperPhotos(context).firstOrNull() }
            catch (failure: CancellationException) { throw failure }
            catch (_: Exception) { null }
        } ?: return@produceState
        val remote = isSmbWallpaper(source)
        val profile = if (remote) withContext(Dispatchers.IO) {
            runCatching { SmbProfiles.matching(context, config.smbSetup) }.getOrNull()
        } else null
        value = thumbnails.load(context, source, if (remote) null else Uri.parse(source), photo, profile)?.asImageBitmap()
    }
}
