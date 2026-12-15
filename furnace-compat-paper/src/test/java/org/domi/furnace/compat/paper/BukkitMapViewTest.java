package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.map.CraftMapRenderer;
import org.bukkit.craftbukkit.map.CraftMapView;
import org.bukkit.craftbukkit.map.RenderData;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.map.MinecraftFont;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper MapView: 만들기·겉모양 쓰기·그리기 도구 목록·판(canvas)·표식 종류 레지스트리. */
class BukkitMapViewTest {

    @Test
    void createReadWriteAndRenderers() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            assertNull(Bukkit.getMap(12345));
            MapView view = Bukkit.createMap(Bukkit.getWorlds().get(0));
            assertTrue(view.getId() >= 0);
            assertSame(view, Bukkit.getMap(view.getId()));
            assertEquals(MapView.Scale.FAR, view.getScale());
            assertFalse(view.isVirtual());
            assertFalse(view.isLocked());
            assertFalse(view.isTrackingPosition());
            assertEquals(Bukkit.getWorlds().get(0), view.getWorld());

            view.setScale(MapView.Scale.CLOSEST);
            view.setCenterX(1000);
            view.setCenterZ(-2000);
            view.setLocked(true);
            view.setTrackingPosition(true);
            view.setUnlimitedTracking(true);
            assertEquals(MapView.Scale.CLOSEST, view.getScale());
            assertEquals(1000, view.getCenterX());
            assertEquals(-2000, view.getCenterZ());
            assertTrue(view.isLocked() && view.isTrackingPosition() && view.isUnlimitedTracking());
            // 서버 쪽 값과 같다
            var info = org.domi.furnace.compat.nms.NmsChunks.bridge().mapInfo(view.getId());
            assertEquals(1000, info.centerX());
            assertEquals(0, info.scale());
            assertTrue(info.locked());

            // 처음엔 바닐라 그리기 하나, 플러그인 도구를 더하면 가상 지도
            assertEquals(1, view.getRenderers().size());
            assertEquals(CraftMapRenderer.class, view.getRenderers().get(0).getClass());
            boolean[] initialized = {false};
            MapRenderer mine = new MapRenderer() {
                @Override
                public void initialize(MapView map) { initialized[0] = true; }

                @Override
                public void render(MapView map, MapCanvas canvas, org.bukkit.entity.Player player) {
                    canvas.setPixel(3, 4, MapPalette.RED);
                    canvas.getCursors().addCursor(new MapCursor((byte) 10, (byte) 20, (byte) 3, MapCursor.Type.RED_MARKER, true));
                    canvas.getCursors().addCursor(new MapCursor((byte) 1, (byte) 2, (byte) 0, MapCursor.Type.BLUE_MARKER, false));
                }
            };
            view.addRenderer(mine);
            view.addRenderer(mine);   // 같은 것은 한 번만
            assertTrue(initialized[0]);
            assertEquals(2, view.getRenderers().size());
            assertFalse(view.isVirtual());   // 첫째가 바닐라 그리기이므로 아직 아님
            view.removeRenderer(view.getRenderers().get(0));
            assertTrue(view.isVirtual());

            RenderData data = ((CraftMapView) view).render(null);
            assertEquals(MapPalette.RED, data.buffer[4 * 128 + 3]);
            assertEquals(2, data.cursors.size());
            assertEquals(MapCursor.Type.RED_MARKER, data.cursors.get(0).getType());
            assertEquals(1, CraftMapView.toInfos(data.cursors).size());   // 보이는 표식만 보낸다
            assertFalse(view.removeRenderer(null));
        }
    }

    @Test
    void canvasDrawingAndCursorTypes() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            MapView view = Bukkit.createMap(Bukkit.getWorlds().get(0));
            int[] seen = {0};
            view.addRenderer(new MapRenderer() {
                @Override
                public void render(MapView map, MapCanvas canvas, org.bukkit.entity.Player player) {
                    assertEquals(-1, canvas.getPixel(0, 0));
                    canvas.drawText(2, 2, MinecraftFont.Font, "Hi");
                    canvas.setPixel(-1, 0, (byte) 5);   // 범위 밖은 무시
                    assertEquals(0, canvas.getPixel(200, 0));
                    seen[0]++;
                }
            });
            RenderData data = ((CraftMapView) view).render(null);
            assertEquals(1, seen[0]);
            int drawn = 0;
            for (byte b : data.buffer) if (b == MapPalette.DARK_GRAY) drawn++;
            assertTrue(drawn > 10, "글자가 그려진다: " + drawn);

            assertEquals(MapCursor.Type.PLAYER, MapCursor.Type.byValue((byte) 0));
            assertEquals((byte) 9, MapCursor.Type.MONUMENT.getValue());
            assertEquals(NamespacedKey.minecraft("banner_red"), MapCursor.Type.BANNER_RED.getKey());
            assertEquals(35, org.bukkit.Registry.MAP_DECORATION_TYPE.stream().count());
            assertEquals(MapCursor.Type.TRIAL_CHAMBERS, MapCursor.Type.valueOf("MINECRAFT:TRIAL_CHAMBERS"));
        }
    }
}
