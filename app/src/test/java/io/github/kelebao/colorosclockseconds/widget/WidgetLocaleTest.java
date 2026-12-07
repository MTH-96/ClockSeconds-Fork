package io.github.kelebao.colorosclockseconds.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import org.junit.Test;

public class WidgetLocaleTest {
    @Test
    public void traditionalScriptAndRegionSelectTraditionalChinese() {
        for (String tag : new String[]{"zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-US"}) {
            assertTrue(tag, WidgetLocale.usesTraditionalChinese(Locale.forLanguageTag(tag)));
        }
    }

    @Test
    public void explicitSimplifiedScriptTakesPriorityOverRegion() {
        for (String tag : new String[]{"zh-CN", "zh-SG", "zh-Hans-TW", "en-TW"}) {
            assertFalse(tag, WidgetLocale.usesTraditionalChinese(Locale.forLanguageTag(tag)));
        }
        assertEquals("龙华区", WidgetLocale.displayChinese("龙华区", Locale.SIMPLIFIED_CHINESE));
    }
}
