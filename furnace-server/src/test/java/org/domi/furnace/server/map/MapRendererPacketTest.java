// 플러그인 그리기 도구가 있는 지도의 갱신 패킷(Paper HoldingPlayer.nextUpdatePacket 의 비바닐라 가지) — 보는 사람 그림에서 색 조각·표식을 만든다.
package org.domi.furnace.server.map;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.server.net.protocol.play.MapItemData;
import org.junit.jupiter.api.Test;

class MapRendererPacketTest {

    @Test
    void renderedPacketsFollowPaperSchedule() {
        MapData d = MapData.createFresh(0, 0, (byte) 0, true, false, MapData.OVERWORLD);
        byte[] picture = new byte[128 * 128];
        picture[5 * 128 + 6] = 42;
        int[] calls = {0};
        var deco = new MapData.Decoration(MapDecorationType.RED_MARKER, (byte) 1, (byte) 2, (byte) 3, null);
        d.renderer(v -> {
            calls[0]++;
            return new MapData.Rendered(picture, List.of(deco));
        });
        MapPacketTest.Viewer v = new MapPacketTest.Viewer();
        d.holding(v);

        // 처음: 전체 그림 + 표식 (틱 0)
        MapItemData first = d.getUpdatePacket(9, v);
        assertEquals(128, first.patch().width());
        assertEquals(42, first.patch().colors()[5 * 128 + 6]);
        assertEquals(1, first.decorations().size());
        assertEquals(MapDecorationType.RED_MARKER, first.decorations().get(0).type());
        assertEquals(1, calls[0]);

        // 바뀐 색이 없고 5틱 때도 아니면 그리지도 않는다(틱 1..4)
        for (int i = 1; i <= 4; i++) assertNull(d.getUpdatePacket(9, v), "확인 " + i);
        assertEquals(1, calls[0], "그리기 도구를 부르지 않는다");

        // 5번째 확인(틱 5)에는 색이 그대로여도 표식을 다시 보낸다(바닐라 지도와 달리 더럽지 않아도)
        MapItemData fifth = d.getUpdatePacket(9, v);
        assertNull(fifth.patch());
        assertEquals(1, fifth.decorations().size());
        assertEquals(2, calls[0]);

        // 색이 더러워지면 다음 확인에서 바뀐 사각형만(그림은 그리기 도구가 준 것에서)
        picture[7 * 128 + 9] = 17;
        d.setColor(9, 7, (byte) 1);
        MapItemData dirty = d.getUpdatePacket(9, v);
        assertEquals(9, dirty.patch().startX());
        assertEquals(7, dirty.patch().startY());
        assertEquals(1, dirty.patch().width());
        assertEquals(17, dirty.patch().colors()[0]);
        assertNull(dirty.decorations());

        // 그리기 도구를 떼면 바닐라 그림으로 돌아간다
        d.renderer(null);
        d.holding(new MapPacketTest.Viewer());
        assertNull(d.renderer());
    }

    @Test
    void updateChangesLookWithoutMarkingSaved() {
        MapData d = MapData.createFresh(0, 0, (byte) 2, false, false, MapData.OVERWORLD);
        d.setDirty(false);
        d.update(500, -500, MapData.THE_NETHER, (byte) 0, true, true, true);
        assertEquals(500, d.centerX());
        assertEquals(-500, d.centerZ());
        assertEquals(MapData.THE_NETHER, d.dimension());
        assertEquals(0, d.scale());
        assertTrue(d.trackingPosition() && d.unlimitedTracking() && d.locked());
        assertFalse(d.isDirty(), "Paper MapView 쓰기는 저장 표시를 하지 않는다");
    }
}
