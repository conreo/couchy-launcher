package com.conreo.couchytv

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Google TV ignores the user's default-home choice: the Home button always
 * opens its own launcher (or, with that disabled, the setupwraith fallback).
 * This optional accessibility service watches ONLY for those stock home
 * screens coming to the front and immediately brings Couchy back.
 *
 * It receives window-state changes from the packages listed in
 * res/xml/home_redirect_service.xml only, never reads window content
 * (canRetrieveWindowContent=false) and stores nothing.
 */
class HomeRedirectService : AccessibilityService() {

    private val recent = ArrayDeque<Long>()
    private var pausedUntil = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (event.className?.toString() !in STOCK_HOMES) return

        val now = SystemClock.elapsedRealtime()
        if (now < pausedUntil) return
        // One Home press can emit several events: redirect once.
        if (recent.isNotEmpty() && now - recent.last() < DEBOUNCE_MS) return
        // Something keeps sending us back (e.g. Couchy crashing on start):
        // stop fighting for a while so the TV stays usable.
        while (recent.isNotEmpty() && now - recent.first() > BURST_WINDOW_MS) recent.removeFirst()
        if (recent.size >= BURST_MAX) {
            recent.clear()
            pausedUntil = now + BURST_PAUSE_MS
            return
        }
        recent.addLast(now)

        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // No transition: keeps the flash of the stock screen as short as possible.
        val opts = ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        runCatching { startActivity(intent, opts) }
    }

    override fun onInterrupt() {}

    companion object {
        /** Stock home activities (fully-qualified, as reported in event.className). */
        private val STOCK_HOMES = setOf(
            // Google TV launcher
            "com.google.android.apps.tv.launcherx.home.HomeActivity",
            // Google TV fallback home when launcherx is disabled
            "com.google.android.tungsten.setupwraith.RecoveryActivity",
            // Classic Android TV launcher
            "com.google.android.tvlauncher.MainActivity",
        )
        private const val DEBOUNCE_MS = 700L
        private const val BURST_WINDOW_MS = 20_000L
        private const val BURST_MAX = 5
        private const val BURST_PAUSE_MS = 60_000L

        /** True when the user has switched the service on in Accessibility settings. */
        fun isEnabled(context: Context): Boolean {
            val self = ComponentName(context, HomeRedirectService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == self }
        }
    }
}
