package io.github.kelebao.colorosclockseconds.settings;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Styles shared by the clock, battery, and notification color editors. */
final class ColorSettingsStyle {
    private ColorSettingsStyle() {}

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static int accent(boolean night) {
        return night ? 0xFFA98CFF : 0xFF6C4CF1;
    }

    static int text(boolean night) {
        return night ? 0xFFEAE6F8 : 0xFF1A1526;
    }

    static int muted(boolean night) {
        return night ? 0xFFB7AED0 : 0xFF6D657E;
    }

    static GradientDrawable round(Context context, int fill, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(context, radius));
        return background;
    }

    static LinearLayout card(Context context, boolean night) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 18);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(round(context, night ? 0xFF241D38 : Color.WHITE, 24));
        card.setElevation(dp(context, 3));
        card.setClipToOutline(true);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.bottomMargin = dp(context, 12);
        card.setLayoutParams(layout);
        return card;
    }

    static LinearLayout segmentTrack(Context context, boolean night) {
        LinearLayout track = new LinearLayout(context);
        int pad = dp(context, 3);
        track.setPadding(pad, pad, pad, pad);
        track.setBackground(round(context, night ? 0xFF2A2340 : 0xFFF1EDFB, 999));
        return track;
    }

    static void segment(TextView label, boolean night, boolean selected) {
        Context context = label.getContext();
        label.setGravity(Gravity.CENTER);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setTextColor(selected ? Color.WHITE : muted(night));
        label.setSelected(selected);
        label.setBackground(round(context, selected ? 0xFF7C5CE0 : Color.TRANSPARENT, 999));
    }

    static void action(TextView label, boolean night, boolean primary) {
        Context context = label.getContext();
        label.setAllCaps(false);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(14);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setTextColor(primary ? Color.WHITE : accent(night));
        GradientDrawable shape = round(context, primary ? 0xFF7657DA : Color.TRANSPARENT, 999);
        if (!primary) shape.setStroke(dp(context, 1), accent(night));
        label.setBackgroundTintList(null);
        label.setBackground(new RippleDrawable(ColorStateList.valueOf(0x237C5CE0), shape, null));
    }

    static GradientDrawable previewGlow(Context context, boolean light) {
        GradientDrawable glow = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                light ? new int[]{0xFFF8F5FE, 0xFFEDE6FA, 0xFFFDF3F6}
                        : new int[]{0xFF21172F, 0xFF34234D, 0xFF302035});
        glow.setCornerRadius(dp(context, 18));
        return glow;
    }
}
