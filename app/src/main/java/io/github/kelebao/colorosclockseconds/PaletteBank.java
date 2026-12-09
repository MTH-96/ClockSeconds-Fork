package io.github.kelebao.colorosclockseconds;

import android.content.ContentResolver;
import android.provider.Settings;

import java.util.Arrays;

/** Three editable alternatives per background, with independent selections for each target. */
public final class PaletteBank {
    public static final int SLOT_COUNT = 3;
    public static final int ORIGINAL = -1;
    public static final int INHERIT_DIRECTION = -1;
    public static final String ACTION_SET = "io.github.kelebao.colorosclockseconds.SET_PALETTE_BANK";
    public static final String EXTRA_TARGET = "palette_bank_target";

    public enum Target {
        CLOCK("clock", 6, 4.5f), BATTERY("battery", 3, 4.5f), ICONS("icons", 3, 3f);

        public final String key;
        public final int colorCount;
        final float minimumContrast;

        Target(String suffix, int colorCount, float minimumContrast) {
            this.key = "coloros_clock_seconds_palette_bank_" + suffix;
            this.colorCount = colorCount;
            this.minimumContrast = minimumContrast;
        }

        public static Target fromKey(String key) {
            for (Target target : values()) {
                if (target.key.equals(key)) return target;
            }
            return null;
        }
    }

    public static final class Palette {
        private final int[] colors;
        private final int[] gradient;
        private final int direction;

        public Palette(int... colors) {
            this(colors, null, INHERIT_DIRECTION);
        }

        private Palette(int[] colors, int[] gradient, int direction) {
            this.colors = opaque(colors);
            this.gradient = gradient == null ? null : opaque(gradient);
            this.direction = checkedDirection(direction);
        }

        private static int[] opaque(int[] colors) {
            if (colors.length < 2) throw new IllegalArgumentException("At least two colors required");
            int[] result = colors.clone();
            for (int i = 0; i < result.length; i++) result[i] |= 0xFF000000;
            return result;
        }

        private int[] stops() {
            return gradient == null ? colors : gradient;
        }

        public int[] gradientColors() {
            return stops().clone();
        }

        public int gradientEdge(boolean end) {
            int[] stops = stops();
            return stops[end ? stops.length - 1 : 0];
        }

        public Palette withGradient(int... stops) {
            if (stops.length != 2 && stops.length != Target.CLOCK.colorCount) {
                throw new IllegalArgumentException("Invalid gradient stop count");
            }
            return new Palette(colors, stops, direction);
        }

        public int directionOr(int fallback) {
            return direction == INHERIT_DIRECTION ? fallback : direction;
        }

        public Palette withDirection(int value) {
            return value == direction ? this : new Palette(colors, gradient, value);
        }

        public Palette withColors(int[] values) {
            return new Palette(values, gradient, direction);
        }

        public BatteryGradients batteryGradients() {
            return gradient != null && gradient.length == BatteryGradients.STOP_COUNT
                    ? BatteryGradients.fromArray(gradient)
                    : BatteryGradients.fromSolid(colors[0], colors[1], colors[2]);
        }

        public boolean hasGradientStops() {
            return gradient != null;
        }

        public int size() {
            return colors.length;
        }

        public int at(int index) {
            return colors[index];
        }

        public int[] toArray() {
            return colors.clone();
        }

        public int sample(float position) {
            float offset = Math.max(0f, Math.min(1f, position)) * (colors.length - 1);
            int left = Math.min((int) offset, colors.length - 2);
            return PaletteMix.blend(colors[left], colors[left + 1], offset - left);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Palette palette && Arrays.equals(colors, palette.colors)
                    && Arrays.equals(gradient, palette.gradient) && direction == palette.direction;
        }

        @Override
        public int hashCode() {
            return 31 * (31 * Arrays.hashCode(colors) + Arrays.hashCode(gradient)) + direction;
        }
    }

    private final Target target;
    private final Palette[][] groups;
    // Present after icons first use their independent palette. Unconfigured installations keep native tint.
    private final Palette[] iconPrimary;
    private final boolean iconGradient;
    private final int autoMask;
    private final int darkDirection;
    private final int lightDirection;

    private PaletteBank(Target target, Palette[][] groups, int autoMask, int darkDirection, int lightDirection,
                        Palette[] iconPrimary, boolean iconGradient) {
        this.iconPrimary = iconPrimary;
        this.iconGradient = iconGradient;
        this.target = target;
        this.groups = groups;
        this.autoMask = autoMask;
        this.darkDirection = checkedDirection(darkDirection);
        this.lightDirection = checkedDirection(lightDirection);
    }

    private static int checkedDirection(int value) {
        if (value < INHERIT_DIRECTION || value >= ClockSecondsConfig.GRADIENT_DIRECTION_COUNT) {
            throw new IllegalArgumentException("Invalid gradient direction");
        }
        return value;
    }

    private static int flag(boolean light) {
        return light ? 2 : 1;
    }

    public boolean autoContrast(boolean light) {
        return (autoMask & flag(light)) != 0;
    }

    public boolean hasAutoContrast() {
        return autoMask != 0;
    }

    public PaletteBank withAutoContrast(boolean light, boolean enabled) {
        if (autoContrast(light) == enabled) return this;
        int mask = enabled ? autoMask | flag(light) : autoMask & ~flag(light);
        return new PaletteBank(target, groups, mask, darkDirection, lightDirection, iconPrimary, iconGradient);
    }

    public int primaryDirection(boolean light, int fallback) {
        int value = light ? lightDirection : darkDirection;
        return value == INHERIT_DIRECTION ? fallback : value;
    }

    public PaletteBank withPrimaryDirection(boolean light, int direction) {
        if (primaryDirection(light, INHERIT_DIRECTION) == direction) return this;
        return new PaletteBank(target, groups, autoMask, light ? darkDirection : direction,
                light ? direction : lightDirection, iconPrimary, iconGradient);
    }

    private static final PaletteBank[] DEFAULTS = Arrays.stream(Target.values())
            .map(PaletteBank::createDefaults).toArray(PaletteBank[]::new);

    public static PaletteBank defaults(Target target) {
        return DEFAULTS[target.ordinal()];
    }

    private static PaletteBank createDefaults(Target target) {
        Palette[][] groups = new Palette[2][SLOT_COUNT];
        for (int side = 0; side < groups.length; side++) {
            for (int slot = 0; slot < SLOT_COUNT; slot++) {
                Palette palette = PaletteMix.builtin(target, side == 1, slot);
                groups[side][slot] = target == Target.CLOCK
                        ? palette.withGradient(palette.gradientEdge(false), palette.gradientEdge(true))
                        : palette;
            }
        }
        return new PaletteBank(target, groups, 0, INHERIT_DIRECTION, INHERIT_DIRECTION, null, false);
    }

    public Target target() {
        return target;
    }

    public Palette iconPrimary(boolean light) {
        return iconPrimary == null ? null : iconPrimary[light ? 1 : 0];
    }

    public boolean iconGradient() {
        return iconGradient;
    }

    public PaletteBank withIconColors(Palette dark, Palette light, boolean gradient) {
        if (target != Target.ICONS || dark.size() != target.colorCount || light.size() != target.colorCount
                || dark.gradient == null || dark.gradient.length != 2 || light.gradient == null || light.gradient.length != 2) {
            throw new IllegalArgumentException("Expected two icon palettes");
        }
        return new PaletteBank(target, groups, autoMask, darkDirection, lightDirection,
                new Palette[]{dark, light}, gradient);
    }

    /** Copy both clock backgrounds once, including AUTO endpoints and gradient direction. */
    public PaletteBank initializeIconColors(ContentResolver resolver) {
        if (target != Target.ICONS || iconPrimary != null) return this;
        int[] digits = ClockSecondsConfig.getDigitColors(resolver);
        PaletteBank clock = read(resolver, Target.CLOCK);
        int direction = ClockSecondsConfig.getGradientDirection(resolver);
        PaletteBank result = this;
        Palette[] primaries = new Palette[2];
        for (int side = 0; side < primaries.length; side++) {
            boolean light = side == 1;
            boolean useLight = light && ClockSecondsConfig.isAdaptiveColorEnabled(resolver)
                    && ClockSecondsConfig.isLightPaletteUsed(resolver);
            int systemText = light ? 0xFF1D142B : 0xFFF6F0FF;
            int last = digits.length - 1;
            int firstDigit = ClockSecondsConfig.resolvePaletteColor(digits[0],
                    ClockSecondsConfig.getDigitLightColor(resolver, 0), useLight);
            int lastDigit = ClockSecondsConfig.resolvePaletteColor(digits[last],
                    ClockSecondsConfig.getDigitLightColor(resolver, last), useLight);
            int start = clockEndpoint(resolver, useLight, 0, firstDigit);
            int end = clockEndpoint(resolver, useLight, ClockSecondsConfig.GRADIENT_STOP_COUNT - 1, lastDigit);
            // In mono mode the system row continues from the last clock digit back to the first.
            int left = ClockSecondsConfig.renderDigitColor(lastDigit, systemText, true);
            int right = ClockSecondsConfig.renderDigitColor(firstDigit, systemText, true);
            primaries[side] = new Palette(left, PaletteMix.blend(left, right, 0.5f), right)
                    .withGradient(ClockSecondsConfig.renderDigitColor(start, systemText, true),
                            ClockSecondsConfig.renderDigitColor(end, systemText, true));
            result = result.withPrimaryDirection(light, primaryDirection(light, clock.primaryDirection(light, direction)));
        }
        return result.withIconColors(primaries[0], primaries[1], ClockSecondsConfig.isGradientEnabled(resolver));
    }

    private static int clockEndpoint(ContentResolver resolver, boolean light, int index, int digit) {
        Integer override = light ? ClockSecondsConfig.getGradientStopLightColor(resolver, index) : null;
        int color = override == null ? ClockSecondsConfig.getGradientStopColor(resolver, index) : override;
        return color == ClockSecondsConfig.GRADIENT_COLOR_AUTO ? digit : color;
    }

    public Palette slot(boolean light, int index) {
        return groups[light ? 1 : 0][index];
    }

    public PaletteBank withSlot(boolean light, int index, Palette palette) {
        if (palette.size() != target.colorCount) throw new IllegalArgumentException("Invalid color count");
        int side = light ? 1 : 0;
        if (groups[side][index].equals(palette)) return this;
        Palette[][] updated = groups.clone();
        updated[side] = groups[side].clone();
        updated[side][index] = palette;
        return new PaletteBank(target, updated, autoMask, darkDirection, lightDirection, iconPrimary, iconGradient);
    }

    /** A scene override is evaluated only for the primary color on an identifiable background. */
    public Palette contrastOverride(boolean light, int background, Palette primary, boolean gradient) {
        return contrastOverride(light, background, primary, gradient, -1);
    }

    public Palette contrastOverride(boolean light, int background, Palette primary, boolean gradient, int batteryRange) {
        if (!autoContrast(light) || primary == null) return null;
        float bestScore = score(primary, background, gradient, batteryRange);
        if (bestScore >= target.minimumContrast) return null;
        Palette best = null;
        for (int i = 0; i < SLOT_COUNT; i++) {
            Palette candidate = slot(light, i);
            float contrast = score(candidate, background, gradient, batteryRange);
            if (contrast > bestScore) {
                best = candidate;
                bestScore = contrast;
            }
        }
        return best;
    }

    private float score(Palette palette, int background, boolean gradient, int batteryRange) {
        if (target == Target.BATTERY && batteryRange >= 0) {
            int[] stops = gradient ? palette.batteryGradients().stops(batteryRange)
                    : new int[]{palette.at(batteryRange), palette.at(batteryRange)};
            return PaletteMix.minimumContrast(new Palette(stops), background);
        }
        if (gradient && target == Target.ICONS) {
            return PaletteMix.minimumContrast(new Palette(palette.gradientEdge(false), palette.gradientEdge(true)), background);
        }
        if (!gradient) return PaletteMix.minimumContrast(palette, background);
        int[] stops = target == Target.BATTERY && palette.size() == Target.BATTERY.colorCount
                ? palette.batteryGradients().toArray() : palette.stops();
        return PaletteMix.minimumContrast(new Palette(stops), background);
    }

    public String encode() {
        // Keep the former selection fields so older builds can still read the saved colors.
        StringBuilder value = new StringBuilder().append(ORIGINAL).append(',').append(ORIGINAL);
        if (autoMask != 0 || darkDirection != INHERIT_DIRECTION || lightDirection != INHERIT_DIRECTION) {
            value.append(',').append(autoMask).append(',').append(darkDirection).append(',').append(lightDirection);
        }
        for (Palette[] group : groups) {
            for (Palette palette : group) {
                appendPalette(value, palette);
            }
        }
        if (iconPrimary != null) {
            value.append(';').append(iconGradient ? 1 : 0);
            for (Palette palette : iconPrimary) appendPalette(value, palette);
        }
        return value.toString();
    }

    private static void appendPalette(StringBuilder value, Palette palette) {
        appendColors(value.append(';'), palette.colors);
        if (palette.gradient != null) appendColors(value.append('/'), palette.gradient);
        if (palette.direction != INHERIT_DIRECTION) value.append('@').append(palette.direction);
    }

    private static void appendColors(StringBuilder value, int[] colors) {
        value.append(colors[0]);
        for (int i = 1; i < colors.length; i++) value.append(',').append(colors[i]);
    }

    private static int[] parseColors(String value) {
        String[] raw = value.split(",", -1);
        int[] colors = new int[raw.length];
        for (int i = 0; i < raw.length; i++) colors[i] = Integer.parseInt(raw[i]);
        return colors;
    }

    private static Palette parsePalette(Target target, String value) {
        String[] style = value.split("@", -1);
        if (style.length > 2) throw new IllegalArgumentException("Invalid palette");
        String[] raw = style[0].split("/", -1);
        if (raw.length > 2) throw new IllegalArgumentException("Invalid palette");
        int[] colors = parseColors(raw[0]);
        if (colors.length != target.colorCount) throw new IllegalArgumentException("Invalid palette");
        Palette palette = new Palette(colors);
        if (raw.length == 2) {
            int[] stops = parseColors(raw[1]);
            if (target == Target.BATTERY && stops.length != BatteryGradients.STOP_COUNT
                    || target == Target.ICONS && stops.length != 2) throw new IllegalArgumentException("Invalid palette");
            palette = palette.withGradient(stops);
        }
        if (style.length == 2) palette = palette.withDirection(Integer.parseInt(style[1]));
        return palette;
    }

    public static PaletteBank decode(Target target, String value) {
        if (value == null || value.length() > 1024) return defaults(target);
        String[] parts = value.split(";", -1);
        int baseSize = 1 + 2 * SLOT_COUNT;
        boolean hasPrimary = target == Target.ICONS && parts.length == baseSize + 3;
        if (!hasPrimary && parts.length != baseSize) return defaults(target);
        try {
            String[] selections = parts[0].split(",", -1);
            if (selections.length != 2 && selections.length != 5) return defaults(target);
            Palette[][] groups = new Palette[2][SLOT_COUNT];
            for (int side = 0; side < groups.length; side++) {
                for (int index = 0; index < SLOT_COUNT; index++) {
                    groups[side][index] = parsePalette(target, parts[1 + side * SLOT_COUNT + index]);
                }
            }
            // Older versions allowed a manual override. Keep its colors and ignore its selection.
            PaletteBank bank = selections.length == 2 ? new PaletteBank(target, groups, 0, INHERIT_DIRECTION, INHERIT_DIRECTION, null, false)
                    : new PaletteBank(target, groups, Integer.parseInt(selections[2]) & 3,
                            Integer.parseInt(selections[3]), Integer.parseInt(selections[4]), null, false);
            if (!hasPrimary) return bank;
            if (!parts[baseSize].equals("0") && !parts[baseSize].equals("1")) return bank;
            try {
                return bank.withIconColors(parsePalette(target, parts[baseSize + 1]),
                        parsePalette(target, parts[baseSize + 2]), parts[baseSize].equals("1"));
            } catch (IllegalArgumentException invalidPrimary) {
                return bank;
            }
        } catch (IllegalArgumentException ignored) {
            return defaults(target);
        }
    }

    public static PaletteBank read(ContentResolver resolver, Target target) {
        return decode(target, Settings.Secure.getString(resolver, target.key));
    }
}
