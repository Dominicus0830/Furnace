// 액자 속 지도를 여럿이 볼 때 사라진 사람 훑기를 건너뛰는 길(MapItems.tickFrame 이 쓰는 scanRemoved)이, 부를 때마다 모두 훑는
// 바닐라 순서와 같은 패킷·같은 든 사람 목록·같은 표식을 내는지 무작위 장면으로 본다. 찾은 칸 기억(findMap)도 함께.
package org.domi.furnace.server.map;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.Predicate;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.protocol.play.MapItemData;
import org.junit.jupiter.api.Test;

class MapCrowdIdentityTest {

    private static final class Viewer extends MapPacketTest.Viewer {
        boolean gone, holding;

        @Override public boolean removed() { return gone; }

        @Override public boolean holdsMap(Predicate<ItemStack> p) { return holding; }
    }

    @Test
    void skippingTheRemovedScanSendsTheSamePackets() {
        for (int seed = 0; seed < 60; seed++) assertEquals(run(seed, true), run(seed, false), "seed " + seed);
    }

    private static List<String> run(int seed, boolean chained) {
        SplittableRandom r = new SplittableRandom(seed);
        MapData d = MapData.createFresh(0, 0, (byte) 0, true, false, MapData.OVERWORLD);
        List<Viewer> all = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Viewer v = new Viewer();
            v.name = "P" + i;
            all.add(v);
        }
        List<String> out = new ArrayList<>();
        ItemStack stack = new ItemStack(1, 1);
        for (int t = 0; t < 80; t++) {
            for (Viewer v : all) {
                if (r.nextInt(12) == 0) v.holding = !v.holding;
                if (r.nextInt(25) == 0) v.gone = !v.gone;
                v.x = r.nextInt(-90, 90);
                v.z = r.nextInt(-90, 90);
            }
            for (int f = 0; f < 3; f++) {
                MapData.Frame frame = new MapData.Frame(f * 5, 60, 3, 90, 100 + f);
                boolean scan = true;
                for (Viewer v : all) {
                    if (r.nextInt(5) == 0) continue;   // 이 액자를 안 보는 사람
                    if (chained) scan = d.tickCarriedBy(v, stack, 1, frame, 0L, Map.of(), scan);
                    else d.tickCarriedBy(v, stack, 1, frame, 0L, Map.of());
                    record(out, d, v);
                }
            }
            for (Viewer v : all) {
                if (!v.holding || v.gone) continue;
                d.tickCarriedBy(v, stack, 1, null, 0L, Map.of());
                if (r.nextInt(3) == 0) d.updateColor(r.nextInt(128), r.nextInt(128), (byte) r.nextInt(100));
                record(out, d, v);
            }
            StringBuilder names = new StringBuilder();
            for (MapData.Viewer v : d.carriers()) names.append(v.name()).append(' ');
            out.add(names + "|" + d.decorations().keySet() + "|" + d.trackedDecorationCount());
        }
        return out;
    }

    private static void record(List<String> out, MapData d, Viewer v) {
        MapItemData p = d.getUpdatePacket(1, v);
        out.add(v.name + "=" + (p == null ? "-" : MapPacketTest.hex(p).hashCode()));
    }
}
