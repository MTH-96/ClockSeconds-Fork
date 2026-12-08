package io.github.kelebao.colorosclockseconds.settings;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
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
    private final TextView inherited;
    private final TextView[] chips = new TextView[OPTIONS.length];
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
        inherited = chip(row, () -> chooseDirection.accept(PaletteBank.INHERIT_DIRECTION));
        inherited.setVisibility(GONE);
        for (int i = 0; i < OPTIONS.length; i++) {
            Option option = OPTIONS[i];
            chips[i] = chip(row, () -> chooseDirection.accept(option.direction()));
            chips[i].setText(option.label());
        }
        scroller.addView(row);
        LayoutParams scrollParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        scrollParams.topMargin = dp(4);
        addView(scroller, scrollParams);
    }

    /** An inherited value may mean clock colors or battery thresholds, depending on the editor. */
    void select(int direction, int inheritedLabel) {
        inherited.setVisibility(inheritedLabel == 0 ? GONE : VISIBLE);
        if (inheritedLabel != 0) inherited.setText(inheritedLabel);
        boolean inherit = inheritedLabel != 0 && direction == PaletteBank.INHERIT_DIRECTION;
        ColorSettingsStyle.segment(inherited, night, inherit);
        View selected = inherit ? inherited : null;
        for (int i = 0; i < chips.length; i++) {
            boolean active = direction == OPTIONS[i].direction();
            ColorSettingsStyle.segment(chips[i], night, active);
            if (active) selected = chips[i];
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

    private TextView chip(LinearLayout row, Runnable onClick) {
        TextView chip = new TextView(getContext());
        chip.setTextSize(13);
        chip.setMinHeight(dp(44));
        chip.setPaddingRelative(dp(12), 0, dp(12), 0);
        chip.setFocusable(true);
        chip.setOnClickListener(v -> onClick.run());
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.setMarginEnd(dp(4));
        row.addView(chip, params);
        return chip;
    }

    private int dp(int value) {
        return ColorSettingsStyle.dp(getContext(), value);
    }
}
