// 바닐라 VehicleEntity 에서 배와 광산 수레가 같이 쓰는 규칙(둘은 Entity 를 따로 이어받는다).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.vehicle.VehicleEntity")
final class VehicleRules {

    /** getDimensionChangingDelay: 비어 있어도 10 틱 뒤 포털을 다시 쓴다. */
    static final int DIMENSION_CHANGING_DELAY = 10;

    private VehicleRules() {}

    /** ignoreExplosion: 몹이 낸 폭발은 mobGriefing 이 꺼져 있으면 탈것을 건드리지 않는다. */
    static boolean ignoreExplosion(ChunkLevel level, org.domi.furnace.server.block.Explosion explosion) {
        return explosion.indirectSourceEntity() instanceof Mob && !level.gameRule("mobGriefing");
    }

    /** destroy(item) 의 아이템: 탈것에 붙은 이름을 custom_name 으로 옮긴다. */
    static ItemStack dropWithName(Entity vehicle, String item) {
        ItemStack s = new ItemStack(ItemContext.id("minecraft:item", item.substring(10)), 1);
        return vehicle.hasCustomName() ? ItemTools.with(s, "minecraft:custom_name", vehicle.getCustomName().toJson()) : s;
    }
}
