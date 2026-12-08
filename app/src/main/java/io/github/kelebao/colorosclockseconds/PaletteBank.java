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
    private final int darkSlot;
    private final int lightSlot;
    private final int autoMask;
    private final int darkDirection;
    private final int lightDirection;

    private PaletteBank(Target target, Palette[][] groups, int darkSlot, int lightSlot) {
        this(target, groups, darkSlot, lightSlot, 0, INHERIT_DIRECTION, INHERIT_DIRECTION);
    }

    private PaletteBank(Target target, Palette[][] groups, int darkSlot, int lightSlot,
                        int autoMask, int darkDirection, int lightDirection) {
        this.target = target;
        this.groups = groups;
        this.darkSlot = darkSlot;
        this.lightSlot = lightSlot;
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
        return new PaletteBank(target, groups,
                light || !enabled ? darkSlot : ORIGINAL, !light || !enabled ? lightSlot : ORIGINAL,
                mask, darkDirection, lightDirection);
    }

    public int primaryDirection(boolean light, int fallback) {
        int value = light ? lightDirection : darkDirection;
        return value == INHERIT_DIRECTION ? fallback : value;
    }

    public PaletteBank withPrimaryDirection(boolean light, int direction) {
        return new PaletteBank(target, groups, darkSlot, lightSlot, autoMask,
                light ? darkDirection : direction, light ? direction : lightDirection);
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
        return new PaletteBank(target, groups, ORIGINAL, ORIGINAL);
    }

    public Target target() {
        return target;
    }

    public int selected(boolean light) {
        return light ? lightSlot : darkSlot;
    }

    public boolean hasActivePalette() {
        return darkSlot != ORIGINAL || lightSlot != ORIGINAL || hasAutoContrast();
    }

    public Palette slot(boolean light, int index) {
        return groups[light ? 1 : 0][index];
    }

    public Palette active(boolean light) {
        int index = selected(light);
        return index == ORIGINAL ? null : slot(light, index);
    }

    public PaletteBank withSelection(boolean light, int index) {
        if (index < ORIGINAL || index >= SLOT_COUNT) throw new IllegalArgumentException("Invalid slot");
        if (selected(light) == index) return this;
        return new PaletteBank(target, groups, light ? darkSlot : index, light ? index : lightSlot,
                index == ORIGINAL ? autoMask : autoMask & ~flag(light), darkDirection, lightDirection);
    }

    public PaletteBank withSlot(boolean light, int index, Palette palette) {
        if (palette.size() != target.colorCount) throw new IllegalArgumentException("Invalid color count");
        int side = light ? 1 : 0;
        Palette[][] updated = groups.clone();
        updated[side] = groups[side].clone();
        updated[side][index] = palette;
        return new PaletteBank(target, updated, darkSlot, lightSlot, autoMask, darkDirection, lightDirection);
    }

    /** A scene override is evaluated only for the primary color on an identifiable background. */
    public Palette contrastOverride(boolean light, int background, Palette primary, boolean gradient) {
        if (!autoContrast(light) || primary == null
                || score(primary, background, gradient) >= target.minimumContrast) return null;
        Palette best = null;
        float bestScore = 0;
        for (int i = 0; i < SLOT_COUNT; i++) {
            Palette candidate = slot(light, i);
            float contrast = score(candidate, background, gradient);
            if (contrast > bestScore) {
                best = candidate;
                bestScore = contrast;
            }
        }
        return best;
    }

    private static float score(Palette palette, int background, boolean gradient) {
        return PaletteMix.minimumContrast(gradient ? new Palette(palette.stops()) : palette, background);
    }

    public String encode() {
        StringBuilder value = new StringBuilder().append(darkSlot).append(',').append(lightSlot);
        if (autoMask != 0 || darkDirection != INHERIT_DIRECTION || lightDirection != INHERIT_DIRECTION) {
            value.append(',').append(autoMask).append(',').append(darkDirection).append(',').append(lightDirection);
        }
        for (Palette[] group : groups) {
            for (Palette palette : group) {
                appendColors(value.append(';'), palette.colors);
                if (palette.gradient != null) appendColors(value.append('/'), palette.gradient);
                if (palette.direction != INHERIT_DIRECTION) value.append('@').append(palette.direction);
            }
        }
        return value.toString();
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

    public static PaletteBank decode(Target target, String value) {
        if (value == null || value.length() > 1024) return defaults(target);
        String[] parts = value.split(";", -1);
        if (parts.length != 1 + 2 * SLOT_COUNT) return defaults(target);
        try {
            String[] selections = parts[0].split(",", -1);
            if (selections.length != 2 && selections.length != 5) return defaults(target);
            Palette[][] groups = new Palette[2][SLOT_COUNT];
            for (int side = 0; side < groups.length; side++) {
                for (int index = 0; index < SLOT_COUNT; index++) {
                    String[] style = parts[1 + side * SLOT_COUNT + index].split("@", -1);
                    if (style.length > 2) return defaults(target);
                    String[] raw = style[0].split("/", -1);
                    if (raw.length > (target == Target.CLOCK ? 2 : 1)) return defaults(target);
                    int[] colors = parseColors(raw[0]);
                    if (colors.length != target.colorCount) return defaults(target);
                    Palette palette = new Palette(colors);
                    if (raw.length == 2) palette = palette.withGradient(parseColors(raw[1]));
                    if (style.length == 2) palette = palette.withDirection(Integer.parseInt(style[1]));
                    groups[side][index] = palette;
                }
            }
            PaletteBank bank = selections.length == 2 ? new PaletteBank(target, groups, ORIGINAL, ORIGINAL)
                    : new PaletteBank(target, groups, ORIGINAL, ORIGINAL, Integer.parseInt(selections[2]) & 3,
                            Integer.parseInt(selections[3]), Integer.parseInt(selections[4]));
            return bank.withSelection(false, Integer.parseInt(selections[0]))
                    .withSelection(true, Integer.parseInt(selections[1]));
        } catch (IllegalArgumentException ignored) {
            return defaults(target);
        }
    }

    public static PaletteBank read(ContentResolver resolver, Target target) {
        return decode(target, Settings.Secure.getString(resolver, target.key));
    }
}
