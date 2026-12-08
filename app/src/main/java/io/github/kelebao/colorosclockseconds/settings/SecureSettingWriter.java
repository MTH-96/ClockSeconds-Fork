package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.util.Objects;
import java.util.function.Consumer;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;

/** Writes directly when authorized and otherwise lets the SystemUI module persist the setting. */
final class SecureSettingWriter {
    private SecureSettingWriter() {}

    static void write(Context context, String key, String value, Intent broadcast,
                      Consumer<Boolean> onResult) {
        boolean written = false;
        try {
            written = Settings.Secure.putString(context.getContentResolver(), key, value);
        } catch (RuntimeException ignored) {
            // The signature-protected receiver can write when the settings app cannot.
        }
        try {
            context.sendBroadcast(broadcast.setPackage(ClockSecondsConfig.SYSTEM_UI_PACKAGE));
        } catch (RuntimeException e) {
            onResult.accept(written);
            return;
        }
        if (written) {
            onResult.accept(true);
        } else {
            verify(context, key, value, 8, onResult);
        }
    }

    private static void verify(Context context, String key, String value, int retries,
                               Consumer<Boolean> onResult) {
        if (context instanceof Activity activity && (activity.isFinishing() || activity.isDestroyed())) {
            return;
        }
        boolean matches = false;
        try {
            String actual = Settings.Secure.getString(context.getContentResolver(), key);
            matches = Objects.equals(actual, value);
        } catch (RuntimeException ignored) {
            // Leave the write unconfirmed and retry.
        }
        if (matches) {
            onResult.accept(true);
        } else if (retries == 0) {
            onResult.accept(false);
        } else {
            new Handler(Looper.getMainLooper()).postDelayed(
                    () -> verify(context, key, value, retries - 1, onResult), 250);
        }
    }
}
