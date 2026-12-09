package io.github.kelebao.colorosclockseconds.hook;

import org.junit.Test;

import io.github.kelebao.colorosclockseconds.PaletteBank;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class RuntimePaletteTest {
    @Test public void batteryContrastUsesTheDisplayedRangeFromOneSceneCallback() {
        int black = 0xFF000000, white = 0xFFFFFFFF;
        PaletteBank.Palette primary = new PaletteBank.Palette(black, black, white)
                .withGradient(black, black, black, black, white, white);
        PaletteBank.Palette backup = new PaletteBank.Palette(black, black, black)
                .withGradient(black, black, black, black, black, black);
        PaletteBank bank = PaletteBank.defaults(PaletteBank.Target.BATTERY).withAutoContrast(true, true)
                .withSlot(true, 0, backup);
        RuntimePalette runtime = new RuntimePalette(PaletteBank.Target.BATTERY);
        runtime.replace(bank);
        for (boolean gradient : new boolean[]{true, false}) {
            runtime.resolve(black, white, primary, gradient);
            assertNull(runtime.colors(black, true, gradient, 0));
            assertNull(runtime.colors(black, true, gradient, 1));
            assertEquals(backup, runtime.colors(black, true, gradient, 2));
        }
    }

    @Test public void iconsKeepPrimaryWithoutSceneAndChooseGradientBackupOnlyForMatchingScene() {
        RuntimePalette runtime = new RuntimePalette(PaletteBank.Target.ICONS);
        PaletteBank bank = PaletteBank.defaults(PaletteBank.Target.ICONS);
        PaletteBank.Palette pale = new PaletteBank.Palette(0xFF131313, 0xFF242424, 0xFF353535)
                .withGradient(0xFFFFFFFF, 0xFFEEEEEE);
        PaletteBank.Palette dark = bank.slot(false, 0).withGradient(0xFF777777, 0xFFEEEEEE);
        runtime.replace(bank.withIconColors(dark, pale, true).withAutoContrast(true, true));
        int system = 0xFF000000;
        assertEquals(pale, runtime.independentIconColors(system, true));
        runtime.resolve(system, 0xFFFFFFFF, pale, true);
        assertNotEquals(pale, runtime.independentIconColors(system, true));
        assertEquals(pale, runtime.independentIconColors(system, false));
        assertEquals(dark, runtime.independentIconColors(0xFFFFFFFF, true));
        runtime.clearScene();
        assertEquals(pale, runtime.independentIconColors(system, true));
    }

    @Test
    public void newBackgroundCanChooseBackupWithoutAChangeInNativeTint() {
        int black = 0xFF000000;
        PaletteBank.Target target = PaletteBank.Target.CLOCK;
        PaletteBank.Palette gray = new PaletteBank.Palette(0xFF555555, 0xFF555555, 0xFF555555,
                0xFF555555, 0xFF555555, 0xFF555555);
        PaletteBank.Palette dark = new PaletteBank.Palette(black, black, black, black, black, black);
        PaletteBank bank = PaletteBank.defaults(target)
                .withSlot(true, 0, gray)
                .withSlot(true, 1, dark)
                .withSlot(true, 2, gray)
                .withAutoContrast(true, true);
        RuntimePalette state = new RuntimePalette(target);
        assertTrue(state.replace(bank));

        assertFalse(state.resolve(black, null, gray, false));
        assertNull(state.colors(black, true));
        assertFalse(state.resolve(black, 0xFFFFFFFF, gray, false));
        assertTrue(state.resolve(black, 0xFFAAAAAA, gray, false));
        assertEquals(dark, state.colors(black, true));
        assertNull(state.colors(black, false));
        assertFalse(state.resolve(black, 0xFFAAAAAA, gray, false));
        assertTrue(state.resolve(black, null, gray, false));
        assertNull(state.colors(black, true));
    }
    @Test
    public void editingABackupRefreshesOnlyAnExistingAutomaticScene() {
        int tint = 0xFF000000;
        PaletteBank.Target target = PaletteBank.Target.ICONS;
        PaletteBank.Palette primary = new PaletteBank.Palette(0xFFAAAAAA, 0xFFAAAAAA);
        PaletteBank.Palette old = new PaletteBank.Palette(0xFF202020, 0xFF202020, 0xFF202020);
        PaletteBank.Palette edited = new PaletteBank.Palette(tint, tint, tint).withDirection(1);
        PaletteBank bank = PaletteBank.defaults(target).withAutoContrast(true, true);
        for (int i = 0; i < PaletteBank.SLOT_COUNT; i++) bank = bank.withSlot(true, i, old);
        RuntimePalette state = new RuntimePalette(target);
        assertTrue(state.replace(bank));
        assertNull(state.colors(tint, true));
        assertTrue(state.resolve(tint, 0xFFCCCCCC, primary, false));
        assertEquals(old, state.colors(tint, true));
        assertTrue(state.replace(bank.withSlot(true, 2, edited)));
        assertEquals(edited, state.colors(tint, true));
        assertNull(state.colors(tint, false));
        assertTrue(state.replace(bank.withAutoContrast(true, false)));
        assertNull(state.colors(tint, true));
    }
}
