package com.conreo.couchytv.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.FireHome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun WizardFireHomeRerun(
    onBack: () -> Unit,
    saving: Boolean,
    openSettings: (String) -> Unit,
    onFireDone: () -> Unit,
    onDone: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val serviceEnabled by produceState<Boolean?>(null, context) {
        value = withContext(Dispatchers.IO) {
            val accessibility = context.getSystemService(AccessibilityManager::class.java)
            FireHome.isOfficial(context) && FireHome.hasGrant(context) &&
                accessibility?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                    .orEmpty().any { it.resolveInfo.serviceInfo.packageName == FireHome.PACKAGE }
        }
    }
    var currentCouchy by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var stay by rememberSaveable { mutableStateOf(true) }
    androidx.activity.compose.BackHandler(enabled = serviceEnabled != false && currentCouchy != false) {
        if (!saving) {
            if (currentCouchy == true) currentCouchy = null else onBack()
        }
    }
    when {
        serviceEnabled == null -> Text(stringResource(R.string.home_connecting))
        serviceEnabled == false || currentCouchy == false -> {
            FireHomeSetup(
                onBack = { if (currentCouchy == false) currentCouchy = null else onBack() },
                saving = saving, openSettings = openSettings, onDone = onFireDone, onSkip = { onDone(false) },
            )
        }
        currentCouchy == null -> {
            Text(stringResource(R.string.wizard_fire_confirm_home))
            val focus = initialFocus()
            var isCouchy by rememberSaveable { mutableStateOf(true) }
            WizardOption(R.string.app_name, isCouchy, Modifier.focusRequester(focus)) { isCouchy = true }
            WizardOption(R.string.home_stock_launcher, !isCouchy) { isCouchy = false }
            WizardNavigation(onBack, !saving) { currentCouchy = isCouchy }
        }
        else -> {
            val focus = initialFocus()
            WizardOption(R.string.wizard_stay_couchy, stay, Modifier.focusRequester(focus)) { stay = true }
            WizardOption(R.string.wizard_return_stock, !stay) { stay = false }
            if (!stay) Text(stringResource(R.string.wizard_fire_return_stock_help))
            WizardNavigation(back = { currentCouchy = null }, nextEnabled = !saving) {
                if (stay) onDone(false) else onFireDone()
            }
        }
    }
}
