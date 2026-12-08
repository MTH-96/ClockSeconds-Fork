package io.github.kelebao.colorosclockseconds.hook;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.PaletteBank;

import java.util.Objects;

/** In-memory selections and an optional contrast result from a SystemUI color callback. */
final class RuntimePalette {
    private record Scene(PaletteBank source, int systemColor, Integer background, boolean gradient, PaletteBank.Palette primary, PaletteBank.Palette palette) {}

    private record Selection(PaletteBank source, int systemColor, PaletteBank.Palette palette) {}

    private volatile PaletteBank bank;
    private volatile Scene scene;
    private volatile Selection preferred;

    RuntimePalette(PaletteBank.Target target) {
        bank = PaletteBank.defaults(target);
    }

    boolean replace(PaletteBank next) {
        if (bank.encode().equals(next.encode())) return false;
        bank = next;
        scene = null;
        return true;
    }

    boolean enabled() {
        return bank.hasActivePalette();
    }

    PaletteBank.Palette colors(int systemColor, boolean useScene) {
        return colors(systemColor, useScene, false);
    }

    PaletteBank.Palette colors(int systemColor, boolean useScene, boolean gradient) {
        PaletteBank current = bank;
        if (!current.hasActivePalette()) return null;
        Scene cached = scene;
        if (useScene && cached != null && cached.source() == current
                && cached.systemColor() == systemColor && cached.gradient() == gradient) {
            return cached.palette();
        }
        Selection selection = preferred;
        if (selection != null && selection.source() == current && selection.systemColor() == systemColor) {
            return selection.palette();
        }
        PaletteBank.Palette result = current.active(ClockSecondsConfig.isLightStatusBarBackground(systemColor));
        preferred = new Selection(current, systemColor, result);
        return result;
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
        boolean light = ClockSecondsConfig.isLightStatusBarBackground(systemColor);
        PaletteBank.Palette selected = current.active(light);
        PaletteBank.Palette override = background == null ? null : current.contrastOverride(light, background, primary, gradient);
        PaletteBank.Palette resolved = override == null ? selected : override;
        PaletteBank.Palette before = previous != null && previous.source() == current
                ? previous.palette() : selected;
        scene = new Scene(current, systemColor, background, gradient, primary, resolved);
        return !Objects.equals(before, resolved);
    }

    void clearScene() {
        scene = null;
    }
}
