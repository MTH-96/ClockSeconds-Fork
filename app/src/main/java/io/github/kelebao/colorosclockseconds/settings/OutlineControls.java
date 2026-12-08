package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.OutlineStyle;
import io.github.kelebao.colorosclockseconds.R;

final class OutlineControls {
    private static final int[] MODES = {R.string.settings_outline_auto, R.string.settings_outline_black,
            R.string.settings_outline_white, R.string.settings_outline_custom};
    private static final int[] SIZES = {R.string.settings_outline_small,
            R.string.settings_outline_medium, R.string.settings_outline_large};
    private static final int[] SWATCH_COLORS = {Color.BLACK, 0xFF29223D, 0xFF7358D1, 0xFFF5F0FF, Color.WHITE};

    private final Activity activity;
    private final OutlineStyle.Target target;
    private final Runnable onPreviewChanged;
    private final Switch toggle;
    private final LinearLayout options;
    private final TextView[] modeTabs = new TextView[MODES.length];
    private final TextView[] sizeTabs = new TextView[SIZES.length];
    private final LinearLayout custom;
    private final TextView darkTab;
    private final TextView lightTab;
    private final View[] swatchChoices = new View[SWATCH_COLORS.length];
    private final PaletteColorEditor editor;
    private final Button saveColors;
    private final boolean night;
    private boolean lightBackground;
    private Integer darkDraft;
    private Integer lightDraft;
    private OutlineStyle current;
    private boolean saving;

    OutlineControls(Activity activity, LinearLayout root, boolean night, boolean lightBackground,
                    OutlineStyle.Target target, Bundle state, Runnable onPreviewChanged) {
        this.activity = activity;
        this.target = target;
        this.night = night;
        this.lightBackground = lightBackground;
        if (state != null) {
            if (state.containsKey("outline_dark")) darkDraft = state.getInt("outline_dark");
            if (state.containsKey("outline_light")) lightDraft = state.getInt("outline_light");
        }
        this.onPreviewChanged = onPreviewChanged;
        current = OutlineStyle.read(activity.getContentResolver(), target);
        LinearLayout card = ColorSettingsStyle.card(activity, night);
        root.addView(card);
        toggle = new Switch(activity);
        toggle.setText(R.string.settings_outline);
        toggle.setTextSize(16);
        toggle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        toggle.setTextColor(ColorSettingsStyle.text(night));
        toggle.setMinHeight(dp(44));
        toggle.setThumbTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{ColorSettingsStyle.accent(night), 0xFFB8ADC9}));
        toggle.setTrackTintList(ColorStateList.valueOf(night ? 0xFF5F4D83 : 0xFFDED4F5));
        card.addView(toggle);
        options = new LinearLayout(activity);
        options.setOrientation(LinearLayout.VERTICAL);
        card.addView(options);
        LinearLayout modes = track(options, 8);
        for (int i = 0; i < modeTabs.length; i++) {
            int selection = i;
            modeTabs[i] = tab(modes, MODES[i], () -> save(new OutlineStyle(true, selection,
                    current.darkColor(), current.lightColor(), current.radius())));
        }
        LinearLayout sizes = track(options, 10);
        for (int i = 0; i < sizeTabs.length; i++) {
            int radius = i + OutlineStyle.SMALL;
            sizeTabs[i] = tab(sizes, SIZES[i], () -> save(new OutlineStyle(true, current.mode(),
                    current.darkColor(), current.lightColor(), radius)));
        }

        custom = new LinearLayout(activity);
        custom.setOrientation(LinearLayout.VERTICAL);
        options.addView(custom);
        LinearLayout backgrounds = track(custom, 12);
        darkTab = tab(backgrounds, R.string.settings_tab_dark, () -> setPreviewBackground(false));
        lightTab = tab(backgrounds, R.string.settings_tab_light, () -> setPreviewBackground(true));

        LinearLayout swatches = new LinearLayout(activity);
        swatches.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(-1, -2);
        swatchParams.topMargin = dp(8);
        custom.addView(swatches, swatchParams);
        for (int i = 0; i < SWATCH_COLORS.length; i++) {
            swatchChoices[i] = addSwatch(swatches, SWATCH_COLORS[i]);
        }
        editor = new PaletteColorEditor(activity, night, this::previewColor);
        custom.addView(editor);
        saveColors = new Button(activity);
        saveColors.setText(R.string.settings_task_save);
        saveColors.setMinHeight(dp(44));
        ColorSettingsStyle.action(saveColors, night, true);
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(-1, -2);
        saveParams.topMargin = dp(12);
        custom.addView(saveColors, saveParams);
        saveColors.setOnClickListener(v -> {
            editor.finishEditing();
            save(style(), true);
        });
        toggle.setOnClickListener(v -> save(new OutlineStyle(toggle.isChecked(), current.mode(),
                current.darkColor(), current.lightColor(), current.radius())));
        render();
    }

    OutlineStyle style() {
        return new OutlineStyle(current.enabled(), current.mode(),
                darkDraft == null ? current.darkColor() : darkDraft,
                lightDraft == null ? current.lightColor() : lightDraft, current.radius());
    }

    void saveState(Bundle state) {
        if (darkDraft != null) state.putInt("outline_dark", darkDraft);
        if (lightDraft != null) state.putInt("outline_light", lightDraft);
    }

    void setPreviewBackground(boolean light) {
        if (lightBackground == light) return;
        editor.finishEditing();
        lightBackground = light;
        render();
    }

    void finishEditing() {
        editor.finishEditing();
    }

    private void previewColor(int color) {
        if (lightBackground) lightDraft = color == current.lightColor() ? null : color;
        else darkDraft = color == current.darkColor() ? null : color;
        refreshSwatches();
        updateSaveButton();
        onPreviewChanged.run();
    }

    void reload() {
        if (saving) return;
        current = OutlineStyle.read(activity.getContentResolver(), target);
        render();
    }

    private LinearLayout track(LinearLayout parent, int margin) {
        LinearLayout track = ColorSettingsStyle.segmentTrack(activity, night);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(margin);
        parent.addView(track, params);
        return track;
    }

    private TextView tab(LinearLayout row, int title, Runnable choose) {
        TextView tab = new TextView(activity);
        tab.setText(title);
        tab.setTextSize(13);
        tab.setMinHeight(dp(44));
        tab.setPaddingRelative(dp(3), 0, dp(3), 0);
        tab.setFocusable(true);
        tab.setOnClickListener(v -> choose.run());
        row.addView(tab, new LinearLayout.LayoutParams(0, -1, 1));
        return tab;
    }

    private View addSwatch(LinearLayout row, int color) {
        FrameLayout choice = new FrameLayout(activity);
        choice.setFocusable(true);
        choice.setContentDescription(PaletteColorEditor.hexRgb(color));
        choice.setOnClickListener(v -> {
            editor.finishEditing();
            editor.setColor(color);
            previewColor(color);
        });
        row.addView(choice, new LinearLayout.LayoutParams(0, dp(44), 1));
        View dot = new View(activity);
        dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        choice.addView(dot, new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
        return choice;
    }

    private void render() {
        toggle.setChecked(current.enabled());
        toggle.setEnabled(!saving);
        options.setVisibility(current.enabled() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < modeTabs.length; i++) {
            ColorSettingsStyle.segment(modeTabs[i], night, current.mode() == i);
            modeTabs[i].setEnabled(!saving);
        }
        for (int i = 0; i < sizeTabs.length; i++) {
            ColorSettingsStyle.segment(sizeTabs[i], night, current.radius() == i + OutlineStyle.SMALL);
            sizeTabs[i].setEnabled(!saving);
        }
        custom.setVisibility(current.mode() == OutlineStyle.CUSTOM ? View.VISIBLE : View.GONE);
        darkTab.setEnabled(!saving);
        lightTab.setEnabled(!saving);
        editor.setInputEnabled(!saving);
        ColorSettingsStyle.segment(darkTab, night, !lightBackground);
        ColorSettingsStyle.segment(lightTab, night, lightBackground);
        OutlineStyle colors = style();
        if (current.mode() == OutlineStyle.CUSTOM) {
            editor.setColor(lightBackground ? colors.lightColor() : colors.darkColor());
            refreshSwatches();
        }
        updateSaveButton();
    }

    private void refreshSwatches() {
        OutlineStyle colors = style();
        setTabSwatch(darkTab, colors.darkColor(), !lightBackground);
        setTabSwatch(lightTab, colors.lightColor(), lightBackground);
        int selected = lightBackground ? colors.lightColor() : colors.darkColor();
        for (int i = 0; i < swatchChoices.length; i++) {
            View choice = swatchChoices[i];
            boolean checked = selected == SWATCH_COLORS[i];
            choice.setSelected(checked);
            choice.setEnabled(!saving);
            ((FrameLayout) choice).getChildAt(0).setBackground(swatch(SWATCH_COLORS[i], checked));
        }
    }

    private void setTabSwatch(TextView tab, int color, boolean selected) {
        GradientDrawable dot = swatch(color, selected);
        dot.setBounds(0, 0, dp(16), dp(16));
        tab.setCompoundDrawablesRelative(dot, null, null, null);
        tab.setCompoundDrawablePadding(dp(5));
        tab.setContentDescription(tab.getText() + " " + PaletteColorEditor.hexRgb(color));
    }

    private GradientDrawable swatch(int color, boolean selected) {
        GradientDrawable dot = ColorSettingsStyle.round(activity, color, 999);
        dot.setStroke(dp(selected ? 2 : 1), selected ? ColorSettingsStyle.accent(night)
                : night ? 0xFF746888 : 0xFFCBC3D6);
        return dot;
    }

    private void updateSaveButton() {
        saveColors.setEnabled(!saving && (darkDraft != null || lightDraft != null));
    }

    private void save(OutlineStyle next) {
        editor.finishEditing();
        save(next, false);
    }

    private void save(OutlineStyle next, boolean colors) {
        if (saving) return;
        Integer savedDark = darkDraft;
        Integer savedLight = lightDraft;
        if (current.equals(next)) {
            render();
            return;
        }
        OutlineStyle previous = current;
        saving = true;
        current = next;
        render();
        onPreviewChanged.run();
        SecureSettingWriter.write(activity, target.key, next.encode(),
                new Intent(OutlineStyle.ACTION_SET).putExtra(OutlineStyle.EXTRA_KEY, target.key)
                        .putExtra(ClockSecondsConfig.EXTRA_COLORS, next.encode()), ok -> {
                    saving = false;
                    if (!ok) {
                        current = previous;
                        Toast.makeText(activity, R.string.settings_write_failed, Toast.LENGTH_LONG).show();
                    } else if (colors) {
                        if (java.util.Objects.equals(darkDraft, savedDark)) darkDraft = null;
                        if (java.util.Objects.equals(lightDraft, savedLight)) lightDraft = null;
                    }
                    render();
                    onPreviewChanged.run();
                });
    }

    private int dp(int value) {
        return ColorSettingsStyle.dp(activity, value);
    }

}
