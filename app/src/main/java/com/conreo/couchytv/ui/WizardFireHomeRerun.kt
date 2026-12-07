package com.conreo.couchytv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.FireHome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WizardFireHomeRerun(
    onBack: () -> Unit,
    saving: Boolean,
    openSettings: (String) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    if (!remember(context) { FireHome.isActive(context) }) {
        FireHomeSetup(onBack, saving, openSettings, onDone, onSkip = onDone)
        return
    }
    val scope = rememberCoroutineScope()
    var stay by rememberSaveable { mutableStateOf(true) }
    var changing by remember { mutableStateOf(false) }
    BackHandler { if (!saving && !changing) onBack() }
    val focus = initialFocus()
    WizardOption(R.string.wizard_stay_couchy, stay, Modifier.focusRequester(focus)) { stay = true }
    WizardOption(R.string.wizard_return_stock, !stay) { stay = false }
    Text(stringResource(R.string.fire_companion_home_intro))
    WizardNavigation(onBack, !saving && !changing) {
        if (stay) onDone()
        else {
            changing = true
            scope.launch {
                val disabled = withContext(Dispatchers.IO) { FireHome.setActive(context, false) }
                changing = false
                if (disabled) onDone()
                else Actions.toast(context, context.getString(R.string.fire_companion_enable_failed))
            }
        }
    }
}
