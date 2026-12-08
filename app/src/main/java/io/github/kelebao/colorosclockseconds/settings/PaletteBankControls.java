package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.util.Random;
import java.util.function.IntConsumer;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.HsvPickerView;
import io.github.kelebao.colorosclockseconds.PaletteBank;
import io.github.kelebao.colorosclockseconds.PaletteMix;
import io.github.kelebao.colorosclockseconds.R;

final class PaletteBankControls {
    private static final int[] FAMILIES = {R.string.settings_palette_glacier, R.string.settings_palette_orchid,
            R.string.settings_palette_twilight, R.string.settings_palette_sunset,
            R.string.settings_palette_forest, R.string.settings_palette_aurora};

    private final Activity activity;
    private final PaletteBank.Target target;
    private final boolean night;
    private final boolean gradientClock;
    private final Runnable onChange;
    private final TextView description;
    private final Button open;
    private final Random random = new Random();
    private PaletteBank bank;
    private boolean saving;
    private boolean previewLight;

    PaletteBankControls(Activity activity, LinearLayout root, boolean night, boolean previewLight,
                        PaletteBank.Target target, boolean gradientClock, Runnable onChange) {
        this.activity = activity;
        this.night = night;
        this.previewLight = previewLight;
        this.target = target;
        this.gradientClock = gradientClock;
        this.onChange = onChange;
        LinearLayout card = ColorSettingsStyle.card(activity, night);
        root.addView(card);
        TextView title = text(16);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setText(R.string.settings_palette_bank);
        card.addView(title);
        description = text(13);
        description.setTextColor(ColorSettingsStyle.muted(night));
        card.addView(description);
        open = action(card, R.string.settings_palette_bank_edit, false);
        open.setOnClickListener(v -> new Editor().show());
        reload();
    }

    void reload() {
        if (!saving) {
            bank = PaletteBank.read(activity.getContentResolver(), target);
            refreshLabel();
        }
    }

    void setPreviewBackground(boolean light) {
        previewLight = light;
    }

    PaletteBank.Palette active(boolean light) {
        return bank.active(light);
    }

    private void refreshLabel() {
        description.setText(activity.getString(R.string.settings_palette_bank_status,
                selectionLabel(false), selectionLabel(true)));
    }

    private String selectionLabel(boolean light) {
        int selected = bank.selected(light);
        return selected == PaletteBank.ORIGINAL ? activity.getString(R.string.settings_palette_original)
                : slotLabel(light, selected);
    }

    private String slotLabel(boolean light, int index) {
        return activity.getString(light ? R.string.settings_palette_slot_light : R.string.settings_palette_slot_dark,
                index + 1);
    }

    private void save(PaletteBank next) {
        if (saving) return;
        saving = true;
        open.setEnabled(false);
        String value = next.encode();
        SecureSettingWriter.write(activity, target.key, value, new Intent(PaletteBank.ACTION_SET)
                .putExtra(PaletteBank.EXTRA_TARGET, target.key)
                .putExtra(ClockSecondsConfig.EXTRA_COLORS, value), ok -> {
                    saving = false;
                    open.setEnabled(true);
                    if (ok) {
                        bank = next;
                        refreshLabel();
                        onChange.run();
                        Toast.makeText(activity, R.string.settings_preset_saved, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(activity, R.string.settings_write_failed, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private final class Editor {
        private final TextView[] tabs = new TextView[2];
        private final TextView[] slots = new TextView[PaletteBank.SLOT_COUNT];
        private final TextView[] swatches = new TextView[target.colorCount];
        private boolean light = previewLight;
        private int slot = Math.max(0, bank.selected(light));
        private PaletteBank working = bank;
        private PaletteBank.Palette draft = working.slot(light, slot);
        private SettingsPreviewClock preview;

        void show() {
            LinearLayout body = column();
            body.setPadding(dp(20), dp(6), dp(20), dp(14));
            LinearLayout groupRow = segments(body);
            tabs[0] = segment(groupRow, activity.getString(R.string.settings_tab_dark),
                    () -> selectGroup(false));
            tabs[1] = segment(groupRow, activity.getString(R.string.settings_tab_light),
                    () -> selectGroup(true));

            LinearLayout slotRow = segments(body);
            for (int i = 0; i < slots.length; i++) {
                int index = i;
                slots[i] = segment(slotRow, slotLabel(light, i), () -> selectSlot(index));
            }

            preview = new SettingsPreviewClock(activity);
            preview.setGravity(Gravity.CENTER);
            preview.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            preview.setTextSize(35);
            LinearLayout.LayoutParams area = new LinearLayout.LayoutParams(-1, dp(88));
            area.topMargin = dp(10);
            body.addView(preview, area);

            LinearLayout colors = new LinearLayout(activity);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.topMargin = dp(8);
            body.addView(colors, rowParams);
            for (int i = 0; i < swatches.length; i++) {
                int index = i;
                TextView swatch = text(12);
                swatch.setGravity(Gravity.CENTER);
                swatch.setText(Integer.toString(i + 1));
                swatch.setFocusable(true);
                swatch.setOnClickListener(v -> editColor(draft.at(index), tint -> {
                    int[] values = draft.toArray();
                    values[index] = tint;
                    setDraft(new PaletteBank.Palette(values));
                }));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
                lp.setMarginEnd(i + 1 < swatches.length ? dp(4) : 0);
                colors.addView(swatch, lp);
                swatches[i] = swatch;
            }
            action(body, R.string.settings_palette_builtins, false).setOnClickListener(v -> presets());
            action(body, R.string.settings_palette_random, false).setOnClickListener(v ->
                    setDraft(PaletteMix.random(target, light, random)));

            ScrollView scroll = new ScrollView(activity);
            scroll.addView(body);
            new AlertDialog.Builder(activity).setTitle(R.string.settings_palette_bank)
                    .setView(scroll)
                    .setPositiveButton(R.string.settings_palette_use, (d, w) ->
                            save(working.withSelection(light, slot)))
                    .setNeutralButton(R.string.settings_palette_original, (d, w) ->
                            save(working.withSelection(light, PaletteBank.ORIGINAL)))
                    .setNegativeButton(R.string.settings_task_save, (d, w) ->
                            save(working)).show();
            refresh();
        }

        private void selectGroup(boolean next) {
            if (light == next) return;
            light = next;
            selectSlot(Math.max(0, bank.selected(light)));
        }

        private void selectSlot(int index) {
            slot = index;
            draft = working.slot(light, index);
            refresh();
        }

        private void setDraft(PaletteBank.Palette palette) {
            draft = palette;
            working = working.withSlot(light, slot, palette);
            refresh();
        }

        private void presets() {
            CharSequence[] names = new CharSequence[FAMILIES.length];
            for (int i = 0; i < names.length; i++) names[i] = activity.getText(FAMILIES[i]);
            new AlertDialog.Builder(activity).setTitle(R.string.settings_palette_builtins)
                    .setItems(names, (d, index) -> setDraft(PaletteMix.builtin(target, light, index)))
                    .setNegativeButton(android.R.string.cancel, null).show();
        }

        private void refresh() {
            for (int i = 0; i < tabs.length; i++) ColorSettingsStyle.segment(tabs[i], night, light == (i == 1));
            for (int i = 0; i < slots.length; i++) {
                slots[i].setText(slotLabel(light, i));
                ColorSettingsStyle.segment(slots[i], night, slot == i);
            }
            for (int i = 0; i < swatches.length; i++) {
                int color = draft.at(i);
                swatches[i].setBackground(ColorSettingsStyle.round(activity, color, 12));
                swatches[i].setTextColor(ClockSecondsConfig.relativeLuminance(color) > 0.179f
                        ? Color.BLACK : Color.WHITE);
                swatches[i].setContentDescription(hex(color));
            }
            preview.setBackground(ColorSettingsStyle.previewGlow(activity, light));
            preview.clearGradient();
            preview.setTextColor(light ? 0xFF1A1526 : 0xFFF3EDFC);
            if (target == PaletteBank.Target.BATTERY) {
                preview.setTextColor(draft.at(2));
                preview.setText("65%");
            } else if (target == PaletteBank.Target.CLOCK && !gradientClock) {
                SpannableString time = new SpannableString("12:34:56");
                for (int i = 0; i < time.length(); i++) {
                    int index = ClockSecondsConfig.slotOfChar(time, i);
                    if (index >= 0) time.setSpan(new ForegroundColorSpan(draft.at(index)), i, i + 1,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                preview.setText(time);
            } else {
                preview.setGradientDirection(ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL);
                preview.setGradientColors(draft.toArray());
                preview.setText(target == PaletteBank.Target.ICONS ? "▂▃▅▇  ◉" : "12:34:56");
            }
        }
    }

    private LinearLayout segments(LinearLayout parent) {
        LinearLayout row = new LinearLayout(activity);
        int pad = dp(3);
        row.setPadding(pad, pad, pad, pad);
        row.setBackground(ColorSettingsStyle.round(activity, night ? 0xFF2A2340 : 0xFFF1EDFB, 999));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        parent.addView(row, lp);
        return row;
    }

    private TextView segment(LinearLayout row, String label, Runnable click) {
        TextView button = text(13);
        button.setText(label);
        button.setFocusable(true);
        button.setOnClickListener(v -> click.run());
        row.addView(button, new LinearLayout.LayoutParams(0, dp(43), 1f));
        return button;
    }

    private Button action(LinearLayout parent, int label, boolean primary) {
        Button button = new Button(activity);
        button.setText(label);
        button.setMinHeight(dp(44));
        ColorSettingsStyle.action(button, night, primary);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        parent.addView(button, lp);
        return button;
    }

    private void editColor(int initial, IntConsumer onSelected) {
        LinearLayout editor = column();
        editor.setPadding(dp(20), dp(8), dp(20), 0);
        HsvPickerView plane = new HsvPickerView(activity, HsvPickerView.MODE_SV);
        HsvPickerView hue = new HsvPickerView(activity, HsvPickerView.MODE_HUE);
        plane.setColor(initial);
        hue.setColor(initial);
        editor.addView(plane, new LinearLayout.LayoutParams(-1, dp(144)));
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
        AlertDialog dialog = new AlertDialog.Builder(activity).setView(editor)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = input.getText().toString().trim();
            if (!value.matches("#?[0-9A-Fa-f]{6}")) {
                input.setError(activity.getString(R.string.settings_battery_invalid_hex));
                return;
            }
            onSelected.accept(Color.parseColor(value.startsWith("#") ? value : "#" + value));
            dialog.dismiss();
        });
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView text(int size) {
        TextView text = new TextView(activity);
        text.setTextSize(size);
        text.setTextColor(ColorSettingsStyle.text(night));
        return text;
    }

    private int dp(int value) {
        return ColorSettingsStyle.dp(activity, value);
    }

    private static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }
}
