package io.github.kelebao.colorosclockseconds;

import android.content.ContentResolver;
import android.provider.Settings;

/** Independent, opt-in outline settings for the three color pages. */
public record OutlineStyle(boolean enabled, int mode, int darkColor, int lightColor) {
    public enum Target {
        CLOCK("clock"), BATTERY("battery"), NOTIFICATION("notification");

        public final String key;

        Target(String name) {
            key = "coloros_clock_seconds_outline_" + name;
        }

        public static Target fromKey(String key) {
            for (Target target : values()) {
                if (target.key.equals(key)) return target;
            }
            return null;
        }
    }

    public static final String ACTION_SET = "io.github.kelebao.colorosclockseconds.SET_OUTLINE";
    public static final String EXTRA_KEY = "outline_key";
    public static final int AUTO = 0;
    public static final int BLACK = 1;
    public static final int WHITE = 2;
    public static final int CUSTOM = 3;
    public static final OutlineStyle DEFAULT = new OutlineStyle(false, AUTO, 0xFF000000, 0xFFFFFFFF);

    public OutlineStyle {
        if (mode < AUTO || mode > CUSTOM) mode = AUTO;
        darkColor |= 0xFF000000;
        lightColor |= 0xFF000000;
    }

    public int colorFor(int foreground, boolean lightBackground) {
        return switch (mode) {
            case BLACK -> 0xFF000000;
            case WHITE -> 0xFFFFFFFF;
            case CUSTOM -> lightBackground ? lightColor : darkColor;
            // At this luminance, black and white have equal contrast against the fill.
            default -> ClockSecondsConfig.relativeLuminance(foreground) >= 0.17913f
                    ? 0xFF000000 : 0xFFFFFFFF;
        };
    }

    public String encode() {
        return (enabled ? "1" : "0") + "," + mode + "," + darkColor + "," + lightColor;
    }

    public static OutlineStyle decode(String value) {
        if (value == null) return DEFAULT;
        String[] parts = value.split(",", -1);
        if (parts.length != 4 || (!parts[0].equals("0") && !parts[0].equals("1"))) return DEFAULT;
        try {
            return new OutlineStyle(parts[0].equals("1"), Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException ignored) {
            return DEFAULT;
        }
    }

    public static OutlineStyle read(ContentResolver resolver, Target target) {
        return decode(Settings.Secure.getString(resolver, target.key));
    }
}
