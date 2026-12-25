// 레드스톤 실험 기능의 방향 48가지가 바닐라와 같은 번호·앞뒤옆·바꾸기를 갖는가. 해시는 바닐라 1.21.3 서버의 Orientation 으로 같은 글을 만들어 얻은 값이다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class OrientationTest {

    @Test
    void tableMatchesVanilla() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 48; i++) {
            Orientation o = Orientation.fromIndex(i);
            assertEquals(i, o.index());
            b.append(i).append(o).append(o.side());
            for (int d : o.directions()) b.append(d);
            b.append('h');
            for (int d : o.horizontalDirections()) b.append(d);
            b.append('v');
            for (int d : o.verticalDirections()) b.append(d);
            for (int d = 0; d < 6; d++) {
                b.append(' ').append(o.withFront(d).index()).append(',').append(o.withUp(d).index()).append(',')
                        .append(o.withFrontPreserveUp(d).index()).append(',').append(o.withFrontAdjustSideBias(d).index());
            }
            b.append(' ').append(o.withMirror().index()).append('\n');
        }
        assertEquals(-2030777202, b.toString().hashCode());
    }

    @Test
    void noOrientationWithoutTheExperiment() {
        assertNull(ExperimentalRedstoneUtils.initialOrientation(null, Dir.NORTH, Dir.UP));
        assertNull(ExperimentalRedstoneUtils.withFront(null, Dir.NORTH));
    }
}
