package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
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

    private final Activity activity;
    private final OutlineStyle.Target target;
    private final Runnable onPreviewChanged;
    private final Switch toggle;
    private static final int[] SIZES = {R.string.settings_outline_small,
            R.string.settings_outline_medium, R.string.settings_outline_large};

    private final Button mode;
    private final Button size;
    private final PaletteColorEditor editor;
    private final Button saveColors;
    private final Button customColors;
    private final LinearLayout backgrounds;
    private final TextView dark;
    private final TextView light;
    private final boolean night;
    private boolean expanded;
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
            expanded = state.getBoolean("outline_expanded");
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
        mode = button(card, night);
        size = button(card, night);
        customColors = button(card, night);
        customColors.setText(R.string.settings_outline_custom);
        customColors.setOnClickListener(v -> {
            finishEditing();
            expanded = !expanded;
            render();
        });
        backgrounds = new LinearLayout(activity);
        int pad = dp(3);
        backgrounds.setPadding(pad, pad, pad, pad);
        backgrounds.setBackground(ColorSettingsStyle.round(activity, night ? 0xFF2A2340 : 0xFFF1EDFB, 999));
        LinearLayout.LayoutParams backgroundParams = new LinearLayout.LayoutParams(-1, -2);
        backgroundParams.topMargin = dp(8);
        card.addView(backgrounds, backgroundParams);
        dark = backgroundTab(R.string.settings_tab_dark, false);
        light = backgroundTab(R.string.settings_tab_light, true);
        editor = new PaletteColorEditor(activity, night, this::previewColor);
        card.addView(editor);
        saveColors = button(card, night);
        saveColors.setText(R.string.settings_task_save);
        ColorSettingsStyle.action(saveColors, night, true);
        saveColors.setOnClickListener(v -> {
            editor.finishEditing();
            save(style(), true);
        });
        toggle.setOnClickListener(v -> save(new OutlineStyle(toggle.isChecked(), current.mode(),
                current.darkColor(), current.lightColor(), current.radius())));
        mode.setOnClickListener(v -> selectMode());
        size.setOnClickListener(v -> selectSize());
        render();
    }

    OutlineStyle style() {
        return new OutlineStyle(current.enabled(), current.mode(),
                darkDraft == null ? current.darkColor() : darkDraft,
                lightDraft == null ? current.lightColor() : lightDraft, current.radius());
    }

    void saveState(Bundle state) {
        state.putBoolean("outline_expanded", expanded);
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
        updateSaveButton();
        onPreviewChanged.run();
    }

    void reload() {
        if (saving) return;
        current = OutlineStyle.read(activity.getContentResolver(), target);
        render();
    }

    private TextView backgroundTab(int title, boolean light) {
        TextView tab = new TextView(activity);
        tab.setText(title);
        tab.setTextSize(13);
        tab.setFocusable(true);
        tab.setOnClickListener(v -> setPreviewBackground(light));
        backgrounds.addView(tab, new LinearLayout.LayoutParams(0, dp(42), 1));
        return tab;
    }

    private Button button(LinearLayout parent, boolean night) {
        Button button = new Button(activity);
        ColorSettingsStyle.action(button, night, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        button.setMinHeight(dp(44));
        parent.addView(button, lp);
        return button;
    }

    private void render() {
        toggle.setChecked(current.enabled());
        toggle.setEnabled(!saving);
        mode.setEnabled(!saving);
        size.setEnabled(!saving);
        customColors.setEnabled(!saving);
        editor.setEnabled(!saving);
        mode.setText(activity.getString(R.string.settings_outline_mode,
                activity.getString(MODES[current.mode()])));
        mode.setVisibility(current.enabled() ? View.VISIBLE : View.GONE);
        size.setText(activity.getString(R.string.settings_outline_size,
                activity.getString(SIZES[current.radius() - 1])));
        size.setVisibility(current.enabled() ? View.VISIBLE : View.GONE);
        boolean custom = current.enabled() && current.mode() == OutlineStyle.CUSTOM;
        customColors.setVisibility(custom ? View.VISIBLE : View.GONE);
        customColors.setSelected(expanded);
        editor.setVisibility(custom && expanded ? View.VISIBLE : View.GONE);
        backgrounds.setVisibility(custom && expanded ? View.VISIBLE : View.GONE);
        ColorSettingsStyle.segment(dark, night, !lightBackground);
        ColorSettingsStyle.segment(light, night, lightBackground);
        OutlineStyle colors = style();
        editor.setColor(lightBackground ? colors.lightColor() : colors.darkColor());
        updateSaveButton();
    }

    private void updateSaveButton() {
        boolean custom = current.enabled() && current.mode() == OutlineStyle.CUSTOM;
        saveColors.setVisibility(custom && expanded ? View.VISIBLE : View.GONE);
        saveColors.setEnabled(!saving && (darkDraft != null || lightDraft != null));
    }

    private void selectMode() {
        CharSequence[] labels = new CharSequence[MODES.length];
        for (int i = 0; i < MODES.length; i++) labels[i] = activity.getText(MODES[i]);
        new AlertDialog.Builder(activity).setTitle(R.string.settings_outline)
                .setSingleChoiceItems(labels, current.mode(), (dialog, which) -> {
                    dialog.dismiss();
                    if (which == OutlineStyle.CUSTOM) expanded = true;
                    save(new OutlineStyle(true, which, current.darkColor(), current.lightColor(), current.radius()));
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void selectSize() {
        CharSequence[] labels = new CharSequence[SIZES.length];
        for (int i = 0; i < labels.length; i++) labels[i] = activity.getText(SIZES[i]);
        new AlertDialog.Builder(activity).setSingleChoiceItems(labels, current.radius() - 1,
                (dialog, which) -> {
                    dialog.dismiss();
                    save(new OutlineStyle(true, current.mode(), current.darkColor(),
                            current.lightColor(), which + 1));
                }).setNegativeButton(android.R.string.cancel, null).show();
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
