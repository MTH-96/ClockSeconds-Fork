package io.github.kelebao.colorosclockseconds;

/** Two endpoints for each of the low, medium, and high battery ranges. */
public record BatteryGradients(int lowStart, int lowEnd, int mediumStart, int mediumEnd,
                               int highStart, int highEnd) {
    public static final int STOP_COUNT = 6;

    public BatteryGradients {
        lowStart |= 0xFF000000;
        lowEnd |= 0xFF000000;
        mediumStart |= 0xFF000000;
        mediumEnd |= 0xFF000000;
        highStart |= 0xFF000000;
        highEnd |= 0xFF000000;
    }

    public static BatteryGradients fromSolid(int low, int medium, int high) {
        return new BatteryGradients(low, shade(low), medium, shade(medium), high, shade(high));
    }

    private static int shade(int color) {
        return PaletteMix.blend(color, 0xFF000000, 0.22f);
    }

    public static BatteryGradients fromArray(int[] colors) {
        if (colors.length != STOP_COUNT) throw new IllegalArgumentException("Expected three gradient pairs");
        return new BatteryGradients(colors[0], colors[1], colors[2], colors[3], colors[4], colors[5]);
    }

    public int[] toArray() {
        return new int[]{lowStart, lowEnd, mediumStart, mediumEnd, highStart, highEnd};
    }

    public int[] stops(int range) {
        return switch (range) {
            case 0 -> new int[]{lowStart, lowEnd};
            case 1 -> new int[]{mediumStart, mediumEnd};
            case 2 -> new int[]{highStart, highEnd};
            default -> throw new IllegalArgumentException("Invalid battery range");
        };
    }

    public BatteryGradients withStops(int range, int start, int end) {
        int[] colors = toArray();
        colors[range * 2] = start;
        colors[range * 2 + 1] = end;
        return fromArray(colors);
    }
}
