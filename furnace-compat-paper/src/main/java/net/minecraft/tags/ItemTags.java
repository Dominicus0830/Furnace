package net.minecraft.tags;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * 바닐라 아이템 태그 이름 상수(Mojang 이름 shim, N0). 바닐라 1.21.1 데이터의 아이템 태그 147개(바닐라 클래스의 TagKey 필드 수와 같다).
 * 필드 이름은 경로 대문자이고 mineable/x → MINEABLE_WITH_X, enchantable/x → X_ENCHANTABLE, 규칙 밖 이름 둘은 생성기 FIELD_EXCEPTIONS(가정: 필드 이름은 난독화 jar 에 없어 확인하지 못했다).
 * 내용은 지금 걸린 태그(데이터 팩 리로드 뒤 값)다. 생성: tools/compat/gen-nms-constants.py — 직접 고치지 말 것.
 */
public final class ItemTags {

    private ItemTags() {}

    private static TagKey<Item> create(String path) { return TagKey.create(Registries.ITEM, new ResourceLocation(path)); }

    public static final TagKey<Item> WOOL = create("wool");
    public static final TagKey<Item> PLANKS = create("planks");
    public static final TagKey<Item> STONE_BRICKS = create("stone_bricks");
    public static final TagKey<Item> WOODEN_BUTTONS = create("wooden_buttons");
    public static final TagKey<Item> STONE_BUTTONS = create("stone_buttons");
    public static final TagKey<Item> BUTTONS = create("buttons");
    public static final TagKey<Item> WOOL_CARPETS = create("wool_carpets");
    public static final TagKey<Item> WOODEN_DOORS = create("wooden_doors");
    public static final TagKey<Item> WOODEN_STAIRS = create("wooden_stairs");
    public static final TagKey<Item> WOODEN_SLABS = create("wooden_slabs");
    public static final TagKey<Item> WOODEN_FENCES = create("wooden_fences");
    public static final TagKey<Item> FENCE_GATES = create("fence_gates");
    public static final TagKey<Item> WOODEN_PRESSURE_PLATES = create("wooden_pressure_plates");
    public static final TagKey<Item> WOODEN_TRAPDOORS = create("wooden_trapdoors");
    public static final TagKey<Item> DOORS = create("doors");
    public static final TagKey<Item> SAPLINGS = create("saplings");
    public static final TagKey<Item> LOGS_THAT_BURN = create("logs_that_burn");
    public static final TagKey<Item> LOGS = create("logs");
    public static final TagKey<Item> DARK_OAK_LOGS = create("dark_oak_logs");
    public static final TagKey<Item> OAK_LOGS = create("oak_logs");
    public static final TagKey<Item> BIRCH_LOGS = create("birch_logs");
    public static final TagKey<Item> ACACIA_LOGS = create("acacia_logs");
    public static final TagKey<Item> CHERRY_LOGS = create("cherry_logs");
    public static final TagKey<Item> JUNGLE_LOGS = create("jungle_logs");
    public static final TagKey<Item> SPRUCE_LOGS = create("spruce_logs");
    public static final TagKey<Item> MANGROVE_LOGS = create("mangrove_logs");
    public static final TagKey<Item> CRIMSON_STEMS = create("crimson_stems");
    public static final TagKey<Item> WARPED_STEMS = create("warped_stems");
    public static final TagKey<Item> BAMBOO_BLOCKS = create("bamboo_blocks");
    public static final TagKey<Item> WART_BLOCKS = create("wart_blocks");
    public static final TagKey<Item> BANNERS = create("banners");
    public static final TagKey<Item> SAND = create("sand");
    public static final TagKey<Item> SMELTS_TO_GLASS = create("smelts_to_glass");
    public static final TagKey<Item> STAIRS = create("stairs");
    public static final TagKey<Item> SLABS = create("slabs");
    public static final TagKey<Item> WALLS = create("walls");
    public static final TagKey<Item> ANVIL = create("anvil");
    public static final TagKey<Item> RAILS = create("rails");
    public static final TagKey<Item> LEAVES = create("leaves");
    public static final TagKey<Item> TRAPDOORS = create("trapdoors");
    public static final TagKey<Item> SMALL_FLOWERS = create("small_flowers");
    public static final TagKey<Item> BEDS = create("beds");
    public static final TagKey<Item> FENCES = create("fences");
    public static final TagKey<Item> TALL_FLOWERS = create("tall_flowers");
    public static final TagKey<Item> FLOWERS = create("flowers");
    public static final TagKey<Item> PIGLIN_REPELLENTS = create("piglin_repellents");
    public static final TagKey<Item> PIGLIN_LOVED = create("piglin_loved");
    public static final TagKey<Item> IGNORED_BY_PIGLIN_BABIES = create("ignored_by_piglin_babies");
    public static final TagKey<Item> PIGLIN_FOOD = create("piglin_food");
    public static final TagKey<Item> FOX_FOOD = create("fox_food");
    public static final TagKey<Item> GOLD_ORES = create("gold_ores");
    public static final TagKey<Item> IRON_ORES = create("iron_ores");
    public static final TagKey<Item> DIAMOND_ORES = create("diamond_ores");
    public static final TagKey<Item> REDSTONE_ORES = create("redstone_ores");
    public static final TagKey<Item> LAPIS_ORES = create("lapis_ores");
    public static final TagKey<Item> COAL_ORES = create("coal_ores");
    public static final TagKey<Item> EMERALD_ORES = create("emerald_ores");
    public static final TagKey<Item> COPPER_ORES = create("copper_ores");
    public static final TagKey<Item> NON_FLAMMABLE_WOOD = create("non_flammable_wood");
    public static final TagKey<Item> SOUL_FIRE_BASE_BLOCKS = create("soul_fire_base_blocks");
    public static final TagKey<Item> CANDLES = create("candles");
    public static final TagKey<Item> DIRT = create("dirt");
    public static final TagKey<Item> TERRACOTTA = create("terracotta");
    public static final TagKey<Item> COMPLETES_FIND_TREE_TUTORIAL = create("completes_find_tree_tutorial");
    public static final TagKey<Item> BOATS = create("boats");
    public static final TagKey<Item> CHEST_BOATS = create("chest_boats");
    public static final TagKey<Item> FISHES = create("fishes");
    public static final TagKey<Item> SIGNS = create("signs");
    public static final TagKey<Item> MUSIC_DISCS = create("music_discs");
    public static final TagKey<Item> CREEPER_DROP_MUSIC_DISCS = create("creeper_drop_music_discs");
    public static final TagKey<Item> COALS = create("coals");
    public static final TagKey<Item> ARROWS = create("arrows");
    public static final TagKey<Item> LECTERN_BOOKS = create("lectern_books");
    public static final TagKey<Item> BOOKSHELF_BOOKS = create("bookshelf_books");
    public static final TagKey<Item> BEACON_PAYMENT_ITEMS = create("beacon_payment_items");
    public static final TagKey<Item> STONE_TOOL_MATERIALS = create("stone_tool_materials");
    public static final TagKey<Item> STONE_CRAFTING_MATERIALS = create("stone_crafting_materials");
    public static final TagKey<Item> FREEZE_IMMUNE_WEARABLES = create("freeze_immune_wearables");
    public static final TagKey<Item> AXOLOTL_TEMPT_ITEMS = create("axolotl_tempt_items");
    public static final TagKey<Item> DAMPENS_VIBRATIONS = create("dampens_vibrations");
    public static final TagKey<Item> CLUSTER_MAX_HARVESTABLES = create("cluster_max_harvestables");
    public static final TagKey<Item> COMPASSES = create("compasses");
    public static final TagKey<Item> HANGING_SIGNS = create("hanging_signs");
    public static final TagKey<Item> CREEPER_IGNITERS = create("creeper_igniters");
    public static final TagKey<Item> NOTE_BLOCK_TOP_INSTRUMENTS = create("noteblock_top_instruments");
    public static final TagKey<Item> TRIMMABLE_ARMOR = create("trimmable_armor");
    public static final TagKey<Item> TRIM_MATERIALS = create("trim_materials");
    public static final TagKey<Item> TRIM_TEMPLATES = create("trim_templates");
    public static final TagKey<Item> SNIFFER_FOOD = create("sniffer_food");
    public static final TagKey<Item> DECORATED_POT_SHERDS = create("decorated_pot_sherds");
    public static final TagKey<Item> DECORATED_POT_INGREDIENTS = create("decorated_pot_ingredients");
    public static final TagKey<Item> SWORDS = create("swords");
    public static final TagKey<Item> AXES = create("axes");
    public static final TagKey<Item> HOES = create("hoes");
    public static final TagKey<Item> PICKAXES = create("pickaxes");
    public static final TagKey<Item> SHOVELS = create("shovels");
    public static final TagKey<Item> TOOLS = create("tools");
    public static final TagKey<Item> BREAKS_DECORATED_POTS = create("breaks_decorated_pots");
    public static final TagKey<Item> VILLAGER_PLANTABLE_SEEDS = create("villager_plantable_seeds");
}
