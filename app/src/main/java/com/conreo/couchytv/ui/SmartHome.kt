package com.conreo.couchytv.ui

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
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
import com.conreo.couchytv.data.HomeEntity
import com.conreo.couchytv.data.MAX_HOME_FAVORITES
import com.conreo.couchytv.data.homeAssistantUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl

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
internal fun SmartHomeSettings(config: HomeAssistantConfig, store: ConfigStore, onCredentialsChanged: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    val client = rememberHomeAssistant(config.server, revision)
    val server = remember(config.server) { homeAssistantUrl(config.server) }
    var edit by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf<HttpUrl?>(null) }
    var chooseDevices by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun changed() {
        revision++
        onCredentialsChanged()
    }
    SettingsPage {
        SettingsTitle(stringResource(R.string.smart_home))
        val focus = initialFocus()
        SettingsItem(
            modifier = Modifier.focusRequester(focus),
            enabled = !busy,
            onClick = { edit = true },
            headlineContent = { Text(stringResource(R.string.smart_home_server)) },
            supportingContent = { Text(config.server.ifEmpty { "https://homeassistant.example" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
            onClick = { chooseDevices = true },
            headlineContent = { Text(stringResource(R.string.smart_home_favorites)) },
            leadingContent = { Icon(AppIcons.Apps, null) },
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
                if (url == null) status = R.string.smart_home_https
                else {
                    status = null
                    scope.launch {
                        store.update { current ->
                            if (current.homeAssistant.server == url.toString()) current
                            else current.copy(homeAssistant = HomeAssistantConfig(server = url.toString()))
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
                    else current.copy(homeAssistant = current.homeAssistant.copy(enabled = true))
                }
                status = R.string.smart_home_linked
                chooseDevices = true
            }
        })
    }
    if (chooseDevices && client != null) {
        HomeDevicesDialog(client, config.favorites, editFavorites = true, onDismiss = { chooseDevices = false }) { entity ->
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
                            store.update { it.copy(homeAssistant = it.homeAssistant.copy(enabled = false)) }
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
private fun SmartHomePairDialog(server: HttpUrl, onDismiss: () -> Unit, onPaired: () -> Unit) {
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
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
internal fun HomeDevicesDialog(
    client: HomeAssistant,
    favorites: Set<String>,
    editFavorites: Boolean = false,
    onDismiss: () -> Unit,
    onEdit: (HomeEntity) -> Unit = {},
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var entities by remember(client) { mutableStateOf<List<HomeEntity>?>(null) }
    var loadError by remember(client) { mutableStateOf<Int?>(null) }
    var commandError by remember { mutableStateOf(false) }
    var pending by remember(client) { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    suspend fun fetch() {
        try {
            entities = client.entities()
            loadError = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: HomeAssistantAuthException) {
            loadError = R.string.smart_home_auth_expired
        } catch (_: Exception) {
            loadError = R.string.smart_home_unavailable
        }
    }
    LaunchedEffect(client, lifecycle, refresh) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                if (pending == null) fetch()
                if (editFavorites || loadError == R.string.smart_home_auth_expired) break
                delay(if (loadError == null) 4_000 else 8_000)
            } while (true)
        }
    }
    val visible = entities.orEmpty().filter { editFavorites || it.id in favorites }
    fun canSelect(entity: HomeEntity): Boolean =
        if (editFavorites) entity.id in favorites || favorites.size < MAX_HOME_FAVORITES
        else loadError == null && entity.available
    val firstSelectable = visible.firstOrNull(::canSelect)?.id
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(.68f).heightIn(max = 475.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    SettingsTitle(stringResource(if (editFavorites) R.string.smart_home_favorites else R.string.smart_home))
                    val focus = if (firstSelectable == null) Modifier.focusRequester(initialFocus()) else Modifier
                    SettingsButton(onClick = onDismiss, modifier = focus) {
                        Text(stringResource(R.string.done))
                    }
                }
                val status = loadError ?: when {
                    commandError -> R.string.smart_home_action_failed
                    entities == null -> R.string.smart_home_loading
                    visible.isEmpty() -> R.string.smart_home_empty
                    else -> null
                }
                if (status != null) Text(stringResource(status))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (editFavorites) 1 else 2),
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(SettingsRowGap),
                    horizontalArrangement = Arrangement.spacedBy(SettingsRowGap),
                ) {
                    items(visible, key = { it.id }) { entity ->
                        val isFavorite = entity.id in favorites
                        SettingsItem(
                            modifier = if (entity.id == firstSelectable) Modifier.focusRequester(initialFocus()) else Modifier,
                            enabled = canSelect(entity),
                            onClick = {
                                if (editFavorites) onEdit(entity)
                                else if (pending == null) {
                                    pending = entity.id
                                    commandError = false
                                    scope.launch {
                                        try {
                                            client.operate(entity)
                                            fetch()
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            commandError = true
                                            refresh++
                                        } finally {
                                            pending = null
                                        }
                                    }
                                }
                            },
                            headlineContent = { Text(entity.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = if (editFavorites) null else ({
                                Text(stringResource(when {
                                    pending == entity.id -> R.string.smart_home_loading
                                    loadError != null || !entity.available -> R.string.smart_home_unavailable
                                    entity.domain == "scene" -> R.string.smart_home_activate
                                    entity.isOn -> R.string.smart_home_on
                                    else -> R.string.off
                                }))
                            }),
                            leadingContent = { Icon(if (entity.domain == "scene") AppIcons.Play else AppIcons.Bolt, null) },
                            trailingContent = if (editFavorites) ({ CheckMark(isFavorite) }) else null,
                        )
                    }
                }
            }
        }
    }
}
