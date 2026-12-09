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
    @Test public void independentIconColorsSurviveModeChangesWithoutOverwritingBackups() {
        PaletteBank bank = PaletteBank.defaults(PaletteBank.Target.ICONS);
        PaletteBank.Palette dark = bank.slot(false, 0).withGradient(0xFFFFFFFF, 0xFFAABBCC);
        PaletteBank.Palette light = bank.slot(true, 1).withGradient(0xFF432877, 0xFF664488);
        PaletteBank saved = bank.withIconColors(dark, light, true)
                .withPrimaryDirection(true, 5).withAutoContrast(true, true)
                .withSlot(true, 2, light.withDirection(11));
        PaletteBank restored = PaletteBank.decode(PaletteBank.Target.ICONS, saved.encode());
        assertEquals(light, restored.iconPrimary(true));
        assertEquals(dark, restored.iconPrimary(false));
        assertTrue(restored.iconGradient());
        assertEquals(5, restored.primaryDirection(true, 0));
        PaletteBank mono = restored.withIconColors(dark, light, false);
        assertEquals(light.withDirection(11), mono.slot(true, 2));
        assertEquals(light, mono.iconPrimary(true));
        assertTrue(!PaletteBank.decode(PaletteBank.Target.ICONS, mono.encode()).iconGradient());
        assertNull(PaletteBank.decode(PaletteBank.Target.ICONS, bank.encode()).iconPrimary(false));
    }

    @Test public void lowerContrastBackupsDoNotDisplaceThePrimary() {
        PaletteBank bank = PaletteBank.defaults(PaletteBank.Target.ICONS).withAutoContrast(true, true);
        PaletteBank.Palette pale = new PaletteBank.Palette(0xFFF8F8F8, 0xFFF8F8F8, 0xFFF8F8F8);
        for (int slot = 0; slot < PaletteBank.SLOT_COUNT; slot++) bank = bank.withSlot(true, slot, pale);
        assertNull(bank.contrastOverride(true, 0xFFFFFFFF,
                new PaletteBank.Palette(0xFFBBBBBB, 0xFFBBBBBB), true));
    }

    @Test public void iconGradientEndpointsDoNotReplaceMonoColors() {
        PaletteBank bank = PaletteBank.defaults(PaletteBank.Target.ICONS);
        PaletteBank.Palette old = bank.slot(true, 1);
        PaletteBank saved = bank.withSlot(true, 1, old.withGradient(0xFFAABBCC, 0xFF556677));
        PaletteBank.Palette restored = PaletteBank.decode(PaletteBank.Target.ICONS, saved.encode()).slot(true, 1);
        assertArrayEquals(old.toArray(), restored.toArray());
        assertArrayEquals(new int[]{0xFFAABBCC, 0xFF556677}, restored.gradientColors());
    }

    @Test public void batteryGradientBackupKeepsAllThreePairs() {
        PaletteBank bank = PaletteBank.defaults(PaletteBank.Target.BATTERY);
        PaletteBank.Palette original = bank.slot(false, 2);
        BatteryGradients expected = original.batteryGradients().withStops(1, 0xFF123456, 0xFF345678);
        PaletteBank saved = bank.withSlot(false, 2, original.withGradient(expected.toArray()));
        PaletteBank.Palette restored = PaletteBank.decode(PaletteBank.Target.BATTERY, saved.encode()).slot(false, 2);
        assertArrayEquals(original.toArray(), restored.toArray());
        assertEquals(expected, restored.batteryGradients());
    }

    @Test
    public void legacyManualSelectionIsDroppedButItsColorsSurvive() {
        for (PaletteBank.Target target : PaletteBank.Target.values()) {
            PaletteBank initial = PaletteBank.defaults(target);
            int[] edits = initial.slot(true, 2).toArray();
            edits[0] = 0xFF163D64;
            PaletteBank changed = initial.withSlot(true, 2, new PaletteBank.Palette(edits));
            String legacy = changed.encode().replaceFirst("^-1,-1", "1,2");
            PaletteBank reloaded = PaletteBank.decode(target, legacy);
            assertEquals(initial.slot(false, 1), reloaded.slot(false, 1));
            assertEquals(new PaletteBank.Palette(edits), reloaded.slot(true, 2));
            assertEquals(changed.encode(), reloaded.encode());
            assertNull(reloaded.contrastOverride(true, 0xFFFFFFFF,
                    new PaletteBank.Palette(0xFFFFFFFF, 0xFFFFFFFF), false));
        }
    }

    @Test
    public void readsVc621ClockSlotsAndPreservesTheirGradientWhenDigitsChange() {
        int[] old = {0xFF102030, 0xFF203040, 0xFF304050, 0xFF405060, 0xFF506070, 0xFF607080};
        String slot = "-15720400,-14667712,-13615024,-12562336,-11509648,-10456960";
        PaletteBank bank = PaletteBank.decode(PaletteBank.Target.CLOCK, "0,2" + (";" + slot).repeat(6));
        assertArrayEquals(old, bank.slot(true, 2).gradientColors());
        int[] digits = bank.slot(true, 2).toArray();
        digits[0] = 0xFF00FF00;
        PaletteBank changed = bank.withSlot(true, 2, new PaletteBank.Palette(digits).withGradient(old));
        PaletteBank reloaded = PaletteBank.decode(PaletteBank.Target.CLOCK, changed.encode());
        assertArrayEquals(digits, reloaded.slot(true, 2).toArray());
        assertArrayEquals(old, reloaded.slot(true, 2).gradientColors());
        assertArrayEquals(old, reloaded.slot(false, 0).toArray());
    }

    @Test
    public void directionsAndAutoFlagsRoundTripByTargetAndBackground() {
        for (PaletteBank.Target target : PaletteBank.Target.values()) {
            PaletteBank original = PaletteBank.defaults(target);
            PaletteBank.Palette selected = original.slot(true, 1).withDirection(16);
            PaletteBank saved = original.withPrimaryDirection(true, 21).withPrimaryDirection(false, 11)
                    .withSlot(true, 1, selected).withAutoContrast(false, true);
            PaletteBank loaded = PaletteBank.decode(target, saved.encode());
            assertEquals(selected, loaded.slot(true, 1));
            assertEquals(21, loaded.primaryDirection(true, 0));
            assertEquals(11, loaded.primaryDirection(false, 0));
            assertTrue(loaded.autoContrast(false));
            assertTrue(!loaded.autoContrast(true));
        }
    }

    @Test
    public void comparesAllBackupsAndCarriesTheWinningGradientDirection() {
        PaletteBank.Target target = PaletteBank.Target.CLOCK;
        PaletteBank.Palette primary = new PaletteBank.Palette(0xFF171717, 0xFF171717)
                .withGradient(0xFFFFFFFF, 0xFFFFEEEE);
        PaletteBank.Palette digits = PaletteBank.defaults(target).slot(true, 0);
        PaletteBank bank = PaletteBank.defaults(target).withAutoContrast(true, true)
                .withSlot(true, 0, digits.withGradient(0xFF444444, 0xFF444444).withDirection(11))
                .withSlot(true, 1, digits.withGradient(0xFF000000, 0xFF000000).withDirection(21))
                .withSlot(true, 2, digits.withGradient(0xFF222222, 0xFF222222).withDirection(16));
        assertNull(bank.contrastOverride(true, 0xFFFFFFFF, primary, false));
        assertEquals(bank.slot(true, 1), bank.contrastOverride(true, 0xFFFFFFFF, primary, true));
        assertNull(bank.contrastOverride(false, 0xFFFFFFFF, primary, true));
        assertNull(bank.withAutoContrast(true, false).contrastOverride(true, 0xFFFFFFFF, primary, true));
    }

    @Test
    public void explicitWhiteGradientStopIsDistinctFromAuto() {
        int white = ClockSecondsConfig.encodeGradientColor(0xFFFFFFFF);
        assertTrue(white != ClockSecondsConfig.GRADIENT_COLOR_AUTO);
        assertEquals(0xFFFFFFFF, ClockSecondsConfig.decodeGradientColor(white));
        assertEquals(0xFF000000, ClockSecondsConfig.encodeGradientColor(0xFF000000));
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
