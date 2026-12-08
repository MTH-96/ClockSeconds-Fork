package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Switch;
import android.view.Gravity;

import java.util.Random;

import io.github.kelebao.colorosclockseconds.BatteryColors;
import io.github.kelebao.colorosclockseconds.BatteryGradients;
import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.ColonLiftSpan;
import io.github.kelebao.colorosclockseconds.PaletteBank;
import io.github.kelebao.colorosclockseconds.PaletteMix;
import io.github.kelebao.colorosclockseconds.R;

/** Selects which colors the page's existing editor displays. */
final class PaletteBankControls {
    private static final int[] FAMILIES = {R.string.settings_palette_glacier, R.string.settings_palette_orchid,
            R.string.settings_palette_twilight, R.string.settings_palette_sunset,
            R.string.settings_palette_forest, R.string.settings_palette_aurora};
    private static final String STATE = "palette_editor";

    private final Activity activity;
    private final PaletteBank.Target target;
    private final boolean night;
    private final boolean gradientClock;
    private final Runnable finishEditing;
    private final Runnable onChange;
    private final TextView[] slots = new TextView[1 + PaletteBank.SLOT_COUNT];
    private final LinearLayout editActions;
    private final Switch autoContrast;
    private final TextView contrastHelp;
    private final Random random = new Random();
    private final int[] editing = new int[2];
    private final PaletteBankSettings settings;
    private boolean light;
    private boolean editable = true;
    private boolean gradientPage;

    PaletteBankControls(Activity activity, LinearLayout card, boolean night, boolean light,
                        PaletteBank.Target target, boolean gradientClock, Bundle state,
                        Runnable finishEditing, Runnable onChange) {
        this.activity = activity;
        this.night = night;
        this.light = light;
        this.target = target;
        this.gradientClock = gradientClock;
        this.gradientPage = gradientClock;
        this.finishEditing = finishEditing;
        this.onChange = onChange;
        settings = PaletteBankSettings.open(activity, target);
        java.util.Arrays.fill(editing, PaletteBank.ORIGINAL);
        restore(state);

        LinearLayout strip = ColorSettingsStyle.segmentTrack(activity, night);
        addRow(card, strip);
        for (int i = 0; i < slots.length; i++) {
            int slot = i - 1;
            TextView chip = new TextView(activity);
            chip.setTextSize(13);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> {
                if (slot == selection() || (slot != PaletteBank.ORIGINAL && !settings.current().autoContrast(this.light))) return;
                finishEditing.run();
                settings.flush();
                editing[side(this.light)] = slot;
                refresh();
                onChange.run();
            });
            strip.addView(chip, new LinearLayout.LayoutParams(0, dp(42), i == 0 ? 1.4f : 1f));
            slots[i] = chip;
        }

        LinearLayout autoRow = new LinearLayout(activity);
        autoRow.setGravity(Gravity.CENTER_VERTICAL);
        autoContrast = new Switch(activity);
        autoContrast.setText(R.string.settings_palette_auto_contrast);
        autoContrast.setTextColor(ColorSettingsStyle.text(night));
        autoContrast.setTextSize(13);
        autoContrast.setMinHeight(dp(44));
        autoContrast.setOnClickListener(v -> {
            finishEditing.run();
            boolean enable = autoContrast.isChecked();
            settings.update(settings.current().withAutoContrast(this.light, enable), true);
            if (!enable) editing[side(this.light)] = PaletteBank.ORIGINAL;
            refresh();
            onChange.run();
        });
        autoRow.addView(autoContrast, new LinearLayout.LayoutParams(0, -2, 1));
        TextView help = new TextView(activity);
        contrastHelp = help;
        help.setText("?");
        help.setTextSize(13);
        help.setGravity(Gravity.CENTER);
        help.setTextColor(ColorSettingsStyle.accent(night));
        var helpBg = ColorSettingsStyle.round(activity, night ? 0xFF3A2F5C : 0xFFF0ECFF, 999);
        helpBg.setStroke(dp(1), ColorSettingsStyle.accent(night));
        help.setBackground(helpBg);
        help.setFocusable(true);
        help.setContentDescription(activity.getString(R.string.settings_palette_auto_contrast));
        help.setOnClickListener(v -> new AlertDialog.Builder(activity)
                .setTitle(R.string.settings_palette_auto_contrast)
                .setMessage(R.string.settings_palette_auto_help)
                .setPositiveButton(android.R.string.ok, null).show());
        LinearLayout.LayoutParams helpParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        helpParams.setMarginStart(dp(12));
        autoRow.addView(help, helpParams);
        addRow(card, autoRow);

        editActions = new LinearLayout(activity);
        action(editActions, R.string.settings_palette_builtins, false, this::presets);
        action(editActions, R.string.settings_palette_random, false,
                () -> useMix(PaletteMix.random(target, this.light, random)));

        refresh();
    }

    int direction(int fallback) {
        PaletteBank.Palette palette = preview();
        return palette == null ? settings.current().primaryDirection(light, fallback) : palette.directionOr(fallback);
    }

    void setDirection(int direction) {
        if (!editable) return;
        PaletteBank bank = settings.current();
        PaletteBank.Palette palette = preview();
        PaletteBank updated = palette == null ? bank.withPrimaryDirection(light, direction)
                : bank.withSlot(light, selection(), palette.withDirection(direction));
        settings.update(updated, true);
        onChange.run();
    }

    void addActions(LinearLayout card) {
        addRow(card, editActions);
    }

    void setEditable(boolean editable) {
        if (this.editable == editable) return;
        this.editable = editable;
        refresh();
    }

    void setGradientPage(boolean gradientPage) {
        this.gradientPage = gradientPage;
    }

    void flush() {
        settings.flush();
    }

    void reload() {
        settings.reload();
        refresh();
    }

    void setPreviewBackground(boolean light) {
        if (this.light == light) return;
        settings.flush();
        this.light = light;
        refresh();
    }

    PaletteBank.Palette preview() {
        int slot = selection();
        return slot == PaletteBank.ORIGINAL ? null : settings.current().slot(light, slot);
    }

    boolean editingSlot() {
        return selection() != PaletteBank.ORIGINAL;
    }

    void setBackupColors(PaletteBank.Palette palette) {
        if (!editingSlot()) return;
        settings.update(settings.current().withSlot(light, selection(), palette), false);
    }

    void editColor(int index, int color) {
        PaletteBank.Palette palette = preview();
        if (palette == null) return;
        if (gradientClock) {
            int[] stops = palette.gradientColors();
            stops[index == 0 ? 0 : stops.length - 1] = color;
            setBackupColors(palette.withGradient(stops[0], stops[stops.length - 1]));
        } else {
            int[] colors = palette.toArray();
            colors[index] = color;
            if (target == PaletteBank.Target.CLOCK) palette = palette.withGradient(palette.gradientColors());
            setBackupColors(palette.withColors(colors));
        }
    }

    void saveState(Bundle outState) {
        outState.putIntArray(STATE, editing.clone());
    }

    private void restore(Bundle outState) {
        int[] values = outState == null ? null : outState.getIntArray(STATE);
        if (values == null || values.length != editing.length) return;
        for (int i = 0; i < values.length; i++) {
            if (values[i] >= PaletteBank.ORIGINAL && values[i] < PaletteBank.SLOT_COUNT) editing[i] = values[i];
        }
    }

    private PaletteBank.Palette mixColors(PaletteBank.Palette current, PaletteBank.Palette mix) {
        if (gradientPage) {
            return target == PaletteBank.Target.BATTERY
                    ? current.withGradient(BatteryGradients.fromSolid(mix.at(0), mix.at(1), mix.at(2)).toArray())
                    : current.withGradient(mix.gradientEdge(false), mix.gradientEdge(true));
        }
        return target == PaletteBank.Target.CLOCK
                ? current.withGradient(current.gradientColors()).withColors(mix.toArray())
                : current.withColors(mix.toArray());
    }

    private void useMix(PaletteBank.Palette mix) {
        finishEditing.run();
        PaletteBank.Palette current = preview();
        if (current == null) return;
        setBackupColors(mixColors(current, mix));
        settings.flush();
        onChange.run();
    }

    private void presets() {
        finishEditing.run();
        PaletteBank.Palette current = preview();
        if (current == null) return;
        boolean lightBackground = light;
        int direction = current.directionOr(target == PaletteBank.Target.CLOCK
                ? ClockSecondsConfig.getGradientDirection(activity.getContentResolver())
                : ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL);
        boolean batteryGradient = target == PaletteBank.Target.BATTERY && gradientPage;
        int[] batteryLevels = target == PaletteBank.Target.BATTERY && !batteryGradient
                ? batteryPreviewLevels() : null;

        ScrollView scroller = new ScrollView(activity);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(6), dp(16), dp(8));
        scroller.addView(list);
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(R.string.settings_palette_builtins)
                .setView(scroller).setNegativeButton(android.R.string.cancel, null).create();
        for (int i = 0; i < FAMILIES.length; i++) {
            PaletteBank.Palette mix = PaletteMix.builtin(target, lightBackground, i);
            PaletteBank.Palette styled = mixColors(current, mix);
            LinearLayout option = new LinearLayout(activity);
            option.setGravity(Gravity.CENTER_VERTICAL);
            option.setPadding(dp(10), dp(6), dp(6), dp(6));
            option.setMinimumHeight(dp(64));
            option.setFocusable(true);
            option.setBackground(new RippleDrawable(ColorStateList.valueOf(0x237C5CE0),
                    ColorSettingsStyle.round(activity, night ? 0xFF2A2340 : 0xFFF8F5FE, 14), null));
            TextView name = new TextView(activity);
            name.setText(FAMILIES[i]);
            name.setTextSize(14);
            name.setTextColor(ColorSettingsStyle.text(night));
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1);
            nameParams.setMarginEnd(dp(8));
            option.addView(name, nameParams);
            option.addView(presetPreview(styled, lightBackground, direction, batteryGradient, batteryLevels),
                    new LinearLayout.LayoutParams(dp(142), dp(54)));
            option.setOnClickListener(v -> {
                dialog.dismiss();
                useMix(mix);
            });
            LinearLayout.LayoutParams optionParams = new LinearLayout.LayoutParams(-1, -2);
            optionParams.bottomMargin = dp(5);
            list.addView(option, optionParams);
        }
        dialog.show();
    }

    private SettingsPreviewClock presetPreview(PaletteBank.Palette palette, boolean lightBackground,
                                               int direction, boolean batteryGradient, int[] batteryLevels) {
        SettingsPreviewClock preview = new SettingsPreviewClock(activity);
        preview.setGravity(Gravity.CENTER);
        preview.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        preview.setTextColor(lightBackground ? 0xFF251D36 : 0xFFEAE6F8);
        preview.setBackground(ColorSettingsStyle.previewGlow(activity, lightBackground));
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        preview.setIncludeFontPadding(false);
        if (target == PaletteBank.Target.CLOCK) {
            preview.setMaxLines(1);
            preview.setHorizontallyScrolling(false);
            preview.setAutoSizeTextTypeUniformWithConfiguration(16, 26, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        } else {
            preview.setTextSize(20);
        }
        if (batteryLevels != null) {
            SpannableStringBuilder sample = new SpannableStringBuilder();
            for (int i = 0; i < batteryLevels.length; i++) {
                if (i > 0) sample.append("  ");
                int start = sample.length();
                sample.append(Integer.toString(batteryLevels[i])).append('%');
                sample.setSpan(new ForegroundColorSpan(palette.at(i)), start, sample.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            preview.setTextSize(15);
            preview.setText(sample);
        } else if (target == PaletteBank.Target.CLOCK && !gradientClock) {
            SpannableStringBuilder sample = new SpannableStringBuilder("12:34:56");
            for (int i = 0; i < sample.length(); i++) {
                int slot = ClockSecondsConfig.slotOfChar(sample, i);
                Object span = slot >= 0 ? new ForegroundColorSpan(palette.at(slot)) : new ColonLiftSpan();
                sample.setSpan(span, i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            preview.setText(sample);
        } else {
            preview.setGradientDirection(direction);
            preview.setGradientColors(batteryGradient ? palette.batteryGradients().stops(batterySettings().rangeAt(65))
                    : target == PaletteBank.Target.ICONS && gradientPage
                    ? new int[]{palette.gradientEdge(false), palette.gradientEdge(true)}
                    : palette.gradientColors());
            preview.setText(batteryGradient ? "65%" : target == PaletteBank.Target.ICONS ? "▂▃▅▇   ◉" : "12:34:56");
        }
        return preview;
    }

    private int[] batteryPreviewLevels() {
        BatteryColors colors = batterySettings();
        return new int[]{colors.lowThrough(), colors.mediumThrough(), (colors.mediumThrough() + 101) / 2};
    }

    private BatteryColors batterySettings() {
        return BatteryColors.decode(Settings.Secure.getString(activity.getContentResolver(),
                ClockSecondsConfig.BATTERY_COLORS_KEY));
    }

    private void refresh() {
        boolean automatic = settings.current().autoContrast(light);
        if (!automatic) editing[side(light)] = PaletteBank.ORIGINAL;
        int selected = selection();
        autoContrast.setChecked(automatic);
        autoContrast.setEnabled(editable);
        contrastHelp.setEnabled(editable);
        contrastHelp.setFocusable(editable);
        for (int i = 0; i < slots.length; i++) {
            int slot = i - 1;
            boolean primary = slot == PaletteBank.ORIGINAL;
            String label = primary ? activity.getString(R.string.settings_palette_original)
                    : activity.getString(light ? R.string.settings_palette_slot_light
                            : R.string.settings_palette_slot_dark, slot + 1);
            slots[i].setText(label);
            boolean enabled = editable && (primary || automatic);
            slots[i].setEnabled(enabled);
            slots[i].setFocusable(enabled);
            slots[i].setAlpha(enabled ? 1f : 0.45f);
            ColorSettingsStyle.segment(slots[i], night, slot == selected);
        }
        editActions.setVisibility(selected == PaletteBank.ORIGINAL ? View.GONE : View.VISIBLE);
    }

    private void addRow(LinearLayout parent, LinearLayout row) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        parent.addView(row, params);
    }

    private Button action(LinearLayout row, int text, boolean primary, Runnable click) {
        Button button = new Button(activity);
        button.setText(text);
        button.setMinHeight(dp(44));
        ColorSettingsStyle.action(button, night, primary);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        if (row.getChildCount() != 0) params.setMarginStart(dp(6));
        row.addView(button, params);
        button.setOnClickListener(v -> click.run());
        return button;
    }

    private int selection() {
        return editable && settings.current().autoContrast(light) ? editing[side(light)] : PaletteBank.ORIGINAL;
    }

    private static int side(boolean light) {
        return light ? 1 : 0;
    }

    private int dp(int value) {
        return ColorSettingsStyle.dp(activity, value);
    }
}
