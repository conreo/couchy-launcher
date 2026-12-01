package com.conreo.couchytv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.CAMERA_PREVIEW_SIZES
import com.conreo.couchytv.data.HomeAssistant
import com.conreo.couchytv.data.HomeAssistantAuthException
import com.conreo.couchytv.data.HomeCameraWorkflow
import com.conreo.couchytv.data.HomeEntity
import com.conreo.couchytv.data.cameraTriggerType
import com.conreo.couchytv.data.cameraTriggerTypes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.text.NumberFormat

private enum class CameraWorkflowPage { Workflow, TriggerDevice, TriggerType, Camera }

@Composable
internal fun CameraPreviewWorkflowSettings(
    client: HomeAssistant?,
    workflow: HomeCameraWorkflow,
    favorites: Set<String>,
    onChange: ((HomeCameraWorkflow) -> HomeCameraWorkflow) -> Unit,
    onBack: () -> Unit,
) {
    var page by remember { mutableStateOf(CameraWorkflowPage.Workflow) }
    var triggerDevice by remember { mutableStateOf<HomeEntity?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val result by produceState<Result<List<HomeEntity>>?>(null, client, attempt) {
        value = null
        if (client != null) value = try {
            Result.success(client.entities())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    val devices = result?.getOrNull().orEmpty().filter { it.id in favorites }
    BackHandler {
        when (page) {
            CameraWorkflowPage.Workflow -> onBack()
            CameraWorkflowPage.TriggerType -> page = CameraWorkflowPage.TriggerDevice
            else -> page = CameraWorkflowPage.Workflow
        }
    }
    androidx.compose.runtime.key(page) {
        SettingsPage {
            val initial = initialFocus()
            val title = when (page) {
                CameraWorkflowPage.Workflow -> R.string.camera_preview_workflow
                CameraWorkflowPage.TriggerDevice -> R.string.camera_preview_trigger
                CameraWorkflowPage.TriggerType -> R.string.camera_preview_trigger
                CameraWorkflowPage.Camera -> R.string.camera_preview_choose_camera
            }
            SettingsTitle(stringResource(title))
            when (page) {
                CameraWorkflowPage.Workflow -> {
                    val savedTrigger = devices.find { it.id == workflow.triggerEntity }
                    val triggerType = workflow.triggerType.takeIf(String::isNotEmpty)?.let { cameraTriggerLabel(it) }
                    SettingsItem(
                        onClick = { page = CameraWorkflowPage.TriggerDevice },
                        modifier = Modifier.focusRequester(initial),
                        headlineContent = { Text(stringResource(R.string.camera_preview_trigger)) },
                        supportingContent = {
                            if (savedTrigger != null && triggerType != null) Text("${savedTrigger.name} · $triggerType")
                        },
                        leadingContent = { Icon(AppIcons.Bolt, null) },
                    )
                    SettingsItem(
                        onClick = { page = CameraWorkflowPage.Camera },
                        headlineContent = { Text(stringResource(R.string.camera_preview_choose_camera)) },
                        supportingContent = {
                            devices.find { it.id == workflow.cameraEntity }?.let { Text(it.name) }
                        },
                        leadingContent = { Icon(AppIcons.Camera, null) },
                    )
                    val sizeIndex = CAMERA_PREVIEW_SIZES.indexOf(workflow.sizePercent).coerceAtLeast(0)
                    val locale = LocalConfiguration.current.locales[0]
                    val percent = remember(locale) { NumberFormat.getPercentInstance(locale) }
                    SelectorRow(
                        label = stringResource(R.string.camera_preview_size),
                        value = percent.format(CAMERA_PREVIEW_SIZES[sizeIndex] / 100.0),
                        steps = CAMERA_PREVIEW_SIZES.size,
                        current = sizeIndex,
                        onSelect = { index -> onChange { it.copy(sizePercent = CAMERA_PREVIEW_SIZES[index]) } },
                    )
                }
                CameraWorkflowPage.TriggerDevice, CameraWorkflowPage.Camera -> {
                    val isCamera = page == CameraWorkflowPage.Camera
                    val available = devices.filter { if (isCamera) it.isCamera else it.cameraTriggerTypes().isNotEmpty() }
                    when {
                        client == null -> Text(stringResource(R.string.widget_disconnected))
                        result?.exceptionOrNull() != null -> SettingsItem(
                            onClick = { attempt++ }, modifier = Modifier.focusRequester(initial),
                            headlineContent = { Text(stringResource(R.string.smb_retry)) },
                            supportingContent = {
                                Text(stringResource(if (result?.exceptionOrNull() is HomeAssistantAuthException)
                                    R.string.smart_home_auth_expired else R.string.smart_home_unavailable))
                            },
                        )
                        result == null -> Text(stringResource(R.string.smart_home_loading))
                        available.isEmpty() -> Text(stringResource(R.string.smart_home_empty))
                        else -> available.forEachIndexed { index, entity ->
                            SettingsItem(
                                onClick = {
                                    if (isCamera) {
                                        onChange { it.copy(cameraEntity = entity.id) }
                                        page = CameraWorkflowPage.Workflow
                                    } else {
                                        triggerDevice = entity
                                        page = CameraWorkflowPage.TriggerType
                                    }
                                },
                                modifier = if (index == 0) Modifier.focusRequester(initial) else Modifier,
                                headlineContent = { Text(entity.name) },
                                leadingContent = { HomeDeviceIcon(entity, Modifier.width(24.dp)) },
                                trailingContent = {
                                    CheckMark(entity.id == if (isCamera) workflow.cameraEntity else workflow.triggerEntity)
                                },
                            )
                        }
                    }
                }
                CameraWorkflowPage.TriggerType -> triggerDevice?.let { device ->
                    Text(device.name)
                    device.cameraTriggerTypes().forEachIndexed { index, event ->
                        SettingsItem(
                            onClick = {
                                onChange { it.copy(triggerEntity = device.id, triggerType = event) }
                                page = CameraWorkflowPage.Workflow
                            },
                            modifier = if (index == 0) Modifier.focusRequester(initial) else Modifier,
                            headlineContent = { Text(cameraTriggerLabel(event)) },
                            trailingContent = { CheckMark(workflow.triggerEntity == device.id && workflow.triggerType == event) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun cameraTriggerLabel(type: String): String = when (type) {
    "on" -> stringResource(R.string.smart_home_on)
    "off" -> stringResource(R.string.off)
    else -> type.replace('_', ' ').replaceFirstChar { it.titlecase() }
}

@Composable
internal fun HomeCameraWorkflowMonitor(client: HomeAssistant?, workflow: HomeCameraWorkflow, favorites: Set<String>) {
    if (client == null || !workflow.isReady(favorites)) return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember(client, workflow.triggerEntity, workflow.triggerType, workflow.cameraEntity) { mutableStateOf(false) }
    LaunchedEffect(client, lifecycle, workflow.triggerEntity, workflow.triggerType, workflow.cameraEntity) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var previous: String? = null
            try {
                while (true) {
                    val state = try {
                        client.cameraTriggerState(workflow.triggerEntity)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: HomeAssistantAuthException) {
                        break
                    } catch (_: Exception) {
                        delay(5_000)
                        continue
                    }
                    if (state.id == workflow.triggerEntity && state.available) {
                        if (previous?.let(state::cameraTriggerType) == workflow.triggerType) {
                            BetaDiagnostics.event("Camera preview triggered")
                            visible = true
                        }
                        previous = state.state
                    }
                    delay(1_000)
                }
            } finally {
                visible = false
            }
        }
    }
    if (visible) FloatingHomeCameraPreview(client, workflow) { visible = false }
}

@Composable
private fun FloatingHomeCameraPreview(client: HomeAssistant, workflow: HomeCameraWorkflow, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        val view = LocalView.current
        LaunchedEffect(view) { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f) }
        val resolution = if (workflow.sizePercent <= 50) 480 else 1280
        val frame by produceState(HomeCameraFrame(), client, workflow.cameraEntity, resolution) {
            try {
                client.cameraPreviewFrames(workflow.cameraEntity, resolution).collect {
                    value = HomeCameraFrame(it.asImageBitmap())
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: HomeAssistantAuthException) {
                value = HomeCameraFrame(status = R.string.smart_home_auth_expired)
                return@produceState
            } catch (_: Exception) {
                // Cameras without a supported multipart feed still have the regular frame endpoint.
            }
            while (true) {
                try {
                    value = HomeCameraFrame(client.cameraImage(workflow.cameraEntity, resolution).asImageBitmap())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: HomeAssistantAuthException) {
                    value = HomeCameraFrame(status = R.string.smart_home_auth_expired)
                    break
                } catch (_: Exception) {
                    value = HomeCameraFrame(status = R.string.smart_home_unavailable)
                }
                delay(2_500)
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopStart) {
            val width = minOf(maxWidth * (workflow.sizePercent / 100f), maxHeight * (16f / 9f))
            androidx.compose.foundation.layout.Box(
                Modifier.width(width).aspectRatio(16f / 9f)
                    .focusRequester(initialFocus()).focusable()
                    .clip(RoundedCornerShape(14.dp)).background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                val image = frame.image
                if (image != null) {
                    Image(image, stringResource(R.string.widget_home_camera), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                } else {
                    Text(stringResource(frame.status ?: R.string.smart_home_loading), color = Color.White)
                }
            }
        }
    }
}
