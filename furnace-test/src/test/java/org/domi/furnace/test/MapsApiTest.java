// 공개 API Maps·MapCanvas: 만들기·칸 칠하기·찾기·지도 아이템, 사람별 그림 걸기·풀기, 한 사람에게 그림 보내기.
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.api.map.MapFrame;
import org.domi.furnace.api.map.MapMarker;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.server.map.MapStore;
import org.junit.jupiter.api.Test;

class MapsApiTest {

    @Test
    void canvasPaintsAndRendersPerViewer() {
        try (var server = FurnaceTestServer.start()) {
            var maps = server.api().maps();
            var canvas = maps.create("minecraft:overworld", 100, -40, 0);
            assertEquals(canvas, maps.get(canvas.id()));
            assertNull(maps.get(canvas.id() + 1000));
            assertEquals(0, canvas.scale());
            assertEquals("minecraft:overworld", canvas.dimension());

            byte red = MapFrame.color(4, 2);
            canvas.setPixel(3, 5, red);
            assertEquals(red, canvas.pixel(3, 5));
            assertEquals(0, canvas.pixel(4, 5));
            assertThrows(IndexOutOfBoundsException.class, () -> canvas.setPixel(128, 0, red));
            assertEquals(Integer.toString(canvas.id()), canvas.item().components().get("minecraft:map_id"));

            byte[] colors = new byte[128 * 128];
            colors[0] = red;
            var frame = new MapFrame(colors, List.of(new MapMarker("minecraft:red_x", 10, -10, 4, null)));
            canvas.setRenderer(viewer -> frame);
            assertNotNull(MapStore.get(canvas.id()).renderer());
            canvas.setRenderer(null);
            assertNull(MapStore.get(canvas.id()).renderer());

            var tp = server.join("Mapper");
            server.tick(2);
            tp.sync();
            canvas.send(tp.player(), frame);
            var pkt = tp.awaitPacket(PacketTypes.Clientbound.MAP_ITEM_DATA, p -> p.mapId() == canvas.id());
            assertEquals(red, pkt.colorPatch().orElseThrow().mapColors()[0]);
            assertEquals("minecraft:red_x", pkt.decorations().orElseThrow().get(0).type());
        }
    }
}
