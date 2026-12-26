// ItemMeta 의 종류(Paper 1.20.1 SerializableMeta 의 meta-type 한 값에 해당) — 어느 아이템이 어느 종류의 메타를 쓰는지만 안다.
// 값은 종류별 CraftMeta 클래스가 태그에서 읽어 들고 있는다.
package org.domi.furnace.compat.paper;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.Material;

public enum MetaKind {

    /** 종류별 데이터가 없는 메타(Paper CraftMetaItem). 데이터 팩·플러그인 아이템도 이것이다. */
    UNSPECIFIC,
    SKULL, MAP, BANNER,
    /** 금속·거북 방어구(장식). */
    ARMOR,
    /** 가죽 말 갑옷(색). */
    LEATHER_ARMOR,
    /** 가죽 투구·갑옷·바지·신발(색과 장식). */
    COLORABLE_ARMOR,
    POTION, FIREWORK,
    /** 폭죽 별. */
    FIREWORK_EFFECT,
    /** 책과 깃펜. */
    WRITABLE_BOOK,
    /** 서명한 책. */
    WRITTEN_BOOK,
    KNOWLEDGE_BOOK,
    /** 마법이 부여된 책. */
    ENCHANTED,
    BUNDLE, COMPASS, CROSSBOW, SUSPICIOUS_STEW, SPAWN_EGG, TROPICAL_FISH_BUCKET, AXOLOTL_BUCKET, ARMOR_STAND,
    /** 물고기·올챙이 양동이, 아이템 액자, 그림(EntityTag). */
    ENTITY_TAG,
    /** 염소 뿔. */
    MUSIC_INSTRUMENT,
    /** 블록 정보를 담는 아이템(방패 포함). */
    BLOCK_STATE;

    private static final Map<String, MetaKind> BY_TYPE = table();

    /** 아이템 종류(예: minecraft:leather_helmet)가 쓰는 메타 종류. 벽 머리·벽 현수막처럼 아이템이 아닌 블록 종류도 Paper 처럼 받는다. */
    public static MetaKind of(String type) { return BY_TYPE.getOrDefault(type, UNSPECIFIC); }

    /** 내구도만 적어도 메타가 다른 것까지 쓰는 종류인가(물약은 Potion, 현수막은 Patterns, 쇠뇌는 Charged 를 늘 적고, 생성 알은 옛 엔티티 번호로 본다). */
    public static boolean writesOnDamage(String type) {
        MetaKind kind = of(type);
        return kind == POTION || kind == BANNER || kind == SPAWN_EGG || kind == CROSSBOW;
    }

    public static MetaKind of(Material type) { return of("minecraft:" + type.name().toLowerCase(java.util.Locale.ROOT)); }

    private static void put(Map<String, MetaKind> out, MetaKind kind, String... names) {
        for (String n : names) out.put("minecraft:" + n, kind);
    }

    private static Map<String, MetaKind> table() {
        Map<String, MetaKind> out = new HashMap<>();
        for (String s : new String[] {"creeper", "dragon", "piglin", "player", "zombie"}) put(out, SKULL, s + "_head", s + "_wall_head");
        for (String s : new String[] {"skeleton", "wither_skeleton"}) put(out, SKULL, s + "_skull", s + "_wall_skull");
        String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
        for (String m : new String[] {"chainmail", "diamond", "golden", "iron", "netherite"}) for (String p : pieces) put(out, ARMOR, m + "_" + p);
        put(out, ARMOR, "turtle_helmet");
        for (String p : pieces) put(out, COLORABLE_ARMOR, "leather_" + p);
        put(out, LEATHER_ARMOR, "leather_horse_armor");
        for (String c : new String[] {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
                "blue", "brown", "green", "red", "black"}) {
            put(out, BANNER, c + "_banner", c + "_wall_banner");
            put(out, BLOCK_STATE, c + "_shulker_box");
        }
        for (String w : new String[] {"acacia", "bamboo", "birch", "cherry", "crimson", "dark_oak", "jungle", "mangrove", "oak", "spruce", "warped"}) {
            put(out, BLOCK_STATE, w + "_sign", w + "_wall_sign", w + "_hanging_sign", w + "_wall_hanging_sign");
        }
        put(out, BLOCK_STATE, "shulker_box", "barrel", "beacon", "beehive", "bee_nest", "bell", "blast_furnace", "brewing_stand", "calibrated_sculk_sensor",
                "campfire", "soul_campfire", "chest", "trapped_chest", "ender_chest", "chiseled_bookshelf", "command_block", "chain_command_block",
                "repeating_command_block", "comparator", "daylight_detector", "decorated_pot", "dispenser", "dropper", "enchanting_table", "furnace",
                "hopper", "jigsaw", "jukebox", "lectern", "sculk_catalyst", "sculk_sensor", "sculk_shrieker", "shield", "smoker", "spawner",
                "structure_block", "suspicious_gravel", "suspicious_sand");
        put(out, POTION, "potion", "splash_potion", "lingering_potion", "tipped_arrow");
        put(out, ENTITY_TAG, "cod_bucket", "pufferfish_bucket", "salmon_bucket", "tadpole_bucket", "item_frame", "glow_item_frame", "painting");
        put(out, MAP, "filled_map");
        put(out, FIREWORK, "firework_rocket");
        put(out, FIREWORK_EFFECT, "firework_star");
        put(out, WRITABLE_BOOK, "writable_book");
        put(out, WRITTEN_BOOK, "written_book");
        put(out, KNOWLEDGE_BOOK, "knowledge_book");
        put(out, ENCHANTED, "enchanted_book");
        put(out, BUNDLE, "bundle");
        put(out, COMPASS, "compass");
        put(out, CROSSBOW, "crossbow");
        put(out, SUSPICIOUS_STEW, "suspicious_stew");
        put(out, TROPICAL_FISH_BUCKET, "tropical_fish_bucket");
        put(out, AXOLOTL_BUCKET, "axolotl_bucket");
        put(out, ARMOR_STAND, "armor_stand");
        put(out, MUSIC_INSTRUMENT, "goat_horn");
        for (Material m : Material.values()) if (!m.isLegacy() && m.name().endsWith("_SPAWN_EGG")) put(out, SPAWN_EGG, m.name().toLowerCase(java.util.Locale.ROOT));
        return Map.copyOf(out);
    }
}
