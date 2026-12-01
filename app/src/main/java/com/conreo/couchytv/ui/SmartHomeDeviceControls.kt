package com.conreo.couchytv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.HomeEntity
import com.conreo.couchytv.data.HomeHvacMode
import com.conreo.couchytv.data.HomeTemperatureControl
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val lightAmber = Color(0xFFFFD25D)
private val heatOrange = Color(0xFFFFA266)
private val coolBlue = Color(0xFF81CFFF)

internal fun homeDeviceAccent(entity: HomeEntity): Color = when (entity.domain) {
    "light" -> lightAmber
    "climate" -> when (entity.hvacAction) {
        "heating", "preheating" -> heatOrange
        "cooling" -> coolBlue
        else -> when (entity.state) {
            "heat" -> heatOrange
            "cool" -> coolBlue
            else -> Color(0xFFD4BCFF)
        }
    }
    "switch" -> Color(0xFF8AE0BB)
    "fan" -> coolBlue
    "cover" -> Color(0xFFD4BCFF)
    "scene" -> Color(0xFFF4A9D0)
    else -> Color(0xFF95DADD)
}

@Composable
internal fun HomeThermostatDialog(
    entity: HomeEntity,
    busy: Boolean,
    failed: Boolean,
    connected: Boolean,
    onDismiss: () -> Unit,
    onAdjust: (Double) -> Unit,
    onAdjustRange: (Double, Double) -> Unit,
    onMode: (HomeHvacMode) -> Unit,
) {
    val range = entity.temperatureRange
    val single = entity.temperatureControl.takeIf { range == null }
    var requestedRange by remember(entity.id, entity.state) { mutableStateOf<Pair<Double, Double>?>(null) }
    var requestedTarget by remember(entity.id, entity.state) { mutableStateOf<Double?>(null) }
    var chooseMode by remember { mutableStateOf(false) }
    LaunchedEffect(busy, range, single) {
        if (!busy) {
            requestedRange = null
            requestedTarget = null
        }
    }
    val confirmedRange = range?.let { it.heat.target to it.cool.target }
    val (low, high) = requestedRange ?: confirmedRange ?: (null to null)
    val setpoint = requestedTarget ?: single?.target
    fun adjustRange(heat: Boolean, value: Double) {
        val current = requestedRange ?: confirmedRange ?: return
        val next = if (heat) minOf(value, current.second) to current.second
            else current.first to maxOf(value, current.first)
        if (next != current) {
            requestedRange = next
            onAdjustRange(next.first, next.second)
        }
    }
    val modes = entity.hvacModes
    val mode = HomeHvacMode.entries.find { it.wireValue == entity.state }
    val singleLabel = when (mode) {
        HomeHvacMode.Heat -> R.string.smart_home_heat
        HomeHvacMode.Cool -> R.string.smart_home_cool
        else -> R.string.smart_home_target_temperature
    }
    val color = homeDeviceAccent(entity)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.width(530.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(entity.displayName, style = MaterialTheme.typography.titleLarge,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                val targetFocus = initialFocus()
                val modeFocus = if (range == null && single == null) Modifier.focusRequester(targetFocus) else Modifier
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    TemperatureGauge(entity, single ?: range?.heat, setpoint, low, high, color)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (range != null && low != null && high != null) {
                            val heatControl = range.heat.copy(max = minOf(range.heat.max, high))
                            val coolControl = range.cool.copy(min = maxOf(range.cool.min, low))
                            TemperatureTarget(
                                R.string.smart_home_heat, low, entity.temperatureUnit, heatOrange, heatControl,
                                connected, Modifier.focusRequester(targetFocus),
                            ) { adjustRange(heat = true, value = it) }
                            TemperatureTarget(
                                R.string.smart_home_cool, high, entity.temperatureUnit, coolBlue, coolControl, connected,
                            ) { adjustRange(heat = false, value = it) }
                        } else if (single != null && setpoint != null) {
                            TemperatureTarget(
                                singleLabel, setpoint, entity.temperatureUnit, color, single,
                                connected, Modifier.focusRequester(targetFocus),
                            ) { value ->
                                if (value != (requestedTarget ?: single.target)) {
                                    requestedTarget = value
                                    onAdjust(value)
                                }
                            }
                        }
                        if (modes.isNotEmpty()) {
                            SettingsItem(
                                onClick = { if (!busy) chooseMode = true }, modifier = modeFocus, enabled = connected,
                                headlineContent = { Text(stringResource(R.string.smart_home_climate_mode)) },
                                trailingContent = { Text(mode?.let { homeHvacModeLabel(it) } ?: entity.reading) },
                            )
                        }
                        if (single == null && range == null && entity.available) {
                            entity.targetLow?.let { Text(homeTemperatureText(it, entity.temperatureUnit), color = heatOrange) }
                            entity.targetHigh?.let { Text(homeTemperatureText(it, entity.temperatureUnit), color = coolBlue) }
                            entity.targetTemperature?.let { Text(homeTemperatureText(it, entity.temperatureUnit)) }
                        }
                    }
                }
                if (failed || !connected) {
                    Text(stringResource(if (failed) R.string.smart_home_action_failed else R.string.smart_home_unavailable))
                }
            }
        }
    }
    if (chooseMode) {
        val modeEntries = modes.map { option ->
            MenuEntry(homeHvacModeLabel(option), if (option == mode) AppIcons.Check else AppIcons.Gear) {
                chooseMode = false
                if (option != mode) onMode(option)
            }
        }
        MenuDialog(stringResource(R.string.smart_home_climate_mode), modeEntries, onDismiss = { chooseMode = false })
    }
}

@Composable
private fun homeHvacModeLabel(mode: HomeHvacMode): String = when (mode) {
    HomeHvacMode.Off -> stringResource(R.string.off)
    HomeHvacMode.Heat -> stringResource(R.string.smart_home_heat)
    HomeHvacMode.Cool -> stringResource(R.string.smart_home_cool)
    HomeHvacMode.HeatCool -> stringResource(R.string.smart_home_heat) + " / " + stringResource(R.string.smart_home_cool)
    HomeHvacMode.Auto -> stringResource(R.string.scale_auto)
}

@Composable
private fun TemperatureTarget(
    label: Int, value: Double, unit: String, color: Color, control: HomeTemperatureControl,
    enabled: Boolean, focus: Modifier = Modifier, onAdjust: (Double) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(14.dp)
    val labelText = stringResource(label)
    val valueText = homeTemperatureText(value, unit)
    val span = control.max - control.min
    val fraction = if (span > 0) ((value - control.min) / span).coerceIn(0.0, 1.0).toFloat() else 0f
    Column(
        focus.fillMaxWidth()
            .background(color.copy(alpha = if (focused) .21f else .12f), shape)
            .border(2.dp, if (focused) color else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .onHorizontalAdjustment(rtl) { direction -> onAdjust(control.adjust(value, direction)) }
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), control.min.toFloat()..control.max.toFloat())
                if (enabled) setProgress { newValue ->
                    val steps = ((newValue.toDouble() - value) / control.step).roundToInt()
                    onAdjust(control.adjust(value, steps))
                    true
                }
            }
            .focusable(enabled = enabled)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(labelText, modifier = Modifier.weight(1f), color = color, style = MaterialTheme.typography.labelMedium)
            Text(valueText, style = MaterialTheme.typography.titleMedium)
        }
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val radius = 6.dp.toPx()
            val start = Offset(if (rtl) size.width - radius else radius, center.y)
            val end = Offset(if (rtl) radius else size.width - radius, center.y)
            val thumb = Offset(start.x + (end.x - start.x) * fraction, center.y)
            val thickness = 4.dp.toPx()
            drawLine(color.copy(alpha = .25f), start, end, thickness, StrokeCap.Round)
            if (fraction > 0) drawLine(color, start, thumb, thickness, StrokeCap.Round)
            drawCircle(color, radius, thumb)
        }
    }
}

@Composable
private fun TemperatureGauge(
    entity: HomeEntity, scale: HomeTemperatureControl?, single: Double?, low: Double?, high: Double?, color: Color,
) {
    Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
        val track = MaterialTheme.colorScheme.onSurface.copy(alpha = .14f)
        Canvas(Modifier.size(180.dp)) {
            val thickness = 8.dp.toPx()
            val inset = thickness / 2 + 6.dp.toPx()
            val circle = Size(size.width - 2 * inset, size.height - 2 * inset)
            fun arc(tint: Color, start: Float, sweep: Float) {
                if (sweep > 0) drawArc(tint, start, sweep, false, Offset(inset, inset), circle, style = Stroke(thickness, cap = StrokeCap.Round))
            }
            fun fraction(value: Double) = scale?.let { ((value - it.min) / (it.max - it.min)).coerceIn(0.0, 1.0).toFloat() } ?: 0f
            fun marker(value: Double, tint: Color) {
                val angle = ((150f + 240f * fraction(value)) * Math.PI / 180).toFloat()
                val position = center + Offset(cos(angle) * circle.width / 2, sin(angle) * circle.height / 2)
                drawCircle(tint, thickness * .72f, position)
                drawCircle(Color.White, thickness * .30f, position)
            }
            arc(track, 150f, 240f)
            if (low != null && high != null) {
                arc(heatOrange, 150f, 240f * fraction(low))
                arc(coolBlue, 150f + 240f * fraction(high), 240f * (1f - fraction(high)))
                marker(low, heatOrange)
                marker(high, coolBlue)
            } else if (single != null) {
                arc(color, 150f, 240f * fraction(single))
                marker(single, color)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HomeDeviceIcon(entity, Modifier.size(23.dp), color)
            entity.currentTemperature?.let {
                Text(stringResource(R.string.smart_home_current_temperature), style = MaterialTheme.typography.labelMedium)
                Text(homeTemperatureText(it, entity.temperatureUnit), style = MaterialTheme.typography.headlineSmall)
            }
            entity.currentHumidity?.let { Text(homePercentText(it.toInt()), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
internal fun HomeBrightnessDialog(
    entity: HomeEntity, busy: Boolean, failed: Boolean, connected: Boolean,
    onDismiss: () -> Unit, onAdjust: (Int) -> Unit, onToggle: () -> Unit,
) {
    val confirmed = entity.brightnessPercent
    var requested by remember(entity.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(busy, failed, connected, confirmed, requested) {
        if (!busy && requested != null) {
            if (connected && !failed && requested != confirmed) {
                // Let slower lights report their new level during the next state refresh.
                delay(8_000)
            }
            requested = null
        }
    }
    val sliderLevel = requested ?: confirmed
    fun adjust(percent: Int) {
        if (percent == (requested ?: confirmed)) return
        requested = percent
        onAdjust(percent)
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.width(350.dp).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsTitle(entity.displayName)
                HomeDeviceIcon(entity, Modifier.size(33.dp), lightAmber)
                Text(confirmed?.let(::homePercentText) ?: stringResource(R.string.smart_home_unavailable),
                    style = MaterialTheme.typography.headlineMedium)
                var sliderFocused by remember { mutableStateOf(false) }
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val trackShape = RoundedCornerShape(12.dp)
                Row(
                    Modifier.fillMaxWidth()
                        .border(2.dp, if (sliderFocused) lightAmber else Color.Transparent, trackShape)
                        .onFocusChanged { sliderFocused = it.isFocused }
                        .onHorizontalAdjustment(rtl) { direction ->
                            val current = requested ?: confirmed
                            val percent = if (direction > 0) ((current ?: 0) / 10 + 1) * 10
                                else ((current ?: 100) - 1) / 10 * 10
                            adjust(percent.coerceIn(0, 100))
                        }
                        .semantics {
                            progressBarRangeInfo = ProgressBarRangeInfo((sliderLevel ?: 0).toFloat(), 0f..100f, 9)
                            setProgress { value ->
                                if (!connected) false else {
                                    adjust((Math.round(value / 10f) * 10).coerceIn(0, 100))
                                    true
                                }
                            }
                        }
                        .focusable(enabled = connected)
                        .padding(horizontal = 8.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeat(10) { step ->
                        val lit = (sliderLevel ?: 0) >= (step + 1) * 10
                        Box(Modifier.weight(1f).height(10.dp).background(lightAmber.copy(alpha = if (lit) 1f else .16f), CircleShape))
                    }
                }
                SettingsButton(onClick = {
                    if (!busy) {
                        requested = null
                        onToggle()
                    }
                }, enabled = connected, modifier = Modifier.focusRequester(initialFocus())) {
                    Icon(AppIcons.Power, stringResource(if (entity.isOn) R.string.off else R.string.smart_home_on),
                        Modifier.size(24.dp))
                }
                if (failed) Text(stringResource(R.string.smart_home_action_failed))
            }
        }
    }
}

private fun Modifier.onHorizontalAdjustment(rtl: Boolean, onStep: (Int) -> Unit): Modifier =
    onPreviewKeyEvent { event ->
        if (event.key != Key.DirectionLeft && event.key != Key.DirectionRight) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            onStep(if ((event.key == Key.DirectionRight) != rtl) 1 else -1)
        }
        true
    }
