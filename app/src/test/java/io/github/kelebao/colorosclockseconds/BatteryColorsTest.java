package io.github.kelebao.colorosclockseconds;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class BatteryColorsTest {
    @Test
    public void thresholdBoundariesAreInclusiveAndTheLastColorReaches100() {
        BatteryColors colors = new BatteryColors(BatteryColors.THRESHOLDS, 18, 53,
                0xAA0000, 0xBBCC00, 0x004400);
        assertEquals(0xFFAA0000, colors.colorAt(0));
        assertEquals(0xFFAA0000, colors.colorAt(18));
        assertEquals(0xFFBBCC00, colors.colorAt(19));
        assertEquals(0xFFBBCC00, colors.colorAt(53));
        assertEquals(0xFF004400, colors.colorAt(54));
        assertEquals(0xFF004400, colors.colorAt(100));
        assertEquals(0, colors.colorAt(-1));
        assertEquals(0, colors.colorAt(101));
    }

    @Test
    public void defaultAndGradientDoNotReturnASolidTint() {
        assertEquals(BatteryColors.NATIVE, BatteryColors.decode(null).mode());
        assertEquals(0, BatteryColors.DEFAULT.colorAt(10));
        BatteryColors gradient = new BatteryColors(BatteryColors.GRADIENT, 20, 50,
                0xFF111111, 0xFF222222, 0xFF333333);
        assertEquals(0, gradient.colorAt(10));
        assertEquals(gradient, BatteryColors.decode(gradient.encode()));
    }

    @Test
    public void existingSixFieldSettingsKeepTheirFixedPalette() {
        BatteryColors colors = BatteryColors.decode("1,18,53,17,34,51");
        assertFalse(colors.adaptive());
        assertEquals(18, colors.lowThrough());
        assertEquals(53, colors.mediumThrough());
        assertEquals(0xFF000011, colors.colorAt(10, true));
        assertEquals(colors.lowColor(), colors.lightLowColor());
        assertEquals(colors.mediumColor(), colors.lightMediumColor());
        assertEquals(colors.highColor(), colors.lightHighColor());
    }

    @Test
    public void adaptiveBackgroundsUseSeparatePalettesWithTheSameThresholds() {
        BatteryColors colors = new BatteryColors(BatteryColors.THRESHOLDS, 18, 53,
                0xFF111111, 0xFF222222, 0xFF333333, true, 0xFFA00000, 0xFFB00000, 0xFFC00000);
        assertEquals(0xFF111111, colors.colorAt(18, false));
        assertEquals(0xFFA00000, colors.colorAt(18, true));
        assertEquals(0xFFB00000, colors.colorAt(19, true));
        assertEquals(0xFFB00000, colors.colorAt(53, true));
        assertEquals(0xFFC00000, colors.colorAt(54, true));
        assertEquals(colors, BatteryColors.decode(colors.encode()));
    }

    @Test
    public void disablingAdaptiveKeepsBothPalettesButUsesTheFixedColors() {
        BatteryColors colors = new BatteryColors(BatteryColors.THRESHOLDS, 18, 53,
                0xFF111111, 0xFF222222, 0xFF333333, false, 0xFFA00000, 0xFFB00000, 0xFFC00000);
        BatteryColors restored = BatteryColors.decode(colors.encode());
        assertEquals(0xFF222222, restored.colorAt(19, true));
        assertEquals(0xFFB00000, restored.lightMediumColor());
    }

    @Test
    public void segmentedGradientKeepsSeparatePairsAcrossThresholdsAndBackgrounds() {
        BatteryGradients dark = new BatteryGradients(0xFF110000, 0xFF330000, 0xFF441100, 0xFF663300,
                0xFF005500, 0xFF007700);
        BatteryGradients light = dark.withStops(1, 0xFF998800, 0xFFBBAA00);
        BatteryColors saved = new BatteryColors(BatteryColors.SEGMENTED_GRADIENT, 18, 53,
                0xFF110000, 0xFF331100, 0xFF005500, true, 0xFFBB0000, 0xFF998800, 0xFF009900, dark, light);
        BatteryColors restored = BatteryColors.decode(saved.encode());

        assertEquals(saved, restored);
        assertArrayEquals(new int[]{0xFF110000, 0xFF330000}, restored.gradients(false).stops(restored.rangeAt(18)));
        assertArrayEquals(new int[]{0xFF998800, 0xFFBBAA00}, restored.gradients(true).stops(restored.rangeAt(19)));
        assertArrayEquals(new int[]{0xFF005500, 0xFF007700}, restored.gradients(true).stops(restored.rangeAt(54)));
        assertEquals(0, restored.colorAt(19));
    }

    @Test
    public void readingTheOldGradientModeKeepsFollowingTheClock() {
        BatteryColors old = BatteryColors.decode("2,20,50,1118481,2236962,3355443");
        assertEquals(BatteryColors.GRADIENT, old.mode());
        assertEquals(old, BatteryColors.decode(old.encode()));
    }

    @Test
    public void invalidStoredSettingsFallBackToNative() {
        assertThrows(IllegalArgumentException.class, () -> new BatteryColors(
                BatteryColors.THRESHOLDS, 50, 50, 0, 0, 0));
        assertEquals(BatteryColors.DEFAULT, BatteryColors.decode("1,20,100,0,0,0"));
        assertEquals(BatteryColors.DEFAULT, BatteryColors.decode("4,20,50,0,0,0"));
        assertEquals(BatteryColors.DEFAULT, BatteryColors.decode("bad"));
    }
}
