// 전리품·발전 과제 EntityPredicate 의 type_specific 값 — 바닐라 EntitySubPredicates 가 읽는 종류별 속성을 엔티티에서 꺼낸다.
// 변종 값은 저장 NBT(saveWithoutId)에서 바닐라 변종 이름으로 바꾼다. 호출은 그 엔티티를 가진 스레드에서 한다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.loot.LootEntity;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

final class LootTypeSpecific {

    private LootTypeSpecific() {}

    /** 엔티티 종류별 값. 그 종류에 없는 키면 null(조건은 거짓). */
    static Object of(Entity e, String key) {
        switch (key) {
            case "size":
                return e instanceof Slime s ? (Object) s.getSize() : null;
            case "is_captain":
                return e instanceof Raider r ? (Object) r.isCaptain() : null;
            case "has_raid":
                return e instanceof Raider r ? (Object) r.hasRaid() : null;
            case "blocks_set_on_fire":
                return e instanceof LightningBolt b ? (Object) b.blocksSetOnFire() : null;
            case "entity_struck": {
                if (!(e instanceof LightningBolt b)) return null;
                List<LootEntity> out = new ArrayList<>();
                for (Rider r : b.hitEntities()) out.add(LootEntities.of(r));
                return out;
            }
            case "sheared":
                return e instanceof Sheep s ? (Object) s.isSheared() : null;
            default:
                return null;
        }
    }

    /**
     * 바닐라 Entity.get(DataComponentType) 의 정규 값: custom_name·custom_data 는 모든 엔티티, 셜커 색·그림·주민 변종(나머지 종류는 ImplicitComponents). 값은 저장 NBT
     * (saveWithoutId)에서 읽는다. 그 종류가 내주지 않는 컴포넌트는 null.
     */
    static Object component(Entity e, String id) {
        if (id.equals("minecraft:custom_name")) {
            return e.hasCustomName() ? org.domi.furnace.server.item.Codecs.textValue(e.getCustomName()) : null;
        }
        String type = e.typeName();
        switch (id) {
            case "minecraft:custom_data": {
                Object data = nbt(e).tags().get("data");
                return data instanceof NbtCompound c ? c : new NbtCompound();
            }
            case "minecraft:shulker/color": {
                if (!type.equals("minecraft:shulker")) return null;
                int c = nbt(e).getByte("Color");
                return c >= 0 && c < 16 ? DyeColor.byId(c).key() : null;
            }
            case "minecraft:painting/variant": return type.equals("minecraft:painting") ? id(nbt(e).getString("variant")) : null;
            case "minecraft:villager/variant":
                return type.equals("minecraft:villager") || type.equals("minecraft:zombie_villager")
                        ? id(nbt(e).getCompound("VillagerData").getString("type")) : null;
            default: return null;
        }
    }

    private static NbtCompound nbt(Entity e) { return e.saveWithoutId(new NbtCompound()); }

    private static String id(String s) { return s.isEmpty() ? null : s.contains(":") ? s : "minecraft:" + s; }
}
