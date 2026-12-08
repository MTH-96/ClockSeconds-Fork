package io.github.kelebao.colorosclockseconds.hook;

import org.junit.Test;

import io.github.kelebao.colorosclockseconds.PaletteBank;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RuntimePaletteTest {
    @Test
    public void newBackgroundCanChooseBackupWithoutAChangeInNativeTint() {
        int black = 0xFF000000;
        PaletteBank.Target target = PaletteBank.Target.CLOCK;
        PaletteBank.Palette gray = new PaletteBank.Palette(0xFF555555, 0xFF555555, 0xFF555555,
                0xFF555555, 0xFF555555, 0xFF555555);
        PaletteBank.Palette dark = new PaletteBank.Palette(black, black, black, black, black, black);
        PaletteBank bank = PaletteBank.defaults(target).withSlot(true, 0, gray)
                .withSlot(true, 1, dark).withSelection(true, 0);
        RuntimePalette state = new RuntimePalette(target);
        assertTrue(state.replace(bank));

        assertFalse(state.resolve(black, null));
        assertEquals(gray, state.colors(black, true));
        assertFalse(state.resolve(black, 0xFFFFFFFF));
        assertTrue(state.resolve(black, 0xFFAAAAAA));
        assertEquals(dark, state.colors(black, true));
        assertEquals(gray, state.colors(black, false));
        assertFalse(state.resolve(black, 0xFFAAAAAA));
        assertTrue(state.resolve(black, null));
        assertEquals(gray, state.colors(black, true));
    }
}
