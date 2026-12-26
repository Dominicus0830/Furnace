// 바닐라 1.20.1 CompassItem.inventoryTick: 자석석을 따라가는 나침반은 그 자리에 자석석이 없어지면 자리(LodestonePos)를 잃는다.
package org.domi.furnace.server.item;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.poi.PoiTypes;

@VanillaPort("net.minecraft.world.item.CompassItem")
public final class LodestoneCompasses {
    private LodestoneCompasses() { }

    /** 자석석 청크가 다른 region 것이면 그 region 에 묻는 간격(틱). */
    private static final int ASK_INTERVAL = 20;

    private static volatile int compassItemId = -1;

    public static boolean isCompass(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        int id = compassItemId;
        if (id < 0) compassItemId = id = ItemContext.id("minecraft:item", "minecraft:compass");
        return s.itemId() == id;
    }

    /** 살펴야 할 자석석 자리: 따라가는 중(LodestoneTracked 가 없거나 참)이고 지금 차원의 것. 아니면 null. */
    static Pos trackedPos(ItemStack s, String dimension) {
        if (!s.tag().present() || !s.tag().contains("LodestonePos")) return null;
        if (s.tag().contains("LodestoneTracked") && !s.tag().getBoolean("LodestoneTracked")) return null;
        ResourceId d = ResourceId.tryParse(s.tag().getString("LodestoneDimension"));
        if (d == null || !d.toString().equals(dimension)) return null;
        NbtCompound p = s.tag().element("LodestonePos");
        if (p == null) p = new NbtCompound();   // 바닐라 getCompound: 다른 형이면 빈 태그(0, 0, 0)
        return new Pos(p.getInt("X"), p.getInt("Y"), p.getInt("Z"));
    }

    /**
     * 인벤토리 한 칸. Paper 처럼 청크가 로드돼 있을 때만 자석석이 있는지 본다. 그 청크가 다른 region 것이면 그쪽 스레드에서 보고 결과만 받는다.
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

    private static void forget(Player p, int windowSlot, ItemStack s) { p.inventory().replace(windowSlot, s, s.withoutTagKey("LodestonePos")); }
}
