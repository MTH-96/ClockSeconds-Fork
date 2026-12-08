package io.github.kelebao.colorosclockseconds;

/** Display mode and the inclusive upper bounds of the low and medium battery ranges. */
public record BatteryColors(int mode, int lowThrough, int mediumThrough,
                            int lowColor, int mediumColor, int highColor, boolean adaptive,
                            int lightLowColor, int lightMediumColor, int lightHighColor,
                            BatteryGradients darkGradients, BatteryGradients lightGradients) {
    public static final int NATIVE = 0;
    public static final int THRESHOLDS = 1;
    public static final int GRADIENT = 2;
    public static final int SEGMENTED_GRADIENT = 3;

    public static final BatteryColors DEFAULT =
            new BatteryColors(NATIVE, 20, 50, 0xFFE64545, 0xFFF59E0B, 0xFF2EB872);

    public BatteryColors {
        if (mode < NATIVE || mode > SEGMENTED_GRADIENT || lowThrough < 0
                || mediumThrough <= lowThrough || mediumThrough >= 100) {
            throw new IllegalArgumentException("Invalid battery color mode or limits");
        }
        lowColor |= 0xFF000000;
        mediumColor |= 0xFF000000;
        highColor |= 0xFF000000;
        lightLowColor |= 0xFF000000;
        lightMediumColor |= 0xFF000000;
        lightHighColor |= 0xFF000000;
        if (mode == SEGMENTED_GRADIENT || darkGradients != null || lightGradients != null) {
            if (darkGradients == null) darkGradients = BatteryGradients.fromSolid(lowColor, mediumColor, highColor);
            if (lightGradients == null) {
                lightGradients = BatteryGradients.fromSolid(lightLowColor, lightMediumColor, lightHighColor);
            }
        }
    }

    public BatteryColors(int mode, int lowThrough, int mediumThrough, int lowColor, int mediumColor,
                         int highColor, boolean adaptive, int lightLowColor, int lightMediumColor, int lightHighColor) {
        this(mode, lowThrough, mediumThrough, lowColor, mediumColor, highColor, adaptive,
                lightLowColor, lightMediumColor, lightHighColor, null, null);
    }

    public BatteryColors(int mode, int lowThrough, int mediumThrough,
                         int lowColor, int mediumColor, int highColor) {
        this(mode, lowThrough, mediumThrough, lowColor, mediumColor, highColor, false,
                lowColor, mediumColor, highColor);
    }

    public int colorAt(int percent) {
        return colorAt(percent, false);
    }

    public int colorAt(int percent, boolean lightBackground) {
        if (mode != THRESHOLDS || percent < 0 || percent > 100) {
            return 0;
        }
        boolean light = adaptive && lightBackground;
        return switch (rangeAt(percent)) {
            case 0 -> light ? lightLowColor : lowColor;
            case 1 -> light ? lightMediumColor : mediumColor;
            default -> light ? lightHighColor : highColor;
        };
    }

    public int rangeAt(int percent) {
        if (percent <= lowThrough) return 0;
        if (percent <= mediumThrough) return 1;
        return 2;
    }

    public boolean usesGradient() {
        return mode == GRADIENT || mode == SEGMENTED_GRADIENT;
    }

    public BatteryGradients gradients(boolean light) {
        BatteryGradients saved = light ? lightGradients : darkGradients;
        if (saved != null) return saved;
        return light ? BatteryGradients.fromSolid(lightLowColor, lightMediumColor, lightHighColor)
                : BatteryGradients.fromSolid(lowColor, mediumColor, highColor);
    }

    public String encode() {
        String prefix = mode + "," + lowThrough + "," + mediumThrough + "," + lowColor + ","
                + mediumColor + "," + highColor + "," + (adaptive ? 1 : 0) + ","
                + lightLowColor + "," + lightMediumColor + "," + lightHighColor;
        if (darkGradients == null && lightGradients == null) return prefix;
        StringBuilder encoded = new StringBuilder(prefix);
        for (int color : gradients(false).toArray()) encoded.append(',').append(color);
        for (int color : gradients(true).toArray()) encoded.append(',').append(color);
        return encoded.toString();
    }

    public static BatteryColors decode(String value) {
        if (value != null) {
            String[] parts = value.split(",", -1);
            if (parts.length == 6 || parts.length == 10 || parts.length == 10 + 2 * BatteryGradients.STOP_COUNT) {
                try {
                    int mode = Integer.parseInt(parts[0]);
                    int low = Integer.parseInt(parts[1]);
                    int medium = Integer.parseInt(parts[2]);
                    int lowColor = Integer.parseInt(parts[3]);
                    int mediumColor = Integer.parseInt(parts[4]);
                    int highColor = Integer.parseInt(parts[5]);
                    if (parts.length == 6) {
                        return new BatteryColors(mode, low, medium, lowColor, mediumColor, highColor);
                    }
                    if (!"0".equals(parts[6]) && !"1".equals(parts[6])) {
                        return DEFAULT;
                    }
                    boolean hasGradients = parts.length > 10;
                    return new BatteryColors(mode, low, medium, lowColor, mediumColor, highColor,
                            "1".equals(parts[6]), Integer.parseInt(parts[7]),
                            Integer.parseInt(parts[8]), Integer.parseInt(parts[9]),
                            hasGradients ? decodeStops(parts, 10) : null,
                            hasGradients ? decodeStops(parts, 10 + BatteryGradients.STOP_COUNT) : null);
                } catch (IllegalArgumentException ignored) {
                    // A malformed setting falls back to native rendering.
                }
            }
        }
        return DEFAULT;
    }

    private static BatteryGradients decodeStops(String[] parts, int offset) {
        int[] colors = new int[BatteryGradients.STOP_COUNT];
        for (int i = 0; i < colors.length; i++) colors[i] = Integer.parseInt(parts[offset + i]);
        return BatteryGradients.fromArray(colors);
    }
}
