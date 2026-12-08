package io.github.kelebao.colorosclockseconds.settings;

import org.json.JSONArray;
import org.junit.Test;

import java.util.List;

import io.github.kelebao.colorosclockseconds.ClockSecondsConfig;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class SharedPresetsTest {
    @Test public void legacyFourStopPresetKeepsTheTwoEndpoints() throws Exception {
        JSONArray stored = new JSONArray("[{\"colors\":[-65536,-16776961],\"grad\":[-1,-2,-3,-4]}]");
        AdvancedSettingsActivity.Preset preset =
                AdvancedSettingsActivity.parsePresetList(stored, index -> "Preset " + index).get(0);

        assertEquals("Preset 1", preset.name);
        assertArrayEquals(new int[]{-1, -4}, preset.grad);
        assertEquals(-1, preset.dir);
        assertNull(preset.middle);
    }

    @Test public void savedThreeStopMixRetainsItsMiddleAndDirection() throws Exception {
        int encodedWhite = ClockSecondsConfig.encodeGradientColor(0xFFFFFFFF);
        int blue = 0xFF0099CC;
        int violet = 0xFF8855DD;
        AdvancedSettingsActivity.Preset saved = new AdvancedSettingsActivity.Preset("Mix",
                new int[]{blue, violet}, new int[]{encodedWhite, violet},
                ClockSecondsConfig.GRADIENT_DIRECTION_VERTICAL, blue);
        String serialized = AdvancedSettingsActivity.toJsonArray(List.of(saved)).toString();
        AdvancedSettingsActivity.Preset restored = AdvancedSettingsActivity.parsePresetList(
                new JSONArray(serialized), index -> "Preset " + index).get(0);

        assertEquals(saved.name, restored.name);
        assertEquals(saved.dir, restored.dir);
        assertArrayEquals(saved.grad, restored.grad);
        assertArrayEquals(new int[]{0xFFFFFFFF, blue, violet}, restored.previewColors());
    }

    @Test public void batteryThresholdColorsRoundTripThroughSixClockDigits() {
        int[] thresholds = {0xFFF34242, 0xFFEEAD32, 0xFF4CB176};
        int[] clock = StatusColorSettingsActivity.remapPresetColors(thresholds, 6, false);
        assertArrayEquals(thresholds, StatusColorSettingsActivity.remapPresetColors(clock, 3, false));
    }
}
