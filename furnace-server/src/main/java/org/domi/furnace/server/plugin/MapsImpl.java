// 공개 API Maps·MapCanvas: 다리(mapCreate·mapColors·mapSetRenderer·mapSend)와 같은 서버 지도 저장소(MapStore)를 쓴다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.map.MapCanvas;
import org.domi.furnace.api.map.MapFrame;
import org.domi.furnace.api.map.MapMarker;
import org.domi.furnace.api.map.Maps;
import org.domi.furnace.server.map.MapData;
import org.domi.furnace.server.map.MapDecorationType;
import org.domi.furnace.server.map.MapStore;
import org.domi.furnace.server.net.protocol.play.MapItemData;

final class MapsImpl implements Maps {
    private final PluginHost host;

    MapsImpl(PluginHost host) { this.host = host; }

    @Override
    public MapCanvas create(String dimension, int x, int z, int scale) {
        Objects.requireNonNull(dimension, "dimension");
        if (scale < 0 || scale > 4) throw new IllegalArgumentException("scale must be 0..4: " + scale);
        var data = MapData.createFresh(x, z, (byte) scale, false, false, dimension);
        int id = MapStore.nextId();
        MapStore.put(id, data);
        return new Canvas(id);
    }

    @Override
    public MapCanvas get(int id) { return MapStore.get(id) == null ? null : new Canvas(id); }

    private static ArrayList<MapData.Decoration> decorations(java.util.List<MapMarker> markers) {
        var out = new ArrayList<MapData.Decoration>(markers.size());
        for (var m : markers) {
            out.add(new MapData.Decoration(MapDecorationType.byName(m.type()), (byte) m.x(), (byte) m.y(), (byte) m.direction(), m.caption()));
        }
        return out;
    }

    private final class Canvas implements MapCanvas {
        private final int id;

        Canvas(int id) { this.id = id; }

        private MapData data() {
            var d = MapStore.get(id);
            if (d == null) throw new IllegalStateException("map " + id + " is gone");
            return d;
        }

        @Override public int id() { return id; }
        @Override public int centerX() { return data().centerX(); }
        @Override public int centerZ() { return data().centerZ(); }
        @Override public String dimension() { return data().dimension(); }
        @Override public int scale() { return data().scale(); }
        @Override public boolean locked() { return data().locked(); }

        @Override
        public byte pixel(int x, int y) {
            check(x, y);
            return data().color(x, y);
        }

        @Override
        public void setPixel(int x, int y, byte color) {
            check(x, y);
            data().updateColor(x, y, color);
        }

        @Override
        public void setRenderer(PlayerMapRenderer renderer) {
            var d = data();
            if (renderer == null) {
                d.renderer(null);
                return;
            }
            d.renderer(viewer -> {
                MapFrame f = renderer.render(host.player((org.domi.furnace.server.entity.Player) viewer));
                return new MapData.Rendered(f.colors(), decorations(f.markers()));
            });
        }

        @Override
        public void send(Player viewer, MapFrame frame) {
            if (!(viewer instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + viewer);
            var p = ph.handle();
            if (p.isDetached() || p.inventoryHost() == null) return;
            var d = data();
            p.send(new MapItemData(id, d.scale(), d.locked(), decorations(frame.markers()), new MapItemData.Patch(0, 0, 128, 128, frame.colors().clone())));
        }

        private static void check(int x, int y) {
            if (x < 0 || x >= MapFrame.SIZE || y < 0 || y >= MapFrame.SIZE) throw new IndexOutOfBoundsException("pixel " + x + ", " + y);
        }

        @Override public boolean equals(Object o) { return o instanceof Canvas c && c.id == id; }
        @Override public int hashCode() { return id; }
        @Override public String toString() { return "MapCanvas[" + id + "]"; }
    }
}
