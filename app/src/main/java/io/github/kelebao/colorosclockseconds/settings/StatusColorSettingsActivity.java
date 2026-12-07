package io.github.kelebao.colorosclockseconds.settings;

import android.app.Activity;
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
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

import io.github.kelebao.colorosclockseconds.BatteryColors;
import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;
import io.github.kelebao.colorosclockseconds.HsvPickerView;
import io.github.kelebao.colorosclockseconds.R;

/** Full-screen battery and notification appearance settings. */
public final class StatusColorSettingsActivity extends Activity {
    static final String EXTRA_BATTERY = "battery";

    private final int[] colorLabels = {R.string.settings_battery_color_low,
            R.string.settings_battery_color_medium, R.string.settings_battery_color_high};
    private final Button[] swatches = new Button[3];
    private boolean batteryPage;
    private boolean night;
    private boolean lightPreview;
    private boolean renderingEditor;
    private boolean adaptive;
    private int mode;
    private int range;
    private int percent;
    private int[][] palettes;
    private BatteryColors original;
    private EditText lowLimit;
    private EditText mediumLimit;
    private EditText hex;
    private LinearLayout thresholdControls;
    private Switch shadeClock;
    private Switch statusIcons;
    private SettingsPreviewClock preview;
    private SettingsPreviewClock iconsPreview;
    private LinearLayout previewSurface;
    private HsvPickerView colorPlane;
    private HsvPickerView hue;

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
        if (batteryPage) {
            original = BatteryColors.decode(Settings.Secure.getString(
                    getContentResolver(), ClockSecondsConfig.BATTERY_COLORS_KEY));
            restoreDraft(state);
        }

        LinearLayout root = column();
        root.setBackgroundColor(night ? 0xFF151021 : 0xFFF3F0FA);
        root.setFocusableInTouchMode(true);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Button back = button("‹");
        back.setContentDescription(getString(R.string.settings_task_back));
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(58), dp(54)));
        TextView heading = label(getString(title), 22);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        bar.addView(heading);
        root.addView(bar);

        RadioGroup backgrounds = new RadioGroup(this);
        backgrounds.setOrientation(RadioGroup.HORIZONTAL);
        backgrounds.setPadding(dp(16), 0, dp(16), 0);
        int darkId = addChoice(backgrounds, R.string.settings_tab_dark);
        int lightId = addChoice(backgrounds, R.string.settings_tab_light);
        backgrounds.check(lightPreview ? lightId : darkId);
        root.addView(backgrounds);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = column();
        content.setPadding(dp(16), dp(4), dp(16), dp(16));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        buildPreview(content);
        if (batteryPage) {
            buildBatteryControls(content, state);
            Button save = button(getString(R.string.settings_task_save));
            save.setOnClickListener(v -> saveBattery(save));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
            lp.setMargins(dp(16), 0, dp(16), dp(8));
            root.addView(save, lp);
            refreshBattery();
        } else {
            buildNotificationControls(content);
            refreshNotification();
        }
        backgrounds.setOnCheckedChangeListener((group, id) -> {
            lightPreview = id == lightId;
            if (batteryPage) refreshBattery();
            else refreshNotification();
        });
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
            range = state.getInt("range");
            percent = state.getInt("percent");
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("light", lightPreview);
        if (batteryPage) {
            state.putIntArray("dark", palettes[0]);
            state.putIntArray("light_colors", palettes[1]);
            state.putInt("mode", mode);
            state.putBoolean("adaptive", adaptive);
            state.putInt("range", range);
            state.putInt("percent", percent);
            state.putString("low", lowLimit.getText().toString());
            state.putString("medium", mediumLimit.getText().toString());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!batteryPage && preview != null) {
            refreshNotification();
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

    private void buildPreview(LinearLayout content) {
        LinearLayout card = card(content);
        addHeading(card, R.string.settings_color_preview);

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

        for (int i = 0; i < swatches.length; i++) {
            final int index = i;
            swatches[i] = button("");
            swatches[i].setOnClickListener(v -> {
                range = index;
                refreshBattery();
            });
            thresholdControls.addView(swatches[i], new LinearLayout.LayoutParams(-1, dp(48)));
        }
        colorPlane = new HsvPickerView(this, HsvPickerView.MODE_SV);
        hue = new HsvPickerView(this, HsvPickerView.MODE_HUE);
        View.OnTouchListener colorDrag = (view, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                view.getParent().requestDisallowInterceptTouchEvent(true);
            }
            return false;
        };
        colorPlane.setOnTouchListener(colorDrag);
        hue.setOnTouchListener(colorDrag);
        thresholdControls.addView(colorPlane, new LinearLayout.LayoutParams(-1, dp(160)));
        thresholdControls.addView(hue, new LinearLayout.LayoutParams(-1, dp(32)));
        hex = new EditText(this);
        hex.setSingleLine(true);
        hex.setHint("#RRGGBB");
        hex.setContentDescription(getString(R.string.settings_digit_hex));
        hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        thresholdControls.addView(hex);
        colorPlane.setOnColorChanged(this::pickBatteryColor);
        hue.setOnColorChanged(color -> {
            colorPlane.setHue(hue.getHue());
            pickBatteryColor(colorPlane.getColor());
        });
        watch(hex, value -> {
            if (!renderingEditor && value.matches("#?[0-9A-Fa-f]{6}")) {
                int color = Color.parseColor(value.startsWith("#") ? value : "#" + value);
                editPalette()[range] = color;
                colorPlane.setColor(color);
                hue.setColor(color);
                updateSwatches();
                renderBatteryPreview();
            }
        });

        modes.setOnCheckedChangeListener((group, id) -> {
            mode = id == thresholdId ? BatteryColors.THRESHOLDS
                    : id == gradientId ? BatteryColors.GRADIENT : BatteryColors.NATIVE;
            refreshBattery();
        });
    }

    private int[] editPalette() {
        return palettes[adaptive && lightPreview ? 1 : 0];
    }

    private void refreshBattery() {
        thresholdControls.setVisibility(mode == BatteryColors.THRESHOLDS ? View.VISIBLE : View.GONE);
        if (mode == BatteryColors.THRESHOLDS) {
            int color = editPalette()[range];
            colorPlane.setColor(color);
            hue.setColor(color);
            setHex(color);
            updateSwatches();
        }
        renderBatteryPreview();
    }

    private void pickBatteryColor(int color) {
        editPalette()[range] = color;
        setHex(color);
        updateSwatches();
        renderBatteryPreview();
    }

    private void setHex(int color) {
        renderingEditor = true;
        hex.setText(hex(color));
        renderingEditor = false;
    }

    private void updateSwatches() {
        int[] colors = editPalette();
        for (int i = 0; i < colors.length; i++) {
            Button swatch = swatches[i];
            int tint = colors[i];
            swatch.setText(getString(colorLabels[i]) + "  " + hex(tint));
            swatch.setSelected(range == i);
            swatch.setTypeface(Typeface.DEFAULT, range == i ? Typeface.BOLD : Typeface.NORMAL);
            swatch.setBackgroundTintList(ColorStateList.valueOf(tint));
            swatch.setTextColor(contrastText(tint));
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
        if (mode == BatteryColors.THRESHOLDS) {
            BatteryColors colors;
            try {
                colors = draft(Integer.parseInt(lowLimit.getText().toString()),
                        Integer.parseInt(mediumLimit.getText().toString()));
            } catch (IllegalArgumentException e) {
                colors = draft(original.lowThrough(), original.mediumThrough());
            }
            color = colors.colorAt(percent, lightPreview);
        } else if (mode == BatteryColors.GRADIENT) {
            boolean gradient = ClockSecondsConfig.isGradientEnabled(getContentResolver());
            int[] stops = iconGradientColors(effectiveDigits(), systemText, gradient);
            preview.setGradientDirection(iconGradientDirection(gradient));
            preview.setGradientColors(stops);
        }
        preview.setTextColor(color);
        preview.setText(percent + "%");
    }

    private void saveBattery(Button save) {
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
        if (mode == BatteryColors.THRESHOLDS && !hex.getText().toString().matches("#?[0-9A-Fa-f]{6}")) {
            hex.setError(getString(R.string.settings_battery_invalid_hex));
            return;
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

    private void buildNotificationControls(LinearLayout content) {
        LinearLayout controls = card(content);
        shadeClock = addSwitch(controls, R.string.settings_notification_clock,
                ClockSecondsConfig.isQsClockEnabled(getContentResolver()),
                ClockSecondsConfig.QS_CLOCK_ENABLED_KEY, ClockSecondsConfig.ACTION_SET_QS_CLOCK);
        statusIcons = addSwitch(controls, R.string.settings_notification_icons,
                ClockSecondsConfig.isStatusIconGradientEnabled(getContentResolver()),
                ClockSecondsConfig.STATUS_ICON_GRADIENT_KEY, ClockSecondsConfig.ACTION_SET_STATUS_ICON_GRADIENT);

        LinearLayout colors = card(content);
        addHeading(colors, R.string.settings_notification_shared_palette);
        colors.addView(label(getString(R.string.settings_notification_shared_palette_desc), 13));
        Button digits = button(getString(R.string.settings_advanced_mono_title));
        digits.setOnClickListener(v -> openClockPalette(AdvancedSettingsActivity.PAGE_MONO));
        colors.addView(digits);
        Button gradient = button(getString(R.string.settings_advanced_grad_title));
        gradient.setOnClickListener(v -> openClockPalette(AdvancedSettingsActivity.PAGE_GRAD));
        colors.addView(gradient);
    }

    private Switch addSwitch(LinearLayout parent, int title, boolean checked, String key, String action) {
        Switch control = new Switch(this);
        control.setText(title);
        control.setChecked(checked);
        control.setMinHeight(dp(58));
        control.setOnClickListener(v -> {
            boolean enabled = control.isChecked();
            refreshNotification();
            control.setEnabled(false);
            SecureSettingWriter.write(this, key, enabled ? "1" : "0", new Intent(action)
                    .putExtra(ClockSecondsConfig.EXTRA_ENABLED, enabled ? 1 : 0), ok -> {
                        if (!ok) {
                            control.setChecked(!enabled);
                            writeFailed();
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
        int[] stops = gradientColors(digits, systemText);
        int direction = ClockSecondsConfig.getGradientDirection(getContentResolver());
        preview.setTextColor(systemText);
        preview.clearGradient();
        iconsPreview.setTextColor(systemText);
        iconsPreview.clearGradient();
        boolean gradient = ClockSecondsConfig.isGradientEnabled(getContentResolver());
        boolean customizeClock = shadeClock.isChecked() && ClockSecondsConfig.isHourColorEnabled(getContentResolver());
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
                if (slot >= 0 && digits[slot] != ClockSecondsConfig.DIGIT_COLOR_FOLLOW) {
                    text.setSpan(new ForegroundColorSpan(ClockSecondsConfig.renderDigitColor(
                                    digits[slot], systemText, adaptiveClock)),
                            i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            preview.setText(text);
        } else {
            preview.setText(example);
        }
        if (statusIcons.isChecked()) {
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
        if (gradient) return gradientColors(digits, systemText);
        return new int[]{
                ClockSecondsConfig.renderDigitColor(digits[digits.length - 1], systemText, true),
                ClockSecondsConfig.renderDigitColor(digits[0], systemText, true)
        };
    }

    private int iconGradientDirection(boolean gradient) {
        return gradient ? ClockSecondsConfig.getGradientDirection(getContentResolver())
                : ClockSecondsConfig.GRADIENT_DIRECTION_HORIZONTAL;
    }

    private int setPreviewBackground() {
        previewSurface.setBackground(round(lightPreview ? 0xFFFAF8FF : 0xFF21172F, 16));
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
        button.setMinHeight(dp(44));
        parent.addView(button);
        return button.getId();
    }

    private void addHeading(LinearLayout parent, int title) {
        TextView heading = label(getString(title), 17);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        parent.addView(heading);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(round(night ? 0xFF241D38 : Color.WHITE, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        parent.addView(card, lp);
        return card;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private SettingsPreviewClock previewText(int size) {
        SettingsPreviewClock text = new SettingsPreviewClock(this);
        text.setTextSize(size);
        text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.setGravity(Gravity.CENTER);
        return text;
    }

    private TextView label(String title, int size) {
        TextView text = new TextView(this);
        text.setText(title);
        text.setTextSize(size);
        text.setTextColor(night ? 0xFFF4EDFF : 0xFF211634);
        return text;
    }

    private Button button(String title) {
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        return button;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private static int contrastText(int color) {
        return ClockSecondsConfig.relativeLuminance(color) > 0.18f ? Color.BLACK : Color.WHITE;
    }

    private static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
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
