package com.conreo.couchytv.data

import kotlinx.serialization.Serializable

internal const val MAX_WIDGET_ROWS = 3
internal const val MAX_WIDGET_COLUMNS = 4
internal val WIDGET_HEIGHTS_DP = listOf(84, 112, 140)

@Serializable
enum class WidgetBackground {
    Display, Liquid, Transparent;

    internal fun usesLiquidGlass(launcherLiquidGlass: Boolean): Boolean = when (this) {
        Display -> launcherLiquidGlass
        Liquid -> true
        Transparent -> false
    }
}

@Serializable
enum class WidgetTextSize { Small, Medium, Large }

@Serializable
enum class WidgetKind { WeatherNow, WeatherHourly, WeatherDaily, Network, TopShelf, SmartHome, Photos, Vpn, HomeScene }

@Serializable
data class WidgetSpec(
    val kind: WidgetKind,
    val target: String = "",
    val scene: WidgetScene? = null,
)

@Serializable
data class WidgetScene(val entityId: String, val name: String, val server: String) {
    internal fun isValid(): Boolean =
        isHomeScene(entityId) && name.isNotBlank() && name.length <= 200 && homeAssistantUrl(server) != null
}

@Serializable
data class HomeWidgetConfig(
    val rows: Int = 1,
    val columns: Int = 3,
    val height: Int = 1,
    val belowTray: Boolean = false,
    val slots: Map<Int, WidgetSpec> = emptyMap(),
    val background: WidgetBackground = WidgetBackground.Display,
    val glassTintPercent: Int = DEFAULT_GLASS_TINT_PERCENT,
    val textColor: Int = 0,
    val textSize: WidgetTextSize = WidgetTextSize.Medium,
) {
    internal val rowCount get() = rows.coerceIn(1, MAX_WIDGET_ROWS)
    internal val columnCount get() = columns.coerceIn(1, MAX_WIDGET_COLUMNS)
    internal val heightIndex get() = height.coerceIn(WIDGET_HEIGHTS_DP.indices)
    internal fun slot(row: Int, column: Int) = row * MAX_WIDGET_COLUMNS + column
    internal val visibleSlots get() = (0 until rowCount).flatMap { row ->
        (0 until columnCount).map { column -> slots[slot(row, column)] }
    }
    internal val hasWidgets get() = visibleSlots.any { it != null }
}

internal const val VPN_WIDGET_SYSTEM = "system-vpn"

internal fun WidgetSpec.vpnPackage(statusBarVpnApp: String): String = when (target) {
    "" -> statusBarVpnApp
    VPN_WIDGET_SYSTEM -> ""
    else -> target
}

internal val HomeWidgetConfig.needsIndexedPhotoAccess: Boolean
    get() = visibleSlots.any { it?.kind == WidgetKind.Photos && isIndexedWallpaperFolder(it.target) }
