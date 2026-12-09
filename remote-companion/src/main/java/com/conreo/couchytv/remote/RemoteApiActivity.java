package com.conreo.couchytv.remote;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;

/** Headless settings entry points for the signature-verified launcher. */
public final class RemoteApiActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            Intent destination = switch (getIntent().getAction() == null ? "" : getIntent().getAction()) {
                case "com.conreo.couchytv.remote.OPEN_ACCESSIBILITY" ->
                    new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                case "com.conreo.couchytv.remote.OPEN_APP_INFO" ->
                    new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null));
                default -> null;
            };
            if (destination != null) {
                startActivity(destination.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                        | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
            }
        } catch (ActivityNotFoundException unavailable) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            catch (ActivityNotFoundException ignored) { }
        } finally {
            finish();
        }
    }
}
