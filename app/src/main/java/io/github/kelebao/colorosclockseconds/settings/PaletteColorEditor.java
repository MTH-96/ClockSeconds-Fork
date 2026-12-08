package io.github.kelebao.colorosclockseconds.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import io.github.kelebao.colorosclockseconds.R;

import java.util.function.IntConsumer;

/** The color tools shared by the original clock editor and the other color settings. */
final class PaletteColorEditor extends LinearLayout {
    private final HsvColorController hsv = new HsvColorController();
    private final SeekBar[] sliders = new SeekBar[3];
    private final EditText input;
    private final IntConsumer onColorChanged;
    private int color;
    private boolean syncing;

    PaletteColorEditor(Context context, boolean night, IntConsumer onColorChanged) {
        super(context);
        this.onColorChanged = onColorChanged;
        setOrientation(VERTICAL);
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ColorSettingsStyle.dp(context, 10), 0, 0);
        TextView label = new TextView(context);
        label.setText(context.getString(R.string.settings_digit_editing, "").trim());
        label.setTextSize(13);
        label.setTextColor(ColorSettingsStyle.muted(night));
        input = hexInput(context, night, ColorSettingsStyle.text(night), ColorSettingsStyle.muted(night));
        input.setContentDescription(context.getString(R.string.settings_digit_hex));
        row.addView(label);
        row.addView(input);
        addView(row);
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar slider, int value, boolean fromUser) {
                if (fromUser) hsv.applyProgress(sliders[0].getProgress(), sliders[1].getProgress(),
                        sliders[2].getProgress());
            }

            @Override public void onStartTrackingTouch(SeekBar slider) {
                finishEditing();
            }

            @Override public void onStopTrackingTouch(SeekBar slider) {}
        };
        for (int i = 0; i < sliders.length; i++) {
            sliders[i] = addHsvSlider(this, i, 0);
            sliders[i].setOnSeekBarChangeListener(listener);
        }
        hsv.setListener((next, h, s, v) -> {
            updateGradients();
            updateColor(next);
            if (!input.hasFocus()) syncInput();
        });
        input.setCursorVisible(false);
        input.setOnFocusChangeListener((view, focused) -> {
            input.setCursorVisible(focused);
            if (!focused) {
                acceptHex(true);
                syncInput();
            }
        });
        input.setOnEditorActionListener((view, action, event) -> {
            finishEditing();
            return false;
        });
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (!syncing) acceptHex(false);
            }
        });
    }

    void setInputEnabled(boolean enabled) {
        input.setEnabled(enabled);
        for (SeekBar slider : sliders) slider.setEnabled(enabled);
    }

    void finishEditing() {
        if (!input.hasFocus()) return;
        var keyboard = getContext().getSystemService(android.view.inputmethod.InputMethodManager.class);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(input.getWindowToken(), 0);
        input.clearFocus();
    }

    void setColor(int value) {
        color = value;
        syncSliders(value);
        syncInput();
    }

    private void acceptHex(boolean allowShort) {
        String raw = input.getText().toString().trim();
        if (!allowShort && raw.length() - (raw.startsWith("#") ? 1 : 0) != 6) return;
        Integer next = parseHexColor(raw);
        if (next == null) return;
        if (!allowShort) {
            syncing = true;
            addHexPrefix(input.getText());
            syncing = false;
        }
        if (next != color) {
            syncSliders(next);
            updateColor(next);
        }
    }

    private void updateColor(int value) {
        if (color == value) return;
        color = value;
        onColorChanged.accept(value);
    }

    private void syncSliders(int value) {
        hsv.setFromColor(value);
        sliders[0].setProgress(hsv.hueProgress());
        sliders[1].setProgress(hsv.satProgress());
        sliders[2].setProgress(hsv.valProgress());
        updateGradients();
    }

    private void syncInput() {
        syncing = true;
        input.setText(hexRgb(color));
        syncing = false;
    }

    private void updateGradients() {
        for (SeekBar slider : sliders) {
            HsvBarDrawable bar = (HsvBarDrawable) slider.getProgressDrawable();
            bar.setContext(hsv.getHue(), hsv.getSat(), hsv.getVal());
            bar.notifyGradientChanged();
        }
    }

    static EditText hexInput(Context context, boolean night, int textColor, int muted) {
        final EditText input = new EditText(context);
        input.setTextSize(12f);
        input.setSingleLine(true);
        input.setHint("#RRGGBB");
        input.setHintTextColor(muted);
        input.setTextColor(textColor);
        input.setGravity(Gravity.CENTER);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(7)});
        input.setPadding(ColorSettingsStyle.dp(context, 10), ColorSettingsStyle.dp(context, 6), ColorSettingsStyle.dp(context, 10), ColorSettingsStyle.dp(context, 6));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(ColorSettingsStyle.dp(context, 10));
        bg.setColor(night ? 0xFF3A2F5C : 0xFFF0ECFF);
        input.setBackground(bg);
        input.setLayoutParams(new LinearLayout.LayoutParams(
                ColorSettingsStyle.dp(context, 96), ViewGroup.LayoutParams.WRAP_CONTENT));
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        return input;
    }

    static void addHexPrefix(Editable value) {
        if (value.length() == 6 && value.charAt(0) != '#') value.insert(0, "#");
    }

    /** 解析 #RGB / RGB / #RRGGBB / RRGGBB；不完整或非法返回 null（静默跳过应用）。 */
    static Integer parseHexColor(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.isEmpty()) {
            return null;
        }
        for (int i = 0; i < s.length(); i++) {
            if (Character.digit(s.charAt(i), 16) < 0) {
                return null;
            }
        }
        try {
            if (s.length() == 3) {
                int r = Character.digit(s.charAt(0), 16);
                int g = Character.digit(s.charAt(1), 16);
                int b = Character.digit(s.charAt(2), 16);
                return 0xFF000000 | (r * 17) << 16 | (g * 17) << 8 | (b * 17);
            }
            if (s.length() == 6) {
                return 0xFF000000 | Integer.parseInt(s, 16);
            }
        } catch (NumberFormatException ignored) {
            return null;
        }
        return null;
    }

    /** 颜色转输入框显示的 #RRGGBB（不含 alpha）。 */
    static String hexRgb(int color) {
        return String.format(java.util.Locale.US, "#%06X", color & 0xFFFFFF);
    }

    /** 自绘进度条：一条渐变圆角条 + 一个圆形滑块（白描边），用于色相/饱和/明度三条滑杆。 */
    static final class HsvBarDrawable extends Drawable {
        private final Context context;
        private final int kind;              // 0=色相 1=饱和度 2=明度
        private float hue = 0f, sat = 1f, val = 1f;
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knobP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private android.widget.SeekBar host;

        HsvBarDrawable(Context context, int kind) {
            this.context = context;
            this.kind = kind;
            bar.setStyle(Paint.Style.FILL);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(dp(3));
            ring.setColor(0xFFFFFFFF);
            knobP.setStyle(Paint.Style.FILL);
        }

        private int dp(int value) {
            return ColorSettingsStyle.dp(context, value);
        }

        void setContext(float h, float s, float v) {
            hue = h;
            sat = s;
            val = v;
        }

        void notifyGradientChanged() {
            invalidateSelf();
        }

        void bind(android.widget.SeekBar sb) {
            host = sb;
        }

        @Override public void draw(Canvas canvas) {
            int w = getBounds().width(), h = getBounds().height();
            int bh = dp(10);
            int cy = h / 2;
            rf.set(0, cy - bh / 2f, w, cy + bh / 2f);
            int[] colors = new int[13];
            for (int i = 0; i <= 12; i++) {
                float t = i / 12f;
                if (kind == 0) colors[i] = Color.HSVToColor(new float[]{t * 360f, 0.85f, 1f});
                else if (kind == 1) colors[i] = Color.HSVToColor(new float[]{hue, t, val});
                else colors[i] = Color.HSVToColor(new float[]{hue, sat, t});
            }
            bar.setShader(new LinearGradient(0, 0, w, 0, colors, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rf, bh / 2f, bh / 2f, bar);
            bar.setShader(null);
            if (host != null) {
                float t = host.getProgress() / 255f;
                float kx = Math.max(dp(11), Math.min(w - dp(11), t * w));
                float r = dp(11);
                int kc;
                if (kind == 0) kc = Color.HSVToColor(new float[]{t * 360f, 0.85f, 1f});
                else if (kind == 1) kc = Color.HSVToColor(new float[]{hue, t, val});
                else kc = Color.HSVToColor(new float[]{hue, sat, t});
                knobP.setColor(kc);
                canvas.drawCircle(kx, cy, r, knobP);
                canvas.drawCircle(kx, cy, r, ring);
            }
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static SeekBar addHsvSlider(LinearLayout card, int kind, int progress) {
        Context context = card.getContext();
        SeekBar sb = new SeekBar(context);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ColorSettingsStyle.dp(context, 28));
        lp.topMargin = ColorSettingsStyle.dp(context, kind == 0 ? 14 : 6);
        sb.setLayoutParams(lp);
        sb.setMax(255);
        sb.setProgress(progress);
        sb.setPadding(0, 0, 0, 0);
        sb.setBackground(null);
        sb.setSplitTrack(false);
        sb.setThumb(new android.graphics.drawable.ColorDrawable(0x00000000) {
            @Override public void draw(Canvas c) { }
        });
        HsvBarDrawable bar = new HsvBarDrawable(context, kind);
        bar.bind(sb);
        sb.setProgressDrawable(bar);
        card.addView(sb);
        return sb;
    }
}
