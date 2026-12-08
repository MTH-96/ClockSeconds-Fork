package io.github.kelebao.colorosclockseconds.hook;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StatusOutlineMaskTest {
    @Test
    public void onlyAddsTheEdgeAndKeepsTheEmbeddedDigitUncovered() {
        int[] source = {0, 0, 0, 0, 0xC0FFFFFF, 0, 0, 0, 0};
        int[] output = new int[9];
        assertTrue(StatusOutlineMask.stroke(source, output, 3, 3, 0xFFFF0000));
        assertArrayEquals(new int[]{0, 0xC0FF0000, 0, 0xC0FF0000, 0, 0xC0FF0000, 0, 0xC0FF0000, 0},
                output);
    }

    @Test
    public void mediumAndLargeWidthsExtendTwoAndThreePixels() {
        int black = 0xFF000000;
        int[] source = {0, 0, 0, 0xFFFFFFFF, 0, 0, 0};
        int[] output = new int[7];
        assertTrue(StatusOutlineMask.stroke(source, output, 7, 1, black, 2));
        assertArrayEquals(new int[]{0, black, black, 0, black, black, 0}, output);
        assertTrue(StatusOutlineMask.stroke(source, output, 7, 1, black, 3));
        assertArrayEquals(new int[]{black, black, black, 0, black, black, black}, output);
    }

    @Test
    public void doesNotWrapHorizontalEdgesOrOutlineASolidFill() {
        int[] source = {0, 0, 0xFFFFFFFF, 0, 0, 0};
        int[] output = new int[6];
        assertTrue(StatusOutlineMask.stroke(source, output, 3, 2, 0xFF000000));
        assertArrayEquals(new int[]{0, 0xFF000000, 0, 0, 0, 0xFF000000}, output);
        assertFalse(StatusOutlineMask.stroke(new int[]{-1, -1}, new int[2], 2, 1, 0));
    }
}
