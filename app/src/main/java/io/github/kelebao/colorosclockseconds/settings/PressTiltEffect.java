package io.github.kelebao.colorosclockseconds.settings;

import android.graphics.Camera;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.util.Pair;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Transformation;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Switch;

import java.util.ArrayList;
import java.util.List;

/** Draws press feedback without moving or shrinking the touch targets. */
final class PressTiltEffect {
    private static final float MAX_DEG = 0.8f;
    private static final float PRESS_SCALE = 0.992f;
    private static final long RELEASE_MS = 200L;

    private final List<Pair<View, GradientDrawable>> targets = new ArrayList<>();
    private final int[] location = new int[2];
    private final Rect visibleBounds = new Rect();
    private Runnable onPressDown;
    private Pair<View, GradientDrawable> pressed;
    private float downX;
    private float downY;
    private float rotateX;
    private float rotateY;

    void setOnPressDownListener(Runnable listener) {
        onPressDown = listener;
    }

    void register(View card, int accentColor) {
        GradientDrawable glow = new GradientDrawable();
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glow.setGradientRadius(1f);
        glow.setColors(new int[]{(accentColor & 0x00FFFFFF) | 0x5A000000, 0x00000000});
        glow.setAlpha(0);
        card.setForeground(glow);
        targets.add(new Pair<>(card, glow));
    }

    /** Observes Android's gesture dispatch, without consuming or recreating clicks. */
    void onTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> press(event.getRawX(), event.getRawY());
            case MotionEvent.ACTION_MOVE -> {
                if (pressed == null) return;
                int slop = ViewConfiguration.get(pressed.first.getContext()).getScaledTouchSlop();
                float dx = event.getRawX() - downX;
                float dy = event.getRawY() - downY;
                if (dx * dx + dy * dy > slop * slop) cancelPress();
            }
            case MotionEvent.ACTION_UP -> release();
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> cancelPress();
            default -> { }
        }
    }

    void cancelPress() {
        if (pressed == null) return;
        View card = pressed.first;
        if (card.getAnimation() instanceof TiltAnimation) card.clearAnimation();
        pressed.second.setAlpha(0);
        pressed = null;
    }

    private void press(float x, float y) {
        cancelPress();
        Pair<View, GradientDrawable> hit = find(x, y);
        if (hit == null || containsOwnFeedbackAt(hit.first, x, y)) return;
        View card = hit.first;
        float width = card.getWidth();
        float height = card.getHeight();
        if (width <= 0 || height <= 0) return;

        card.getLocationOnScreen(location);
        float nx = clamp(2f * (x - location[0]) / width - 1f);
        float ny = clamp(2f * (y - location[1]) / height - 1f);
        downX = x;
        downY = y;
        rotateX = -ny * MAX_DEG;
        rotateY = nx * MAX_DEG;
        pressed = hit;
        card.startAnimation(new TiltAnimation(rotateX, rotateY, false));
        hit.second.setGradientRadius(Math.max(width, height) * 0.35f);
        hit.second.setGradientCenter((nx + 1f) / 2f, (ny + 1f) / 2f);
        hit.second.setAlpha(170);
        if (onPressDown != null) onPressDown.run();
    }

    private void release() {
        if (pressed == null) return;
        pressed.first.startAnimation(new TiltAnimation(rotateX, rotateY, true));
        pressed.second.setAlpha(0);
        pressed = null;
    }

    private Pair<View, GradientDrawable> find(float x, float y) {
        Pair<View, GradientDrawable> closest = null;
        long closestArea = Long.MAX_VALUE;
        for (Pair<View, GradientDrawable> target : targets) {
            if (!contains(target.first, x, y)) continue;
            long area = (long) visibleBounds.width() * visibleBounds.height();
            if (area < closestArea) {
                closestArea = area;
                closest = target;
            }
        }
        return closest;
    }

    private boolean contains(View view, float x, float y) {
        return view.isShown() && view.getGlobalVisibleRect(visibleBounds)
                && visibleBounds.contains((int) x, (int) y);
    }

    private boolean containsOwnFeedbackAt(View view, float x, float y) {
        if (!contains(view, x, y)) return false;
        if (view instanceof Switch || view instanceof SeekBar || view instanceof EditText) return true;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsOwnFeedbackAt(group.getChildAt(i), x, y)) return true;
            }
        }
        return false;
    }

    private static float clamp(float value) {
        return Math.max(-1f, Math.min(1f, value));
    }

    /** A view animation supplies a draw matrix without changing its property matrix for hit testing. */
    private static final class TiltAnimation extends Animation {
        private final Camera camera = new Camera();
        private final float rotateX;
        private final float rotateY;
        private final boolean releasing;
        private float centerX;
        private float centerY;

        TiltAnimation(float rotateX, float rotateY, boolean releasing) {
            this.rotateX = rotateX;
            this.rotateY = rotateY;
            this.releasing = releasing;
            setDuration(releasing ? RELEASE_MS : 0L);
            setFillAfter(!releasing);
            setInterpolator(new DecelerateInterpolator());
        }

        @Override
        public void initialize(int width, int height, int parentWidth, int parentHeight) {
            super.initialize(width, height, parentWidth, parentHeight);
            centerX = width / 2f;
            centerY = height / 2f;
        }

        @Override
        protected void applyTransformation(float time, Transformation transformation) {
            float strength = releasing ? 1f - time : 1f;
            float scale = 1f - (1f - PRESS_SCALE) * strength;
            Matrix matrix = transformation.getMatrix();
            camera.save();
            camera.rotateX(rotateX * strength);
            camera.rotateY(rotateY * strength);
            camera.getMatrix(matrix);
            camera.restore();
            matrix.preScale(scale, scale);
            matrix.preTranslate(-centerX, -centerY);
            matrix.postTranslate(centerX, centerY);
        }
    }
}
