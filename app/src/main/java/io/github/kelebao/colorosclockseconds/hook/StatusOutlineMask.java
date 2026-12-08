package io.github.kelebao.colorosclockseconds.hook;

/** One-pixel outward stroke for SystemUI icons and embedded battery digits. */
final class StatusOutlineMask {
    private StatusOutlineMask() {}

    static boolean stroke(int[] source, int[] result, int width, int height, int color) {
        boolean visible = false;
        int rgb = color & 0xFFFFFF;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                int alpha = source[i] >>> 24;
                int outer = alpha;
                if (alpha != 255) {
                    if (x > 0) outer = Math.max(outer, source[i - 1] >>> 24);
                    if (x + 1 < width) outer = Math.max(outer, source[i + 1] >>> 24);
                    if (y > 0) outer = Math.max(outer, source[i - width] >>> 24);
                    if (y + 1 < height) outer = Math.max(outer, source[i + width] >>> 24);
                }
                int edge = outer - alpha;
                result[i] = edge == 0 ? 0 : (edge << 24) | rgb;
                visible |= edge != 0;
            }
        }
        return visible;
    }

    static int visibleFill(int[] source, int size, int fallback) {
        int chosen = fallback;
        int opacity = 0;
        for (int i = 0; i < size; i++) {
            int alpha = source[i] >>> 24;
            if (alpha > opacity) {
                opacity = alpha;
                chosen = source[i];
                if (opacity == 255) break;
            }
        }
        return chosen;
    }
}
