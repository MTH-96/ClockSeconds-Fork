package io.github.kelebao.colorosclockseconds.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.GradientShaderFactory;
import io.github.kelebao.colorosclockseconds.PaletteBank;
import io.github.kelebao.colorosclockseconds.R;

/** Inline direction and effect choices for all three color settings pages. */
final class GradientDirectionRow extends LinearLayout {
    private record Option(int direction, int label) {}

    private static final Option[] OPTIONS = {
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_VERTICAL, R.string.settings_gradient_dir_v),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL, R.string.settings_gradient_dir_h),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_MESH_QUADRANT, R.string.settings_gradient_dir_mesh_quadrant),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_GRAIN, R.string.settings_gradient_dir_grain),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_CHROME, R.string.settings_gradient_dir_chrome),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_STRIPES, R.string.settings_gradient_dir_stripes),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_WAVE_SLICE, R.string.settings_gradient_dir_wave_slice),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_LOW_POLY, R.string.settings_gradient_dir_low_poly),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_TERRAZZO, R.string.settings_gradient_dir_terrazzo),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_QR_CODE, R.string.settings_gradient_dir_qr_code),
            new Option(ClockSecondsConfig.GRADIENT_DIRECTION_MERCURY, R.string.settings_gradient_dir_mercury),
    };

    private final boolean night;
    private final HorizontalScrollView scroller;
    private final Choice inherited;
    private final Choice[] chips = new Choice[OPTIONS.length];
    private View selectedChip;

    GradientDirectionRow(Context context, boolean night, IntConsumer chooseDirection) {
        super(context);
        this.night = night;
        setOrientation(VERTICAL);
        setPadding(0, dp(12), 0, 0);

        LinearLayout heading = new LinearLayout(context);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText(R.string.settings_gradient_dir);
        title.setTextSize(13);
        title.setTextColor(ColorSettingsStyle.muted(night));
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        heading.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView scrollHint = new TextView(context);
        scrollHint.setText("⇆");
        scrollHint.setTextSize(21);
        scrollHint.setTextColor(ColorSettingsStyle.accent(night));
        scrollHint.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heading.addView(scrollHint);
        addView(heading);

        scroller = new HorizontalScrollView(context);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setFocusable(false);
        LinearLayout row = new LinearLayout(context);
        inherited = addChoice(row, PaletteBank.INHERIT_DIRECTION, chooseDirection);
        inherited.container().setVisibility(GONE);
        for (int i = 0; i < OPTIONS.length; i++) {
            Option option = OPTIONS[i];
            chips[i] = addChoice(row, option.direction(), chooseDirection);
            chips[i].label().setText(option.label());
        }
        scroller.addView(row);
        LayoutParams scrollParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        scrollParams.topMargin = dp(4);
        addView(scroller, scrollParams);
    }

    /** An inherited value may mean clock colors or battery thresholds, depending on the editor. */
    void select(int direction, int inheritedLabel, int inheritedDirection) {
        inherited.container().setVisibility(inheritedLabel == 0 ? GONE : VISIBLE);
        if (inheritedLabel != 0) {
            inherited.label().setText(inheritedLabel);
            inherited.sample().setDirection(inheritedLabel == R.string.settings_battery_color_thresholds
                    ? PaletteBank.INHERIT_DIRECTION : inheritedDirection);
        }
        boolean inherit = inheritedLabel != 0 && direction == PaletteBank.INHERIT_DIRECTION;
        style(inherited, inherit);
        View selected = inherit ? inherited.container() : null;
        for (int i = 0; i < chips.length; i++) {
            boolean active = direction == OPTIONS[i].direction();
            style(chips[i], active);
            if (active) selected = chips[i].container();
        }
        if (selected == selectedChip) return;
        selectedChip = selected;
        scroller.post(() -> {
            View current = selectedChip;
            int width = scroller.getWidth();
            if (current == null || width == 0 || current.getWidth() == 0) return;
            int start = scroller.getScrollX();
            if (current.getLeft() < start || current.getRight() > start + width) {
                scroller.smoothScrollTo(Math.max(0, current.getLeft() - dp(8)), 0);
            }
        });
    }

    void setChoicesEnabled(boolean enabled) {
        setChoiceEnabled(inherited, enabled);
        for (Choice choice : chips) setChoiceEnabled(choice, enabled);
    }

    private static void setChoiceEnabled(Choice choice, boolean enabled) {
        choice.container().setEnabled(enabled);
        choice.container().setFocusable(enabled);
    }

    private record Choice(LinearLayout container, TextView label, EffectSample sample) {}

    private Choice addChoice(LinearLayout row, int direction, IntConsumer chooseDirection) {
        LinearLayout item = new LinearLayout(getContext());
        item.setOrientation(VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setPadding(dp(4), 0, dp(4), dp(5));
        item.setMinimumWidth(dp(78));
        item.setFocusable(true);
        item.setOnClickListener(v -> chooseDirection.accept(direction));

        TextView label = new TextView(getContext());
        label.setTextSize(13);
        label.setMinHeight(dp(38));
        label.setPaddingRelative(dp(10), 0, dp(10), 0);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        item.addView(label, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        EffectSample sample = new EffectSample(getContext(), direction);
        LayoutParams sampleParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(34));
        sampleParams.setMargins(dp(3), dp(4), dp(3), 0);
        item.addView(sample, sampleParams);
        LayoutParams itemParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        itemParams.setMarginEnd(dp(5));
        row.addView(item, itemParams);
        return new Choice(item, label, sample);
    }

    private void style(Choice choice, boolean active) {
        ColorSettingsStyle.segment(choice.label(), night, active);
        choice.container().setContentDescription(choice.label().getText());
        choice.container().setSelected(active);
        choice.container().setBackground(ColorSettingsStyle.round(getContext(),
                active ? (night ? 0xFF32264E : 0xFFF2EDFE) : 0x00000000, 14));
    }

    /** Use the real shader on fixed sample colors so directions are comparable. */
    private static final class EffectSample extends View {
        private static final int[] COLORS = {0xFF7953E5, 0xFFF28A65, 0xFF1CBDC3};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radius;
        private int direction;
        private Shader shader;

        EffectSample(Context context, int direction) {
            super(context);
            this.direction = direction;
            radius = ColorSettingsStyle.dp(context, 8);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setDirection(int direction) {
            if (this.direction == direction) return;
            this.direction = direction;
            shader = null;
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            shader = null;
        }

        @Override protected void onDraw(Canvas canvas) {
            float width = getWidth();
            float height = getHeight();
            if (width <= 0 || height <= 0) return;
            if (direction == PaletteBank.INHERIT_DIRECTION) {
                paint.setShader(null);
                float gap = radius / 2;
                float band = (width - gap * (COLORS.length - 1)) / COLORS.length;
                for (int i = 0; i < COLORS.length; i++) {
                    paint.setColor(COLORS[i]);
                    float left = i * (band + gap);
                    canvas.drawRoundRect(left, 0, left + band, height, radius, radius, paint);
                }
                return;
            }
            if (shader == null) shader = GradientShaderFactory.build(COLORS, direction, 0, width, 0, height);
            paint.setColor(COLORS[0]);
            paint.setShader(shader);
            canvas.drawRoundRect(0, 0, width, height, radius, radius, paint);
        }
    }

    private int dp(int value) {
        return ColorSettingsStyle.dp(getContext(), value);
    }
}
