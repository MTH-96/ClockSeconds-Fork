package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Switch;
import android.view.Gravity;
import android.widget.Toast;

import java.util.Objects;
import java.util.Random;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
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
    private final LinearLayout commitActions;
    private final Switch autoContrast;
    private final Button save;
    private final Button apply;
    private final Random random = new Random();
    private final int[] editing = new int[2];
    private final PaletteBank.Palette[][] drafts = new PaletteBank.Palette[2][PaletteBank.SLOT_COUNT];
    private PaletteBank bank;
    private boolean saving;
    private boolean light;

    PaletteBankControls(Activity activity, LinearLayout card, boolean night, boolean light,
                        PaletteBank.Target target, boolean gradientClock, Bundle state,
                        Runnable finishEditing, Runnable onChange) {
        this.activity = activity;
        this.night = night;
        this.light = light;
        this.target = target;
        this.gradientClock = gradientClock;
        this.finishEditing = finishEditing;
        this.onChange = onChange;
        bank = PaletteBank.read(activity.getContentResolver(), target);
        editing[0] = bank.selected(false);
        editing[1] = bank.selected(true);
        restore(state);

        LinearLayout strip = new LinearLayout(activity);
        int pad = dp(3);
        strip.setPadding(pad, pad, pad, pad);
        strip.setBackground(ColorSettingsStyle.round(activity, night ? 0xFF2A2340 : 0xFFF1EDFB, 999));
        addRow(card, strip);
        for (int i = 0; i < slots.length; i++) {
            int slot = i - 1;
            TextView chip = new TextView(activity);
            chip.setTextSize(13);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> {
                if (slot == selection()) return;
                finishEditing.run();
                editing[side(light)] = slot;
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
            boolean group = this.light;
            persist(bank.withAutoContrast(group, enable), () -> {
                if (enable) editing[side(group)] = PaletteBank.ORIGINAL;
                onChange.run();
            });
        });
        autoRow.addView(autoContrast, new LinearLayout.LayoutParams(0, -2, 1));
        TextView help = new TextView(activity);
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
                () -> useMix(PaletteMix.random(target, light, random)));

        commitActions = new LinearLayout(activity);
        save = action(commitActions, R.string.settings_palette_save_slot, false, () -> commit(false));
        apply = action(commitActions, R.string.settings_palette_use, true, () -> commit(true));
        refresh();
    }

    int direction(int fallback) {
        PaletteBank.Palette palette = preview();
        return palette == null ? bank.primaryDirection(light, fallback) : palette.directionOr(fallback);
    }

    void setDirection(int direction) {
        if (saving) return;
        if (editingSlot()) {
            setDraft(preview().withDirection(direction));
            onChange.run();
        } else {
            persist(bank.withPrimaryDirection(light, direction), onChange);
        }
    }

    void addActions(LinearLayout card) {
        addRow(card, editActions);
        addRow(card, commitActions);
    }

    void reload() {
        if (saving) return;
        bank = PaletteBank.read(activity.getContentResolver(), target);
        refresh();
    }

    void setPreviewBackground(boolean light) {
        this.light = light;
        refresh();
    }

    PaletteBank.Palette preview() {
        int slot = selection();
        if (slot == PaletteBank.ORIGINAL) return null;
        PaletteBank.Palette draft = drafts[side(light)][slot];
        return draft == null ? bank.slot(light, slot) : draft;
    }

    boolean editingSlot() {
        return selection() != PaletteBank.ORIGINAL;
    }

    void setDraft(PaletteBank.Palette palette) {
        int slot = selection();
        drafts[side(light)][slot] = bank.slot(light, slot).equals(palette) ? null : palette;
        refresh();
    }

    void editColor(int index, int color) {
        PaletteBank.Palette palette = preview();
        if (gradientClock) {
            int[] stops = palette.gradientColors();
            stops[index == 0 ? 0 : stops.length - 1] = color;
            setDraft(palette.withGradient(stops[0], stops[stops.length - 1]));
        } else {
            int[] colors = palette.toArray();
            colors[index] = color;
            if (target == PaletteBank.Target.CLOCK) palette = palette.withGradient(palette.gradientColors());
            setDraft(palette.withColors(colors));
        }
    }

    void saveState(Bundle outState) {
        Bundle state = new Bundle();
        state.putIntArray("editing", editing);
        PaletteBank working = bank;
        int changed = 0;
        for (int group = 0; group < drafts.length; group++) {
            for (int slot = 0; slot < PaletteBank.SLOT_COUNT; slot++) {
                PaletteBank.Palette draft = drafts[group][slot];
                if (draft == null) continue;
                changed |= 1 << (group * PaletteBank.SLOT_COUNT + slot);
                working = working.withSlot(group == 1, slot, draft);
            }
        }
        if (changed != 0) {
            state.putInt("changed", changed);
            state.putString("working", working.encode());
        }
        outState.putBundle(STATE, state);
    }

    private void restore(Bundle outState) {
        Bundle state = outState == null ? null : outState.getBundle(STATE);
        if (state == null) return;
        int[] values = state.getIntArray("editing");
        if (values != null) System.arraycopy(values, 0, editing, 0, editing.length);
        int changed = state.getInt("changed");
        if (changed == 0) return;
        PaletteBank working = PaletteBank.decode(target, state.getString("working"));
        for (int group = 0; group < drafts.length; group++) {
            for (int slot = 0; slot < PaletteBank.SLOT_COUNT; slot++) {
                if ((changed & (1 << (group * PaletteBank.SLOT_COUNT + slot))) != 0) {
                    PaletteBank.Palette draft = working.slot(group == 1, slot);
                    if (!bank.slot(group == 1, slot).equals(draft)) drafts[group][slot] = draft;
                }
            }
        }
    }

    private void useMix(PaletteBank.Palette mix) {
        finishEditing.run();
        PaletteBank.Palette current = preview();
        if (target == PaletteBank.Target.CLOCK) {
            mix = gradientClock
                    ? current.withGradient(mix.gradientEdge(false), mix.gradientEdge(true))
                    : current.withGradient(current.gradientColors()).withColors(mix.toArray());
        } else {
            mix = current.withColors(mix.toArray());
        }
        setDraft(mix);
        onChange.run();
    }

    private void presets() {
        CharSequence[] names = new CharSequence[FAMILIES.length];
        for (int i = 0; i < names.length; i++) names[i] = activity.getText(FAMILIES[i]);
        new AlertDialog.Builder(activity).setTitle(R.string.settings_palette_builtins)
                .setItems(names, (d, index) -> useMix(PaletteMix.builtin(target, light, index)))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void commit(boolean activate) {
        if (saving) return;
        finishEditing.run();
        boolean group = light;
        int slot = selection();
        PaletteBank.Palette draft = slot == PaletteBank.ORIGINAL ? null : drafts[side(group)][slot];
        PaletteBank updated = draft == null ? bank : bank.withSlot(group, slot, draft);
        PaletteBank next = activate ? updated.withSelection(group, slot) : updated;
        persist(next, () -> {
            if (draft != null && Objects.equals(draft, drafts[side(group)][slot])) {
                drafts[side(group)][slot] = null;
            }
        });
    }

    private void persist(PaletteBank next, Runnable onSaved) {
        if (saving || next.encode().equals(bank.encode())) return;
        saving = true;
        refresh();
        String value = next.encode();
        SecureSettingWriter.write(activity, target.key, value, new Intent(PaletteBank.ACTION_SET)
                .putExtra(PaletteBank.EXTRA_TARGET, target.key)
                .putExtra(ClockSecondsConfig.EXTRA_COLORS, value), ok -> {
                    saving = false;
                    if (ok) {
                        bank = next;
                        onSaved.run();
                    } else {
                        Toast.makeText(activity, R.string.settings_write_failed, Toast.LENGTH_LONG).show();
                    }
                    refresh();
                });
    }

    private void refresh() {
        int selected = selection();
        int applied = bank.selected(light);
        autoContrast.setChecked(bank.autoContrast(light));
        autoContrast.setEnabled(!saving);
        for (int i = 0; i < slots.length; i++) {
            int slot = i - 1;
            String label = slot == PaletteBank.ORIGINAL ? activity.getString(R.string.settings_palette_original)
                    : activity.getString(light ? R.string.settings_palette_slot_light
                            : R.string.settings_palette_slot_dark, slot + 1);
            slots[i].setText(slot == applied ? label + " ✓" : label);
            slots[i].setContentDescription(slot == applied
                    ? activity.getString(R.string.settings_palette_active, label) : label);
            ColorSettingsStyle.segment(slots[i], night, slot == selected);
        }
        boolean alternate = selected != PaletteBank.ORIGINAL;
        boolean changed = alternate && drafts[side(light)][selected] != null;
        editActions.setVisibility(alternate ? View.VISIBLE : View.GONE);
        save.setVisibility(changed && selected != applied ? View.VISIBLE : View.GONE);
        save.setEnabled(!saving);
        apply.setVisibility(selected != applied || changed ? View.VISIBLE : View.GONE);
        apply.setEnabled(!saving);
        apply.setText(!alternate ? R.string.settings_palette_use_original
                : changed ? R.string.settings_palette_save_apply : R.string.settings_palette_use);
        commitActions.setVisibility(apply.getVisibility());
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
        return editing[side(light)];
    }

    private static int side(boolean light) {
        return light ? 1 : 0;
    }

    private int dp(int value) {
        return ColorSettingsStyle.dp(activity, value);
    }
}
