package com.conreo.couchytv.ui

import android.media.tv.TvInputInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.TvInput
import com.conreo.couchytv.data.openTvInput

@Composable
internal fun TvInputsDialog(inputs: List<TvInput>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val width = if (inputs.size > 1) 500.dp else 266.dp
            Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.width(width.coerceAtMost(maxWidth * .88f))) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsTitle(stringResource(R.string.tv_inputs))
                    if (failed) Text(stringResource(R.string.tv_input_open_failed))
                    val first = initialFocus()
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(200.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 255.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(inputs, key = { it.id }) { input ->
                            val focus = if (input.id == inputs.firstOrNull()?.id) Modifier.focusRequester(first) else Modifier
                            SettingsControl(
                                onClick = {
                                    if (openTvInput(context, input)) onDismiss()
                                    else failed = true
                                },
                                modifier = focus.fillMaxWidth(),
                                filled = true,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier.size(36.dp).background(
                                            LocalContentColor.current.copy(alpha = .14f), CircleShape,
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val icon = when (input.type) {
                                            TvInputInfo.TYPE_HDMI -> AppIcons.Hdmi
                                            TvInputInfo.TYPE_TUNER -> AppIcons.Antenna
                                            TvInputInfo.TYPE_COMPOSITE, TvInputInfo.TYPE_COMPONENT -> AppIcons.Rca
                                            else -> AppIcons.Display
                                        }
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                                    }
                                    Text(
                                        input.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
