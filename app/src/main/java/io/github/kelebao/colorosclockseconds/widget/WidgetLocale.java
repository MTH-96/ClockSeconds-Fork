package io.github.kelebao.colorosclockseconds.widget;

import android.content.Context;
import android.icu.text.Transliterator;

import java.util.Locale;

final class WidgetLocale {
    private static final ThreadLocal<Transliterator> TRADITIONAL =
            ThreadLocal.withInitial(() -> Transliterator.getInstance("Simplified-Traditional"));

    private WidgetLocale() {}

    static Locale current(Context context) {
        android.os.LocaleList locales = context.getResources().getConfiguration().getLocales();
        return locales.isEmpty() ? Locale.getDefault() : locales.get(0);
    }

    static boolean usesTraditionalChinese(Locale locale) {
        if (!"zh".equals(locale.getLanguage())) {
            return false;
        }
        if (!locale.getScript().isEmpty()) {
            return "Hant".equals(locale.getScript());
        }
        return switch (locale.getCountry()) {
            case "TW", "HK", "MO" -> true;
            default -> false;
        };
    }

    /** Converts Chinese widget data, including place names stored by older versions. */
    static String displayChinese(String text, Locale locale) {
        if (text == null || text.isEmpty() || !usesTraditionalChinese(locale)) {
            return text;
        }
        return TRADITIONAL.get().transliterate(text);
    }
}
