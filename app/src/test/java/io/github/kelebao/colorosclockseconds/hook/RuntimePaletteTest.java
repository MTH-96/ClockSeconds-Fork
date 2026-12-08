package io.github.kelebao.colorosclockseconds.hook;

import org.junit.Test;

import io.github.kelebao.colorosclockseconds.PaletteBank;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RuntimePaletteTest {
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
