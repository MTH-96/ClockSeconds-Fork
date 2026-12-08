package io.github.kelebao.colorosclockseconds;

import android.content.ContentResolver;
import android.provider.Settings;

import java.util.Arrays;

/** Three editable alternatives per background, with independent selections for each target. */
public final class PaletteBank {
    public static final int SLOT_COUNT = 3;
    public static final int ORIGINAL = -1;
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

        public Palette(int... colors) {
            this(colors, null);
        }

        private Palette(int[] colors, int[] gradient) {
            this.colors = opaque(colors);
            this.gradient = gradient == null ? null : opaque(gradient);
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
            return new Palette(colors, stops);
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
                    && Arrays.equals(gradient, palette.gradient);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(colors) + Arrays.hashCode(gradient);
        }
    }

    private final Target target;
    private final Palette[][] groups;
    private final int darkSlot;
    private final int lightSlot;

    private PaletteBank(Target target, Palette[][] groups, int darkSlot, int lightSlot) {
        this.target = target;
        this.groups = groups;
        this.darkSlot = darkSlot;
        this.lightSlot = lightSlot;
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
        return darkSlot != ORIGINAL || lightSlot != ORIGINAL;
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
        return new PaletteBank(target, groups, light ? darkSlot : index, light ? index : lightSlot);
    }

    public PaletteBank withSlot(boolean light, int index, Palette palette) {
        if (palette.size() != target.colorCount) throw new IllegalArgumentException("Invalid color count");
        int side = light ? 1 : 0;
        Palette[][] updated = groups.clone();
        updated[side] = groups[side].clone();
        updated[side][index] = palette;
        return new PaletteBank(target, updated, darkSlot, lightSlot);
    }

    /** Called only when a system color callback can identify a uniform, opaque local background. */
    public Palette forBackground(boolean light, int background) {
        return forBackground(light, background, false);
    }

    public Palette forBackground(boolean light, int background, boolean gradient) {
        int preferred = selected(light);
        if (preferred == ORIGINAL) return null;
        for (int offset = 0; offset < SLOT_COUNT; offset++) {
            Palette candidate = slot(light, (preferred + offset) % SLOT_COUNT);
            Palette check = gradient ? new Palette(candidate.stops()) : candidate;
            if (PaletteMix.fits(check, background, target.minimumContrast)) return candidate;
        }
        Palette selected = active(light);
        int[] adjusted = gradient ? selected.gradientColors() : selected.toArray();
        for (int i = 0; i < adjusted.length; i++) {
            adjusted[i] = PaletteMix.ensureContrast(adjusted[i], background, target.minimumContrast);
        }
        if (!PaletteMix.fits(new Palette(adjusted), background, target.minimumContrast)) {
            Arrays.fill(adjusted, PaletteMix.contrastInk(background));
        }
        return gradient ? selected.withGradient(adjusted) : new Palette(adjusted, selected.gradient);
    }

    public String encode() {
        StringBuilder value = new StringBuilder().append(darkSlot).append(',').append(lightSlot);
        for (Palette[] group : groups) {
            for (Palette palette : group) {
                appendColors(value.append(';'), palette.colors);
                if (palette.gradient != null) appendColors(value.append('/'), palette.gradient);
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
            if (selections.length != 2) return defaults(target);
            Palette[][] groups = new Palette[2][SLOT_COUNT];
            for (int side = 0; side < groups.length; side++) {
                for (int index = 0; index < SLOT_COUNT; index++) {
                    String[] raw = parts[1 + side * SLOT_COUNT + index].split("/", -1);
                    if (raw.length > (target == Target.CLOCK ? 2 : 1)) return defaults(target);
                    int[] colors = parseColors(raw[0]);
                    if (colors.length != target.colorCount) return defaults(target);
                    Palette palette = new Palette(colors);
                    groups[side][index] = raw.length == 1 ? palette : palette.withGradient(parseColors(raw[1]));
                }
            }
            return new PaletteBank(target, groups, ORIGINAL, ORIGINAL)
                    .withSelection(false, Integer.parseInt(selections[0]))
                    .withSelection(true, Integer.parseInt(selections[1]));
        } catch (IllegalArgumentException ignored) {
            return defaults(target);
        }
    }

    public static PaletteBank read(ContentResolver resolver, Target target) {
        return decode(target, Settings.Secure.getString(resolver, target.key));
    }
}
