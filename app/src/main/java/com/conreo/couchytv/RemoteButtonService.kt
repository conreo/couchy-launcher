package com.conreo.couchytv

import android.accessibilityservice.AccessibilityService
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Handler
import android.os.Looper
import android.os.RemoteException
import android.os.SystemClock
import android.view.KeyEvent
import android.view.ViewConfiguration
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LocalAdb
import com.conreo.couchytv.data.RemoteAction
import com.conreo.couchytv.data.RemoteAssignment
import com.conreo.couchytv.data.RemoteButton
import com.conreo.couchytv.data.RemoteCompanion
import com.conreo.couchytv.data.RemoteButtonSession
import com.conreo.couchytv.data.RemoteButtonSettings
import com.conreo.couchytv.data.RemotePressType
import com.conreo.couchytv.data.RemoteSystemAction
import com.conreo.couchytv.data.VendorRemoteEvents
import com.conreo.couchytv.remote.ipc.IRemoteCompanion
import com.conreo.couchytv.remote.ipc.IRemoteHost
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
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

/** Private mapping engine bound by the same-signed Accessibility companion. */
class RemoteButtonService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var companion: IRemoteCompanion? = null
    private var requestKeys = false

    private val binder = object : IRemoteHost.Stub() {
        override fun connect(remote: IRemoteCompanion) {
            enforceCompanion()
            main.post {
                companion = remote
                clearPresses()
                updateKeyFilter(requestKeys)
            }
        }

        override fun filterKey(event: KeyEvent): Boolean {
            enforceCompanion()
            val task = FutureTask { onKeyEvent(event) }
            main.post(task)
            // Leave a key alone if the launcher main thread cannot respond promptly.
            return try {
                task.get(100, TimeUnit.MILLISECONDS)
            } catch (_: TimeoutException) {
                task.cancel(false)
                false
            } catch (_: InterruptedException) {
                task.cancel(false)
                Thread.currentThread().interrupt()
                false
            } catch (_: ExecutionException) {
                false
            }
        }

        override fun interruptKeys() {
            enforceCompanion()
            main.post { clearPresses() }
        }

        override fun globalActionFailed(action: Int) {
            enforceCompanion()
            val actionLabel = when (action) {
                AccessibilityService.GLOBAL_ACTION_HOME -> RemoteSystemAction.Home
                AccessibilityService.GLOBAL_ACTION_RECENTS -> RemoteSystemAction.Recents
                AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN -> RemoteSystemAction.Sleep
                AccessibilityService.GLOBAL_ACTION_POWER_DIALOG -> RemoteSystemAction.PowerMenu
                else -> return
            }
            main.post { Actions.toast(this@RemoteButtonService, getString(R.string.remote_android_unavailable, getString(actionLabel.label))) }
        }
    }

    private fun enforceCompanion() {
        if (RemoteCompanion.PACKAGE !in packageManager.getPackagesForUid(Binder.getCallingUid()).orEmpty()) {
            throw SecurityException("Remote bridge requires the Couchy companion")
        }
    }

    override fun onBind(intent: Intent) = binder

    override fun onUnbind(intent: Intent): Boolean {
        companion = null
        clearPresses()
        return false
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var powerJob: Job? = null
    private var settings = RemoteButtonSettings()
    private val pressed = mutableMapOf<RemoteButton, Press>()
    private val pendingClicks = mutableMapOf<RemoteButton, PendingClick>()
    private var canDispatch = false
    private var activeCapture: RemoteButtonSession.Capture? = null
    private var lastLaunch: RemoteButtonSession.Launch? = null

    private class Press(
        val startedAt: Long,
        val secondClick: Boolean,
        val capture: RemoteButtonSession.Capture?,
    ) {
        var longPressJob: Job? = null
        var longPressFired = false
    }

    private data class PendingClick(val deadline: Long, val job: Job)

    override fun onCreate() {
        super.onCreate()
        val config = ConfigStore(applicationContext).storedConfig.map {
            val remote = it.config.remoteButtons
            remote.copy(enabled = remote.enabled && it.pendingRestorePermissionReview == null) to it.config.setupDone
        }.distinctUntilChanged()
        scope.launch {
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
        scope.launch {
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

    private fun updateKeyFilter(enabled: Boolean) {
        requestKeys = enabled
        withCompanion { requestKeyFilter(enabled) }
    }

    private inline fun withCompanion(action: IRemoteCompanion.() -> Unit): Boolean {
        val active = companion ?: return false
        return try {
            active.action()
            true
        } catch (_: RemoteException) {
            companion = null
            false
        }
    }

    private fun onKeyEvent(event: KeyEvent): Boolean {
        val button = RemoteButton.from(event) ?: return false
        if (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP) return false
        return handle(button, event.action == KeyEvent.ACTION_DOWN, event.repeatCount > 0, event.isCanceled)
    }

    private fun handle(button: RemoteButton, down: Boolean, repeated: Boolean, cancelled: Boolean = false): Boolean {
        val now = SystemClock.uptimeMillis()
        if (down) {
            if (button in pressed) return true
            if (!settings.enabled || (button.vendor && !settings.vendorAdb) || repeated) return false
            val capture = RemoteButtonSession.capture.value
            if (capture != null && capture.vendor != button.vendor) return false
            val mapping = settings.mappings.firstOrNull { it.button == button && it.hasActions }
            if (capture == null && (!canDispatch || RemoteButtonSession.inSetupWizard.value || mapping == null)) return false
            val pending = pendingClicks.remove(button)
            pending?.job?.cancel()
            val secondClick = pending != null && now < pending.deadline && capture == null
            if (pending != null && now >= pending.deadline && capture == null) {
                dispatch(button, RemotePressType.Single)
            }
            val press = Press(now, secondClick, capture)
            pressed[button] = press
            if (capture == null && mapping?.longPress != null) {
                press.longPressJob = scope.launch {
                    delay(ViewConfiguration.getLongPressTimeout().toLong())
                    if (pressed[button] === press) {
                        press.longPressFired = true
                        dispatch(button, RemotePressType.Long)
                    }
                }
            }
            return true
        }
        val press = pressed.remove(button) ?: return false
        press.longPressJob?.cancel()
        if (cancelled || press.longPressFired) return true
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
        for (button in pressed.keys.filter { !vendorOnly || it.vendor }) {
            pressed.remove(button)?.longPressJob?.cancel()
        }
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
        if (!withCompanion { openCouchy() }) {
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
            RemoteSystemAction.Sleep -> AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
            RemoteSystemAction.PowerMenu -> AccessibilityService.GLOBAL_ACTION_POWER_DIALOG
            RemoteSystemAction.Home -> AccessibilityService.GLOBAL_ACTION_HOME
            RemoteSystemAction.Recents -> AccessibilityService.GLOBAL_ACTION_RECENTS
            RemoteSystemAction.TvInputs -> return // Couchy displays its own input picker.
        }
        if (!withCompanion { runGlobalAction(globalAction) }) {
            Actions.toast(this, getString(R.string.remote_android_unavailable, getString(action.label)))
        }
    }

    override fun onDestroy() {
        clearPresses()
        scope.cancel()
        RemoteButtonSession.adbConnected.value = false
        super.onDestroy()
    }
}
