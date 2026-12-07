package com.conreo.couchytv.remote;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import com.conreo.couchytv.remote.ipc.IRemoteCompanion;
import com.conreo.couchytv.remote.ipc.IRemoteHost;

import java.io.FileDescriptor;
import java.io.PrintWriter;

/** Owns the Android grant. Mappings and key gesture interpretation stay in Couchy. */
public final class RemoteAccessibilityService extends AccessibilityService {
    private static final String COUCHY = "com.conreo.couchytv";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable retry = this::connectHost;
    private boolean active;
    private boolean bound;
    private IRemoteHost host;
    private IBinder connectedBinder;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            host = IRemoteHost.Stub.asInterface(binder);
            connectedBinder = binder;
            try {
                host.connect(new CompanionApi(binder));
            } catch (RemoteException error) {
                retryConnection();
            }
        }

        @Override public void onServiceDisconnected(ComponentName name) { resetHost(); }
        @Override public void onBindingDied(ComponentName name) { retryConnection(); }
        @Override public void onNullBinding(ComponentName name) { retryConnection(); }
    };

    private final class CompanionApi extends IRemoteCompanion.Stub {
        private final IBinder owner;

        CompanionApi(IBinder owner) { this.owner = owner; }

        private void dispatch(Runnable action) {
            // A stale callback from before a launcher update cannot alter the new connection.
            main.post(() -> { if (active && connectedBinder == owner) action.run(); });
        }

        @Override public void requestKeyFilter(boolean enabled) { dispatch(() -> setKeyFilter(enabled)); }

        @Override public void openCouchy() {
            dispatch(() -> {
                try {
                    startActivity(new Intent().setClassName(COUCHY, COUCHY + ".MainActivity")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                } catch (ActivityNotFoundException ignored) { }
            });
        }

        @Override public void runGlobalAction(int action) {
            dispatch(() -> {
                if (action != GLOBAL_ACTION_HOME && action != GLOBAL_ACTION_RECENTS
                        && action != GLOBAL_ACTION_LOCK_SCREEN && action != GLOBAL_ACTION_POWER_DIALOG) return;
                if (!performGlobalAction(action) && host != null) {
                    try { host.globalActionFailed(action); }
                    catch (RemoteException ignored) { }
                }
            });
        }
    }

    @Override protected void onServiceConnected() {
        active = true;
        connectHost();
    }

    private void connectHost() {
        if (!active || bound) return;
        if (getPackageManager().checkSignatures(getPackageName(), COUCHY) == PackageManager.SIGNATURE_MATCH) {
            Intent intent = new Intent().setClassName(COUCHY, COUCHY + ".RemoteButtonService");
            try { bound = bindService(intent, connection, Context.BIND_AUTO_CREATE); }
            catch (SecurityException ignored) { }
        }
        if (!bound) main.postDelayed(retry, 2_000);
    }

    private void resetHost() {
        connectedBinder = null;
        host = null;
        setKeyFilter(false);
    }

    private void retryConnection() {
        resetHost();
        if (bound) unbindService(connection);
        bound = false;
        main.removeCallbacks(retry);
        if (active) main.postDelayed(retry, 1_000);
    }

    private void setKeyFilter(boolean enabled) {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        int flag = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        int flags = enabled ? info.flags | flag : info.flags & ~flag;
        if (info.flags != flags) {
            info.flags = flags;
            setServiceInfo(info);
        }
    }

    @Override protected boolean onKeyEvent(KeyEvent event) {
        if (host == null) return false;
        try { return host.filterKey(event); }
        catch (RemoteException disconnected) {
            retryConnection();
            return false;
        }
    }

    @Override public void onInterrupt() {
        if (host != null) {
            try { host.interruptKeys(); }
            catch (RemoteException ignored) { }
        }
    }

    @Override protected void dump(FileDescriptor fd, PrintWriter writer, String[] args) {
        AccessibilityServiceInfo info = getServiceInfo();
        writer.println("Filtering keys: " + (info != null &&
                (info.flags & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) != 0));
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override public void onDestroy() {
        active = false;
        retryConnection();
        super.onDestroy();
    }
}
