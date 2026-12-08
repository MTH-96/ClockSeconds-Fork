package io.github.kelebao.colorosclockseconds.settings;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.util.EnumMap;
import java.util.Map;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.PaletteBank;
import io.github.kelebao.colorosclockseconds.R;

/** One serial writer per target, shared by the editors across activity recreation. */
final class PaletteBankSettings {
    private static final long COLOR_SETTLE_MS = 300;
    private static final Map<PaletteBank.Target, PaletteBankSettings> EDITORS =
            new EnumMap<>(PaletteBank.Target.class);

    private final Context context;
    private final PaletteBank.Target target;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable writePending = this::flush;
    private PaletteBank stored;
    private PaletteBank working;
    private boolean writing;

    static PaletteBankSettings open(Context context, PaletteBank.Target target) {
        PaletteBankSettings settings = EDITORS.computeIfAbsent(target,
                key -> new PaletteBankSettings(context.getApplicationContext(), key));
        settings.reload();
        return settings;
    }

    private PaletteBankSettings(Context context, PaletteBank.Target target) {
        this.context = context;
        this.target = target;
    }

    void reload() {
        if (!writing && working == stored) {
            stored = PaletteBank.read(context.getContentResolver(), target);
            working = stored;
        }
    }

    PaletteBank current() {
        return working;
    }

    void update(PaletteBank next, boolean immediate) {
        if (next == working) return;
        working = next;
        handler.removeCallbacks(writePending);
        if (immediate) flush();
        else handler.postDelayed(writePending, COLOR_SETTLE_MS);
    }

    void flush() {
        handler.removeCallbacks(writePending);
        if (writing || stored == working) return;
        PaletteBank snapshot = working;
        String value = snapshot.encode();
        writing = true;
        SecureSettingWriter.write(context, target.key, value, new Intent(PaletteBank.ACTION_SET)
                .putExtra(PaletteBank.EXTRA_TARGET, target.key)
                .putExtra(ClockSecondsConfig.EXTRA_COLORS, value), ok -> {
                    writing = false;
                    if (ok) stored = snapshot;
                    else Toast.makeText(context, R.string.settings_write_failed, Toast.LENGTH_LONG).show();
                    // A newer edit may have arrived while the SystemUI write was being confirmed.
                    if (working != snapshot && !handler.hasCallbacks(writePending)) flush();
                });
    }
}
