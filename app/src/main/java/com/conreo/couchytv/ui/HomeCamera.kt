package com.conreo.couchytv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.HomeAssistant
import com.conreo.couchytv.data.HomeAssistantAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

internal data class HomeCameraFrame(val image: ImageBitmap? = null, val status: Int? = null)

@Composable
internal fun homeCameraFrame(client: HomeAssistant?, entityId: String?, preview: Boolean): HomeCameraFrame {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val frame by produceState(HomeCameraFrame(), client, entityId, preview, lifecycle) {
        if (client == null || entityId == null) {
            value = HomeCameraFrame(status = R.string.widget_disconnected)
            return@produceState
        }
        value = HomeCameraFrame()
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                try {
                    value = HomeCameraFrame(client.cameraImage(entityId, if (preview) 480 else 1280).asImageBitmap())
                    delay(if (preview) 12_000L else 2_500L)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: HomeAssistantAuthException) {
                    value = HomeCameraFrame(status = R.string.smart_home_auth_expired)
                    break
                } catch (_: Exception) {
                    value = HomeCameraFrame(status = R.string.smart_home_unavailable)
                    delay(12_000L)
                }
            }
        }
    }
    return frame
}

@Composable
internal fun HomeCameraDialog(client: HomeAssistant, entityId: String, name: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val frame = homeCameraFrame(client, entityId, preview = false)
        Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(.84f)) {
            Column(Modifier.padding(16.dp)) {
                SettingsTitle(name)
                Box(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).aspectRatio(16f / 9f).background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (frame.image != null) Image(frame.image, name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    else Text(stringResource(frame.status ?: R.string.smart_home_loading))
                }
            }
        }
    }
}
