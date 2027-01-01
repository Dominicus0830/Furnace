// 바닐라 CompassItem.inventoryTick(LodestoneTracker.tick): 자석석을 따라가는 나침반은 그 자리에 자석석이 없어지면 자리(target)를 잃는다.
package org.domi.furnace.server.item;

import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.poi.PoiTypes;

@VanillaPort("net.minecraft.world.item.component.LodestoneTracker")
public final class LodestoneCompasses {
    private LodestoneCompasses() { }

    private static final String TRACKER = "minecraft:lodestone_tracker";

    /** 자석석 청크가 다른 region 것이면 그 region 에 묻는 간격(틱). */
    private static final int ASK_INTERVAL = 20;

    private static volatile int compassItemId = -1;

    public static boolean isCompass(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        int id = compassItemId;
        if (id < 0) compassItemId = id = ItemContext.id("minecraft:item", "minecraft:compass");
        return s.itemId() == id;
    }

    /** 살펴야 할 자석석 자리: 따라가는 중(tracked)이고 지금 차원의 것. 아니면 null. */
    static Pos trackedPos(ItemStack s, String dimension) {
        if (!(ItemTools.component(s, TRACKER) instanceof Map<?, ?> t) || Boolean.FALSE.equals(t.get("tracked"))) return null;
        if (!(t.get("target") instanceof Map<?, ?> g) || !dimension.equals(g.get("dimension"))) return null;
        Object p = g.get("pos");
        if (p instanceof int[] a && a.length == 3) return new Pos(a[0], a[1], a[2]);
        if (p instanceof List<?> l && l.size() == 3 && l.get(0) instanceof Number x && l.get(1) instanceof Number y && l.get(2) instanceof Number z) {
            return new Pos(x.intValue(), y.intValue(), z.intValue());
        }
        return null;
    }

    /**
     * 인벤토리 한 칸. 청크가 로드돼 있을 때만 자석석이 있는지 본다. 그 청크가 다른 region 것이면 그쪽 스레드에서 보고 결과만 받는다.
     * 플레이어 주인 스레드에서만 부른다.
     */
    public static void tick(Player p, int windowSlot, ItemStack s, ChunkLevel level, World world) {
        if (level == null) return;
        Pos pos = trackedPos(s, p.dimension());
        if (pos == null) return;
        if (!level.isInWorldBounds(pos)) {
            forget(p, windowSlot, s);
        } else if (level.hasChunkAt(pos)) {
            if (!level.poiManager().existsAtPosition(PoiTypes.LODESTONE, pos)) forget(p, windowSlot, s);
        } else if (world != null && level.gameTime() % ASK_INTERVAL == 0 && world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) {
            world.runAt(pos.x(), pos.z(), r -> {
                ChunkLevel there = r.level();
                if (there != null && there.hasChunkAt(pos) && !there.poiManager().existsAtPosition(PoiTypes.LODESTONE, pos)) {
                    p.runOnOwner(() -> forget(p, windowSlot, s));
                }
            });
        }
    }

    private static void forget(Player p, int windowSlot, ItemStack s) {
        p.inventory().replace(windowSlot, s, ItemTools.with(s, TRACKER, Map.of("tracked", true)));
    }
}
