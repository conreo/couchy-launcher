package com.conreo.couchytv.remote;

import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

/** Signature-protected configuration used by the Couchy wizard and Home Launcher settings. */
public final class FireHomeProvider extends ContentProvider {
    static final String ENABLED = "enabled";
    static final String AMAZON_HOME = "com.amazon.tv.launcher";
    private static final String LAUNCHER = "com.conreo.couchytv";

    static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("fire_home", Context.MODE_PRIVATE);
    }

    static boolean isFireTv(Context context) {
        return context.getPackageManager().hasSystemFeature("amazon.hardware.fire_tv");
    }

    @Override public boolean onCreate() { return true; }

    @Override public synchronized Bundle call(String method, String arg, Bundle extras) {
        Context context = getContext();
        if (context == null || !LAUNCHER.equals(getCallingPackage())) {
            throw new SecurityException("Couchy Launcher required");
        }
        context.enforceCallingPermission("com.conreo.couchytv.permission.REMOTE_BRIDGE", null);
        long identity = Binder.clearCallingIdentity();
        try {
            Bundle result = new Bundle();
            if (!isFireTv(context)) return result;
            SharedPreferences prefs = preferences(context);
            if ("set".equals(method) && extras != null) {
                boolean requested = extras.getBoolean(ENABLED);
                if (requested && !enableAccessibilityIfNeeded(context)) return result;
                if (!prefs.edit().putBoolean(ENABLED, requested).commit()) {
                    throw new IllegalStateException("Could not save Fire TV Home setting");
                }
            }
            result.putBoolean(ENABLED, prefs.getBoolean(ENABLED, false));
            return result;
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    private static boolean enableAccessibilityIfNeeded(Context context) {
        var resolver = context.getContentResolver();
        String key = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES;
        String current = Settings.Secure.getString(resolver, key);
        var component = new ComponentName(context, RemoteAccessibilityService.class);
        List<String> services = new ArrayList<>();
        boolean present = false;
        if (current != null) {
            for (String entry : current.split(":")) {
                if (entry.isEmpty()) continue;
                services.add(entry);
                if (component.equals(ComponentName.unflattenFromString(entry))) present = true;
            }
        }
        String enabledKey = Settings.Secure.ACCESSIBILITY_ENABLED;
        boolean enabled = Settings.Secure.getInt(resolver, enabledKey, 0) != 0;
        if (present && enabled) return true;
        if (context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                != PackageManager.PERMISSION_GRANTED) return false;
        if (!present) {
            services.add(component.flattenToString());
            if (!Settings.Secure.putString(resolver, key, String.join(":", services))) return false;
        }
        return enabled || Settings.Secure.putInt(resolver, enabledKey, 1);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
}
