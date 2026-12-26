package org.bukkit.craftbukkit.map;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapCursorCollection;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Paper CraftMapRenderer: CraftBukkit 이 지도마다 처음 두는 바닐라 그리기. 지도 색과 표식을 그대로 판에 옮긴다.
 * 플러그인이 이 클래스로 "바닐라 지도인가"를 가른다(그리기 도구가 이것 하나뿐이면 바닐라).
 */
public class CraftMapRenderer extends MapRenderer {

    private final MapItemSavedData worldMap;

    public CraftMapRenderer(CraftMapView mapView, MapItemSavedData worldMap) {
        super(false);
        this.worldMap = worldMap;
    }

    @Override
    public void render(MapView map, MapCanvas canvas, Player player) {
        // 색: 서버 지도 배열(같은 배열)에서 판으로
        for (int x = 0; x < 128; ++x) {
            for (int y = 0; y < 128; ++y) {
                canvas.setPixel(x, y, worldMap.colors[y * 128 + x]);
            }
        }
        // 표식
        MapCursorCollection cursors = canvas.getCursors();
        while (cursors.size() > 0) {
            cursors.removeCursor(cursors.getCursor(0));
        }
        for (var e : org.domi.furnace.compat.nms.NmsChunks.bridge().mapDecorations(worldMap.furnaceId()).entrySet()) {
            Player other = Bukkit.getPlayerExact(e.getKey());
            if (other != null && !player.canSee(other)) continue;
            var d = e.getValue();
            Component caption = d.caption() == null ? null : org.domi.furnace.compat.paper.AdventureBridge.component(d.caption());
            cursors.addCursor(new MapCursor(d.x(), d.y(), (byte) (d.direction() & 15), org.domi.furnace.compat.paper.MapCursors.fromName(d.type()), true, caption));
        }
    }
}
