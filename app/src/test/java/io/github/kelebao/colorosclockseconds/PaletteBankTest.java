package io.github.kelebao.colorosclockseconds;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PaletteBankTest {
    @Test
    public void slotsAndSelectionsRoundTripIndependently() {
        for (PaletteBank.Target target : PaletteBank.Target.values()) {
            PaletteBank initial = PaletteBank.defaults(target);
            assertNull(initial.active(false));
            assertNull(initial.active(true));
            int[] edits = initial.slot(true, 2).toArray();
            edits[0] = 0xFF163D64;
            PaletteBank changed = initial.withSlot(true, 2, new PaletteBank.Palette(edits))
                    .withSelection(true, 2).withSelection(false, 1);
            PaletteBank reloaded = PaletteBank.decode(target, changed.encode());
            assertEquals(initial.slot(false, 1), reloaded.active(false));
            assertEquals(new PaletteBank.Palette(edits), reloaded.active(true));
            assertEquals(initial.slot(true, 0), reloaded.slot(true, 0));
            assertNull(PaletteBank.decode(target, "0,0;malformed").active(false));
        }
    }

    @Test
    public void readsVc621ClockSlotsAndPreservesTheirGradientWhenDigitsChange() {
        int[] old = {0xFF102030, 0xFF203040, 0xFF304050, 0xFF405060, 0xFF506070, 0xFF607080};
        String slot = "-15720400,-14667712,-13615024,-12562336,-11509648,-10456960";
        PaletteBank bank = PaletteBank.decode(PaletteBank.Target.CLOCK, "0,2" + (";" + slot).repeat(6));
        assertArrayEquals(old, bank.active(true).gradientColors());
        int[] digits = bank.active(true).toArray();
        digits[0] = 0xFF00FF00;
        PaletteBank changed = bank.withSlot(true, 2, new PaletteBank.Palette(digits).withGradient(old));
        PaletteBank reloaded = PaletteBank.decode(PaletteBank.Target.CLOCK, changed.encode());
        assertArrayEquals(digits, reloaded.active(true).toArray());
        assertArrayEquals(old, reloaded.active(true).gradientColors());
        assertArrayEquals(old, reloaded.active(false).toArray());
    }

    @Test
    public void checksTheColorsActuallyUsedByTheClockMode() {
        PaletteBank.Target target = PaletteBank.Target.CLOCK;
        PaletteBank.Palette digits = new PaletteBank.Palette(
                0xFF171717, 0xFF171717, 0xFF171717, 0xFF171717, 0xFF171717, 0xFF171717);
        PaletteBank bank = PaletteBank.defaults(target)
                .withSlot(true, 0, digits.withGradient(0xFFFFFFFF, 0xFFFFEEEE))
                .withSlot(true, 1, digits.withGradient(0xFF203040, 0xFF303030))
                .withSelection(true, 0);
        assertEquals(bank.slot(true, 0), bank.forBackground(true, 0xFFFFFFFF, false));
        assertEquals(bank.slot(true, 1), bank.forBackground(true, 0xFFFFFFFF, true));
        assertEquals(bank.slot(true, 0), PaletteBank.decode(target, bank.encode()).active(true));
    }

    @Test
    public void selectsNextReadableBackupAndKeepsTheStoredPreference() {
        PaletteBank bank = PaletteBank.defaults(PaletteBank.Target.ICONS)
                .withSlot(true, 2, new PaletteBank.Palette(0xFFFFFFFF, 0xFFFFFFEE, 0xFFFFEEEE))
                .withSlot(true, 0, new PaletteBank.Palette(0xFF181818, 0xFF272727, 0xFF363636))
                .withSelection(true, 2);
        assertEquals(bank.slot(true, 0), bank.forBackground(true, 0xFFFFFFFF));
        assertEquals(2, bank.selected(true));
    }

    @Test
    public void adjustsPreferredColorsIfAllBackupsClash() {
        PaletteBank.Target target = PaletteBank.Target.BATTERY;
        PaletteBank.Palette clashing = new PaletteBank.Palette(0xFFF3FFFF, 0xFFFFFFEE, 0xFFFFEEEE);
        PaletteBank bank = PaletteBank.defaults(target).withSelection(true, 0);
        for (int slot = 0; slot < PaletteBank.SLOT_COUNT; slot++) {
            bank = bank.withSlot(true, slot, clashing);
        }
        assertTrue(PaletteMix.fits(bank.forBackground(true, 0xFFFFFFFF), 0xFFFFFFFF, 4.5f));
        assertEquals(clashing, bank.active(true));
    }

    @Test
    public void shuffleAndPresetsKeepContrastAgainstTheirPreviewBackground() {
        Random random = new Random(2026);
        for (PaletteBank.Target target : PaletteBank.Target.values()) {
            for (boolean light : new boolean[]{false, true}) {
                int background = light ? 0xFFF7F4FC : 0xFF21172F;
                Set<PaletteBank.Palette> colors = new HashSet<>();
                for (int family = 0; family < PaletteMix.PRESET_COUNT; family++) {
                    assertTrue(PaletteMix.fits(PaletteMix.builtin(target, light, family),
                            background, target.minimumContrast));
                }
                for (int i = 0; i < 60; i++) {
                    PaletteBank.Palette generated = PaletteMix.random(target, light, random);
                    assertEquals(target.colorCount, generated.size());
                    assertTrue(PaletteMix.fits(generated, background, target.minimumContrast));
                    colors.add(generated);
                }
                assertTrue(colors.size() > 50);
            }
        }
    }
}
