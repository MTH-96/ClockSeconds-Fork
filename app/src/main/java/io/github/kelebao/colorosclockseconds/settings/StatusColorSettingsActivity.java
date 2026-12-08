package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;


import io.github.kelebao.colorosclockseconds.BatteryColors;
import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.OutlineStyle;
import io.github.kelebao.colorosclockseconds.PaletteBank;
import io.github.kelebao.colorosclockseconds.R;

/** Full-screen battery and notification appearance settings. */
public final class StatusColorSettingsActivity extends Activity {
    static final String EXTRA_BATTERY = "battery";

    private static final int[] BATTERY_RANGES = {R.string.settings_battery_range_low,
            R.string.settings_battery_range_medium, R.string.settings_battery_range_high};
    private final int[] colorLabels = {R.string.settings_battery_color_low,
            R.string.settings_battery_color_medium, R.string.settings_battery_color_high};
    private final Button[] swatches = new Button[3];
    private boolean batteryPage;
    private boolean night;
    private boolean lightPreview;
    private boolean adaptive;
    private int mode;
    private int range;
    private int percent;
    private int[][] palettes;
    private BatteryColors original;
    private EditText lowLimit;
    private EditText mediumLimit;
    private PaletteColorEditor colorEditor;
    private LinearLayout colorTargets;
    private Button gradientDirection;
    private LinearLayout thresholdControls;
    private Switch shadeClock;
    private Switch statusIcons;
    private SettingsPreviewClock preview;
    private SettingsPreviewClock iconsPreview;
    private LinearLayout previewSurface;
    private TextView darkTab;
    private TextView lightTab;
    private OutlineControls outlineControls;
    private PaletteBankControls paletteBank;


    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        batteryPage = getIntent().getBooleanExtra(EXTRA_BATTERY, false);
        night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        lightPreview = state == null ? !night : state.getBoolean("light");
        int title = batteryPage ? R.string.settings_battery_color : R.string.settings_notification_color;
        setTitle(title);
        if (state != null) range = state.getInt("range");
        if (batteryPage) {
            original = BatteryColors.decode(Settings.Secure.getString(
                    getContentResolver(), ClockSecondsConfig.BATTERY_COLORS_KEY));
            restoreDraft(state);
        }

        LinearLayout root = column();
        root.setBackgroundColor(night ? 0xFF151021 : 0xFFF3F0FA);
        root.setFocusableInTouchMode(true);
        root.addView(buildHeader(title));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = column();
        content.setPadding(dp(18), dp(6), dp(18), dp(22));
        content.setClipChildren(false);
        content.setClipToPadding(false);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        buildPreview(content);
        outlineControls = new OutlineControls(this, content, night, lightPreview, batteryPage
                ? OutlineStyle.Target.BATTERY : OutlineStyle.Target.NOTIFICATION, state, this::renderOutline);
        if (batteryPage) {
            buildBatteryControls(content, state);
            Button save = button(getString(R.string.settings_task_save));
            ColorSettingsStyle.action(save, night, true);
            save.setOnClickListener(v -> saveBattery(save));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
            lp.setMargins(dp(18), dp(4), dp(18), dp(10));
            root.addView(save, lp);
            refreshBattery();
        } else {
            buildNotificationControls(content, state);
            refreshColorEditor();
            refreshNotification();
        }
        renderOutline();
        setContentView(root);
        installInsets(root);
        root.requestFocus();
        root.requestApplyInsets();
    }

    private void restoreDraft(Bundle state) {
        int[] dark = {original.lowColor(), original.mediumColor(), original.highColor()};
        int[] light = {original.lightLowColor(), original.lightMediumColor(), original.lightHighColor()};
        palettes = new int[][]{dark, light};
        mode = original.mode();
        adaptive = original.adaptive();
        percent = 65;
        if (state != null) {
            palettes[0] = state.getIntArray("dark");
            palettes[1] = state.getIntArray("light_colors");
            mode = state.getInt("mode");
            adaptive = state.getBoolean("adaptive");
            percent = state.getInt("percent");
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("light", lightPreview);
        state.putInt("range", range);
        paletteBank.saveState(state);
        outlineControls.saveState(state);
        if (batteryPage) {
            state.putIntArray("dark", palettes[0]);
            state.putIntArray("light_colors", palettes[1]);
            state.putInt("mode", mode);
            state.putBoolean("adaptive", adaptive);
            state.putInt("percent", percent);
            state.putString("low", lowLimit.getText().toString());
            state.putString("medium", mediumLimit.getText().toString());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (outlineControls != null) {
            outlineControls.reload();
            renderOutline();
        }
        if (paletteBank != null) {
            paletteBank.reload();
            onPaletteChanged();
        }
    }

    private void installInsets(LinearLayout root) {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                var keyboard = insets.getInsets(WindowInsets.Type.ime());
                view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard.bottom));
                return insets;
            });
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int appearance = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(night ? 0 : appearance, appearance);
            }
        }
    }

    private FrameLayout buildHeader(int title) {
        FrameLayout header = new FrameLayout(this);
        header.setBackground(ColorSettingsStyle.round(this, night ? 0xFF241D38 : Color.WHITE, 999));
        header.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(46));
        lp.setMargins(dp(12), dp(6), dp(12), dp(4));
        header.setLayoutParams(lp);
        TextView text = label(getString(title), 16);
        text.setGravity(Gravity.CENTER);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(text, new FrameLayout.LayoutParams(-1, -1));
        TextView back = label("‹", 24);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription(getString(R.string.settings_task_back));
        back.setFocusable(true);
        back.setOnClickListener(v -> finish());
        header.addView(back, new FrameLayout.LayoutParams(dp(44), -1, Gravity.START));
        View divider = new View(this);
        divider.setBackgroundColor(night ? 0x22FFFFFF : 0xFFEDE8F6);
        FrameLayout.LayoutParams dividerLp = new FrameLayout.LayoutParams(dp(1), -1, Gravity.START);
        dividerLp.setMarginStart(dp(44));
        header.addView(divider, dividerLp);
        return header;
    }

    private void addBackgroundTabs(LinearLayout card) {
        LinearLayout track = new LinearLayout(this);
        track.setPadding(dp(3), dp(3), dp(3), dp(3));
        track.setBackground(ColorSettingsStyle.round(this, night ? 0xFF2A2340 : 0xFFF1EDFB, 999));
        darkTab = label(getString(R.string.settings_tab_dark), 13);
        lightTab = label(getString(R.string.settings_tab_light), 13);
        track.addView(darkTab, new LinearLayout.LayoutParams(0, dp(42), 1f));
        track.addView(lightTab, new LinearLayout.LayoutParams(0, dp(42), 1f));
        darkTab.setFocusable(true);
        lightTab.setFocusable(true);
        darkTab.setOnClickListener(v -> selectBackground(false));
        lightTab.setOnClickListener(v -> selectBackground(true));
        card.addView(track);
        LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(-1, dp(1));
        dividerLp.topMargin = dp(14);
        dividerLp.bottomMargin = dp(10);
        View divider = new View(this);
        divider.setBackgroundColor(night ? 0x22FFFFFF : 0xFFF0EDF7);
        card.addView(divider, dividerLp);
        updateTabs();
    }

    private void selectBackground(boolean light) {
        if (lightPreview == light) return;
        colorEditor.finishEditing();
        lightPreview = light;
        paletteBank.setPreviewBackground(light);
        outlineControls.setPreviewBackground(light);
        updateTabs();
        renderOutline();
        if (batteryPage) refreshBattery();
        else {
            refreshColorEditor();
            refreshNotification();
        }
    }

    private void updateTabs() {
        ColorSettingsStyle.segment(darkTab, night, !lightPreview);
        ColorSettingsStyle.segment(lightTab, night, lightPreview);
    }

    private void renderOutline() {
        OutlineStyle style = outlineControls.style();
        preview.setOutlineStyle(style, lightPreview);
        if (iconsPreview != null) iconsPreview.setOutlineStyle(style, lightPreview);
    }

    private void buildPreview(LinearLayout content) {
        LinearLayout card = card(content);
        addBackgroundTabs(card);

        previewSurface = column();
        previewSurface.setPadding(dp(14), dp(10), dp(14), dp(10));
        card.addView(previewSurface);
        if (!batteryPage) {
            iconsPreview = previewText(19);
            iconsPreview.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            iconsPreview.setContentDescription(getString(R.string.settings_notification_icons));
            previewSurface.addView(iconsPreview, new LinearLayout.LayoutParams(-1, dp(30)));
        }
        preview = previewText(batteryPage ? 44 : 38);
        previewSurface.addView(preview, new LinearLayout.LayoutParams(-1, dp(74)));
        if (batteryPage) {
            SeekBar simulate = new SeekBar(this);
            simulate.setProgressTintList(ColorStateList.valueOf(ColorSettingsStyle.accent(night)));
            simulate.setThumbTintList(ColorStateList.valueOf(ColorSettingsStyle.accent(night)));
            simulate.setMax(100);
            simulate.setProgress(percent);
            simulate.setContentDescription(getString(R.string.settings_battery_preview_level));
            simulate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                    percent = value;
                    renderBatteryPreview();
                }
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {}
            });
            card.addView(simulate);
        }
    }

    private void buildBatteryControls(LinearLayout content, Bundle state) {
        LinearLayout modesCard = card(content);
        RadioGroup modes = new RadioGroup(this);
        int nativeId = addChoice(modes, R.string.settings_battery_color_native);
        int thresholdId = addChoice(modes, R.string.settings_battery_color_thresholds);
        int gradientId = addChoice(modes, R.string.settings_battery_color_gradient);
        modes.check(mode == BatteryColors.THRESHOLDS ? thresholdId
                : mode == BatteryColors.GRADIENT ? gradientId : nativeId);
        modesCard.addView(modes);

        thresholdControls = card(content);
        addHeading(thresholdControls, R.string.settings_battery_color_thresholds);
        Switch adaptiveSwitch = new Switch(this);
        adaptiveSwitch.setText(R.string.settings_battery_adaptive);
        styleSwitch(adaptiveSwitch);
        adaptiveSwitch.setChecked(adaptive);
        adaptiveSwitch.setMinHeight(dp(48));
        adaptiveSwitch.setOnCheckedChangeListener((button, checked) -> {
            adaptive = checked;
            refreshBattery();
        });
        thresholdControls.addView(adaptiveSwitch);
        lowLimit = limitField(thresholdControls, R.string.settings_battery_color_low_limit,
                state == null ? Integer.toString(original.lowThrough()) : state.getString("low"));
        mediumLimit = limitField(thresholdControls, R.string.settings_battery_color_medium_limit,
                state == null ? Integer.toString(original.mediumThrough()) : state.getString("medium"));
        watch(lowLimit, value -> renderBatteryPreview());
        watch(mediumLimit, value -> renderBatteryPreview());

        buildColorPalette(content, state);

        modes.setOnCheckedChangeListener((group, id) -> {
            colorEditor.finishEditing();
            mode = id == thresholdId ? BatteryColors.THRESHOLDS
                    : id == gradientId ? BatteryColors.GRADIENT : BatteryColors.NATIVE;
            refreshBattery();
        });
    }

    private int[] editPalette() {
        return palettes[adaptive && lightPreview ? 1 : 0];
    }

    private void buildColorPalette(LinearLayout content, Bundle state) {
        LinearLayout card = card(content);
        addHeading(card, R.string.settings_digit_palette);
        paletteBank = new PaletteBankControls(this, card, night, lightPreview,
                batteryPage ? PaletteBank.Target.BATTERY : PaletteBank.Target.ICONS, false, state,
                () -> colorEditor.finishEditing(), this::onPaletteChanged);

        colorTargets = column();
        card.addView(colorTargets);
        LinearLayout row = new LinearLayout(this);
        colorTargets.addView(row);
        for (int i = 0; i < swatches.length; i++) {
            final int index = i;
            Button swatch = button("");
            swatches[i] = swatch;
            swatch.setOnClickListener(v -> {
                if (range == index) return;
                colorEditor.finishEditing();
                range = index;
                refreshColorEditor();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(44), 1);
            params.topMargin = dp(12);
            if (i > 0) params.setMarginStart(dp(5));
            row.addView(swatch, params);
        }
        colorEditor = new PaletteColorEditor(this, night, this::pickColor);
        colorTargets.addView(colorEditor);
        gradientDirection = button("");
        gradientDirection.setOnClickListener(v -> showGradientDirections());
        addAction(card, gradientDirection);
        paletteBank.addActions(card);
    }

    private static final int[] DIRECTIONS = {1, 0, 11, 16, 19, 20, 21, 22, 23, 24, 25};
    private static final int[] DIRECTION_LABELS = {
            R.string.settings_gradient_dir_v, R.string.settings_gradient_dir_h,
            R.string.settings_gradient_dir_mesh_quadrant, R.string.settings_gradient_dir_grain,
            R.string.settings_gradient_dir_chrome, R.string.settings_gradient_dir_stripes,
            R.string.settings_gradient_dir_wave_slice, R.string.settings_gradient_dir_low_poly,
            R.string.settings_gradient_dir_terrazzo, R.string.settings_gradient_dir_qr_code,
            R.string.settings_gradient_dir_mercury
    };

    private void showGradientDirections() {
        boolean rangeColors = batteryPage && paletteBank.editingSlot();
        boolean inheritsClock = !paletteBank.editingSlot();
        int offset = rangeColors || inheritsClock ? 1 : 0;
        CharSequence[] labels = new CharSequence[DIRECTIONS.length + offset];
        if (rangeColors) labels[0] = getText(R.string.settings_battery_color_thresholds);
        if (inheritsClock) labels[0] = getText(R.string.settings_battery_color_gradient);
        int direction = paletteBank.direction(PaletteBank.INHERIT_DIRECTION);
        int checked = offset > 0 && direction < 0 ? 0 : -1;
        for (int i = 0; i < DIRECTIONS.length; i++) {
            labels[i + offset] = getText(DIRECTION_LABELS[i]);
            if (direction == DIRECTIONS[i]) checked = i + offset;
        }
        new AlertDialog.Builder(this).setTitle(R.string.settings_gradient_dir)
                .setSingleChoiceItems(labels, checked, (dialog, item) -> {
                    dialog.dismiss();
                    colorEditor.finishEditing();
                    paletteBank.setDirection(offset > 0 && item == 0
                            ? PaletteBank.INHERIT_DIRECTION : DIRECTIONS[item - offset]);
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void refreshGradientDirection() {
        boolean show = paletteBank.editingSlot() || (batteryPage ? mode == BatteryColors.GRADIENT
                : statusIcons.isChecked());
        gradientDirection.setVisibility(show ? View.VISIBLE : View.GONE);
        int selected = paletteBank.direction(PaletteBank.INHERIT_DIRECTION);
        String label = getString(R.string.settings_gradient_dir);
        int choice = batteryPage && paletteBank.editingSlot() && selected < 0
                ? R.string.settings_battery_color_thresholds : 0;
        for (int i = 0; i < DIRECTIONS.length; i++) {
            if (selected == DIRECTIONS[i]) choice = DIRECTION_LABELS[i];
        }
        gradientDirection.setText(choice == 0 ? label : label + " · " + getString(choice));
    }

    private void onPaletteChanged() {
        if (batteryPage) refreshBattery();
        else {
            refreshColorEditor();
            refreshNotification();
        }
    }

    private void refreshBattery() {
        thresholdControls.setVisibility(mode == BatteryColors.THRESHOLDS ? View.VISIBLE : View.GONE);
        refreshColorEditor();
        renderBatteryPreview();
    }

    private void refreshColorEditor() {
        PaletteBank.Palette palette = paletteBank.preview();
        boolean editable = palette != null || (batteryPage && mode == BatteryColors.THRESHOLDS);
        colorTargets.setVisibility(editable ? View.VISIBLE : View.GONE);
        refreshGradientDirection();
        if (!editable) return;
        colorEditor.setColor(palette == null ? editPalette()[range] : palette.at(range));
        updateSwatches();
    }

    private void pickColor(int color) {
        if (paletteBank.editingSlot()) paletteBank.editColor(range, color);
        else if (batteryPage) editPalette()[range] = color;
        updateSwatches();
        if (batteryPage) renderBatteryPreview();
        else refreshNotification();
    }

    private void updateSwatches() {
        PaletteBank.Palette palette = paletteBank.preview();
        int[] colors = palette == null ? editPalette() : palette.toArray();
        for (int i = 0; i < colors.length; i++) {
            Button swatch = swatches[i];
            int tint = colors[i];
            int label = batteryPage ? colorLabels[i] : R.string.settings_palette_color_number;
            String name = batteryPage ? getString(label) : getString(label, i + 1);
            swatch.setText(batteryPage ? getString(BATTERY_RANGES[i]) : Integer.toString(i + 1));
            swatch.setContentDescription(name + " " + PaletteColorEditor.hexRgb(tint));
            swatch.setSelected(range == i);
            ColorSettingsStyle.action(swatch, night, range == i);
            GradientDrawable dot = round(tint, 999);
            dot.setBounds(0, 0, dp(16), dp(16));
            dot.setStroke(dp(1), range == i ? Color.WHITE : ColorSettingsStyle.accent(night));
            swatch.setCompoundDrawablesRelative(dot, null, null, null);
            swatch.setCompoundDrawablePadding(dp(4));
            swatch.setPaddingRelative(dp(9), 0, dp(9), 0);
        }
    }

    private BatteryColors draft(int low, int medium) {
        int[] dark = palettes[0];
        int[] light = palettes[1];
        return new BatteryColors(mode, low, medium, dark[0], dark[1], dark[2], adaptive,
                light[0], light[1], light[2]);
    }

    private void renderBatteryPreview() {
        int systemText = setPreviewBackground();
        int color = systemText;
        preview.clearGradient();
        PaletteBank.Palette bank = paletteBank == null ? null : paletteBank.preview();
        if (bank != null && bank.directionOr(PaletteBank.INHERIT_DIRECTION) >= 0) {
            preview.setGradientDirection(bank.directionOr(ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL));
            preview.setGradientColors(bank.gradientColors());
        } else if ((mode == BatteryColors.THRESHOLDS || bank != null) && lowLimit != null && mediumLimit != null) {
            BatteryColors colors;
            try {
                colors = draft(Integer.parseInt(lowLimit.getText().toString()),
                        Integer.parseInt(mediumLimit.getText().toString()));
            } catch (IllegalArgumentException e) {
                colors = draft(original.lowThrough(), original.mediumThrough());
            }
            color = bank == null ? colors.colorAt(percent, lightPreview) : bank.at(colors.rangeAt(percent));
        } else if (mode == BatteryColors.GRADIENT) {
            boolean gradient = ClockSecondsConfig.isGradientEnabled(getContentResolver());
            int[] stops = iconGradientColors(effectiveDigits(), systemText, gradient);
            preview.setGradientDirection(paletteBank.direction(iconGradientDirection(gradient)));
            preview.setGradientColors(stops);
        }
        preview.setTextColor(color);
        preview.setText(percent + "%");
    }

    private void saveBattery(Button save) {
        colorEditor.finishEditing();
        BatteryColors selected;
        try {
            int low = Integer.parseInt(lowLimit.getText().toString());
            int medium = Integer.parseInt(mediumLimit.getText().toString());
            selected = draft(low, medium);
        } catch (IllegalArgumentException e) {
            if (mode == BatteryColors.THRESHOLDS) {
                mediumLimit.setError(getString(R.string.settings_battery_color_invalid_limits));
                return;
            }
            selected = draft(original.lowThrough(), original.mediumThrough());
        }
        save.setEnabled(false);
        String value = selected.encode();
        SecureSettingWriter.write(this, ClockSecondsConfig.BATTERY_COLORS_KEY, value,
                new Intent(ClockSecondsConfig.ACTION_SET_BATTERY_COLORS)
                        .putExtra(ClockSecondsConfig.EXTRA_COLORS, value), ok -> {
                    save.setEnabled(true);
                    if (ok) finish();
                    else writeFailed();
                });
    }

    private void buildNotificationControls(LinearLayout content, Bundle state) {
        LinearLayout controls = card(content);
        shadeClock = addSwitch(controls, R.string.settings_notification_clock,
                ClockSecondsConfig.isQsClockEnabled(getContentResolver()),
                ClockSecondsConfig.QS_CLOCK_ENABLED_KEY, ClockSecondsConfig.ACTION_SET_QS_CLOCK);
        statusIcons = addSwitch(controls, R.string.settings_notification_icons,
                ClockSecondsConfig.isStatusIconGradientEnabled(getContentResolver()),
                ClockSecondsConfig.STATUS_ICON_GRADIENT_KEY, ClockSecondsConfig.ACTION_SET_STATUS_ICON_GRADIENT);
        buildColorPalette(content, state);

        LinearLayout colors = card(content);
        addHeading(colors, R.string.settings_notification_shared_palette);
        TextView description = label(getString(R.string.settings_notification_shared_palette_desc), 13);
        description.setTextColor(ColorSettingsStyle.muted(night));
        colors.addView(description);
        Button digits = button(getString(R.string.settings_advanced_mono_title));
        digits.setOnClickListener(v -> openClockPalette(AdvancedSettingsActivity.PAGE_MONO));
        addAction(colors, digits);
        Button gradient = button(getString(R.string.settings_advanced_grad_title));
        gradient.setOnClickListener(v -> openClockPalette(AdvancedSettingsActivity.PAGE_GRAD));
        addAction(colors, gradient);
    }

    private Switch addSwitch(LinearLayout parent, int title, boolean checked, String key, String action) {
        Switch control = new Switch(this);
        control.setText(title);
        styleSwitch(control);
        control.setChecked(checked);
        control.setMinHeight(dp(58));
        control.setOnClickListener(v -> {
            boolean enabled = control.isChecked();
            refreshColorEditor();
            refreshNotification();
            control.setEnabled(false);
            SecureSettingWriter.write(this, key, enabled ? "1" : "0", new Intent(action)
                    .putExtra(ClockSecondsConfig.EXTRA_ENABLED, enabled ? 1 : 0), ok -> {
                        if (!ok) {
                            control.setChecked(!enabled);
                            writeFailed();
                            refreshColorEditor();
                            refreshNotification();
                        }
                        control.setEnabled(true);
                    });
        });
        parent.addView(control, new LinearLayout.LayoutParams(-1, -2));
        return control;
    }

    private void openClockPalette(String page) {
        startActivity(new Intent(this, AdvancedSettingsActivity.class)
                .putExtra(AdvancedSettingsActivity.EXTRA_PAGE, page));
    }

    private void refreshNotification() {
        int systemText = setPreviewBackground();
        int[] digits = effectiveDigits();
        PaletteBank clockBank = PaletteBank.read(getContentResolver(), PaletteBank.Target.CLOCK);
        PaletteBank.Palette bank = clockBank.active(lightPreview);
        int[] stops = bank == null ? gradientColors(digits, systemText) : bank.gradientColors();
        int fallback = ClockSecondsConfig.getGradientDirection(getContentResolver());
        int direction = bank == null ? clockBank.primaryDirection(lightPreview, fallback) : bank.directionOr(fallback);
        preview.setTextColor(systemText);
        preview.clearGradient();
        iconsPreview.setTextColor(systemText);
        iconsPreview.clearGradient();
        boolean gradient = ClockSecondsConfig.isGradientEnabled(getContentResolver());
        boolean customizeClock = shadeClock.isChecked()
                && (bank != null || ClockSecondsConfig.isHourColorEnabled(getContentResolver()));
        boolean seconds = shadeClock.isChecked() && ClockSecondsConfig.isEnabled(getContentResolver());
        String example = seconds ? "18:42:07" : "18:42";
        if (customizeClock && gradient) {
            preview.setGradientDirection(direction);
            preview.setGradientColors(stops);
            preview.setText(example);
        } else if (customizeClock) {
            SpannableString text = new SpannableString(example);
            boolean adaptiveClock = ClockSecondsConfig.isAdaptiveColorEnabled(getContentResolver());
            for (int i = 0; i < text.length(); i++) {
                int slot = ClockSecondsConfig.slotOfChar(text, i);
                if (slot >= 0 && (bank != null || digits[slot] != ClockSecondsConfig.DIGIT_COLOR_FOLLOW)) {
                    int fill = bank != null ? bank.at(slot)
                            : ClockSecondsConfig.renderDigitColor(digits[slot], systemText, adaptiveClock);
                    text.setSpan(new ForegroundColorSpan(fill), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            preview.setText(text);
        } else {
            preview.setText(example);
        }
        PaletteBank.Palette icons = paletteBank.preview();
        if (icons != null) {
            iconsPreview.setGradientDirection(icons.directionOr(ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL));
            iconsPreview.setGradientColors(icons.toArray());
        } else if (statusIcons.isChecked()) {
            iconsPreview.setGradientDirection(paletteBank.direction(iconGradientDirection(gradient)));
            iconsPreview.setGradientColors(iconGradientColors(digits, systemText, gradient));
        }
        iconsPreview.setText("▂▃▅▇   ◉");
    }

    private boolean useLightClockPalette() {
        return lightPreview && ClockSecondsConfig.isAdaptiveColorEnabled(getContentResolver())
                && ClockSecondsConfig.isLightPaletteUsed(getContentResolver());
    }

    private int[] effectiveDigits() {
        ContentResolver resolver = getContentResolver();
        int[] digits = ClockSecondsConfig.getDigitColors(resolver);
        if (useLightClockPalette()) {
            for (int i = 0; i < digits.length; i++) {
                digits[i] = ClockSecondsConfig.resolvePaletteColor(digits[i],
                        ClockSecondsConfig.getDigitLightColor(resolver, i), true);
            }
        }
        return digits;
    }

    private int[] gradientColors(int[] digits, int systemText) {
        ContentResolver resolver = getContentResolver();
        int start = ClockSecondsConfig.getGradientStartColor(resolver);
        int end = ClockSecondsConfig.getGradientEndColor(resolver);
        if (useLightClockPalette()) {
            start = ClockSecondsConfig.resolvePaletteColor(start,
                    ClockSecondsConfig.getGradientLightColor(resolver, true), true);
            end = ClockSecondsConfig.resolvePaletteColor(end,
                    ClockSecondsConfig.getGradientLightColor(resolver, false), true);
        }
        return new int[]{
                ClockSecondsConfig.renderDigitColor(start == ClockSecondsConfig.GRADIENT_COLOR_AUTO
                        ? digits[0] : start, systemText, true),
                ClockSecondsConfig.renderDigitColor(end == ClockSecondsConfig.GRADIENT_COLOR_AUTO
                        ? digits[digits.length - 1] : end, systemText, true)
        };
    }

    private int[] iconGradientColors(int[] digits, int systemText, boolean gradient) {
        PaletteBank.Palette bank = PaletteBank.read(getContentResolver(), PaletteBank.Target.CLOCK)
                .active(lightPreview);
        if (bank != null) return gradient ? bank.gradientColors() : new int[]{bank.at(bank.size() - 1), bank.at(0)};
        if (gradient) return gradientColors(digits, systemText);
        return new int[]{
                ClockSecondsConfig.renderDigitColor(digits[digits.length - 1], systemText, true),
                ClockSecondsConfig.renderDigitColor(digits[0], systemText, true)
        };
    }

    private int iconGradientDirection(boolean gradient) {
        if (!gradient) return ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL;
        int fallback = ClockSecondsConfig.getGradientDirection(getContentResolver());
        PaletteBank bank = PaletteBank.read(getContentResolver(), PaletteBank.Target.CLOCK);
        PaletteBank.Palette selected = bank.active(lightPreview);
        return selected == null ? bank.primaryDirection(lightPreview, fallback) : selected.directionOr(fallback);
    }

    private int setPreviewBackground() {
        previewSurface.setBackground(ColorSettingsStyle.previewGlow(this, lightPreview));
        return lightPreview ? 0xFF1D142B : 0xFFF6F0FF;
    }

    private EditText limitField(LinearLayout parent, int title, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = label(getString(title), 14);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        EditText input = new EditText(this);
        input.setId(View.generateViewId());
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
        input.setText(value);
        label.setLabelFor(input.getId());
        row.addView(input, new LinearLayout.LayoutParams(dp(74), -2));
        parent.addView(row);
        return input;
    }

    private int addChoice(RadioGroup parent, int title) {
        RadioButton button = new RadioButton(this);
        button.setId(View.generateViewId());
        button.setText(title);
        button.setTextColor(ColorSettingsStyle.text(night));
        button.setButtonTintList(ColorStateList.valueOf(ColorSettingsStyle.accent(night)));
        button.setMinHeight(dp(46));
        parent.addView(button);
        return button.getId();
    }

    private void addHeading(LinearLayout parent, int title) {
        TextView heading = label(getString(title), 17);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        parent.addView(heading);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = ColorSettingsStyle.card(this, night);
        parent.addView(card);
        return card;
    }

    private void addAction(LinearLayout parent, Button button) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        button.setMinHeight(dp(44));
        parent.addView(button, lp);
    }

    private void styleSwitch(Switch control) {
        control.setTextColor(ColorSettingsStyle.text(night));
        control.setThumbTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{ColorSettingsStyle.accent(night), 0xFFB8ADC9}));
        control.setTrackTintList(ColorStateList.valueOf(night ? 0xFF5F4D83 : 0xFFDED4F5));
        control.setSwitchPadding(dp(10));
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private SettingsPreviewClock previewText(int size) {
        SettingsPreviewClock text = new SettingsPreviewClock(this);
        text.setTextSize(size);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.getPaint().setFakeBoldText(true);
        text.setFontFeatureSettings("tnum");
        text.setGravity(Gravity.CENTER);
        return text;
    }

    private TextView label(String title, int size) {
        TextView text = new TextView(this);
        text.setText(title);
        text.setTextSize(size);
        text.setTextColor(ColorSettingsStyle.text(night));
        return text;
    }

    private Button button(String title) {
        Button button = new Button(this);
        button.setText(title);
        ColorSettingsStyle.action(button, night, false);
        return button;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private static void watch(EditText input, java.util.function.Consumer<String> edited) {
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                edited.accept(text.toString());
            }
        });
    }

    private void writeFailed() {
        Toast.makeText(this, R.string.settings_write_failed, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
