package com.conreo.couchytv.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.OnlineWallpaper
import com.conreo.couchytv.data.OnlineWallpapers
import com.conreo.couchytv.data.WallpaperCollection
import com.conreo.couchytv.data.SmbConnection
import com.conreo.couchytv.data.SmbProfile
import com.conreo.couchytv.data.WallpaperThumbnails
import com.conreo.couchytv.data.hasFullWallpaperMediaAccess
import com.conreo.couchytv.data.hasWallpaperMediaAccess
import com.conreo.couchytv.data.indexedWallpaperFiles
import com.conreo.couchytv.data.isSmbWallpaper
import com.conreo.couchytv.data.wallpaperMediaPermissions
import java.text.NumberFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class WallpaperPickerMode(val photo: Boolean, val folder: Boolean, val title: Int) {
    Photo(true, false, R.string.pick_photo),
    PhotoFolder(true, true, R.string.pick_video_folder),
    Videos(false, false, R.string.pick_video),
    Folder(false, true, R.string.pick_video_folder),
}

private data class WallpaperPickerEntry(
    val source: String,
    val name: String,
    val folder: Boolean,
    val uri: Uri? = null,
    val detail: String = "",
)

@Composable
internal fun WallpaperFilePicker(
    mode: WallpaperPickerMode,
    deviceMediaEnabled: Boolean,
    smbProfile: SmbProfile?,
    selectedFiles: List<String>,
    onSelect: (List<String>) -> Unit,
    onAndroidBrowse: (() -> Unit)?,
    onConfigureSmb: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val thumbnails = remember { WallpaperThumbnails() }
    var inspecting by remember { mutableStateOf<WallpaperPickerEntry?>(null) }
    var checked by remember { mutableStateOf(selectedFiles.toSet()) }
    var showInternet by remember { mutableStateOf(false) }
    var collection by remember { mutableStateOf<WallpaperCollection?>(null) }
    var onlineChecked by remember { mutableStateOf(selectedFiles.filter(OnlineWallpapers::isSource).take(OnlineWallpapers.MAX_SELECTION).toSet()) }
    var localPath by remember { mutableStateOf<List<String>?>(null) }
    var showSmbStorage by remember { mutableStateOf(false) }
    var smbPath by remember { mutableStateOf<List<String>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    val hasAccess = remember(refresh) { deviceMediaEnabled && context.hasWallpaperMediaAccess(mode.photo) }
    val fullAccess = remember(refresh) { deviceMediaEnabled && context.hasFullWallpaperMediaAccess(mode.photo) }

    val remote = smbPath.lastOrNull()
    val local = localPath
    val needsFileAccess = local != null && deviceMediaEnabled && !fullAccess
    val localFiles by produceState(emptyList(), local != null, hasAccess, refresh) {
        value = if (local == null || !hasAccess) emptyList() else try {
            withContext(Dispatchers.IO) { context.indexedWallpaperFiles(mode.photo) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            BetaDiagnostics.failure("Local wallpaper browser", error)
            emptyList()
        }
    }
    val remoteResult = key(remote) {
        produceState<Result<List<WallpaperPickerEntry>>?>(null, refresh) {
            if (remote != null && smbProfile != null) {
                value = try {
                    Result.success(withContext(Dispatchers.IO) {
                        SmbConnection(smbProfile).use { smb ->
                            smb.list(remote, mode.photo).map { WallpaperPickerEntry(it.uri, it.name, it.folder) }
                        }
                    })
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    BetaDiagnostics.failure("SMB wallpaper browser", error)
                    Result.failure(error)
                }
            }
        }.value
    }
    val localHere = remember(local, localFiles) {
        if (local == null) emptyList() else localFiles.filter { it.path.take(local.size) == local }
    }
    val entries = remember(local, localHere, remoteResult) {
        if (local == null) remoteResult?.getOrNull().orEmpty() else {
            val folders = localHere.mapNotNull { it.path.getOrNull(local.size) }.distinct().sortedBy { it.lowercase() }
            folders.map { WallpaperPickerEntry(it, it, true) } +
                localHere.filter { it.path == local }.map { WallpaperPickerEntry(it.source, it.name, false, it.uri) }
        }
    }
    val selection = if (remote != null) {
        checked.filter { isSmbWallpaper(it) && Uri.parse(it).authority == smbProfile?.id }
    } else {
        localFiles.map { it.source }.filter(checked::contains)
    }
    val folder = when {
        remote != null && remoteResult?.isSuccess == true &&
            (remote != smbProfile?.root || !smbProfile?.share.isNullOrEmpty()) -> remote
        !local.isNullOrEmpty() -> localHere.firstOrNull { it.path == local }?.folder
        else -> null
    }

    fun back() {
        when {
            collection != null -> collection = null
            showInternet -> showInternet = false
            remote != null -> smbPath = smbPath.dropLast(1)
            showSmbStorage -> showSmbStorage = false
            local != null -> localPath = local.dropLast(1).takeIf { local.isNotEmpty() }
            else -> onDismiss()
        }
    }

    val browsing = local != null || remote != null || showInternet
    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = !browsing)) {
        val panelSize = if (browsing) Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.88f)
            else Modifier.widthIn(min = 420.dp, max = 500.dp).heightIn(max = 420.dp)
        Surface(shape = RoundedCornerShape(20.dp), modifier = panelSize) {
            Column(
                Modifier.padding(horizontal = if (browsing) 32.dp else 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsRowGap),
            ) {
                val title = when {
                    collection != null -> stringResource(checkNotNull(collection).label)
                    showInternet -> stringResource(R.string.wallpaper_browse_internet)
                    remote != null && smbProfile != null && remote == smbProfile.root -> smbProfile.name
                    remote != null -> Uri.parse(remote).lastPathSegment.orEmpty()
                    local != null -> local.lastOrNull() ?: stringResource(R.string.wallpaper_browse_files)
                    showSmbStorage -> stringResource(R.string.smb_storage)
                    else -> stringResource(mode.title)
                }
                SettingsTitle(title)
                when {
                    showInternet -> {
                        val selected = collection
                        if (selected == null) {
                            Text("Wikimedia Commons", style = MaterialTheme.typography.bodyMedium)
                            val focus = initialFocus()
                            SettingsButton(onClick = ::back) { Text(stringResource(R.string.back)) }
                            WallpaperGrid(Modifier.weight(1f)) {
                                itemsIndexed(WallpaperCollection.entries, key = { _, item -> item.name }) { index, item ->
                                    WallpaperTile(
                                        entry = WallpaperPickerEntry(item.name, stringResource(item.label), true),
                                        photo = true, profile = null, thumbnails = thumbnails, checked = null,
                                        modifier = if (index == 0) Modifier.focusRequester(focus) else Modifier,
                                        onClick = { collection = item },
                                    )
                                }
                            }
                        } else key(selected) {
                            OnlineWallpaperGrid(
                                modifier = Modifier.weight(1f),
                                collection = selected,
                                thumbnails = thumbnails,
                                checked = onlineChecked,
                                previousFiles = selectedFiles,
                                onToggle = { source ->
                                    if (source in onlineChecked) onlineChecked = onlineChecked - source
                                    else if (onlineChecked.size < OnlineWallpapers.MAX_SELECTION) {
                                        onlineChecked = onlineChecked + source
                                    }
                                },
                                onClear = { onlineChecked = emptySet() },
                                onBack = ::back,
                                onSelect = onSelect,
                            )
                        }
                    }
                    local == null && !showSmbStorage -> {
                        SettingsItem(
                            modifier = Modifier.focusRequester(initialFocus()),
                            onClick = { localPath = emptyList() },
                            headlineContent = { Text(stringResource(R.string.wallpaper_browse_files)) },
                            leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
                        )
                        SettingsItem(
                            onClick = { if (smbProfile == null) onConfigureSmb() else showSmbStorage = true },
                            headlineContent = { Text(stringResource(R.string.smb_storage)) },
                            supportingContent = { Text(smbProfile?.name ?: stringResource(R.string.smb_setup)) },
                            leadingContent = { Icon(AppIcons.Wifi, contentDescription = null) },
                        )
                        if (mode == WallpaperPickerMode.Photo) {
                            SettingsItem(
                                onClick = { showInternet = true },
                                headlineContent = { Text(stringResource(R.string.wallpaper_browse_internet)) },
                                supportingContent = { Text("Wikimedia Commons") },
                                leadingContent = { Icon(AppIcons.Language, contentDescription = null) },
                            )
                        }
                    }
                    showSmbStorage && remote == null && smbProfile != null -> {
                        SettingsItem(
                            modifier = Modifier.focusRequester(initialFocus()),
                            onClick = { smbPath = listOf(smbProfile.root) },
                            headlineContent = { Text(smbProfile.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
                        )
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                            val focus = if (!needsFileAccess && entries.isEmpty()) {
                                Modifier.focusRequester(initialFocus())
                            } else Modifier
                            SettingsButton(onClick = ::back, modifier = focus) { Text(stringResource(R.string.back)) }
                            if (mode.folder) {
                                SettingsButton(onClick = { folder?.let { onSelect(listOf(it)) } }, enabled = folder != null) {
                                    Text(stringResource(R.string.smb_use_folder))
                                }
                            } else {
                                SettingsButton(onClick = { onSelect(selection) }, enabled = selection.isNotEmpty()) {
                                    Text(stringResource(R.string.done))
                                }
                            }
                        }
                        if (needsFileAccess) {
                            SettingsItem(
                                modifier = Modifier.focusRequester(initialFocus()),
                                onClick = { permissions.launch(wallpaperMediaPermissions(mode.photo)) },
                                headlineContent = {
                                    Text(stringResource(if (mode.photo) R.string.wallpaper_photo_access else R.string.wallpaper_folder_access))
                                },
                            )
                        }
                        if (local != null && onAndroidBrowse != null) {
                            SettingsItem(
                                onClick = onAndroidBrowse,
                                headlineContent = { Text(stringResource(R.string.wallpaper_browse_android)) },
                                leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
                            )
                        }
                        if (remote != null && remoteResult == null) {
                            Text(stringResource(if (mode.photo) R.string.wallpaper_photo_loading else R.string.smb_loading))
                        } else if (remoteResult?.isFailure == true) {
                            SettingsItem(
                                onClick = { refresh++ },
                                headlineContent = { Text(stringResource(R.string.smb_retry)) },
                                supportingContent = { Text(stringResource(R.string.smb_connection_failed)) },
                            )
                        } else if ((remote != null || hasAccess) && entries.isEmpty() && folder == null) {
                            Text(stringResource(when {
                                mode.photo -> R.string.wallpaper_photos_empty
                                remote != null -> R.string.smb_empty
                                mode.folder -> R.string.wallpaper_folders_empty
                                else -> R.string.wallpaper_videos_empty
                            }))
                        }
                        key(local, remote) {
                            WallpaperGrid(Modifier.weight(1f)) {
                                itemsIndexed(entries, key = { _, entry -> "${entry.folder}:${entry.source}" }) { index, entry ->
                                    WallpaperTile(
                                        entry = entry,
                                        photo = mode.photo,
                                        profile = smbProfile,
                                        thumbnails = thumbnails,
                                        checked = if (mode.folder || entry.folder) null else entry.source in checked,
                                        modifier = if (index == 0 && !needsFileAccess) {
                                            Modifier.focusRequester(initialFocus())
                                        } else Modifier,
                                        onClick = {
                                            when {
                                                entry.folder && local != null -> localPath = local + entry.name
                                                entry.folder -> smbPath = smbPath + entry.source
                                                mode.folder -> inspecting = entry
                                                entry.source in checked -> checked = checked - entry.source
                                                else -> checked = checked + entry.source
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    inspecting?.let { entry ->
        Dialog(onDismissRequest = { inspecting = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(0.65f)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                    SettingsTitle(entry.name)
                    WallpaperThumbnail(entry, mode.photo, smbProfile, thumbnails)
                    SettingsButton(
                        onClick = { inspecting = null },
                        modifier = Modifier.focusRequester(initialFocus()),
                    ) { Text(stringResource(R.string.back)) }
                }
            }
        }
    }
}

@Composable
private fun WallpaperGrid(modifier: Modifier, content: LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 145.dp),
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun OnlineWallpaperGrid(
    modifier: Modifier,
    collection: WallpaperCollection,
    thumbnails: WallpaperThumbnails,
    checked: Set<String>,
    previousFiles: List<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onSelect: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photos by remember { mutableStateOf<List<OnlineWallpaper>>(emptyList()) }
    var next by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var download by remember { mutableStateOf<Job?>(null) }
    val progress = remember { MutableStateFlow(0f) }
    val saving = download != null
    var listFailed by remember { mutableStateOf(false) }
    var downloadFailed by remember { mutableStateOf(false) }

    suspend fun load(after: String?) {
        loading = true
        listFailed = false
        try {
            val page = OnlineWallpapers.page(collection, after)
            photos = (photos + page.photos).distinctBy(OnlineWallpaper::source)
            next = page.next
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            BetaDiagnostics.failure("Online wallpaper collection", error)
            listFailed = true
        } finally {
            loading = false
        }
    }

    LaunchedEffect(collection) { load(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
        val headerFocus = initialFocus()
        Row(horizontalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
            SettingsButton(onClick = onBack, modifier = Modifier.focusRequester(headerFocus), enabled = !saving) {
                Text(stringResource(R.string.back))
            }
            SettingsButton(
                onClick = {
                    val selected = checked.toList()
                    progress.value = 0f
                    downloadFailed = false
                    download = scope.launch(start = CoroutineStart.LAZY) {
                        try {
                            OnlineWallpapers.prepare(context, selected, previousFiles) { progress.value = it }
                            ensureActive()
                            onSelect(selected)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            BetaDiagnostics.failure("Online wallpaper download", error)
                            downloadFailed = true
                        } finally {
                            download = null
                        }
                    }
                    download?.start()
                },
                enabled = checked.isNotEmpty() && !saving,
            ) { Text(stringResource(R.string.done)) }
            if (checked.isNotEmpty()) {
                SettingsButton(onClick = onClear, enabled = !saving) {
                    Text(stringResource(R.string.wallpaper_online_clear))
                }
            }
            if (next != null || listFailed) {
                SettingsButton(onClick = { scope.launch { load(next) } }, enabled = !loading && !saving) {
                    Text(stringResource(if (listFailed) R.string.remote_access_retry else R.string.wallpaper_online_more))
                }
            }
        }
        when {
            loading && photos.isEmpty() -> Text(stringResource(R.string.smart_home_loading))
            listFailed || downloadFailed -> Text(stringResource(R.string.recommended_download_failed))
            photos.isEmpty() -> Text(stringResource(R.string.wallpaper_photos_empty))
            checked.size >= OnlineWallpapers.MAX_SELECTION ->
                Text(stringResource(R.string.wallpaper_online_limit, OnlineWallpapers.MAX_SELECTION))
        }
        WallpaperGrid(Modifier.weight(1f)) {
            itemsIndexed(photos, key = { _, photo -> photo.source }) { _, photo ->
                WallpaperTile(
                    entry = WallpaperPickerEntry(
                        photo.source, photo.title, false, Uri.parse(photo.thumbnail),
                        listOf(if (photo.height == 2160) "4K" else "1080p", photo.credit).joinToString(" · "),
                    ),
                    photo = true, profile = null, thumbnails = thumbnails, checked = photo.source in checked,
                    modifier = Modifier,
                    onClick = { if (!saving) onToggle(photo.source) },
                )
            }
        }
    }
    if (saving) {
        val fraction by progress.collectAsStateWithLifecycle()
        WallpaperDownloadOverlay(fraction) { download?.cancel() }
    }
}

@Composable
private fun WallpaperDownloadOverlay(progress: Float, onCancel: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val percent = remember(locale) { NumberFormat.getPercentInstance(locale) }
    Dialog(onDismissRequest = onCancel) {
        Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.widthIn(min = 340.dp, max = 440.dp)) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                SettingsTitle(stringResource(R.string.wallpaper_online_downloading))
                Box(
                    Modifier.fillMaxWidth().height(8.dp)
                        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(progress)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Text(percent.format(progress.toDouble()))
                SettingsButton(onClick = onCancel, modifier = Modifier.focusRequester(initialFocus())) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
private fun WallpaperTile(
    entry: WallpaperPickerEntry,
    photo: Boolean,
    profile: SmbProfile?,
    thumbnails: WallpaperThumbnails,
    checked: Boolean?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    SettingsControl(onClick = onClick, modifier = modifier, filled = true) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            WallpaperThumbnail(entry, photo, profile, thumbnails, checked)
            Text(
                entry.name,
                modifier = Modifier.heightIn(min = 30.dp).padding(top = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.detail.isNotEmpty()) {
                Text(
                    entry.detail,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WallpaperThumbnail(
    entry: WallpaperPickerEntry,
    photo: Boolean,
    profile: SmbProfile?,
    thumbnails: WallpaperThumbnails,
    checked: Boolean? = null,
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, entry, photo, profile) {
        if (!entry.folder) value = thumbnails.load(context, entry.source, entry.uri, photo, profile)?.asImageBitmap()
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            if (!photo) {
                Icon(
                    AppIcons.Play,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                        .padding(3.dp).size(14.dp),
                )
            }
        } else {
            Icon(
                when {
                    entry.folder -> AppIcons.Folder
                    photo -> AppIcons.Image
                    else -> AppIcons.Play
                },
                contentDescription = null,
                modifier = Modifier.size(38.dp),
            )
        }
        if (checked != null) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                    .padding(3.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides Color.White) { CheckMark(checked) }
            }
        }
    }
}
