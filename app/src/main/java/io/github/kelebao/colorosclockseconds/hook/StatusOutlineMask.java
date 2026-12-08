package io.github.kelebao.colorosclockseconds.hook;

/** Outward stroke for SystemUI icons and embedded battery digits. */
final class StatusOutlineMask {
    private StatusOutlineMask() {}

    static boolean stroke(int[] source, int[] result, int width, int height, int color) {
        return stroke(source, result, width, height, color, 1);
    }

    static boolean stroke(int[] source, int[] result, int width, int height, int color, int radius) {
        boolean visible = false;
        int rgb = color & 0xFFFFFF;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                int alpha = source[i] >>> 24;
                int outer = alpha;
                for (int dy = Math.max(-radius, -y); outer < 255
                        && dy <= Math.min(radius, height - y - 1); dy++) {
                    int span = radius - Math.abs(dy);
                    int row = (y + dy) * width;
                    for (int dx = Math.max(-span, -x); outer < 255
                            && dx <= Math.min(span, width - x - 1); dx++) {
                        outer = Math.max(outer, source[row + x + dx] >>> 24);
                    }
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
