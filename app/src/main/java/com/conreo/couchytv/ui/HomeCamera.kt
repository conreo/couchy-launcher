package com.conreo.couchytv.ui

import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.HomeAssistant
import com.conreo.couchytv.data.HomeAssistantAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private data class HomeCameraFrame(val image: ImageBitmap? = null, val status: Int? = null)

@Composable
internal fun HomeCameraFeed(
    client: HomeAssistant?,
    entityId: String?,
    name: String,
    maxSide: Int,
    modifier: Modifier = Modifier,
    placeholder: @Composable (Int) -> Unit = { status ->
        Text(stringResource(status), color = Color.White)
    },
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val frame by key(client, entityId) {
        produceState(HomeCameraFrame(), lifecycle, maxSide) {
            if (client == null || entityId == null) {
                value = HomeCameraFrame(status = R.string.widget_disconnected)
                return@produceState
            }
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    try {
                        client.cameraPreviewFrames(entityId, maxSide).collect {
                            value = HomeCameraFrame(it.asImageBitmap())
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: HomeAssistantAuthException) {
                        value = HomeCameraFrame(status = R.string.smart_home_auth_expired)
                        return@repeatOnLifecycle
                    } catch (error: Exception) {
                        BetaDiagnostics.failure("Home Assistant camera stream", error)
                    }

                    // Keep showing the last good frame and refresh stills until the next stream attempt.
                    repeat(3) {
                        try {
                            value = HomeCameraFrame(client.cameraImage(entityId, maxSide).asImageBitmap())
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: HomeAssistantAuthException) {
                            value = HomeCameraFrame(status = R.string.smart_home_auth_expired)
                            return@repeatOnLifecycle
                        } catch (_: Exception) {
                            if (value.image == null) value = HomeCameraFrame(status = R.string.smart_home_unavailable)
                        }
                        delay(2_500)
                    }
                }
            }
        }
    }
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val image = frame.image
        if (image != null) Image(image, name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else placeholder(frame.status ?: R.string.smart_home_loading)
    }
}

@Composable
internal fun HomeCameraDialog(client: HomeAssistant, entityId: String, name: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(.84f)) {
            Column(Modifier.padding(16.dp)) {
                SettingsTitle(name)
                HomeCameraFeed(
                    client, entityId, name, maxSide = 1280,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).aspectRatio(16f / 9f),
                )
            }
        }
    }
}

@Composable
internal fun HomeCameraWidgetPlayback(client: HomeAssistant, entityId: String, name: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND) }
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val feedWidth = minOf(maxWidth * .84f, maxHeight * .88f * (16f / 9f))
            HomeCameraFeed(
                client, entityId, name, maxSide = 1280,
                modifier = Modifier.width(feedWidth).aspectRatio(16f / 9f),
            )
        }
    }
}
