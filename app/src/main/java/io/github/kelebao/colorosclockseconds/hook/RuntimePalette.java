package io.github.kelebao.colorosclockseconds.hook;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.PaletteBank;

import java.util.Arrays;
import java.util.Objects;

/** Optional temporary contrast result from a SystemUI color callback. */
final class RuntimePalette {
    private record Scene(PaletteBank source, int systemColor, Integer background, boolean gradient,
                         PaletteBank.Palette primary, PaletteBank.Palette palette, PaletteBank.Palette[] ranges) {}

    private volatile PaletteBank bank;
    private volatile Scene scene;

    RuntimePalette(PaletteBank.Target target) {
        bank = PaletteBank.defaults(target);
    }

    boolean replace(PaletteBank next) {
        if (bank.encode().equals(next.encode())) return false;
        Scene previous = scene;
        bank = next;
        if (previous == null || !next.hasAutoContrast()) {
            scene = null;
        } else {
            boolean icons = next.target() == PaletteBank.Target.ICONS && hasIconPrimary();
            scene = resolveScene(next, previous.systemColor(), previous.background(),
                    icons ? iconPrimary(previous.systemColor()) : previous.primary(),
                    icons ? next.iconGradient() : previous.gradient());
        }
        return true;
    }

    boolean enabled() {
        return bank.hasAutoContrast();
    }

    PaletteBank.Palette colors(int systemColor, boolean useScene) {
        return colors(systemColor, useScene, false);
    }

    PaletteBank.Palette colors(int systemColor, boolean useScene, boolean gradient) {
        return colors(systemColor, useScene, gradient, -1);
    }

    PaletteBank.Palette colors(int systemColor, boolean useScene, boolean gradient, int batteryRange) {
        Scene cached = scene;
        if (!useScene || cached == null || cached.source() != bank || cached.systemColor() != systemColor
                || cached.gradient() != gradient) return null;
        if (cached.ranges() == null) return cached.palette();
        return batteryRange >= 0 && batteryRange < cached.ranges().length ? cached.ranges()[batteryRange] : null;
    }

    boolean autoContrast(int systemColor) {
        return bank.autoContrast(ClockSecondsConfig.isLightStatusBarBackground(systemColor));
    }

    PaletteBank.Palette iconPrimary(int systemColor) {
        return bank.iconPrimary(ClockSecondsConfig.isLightStatusBarBackground(systemColor));
    }

    PaletteBank.Palette independentIconColors(int systemColor, boolean useScene) {
        PaletteBank.Palette backup = colors(systemColor, useScene, bank.iconGradient());
        return backup == null ? iconPrimary(systemColor) : backup;
    }

    boolean hasIconPrimary() {
        return bank.iconPrimary(false) != null;
    }

    boolean iconGradient() {
        return bank.iconGradient();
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
        return !Objects.equals(before, resolved.palette())
                || !Arrays.equals(previous == null ? null : previous.ranges(), resolved.ranges());
    }

    private static Scene resolveScene(PaletteBank bank, int systemColor, Integer background,
                                      PaletteBank.Palette primary, boolean gradient) {
        boolean light = ClockSecondsConfig.isLightStatusBarBackground(systemColor);
        PaletteBank.Palette override = null;
        PaletteBank.Palette[] ranges = null;
        if (background != null && primary != null) {
            if (bank.target() == PaletteBank.Target.BATTERY) {
                ranges = new PaletteBank.Palette[3];
                for (int range = 0; range < ranges.length; range++) {
                    ranges[range] = bank.contrastOverride(light, background, primary, gradient, range);
                }
            } else {
                override = bank.contrastOverride(light, background, primary, gradient);
            }
        }
        return new Scene(bank, systemColor, background, gradient, primary, override, ranges);
    }

    void clearScene() {
        scene = null;
    }
}
