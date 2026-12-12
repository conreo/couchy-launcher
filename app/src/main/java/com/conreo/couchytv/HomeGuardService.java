package com.conreo.couchytv;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityOptions;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Takes HOME on Fire OS, where the key is handled before any app sees it and always opens
 * Amazon's protected launcher. So this service waits for Amazon's home window and replaces it.
 * A plain startActivity right after HOME is held back by Android's five-second app-switch
 * delay; an alarm-fired PendingIntent is sent by system_server, which is exempt. The alarm only
 * fires at once when alarm_manager_constants carries min_futurity=0 (set over adb). Amazon's
 * home is covered with a plain overlay until the launcher has drawn.
 *
 * Amazon's home can also be on screen with no window event to react to: Fire OS brings it to
 * the front on the way into standby, and a wake resumes it as it was; pressing HOME while it is
 * already on top changes no window either. So the usage log is read once the screen is off
 * ({@link #checkAfterScreenOff}), a wake asks the system which window has focus, and the usage
 * log when that has no answer ({@link #checkAfterWake}), and a focus move inside Amazon's home
 * counts as seeing it ({@link #amazonHomeHasFocus}).
 *
 * Opt-in: the service is disabled in the manifest and switched on from the launcher's settings
 * ({@link #setEnabled}), which only offer it on Fire OS ({@link #available}). Anywhere else it
 * does nothing.
 *
 * The Fire OS path is a port of Guard.java from dumbtv (https://github.com/humblemuzzu/dumbtv,
 * MIT License, Copyright (c) 2026 dumbtv contributors).
 */
public class HomeGuardService extends AccessibilityService {
    private static final String TAG = "CouchyHomeGuard";
    private static final String LOG_FILE = "home-guard.log";
    private static final long LOG_MAX_BYTES = 64 * 1024;
    private static final String AMAZON = "com.amazon.tv.launcher";
    private static final String AMAZON_HOME = "com.amazon.tv.launcher.ui.HomeActivity_vNext";
    private static final long COVER_MAX_MS = 1500;
    private static final long LAUNCH_FALLBACK_MS = 150;
    private static final long REPEAT_MS = 1000;
    private static final int MAX_ATTEMPTS = 5;
    private static final long SHOWN_DELAY_MS = Build.VERSION.SDK_INT >= 34 ? 300 : 0;
    /** A wake can beat the window manager and the usage log: look again this often, this many times. */
    private static final long WAKE_CHECK_MS = 1000;
    private static final int WAKE_CHECKS = 20;
    /** Wake checks the usage log gets to name the resumed activity before its older entries decide. */
    private static final int WAKE_ASSUME_AFTER = 2;
    /** Fire OS brings Amazon's home to the front a second or two after the screen goes off. */
    private static final long SLEEP_CHECK_MS = 1500;
    private static final int SLEEP_CHECKS = 3;
    /** A focus move may start a new round of attempts once the last round is over. */
    private static final long ROUND_MS = REPEAT_MS * (MAX_ATTEMPTS + 1);
    /** Rounds started by focus moves with the launcher never arriving, before giving up. */
    private static final int MAX_FOCUS_ROUNDS = 3;

    /** Set by MainActivity: true between onResume and onPause. */
    static volatile boolean launcherInFront;
    private static HomeGuardService running;
    /** Amazon's launcher is installed, so there is something to guard. */
    private boolean active;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable uncover = this::uncover;
    private final Runnable launch = () -> home(this, 0);
    private final Runnable retry = this::attempt;
    private final Runnable wakeCheck = this::checkAfterWake;
    private final Runnable sleepCheck = this::checkAfterScreenOff;
    private View cover;
    /** Amazon's home was the last window seen in front. */
    private boolean onAmazonHome;
    /** The last window of Amazon's launcher that was seen was its home, not another screen. */
    private boolean amazonScreenIsHome = true;
    private int attempts;
    private int wakeChecks;
    private int sleepChecks;
    /** What the last wake check logged, so a run of identical checks is one line in the log. */
    private String lastWakeState;
    /** The launcher got the screen after the last screen-off. */
    private boolean shownSinceScreenOff;
    /** Another app opened a window after the last wake. */
    private boolean otherWindowSinceWake;
    private int focusRounds;
    private long lastRoundAt;
    /** Wall-clock time of the last screen-off, 0 when none was seen. */
    private long screenOffAt;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                handler.removeCallbacks(wakeCheck);
                screenOffAt = System.currentTimeMillis();
                shownSinceScreenOff = false;
                sleepChecks = 0;
                log("screen off: onAmazonHome=" + onAmazonHome + " launcherInFront=" + launcherInFront);
                handler.postDelayed(sleepCheck, SLEEP_CHECK_MS);
                return;
            }
            handler.removeCallbacks(sleepCheck);
            wakeChecks = 0;
            lastWakeState = null;
            otherWindowSinceWake = false;
            checkAfterWake();
        }
    };

    /** True on Fire OS, the only place this service has anything to do. */
    public static boolean available(Context c) {
        try {
            c.getPackageManager().getPackageInfo(AMAZON, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** True when the owner switched the service on in the launcher's settings. */
    public static boolean enabled(Context c) {
        return c.getPackageManager().getComponentEnabledSetting(component(c))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    /**
     * Switches the service component on, or back to its manifest default, which is off.
     *
     * The accessibility manager only rereads its list of services when a whole package changes,
     * not one component. So switching on takes effect at the next restart or app update, and
     * switching off has to stop a running service itself.
     */
    public static void setEnabled(Context c, boolean on) {
        c.getPackageManager().setComponentEnabledSetting(component(c),
                on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                PackageManager.DONT_KILL_APP);
        HomeGuardService s = running;
        if (!on && s != null && Build.VERSION.SDK_INT >= 24) s.disableSelf();
    }

    /** True while the system has the service bound and it is guarding HOME. */
    public static boolean guarding() {
        HomeGuardService s = running;
        return s != null && s.active;
    }

    private static ComponentName component(Context c) {
        return new ComponentName(c, HomeGuardService.class);
    }

    /** Called by MainActivity once its window has focus. */
    static void shown(Context c) {
        HomeGuardService s = running;
        if (s == null || !s.active) return;
        arrived(c);
        s.handler.removeCallbacks(s.retry);
        s.handler.removeCallbacks(s.wakeCheck);
        s.handler.removeCallbacks(s.sleepCheck);
        s.handler.removeCallbacks(s.uncover);
        s.shownSinceScreenOff = true;
        // The launcher's own window event is ignored when it arrives after the screen went
        // off, so this is the one place that reliably knows Amazon's home is gone.
        s.onAmazonHome = false;
        s.focusRounds = 0;
        // Compose needs a moment to put its first frame up after the window gets focus.
        s.handler.postDelayed(s.uncover, 250);
        s.log("launcher shown");
    }

    private static PendingIntent launchIntent(Context c) {
        Intent i = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, 0, i, flags,
                ActivityOptions.makeCustomAnimation(c, 0, 0).toBundle());
    }

    private static void home(Context c, long delayMs) {
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + delayMs, launchIntent(c));
    }

    /** Drops a queued launch, so it cannot pull the user back after they opened an app. */
    private static void arrived(Context c) {
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        alarms.cancel(launchIntent(c));
    }

    @Override
    protected void onServiceConnected() {
        running = this;
        if (!available(this)) return; // not Fire OS: nothing to guard
        active = true;
        View view = new View(this);
        view.setBackgroundColor(Color.BLACK);
        view.setVisibility(View.GONE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE);
        lp.windowAnimations = 0;
        try {
            ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(view, lp);
            cover = view;
        } catch (RuntimeException e) {
            cover = null; // launch without a cover rather than not at all
        }
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screen, filter);
        log("service connected, cover=" + (cover != null));
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        try {
            unregisterReceiver(screen);
        } catch (IllegalArgumentException ignored) {
        }
        if (cover != null) {
            try {
                ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(cover);
            } catch (RuntimeException ignored) {
            }
        }
        active = false;
        if (running == this) running = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (!active) return;
        int type = e.getEventType();
        CharSequence pkg = e.getPackageName(), cls = e.getClassName();
        if (pkg == null) return;
        if (type == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            if (AMAZON.contentEquals(pkg)) amazonHomeHasFocus();
            return;
        }
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (!AMAZON.contentEquals(pkg)) {
            if ("com.android.systemui".contentEquals(pkg) || "android".contentEquals(pkg)) return;
            boolean own = getPackageName().contentEquals(pkg);
            if (own) {
                // The cover is our own window too, and so is a launcher event that arrives
                // after the launcher lost the screen again. Neither says the user left
                // Amazon's home.
                if (cls != null && View.class.getName().contentEquals(cls)) return;
                if (!launcherInFront) return;
            }
            if (onAmazonHome) log("left Amazon home for " + pkg + "/" + cls);
            handler.removeCallbacks(retry);
            onAmazonHome = false;
            focusRounds = 0;
            if (!own) {
                otherWindowSinceWake = true;
                arrived(this);
            }
            return;
        }
        boolean home = cls != null && AMAZON_HOME.contentEquals(cls);
        // A dialog or popup of Amazon's launcher reports a framework class and says nothing
        // about which of its screens is underneath.
        if (cls != null && cls.toString().startsWith(AMAZON)) amazonScreenIsHome = home;
        onAmazonHome = home;
        if (!home) {
            handler.removeCallbacks(retry);
            return;
        }
        focusRounds = 0;
        startRound("window event");
    }

    private void startRound(String why) {
        log("Amazon home in front (" + why + ")");
        onAmazonHome = true;
        attempts = 0;
        lastRoundAt = SystemClock.uptimeMillis();
        attempt();
    }

    /**
     * Focus events are only delivered from the window that has focus, so one from Amazon's
     * launcher means it is on screen now, whatever the last window event said. This catches a
     * HOME press on Amazon's home, and a home that outlasted a round of attempts.
     */
    private void amazonHomeHasFocus() {
        if (launcherInFront || !amazonScreenIsHome || focusRounds >= MAX_FOCUS_ROUNDS) return;
        if (SystemClock.uptimeMillis() - lastRoundAt < ROUND_MS) return;
        focusRounds++;
        startRound("focus moved, round " + focusRounds);
    }

    /**
     * Fire OS brings Amazon's home to the front once the screen is off, usually with no window
     * event. The usage log records the move, so take the screen back now and the wake shows the
     * launcher straight away. Anything this misses is left to {@link #checkAfterWake}.
     */
    private void checkAfterScreenOff() {
        handler.removeCallbacks(sleepCheck);
        // onAmazonHome: a round is already running, or gave up and the wake check tries again.
        if (running != this || launcherInFront || shownSinceScreenOff || onAmazonHome) return;
        Front log = readUsageLog();
        if (log != null && log.amazonHomeLast) {
            startRound("screen off");
            return;
        }
        if (++sleepChecks < SLEEP_CHECKS) handler.postDelayed(sleepCheck, SLEEP_CHECK_MS);
    }

    /**
     * Waking resumes what was on screen with no new window event, so ask which window has
     * focus. Anything but Amazon's home is left alone: the TV may have woken to an HDMI input.
     *
     * Amazon's home gives no accessibility root to ask, so the usage log decides for it. After a
     * long standby the log can take longer than these checks used to run to record the resume,
     * and other apps come and go in it while the screen is off. So the checks go on for longer,
     * and when the log still names nothing as resumed after the first few, Amazon's home being
     * the last home screen it saw come forward is enough.
     */
    private void checkAfterWake() {
        handler.removeCallbacks(wakeCheck);
        if (running != this) return;
        CharSequence front = frontPackage();
        Front log = front == null ? readUsageLog() : null;
        String state = "front=" + front + " log=" + log + " onAmazonHome=" + onAmazonHome
                + " amazonScreenIsHome=" + amazonScreenIsHome + " otherWindow=" + otherWindowSinceWake
                + " launcherInFront=" + launcherInFront;
        if (!state.equals(lastWakeState)) log("wake check " + wakeChecks + ": " + state);
        lastWakeState = state;
        if (launcherInFront) return;
        boolean amazonHome;
        String why = "wake";
        if (front != null) {
            amazonHome = AMAZON.contentEquals(front) && amazonScreenIsHome;
        } else if (log != null && log.resumed != null) {
            amazonHome = AMAZON_HOME.equals(log.resumed);
        } else if (onAmazonHome) {
            amazonHome = true;
        } else {
            amazonHome = log != null && log.amazonHomeLast && amazonScreenIsHome
                    && !otherWindowSinceWake && wakeChecks >= WAKE_ASSUME_AFTER;
            why = "wake, nothing resumed in the usage log";
        }
        if (amazonHome) {
            startRound(why);
            return;
        }
        if (++wakeChecks < WAKE_CHECKS) handler.postDelayed(wakeCheck, WAKE_CHECK_MS);
    }

    /** Package of the window that has focus, or null when the system cannot say. */
    private CharSequence frontPackage() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return null;
            CharSequence pkg = root.getPackageName();
            root.recycle();
            return pkg;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * The usage log since shortly before the last screen-off, or null when it cannot be read.
     * Needs the GET_USAGE_STATS app-op, set over adb:
     * appops set <package> GET_USAGE_STATS allow. Without it the log reads as empty.
     */
    private Front readUsageLog() {
        try {
            UsageStatsManager usage = (UsageStatsManager) getSystemService("usagestats");
            if (usage == null) return null;
            long now = System.currentTimeMillis();
            long from = screenOffAt > 0 ? screenOffAt - 60_000 : now - 24 * 3600_000L;
            UsageEvents events = usage.queryEvents(from, now + 1000);
            if (events == null) return null;
            Front front = new Front(MainActivity.class.getName());
            UsageEvents.Event event = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                front.add(event.getEventType(), event.getClassName());
            }
            return front;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * What a run of usage events, oldest first, says about the screen. An activity that comes
     * to the front while the screen is off leaves it again in the same moment, so only one that
     * came forward and has not left since is on screen now.
     */
    static final class Front {
        private final String launcher;
        private int events;
        /** The activity that came to the front and has not left it since, or null. */
        String resumed;
        /** Amazon's home came to the front after this launcher last did. */
        boolean amazonHomeLast;

        Front(String launcher) {
            this.launcher = launcher;
        }

        void add(int type, String cls) {
            if (cls == null) return;
            if (type == 1) { // MOVE_TO_FOREGROUND
                events++;
                resumed = cls;
                if (AMAZON_HOME.equals(cls)) amazonHomeLast = true;
                else if (launcher.equals(cls)) amazonHomeLast = false;
            } else if (type == 2) { // MOVE_TO_BACKGROUND
                events++;
                if (cls.equals(resumed)) resumed = null;
            }
        }

        @Override
        public String toString() {
            return "{events=" + events + " resumed=" + resumed + " amazonHomeLast=" + amazonHomeLast + "}";
        }
    }

    /** Launch, and try again while Amazon's home is still on top: Fire OS may drop a launch. */
    private void attempt() {
        handler.removeCallbacks(retry);
        if (running != this || !onAmazonHome || launcherInFront) return;
        if (attempts++ >= MAX_ATTEMPTS) {
            log("gave up after " + MAX_ATTEMPTS + " attempts");
            return;
        }
        log("attempt " + attempts);
        launchWhenCovered();
        handler.postDelayed(retry, REPEAT_MS);
    }

    /**
     * Shows the cover, then starts the launch once that window is visible to the window manager:
     * Android 11 and later refuse an activity start from an app with no visible window.
     */
    private void launchWhenCovered() {
        handler.removeCallbacks(launch);
        if (cover == null) {
            home(this, 0);
            return;
        }
        boolean shown = cover.getVisibility() == View.VISIBLE;
        cover.setVisibility(View.VISIBLE);
        handler.removeCallbacks(uncover);
        handler.postDelayed(uncover, COVER_MAX_MS);
        if (shown) {
            home(this, 0);
            return;
        }
        final ViewTreeObserver observer = cover.getViewTreeObserver();
        observer.addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                cover.getViewTreeObserver().removeOnPreDrawListener(this);
                handler.removeCallbacks(launch);
                home(HomeGuardService.this, SHOWN_DELAY_MS);
                return true;
            }
        });
        handler.postDelayed(launch, LAUNCH_FALLBACK_MS);
    }

    private void uncover() {
        handler.removeCallbacks(uncover);
        if (cover != null) cover.setVisibility(View.GONE);
    }

    /**
     * Logs to logcat and to a small file adb can read, because the logcat buffer on a Fire TV
     * turns over within the hour and a failed wake is usually noticed much later:
     * /sdcard/Android/data/<package>/files/home-guard.log
     */
    private void log(String msg) {
        Log.i(TAG, msg);
        try {
            File dir = getExternalFilesDir(null);
            if (dir == null) return;
            File file = new File(dir, LOG_FILE);
            if (file.length() > LOG_MAX_BYTES) file.delete();
            try (FileWriter out = new FileWriter(file, true)) {
                out.write(new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(new Date())
                        + " " + msg + "\n");
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onInterrupt() {
        // Not used
    }
}
