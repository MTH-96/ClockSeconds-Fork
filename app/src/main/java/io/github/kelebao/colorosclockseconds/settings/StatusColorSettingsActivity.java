package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;


import io.github.kelebao.colorosclockseconds.BatteryColors;
import io.github.kelebao.colorosclockseconds.BatteryGradients;
import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.OutlineStyle;
import io.github.kelebao.colorosclockseconds.PaletteBank;
import io.github.kelebao.colorosclockseconds.R;

/** Full-screen battery and notification appearance settings. */
public final class StatusColorSettingsActivity extends Activity {
    static final String EXTRA_BATTERY = "battery";
    private static final int PICK_SHARED_PRESET = 102;

    private static final int[] BATTERY_RANGES = {R.string.settings_battery_range_low,
            R.string.settings_battery_range_medium, R.string.settings_battery_range_high};
    private final int[] colorLabels = {R.string.settings_battery_color_low,
            R.string.settings_battery_color_medium, R.string.settings_battery_color_high};
    private final TextView[] swatches = new TextView[ClockSecondsConfig.DIGIT_COUNT];
    private final GradientStopSwatch[] stops = new GradientStopSwatch[2];
    private final TextView[] batteryBands = new TextView[BATTERY_RANGES.length];
    private LinearLayout singleSwatchRow;
    private LinearLayout gradientSwatchRow;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable writeBattery = this::flushBattery;
    private PaletteBankSettings iconSettings;
    private PaletteBank iconSeed;
    private ColorModeTabs modeTabs;
    private ScrollView scroll;
    private boolean gradientPage;
    private int gradientMode;
    private boolean batteryWriting;
    private Switch batteryColor;
    private Switch batteryAdaptive;
    private Switch batteryFollow;
    private SeekBar batterySlider;
    private TextView sharedLabel;
    private boolean batteryPage;
    private boolean night;
    private boolean lightPreview;
    private boolean adaptive;
    private int mode;
    private int range;
    private int percent;
    private int gradientBand;
    private int[][] palettes;
    private final BatteryGradients[] batteryGradients = new BatteryGradients[2];
    private BatteryColors original;
    private EditText lowLimit;
    private EditText mediumLimit;
    private PaletteColorEditor colorEditor;
    private LinearLayout colorTargets;
    private GradientDirectionRow directionRow;
    private LinearLayout thresholdControls;
    private LinearLayout batteryBandsRow;
    private Switch statusIcons;
    private SettingsPreviewClock preview;
    private SettingsPreviewClock iconsPreview;
    private LinearLayout previewSurface;
    private TextView darkTab;
    private TextView lightTab;
    private OutlineControls outlineControls;
    private PaletteBankControls paletteBank;
    private LinearLayout savedPresets;
    private TextView savePreset;


    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        batteryPage = getIntent().getBooleanExtra(EXTRA_BATTERY, false);
        boolean systemNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        lightPreview = state == null ? !systemNight : state.getBoolean("light");
        night = !lightPreview;
        if (!batteryPage) {
            iconSettings = PaletteBankSettings.open(this, PaletteBank.Target.ICONS);
            iconSeed = iconSettings.current().initializeIconColors(getContentResolver());
            if ("0".equals(Settings.Secure.getString(getContentResolver(), ClockSecondsConfig.STATUS_ICON_GRADIENT_KEY))) {
                initializeIconColors();
            }
        }
        int title = batteryPage ? R.string.settings_battery_color : R.string.settings_notification_color;
        setTitle(title);
        if (state != null) range = state.getInt("range");
        if (batteryPage) {
            original = BatteryColors.decode(Settings.Secure.getString(
                    getContentResolver(), ClockSecondsConfig.BATTERY_COLORS_KEY));
            restoreDraft(state);
            gradientMode = usesBatteryGradient() ? mode : getPreferences(MODE_PRIVATE)
                    .getInt("battery_gradient", BatteryColors.SEGMENTED_GRADIENT);
        }
        gradientPage = state != null ? state.getBoolean("gradient_page")
                : batteryPage ? usesBatteryGradient() || mode == BatteryColors.NATIVE
                        && getPreferences(MODE_PRIVATE).getBoolean("battery_page_gradient", false)
                : ClockSecondsConfig.isGradientEnabled(getContentResolver());

        if (!batteryPage && state == null && !ClockSecondsConfig.isStatusIconGradientEnabled(getContentResolver())) {
            gradientPage = displayedIconBank().iconGradient();
        }

        LinearLayout root = column();
        root.setBackgroundColor(night ? 0xFF151021 : 0xFFF3F0FA);
        root.setFocusableInTouchMode(true);
        modeTabs = new ColorModeTabs(this, night, ColorSettingsStyle.accent(night), ColorSettingsStyle.muted(night),
                this::finish, this::selectMode);
        modeTabs.select(gradientPage);
        root.addView(modeTabs);

        scroll = new ScrollView(this);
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
        buildColorPalette(content, state);
        buildSavedPresets(content);
        onPaletteChanged();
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
        batteryGradients[0] = original.darkGradients();
        batteryGradients[1] = original.lightGradients();
        gradientBand = original.rangeAt(percent);
        if (state != null) {
            palettes[0] = state.getIntArray("dark");
            palettes[1] = state.getIntArray("light_colors");
            mode = state.getInt("mode");
            adaptive = state.getBoolean("adaptive");
            percent = state.getInt("percent");
            gradientBand = state.getInt("battery_gradient_band", original.rangeAt(percent));
            int[] darkStops = state.getIntArray("battery_dark_gradient");
            int[] lightStops = state.getIntArray("battery_light_gradient");
            if (darkStops != null) batteryGradients[0] = BatteryGradients.fromArray(darkStops);
            if (lightStops != null) batteryGradients[1] = BatteryGradients.fromArray(lightStops);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("light", lightPreview);
        state.putBoolean("gradient_page", gradientPage);
        state.putInt("range", range);
        paletteBank.saveState(state);
        outlineControls.saveState(state);
        if (batteryPage) {
            state.putIntArray("dark", palettes[0]);
            state.putIntArray("light_colors", palettes[1]);
            state.putInt("mode", mode);
            state.putBoolean("adaptive", adaptive);
            state.putInt("percent", percent);
            state.putInt("battery_gradient_band", gradientBand);
            if (batteryGradients[0] != null) state.putIntArray("battery_dark_gradient", batteryGradients[0].toArray());
            if (batteryGradients[1] != null) state.putIntArray("battery_light_gradient", batteryGradients[1].toArray());
            state.putString("low", lowLimit.getText().toString());
            state.putString("medium", mediumLimit.getText().toString());
        }
    }

    @Override
    protected void onPause() {
        if (paletteBank != null) {
            colorEditor.finishEditing();
            paletteBank.flush();
            if (batteryPage) flushBattery();
        }
        super.onPause();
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

    private void selectMode(boolean gradient) {
        if (gradientPage == gradient) return;
        colorEditor.finishEditing();
        paletteBank.flush();
        gradientPage = gradient;
        range = 0;
        modeTabs.select(gradient);
        if (batteryPage) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("battery_page_gradient", gradient).apply();
            if (mode != BatteryColors.NATIVE) mode = gradient ? gradientMode : BatteryColors.THRESHOLDS;
            flushBattery();
        } else if (!statusIcons.isChecked()) {
            PaletteBank bank = displayedIconBank();
            iconSettings.update(bank.withIconColors(bank.iconPrimary(false), bank.iconPrimary(true), gradient), true);
        }
        onPaletteChanged();
        scroll.smoothScrollTo(0, 0);
    }

    private boolean usesBatteryGradient() {
        return mode == BatteryColors.GRADIENT || mode == BatteryColors.SEGMENTED_GRADIENT;
    }

    private void addBackgroundTabs(LinearLayout card) {
        LinearLayout track = ColorSettingsStyle.segmentTrack(this, night);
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
        recreate();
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
        if (batteryPage) {
            batteryColor = new Switch(this);
            styleSwitch(batteryColor);
            batteryColor.setMinHeight(dp(44));
            batteryColor.setOnClickListener(v -> {
                colorEditor.finishEditing();
                mode = batteryColor.isChecked() ? (gradientPage ? gradientMode : BatteryColors.THRESHOLDS)
                        : BatteryColors.NATIVE;
                flushBattery();
                onPaletteChanged();
            });
            card.addView(batteryColor);

            batteryFollow = new Switch(this);
            batteryFollow.setText(R.string.settings_battery_color_gradient);
            styleSwitch(batteryFollow);
            batteryFollow.setMinHeight(dp(44));
            batteryFollow.setOnClickListener(v -> {
                colorEditor.finishEditing();
                gradientMode = batteryFollow.isChecked() ? BatteryColors.GRADIENT : BatteryColors.SEGMENTED_GRADIENT;
                mode = gradientMode;
                getPreferences(MODE_PRIVATE).edit().putInt("battery_gradient", gradientMode).apply();
                flushBattery();
                onPaletteChanged();
            });
            card.addView(batteryFollow);

            batteryAdaptive = new Switch(this);
            batteryAdaptive.setText(R.string.settings_battery_adaptive);
            styleSwitch(batteryAdaptive);
            batteryAdaptive.setMinHeight(dp(44));
            batteryAdaptive.setOnClickListener(v -> {
                colorEditor.finishEditing();
                adaptive = batteryAdaptive.isChecked();
                flushBattery();
                onPaletteChanged();
            });
            card.addView(batteryAdaptive);
        } else {
            statusIcons = addSwitch(card, R.string.settings_notification_icons,
                    ClockSecondsConfig.isStatusIconGradientEnabled(getContentResolver()),
                    ClockSecondsConfig.STATUS_ICON_GRADIENT_KEY, ClockSecondsConfig.ACTION_SET_STATUS_ICON_GRADIENT);
        }
        addBackgroundTabs(card);

        previewSurface = column();
        previewSurface.setPadding(dp(14), dp(10), dp(14), dp(10));
        card.addView(previewSurface);
        if (!batteryPage) {
            iconsPreview = previewText(19);
            iconsPreview.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            iconsPreview.setContentDescription(getString(R.string.settings_notification_icons));
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(-2, dp(30));
            iconParams.gravity = Gravity.END;
            previewSurface.addView(iconsPreview, iconParams);
        }
        preview = previewText(batteryPage ? 44 : 38);
        previewSurface.addView(preview, new LinearLayout.LayoutParams(-1, dp(74)));
        if (batteryPage) {
            SeekBar simulate = new SeekBar(this);
            batterySlider = simulate;
            simulate.setProgressTintList(ColorStateList.valueOf(ColorSettingsStyle.accent(night)));
            simulate.setThumbTintList(ColorStateList.valueOf(ColorSettingsStyle.accent(night)));
            simulate.setMax(100);
            simulate.setProgress(percent);
            simulate.setContentDescription(getString(R.string.settings_battery_preview_level));
            simulate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                    percent = value;
                    if (fromUser) syncBatteryBand();
                    renderBatteryPreview();
                }
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {}
            });
            card.addView(simulate);
        }
    }

    private int[] editPalette() {
        return palettes[adaptive && lightPreview ? 1 : 0];
    }

    private void buildColorPalette(LinearLayout content, Bundle state) {
        LinearLayout card = card(content);
        savePreset = ColorPresetViews.pill(this, night, "+ " + getString(R.string.settings_preset_save),
                v -> saveCurrentPreset());
        card.addView(ColorPresetViews.heading(this, night, R.string.settings_palette_title, savePreset));
        paletteBank = new PaletteBankControls(this, card, night, lightPreview,
                batteryPage ? PaletteBank.Target.BATTERY : PaletteBank.Target.ICONS, false, state,
                () -> colorEditor.finishEditing(), this::onPaletteChanged);

        if (batteryPage) buildBatteryThresholds(card, state);

        colorTargets = column();
        card.addView(colorTargets);
        if (batteryPage) buildBatteryBands(colorTargets);
        sharedLabel = label(getString(R.string.settings_notification_shared_palette_desc), 13);
        sharedLabel.setTextColor(ColorSettingsStyle.muted(night));
        sharedLabel.setPadding(0, dp(10), 0, 0);
        colorTargets.addView(sharedLabel);
        singleSwatchRow = new LinearLayout(this);
        colorTargets.addView(singleSwatchRow);
        for (int i = 0; i < swatches.length; i++) {
            int index = i;
            TextView swatch = label("", 13);
            swatch.setGravity(Gravity.CENTER);
            swatch.setFocusable(true);
            swatch.setOnClickListener(v -> selectSwatch(index));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(44), 1);
            params.topMargin = dp(12);
            if (i > 0) params.setMarginStart(dp(5));
            singleSwatchRow.addView(swatch, params);
            swatches[i] = swatch;
        }

        gradientSwatchRow = new LinearLayout(this);
        gradientSwatchRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams gradientParams = new LinearLayout.LayoutParams(-1, -2);
        gradientParams.topMargin = dp(14);
        colorTargets.addView(gradientSwatchRow, gradientParams);
        for (int i = 0; i < stops.length; i++) {
            int index = i;
            GradientStopSwatch stop = new GradientStopSwatch(this);
            stop.setOnClickListener(v -> selectSwatch(index));
            gradientSwatchRow.addView(stop, new LinearLayout.LayoutParams(dp(44), dp(44)));
            stops[i] = stop;
        }

        colorEditor = new PaletteColorEditor(this, night, this::pickColor);
        colorTargets.addView(colorEditor);
        directionRow = new GradientDirectionRow(this, night, direction -> {
            if (isPaletteReadOnly()) return;
            colorEditor.finishEditing();
            applyPaletteDirection(direction);
        });
        card.addView(directionRow);
        paletteBank.addActions(card);
    }

    private void applyPaletteDirection(int direction) {
        if (!batteryPage && !paletteBank.editingSlot()) initializeIconColors();
        paletteBank.setDirection(direction);
    }

    private void buildBatteryThresholds(LinearLayout card, Bundle state) {
        thresholdControls = column();
        thresholdControls.setPadding(0, dp(12), 0, 0);
        card.addView(thresholdControls);
        lowLimit = limitField(thresholdControls, R.string.settings_battery_color_low_limit,
                state == null ? Integer.toString(original.lowThrough()) : state.getString("low"));
        mediumLimit = limitField(thresholdControls, R.string.settings_battery_color_medium_limit,
                state == null ? Integer.toString(original.mediumThrough()) : state.getString("medium"));
        watch(lowLimit, value -> thresholdChanged());
        watch(mediumLimit, value -> thresholdChanged());
    }

    private void thresholdChanged() {
        mediumLimit.setError(validBatteryDraft() == null
                ? getString(R.string.settings_battery_color_invalid_limits) : null);
        scheduleBattery();
        syncBatteryBand();
        renderBatteryPreview();
    }

    private void syncBatteryBand() {
        if (!usesRangeGradients()) return;
        int band = batteryDraft().rangeAt(percent);
        if (band == gradientBand) return;
        colorEditor.finishEditing();
        gradientBand = band;
        refreshColorEditor();
    }

    private boolean usesRangeGradients() {
        return batteryPage && gradientPage
                && (mode == BatteryColors.SEGMENTED_GRADIENT || paletteBank.editingSlot());
    }

    private void buildBatteryBands(LinearLayout parent) {
        batteryBandsRow = ColorSettingsStyle.segmentTrack(this, night);
        for (int i = 0; i < batteryBands.length; i++) {
            int band = i;
            TextView chip = label(getString(BATTERY_RANGES[i]), 13);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> selectBatteryBand(band));
            batteryBandsRow.addView(chip, new LinearLayout.LayoutParams(0, dp(42), 1));
            batteryBands[i] = chip;
        }
        parent.addView(batteryBandsRow);
    }

    private void selectBatteryBand(int band) {
        if (gradientBand == band) return;
        colorEditor.finishEditing();
        gradientBand = band;
        BatteryColors colors = batteryDraft();
        int minimum = band == 0 ? 0 : band == 1 ? colors.lowThrough() + 1 : colors.mediumThrough() + 1;
        int maximum = band == 0 ? colors.lowThrough() : band == 1 ? colors.mediumThrough() : 100;
        if (percent < minimum || percent > maximum) batterySlider.setProgress((minimum + maximum) / 2);
        refreshColorEditor();
        renderBatteryPreview();
    }

    private boolean followsClock() {
        return batteryPage ? mode == BatteryColors.GRADIENT : statusIcons.isChecked();
    }

    private boolean isPaletteReadOnly() {
        return followsClock() || batteryPage && mode == BatteryColors.NATIVE;
    }

    private PaletteBank displayedIconBank() {
        PaletteBank current = iconSettings.current();
        if (current.iconPrimary(false) != null) return current;
        // Previewing a fresh installation is read-only until a color setting is changed.
        return current.withIconColors(iconSeed.iconPrimary(false), iconSeed.iconPrimary(true), iconSeed.iconGradient())
                .withPrimaryDirection(false, current.primaryDirection(false, iconSeed.primaryDirection(false, 0)))
                .withPrimaryDirection(true, current.primaryDirection(true, iconSeed.primaryDirection(true, 0)));
    }

    private void initializeIconColors() {
        iconSettings.update(displayedIconBank(), true);
    }

    private void updateIconPrimary(PaletteBank.Palette edited) {
        PaletteBank bank = displayedIconBank();
        iconSettings.update(bank.withIconColors(lightPreview ? bank.iconPrimary(false) : edited,
                lightPreview ? edited : bank.iconPrimary(true), gradientPage), false);
    }

    private void refreshGradientDirection() {
        boolean show = gradientPage && (!batteryPage || usesBatteryGradient());
        directionRow.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) return;
        int direction = followsClock()
                ? iconGradientDirection(!batteryPage || ClockSecondsConfig.isGradientEnabled(getContentResolver()))
                : editorDirection();
        directionRow.select(direction, 0, ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL);
    }

    private int editorDirection() {
        if (!batteryPage && !paletteBank.editingSlot() && !followsClock()) {
            return displayedIconBank().primaryDirection(lightPreview, ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL);
        }
        return paletteBank.direction(ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL);
    }

    private void onPaletteChanged() {
        paletteBank.setGradientPage(gradientPage);
        paletteBank.setEditable(!isPaletteReadOnly());
        if (!batteryPage && !followsClock() && iconSettings.current().hasAutoContrast()
                && iconSettings.current().iconPrimary(false) == null) initializeIconColors();
        if (batteryPage) refreshBattery();
        else {
            refreshColorEditor();
            refreshNotification();
        }
        refreshSavedPresets();
    }

    private void refreshBattery() {
        batteryColor.setText(gradientPage ? R.string.settings_battery_segmented_gradient
                : R.string.settings_battery_color_thresholds);
        batteryColor.setChecked(mode != BatteryColors.NATIVE);
        batteryFollow.setVisibility(gradientPage && usesBatteryGradient() ? View.VISIBLE : View.GONE);
        batteryFollow.setChecked(mode == BatteryColors.GRADIENT);
        batteryAdaptive.setChecked(adaptive);
        batteryAdaptive.setVisibility(mode == BatteryColors.THRESHOLDS || mode == BatteryColors.SEGMENTED_GRADIENT
                ? View.VISIBLE : View.GONE);
        thresholdControls.setVisibility(mode == BatteryColors.THRESHOLDS || usesRangeGradients()
                || paletteBank.editingSlot() ? View.VISIBLE : View.GONE);
        if (usesRangeGradients()) gradientBand = batteryDraft().rangeAt(percent);
        refreshColorEditor();
        renderBatteryPreview();
    }

    private int[] editorColors() {
        PaletteBank.Palette alternate = paletteBank.preview();
        if (alternate != null) {
            if (!gradientPage) return alternate.toArray();
            return batteryPage ? alternate.batteryGradients().stops(gradientBand)
                    : new int[]{alternate.gradientEdge(false), alternate.gradientEdge(true)};
        }
        if (usesRangeGradients()) return batteryDraft().gradients(adaptive && lightPreview).stops(gradientBand);
        if (!batteryPage && !followsClock()) {
            PaletteBank.Palette primary = displayedIconBank().iconPrimary(lightPreview);
            return gradientPage ? primary.gradientColors() : primary.toArray();
        }
        if (followsClock()) {
            int[] digits = effectiveDigits();
            boolean gradient = !batteryPage || ClockSecondsConfig.isGradientEnabled(getContentResolver());
            int[] colors = gradientPage ? (gradient ? rawGradientColors(digits)
                    : new int[]{digits[digits.length - 1], digits[0]}) : digits;
            int systemColor = lightPreview ? 0xFF1D142B : 0xFFF6F0FF;
            for (int i = 0; i < colors.length; i++) {
                colors[i] = colors[i] == ClockSecondsConfig.DIGIT_COLOR_FOLLOW ? systemColor
                        : ClockSecondsConfig.decodeGradientColor(colors[i]);
            }
            return colors;
        }
        return batteryPage && mode == BatteryColors.THRESHOLDS ? editPalette() : null;
    }

    private void refreshColorEditor() {
        boolean editable = !isPaletteReadOnly();
        int[] colors = editorColors();
        if (batteryPage) {
            batteryBandsRow.setVisibility(usesRangeGradients() ? View.VISIBLE : View.GONE);
            for (int i = 0; i < batteryBands.length; i++) {
                ColorSettingsStyle.segment(batteryBands[i], night, i == gradientBand);
            }
        }
        colorTargets.setVisibility(colors == null ? View.GONE : View.VISIBLE);
        sharedLabel.setVisibility(followsClock() ? View.VISIBLE : View.GONE);
        sharedLabel.setText(R.string.settings_notification_follow_preview);
        refreshGradientDirection();
        directionRow.setChoicesEnabled(editable);
        directionRow.setAlpha(editable ? 1f : 0.45f);
        colorEditor.setInputEnabled(editable);
        colorEditor.setAlpha(editable ? 1f : 0.45f);
        singleSwatchRow.setAlpha(editable ? 1f : 0.45f);
        gradientSwatchRow.setAlpha(editable ? 1f : 0.45f);
        for (TextView swatch : swatches) {
            swatch.setEnabled(editable);
            swatch.setFocusable(editable);
        }
        for (GradientStopSwatch stop : stops) {
            stop.setEnabled(editable);
            stop.setFocusable(editable);
        }
        if (colors == null) return;
        range = Math.min(range, colors.length - 1);
        colorEditor.setColor(colors[range]);
        updateSwatches(colors);
    }

    private void pickColor(int color) {
        if (isPaletteReadOnly()) return;
        if (gradientPage && (paletteBank.editingSlot() || usesRangeGradients())) {
            int[] pair = editorColors();
            pair[range] = color;
            applyGradientPair(pair, PaletteBank.INHERIT_DIRECTION);
        } else if (paletteBank.editingSlot()) {
            paletteBank.editColor(range, color);
        } else if (!batteryPage) {
            PaletteBank.Palette primary = displayedIconBank().iconPrimary(lightPreview);
            int[] colors = editorColors();
            colors[range] = color;
            updateIconPrimary(gradientPage ? primary.withGradient(colors) : primary.withColors(colors));
        } else if (batteryPage) {
            editPalette()[range] = color;
            scheduleBattery();
        }
        int[] colors = editorColors();
        if (colors != null) updateSwatches(colors);
        if (batteryPage) renderBatteryPreview();
        else refreshNotification();
    }

    private void applyGradientPair(int[] pair, int direction) {
        PaletteBank.Palette backup = paletteBank.preview();
        if (backup != null) {
            int[] stops = batteryPage
                    ? backup.batteryGradients().withStops(gradientBand, pair[0], pair[1]).toArray() : pair;
            PaletteBank.Palette updated = backup.withGradient(stops);
            paletteBank.setBackupColors(direction >= 0 ? updated.withDirection(direction) : updated);
        } else {
            int side = adaptive && lightPreview ? 1 : 0;
            BatteryColors current = batteryDraft();
            batteryGradients[1 - side] = current.gradients(side == 0);
            batteryGradients[side] = current.gradients(side == 1).withStops(gradientBand, pair[0], pair[1]);
            if (direction >= 0) applyPaletteDirection(direction);
            scheduleBattery();
        }
    }

    private void selectSwatch(int index) {
        if (isPaletteReadOnly() || range == index) return;
        colorEditor.finishEditing();
        range = index;
        refreshColorEditor();
    }

    private void updateSwatches(int[] colors) {
        singleSwatchRow.setVisibility(gradientPage ? View.GONE : View.VISIBLE);
        gradientSwatchRow.setVisibility(gradientPage ? View.VISIBLE : View.GONE);
        if (gradientPage) {
            int margin = dp(colors.length == 2 ? 22 : 12);
            for (int i = 0; i < stops.length; i++) {
                GradientStopSwatch stop = stops[i];
                stop.setVisibility(i < colors.length ? View.VISIBLE : View.GONE);
                if (i >= colors.length) continue;
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) stop.getLayoutParams();
                if (params.leftMargin != margin) {
                    params.setMargins(margin, 0, margin, 0);
                    stop.setLayoutParams(params);
                }
                int color = ClockSecondsConfig.decodeGradientColor(colors[i]);
                String name = i == 0 ? getString(R.string.settings_gradient_start)
                        : i == colors.length - 1 ? getString(R.string.settings_gradient_end)
                        : getString(R.string.settings_palette_color_number, i + 1);
                stop.setContentDescription(name + " " + PaletteColorEditor.hexRgb(color));
                stop.showColor(color, !isPaletteReadOnly() && range == i);
            }
            return;
        }

        boolean sharesClock = followsClock();
        String[] digitLabels = getString(R.string.settings_digit_slots).split(",");
        for (int i = 0; i < swatches.length; i++) {
            TextView swatch = swatches[i];
            swatch.setVisibility(i < colors.length ? View.VISIBLE : View.GONE);
            if (i >= colors.length) continue;
            String name = sharesClock && i < digitLabels.length ? digitLabels[i]
                    : batteryPage ? getString(colorLabels[i])
                    : getString(R.string.settings_palette_color_number, i + 1);
            swatch.setText(sharesClock ? name : batteryPage ? getString(BATTERY_RANGES[i]) : Integer.toString(i + 1));
            swatch.setContentDescription(name + " " + PaletteColorEditor.hexRgb(colors[i]));
            ColorSettingsStyle.segment(swatch, night, range == i);
        }
    }

    private void buildSavedPresets(LinearLayout content) {
        LinearLayout card = card(content);
        TextView more = ColorPresetViews.pill(this, night, "› " + getString(R.string.settings_preset_more),
                v -> openSavedPresets());
        card.addView(ColorPresetViews.heading(this, night, R.string.settings_preset_title, more));
        savedPresets = column();
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(10);
        card.addView(savedPresets, params);
        AdvancedSettingsActivity.seedDefaultPresetsIfNeeded(this);
    }

    private boolean canApplyPreset() {
        return !isPaletteReadOnly() && editorColors() != null;
    }

    private void refreshSavedPresets() {
        boolean editable = canApplyPreset();
        savePreset.setEnabled(editable);
        savePreset.setAlpha(editable ? 1f : 0.45f);
        ColorPresetViews.fillRows(savedPresets, night, gradientPage,
                editable ? this::applyPresetForBackground : null,
                isPaletteReadOnly() ? null : (light, index) ->
                        AdvancedSettingsActivity.showPresetActions(this, light, index, this::refreshSavedPresets));
    }

    private void applyPresetForBackground(AdvancedSettingsActivity.Preset preset, boolean light) {
        if (light != lightPreview) {
            Toast.makeText(this, R.string.settings_preset_incompatible, Toast.LENGTH_SHORT).show();
            return;
        }
        applySavedPreset(preset);
    }

    private void openSavedPresets() {
        colorEditor.finishEditing();
        boolean browseOnly = !canApplyPreset();
        Intent library = AdvancedSettingsActivity.presetPicker(this, gradientPage, lightPreview, browseOnly);
        startActivityForResult(library, PICK_SHARED_PRESET);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_SHARED_PRESET || resultCode != RESULT_OK) return;
        AdvancedSettingsActivity.Preset preset = AdvancedSettingsActivity.selectedPreset(data);
        if (preset != null && (preset.grad != null) == gradientPage) applySavedPreset(preset);
    }

    private void saveCurrentPreset() {
        if (isPaletteReadOnly()) return;
        colorEditor.finishEditing();
        int[] colors = editorColors();
        if (colors == null) return;
        int[] gradient = null;
        int direction = PaletteBank.INHERIT_DIRECTION;
        if (gradientPage) {
            gradient = colors.clone();
            for (int i = 0; i < gradient.length; i++) {
                gradient[i] = ClockSecondsConfig.encodeGradientColor(gradient[i]);
            }
            direction = editorDirection();
            colors = remapPresetColors(colors, swatches.length, false);
        } else {
            colors = remapPresetColors(colors, swatches.length, false);
        }
        int result = AdvancedSettingsActivity.addSharedPreset(this, lightPreview, colors, gradient, direction);
        if (result == R.string.settings_preset_saved) refreshSavedPresets();
        Toast.makeText(this, result, Toast.LENGTH_SHORT).show();
    }

    private void applySavedPreset(AdvancedSettingsActivity.Preset preset) {
        if (isPaletteReadOnly()) return;
        int[] target = editorColors();
        if (target == null) return;
        colorEditor.finishEditing();
        if (!batteryPage && !paletteBank.editingSlot()) {
            PaletteBank.Palette primary = displayedIconBank().iconPrimary(lightPreview);
            int[] colors = remapPresetColors(preset.previewColors(), target.length, gradientPage);
            updateIconPrimary(gradientPage ? primary.withGradient(colors) : primary.withColors(colors));
            if (gradientPage && preset.dir >= 0) applyPaletteDirection(preset.dir);
            iconSettings.flush();
        } else if (gradientPage) {
            int[] pair = remapPresetColors(preset.previewColors(), 2, true);
            applyGradientPair(pair, preset.dir);
            paletteBank.flush();
            if (batteryPage) flushBattery();
        } else if (paletteBank.editingSlot()) {
            int[] colors = remapPresetColors(preset.previewColors(), target.length, gradientPage);
            PaletteBank.Palette updated = paletteBank.preview().withColors(colors);
            paletteBank.setBackupColors(updated);
            paletteBank.flush();
        } else {
            palettes[adaptive && lightPreview ? 1 : 0] = remapPresetColors(preset.previewColors(), target.length, false);
            flushBattery();
        }
        onPaletteChanged();
    }

    static int[] remapPresetColors(int[] source, int count, boolean interpolate) {
        int[] colors = new int[count];
        for (int i = 0; i < count; i++) {
            float position = (float) i * (source.length - 1) / (count - 1);
            if (interpolate) {
                int left = Math.min((int) position, source.length - 2);
                colors[i] = AdvancedSettingsActivity.lerpPreviewColor(source[left], source[left + 1], position - left);
            } else {
                colors[i] = source[Math.round(position)];
            }
        }
        return colors;
    }

    private BatteryColors draft(int low, int medium) {
        int[] dark = palettes[0];
        int[] light = palettes[1];
        return new BatteryColors(mode, low, medium, dark[0], dark[1], dark[2], adaptive,
                light[0], light[1], light[2], batteryGradients[0], batteryGradients[1]);
    }

    private void renderBatteryPreview() {
        int systemText = setPreviewBackground();
        int color = systemText;
        preview.clearGradient();
        PaletteBank.Palette bank = paletteBank == null ? null : paletteBank.preview();
        if (usesRangeGradients() && lowLimit != null && mediumLimit != null) {
            BatteryColors colors = batteryDraft();
            BatteryGradients gradients = bank != null ? bank.batteryGradients()
                    : colors.gradients(adaptive && lightPreview);
            preview.setGradientDirection(paletteBank.direction(ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL));
            preview.setGradientColors(gradients.stops(colors.rangeAt(percent)));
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
            preview.setGradientDirection(iconGradientDirection(gradient));
            preview.setGradientColors(stops);
        }
        preview.setTextColor(color);
        preview.setText(percent + "%");
    }

    private BatteryColors validBatteryDraft() {
        try {
            return draft(Integer.parseInt(lowLimit.getText().toString()),
                    Integer.parseInt(mediumLimit.getText().toString()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private BatteryColors batteryDraft() {
        BatteryColors current = validBatteryDraft();
        return current == null ? draft(original.lowThrough(), original.mediumThrough()) : current;
    }

    private void scheduleBattery() {
        handler.removeCallbacks(writeBattery);
        handler.postDelayed(writeBattery, 300);
    }

    private void flushBattery() {
        handler.removeCallbacks(writeBattery);
        BatteryColors selected = batteryDraft();
        if (batteryWriting || selected.equals(original)) return;
        batteryWriting = true;
        String value = selected.encode();
        SecureSettingWriter.write(getApplicationContext(), ClockSecondsConfig.BATTERY_COLORS_KEY, value,
                new Intent(ClockSecondsConfig.ACTION_SET_BATTERY_COLORS)
                        .putExtra(ClockSecondsConfig.EXTRA_COLORS, value), ok -> {
                    batteryWriting = false;
                    if (ok) original = selected;
                    else Toast.makeText(getApplicationContext(), R.string.settings_write_failed, Toast.LENGTH_LONG).show();
                    if (!batteryDraft().equals(selected) && !handler.hasCallbacks(writeBattery)) flushBattery();
                });
    }

    private Switch addSwitch(LinearLayout parent, int title, boolean checked, String key, String action) {
        Switch control = new Switch(this);
        control.setText(title);
        styleSwitch(control);
        control.setChecked(checked);
        control.setMinHeight(dp(48));
        control.setOnClickListener(v -> {
            boolean enabled = control.isChecked();
            control.setChecked(!enabled);
            colorEditor.finishEditing();
            control.setChecked(enabled);
            if (!enabled) {
                if (iconSettings.current().iconPrimary(false) == null) {
                    iconSeed = iconSettings.current().initializeIconColors(getContentResolver());
                }
                initializeIconColors();
            }
            selectIconSource(enabled);
            control.setEnabled(false);
            SecureSettingWriter.write(this, key, enabled ? "1" : "0", new Intent(action)
                    .putExtra(ClockSecondsConfig.EXTRA_ENABLED, enabled ? 1 : 0), ok -> {
                        if (!ok) {
                            control.setChecked(!enabled);
                            writeFailed();
                            if (enabled) initializeIconColors();
                            selectIconSource(!enabled);
                        }
                        control.setEnabled(true);
                    });
        });
        parent.addView(control, new LinearLayout.LayoutParams(-1, -2));
        return control;
    }

    private void selectIconSource(boolean follow) {
        gradientPage = follow ? ClockSecondsConfig.isGradientEnabled(getContentResolver())
                : iconSettings.current().iconGradient();
        range = 0;
        paletteBank.showPrimary();
        modeTabs.select(gradientPage);
        onPaletteChanged();
    }

    private void refreshNotification() {
        int systemText = setPreviewBackground();
        int[] digits = effectiveDigits();
        int[] stops = gradientColors(digits, systemText);
        int direction = iconGradientDirection(true);
        preview.setTextColor(systemText);
        preview.clearGradient();
        iconsPreview.setTextColor(systemText);
        iconsPreview.clearGradient();
        boolean gradient = gradientPage;
        boolean syncClock = ClockSecondsConfig.isQsClockEnabled(getContentResolver());
        boolean customizeClock = syncClock && ClockSecondsConfig.isHourColorEnabled(getContentResolver());
        int effectiveSeconds = ClockSecondsConfig.getEffectiveSeconds(getContentResolver());
        boolean seconds = syncClock && (effectiveSeconds >= 0 ? effectiveSeconds == 1
                : ClockSecondsConfig.isEnabled(getContentResolver()));
        String example = seconds ? "18:42:07" : "18:42";
        if (customizeClock && ClockSecondsConfig.isGradientEnabled(getContentResolver())) {
            preview.setGradientDirection(direction);
            preview.setGradientColors(stops);
            preview.setText(example);
        } else if (customizeClock) {
            SpannableString text = new SpannableString(example);
            boolean adaptiveClock = ClockSecondsConfig.isAdaptiveColorEnabled(getContentResolver());
            for (int i = 0; i < text.length(); i++) {
                int slot = ClockSecondsConfig.slotOfChar(text, i);
                if (slot >= 0 && digits[slot] != ClockSecondsConfig.DIGIT_COLOR_FOLLOW) {
                    int fill = ClockSecondsConfig.renderDigitColor(digits[slot], systemText, adaptiveClock);
                    text.setSpan(new ForegroundColorSpan(fill), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            preview.setText(text);
        } else {
            preview.setText(example);
        }
        if (!statusIcons.isChecked()) {
            PaletteBank.Palette icons = paletteBank.preview();
            if (icons == null) icons = displayedIconBank().iconPrimary(lightPreview);
            if (gradient) {
                iconsPreview.setGradientDirection(editorDirection());
                iconsPreview.setGradientColors(new int[]{icons.gradientEdge(false), icons.gradientEdge(true)});
            } else {
                iconsPreview.setGradientDirection(ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL);
                iconsPreview.setGradientColors(icons.toArray());
            }
        } else {
            iconsPreview.setGradientDirection(iconGradientDirection(gradient));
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
        boolean light = useLightClockPalette();
        if (light) {
            for (int i = 0; i < digits.length; i++) digits[i] = ClockSecondsConfig.resolvePaletteColor(
                    digits[i], ClockSecondsConfig.getDigitLightColor(resolver, i), true);
        }
        return digits;
    }

    private int[] rawGradientColors(int[] digits) {
        ContentResolver resolver = getContentResolver();
        boolean light = useLightClockPalette();
        int last = ClockSecondsConfig.GRADIENT_STOP_COUNT - 1;
        Integer lightStart = light ? ClockSecondsConfig.getGradientStopLightColor(resolver, 0) : null;
        Integer lightEnd = light ? ClockSecondsConfig.getGradientStopLightColor(resolver, last) : null;
        int start = lightStart == null ? ClockSecondsConfig.getGradientStopColor(resolver, 0) : lightStart;
        int end = lightEnd == null ? ClockSecondsConfig.getGradientStopColor(resolver, last) : lightEnd;
        return new int[]{
                start == ClockSecondsConfig.GRADIENT_COLOR_AUTO ? digits[0] : start,
                end == ClockSecondsConfig.GRADIENT_COLOR_AUTO ? digits[digits.length - 1] : end
        };
    }

    private int[] gradientColors(int[] digits, int systemText) {
        int[] stops = rawGradientColors(digits);
        for (int i = 0; i < stops.length; i++) {
            stops[i] = ClockSecondsConfig.renderDigitColor(stops[i], systemText, true);
        }
        return stops;
    }

    private int[] iconGradientColors(int[] digits, int systemText, boolean gradient) {
        if (gradient) return gradientColors(digits, systemText);
        return new int[]{
                ClockSecondsConfig.renderDigitColor(digits[digits.length - 1], systemText, true),
                ClockSecondsConfig.renderDigitColor(digits[0], systemText, true)
        };
    }

    private int iconGradientDirection(boolean gradient) {
        if (!gradient) return ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL;
        int fallback = ClockSecondsConfig.getGradientDirection(getContentResolver());
        return PaletteBankSettings.open(this, PaletteBank.Target.CLOCK).current().primaryDirection(lightPreview, fallback);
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

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = ColorSettingsStyle.card(this, night);
        parent.addView(card);
        return card;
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
