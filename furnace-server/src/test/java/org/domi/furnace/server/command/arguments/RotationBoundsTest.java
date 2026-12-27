// 선택자 x_rotation=·y_rotation= 범위(바닐라 WrappedMinMaxBounds): 각도를 접고, 뒤바뀐 범위는 경계를 넘는다.
package org.domi.furnace.server.command.arguments;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.junit.jupiter.api.Test;

class RotationBoundsTest {

    private static MinMaxBounds b(String s) throws Exception {
        return MinMaxBounds.fromReaderDegrees(new StringReader(s));
    }

    @Test
    void swappedRangeCrossesTheSeam() throws Exception {
        MinMaxBounds r = b("170..-170");
        assertTrue(r.matchesDegrees(180));
        assertTrue(r.matchesDegrees(-175));
        assertTrue(r.matchesDegrees(175));
        assertFalse(r.matchesDegrees(0));
        assertFalse(r.matchesDegrees(90));
    }

    @Test
    void valuesAreWrapped() throws Exception {
        assertTrue(b("-10..10").matchesDegrees(350));
        assertTrue(b("350..370").matchesDegrees(-5));
        assertTrue(b("45").matchesDegrees(405));
        // 열린 끝은 0도와 359도(-1도)다
        assertFalse(b("..30.5").matchesDegrees(-170));
        assertTrue(b("..30.5").matchesDegrees(0));
        assertFalse(b("..30.5").matchesDegrees(31));
        assertTrue(b("30..").matchesDegrees(-170));
        assertTrue(b("30..").matchesDegrees(-1));
        assertFalse(b("30..").matchesDegrees(-0.5));
        assertFalse(b("30..").matchesDegrees(29));
        assertTrue(b("-30..").matchesDegrees(-1));
        assertFalse(b("-30..").matchesDegrees(0));
    }

    @Test
    void errorPositions() {
        CommandSyntaxException bad = assertThrows(CommandSyntaxException.class, () -> b("1-2..3"));
        assertEquals(3, bad.getCursor(), "수를 못 읽으면 읽던 자리");
        assertEquals(0, assertThrows(CommandSyntaxException.class, () -> b("..")).getCursor());
    }

    @Test
    void intRangesStillRejectSwapped() {
        assertThrows(Exception.class, () -> MinMaxBounds.fromReader(new StringReader("5..1"), true));
    }
}
