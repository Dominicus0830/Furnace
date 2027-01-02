// Paper 엔티티 복사(Entity#saveAsPassenger(tag, false))와 밀림 예외 목록.
package org.domi.furnace.compat.nms;

import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.LivingEntity;

public final class NmsEntityCopies {
    private NmsEntityCopies() {}

    /**
     * Paper includeAll=false 가 적지 않는 칸을 뺀다: 자리·UUID·월드, 걸린 엔티티의 붙은 칸, 벌의 벌집·꽃. 승객도 같다.
     * 속도(Motion)와 방향은 Paper 도 남긴다.
     */
    public static void strip(CompoundTag tag, String type) {
        for (String k : new String[] {"Pos", "UUID", "WorldUUIDLeast", "WorldUUIDMost"}) tag.remove(k);
        switch (type) {
            case "minecraft:item_frame", "minecraft:glow_item_frame", "minecraft:painting", "minecraft:leash_knot" -> {
                for (String k : new String[] {"TileX", "TileY", "TileZ"}) tag.remove(k);
            }
            case "minecraft:bee" -> {
                tag.remove("hive_pos");
                tag.remove("flower_pos");
            }
            default -> { }
        }
        if (tag.get("Passengers") instanceof ListTag list)
            for (int i = 0; i < list.size(); i++) strip(list.getCompoundOrEmpty(i), list.getCompoundOrEmpty(i).getStringOr("id", ""));
    }

    /** 바닐라 {@code LivingEntity#collidableExemptions}(CraftBukkit): 넣고 빼면 서버의 목록이 곧바로 바뀐다. */
    public static Set<UUID> collidableExemptions(LivingEntity self) {
        return ((org.bukkit.entity.LivingEntity) self.getBukkitEntity()).getCollidableExemptions();
    }
}
