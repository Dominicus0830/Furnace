// 블록 엔티티(구조물 blocks[].nbt) 고침. 각 손잡이는 바닐라 NamedEntityFix 처럼 해당 id 의 블록 엔티티만 고친다.
package org.domi.furnace.server.datafix;

import java.util.Map;
import java.util.function.UnaryOperator;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

final class BlockEntityFixes {
    private BlockEntityFixes() {}

    /** NamedEntityFix: id(이름공간 붙임)가 같을 때만. */
    static UnaryOperator<NbtCompound> named(String id, UnaryOperator<NbtCompound> f) {
        return be -> id.equals(FixUtil.id(be)) ? f.apply(be) : be;
    }

    /** BlockEntityRenameFix: id 바꾸기. */
    static UnaryOperator<NbtCompound> renameId(UnaryOperator<String> f) {
        return be -> {
            String id = FixUtil.str(be, "id");
            if (id != null) {
                String n = f.apply(id);
                if (!n.equals(id)) be.putString("id", n);
            }
            return be;
        };
    }

    // ---- 1458 BlockEntityCustomNameToComponentFix / EntityCustomNameToComponentFix 의 본체

    /** CustomName 문자열 → 평문 컴포넌트 JSON. 빈 문자열이거나 문자열이 아니면 지운다. */
    static NbtCompound customNameToComponent(NbtCompound c) {
        String name = c.tags().get("CustomName") instanceof String s ? s : "";
        if (name.isEmpty()) c.tags().remove("CustomName");
        else c.putString("CustomName", FixUtil.plainText(name));
        return c;
    }

    static NbtCompound customNameExceptCommandBlock(NbtCompound be) {
        return "minecraft:command_block".equals(FixUtil.id(be)) ? be : customNameToComponent(be);
    }

    // ---- 1914 WeaponSmithChestLootTableFix (minecraft:chest)

    static NbtCompound weaponsmithLoot(NbtCompound be) {
        if ("minecraft:chests/village_blacksmith".equals(FixUtil.str(be, "LootTable"))) {
            be.putString("LootTable", "minecraft:chests/village/village_weaponsmith");
        }
        return be;
    }

    // ---- 2501 FurnaceRecipeFix (furnace·blast_furnace·smoker): RecipeLocationN/RecipeAmountN → RecipesUsed{조리법: 개수}

    static NbtCompound furnaceRecipes(NbtCompound be) {
        int size = be.tags().get("RecipesUsedSize") instanceof Number n ? n.intValue() : 0;
        be.tags().remove("RecipesUsedSize");
        NbtCompound used = new NbtCompound();
        for (int i = 0; i < size; i++) {
            String loc = "RecipeLocation" + i, amt = "RecipeAmount" + i;
            int amount = be.tags().get(amt) instanceof Number n ? n.intValue() : 0;
            // 바닐라: 개수가 0 보다 클 때만, 이름은 NamespacedString 으로 읽힐 때(문자열)만 넣는다
            if (amount > 0 && be.tags().get(loc) instanceof String recipe) used.putInt(FixUtil.ns(recipe), amount);
            be.tags().remove(loc);
            be.tags().remove(amt);
        }
        be.put("RecipesUsed", used);   // 바닐라는 비어 있어도 RecipesUsed 를 쓴다
        return be;
    }

    // ---- 1953 OminousBannerBlockEntityRenameFix (minecraft:banner)

    static NbtCompound ominousBannerName(NbtCompound be) {
        String name = FixUtil.str(be, "CustomName");
        if (name != null) {
            be.putString("CustomName", name.replace("\"translate\":\"block.minecraft.illager_banner\"", "\"translate\":\"block.minecraft.ominous_banner\""));
        }
        return be;
    }

    // ---- 2514 BlockEntityUUIDFix (conduit·skull)

    /** replaceUUIDMLTag(target_uuid → Target): target_uuid 는 {M, L} compound. */
    static NbtCompound conduitUuid(NbtCompound be) {
        if (be.tags().get("target_uuid") instanceof NbtCompound t) {
            long m = t.getLong("M"), l = t.getLong("L");
            if (m != 0L && l != 0L) {
                be.tags().remove("target_uuid");
                be.tags().remove("Target");
                be.tags().put("Target", FixUtil.uuidInts(m, l));
            }
        }
        return be;
    }

    static NbtCompound skullUuid(NbtCompound be) {
        if (!be.contains("Owner")) return be;
        Object owner = be.tags().remove("Owner");
        if (owner instanceof NbtCompound o) FixUtil.uuidFromString(o, "Id", "Id");
        be.tags().remove("SkullOwner");
        be.tags().put("SkullOwner", owner);
        return be;
    }

    // ---- 2518 JigsawPropertiesFix (minecraft:jigsaw)

    static NbtCompound jigsawProperties(NbtCompound be) {
        String attach = be.tags().get("attachement_type") instanceof String s ? s : "minecraft:empty";
        String pool = be.tags().get("target_pool") instanceof String s ? s : "minecraft:empty";
        be.putString("name", attach);
        be.putString("target", attach);
        be.tags().remove("attachement_type");
        be.putString("pool", pool);
        be.tags().remove("target_pool");
        return be;
    }

    // ---- 2831 UntaggedSpawnerFix (minecraft:mob_spawner·spawner_minecart 의 생성 자료)

    static NbtCompound untaggedSpawner(NbtCompound c) {
        if (c.tags().get("SpawnData") instanceof NbtCompound data) {
            NbtCompound wrapped = new NbtCompound();
            wrapped.putCompound("entity", data);
            c.putCompound("SpawnData", wrapped);
        }
        if (c.tags().get("SpawnPotentials") instanceof NbtList list) {
            NbtList out = new NbtList(NbtIo.TAG_COMPOUND);
            for (Object o : list.items()) {
                if (!(o instanceof NbtCompound e)) continue;
                int weight = e.containsNumber("Weight") ? ((Number) e.tags().get("Weight")).intValue() : 1;
                NbtCompound data = new NbtCompound();
                if (e.tags().get("Entity") instanceof NbtCompound ent) data.putCompound("entity", ent);
                for (Map.Entry<String, Object> kv : e.tags().entrySet()) {
                    if (!kv.getKey().equals("Weight") && !kv.getKey().equals("Entity")) data.put(kv.getKey(), kv.getValue());
                }
                NbtCompound entry = new NbtCompound();
                entry.putCompound("data", data);
                entry.putInt("weight", weight);
                out.add(entry);
            }
            c.putList("SpawnPotentials", out);
        }
        return c;
    }

    // ---- 3097 FilteredSignsFix (minecraft:sign)

    static NbtCompound removeFilteredSignText(NbtCompound be) {
        for (int i = 1; i <= 4; i++) be.tags().remove("FilteredText" + i);
        return be;
    }

    // ---- 3438 EntityBrushableBlockFieldsRenameFix (minecraft:brushable_block)

    static NbtCompound brushableFields(NbtCompound be) {
        FixUtil.rename(be, "loot_table", "LootTable");
        FixUtil.rename(be, "loot_table_seed", "LootTableSeed");
        return be;
    }

    // ---- 3439 BlockEntitySignDoubleSidedEditableTextFix (sign·hanging_sign)

    static NbtCompound signDoubleSided(NbtCompound be) {
        NbtCompound front = new NbtCompound();
        front.putList("messages", signLines(be, "Text"));
        front.putList("filtered_messages", signLines(be, "FilteredText"));
        front.put("color", be.contains("Color") ? be.tags().get("Color") : "black");
        front.put("has_glowing_text", be.contains("GlowingText") ? be.tags().get("GlowingText") : (byte) 0);
        NbtCompound back = new NbtCompound(), none = new NbtCompound();
        back.putList("messages", signLines(none, "Text"));
        back.putList("filtered_messages", signLines(none, "Text"));
        back.putString("color", "black");
        back.putBoolean("has_glowing_text", false);
        be.putCompound("front_text", front);
        be.putCompound("back_text", back);
        return be;
    }

    /** 네 줄(없는 줄은 빈 글). */
    private static NbtList signLines(NbtCompound be, String prefix) {
        NbtList out = new NbtList(NbtIo.TAG_STRING);
        for (int i = 1; i <= 4; i++) {
            Object line = be.tags().get(prefix + i);
            out.add(line != null ? line : FixUtil.plainText(""));
        }
        return out;
    }

    // ---- 3448 DecoratedPotFieldRenameFix (스키마 필드 이름 shards → sherds)

    static NbtCompound decoratedPotFields(NbtCompound be) {
        FixUtil.rename(be, "shards", "sherds");
        return be;
    }

}
