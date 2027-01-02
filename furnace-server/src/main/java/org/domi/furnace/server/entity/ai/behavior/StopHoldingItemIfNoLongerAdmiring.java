// 바닐라 StopHoldingItemIfNoLongerAdmiring: 감상이 끝났는데 반대손에 물건이 있으면 내려놓는다(막는 아이템 blocks_attacks 는 제외).
package org.domi.furnace.server.entity.ai.behavior;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.Piglin;
import org.domi.furnace.server.entity.PiglinAi;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.item.ItemTools;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.piglin.StopHoldingItemIfNoLongerAdmiring")
public final class StopHoldingItemIfNoLongerAdmiring {
    private StopHoldingItemIfNoLongerAdmiring() {}

    public static OneShot<Piglin> create() {
        return new OneShot<>() {
            @Override
            protected boolean trigger(ChunkLevel level, Piglin piglin, long gameTime) {
                if (!absent(piglin, MemoryModuleType.ADMIRING_ITEM)) return false;
                var off = piglin.getItemBySlot(EquipmentSlot.OFFHAND);
                if (!off.isEmpty() && ItemTools.component(off, "minecraft:blocks_attacks") == null) {
                    PiglinAi.stopHoldingOffHandItem(piglin, true);
                    return true;
                }
                return false;
            }
        };
    }
}
