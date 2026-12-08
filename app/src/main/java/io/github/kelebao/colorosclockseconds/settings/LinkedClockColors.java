package io.github.kelebao.colorosclockseconds.settings;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.R;

/** Inline editor for the clock colors that status targets explicitly follow. */
final class LinkedClockColors {
    private record Edit(int value, Intent broadcast) {}

    private static LinkedClockColors instance;
    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable write = this::flush;
    private final Map<String, Edit> pending = new HashMap<>();
    private Map<String, Edit> writing = Collections.emptyMap();
    private int unfinished;
    private boolean failed;

    static LinkedClockColors open(Context context) {
        if (instance == null) instance = new LinkedClockColors(context.getApplicationContext());
        return instance;
    }

    private LinkedClockColors(Context context) {
        this.context = context;
    }

    int intValue(String key, int fallback) {
        Edit value = pending.get(key);
        if (value == null) value = writing.get(key);
        return value == null ? Settings.Secure.getInt(context.getContentResolver(), key, fallback) : value.value();
    }

    int digit(int slot, boolean light, int fallback) {
        int color = intValue(ClockSecondsConfig.DIGIT_COLOR_KEYS[slot], fallback);
        return light ? intValue(ClockSecondsConfig.digitLightKey(slot), color) : color;
    }

    int endpoint(int stop, boolean light) {
        int fallback = ClockSecondsConfig.GRADIENT_COLOR_AUTO;
        int color = intValue(ClockSecondsConfig.gradientStopKey(stop), fallback);
        return light ? intValue(ClockSecondsConfig.gradientStopLightKey(stop), color) : color;
    }

    void setColor(boolean gradient, boolean light, int index, int color) {
        queueColor(gradient, light, index, gradient ? ClockSecondsConfig.encodeGradientColor(color) : color);
        schedule(gradient);
    }

    void applyPreset(boolean gradient, boolean light, int[] colors) {
        for (int i = 0; i < colors.length; i++) queueColor(gradient, light, i, colors[i]);
        schedule(gradient);
        flush();
    }

    private void queueColor(boolean gradient, boolean light, int index, int color) {
        if (gradient) {
            int stop = index == 0 ? 0 : ClockSecondsConfig.GRADIENT_STOP_COUNT - 1;
            String key = light ? ClockSecondsConfig.gradientStopLightKey(stop)
                    : ClockSecondsConfig.gradientStopKey(stop);
            String action = light ? ClockSecondsConfig.ACTION_SET_GRADIENT_LIGHT_COLOR
                    : ClockSecondsConfig.ACTION_SET_GRADIENT_COLOR;
            putColor(key, action, stop, color);
        } else {
            String key = light ? ClockSecondsConfig.digitLightKey(index)
                    : ClockSecondsConfig.DIGIT_COLOR_KEYS[index];
            String action = light ? ClockSecondsConfig.ACTION_SET_DIGIT_LIGHT_COLOR
                    : ClockSecondsConfig.ACTION_SET_DIGIT_COLOR;
            putColor(key, action, index, color);
        }
    }

    private void schedule(boolean gradient) {
        int enabled = gradient ? 1 : 0;
        if (intValue(ClockSecondsConfig.GRADIENT_ENABLED_KEY, 0) != enabled) {
            pending.put(ClockSecondsConfig.GRADIENT_ENABLED_KEY, new Edit(enabled,
                    new Intent(ClockSecondsConfig.ACTION_SET_GRADIENT)
                            .putExtra(ClockSecondsConfig.EXTRA_ENABLED, enabled)));
        }
        handler.removeCallbacks(write);
        handler.postDelayed(write, 300);
    }

    private void putColor(String key, String action, int slot, int color) {
        pending.put(key, new Edit(color, new Intent(action)
                .putExtra(ClockSecondsConfig.EXTRA_SLOT, slot)
                .putExtra(ClockSecondsConfig.EXTRA_COLOR, color)));
    }

    void flush() {
        handler.removeCallbacks(write);
        if (unfinished != 0 || pending.isEmpty()) return;
        Map<String, Edit> batch = new HashMap<>(pending);
        pending.clear();
        writing = batch;
        unfinished = batch.size();
        failed = false;
        for (var entry : batch.entrySet()) {
            Edit edit = entry.getValue();
            SecureSettingWriter.write(context, entry.getKey(), Integer.toString(edit.value()),
                    edit.broadcast(), ok -> {
                        failed |= !ok;
                        if (--unfinished != 0) return;
                        writing = Collections.emptyMap();
                        if (failed) Toast.makeText(context, R.string.settings_write_failed, Toast.LENGTH_LONG).show();
                        if (!pending.isEmpty() && !handler.hasCallbacks(write)) flush();
                    });
        }
    }
}
