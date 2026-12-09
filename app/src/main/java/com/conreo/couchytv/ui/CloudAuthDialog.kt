package com.conreo.couchytv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.TelegramAuthUi
import com.conreo.couchytv.data.TelegramCloudBackup
import com.conreo.couchytv.data.TelegramLoginField
import com.conreo.couchytv.data.normalizeTelegramPhoneNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The shared Telegram sign-in overlay for backups, restore and diagnostics. */
@Composable
fun TelegramAuthDialog(
    backup: TelegramCloudBackup,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ui by backup.authUi.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(backup) {
        backup.beginLogin()
        backup.awaitLoggedIn()
        onSuccess()
    }
    DisposableEffect(backup) {
        onDispose { backup.endLogin() }
    }

    val input = ui as? TelegramAuthUi.Input
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        if (input != null) PositionDialogAboveKeyboard()
        Surface(
            shape = RoundedCornerShape(20.dp),
            colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                Modifier
                    .width(if (input == null) 520.dp else 400.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(if (input == null) 24.dp else 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (input == null) 12.dp else 8.dp),
            ) {
                Text(
                    stringResource(R.string.cloud_auth_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                if (input != null) {
                    key(input.field) {
                        TelegramLoginInput(
                            input = input,
                            onSubmit = { value -> scope.launch { backup.submitLogin(input.field, value) } },
                            onDismiss = onDismiss,
                        )
                    }
                } else {
                    val qr = ui as? TelegramAuthUi.Qr
                    if (qr != null) {
                        TelegramLoginMessage(stringResource(R.string.cloud_auth_body))
                        // A new TDLib token gets a new bitmap state immediately, so an
                        // expired QR is never left visible while rendering its replacement.
                        key(qr.link) {
                            val bitmap by produceState<ImageBitmap?>(null) {
                                value = withContext(Dispatchers.Default) { encodeQrBitmap(qr.link, quietZone = 4) }
                            }
                            bitmap?.let {
                                Image(
                                    bitmap = it,
                                    contentDescription = stringResource(R.string.cloud_auth_qr_cd),
                                    modifier = Modifier.size(264.dp).background(Color.White),
                                    filterQuality = FilterQuality.None,
                                )
                            }
                        }
                    } else if (ui is TelegramAuthUi.Failed) {
                        val failed = ui as TelegramAuthUi.Failed
                        TelegramLoginMessage(stringResource(
                            if (failed.unsupported) R.string.cloud_auth_unsupported else R.string.cloud_auth_fail,
                        ))
                    } else {
                        TelegramLoginMessage(stringResource(R.string.cloud_auth_waiting))
                    }
                    val phoneFocus = initialFocus()
                    Row(horizontalArrangement = Arrangement.spacedBy(SettingsControlGap)) {
                        SettingsButton(
                            onClick = backup::usePhoneNumber,
                            modifier = Modifier.focusRequester(phoneFocus),
                        ) { Text(stringResource(R.string.cloud_auth_use_phone)) }
                        SettingsButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramLoginInput(
    input: TelegramAuthUi.Input,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val field = input.field
    val password = field == TelegramLoginField.Password
    val body = when (field) {
        TelegramLoginField.Phone -> R.string.cloud_auth_phone_body
        TelegramLoginField.Code -> R.string.cloud_auth_code_body
        TelegramLoginField.Email -> R.string.cloud_auth_email_body
        TelegramLoginField.EmailCode -> R.string.cloud_auth_email_code_body
        TelegramLoginField.Password -> R.string.cloud_auth_password_body
    }
    val keyboard = when (field) {
        TelegramLoginField.Phone -> KeyboardType.Phone
        TelegramLoginField.Email -> KeyboardType.Email
        TelegramLoginField.Code -> KeyboardType.Number
        TelegramLoginField.EmailCode -> KeyboardType.Ascii
        TelegramLoginField.Password -> KeyboardType.Password
    }
    var value by remember { mutableStateOf("") }
    var fieldFocused by remember { mutableStateOf(false) }
    val fieldFocus = initialFocus()
    val submitFocus = remember { FocusRequester() }
    val enabled = !input.submitting && when (field) {
        TelegramLoginField.Phone -> normalizeTelegramPhoneNumber(value) != null
        else -> value.isNotBlank()
    }
    fun submit() {
        if (enabled) onSubmit(value)
    }
    if (password) {
        Text(stringResource(R.string.cloud_auth_password_title), color = Color.White)
    }
    TelegramLoginMessage(stringResource(body))
    if (input.hint.isNotBlank()) {
        TelegramLoginMessage(stringResource(R.string.cloud_auth_password_hint, input.hint))
    }
    Box(
        Modifier.fillMaxWidth().settingsFieldFrame(fieldFocused)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = { value = it },
            readOnly = input.submitting,
            singleLine = true,
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus)
                .onFocusChanged { fieldFocused = it.isFocused }
                .onPreviewKeyEvent {
                    if (enabled && it.type == KeyEventType.KeyDown && it.key == Key.DirectionDown) {
                        submitFocus.requestFocus()
                        true
                    } else false
                },
        )
    }
    if (input.submitting) {
        TelegramLoginMessage(stringResource(R.string.cloud_auth_waiting))
    } else if (input.rejected) {
        TelegramLoginMessage(stringResource(R.string.cloud_auth_entry_failed))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(SettingsControlGap)) {
        SettingsButton(onClick = ::submit, enabled = enabled, modifier = Modifier.focusRequester(submitFocus)) {
            Text(stringResource(R.string.cloud_auth_password_submit))
        }
        SettingsButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
private fun TelegramLoginMessage(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.85f),
        textAlign = TextAlign.Center,
    )
}
