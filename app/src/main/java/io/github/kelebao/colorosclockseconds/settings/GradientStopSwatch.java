package io.github.kelebao.colorosclockseconds.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.widget.FrameLayout;

import io.github.kelebao.colorosclockseconds.BreathSwatchDrawable;

/** A solid gradient stop with the editor's concentric selection ripple on a clear background. */
final class GradientStopSwatch extends FrameLayout {
    private static final float SOLID_RATIO = 14f / 24f;
    private BreathSwatchDrawable dot;
    private int color;

    GradientStopSwatch(Context context) {
        super(context);
        setWillNotDraw(false);
        setFocusable(true);
        setClickable(true);
    }

    void showColor(int color, boolean selected) {
        if (dot != null && this.color == color && isSelected() == selected) return;
        this.color = color;
        setSelected(selected);
        dot = new BreathSwatchDrawable(color, selected, 0, 0f, SOLID_RATIO);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (dot == null) return;
        int size = Math.min(getWidth(), getHeight());
        int left = (getWidth() - size) / 2;
        int top = (getHeight() - size) / 2;
        dot.setBounds(left, top, left + size, top + size);
        if (isSelected()) {
            long period = BreathSwatchDrawable.RIPPLE_PERIOD_MS;
            dot.setPhase((SystemClock.uptimeMillis() % period) / (float) period);
            if (hasWindowFocus() && isShown()) postInvalidateDelayed(50L);
        }
        dot.draw(canvas);
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus && isSelected()) invalidate();
    }
}
