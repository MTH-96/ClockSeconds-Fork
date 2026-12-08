package io.github.kelebao.colorosclockseconds.settings;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

import io.github.kelebao.colorosclockseconds.R;

/** The fixed return and single/gradient bar shared by all color editors. */
final class ColorModeTabs extends FrameLayout {
    private final View[] pages = new View[2];
    private final TextView[] labels = new TextView[2];
    private final View[] indicators = new View[2];
    private final int accent;
    private final int muted;

    ColorModeTabs(Context context, boolean night, int accent, int muted, Runnable back,
                  Consumer<Boolean> select) {
        super(context);
        this.accent = accent;
        this.muted = muted;
        setClipChildren(false);

        LinearLayout pill = new LinearLayout(context);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(ColorSettingsStyle.round(context, night ? 0xFF241D38 : 0xFFFFFFFF, 999));
        pill.setClipToOutline(true);
        pill.setElevation(dp(2));
        TextView arrow = new TextView(context);
        arrow.setText("‹");
        arrow.setTextSize(20);
        arrow.setTextColor(muted);
        arrow.setGravity(Gravity.CENTER);
        arrow.setContentDescription(context.getString(R.string.settings_task_back));
        arrow.setFocusable(true);
        arrow.setOnClickListener(v -> back.run());
        pill.addView(arrow, new LinearLayout.LayoutParams(dp(28), LayoutParams.MATCH_PARENT));
        View divider = new View(context);
        divider.setBackgroundColor(night ? 0x22FFFFFF : 0xFFEDE8F6);
        pill.addView(divider, new LinearLayout.LayoutParams(dp(1), LayoutParams.MATCH_PARENT));

        for (int i = 0; i < pages.length; i++) {
            boolean gradient = i == 1;
            FrameLayout tab = new FrameLayout(context);
            tab.setFocusable(true);
            tab.setOnClickListener(v -> select.accept(gradient));
            TextView label = new TextView(context);
            label.setText(gradient ? R.string.settings_tab_gradient : R.string.settings_tab_mono);
            label.setTextSize(12);
            label.setGravity(Gravity.CENTER);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tab.setContentDescription(label.getText());
            tab.addView(label, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            View line = new View(context);
            tab.addView(line, new LayoutParams(LayoutParams.MATCH_PARENT, dp(2), Gravity.BOTTOM));
            pill.addView(tab, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
            pages[i] = tab;
            labels[i] = label;
            indicators[i] = line;
        }

        LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, dp(34));
        params.setMargins(dp(12), dp(5), dp(12), dp(5));
        addView(pill, params);
    }

    void select(boolean gradient) {
        for (int i = 0; i < pages.length; i++) {
            boolean selected = gradient == (i == 1);
            pages[i].setSelected(selected);
            labels[i].setTextColor(selected ? accent : muted);
            labels[i].setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
            indicators[i].setBackgroundColor(selected ? accent : 0);
        }
    }

    private int dp(int value) {
        return ColorSettingsStyle.dp(getContext(), value);
    }
}
