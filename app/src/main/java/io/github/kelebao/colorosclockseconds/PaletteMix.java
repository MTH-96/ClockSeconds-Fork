package io.github.kelebao.colorosclockseconds;

import java.util.Random;

/** Constrained harmony sets and luminance-based contrast; no randomization in SystemUI. */
public final class PaletteMix {
    private static final int[][] HUES = {
            {174, 195, 218}, {264, 306, 25}, {185, 236, 283},
            {355, 18, 43}, {145, 166, 51}, {214, 250, 330}
    };
    public static final int PRESET_COUNT = HUES.length;

    private PaletteMix() {}

    public static PaletteBank.Palette builtin(PaletteBank.Target target, boolean light, int family) {
        return fromHues(target, light, HUES[family], 0f, 0f, 0f);
    }

    public static PaletteBank.Palette random(PaletteBank.Target target, boolean light, Random random) {
        int family = random.nextInt(HUES.length);
        // Prefer compact variations of the curated sets, with occasional wider hue shifts.
        float variation = random.nextInt(5) == 0 ? 34f : 12f;
        float shift = (random.nextFloat() * 2f - 1f) * variation;
        return fromHues(target, light, HUES[family], shift,
                (random.nextFloat() - 0.5f) * 0.18f, (random.nextFloat() - 0.5f) * 0.11f);
    }

    private static PaletteBank.Palette fromHues(PaletteBank.Target target, boolean light, int[] hues,
                                                 float shift, float saturation, float luminance) {
        int background = light ? 0xFFF7F4FC : 0xFF21172F;
        int[] colors = new int[target.colorCount];
        for (int i = 0; i < colors.length; i++) {
            float position = i * (hues.length - 1f) / (colors.length - 1f);
            int left = Math.min((int) position, hues.length - 2);
            float distance = ((hues[left + 1] - hues[left] + 540f) % 360f) - 180f;
            float hue = hues[left] + distance * (position - left) + shift;
            float vivid = (light ? 0.67f : 0.74f) + saturation;
            float tone = (light ? 0.36f : 0.72f) + luminance
                    + (i % 2 == 0 ? -0.035f : 0.035f);
            colors[i] = ensureContrast(hsl(hue, vivid, tone), background, target.minimumContrast);
        }
        PaletteBank.Palette palette = new PaletteBank.Palette(colors);
        if (fits(palette, background, target.minimumContrast)) return palette;
        int ink = contrastInk(background);
        float lo = 0f;
        float hi = 1f;
        for (int step = 0; step < 8; step++) {
            float amount = (lo + hi) / 2f;
            if (fits(blendPalette(colors, ink, amount), background, target.minimumContrast)) hi = amount;
            else lo = amount;
        }
        return blendPalette(colors, ink, hi);
    }

    private static PaletteBank.Palette blendPalette(int[] colors, int ink, float amount) {
        int[] mixed = new int[colors.length];
        for (int i = 0; i < colors.length; i++) mixed[i] = blend(colors[i], ink, amount);
        return new PaletteBank.Palette(mixed);
    }

    private static int hsl(float hue, float saturation, float lightness) {
        float h = ((hue % 360f) + 360f) % 360f / 60f;
        float chroma = (1f - Math.abs(2f * lightness - 1f)) * saturation;
        float x = chroma * (1f - Math.abs(h % 2f - 1f));
        float m = lightness - chroma / 2f;
        float r = h < 1 || h >= 5 ? chroma : h < 2 || h >= 4 ? x : 0;
        float g = h >= 1 && h < 3 ? chroma : h < 1 || h < 4 ? x : 0;
        float b = h >= 3 && h < 5 ? chroma : h >= 2 && h < 3 || h >= 5 ? x : 0;
        return 0xFF000000 | Math.round((r + m) * 255f) << 16
                | Math.round((g + m) * 255f) << 8 | Math.round((b + m) * 255f);
    }

    static boolean fits(PaletteBank.Palette palette, int background, float minimum) {
        return minimumContrast(palette, background) >= minimum;
    }

    static float minimumContrast(PaletteBank.Palette palette, int background) {
        float bg = ClockSecondsConfig.relativeLuminance(background);
        int intervals = (palette.size() - 1) * 4;
        float worst = Float.POSITIVE_INFINITY;
        for (int i = 0; i <= intervals; i++) {
            worst = Math.min(worst, contrast(palette.sample(i / (float) intervals), bg));
        }
        return worst;
    }

    static int contrastInk(int background) {
        return ClockSecondsConfig.relativeLuminance(background) >= 0.17913f
                ? 0xFF000000 : 0xFFFFFFFF;
    }

    static int ensureContrast(int color, int background, float minimum) {
        float bg = ClockSecondsConfig.relativeLuminance(background);
        if (contrast(color, bg) >= minimum) return color;
        int ink = contrastInk(background);
        float lo = 0f;
        float hi = 1f;
        for (int step = 0; step < 9; step++) {
            float t = (lo + hi) / 2f;
            if (contrast(blend(color, ink, t), bg) >= minimum) hi = t;
            else lo = t;
        }
        return blend(color, ink, hi);
    }

    static int blend(int from, int to, float t) {
        int r = channel(from, to, 16, t);
        int g = channel(from, to, 8, t);
        int b = channel(from, to, 0, t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int channel(int from, int to, int shift, float t) {
        int first = (from >> shift) & 0xFF;
        return Math.round(first + (((to >> shift) & 0xFF) - first) * t);
    }

    private static float contrast(int color, float bg) {
        float luminance = ClockSecondsConfig.relativeLuminance(color);
        return (Math.max(luminance, bg) + 0.05f) / (Math.min(luminance, bg) + 0.05f);
    }
}
