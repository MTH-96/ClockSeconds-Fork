package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.Toast;

import java.util.Locale;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.HsvPickerView;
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
    private final Button dark;
    private final Button light;
    private OutlineStyle current;
    private boolean saving;

    OutlineControls(Activity activity, LinearLayout root, boolean night, OutlineStyle.Target target,
                    Runnable onPreviewChanged) {
        this.activity = activity;
        this.target = target;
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
        dark = button(card, night);
        light = button(card, night);
        toggle.setOnClickListener(v -> save(new OutlineStyle(toggle.isChecked(), current.mode(),
                current.darkColor(), current.lightColor(), current.radius())));
        mode.setOnClickListener(v -> selectMode());
        size.setOnClickListener(v -> selectSize());
        dark.setOnClickListener(v -> editColor(false));
        light.setOnClickListener(v -> editColor(true));
        render();
    }

    OutlineStyle style() {
        return current;
    }

    void reload() {
        if (saving) return;
        current = OutlineStyle.read(activity.getContentResolver(), target);
        render();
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
        dark.setEnabled(!saving);
        light.setEnabled(!saving);
        mode.setText(activity.getString(R.string.settings_outline_mode,
                activity.getString(MODES[current.mode()])));
        mode.setVisibility(current.enabled() ? View.VISIBLE : View.GONE);
        size.setText(activity.getString(R.string.settings_outline_size,
                activity.getString(SIZES[current.radius() - 1])));
        size.setVisibility(current.enabled() ? View.VISIBLE : View.GONE);
        boolean custom = current.enabled() && current.mode() == OutlineStyle.CUSTOM;
        dark.setVisibility(custom ? View.VISIBLE : View.GONE);
        light.setVisibility(custom ? View.VISIBLE : View.GONE);
        dark.setText(activity.getString(R.string.settings_tab_dark) + "  " + hex(current.darkColor()));
        light.setText(activity.getString(R.string.settings_tab_light) + "  " + hex(current.lightColor()));
    }

    private void selectMode() {
        CharSequence[] labels = new CharSequence[MODES.length];
        for (int i = 0; i < MODES.length; i++) labels[i] = activity.getText(MODES[i]);
        new AlertDialog.Builder(activity).setTitle(R.string.settings_outline)
                .setSingleChoiceItems(labels, current.mode(), (dialog, which) -> {
                    dialog.dismiss();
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

    private void editColor(boolean lightBackground) {
        LinearLayout editor = new LinearLayout(activity);
        editor.setOrientation(LinearLayout.VERTICAL);
        editor.setPadding(dp(24), dp(12), dp(24), 0);
        int initial = lightBackground ? current.lightColor() : current.darkColor();
        HsvPickerView plane = new HsvPickerView(activity, HsvPickerView.MODE_SV);
        HsvPickerView hue = new HsvPickerView(activity, HsvPickerView.MODE_HUE);
        plane.setColor(initial);
        hue.setColor(initial);
        editor.addView(plane, new LinearLayout.LayoutParams(-1, dp(142)));
        editor.addView(hue, new LinearLayout.LayoutParams(-1, dp(36)));
        EditText input = new EditText(activity);
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        input.setContentDescription(activity.getString(R.string.settings_digit_hex));
        input.setText(hex(initial));
        editor.addView(input);
        plane.setOnColorChanged(color -> input.setText(hex(color)));
        hue.setOnColorChanged(color -> {
            plane.setHue(hue.getHue());
            input.setText(hex(plane.getColor()));
        });
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(lightBackground ? R.string.settings_tab_light : R.string.settings_tab_dark)
                .setView(editor)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.settings_task_save, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = input.getText().toString();
            if (!value.matches("#?[0-9A-Fa-f]{6}")) {
                input.setError(activity.getString(R.string.settings_battery_invalid_hex));
                return;
            }
            int color = Color.parseColor(value.startsWith("#") ? value : "#" + value);
            dialog.dismiss();
            save(new OutlineStyle(true, OutlineStyle.CUSTOM,
                    lightBackground ? current.darkColor() : color,
                    lightBackground ? color : current.lightColor(), current.radius()));
        });
    }

    private void save(OutlineStyle next) {
        if (saving) return;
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
                    }
                    render();
                    onPreviewChanged.run();
                });
    }

    private int dp(int value) {
        return ColorSettingsStyle.dp(activity, value);
    }

    private static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }
}
