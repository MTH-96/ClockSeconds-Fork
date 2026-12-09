package io.github.kelebao.colorosclockseconds.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.function.BiConsumer;

import io.github.kelebao.colorosclockseconds.R;
import io.github.kelebao.colorosclockseconds.settings.AdvancedSettingsActivity.Preset;

/** Shared headings and preset strips for the three color settings pages. */
final class ColorPresetViews {
    private ColorPresetViews() {}

    static TextView pill(Context context, boolean night, String text, View.OnClickListener click) {
        TextView button = new TextView(context);
        button.setText(text);
        ColorSettingsStyle.action(button, night, false);
        button.setTextSize(11);
        button.setPadding(dp(context, 11), dp(context, 5), dp(context, 11), dp(context, 5));
        button.setFocusable(true);
        button.setOnClickListener(click);
        return button;
    }

    static LinearLayout heading(Context context, boolean night, int titleRes, TextView action) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText(titleRes);
        title.setTextSize(15);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(ColorSettingsStyle.text(night));
        title.setAccessibilityHeading(true);
        row.addView(title);
        if (titleRes == R.string.settings_preset_title) {
            TextView help = new TextView(context);
            help.setText("?");
            help.setTextSize(12);
            help.setGravity(Gravity.CENTER);
            help.setTextColor(ColorSettingsStyle.accent(night));
            var background = ColorSettingsStyle.round(context, night ? 0xFF3A2F5C : 0xFFF0ECFF, 999);
            background.setStroke(dp(context, 1), ColorSettingsStyle.accent(night));
            help.setBackground(background);
            help.setFocusable(true);
            help.setContentDescription(context.getString(R.string.settings_preset_title));
            help.setOnClickListener(v -> new AlertDialog.Builder(context)
                    .setTitle(R.string.settings_preset_title).setMessage(R.string.settings_preset_help)
                    .setPositiveButton(android.R.string.ok, null).show());
            help.setOnLongClickListener(v -> help.performClick());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(context, 17), dp(context, 17));
            params.setMarginStart(dp(context, 6));
            row.addView(help, params);
        }
        row.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(action);
        return row;
    }

    static void fillRows(LinearLayout body, boolean night, boolean gradient,
                         BiConsumer<Preset, Boolean> apply, BiConsumer<Boolean, Integer> manage) {
        body.removeAllViews();
        List<Preset>[] groups = AdvancedSettingsActivity.loadPresets(body.getContext());
        addGroup(body, night, gradient, groups[0], false, apply, manage);
        addGroup(body, night, gradient, groups[1], true, apply, manage);
    }

    static TextView groupHeading(Context context, boolean night, int count, boolean light) {
        TextView heading = new TextView(context);
        int label = light ? R.string.settings_preset_group_light : R.string.settings_preset_group_dark;
        heading.setText(context.getString(label) + " · " + count);
        heading.setTextSize(12);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setTextColor(ColorSettingsStyle.text(night));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = light ? dp(context, 14) : 0;
        params.bottomMargin = dp(context, 8);
        heading.setLayoutParams(params);
        return heading;
    }

    private static void addGroup(LinearLayout body, boolean night, boolean gradient,
                                 List<Preset> presets, boolean light, BiConsumer<Preset, Boolean> apply,
                                 BiConsumer<Boolean, Integer> manage) {
        Context context = body.getContext();
        LinearLayout chips = new LinearLayout(context);
        for (int i = presets.size() - 1; i >= 0; i--) {
            Preset preset = presets.get(i);
            if ((preset.grad != null) != gradient) continue;
            int index = i;
            LinearLayout chip = new LinearLayout(context);
            chip.setOrientation(LinearLayout.VERTICAL);
            chip.setGravity(Gravity.CENTER_HORIZONTAL);
            chip.setPadding(dp(context, 7), dp(context, 4), dp(context, 7), dp(context, 2));
            LinearLayout swatch = new LinearLayout(context);
            swatch.setBackground(ColorSettingsStyle.round(context, 0x00000000, 11));
            swatch.setClipToOutline(true);
            swatch.addView(AdvancedSettingsActivity.presetBarView(context, preset));
            chip.addView(swatch, new LinearLayout.LayoutParams(dp(context, 48), dp(context, 30)));
            TextView name = new TextView(context);
            name.setText(preset.name);
            name.setTextSize(9);
            name.setTextColor(ColorSettingsStyle.muted(night));
            name.setGravity(Gravity.CENTER);
            name.setPadding(0, dp(context, 5), 0, 0);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            chip.addView(name, new LinearLayout.LayoutParams(dp(context, 49), -2));
            if (apply != null || manage != null) {
                chip.setFocusable(true);
                chip.setContentDescription(preset.name);
                if (apply != null) chip.setOnClickListener(v -> apply.accept(preset, light));
                if (manage != null) chip.setOnLongClickListener(v -> {
                    manage.accept(light, index);
                    return true;
                });
            }
            chips.addView(chip);
        }

        int count = chips.getChildCount();
        body.addView(groupHeading(context, night, count, light));
        if (count == 0) return;
        HorizontalScrollView scroller = new HorizontalScrollView(context);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.addView(chips);
        body.addView(scroller, new LinearLayout.LayoutParams(-1, -2));
    }

    private static int dp(Context context, int value) {
        return ColorSettingsStyle.dp(context, value);
    }
}
