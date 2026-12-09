package com.conreo.couchytv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items as roomItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.HomeAssistant
import com.conreo.couchytv.data.HomeAssistantAuthException
import com.conreo.couchytv.data.HomeAssistantConfig
import com.conreo.couchytv.data.HomeAssistantCredentials
import com.conreo.couchytv.data.HomeAssistantPairing
import com.conreo.couchytv.data.HomeCameraWorkflow
import com.conreo.couchytv.data.HomeCoverAction
import com.conreo.couchytv.data.HomeEntity
import com.conreo.couchytv.data.IconLibrary
import com.conreo.couchytv.data.MAX_HOME_FAVORITES
import com.conreo.couchytv.data.homeAssistantUrl
import com.conreo.couchytv.data.isHomeScene
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import java.text.NumberFormat

@Composable
internal fun rememberHomeAssistant(server: String, revision: Int): HomeAssistant? {
    val context = LocalContext.current.applicationContext
    return key(server, revision) {
        val client by produceState<HomeAssistant?>(null, context) {
            val url = homeAssistantUrl(server) ?: return@produceState
            value = withContext(Dispatchers.IO) {
                runCatching { HomeAssistantCredentials.read(context, url) }.getOrNull()
                    ?.let { HomeAssistant(url, it) }
            }
        }
        client
    }
}

@Composable
internal fun SmartHomeSettings(
    config: HomeAssistantConfig, store: ConfigStore, onCredentialsChanged: () -> Unit, wizard: Boolean = false,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    val client = rememberHomeAssistant(config.server, revision)
    val server = remember(config.server) { homeAssistantUrl(config.server) }
    var edit by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf<HttpUrl?>(null) }
    var favoritePicker by remember { mutableStateOf<HomeFavoritePicker?>(null) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun changed() {
        revision++
        onCredentialsChanged()
    }
    var showCameraWorkflow by remember { mutableStateOf(false) }
    if (showCameraWorkflow) {
        CameraPreviewWorkflowSettings(client, config.cameraWorkflow, config.favorites, onChange = { transform ->
            scope.launch {
                store.update { current ->
                    val home = current.homeAssistant
                    current.copy(homeAssistant = home.copy(cameraWorkflow = transform(home.cameraWorkflow)))
                }
            }
        }, onBack = { showCameraWorkflow = false })
        return
    }
    val controls: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        if (!wizard) SettingsTitle(stringResource(R.string.smart_home))
        val focus = initialFocus()
        SettingsItem(
            modifier = Modifier.focusRequester(focus),
            enabled = !busy,
            onClick = { edit = true },
            headlineContent = { Text(stringResource(R.string.smart_home_server)) },
            supportingContent = { Text(config.server.ifEmpty { "http://homeassistant.local:8123" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingContent = { Icon(AppIcons.Link, null) },
        )
        SettingsItem(
            enabled = server != null && !busy,
            onClick = { status = null; qr = server },
            headlineContent = { Text(stringResource(R.string.smart_home_pair)) },
            supportingContent = { Text(stringResource(status ?: R.string.smart_home_pair_help)) },
            leadingContent = { Icon(AppIcons.Home, null) },
        )
        SettingsItem(
            enabled = client != null && !busy,
            onClick = { scope.launch { store.update { it.copy(homeAssistant = it.homeAssistant.copy(enabled = !it.homeAssistant.enabled)) } } },
            headlineContent = { Text(stringResource(R.string.smart_home_enable)) },
            trailingContent = { CheckMark(checked = config.enabled && client != null) },
        )
        SettingsItem(
            enabled = client != null && !busy,
            onClick = { favoritePicker = HomeFavoritePicker.Devices },
            headlineContent = { Text(stringResource(R.string.smart_home_favorites)) },
            supportingContent = { Text(stringResource(R.string.smart_home_favorites_help)) },
            leadingContent = { Icon(AppIcons.Apps, null) },
        )
        SettingsItem(
            enabled = client != null && !busy,
            onClick = { favoritePicker = HomeFavoritePicker.Scenes },
            headlineContent = { Text(stringResource(R.string.smart_home_favorite_scenes)) },
            leadingContent = { Icon(AppIcons.Bolt, null) },
        )
        if (!wizard) {
            SettingsItem(
                enabled = client != null && !busy,
                onClick = { showCameraWorkflow = true },
                headlineContent = { Text(stringResource(R.string.camera_preview_workflow)) },
                leadingContent = { Icon(AppIcons.Camera, null) },
            )
            SelectorRow(
                label = stringResource(R.string.smart_home_device_names),
                value = stringResource(if (config.includeRoomName) R.string.smart_home_room_and_device else R.string.smart_home_device_only),
                steps = 2,
                current = if (config.includeRoomName) 1 else 0,
                onSelect = { option ->
                    scope.launch { store.update { it.copy(homeAssistant = it.homeAssistant.copy(includeRoomName = option == 1)) } }
                },
            )
            SettingsItem(
                onClick = { scope.launch {
                    store.update { current ->
                        val home = current.homeAssistant
                        current.copy(homeAssistant = home.copy(groupOverlayByRoom = !home.groupOverlayByRoom))
                    }
                } },
                headlineContent = { Text(stringResource(R.string.smart_home_group_rooms)) },
                leadingContent = { Icon(AppIcons.Home, null) },
                trailingContent = { CheckMark(config.groupOverlayByRoom) },
            )
            if (client != null) {
                SettingsItem(
                    enabled = !busy,
                    onClick = { confirmDisconnect = true },
                    headlineContent = { Text(stringResource(R.string.smart_home_disconnect)) },
                    leadingContent = { Icon(AppIcons.Delete, null) },
                )
            }
        }
    }
    if (wizard) Column(verticalArrangement = Arrangement.spacedBy(SettingsRowGap), content = controls)
    else SettingsPage(content = controls)
    if (edit) {
        TextEntryDialog(
            title = stringResource(R.string.smart_home_server),
            initial = config.server,
            urlInput = true,
            positionAboveKeyboard = true,
            onDismiss = { edit = false },
            onSave = { input ->
                edit = false
                val url = homeAssistantUrl(input)
                if (url == null) status = R.string.smart_home_invalid_url
                else {
                    status = null
                    scope.launch {
                        store.update { current ->
                            if (current.homeAssistant.server == url.toString()) current
                            else current.copy(homeAssistant = current.homeAssistant.copy(
                                server = url.toString(), enabled = false, favorites = emptySet(), wasPaired = null,
                                cameraWorkflow = HomeCameraWorkflow(),
                            ))
                        }
                    }
                }
            },
        )
    }
    qr?.let { endpoint ->
        SmartHomePairDialog(endpoint, onDismiss = { qr = null }, onPaired = {
            qr = null
            changed()
            scope.launch {
                store.update { current ->
                    if (current.homeAssistant.server != endpoint.toString()) current
                    else current.copy(homeAssistant = current.homeAssistant.copy(enabled = if (wizard) current.homeAssistant.enabled else true, wasPaired = true))
                }
                status = R.string.smart_home_linked
                if (!wizard) favoritePicker = HomeFavoritePicker.Devices
            }
        })
    }
    val picker = favoritePicker
    if (picker != null && client != null) {
        HomeDevicesDialog(
            client, config.favorites, commandScope = scope,
            includeRoomName = picker == HomeFavoritePicker.Devices && config.includeRoomName,
            favoritePicker = picker, onDismiss = { favoritePicker = null },
        ) { entity ->
            scope.launch {
                store.update { current ->
                    val selected = current.homeAssistant.favorites
                    val favorites = if (entity.id in selected) selected - entity.id
                        else if (selected.size < MAX_HOME_FAVORITES) selected + entity.id else selected
                    current.copy(homeAssistant = current.homeAssistant.copy(favorites = favorites))
                }
            }
        }
    }
    if (confirmDisconnect && server != null) {
        MenuDialog(
            title = stringResource(R.string.smart_home_disconnect),
            onDismiss = { confirmDisconnect = false },
            entries = listOf(
                MenuEntry(stringResource(R.string.cancel), AppIcons.Back) { confirmDisconnect = false },
                MenuEntry(stringResource(R.string.smart_home_disconnect), AppIcons.Delete) {
                    confirmDisconnect = false
                    busy = true
                    scope.launch {
                        try {
                            store.update { it.copy(homeAssistant = it.homeAssistant.copy(enabled = false, wasPaired = false)) }
                            withContext(Dispatchers.IO) {
                                val saved = runCatching { HomeAssistantCredentials.read(context, server) }.getOrNull()
                                HomeAssistantCredentials.remove(context)
                                if (saved != null) runCatching { HomeAssistant.revoke(server, saved) }
                            }
                            changed()
                            status = null
                        } finally {
                            busy = false
                        }
                    }
                },
            ),
        )
    }
}

@Composable
internal fun SmartHomePairDialog(
    server: HttpUrl,
    onDismiss: () -> Unit,
    onPaired: () -> Unit,
    @androidx.annotation.StringRes dismissLabel: Int = R.string.cancel,
) {
    val context = LocalContext.current.applicationContext
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var failure by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(server) {
        try {
            val linked = withContext(Dispatchers.IO) {
                HomeAssistantPairing.open(context, server)?.use { pairing ->
                    val bitmap = encodeQrBitmap(pairing.signInUrl)
                    withContext(Dispatchers.Main) { image = bitmap }
                    val credential = pairing.await()
                    HomeAssistant(server, credential).entities()
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    HomeAssistantCredentials.save(context, credential)
                    true
                } ?: false
            }
            if (linked) onPaired() else failure = R.string.smart_home_local_network
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            image = null
            failure = R.string.smart_home_pair_failed
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(
                Modifier.width(430.dp).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.smart_home_pair), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(failure ?: R.string.smart_home_scan))
                image?.let { Image(it, stringResource(R.string.smart_home_pair), Modifier.size(218.dp)) }
                val focus = initialFocus()
                SettingsButton(onClick = onDismiss, modifier = Modifier.focusRequester(focus)) {
                    Text(stringResource(dismissLabel))
                }
            }
        }
    }
}

internal enum class HomeFavoritePicker(val label: Int) {
    Devices(R.string.smart_home_favorites),
    Scenes(R.string.smart_home_favorite_scenes),
}

@Composable
internal fun HomeDevicesDialog(
    client: HomeAssistant,
    favorites: Set<String>,
    commandScope: CoroutineScope,
    includeRoomName: Boolean,
    groupByRoom: Boolean = false,
    favoritePicker: HomeFavoritePicker? = null,
    onDismiss: () -> Unit,
    onDeviceChanged: () -> Unit = {},
    onEdit: (HomeEntity) -> Unit = {},
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val editFavorites = favoritePicker != null
    var entities by remember(client, includeRoomName, groupByRoom) { mutableStateOf<List<HomeEntity>?>(null) }
    var loadError by remember(client) { mutableStateOf<Int?>(null) }
    var commandError by remember { mutableStateOf(false) }
    var pending by remember(client) { mutableStateOf<String?>(null) }
    var commandJob by remember(client) { mutableStateOf<Job?>(null) }
    var dimmerDelay by remember(client) { mutableStateOf<Job?>(null) }
    var deviceControlId by remember(client) { mutableStateOf<String?>(null) }
    suspend fun fetch() {
        try {
            entities = client.entities(includeRoomName, loadRooms = includeRoomName || groupByRoom)
            loadError = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: HomeAssistantAuthException) {
            loadError = R.string.smart_home_auth_expired
        } catch (_: Exception) {
            loadError = R.string.smart_home_unavailable
        }
    }
    fun runCommand(
        entity: HomeEntity,
        queueAdjustment: Boolean = false,
        command: suspend () -> Unit,
    ) {
        val previous = commandJob
        if (pending != null && (!queueAdjustment || pending != entity.id)) return
        pending = entity.id
        commandError = false
        commandJob = commandScope.launch(start = CoroutineStart.LAZY) {
            previous?.join()
            try {
                command()
                commandError = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                commandError = true
            } finally {
                // Send queued slider steps in order before refreshing the device state.
                if (commandJob == coroutineContext[Job]) {
                    try {
                        fetch()
                        onDeviceChanged()
                    } finally {
                        if (commandJob == coroutineContext[Job]) pending = null
                    }
                }
            }
        }
        commandJob?.start()
    }
    fun stageDimmer(entity: HomeEntity, percent: Int) {
        dimmerDelay?.cancel()
        dimmerDelay = commandScope.launch {
            delay(300)
            runCommand(entity, queueAdjustment = true) { client.setLightBrightness(entity, percent) }
            dimmerDelay = null
        }
    }
    LaunchedEffect(client, includeRoomName, groupByRoom, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                if (pending == null) fetch()
                if (editFavorites || loadError == R.string.smart_home_auth_expired) break
                delay(if (loadError == null) 4_000 else 8_000)
            } while (true)
        }
    }
    val visible = entities.orEmpty().filter {
        when (favoritePicker) {
            HomeFavoritePicker.Devices -> !isHomeScene(it.id)
            HomeFavoritePicker.Scenes -> isHomeScene(it.id)
            null -> it.id in favorites
        }
    }
    val sensors = if (editFavorites) emptyList() else visible.filter(HomeEntity::isSensor)
    val controls = if (editFavorites) emptyList() else visible.filterNot(HomeEntity::isSensor)
    fun canControl(entity: HomeEntity) = loadError == null && entity.available
    val controlGroups = homeOverlayGroups(controls, groupByRoom)
    val firstControl = controlGroups.firstNotNullOfOrNull { (_, devices) ->
        devices.firstOrNull { canControl(it) || it.domain == "climate" }?.id
    }
    val openDevice: (HomeEntity) -> Unit = { entity ->
        if (pending == null && dimmerDelay == null) {
            if (entity.domain == "climate" || entity.isWindowCover || entity.supportsBrightness || entity.isCamera) {
                commandError = false
                deviceControlId = entity.id
            } else runCommand(entity) { client.operate(entity) }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(if (editFavorites) .84f else .91f).heightIn(max = 475.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsTitle(stringResource(favoritePicker?.label ?: R.string.smart_home))
                val status = loadError ?: when {
                    commandError -> R.string.smart_home_action_failed
                    entities == null -> R.string.smart_home_loading
                    visible.isEmpty() -> if (favoritePicker == HomeFavoritePicker.Scenes) R.string.widget_no_scenes else R.string.smart_home_empty
                    else -> null
                }
                if (status != null) Text(stringResource(status))
                if (editFavorites) {
                    HomeFavoriteGrid(visible, favorites, Modifier.weight(1f, fill = false), onToggle = onEdit)
                } else {
                    if (sensors.isNotEmpty()) HomeSensorPanel(sensors, loadError != null, groupByRoom)
                    val dashboard = Modifier.fillMaxWidth().weight(1f, fill = false)
                    val tile: @Composable (HomeEntity) -> Unit = { entity ->
                        HomeAccessoryTile(
                            entity, canControl(entity), pending == entity.id,
                            if (firstControl == entity.id) Modifier.focusRequester(initialFocus()) else Modifier,
                        ) { openDevice(entity) }
                    }
                    if (groupByRoom) {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Adaptive(252.dp),
                            modifier = dashboard,
                            verticalItemSpacing = 12.dp,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            roomItems(controlGroups, key = { (room, _) -> room.orEmpty() }) { (room, devices) ->
                                Column(
                                    Modifier.fillMaxWidth().background(
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = .055f), RoundedCornerShape(16.dp),
                                    ).padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    HomeRoomHeading(room)
                                    devices.forEach { entity -> key(entity.id) { tile(entity) } }
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(178.dp),
                            modifier = dashboard,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(controls, key = { it.id }) { tile(it) }
                        }
                    }
                }
            }
        }
    }
    visible.firstOrNull { it.id == deviceControlId }?.let { entity ->
        when {
            entity.isCamera -> HomeCameraDialog(client, entity.id, entity.displayName) { deviceControlId = null }
            entity.isWindowCover -> HomeCoverDialog(
                entity, pending == entity.id, commandError, canControl(entity),
                onDismiss = { deviceControlId = null },
                onAction = { action -> runCommand(entity) { client.operateCover(entity, action) } },
            )
            entity.supportsBrightness -> HomeBrightnessDialog(
                entity, pending == entity.id || dimmerDelay != null, commandError, canControl(entity),
                onDismiss = { deviceControlId = null },
                onAdjust = { percent -> stageDimmer(entity, percent) },
                onToggle = { runCommand(entity) { client.operate(entity) } },
            )
            entity.domain == "climate" -> HomeThermostatDialog(
                entity, pending == entity.id, commandError, canControl(entity),
                onDismiss = { deviceControlId = null },
                onAdjust = { value -> runCommand(entity, queueAdjustment = true) { client.setTemperature(entity, value) } },
                onAdjustRange = { low, high ->
                    runCommand(entity, queueAdjustment = true) { client.setTemperatureRange(entity, low, high) }
                },
                onMode = { mode -> runCommand(entity) { client.setHvacMode(entity, mode) } },
            )
        }
    }
}

@Composable
internal fun HomeFavoriteGrid(
    entities: List<HomeEntity>,
    selected: Set<String>,
    modifier: Modifier = Modifier,
    selectionLimit: Int = MAX_HOME_FAVORITES,
    onToggle: (HomeEntity) -> Unit,
) {
    val ordered = remember(entities) { entities.sortedBy(HomeEntity::isSensor) }
    val first = ordered.firstOrNull { it.id in selected || selected.size < selectionLimit }?.id
    LazyVerticalGrid(
        columns = GridCells.Adaptive(112.dp),
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(ordered, key = { it.id }) { entity ->
            val checked = entity.id in selected
            HomeFavoriteTile(
                entity, checked,
                if (entity.id == first) Modifier.focusRequester(initialFocus()) else Modifier,
                checked || selected.size < selectionLimit,
            ) { onToggle(entity) }
        }
    }
}

@Composable
private fun HomeAccessoryTile(
    entity: HomeEntity, connected: Boolean, pending: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    SettingsControl(onClick, modifier.fillMaxWidth(), enabled = connected || entity.domain == "climate", filled = true) {
        HomeDeviceTileContent(entity, homeDeviceStatus(entity, connected, pending), sensor = false)
    }
}

private fun homeOverlayGroups(devices: List<HomeEntity>, groupByRoom: Boolean): List<Pair<String?, List<HomeEntity>>> =
    if (!groupByRoom) listOf(null to devices) else devices.groupBy(HomeEntity::roomName).toList()
        .sortedWith(compareBy({ it.first == null }, { it.first?.lowercase() }))

@Composable
private fun HomeRoomHeading(room: String?) {
    Text(room ?: stringResource(R.string.smart_home_other_devices),
        style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, top = 3.dp),
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeSensorPanel(sensors: List<HomeEntity>, stale: Boolean, groupByRoom: Boolean) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var focused by remember { mutableStateOf(false) }
    val outline = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 480.dp) 2 else 3
        val gap = 8.dp
        val tileWidth = (maxWidth - gap * (columns - 1)) / columns
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 130.dp)
                .border(1.dp, outline, RoundedCornerShape(14.dp))
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val next = when {
                        event.key == Key.DirectionDown && scroll.canScrollForward -> scroll.value + scroll.viewportSize
                        event.key == Key.DirectionUp && scroll.canScrollBackward -> scroll.value - scroll.viewportSize
                        else -> return@onPreviewKeyEvent false
                    }
                    scope.launch { scroll.animateScrollTo(next.coerceIn(0, scroll.maxValue)) }
                    true
                }
                .focusable(enabled = scroll.canScrollForward || scroll.canScrollBackward)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            for ((room, devices) in homeOverlayGroups(sensors, groupByRoom)) {
                if (groupByRoom) HomeRoomHeading(room)
                FlowRow(
                    maxItemsInEachRow = columns,
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    for (sensor in devices) {
                        Box(Modifier.width(tileWidth).background(
                            MaterialTheme.colorScheme.primary.copy(alpha = .10f), RoundedCornerShape(14.dp),
                        )) {
                            HomeDeviceTileContent(sensor, homeDeviceStatus(sensor, !stale), sensor = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDeviceTileContent(entity: HomeEntity, status: String?, sensor: Boolean) {
    val accent = homeDeviceAccent(entity)
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (sensor) 54.dp else 66.dp)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val foreground = LocalContentColor.current
        val highlighted = sensor || (entity.isOn && entity.available) || entity.domain == "climate" && entity.state != "off"
        val tint = if (!entity.available) foreground.copy(alpha = .6f)
            else if (foreground.luminance() > .5f) accent else accent.copy(alpha = .9f)
        Box(
            Modifier.size(if (sensor) 30.dp else 36.dp)
                .background(if (foreground.luminance() > .5f) accent.copy(alpha = if (highlighted) .22f else .12f)
                    else Color(0xFF28333E), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            HomeDeviceIcon(entity, Modifier.size(20.dp), tint = tint)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entity.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            status?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = foreground.copy(alpha = .84f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun homeDeviceStatus(entity: HomeEntity, connected: Boolean = true, pending: Boolean = false): String? = when {
    pending -> stringResource(R.string.smart_home_loading)
    !connected || !entity.available -> stringResource(R.string.smart_home_unavailable)
    entity.isSensor -> homeSensorReading(entity)
    entity.domain == "scene" -> stringResource(R.string.smart_home_activate)
    entity.domain == "climate" -> entity.currentTemperature?.let { homeTemperatureText(it, entity.temperatureUnit) }
        ?: entity.reading.takeIf(String::isNotBlank)
    entity.domain == "light" && entity.isOn && entity.brightnessPercent != null -> homePercentText(requireNotNull(entity.brightnessPercent))
    entity.isWindowCover -> entity.coverPosition?.let(::homePercentText) ?: entity.reading.takeIf(String::isNotBlank)
    entity.isOn -> stringResource(R.string.smart_home_on)
    else -> stringResource(R.string.off)
}

@Composable
private fun HomeFavoriteTile(entity: HomeEntity, checked: Boolean, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    SettingsControl(onClick, modifier.fillMaxWidth().aspectRatio(1f), enabled = enabled, filled = true) {
        Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) { CheckMark(checked) }
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            HomeDeviceIcon(entity, Modifier.size(38.dp))
            Text(entity.displayName, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun HomeDeviceIcon(entity: HomeEntity, modifier: Modifier, tint: Color = LocalContentColor.current) {
    if (entity.domain == "climate" || entity.isSensor && entity.deviceClass == "temperature") {
        Icon(AppIcons.Thermostat, contentDescription = null, modifier = modifier, tint = tint)
        return
    }
    if (entity.isCamera) {
        Icon(AppIcons.Camera, contentDescription = null, modifier = modifier, tint = tint)
        return
    }
    if (entity.domain == "switch") {
        Icon(AppIcons.Power, contentDescription = null, modifier = modifier, tint = tint)
        return
    }
    val context = LocalContext.current.applicationContext
    val closedCover = entity.state == "closed" || entity.state == "closing"
    val default = when (entity.domain) {
        "light" -> if (entity.isOn) "lightbulb" else "lightbulb-outline"
        "fan" -> if (entity.isOn) "fan" else "fan-off"
        "scene" -> "palette"
        "sensor", "binary_sensor" -> when (entity.deviceClass) {
            "humidity", "moisture" -> "water-percent"
            "battery", "battery_charging" -> "battery"
            "energy", "power", "voltage", "current" -> "lightning-bolt"
            "motion", "occupancy", "presence" -> "motion-sensor"
            "door" -> if (entity.isOn) "door-open" else "door-closed"
            "window" -> if (entity.isOn) "window-open" else "window-closed"
            else -> "gauge"
        }
        "cover" -> when (entity.deviceClass) {
            "curtain" -> if (closedCover) "curtains-closed" else "curtains"
            "blind" -> if (closedCover) "blinds" else "blinds-open"
            "shutter" -> if (closedCover) "window-shutter" else "window-shutter-open"
            else -> if (closedCover) "roller-shade-closed" else "roller-shade"
        }
        else -> "flash"
    }
    val custom = entity.iconName.takeUnless { entity.isWindowCover }
    val image by produceState<ImageBitmap?>(null, context, custom, default) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val library = IconLibrary.loadHomeAssistant(context)
                (custom?.let(library::find) ?: library.find(default))?.render(96)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val bitmap = image
    if (bitmap != null) Icon(remember(bitmap) { BitmapPainter(bitmap) }, contentDescription = null, modifier = modifier, tint = tint)
    else Icon(
        when {
            entity.isWindowCover -> if (closedCover) AppIcons.CoverClosed else AppIcons.CoverOpen
            entity.domain == "scene" -> AppIcons.Play
            else -> AppIcons.Bolt
        },
        contentDescription = null, modifier = modifier, tint = tint,
    )
}

@Composable
private fun HomeCoverDialog(
    entity: HomeEntity,
    busy: Boolean,
    failed: Boolean,
    connected: Boolean,
    onDismiss: () -> Unit,
    onAction: (HomeCoverAction) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.width(330.dp).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                SettingsTitle(entity.displayName)
                entity.coverPosition?.let { Text(homePercentText(it)) }
                val closed = entity.state == "closed" || entity.state == "closing"
                val openAction = if (closed) HomeCoverAction.Open else HomeCoverAction.Close
                val alternate = if (closed) HomeCoverAction.Close else HomeCoverAction.Open
                val action = listOf(openAction, alternate).firstOrNull(entity::supportsCoverAction)
                val stop = entity.state in setOf("opening", "closing") && entity.supportsCoverAction(HomeCoverAction.Stop)
                if (action != null) {
                    SettingsItem(
                        onClick = { if (!busy) onAction(action) }, enabled = connected,
                        modifier = Modifier.focusRequester(initialFocus()),
                        headlineContent = { Text(stringResource(if (action == HomeCoverAction.Open) R.string.menu_open else R.string.menu_close)) },
                        leadingContent = { HomeDeviceIcon(entity, Modifier.size(30.dp), homeDeviceAccent(entity)) },
                    )
                }
                if (stop) {
                    SettingsItem(
                        onClick = { if (!busy) onAction(HomeCoverAction.Stop) }, enabled = connected,
                        headlineContent = { Text(stringResource(R.string.smart_home_stop_cover)) },
                        leadingContent = { Icon(AppIcons.Stop, null) },
                    )
                }
                if (busy) Text(stringResource(R.string.smart_home_loading))
                else if (failed) Text(stringResource(R.string.smart_home_action_failed))
                else if (!connected || action == null && !stop) Text(stringResource(R.string.smart_home_unavailable))
            }
        }
    }
}

@Composable
private fun homeSensorReading(entity: HomeEntity): String {
    if (entity.domain == "binary_sensor") {
        when (entity.state) {
            "on" -> return stringResource(R.string.smart_home_on)
            "off" -> return stringResource(R.string.off)
        }
    }
    val unit = entity.unitOfMeasurement
    return if (unit == null) entity.reading else "${entity.reading} $unit"
}

internal fun homePercentText(position: Int): String =
    NumberFormat.getPercentInstance().format(position / 100.0)

internal fun homeTemperatureText(value: Double, unit: String): String =
    NumberFormat.getNumberInstance().format(value) + unit
