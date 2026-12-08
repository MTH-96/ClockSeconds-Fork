package io.github.kelebao.colorosclockseconds;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class OutlineStyleTest {
    @Test
    public void existingInstallDefaultsToDisabledForAllTargets() {
        assertFalse(OutlineStyle.decode(null).enabled());
        assertEquals(OutlineStyle.DEFAULT, OutlineStyle.decode("broken"));
        for (OutlineStyle.Target target : OutlineStyle.Target.values()) {
            assertEquals(target, OutlineStyle.Target.fromKey(target.key));
        }
    }

    @Test
    public void customColorsRoundTripAndFollowTheBackgroundSignal() {
        OutlineStyle style = new OutlineStyle(true, OutlineStyle.CUSTOM, 0x2255CC, 0xEABB33);
        assertEquals(style, OutlineStyle.decode(style.encode()));
        assertEquals(0xFF2255CC, style.colorFor(0xFFFFFFFF, false));
        assertEquals(0xFFEABB33, style.colorFor(0xFF000000, true));
    }

    @Test
    public void oldSettingsDefaultToOnePixelAndNewWidthRoundTrips() {
        OutlineStyle old = OutlineStyle.decode("1,2,-16777216,-1");
        assertEquals(OutlineStyle.SMALL, old.radius());
        OutlineStyle large = new OutlineStyle(true, OutlineStyle.WHITE, old.darkColor(),
                old.lightColor(), OutlineStyle.LARGE);
        assertEquals(large, OutlineStyle.decode(large.encode()));
    }

    @Test
    public void autoColorContrastsAgainstTheActualFill() {
        assertEquals(0xFFFFFFFF, OutlineStyle.DEFAULT.colorFor(0xFF444444, false));
        assertEquals(0xFF000000, OutlineStyle.DEFAULT.colorFor(0xFFFFCC33, true));
    }
}
