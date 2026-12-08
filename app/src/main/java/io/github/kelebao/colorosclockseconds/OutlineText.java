package io.github.kelebao.colorosclockseconds;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;
import android.text.style.MetricAffectingSpan;
import android.text.style.ReplacementSpan;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/** Draws a thin stroke under an existing layout without changing its text, size, or fill. */
public final class OutlineText {
    private record Glyph(int start, int end, float x, float y, TextPaint paint) {}

    private final List<Glyph> glyphs = new ArrayList<>();
    private WeakReference<Layout> cachedLayout = new WeakReference<>(null);
    private OutlineStyle cachedStyle;
    private CharSequence layoutText;
    private boolean cachedLight;
    private int cachedFill;
    private int cachedTint;

    public static void prepare(Paint paint, int color, boolean preview) {
        paint.setShader(null);
        paint.setColorFilter(null);
        paint.clearShadowLayer();
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Math.max(1f, Math.min(preview ? 4f : 2.5f,
                paint.getTextSize() * 0.085f)));
    }

    public void draw(Canvas canvas, TextView view, OutlineStyle style,
                     boolean light, int tint, boolean clockOnly, boolean preview) {
        Layout layout = view.getLayout();
        if (!style.enabled() || layout == null) return;
        CharSequence text = layout.getText();
        if (text.length() == 0 || text.length() > 80) return;
        int fill = tint != 0 ? tint : view.getCurrentTextColor();
        if (cachedLayout.get() != layout || !style.equals(cachedStyle)
                || cachedLight != light || cachedFill != fill || cachedTint != tint
                || !android.text.TextUtils.equals(layoutText, text)) {
            if (cachedLayout.get() != layout) cachedLayout = new WeakReference<>(layout);
            cachedStyle = style;
            cachedLight = light;
            cachedFill = fill;
            cachedTint = tint;
            layoutText = text.toString();
            buildGlyphs(layout, text, style, light, fill, tint, clockOnly, preview);
        }
        float left = view.getCompoundPaddingLeft();
        float top = view.getTotalPaddingTop();
        for (int i = 0; i < glyphs.size(); i++) {
            Glyph glyph = glyphs.get(i);
            canvas.drawText(text, glyph.start(), glyph.end(), left + glyph.x(), top + glyph.y(), glyph.paint());
        }
    }

    private void buildGlyphs(Layout layout, CharSequence text, OutlineStyle style,
                             boolean light, int foreground, int tint, boolean clockOnly, boolean preview) {
        int previousSize = glyphs.size();
        int count = 0;
        int start = 0;
        int end = text.length();
        if (clockOnly) {
            // Find the portion surrounding the first time separator, skipping date/prefix text.
            int separator = 0;
            while (separator < end && !isColon(text.charAt(separator))) separator++;
            if (separator == end || separator == 0 || !Character.isDigit(text.charAt(separator - 1))
                    || separator + 1 == end || !Character.isDigit(text.charAt(separator + 1))) {
                glyphs.clear();
                return;
            }
            start = separator;
            while (start > 0 && Character.isDigit(text.charAt(start - 1))) start--;
            end = separator + 1;
            while (end < text.length() && (Character.isDigit(text.charAt(end))
                    || isColon(text.charAt(end)))) end++;
        }
        int fixedColor = style.colorFor(foreground, light);
        Spanned spans = text instanceof Spanned spanned ? spanned : null;
        MetricAffectingSpan[] metrics = spans == null ? null
                : spans.getSpans(start, end, MetricAffectingSpan.class);
        ForegroundColorSpan[] colors = spans == null || tint != 0 || style.mode() != OutlineStyle.AUTO
                ? null : spans.getSpans(start, end, ForegroundColorSpan.class);
        GradientTextSpan[] gradients = spans == null || tint != 0 || style.mode() != OutlineStyle.AUTO
                ? null : spans.getSpans(start, end, GradientTextSpan.class);
        for (int i = start; i < end;) {
            int codePoint = Character.codePointAt(text, i);
            int next = i + Character.charCount(codePoint);
            if (!Character.isWhitespace(codePoint) && Character.getType(codePoint) != Character.FORMAT) {
                TextPaint brush = count < previousSize ? glyphs.get(count).paint() : new TextPaint();
                brush.set(layout.getPaint());
                brush.baselineShift = 0;
                boolean replacement = false;
                if (metrics != null) {
                    for (MetricAffectingSpan span : metrics) {
                        if (spans.getSpanStart(span) <= i && spans.getSpanEnd(span) > i) {
                            if (span instanceof ReplacementSpan) {
                                replacement = true;
                                break;
                            }
                            span.updateDrawState(brush);
                        }
                    }
                }
                if (!replacement) {
                    int color = fixedColor;
                    if (colors != null) {
                        for (ForegroundColorSpan span : colors) {
                            if (spans.getSpanStart(span) <= i && spans.getSpanEnd(span) > i) {
                                color = style.colorFor(span.getForegroundColor(), light);
                            }
                        }
                    }
                    if (gradients != null) {
                        for (GradientTextSpan span : gradients) {
                            int from = spans.getSpanStart(span);
                            int to = spans.getSpanEnd(span);
                            if (from <= i && to > i) {
                                color = style.colorFor(span.outlineFill((i + 0.5f - from) / (to - from)), light);
                            }
                        }
                    }
                    prepare(brush, color, preview);
                    boolean rtl = layout.isRtlCharAt(i);
                    brush.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
                    int line = layout.getLineForOffset(i);
                    if (layout.getEllipsisCount(line) == 0) {
                        float x = ((layout.getParagraphDirection(line) < 0) == rtl)
                                ? layout.getPrimaryHorizontal(i) : layout.getSecondaryHorizontal(i);
                        Glyph glyph = new Glyph(i, next, x, layout.getLineBaseline(line) + brush.baselineShift,
                                brush);
                        if (count < previousSize) glyphs.set(count, glyph);
                        else glyphs.add(glyph);
                        count++;
                    }
                }
            }
            i = next;
        }
        if (count < previousSize) glyphs.subList(count, previousSize).clear();
    }

    private static boolean isColon(char c) {
        return c == ':' || c == '：';
    }

    public static int gradientFill(int[] colors, int direction, float fraction) {
        if (direction == ClockSecondsConfig.GRADIENT_DIRECTION_RTL) {
            fraction = 1f - fraction;
        } else if (direction == ClockSecondsConfig.GRADIENT_DIRECTION_VERTICAL
                || direction == ClockSecondsConfig.GRADIENT_DIRECTION_BTT) {
            fraction = 0.5f;
        }
        float position = Math.max(0f, Math.min(1f, fraction)) * (colors.length - 1);
        int left = Math.min((int) position, colors.length - 2);
        int a = colors[left];
        int b = colors[left + 1];
        float t = position - left;
        return 0xFF000000 | channel(a, b, 16, t) << 16
                | channel(a, b, 8, t) << 8 | channel(a, b, 0, t);
    }

    private static int channel(int a, int b, int shift, float fraction) {
        int start = (a >> shift) & 0xFF;
        return Math.round(start + (((b >> shift) & 0xFF) - start) * fraction);
    }
}
