package io.github.kelebao.colorosclockseconds.hook;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.PaletteBank;

import java.util.Objects;

/** Optional temporary contrast result from a SystemUI color callback. */
final class RuntimePalette {
    private record Scene(PaletteBank source, int systemColor, Integer background, boolean gradient, PaletteBank.Palette primary, PaletteBank.Palette palette) {}

    private volatile PaletteBank bank;
    private volatile Scene scene;

    RuntimePalette(PaletteBank.Target target) {
        bank = PaletteBank.defaults(target);
    }

    boolean replace(PaletteBank next) {
        if (bank.encode().equals(next.encode())) return false;
        Scene previous = scene;
        bank = next;
        scene = previous == null || !next.hasAutoContrast() ? null : resolveScene(next,
                previous.systemColor(), previous.background(), previous.primary(), previous.gradient());
        return true;
    }

    boolean enabled() {
        return bank.hasAutoContrast();
    }

    PaletteBank.Palette colors(int systemColor, boolean useScene) {
        return colors(systemColor, useScene, false);
    }

    PaletteBank.Palette colors(int systemColor, boolean useScene, boolean gradient) {
        PaletteBank current = bank;
        Scene cached = scene;
        return useScene && cached != null && cached.source() == current
                && cached.systemColor() == systemColor && cached.gradient() == gradient ? cached.palette() : null;
    }

    boolean autoContrast(int systemColor) {
        return bank.autoContrast(ClockSecondsConfig.isLightStatusBarBackground(systemColor));
    }

    int primaryDirection(int systemColor, int fallback) {
        return bank.primaryDirection(ClockSecondsConfig.isLightStatusBarBackground(systemColor), fallback);
    }

    boolean resolve(int systemColor, Integer background, PaletteBank.Palette primary, boolean gradient) {
        PaletteBank current = bank;
        if (!current.hasAutoContrast()) return false;
        Scene previous = scene;
        if (previous != null && previous.source() == current && previous.systemColor() == systemColor
                && previous.gradient() == gradient && Objects.equals(previous.background(), background)
                && Objects.equals(previous.primary(), primary)) {
            return false;
        }
        Scene resolved = resolveScene(current, systemColor, background, primary, gradient);
        PaletteBank.Palette before = previous != null && previous.source() == current ? previous.palette() : null;
        scene = resolved;
        return !Objects.equals(before, resolved.palette());
    }

    private static Scene resolveScene(PaletteBank bank, int systemColor, Integer background,
                                      PaletteBank.Palette primary, boolean gradient) {
        boolean light = ClockSecondsConfig.isLightStatusBarBackground(systemColor);
        PaletteBank.Palette override = background == null ? null
                : bank.contrastOverride(light, background, primary, gradient);
        return new Scene(bank, systemColor, background, gradient, primary, override);
    }

    void clearScene() {
        scene = null;
    }
}
