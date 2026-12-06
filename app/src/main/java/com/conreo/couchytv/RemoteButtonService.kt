package com.conreo.couchytv

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LocalAdb
import com.conreo.couchytv.data.RemoteAction
import com.conreo.couchytv.data.RemoteAssignment
import com.conreo.couchytv.data.RemoteButton
import com.conreo.couchytv.data.RemoteButtonSession
import com.conreo.couchytv.data.RemoteButtonSettings
import com.conreo.couchytv.data.RemotePressType
import com.conreo.couchytv.data.RemoteSystemAction
import com.conreo.couchytv.data.VendorRemoteEvents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Handles only configured remote keys. Android binds this service after explicit user approval. */
class RemoteButtonService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var configJob: Job? = null
    private var vendorJob: Job? = null
    private var powerJob: Job? = null
    private var settings = RemoteButtonSettings()
    private val pressed = mutableMapOf<RemoteButton, Press>()
    private val pendingClicks = mutableMapOf<RemoteButton, PendingClick>()
    private var canDispatch = false
    private var activeCapture: RemoteButtonSession.Capture? = null
    private var lastLaunch: RemoteButtonSession.Launch? = null

    private data class Press(
        val startedAt: Long,
        val secondClick: Boolean,
        val capture: RemoteButtonSession.Capture?,
    )

    private data class PendingClick(val deadline: Long, val job: Job)

    override fun onServiceConnected() {
        configJob?.cancel()
        vendorJob?.cancel()
        val config = ConfigStore(applicationContext).storedConfig.map {
            val remote = it.config.remoteButtons
            remote.copy(enabled = remote.enabled && it.pendingRestorePermissionReview == null) to it.config.setupDone
        }.distinctUntilChanged()
        configJob = scope.launch {
            combine(config, RemoteButtonSession.capture, RemoteButtonSession.inSetupWizard) { (current, setupDone), capture, inWizard ->
                Triple(current, capture, setupDone && !inWizard)
            }.collect { (current, capture, dispatchAllowed) ->
                if (settings != current || activeCapture !== capture || canDispatch != dispatchAllowed) clearPresses()
                activeCapture = capture
                settings = current
                canDispatch = dispatchAllowed
                val requestKeys = current.enabled && (capture?.vendor == false ||
                    (dispatchAllowed && current.mappings.any { !it.button.vendor && it.hasActions }))
                updateKeyFilter(requestKeys)
            }
        }
        vendorJob = scope.launch {
            combine(
                config,
                RemoteButtonSession.capture,
                RemoteButtonSession.inSetupWizard,
            ) { (current, setupDone), capture, inWizard ->
                current.enabled && current.vendorAdb && (capture?.vendor == true ||
                    (setupDone && !inWizard && current.mappings.any { it.button.vendor && it.hasActions }))
            }.distinctUntilChanged().collectLatest { active ->
                if (!active) return@collectLatest
                while (isActive) {
                    val parser = VendorRemoteEvents()
                    try {
                        LocalAdb(this@RemoteButtonService).monitorRemoteInput { line ->
                            if (line.startsWith("add device ")) RemoteButtonSession.adbConnected.value = true
                            parser.parse(line)?.let { (button, down) ->
                                scope.launch { handle(button, down, repeated = false) }
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // The device may sleep, disable network debugging, or deny authorization.
                    } finally {
                        RemoteButtonSession.adbConnected.value = false
                        clearPresses(vendorOnly = true)
                    }
                    delay(15_000)
                }
            }
        }
    }

    private fun updateKeyFilter(requestKeys: Boolean) {
        val info = serviceInfo
        val flag = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        val flags = if (requestKeys) info.flags or flag else info.flags and flag.inv()
        if (info.flags != flags) {
            info.flags = flags
            serviceInfo = info
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val button = RemoteButton.from(event) ?: return false
        if (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP) return false
        return handle(button, event.action == KeyEvent.ACTION_DOWN, event.repeatCount > 0)
    }

    private fun handle(button: RemoteButton, down: Boolean, repeated: Boolean): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (down) {
            if (button in pressed) return true
            if (!settings.enabled || (button.vendor && !settings.vendorAdb) || repeated) return false
            val capture = RemoteButtonSession.capture.value
            if (capture != null && capture.vendor != button.vendor) return false
            if (capture == null && (!canDispatch || RemoteButtonSession.inSetupWizard.value ||
                    settings.mappings.none { it.button == button && it.hasActions })) return false
            val pending = pendingClicks.remove(button)
            pending?.job?.cancel()
            val secondClick = pending != null && now < pending.deadline && capture == null
            if (pending != null && now >= pending.deadline && capture == null) {
                dispatch(button, RemotePressType.Single)
            }
            pressed[button] = Press(now, secondClick, capture)
            return true
        }
        val press = pressed.remove(button) ?: return false
        val capture = press.capture
        if (capture != null) {
            if (RemoteButtonSession.capture.compareAndSet(capture, null)) {
                RemoteButtonSession.captured.value = RemoteButtonSession.Captured(capture, button)
            }
        } else {
            val mapping = settings.mappings.firstOrNull { it.button == button } ?: return true
            val type = mapping.releaseType(now - press.startedAt, ViewConfiguration.getLongPressTimeout(), press.secondClick)
            if (type != null) {
                dispatch(button, type)
            } else {
                val timeout = ViewConfiguration.getDoubleTapTimeout().toLong()
                val job = scope.launch {
                    delay(timeout)
                    pendingClicks.remove(button)
                    dispatch(button, RemotePressType.Single)
                }
                pendingClicks[button] = PendingClick(now + timeout, job)
            }
        }
        return true
    }

    private fun clearPresses(vendorOnly: Boolean = false) {
        pressed.keys.removeAll { !vendorOnly || it.vendor }
        for (button in pendingClicks.keys.filter { !vendorOnly || it.vendor }) {
            pendingClicks.remove(button)?.job?.cancel()
        }
    }

    private fun dispatch(button: RemoteButton, type: RemotePressType) {
        if (!settings.enabled || !canDispatch || RemoteButtonSession.inSetupWizard.value ||
            RemoteButtonSession.capture.value != null
        ) return
        val assignment: RemoteAssignment =
            settings.mappings.firstOrNull { it.button == button }?.assignment(type) ?: return
        if (getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true ||
            getSystemService(android.os.PowerManager::class.java)?.isInteractive == false
        ) return
        val now = SystemClock.elapsedRealtime()
        val previous = lastLaunch
        if (previous?.assignment == assignment && previous.type == type &&
            previous.button.vendor != button.vendor && now - previous.at < 250
        ) return
        val launch = RemoteButtonSession.Launch(button, type, assignment, now)
        lastLaunch = launch
        if (assignment.action == RemoteAction.AndroidActions && assignment.systemAction != RemoteSystemAction.TvInputs) {
            assignment.systemAction?.let(::performRemoteSystemAction)
            return
        }
        RemoteButtonSession.launch.value = launch
        try {
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (_: RuntimeException) {
            RemoteButtonSession.launch.compareAndSet(launch, null)
        }
    }

    private fun performRemoteSystemAction(action: RemoteSystemAction) {
        val globalAction = when (action) {
            RemoteSystemAction.Restart, RemoteSystemAction.TurnOff -> {
                if (powerJob?.isActive != true) powerJob = scope.launch {
                    if (action == RemoteSystemAction.Restart) Actions.restartDevice(this@RemoteButtonService)
                    else Actions.turnOffDevice(this@RemoteButtonService)
                }
                return
            }
            RemoteSystemAction.Sleep -> GLOBAL_ACTION_LOCK_SCREEN
            RemoteSystemAction.PowerMenu -> GLOBAL_ACTION_POWER_DIALOG
            RemoteSystemAction.Home -> GLOBAL_ACTION_HOME
            RemoteSystemAction.Recents -> GLOBAL_ACTION_RECENTS
            RemoteSystemAction.TvInputs -> return // Couchy displays its own input picker.
        }
        if (!performGlobalAction(globalAction)) {
            Actions.toast(this, getString(R.string.remote_android_unavailable, getString(action.label)))
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() { clearPresses() }

    override fun onDestroy() {
        clearPresses()
        scope.cancel()
        RemoteButtonSession.adbConnected.value = false
        super.onDestroy()
    }
}
