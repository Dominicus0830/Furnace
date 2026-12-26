// 아이템 묶음 {id, Count, tag} 고침(이름·마법 부여·설명·능력치).
package org.domi.furnace.server.datafix;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;

final class ItemStackFixes {
    private ItemStackFixes() {}

    // ---- V705 아이템 훅: tag 시대 아이템을 읽을 때 BlockEntityTag·EntityTag 에 id 를 넣는다(쓸 때 지우지 않는다)

    private static final String ITEM_TO_BLOCK_ENTITY =
        "furnace lit_furnace=furnace chest trapped_chest=chest ender_chest jukebox dispenser dropper sign mob_spawner " +
        "spawner=mob_spawner noteblock brewing_stand enhanting_table=enchanting_table command_block beacon skull " +
        "daylight_detector hopper banner flower_pot repeating_command_block=command_block " +
        "chain_command_block=command_block shulker_box white_shulker_box=shulker_box orange_shulker_box=shulker_box " +
        "magenta_shulker_box=shulker_box light_blue_shulker_box=shulker_box yellow_shulker_box=shulker_box " +
        "lime_shulker_box=shulker_box pink_shulker_box=shulker_box gray_shulker_box=shulker_box " +
        "silver_shulker_box=shulker_box cyan_shulker_box=shulker_box purple_shulker_box=shulker_box " +
        "blue_shulker_box=shulker_box brown_shulker_box=shulker_box green_shulker_box=shulker_box " +
        "red_shulker_box=shulker_box black_shulker_box=shulker_box bed light_gray_shulker_box=shulker_box banner " +
        "white_banner=banner orange_banner=banner magenta_banner=banner light_blue_banner=banner yellow_banner=banner " +
        "lime_banner=banner pink_banner=banner gray_banner=banner silver_banner=banner light_gray_banner=banner " +
        "cyan_banner=banner purple_banner=banner blue_banner=banner brown_banner=banner green_banner=banner " +
        "red_banner=banner black_banner=banner standing_sign=sign wall_sign=sign piston_head=piston " +
        "daylight_detector_inverted=daylight_detector unpowered_comparator=comparator powered_comparator=comparator " +
        "wall_banner=banner standing_banner=banner structure_block end_portal end_gateway sign shield=banner " +
        "white_bed=bed orange_bed=bed magenta_bed=bed light_blue_bed=bed yellow_bed=bed lime_bed=bed pink_bed=bed " +
        "gray_bed=bed silver_bed=bed light_gray_bed=bed cyan_bed=bed purple_bed=bed blue_bed=bed brown_bed=bed " +
        "green_bed=bed red_bed=bed black_bed=bed oak_sign=sign spruce_sign=sign birch_sign=sign jungle_sign=sign " +
        "acacia_sign=sign dark_oak_sign=sign crimson_sign=sign warped_sign=sign skeleton_skull=skull " +
        "wither_skeleton_skull=skull zombie_head=skull player_head=skull creeper_head=skull dragon_head=skull barrel " +
        "conduit smoker blast_furnace lectern bell jigsaw campfire bee_nest=beehive beehive sculk_sensor decorated_pot";
    private static final String ITEM_TO_ENTITY =
        "armor_stand painting allay_spawn_egg=allay axolotl_spawn_egg=axolotl " +
        "bat_spawn_egg=bat bee_spawn_egg=bee blaze_spawn_egg=blaze " +
        "cat_spawn_egg=cat camel_spawn_egg=camel cave_spider_spawn_egg=cave_spider chicken_spawn_egg=chicken " +
        "cod_spawn_egg=cod cow_spawn_egg=cow creeper_spawn_egg=creeper dolphin_spawn_egg=dolphin " +
        "donkey_spawn_egg=donkey drowned_spawn_egg=drowned elder_guardian_spawn_egg=elder_guardian " +
        "ender_dragon_spawn_egg=ender_dragon enderman_spawn_egg=enderman endermite_spawn_egg=endermite " +
        "evoker_spawn_egg=evoker fox_spawn_egg=fox frog_spawn_egg=frog ghast_spawn_egg=ghast " +
        "glow_squid_spawn_egg=glow_squid goat_spawn_egg=goat guardian_spawn_egg=guardian hoglin_spawn_egg=hoglin " +
        "horse_spawn_egg=horse husk_spawn_egg=husk iron_golem_spawn_egg=iron_golem llama_spawn_egg=llama " +
        "magma_cube_spawn_egg=magma_cube mooshroom_spawn_egg=mooshroom mule_spawn_egg=mule ocelot_spawn_egg=ocelot " +
        "panda_spawn_egg=panda parrot_spawn_egg=parrot phantom_spawn_egg=phantom pig_spawn_egg=pig " +
        "piglin_spawn_egg=piglin piglin_brute_spawn_egg=piglin_brute pillager_spawn_egg=pillager " +
        "polar_bear_spawn_egg=polar_bear pufferfish_spawn_egg=pufferfish rabbit_spawn_egg=rabbit " +
        "ravager_spawn_egg=ravager salmon_spawn_egg=salmon sheep_spawn_egg=sheep shulker_spawn_egg=shulker " +
        "silverfish_spawn_egg=silverfish skeleton_spawn_egg=skeleton skeleton_horse_spawn_egg=skeleton_horse " +
        "slime_spawn_egg=slime sniffer_spawn_egg=sniffer snow_golem_spawn_egg=snow_golem spider_spawn_egg=spider " +
        "squid_spawn_egg=squid stray_spawn_egg=stray strider_spawn_egg=strider tadpole_spawn_egg=tadpole " +
        "trader_llama_spawn_egg=trader_llama tropical_fish_spawn_egg=tropical_fish turtle_spawn_egg=turtle " +
        "vex_spawn_egg=vex villager_spawn_egg=villager vindicator_spawn_egg=vindicator " +
        "wandering_trader_spawn_egg=wandering_trader warden_spawn_egg=warden witch_spawn_egg=witch " +
        "wither_spawn_egg=wither wither_skeleton_spawn_egg=wither_skeleton wolf_spawn_egg=wolf zoglin_spawn_egg=zoglin " +
        "zombie_spawn_egg=zombie zombie_horse_spawn_egg=zombie_horse zombie_villager_spawn_egg=zombie_villager " +
        "zombified_piglin_spawn_egg=zombified_piglin item_frame boat oak_boat=boat oak_chest_boat=chest_boat " +
        "spruce_boat=boat spruce_chest_boat=chest_boat birch_boat=boat birch_chest_boat=chest_boat jungle_boat=boat " +
        "jungle_chest_boat=chest_boat acacia_boat=boat acacia_chest_boat=chest_boat cherry_boat=boat " +
        "cherry_chest_boat=chest_boat dark_oak_boat=boat dark_oak_chest_boat=chest_boat mangrove_boat=boat " +
        "mangrove_chest_boat=chest_boat bamboo_raft=boat bamboo_chest_raft=chest_boat minecart chest_minecart " +
        "furnace_minecart tnt_minecart hopper_minecart";

    private static final Map<String, String> BE_HOOK = parse(ITEM_TO_BLOCK_ENTITY);
    private static final Map<String, String> ENTITY_HOOK = parse(ITEM_TO_ENTITY);

    private static Map<String, String> parse(String s) {
        Map<String, String> m = new HashMap<>();
        for (String e : s.split(" ")) {
            int i = e.indexOf('=');
            String k = i < 0 ? e : e.substring(0, i), v = i < 0 ? e : e.substring(i + 1);
            m.put("minecraft:" + k, "minecraft:" + v);
        }
        return m;
    }

    /** V705 addNames 훅. BlockEntityTag 는 알려진 아이템이면 id 를 덮어쓰고, EntityTag 는 id 가 없을 때만 넣는다. */
    static void addNames(NbtCompound item) {
        if (!(item.tags().get("tag") instanceof NbtCompound tag)) return;
        String itemId = item.tags().get("id") instanceof String s ? FixUtil.ns(s) : "minecraft:air";
        if (tag.tags().get("BlockEntityTag") instanceof NbtCompound be && !"minecraft:air".equals(itemId)) {
            String beId = BE_HOOK.get(itemId);
            if (beId != null) be.putString("id", beId);
        }
        if (tag.tags().get("EntityTag") instanceof NbtCompound et && !et.contains("id")) {
            String entId = ENTITY_HOOK.get(item.tags().get("id") instanceof String s ? FixUtil.ns(s) : "");
            if (entId != null) et.putString("id", entId);
        }
    }

    // ---- 이름 바꾸기(ItemRenameFix)

    static UnaryOperator<NbtCompound> rename(UnaryOperator<String> f) {
        return item -> {
            String id = FixUtil.str(item, "id");
            if (id != null) {
                String n = f.apply(id);
                if (!n.equals(id)) item.putString("id", n);
            }
            return item;
        };
    }

    /** tag 가 있으면 tag 를 고친다. */
    static UnaryOperator<NbtCompound> tag(UnaryOperator<NbtCompound> f) {
        return item -> {
            if (item.tags().get("tag") instanceof NbtCompound t) item.put("tag", f.apply(t));
            return item;
        };
    }

    /** ItemStackTagFix: 아이템 id 가 맞고 tag 가 있을 때만. */
    static UnaryOperator<NbtCompound> tagIf(Set<String> ids, UnaryOperator<NbtCompound> f) {
        return item -> ids.contains(FixUtil.id(item)) ? tag(f).apply(item) : item;
    }

    // ---- 1458 ItemCustomNameToComponentFix

    static NbtCompound customName(NbtCompound tag) {
        if (tag.tags().get("display") instanceof NbtCompound d && d.tags().get("Name") instanceof String name) {
            d.putString("Name", FixUtil.plainText(name));
        }
        return tag;
    }

    // ---- 1494 ItemStackEnchantmentNamesFix

    private static final Map<Integer, String> ENCHANT_IDS = Map.ofEntries(
        Map.entry(0, "minecraft:protection"), Map.entry(1, "minecraft:fire_protection"), Map.entry(2, "minecraft:feather_falling"),
        Map.entry(3, "minecraft:blast_protection"), Map.entry(4, "minecraft:projectile_protection"), Map.entry(5, "minecraft:respiration"),
        Map.entry(6, "minecraft:aqua_affinity"), Map.entry(7, "minecraft:thorns"), Map.entry(8, "minecraft:depth_strider"),
        Map.entry(9, "minecraft:frost_walker"), Map.entry(10, "minecraft:binding_curse"), Map.entry(16, "minecraft:sharpness"),
        Map.entry(17, "minecraft:smite"), Map.entry(18, "minecraft:bane_of_arthropods"), Map.entry(19, "minecraft:knockback"),
        Map.entry(20, "minecraft:fire_aspect"), Map.entry(21, "minecraft:looting"), Map.entry(22, "minecraft:sweeping"),
        Map.entry(32, "minecraft:efficiency"), Map.entry(33, "minecraft:silk_touch"), Map.entry(34, "minecraft:unbreaking"),
        Map.entry(35, "minecraft:fortune"), Map.entry(48, "minecraft:power"), Map.entry(49, "minecraft:punch"),
        Map.entry(50, "minecraft:flame"), Map.entry(51, "minecraft:infinity"), Map.entry(61, "minecraft:luck_of_the_sea"),
        Map.entry(62, "minecraft:lure"), Map.entry(65, "minecraft:loyalty"), Map.entry(66, "minecraft:impaling"),
        Map.entry(67, "minecraft:riptide"), Map.entry(68, "minecraft:channeling"), Map.entry(70, "minecraft:mending"),
        Map.entry(71, "minecraft:vanishing_curse"));

    private static Object numericEnchantIds(Object v) {
        if (!(v instanceof NbtList l)) return v;
        return FixUtil.mapCompounds(l, e -> {
            e.putString("id", ENCHANT_IDS.getOrDefault(e.getInt("id"), "null"));
            return e;
        });
    }

    static NbtCompound enchantmentNames(NbtCompound tag) {
        if (tag.tags().get("ench") instanceof NbtList ench) {
            tag.tags().remove("ench");
            tag.put("Enchantments", numericEnchantIds(ench));
        }
        FixUtil.update(tag, "StoredEnchantments", ItemStackFixes::numericEnchantIds);
        return tag;
    }

    // ---- 1803 ItemLoreFix

    static NbtCompound lore(NbtCompound tag) {
        if (tag.tags().get("display") instanceof NbtCompound d && d.tags().get("Lore") instanceof NbtList lore) {
            NbtList out = new NbtList(lore.elementType());
            for (Object o : lore.items()) out.add(FixUtil.wrapLiteral(o));
            d.putList("Lore", out);
        }
        return tag;
    }

    // ---- 1948 OminousBannerRenameFix (white_banner)

    static NbtCompound ominousBannerName(NbtCompound tag) {
        if (tag.tags().get("display") instanceof NbtCompound d && d.tags().get("Name") instanceof String name) {
            d.putString("Name", name.replace("\"translate\":\"block.minecraft.illager_banner\"", "\"translate\":\"block.minecraft.ominous_banner\""));
        }
        return tag;
    }

    // ---- 2514 ItemStackUUIDFix

    static NbtCompound uuids(NbtCompound item) {
        if (!(item.tags().get("tag") instanceof NbtCompound tag)) return item;
        if (tag.tags().get("AttributeModifiers") instanceof NbtList mods) {
            for (Object o : mods.items()) if (o instanceof NbtCompound m) FixUtil.uuidFromMostLeast(m, "UUID", "UUID");
        }
        if ("minecraft:player_head".equals(FixUtil.id(item)) && tag.tags().get("SkullOwner") instanceof NbtCompound owner) {
            FixUtil.uuidFromString(owner, "Id", "Id");
        }
        return item;
    }

    // ---- 2523 AttributesRenameFix (ItemStack)

    static UnaryOperator<NbtCompound> renameAttributes(UnaryOperator<String> f) {
        return tag(t -> {
            if (t.tags().get("AttributeModifiers") instanceof NbtList mods) {
                for (Object o : mods.items()) {
                    if (o instanceof NbtCompound m) FixUtil.update(m, "AttributeName", v -> v instanceof String s ? f.apply(s) : v);
                }
            }
            return t;
        });
    }

    // ---- 3097 FilteredBooksFix

    static NbtCompound removeFilteredBook(NbtCompound tag) {
        tag.tags().remove("filtered_title");
        tag.tags().remove("filtered_pages");
        return tag;
    }
}
