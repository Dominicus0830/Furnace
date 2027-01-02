// 전리품·발전 과제 EntityPredicate 의 type_specific 값 — 바닐라 EntitySubPredicates 가 읽는 종류별 속성을 엔티티에서 꺼낸다.
// 변종 값은 저장 NBT(saveWithoutId)에서 바닐라 변종 이름으로 바꾼다. 호출은 그 엔티티를 가진 스레드에서 한다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.loot.LootEntity;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

final class LootTypeSpecific {

    private LootTypeSpecific() {}

    private static final String[] AXOLOTL = {"lucy", "wild", "gold", "cyan", "blue"};
    private static final String[] HORSE = {"white", "creamy", "chestnut", "brown", "black", "gray", "dark_brown"};
    private static final String[] LLAMA = {"creamy", "white", "brown", "gray"};
    private static final String[] PARROT = {"red_blue", "blue", "green", "yellow_blue", "gray"};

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
     * 바닐라 Entity.get(DataComponentType) 의 정규 값: custom_name·custom_data 는 모든 엔티티, 변종·색은 종류별. 값은 저장 NBT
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
            case "minecraft:sheep/color": return e instanceof Sheep s ? s.getColor().key() : null;
            case "minecraft:shulker/color": {
                if (!type.equals("minecraft:shulker")) return null;
                int c = nbt(e).getByte("Color");
                return c >= 0 && c < 16 ? DyeColor.byId(c).key() : null;
            }
            case "minecraft:cat/collar": return e instanceof Cat c ? c.getCollarColor().key() : null;
            case "minecraft:wolf/collar": return e instanceof Wolf w ? w.getCollarColor().key() : null;
            case "minecraft:cat/variant": return type.equals("minecraft:cat") ? id(nbt(e).getString("variant")) : null;
            case "minecraft:frog/variant": return type.equals("minecraft:frog") ? id(nbt(e).getString("variant")) : null;
            case "minecraft:wolf/variant": return type.equals("minecraft:wolf") ? id(nbt(e).getString("variant")) : null;
            case "minecraft:wolf/sound_variant": return type.equals("minecraft:wolf") ? id(nbt(e).getString("sound_variant")) : null;
            case "minecraft:cow/variant": return type.equals("minecraft:cow") ? id(nbt(e).getString("variant")) : null;
            case "minecraft:pig/variant": return type.equals("minecraft:pig") ? id(nbt(e).getString("variant")) : null;
            case "minecraft:chicken/variant": return type.equals("minecraft:chicken") ? id(nbt(e).getString("variant")) : null;
            case "minecraft:painting/variant": return type.equals("minecraft:painting") ? id(nbt(e).getString("variant")) : null;
            case "minecraft:villager/variant":
                return type.equals("minecraft:villager") || type.equals("minecraft:zombie_villager")
                        ? id(nbt(e).getCompound("VillagerData").getString("type")) : null;
            case "minecraft:axolotl/variant": return type.equals("minecraft:axolotl") ? byIndex(AXOLOTL, nbt(e).getInt("Variant")) : null;
            case "minecraft:fox/variant": return type.equals("minecraft:fox") ? nbt(e).getString("Type") : null;
            case "minecraft:mooshroom/variant": return type.equals("minecraft:mooshroom") ? nbt(e).getString("Type") : null;
            case "minecraft:horse/variant": return type.equals("minecraft:horse") ? byIndex(HORSE, nbt(e).getInt("Variant") & 255) : null;
            case "minecraft:llama/variant":
                return type.equals("minecraft:llama") || type.equals("minecraft:trader_llama") ? byIndex(LLAMA, nbt(e).getInt("Variant")) : null;
            case "minecraft:parrot/variant": return type.equals("minecraft:parrot") ? byIndex(PARROT, nbt(e).getInt("Variant")) : null;
            case "minecraft:rabbit/variant": return type.equals("minecraft:rabbit") ? rabbit(nbt(e).getInt("RabbitType")) : null;
            case "minecraft:salmon/size": return e instanceof Salmon s ? s.variant() : null;
            case "minecraft:tropical_fish/pattern":
                return type.equals("minecraft:tropical_fish") ? tropical(nbt(e).getInt("Variant")) : null;
            case "minecraft:tropical_fish/base_color":
                return type.equals("minecraft:tropical_fish") ? DyeColor.byId(nbt(e).getInt("Variant") >> 16 & 255).key() : null;
            case "minecraft:tropical_fish/pattern_color":
                return type.equals("minecraft:tropical_fish") ? DyeColor.byId(nbt(e).getInt("Variant") >> 24 & 255).key() : null;
            case "minecraft:potion_contents":
            case "minecraft:potion_duration_scale":
                return e instanceof AreaEffectCloud ? normalized(id, nbt(e).tags().get(id.substring(10))) : null;
            default: return null;
        }
    }

    private static Object normalized(String id, Object value) {
        var t = org.domi.furnace.server.item.DataComponents.byName(id);
        if (value == null || t == null) return null;
        return t.normalize(value);
    }

    private static NbtCompound nbt(Entity e) { return e.saveWithoutId(new NbtCompound()); }

    private static String byIndex(String[] names, int i) { return i >= 0 && i < names.length ? names[i] : null; }

    private static final String[] TROPICAL = {"kob", "sunstreak", "snooper", "dasher", "brinely", "spotty",
            "flopper", "stripey", "glitter", "blockfish", "betty", "clayfish"};

    /** TropicalFish.getPattern(packed): 하위 16비트 = 크기(0 작음, 1 큼) | 무늬 번호 &lt;&lt; 8. */
    private static String tropical(int variant) {
        int packed = variant & 65535, size = packed & 255, index = packed >> 8;
        if (size > 1 || index > 5) return TROPICAL[0];   // Pattern.byId: 모르는 값은 kob
        return TROPICAL[size * 6 + index];
    }

    private static String rabbit(int t) {
        return switch (t) {
            case 0 -> "brown";
            case 1 -> "white";
            case 2 -> "black";
            case 3 -> "white_splotched";
            case 4 -> "gold";
            case 5 -> "salt";
            case 99 -> "evil";
            default -> null;
        };
    }

    private static String id(String s) { return s.isEmpty() ? null : s.contains(":") ? s : "minecraft:" + s; }
}
