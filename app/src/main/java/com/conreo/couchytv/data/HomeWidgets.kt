package com.conreo.couchytv.data

import kotlinx.serialization.Serializable
import okhttp3.HttpUrl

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
enum class WidgetKind {
    WeatherNow, WeatherHourly, WeatherDaily, Network, TopShelf, SmartHome, HomeCamera, Photos, Vpn,
    // Kept for decoding installations and backups that predate the combined widget.
    HomeScene,
}

@Serializable
data class WidgetSpec(
    val kind: WidgetKind,
    val target: String = "",
    val scene: WidgetScene? = null,
    val homeDevices: WidgetHomeDevices? = null,
    val camera: WidgetCamera? = null,
)

@Serializable
data class WidgetCamera(val entityId: String, val name: String, val server: String) {
    internal fun isValid(): Boolean =
        isHomeCamera(entityId) && name.isNotBlank() && name.length <= 150 && homeAssistantUrl(server) != null

    internal fun matches(client: HomeAssistant): Boolean = homeAssistantUrl(server) == client.server
}

@Serializable
data class WidgetHomeDevices(val server: String, val entityIds: Set<String>) {
    internal fun isValid(): Boolean = homeAssistantUrl(server) != null &&
        entityIds.size in 1..MAX_HOME_FAVORITES && entityIds.all(::supportedHomeEntity)
}

internal fun WidgetSpec.homeDeviceIds(
    server: HttpUrl, favorites: Set<String>, limit: Int = MAX_HOME_FAVORITES,
): Set<String> {
    val selection = homeDevices
    val ids = when {
        selection == null -> favorites
        homeAssistantUrl(selection.server) == server -> selection.entityIds
        else -> emptySet()
    }
    return ids.asSequence().filter { it in favorites && !isHomeCamera(it) }.take(limit).toSet()
}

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
    val enabled: Boolean = true,
) {
    internal val rowCount get() = rows.coerceIn(1, MAX_WIDGET_ROWS)
    internal val columnCount get() = columns.coerceIn(1, MAX_WIDGET_COLUMNS)
    internal val heightIndex get() = height.coerceIn(WIDGET_HEIGHTS_DP.indices)
    internal fun slot(row: Int, column: Int) = row * MAX_WIDGET_COLUMNS + column
    internal val visibleSlots get() = (0 until rowCount).flatMap { row ->
        (0 until columnCount).map { column -> slots[slot(row, column)] }
    }
    internal val hasWidgets get() = enabled && visibleSlots.any { it != null }
}

internal fun LauncherConfig.withUnifiedSceneWidgets(): LauncherConfig {
    if (widgets.slots.values.none { it.kind == WidgetKind.HomeScene }) return this
    val server = homeAssistantUrl(homeAssistant.server)
    val favorites = homeAssistant.favorites.toMutableSet()
    val converted = widgets.slots.mapNotNull { (slot, spec) ->
        if (spec.kind != WidgetKind.HomeScene) return@mapNotNull slot to spec
        val scene = spec.scene?.takeIf(WidgetScene::isValid) ?: return@mapNotNull null
        if (homeAssistantUrl(scene.server) == server) favorites.add(scene.entityId)
        slot to WidgetSpec(
            WidgetKind.SmartHome,
            homeDevices = WidgetHomeDevices(scene.server, setOf(scene.entityId)),
        )
    }.toMap()
    return copy(homeAssistant = homeAssistant.copy(favorites = favorites), widgets = widgets.copy(slots = converted))
}

internal data class WidgetReorderEdit(val config: HomeWidgetConfig, val slot: Int)

internal fun HomeWidgetConfig.moveWidget(slot: Int, direction: ReorderDirection): WidgetReorderEdit? {
    val widget = slots[slot] ?: return null
    val row = slot / MAX_WIDGET_COLUMNS
    val column = slot % MAX_WIDGET_COLUMNS
    if (row !in 0 until rowCount || column !in 0 until columnCount) return null
    val (targetRow, targetColumn) = when (direction) {
        ReorderDirection.Start -> row to column - 1
        ReorderDirection.End -> row to column + 1
        ReorderDirection.Up -> row - 1 to column
        ReorderDirection.Down -> row + 1 to column
    }
    if (targetRow !in 0 until rowCount || targetColumn !in 0 until columnCount) return null
    val target = slot(targetRow, targetColumn)
    val next = slots.toMutableMap()
    val displaced = next.put(target, widget)
    if (displaced == null) next.remove(slot) else next[slot] = displaced
    return WidgetReorderEdit(copy(slots = next), target)
}

internal fun HomeWidgetConfig.applyWidgetReorder(original: HomeWidgetConfig, reordered: HomeWidgetConfig): HomeWidgetConfig {
    val moved = (original.slots.keys + reordered.slots.keys).filter { original.slots[it] != reordered.slots[it] }
    if (moved.isEmpty() || moved.any {
            it / MAX_WIDGET_COLUMNS !in 0 until rowCount || it % MAX_WIDGET_COLUMNS !in 0 until columnCount ||
                slots[it] != original.slots[it]
        }) return this
    return copy(slots = (slots - moved.toSet()) + reordered.slots.filterKeys { it in moved })
}

internal const val VPN_WIDGET_SYSTEM = "system-vpn"

internal fun WidgetSpec.vpnPackage(statusBarVpnApp: String): String = when (target) {
    "" -> statusBarVpnApp
    VPN_WIDGET_SYSTEM -> ""
    else -> target
}

internal val HomeWidgetConfig.needsIndexedPhotoAccess: Boolean
    get() = visibleSlots.any { it?.kind == WidgetKind.Photos && isIndexedWallpaperFolder(it.target) }
