package org.domi.furnace.compat.nms;

import java.util.Map;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Paper 1.20.1 이 옛 플러그인을 위해 클래스를 올릴 때 바꿔 주는 Bukkit 이름(CraftBukkit {@code Commodore}). 정적 필드 읽기는 새 이름으로,
 * 꼴이 바뀐 메서드는 새 꼴로 부른다. api-version 이 있는 플러그인에 하는 것만 옮겼다 — 옛 숫자 id 메서드와 {@code LEGACY_} 재료로 돌리는 것은
 * 하지 않는다. 1.20.5 에서 바뀐 이름(입자·마법 부여·물약·엔티티 종류 등)은 이 판에 없으므로 표에 없다: 그 이름을 쓰는 플러그인은 Paper 1.20.1
 * 에서도 {@code NoSuchFieldError} 다.
 */
public final class ApiRenames {

    static final String INTERNAL = Type.getInternalName(ApiRenames.class);
    private static final String BIOME = "org/bukkit/block/Biome";
    private static final String ENTITY_TYPE = "org/bukkit/entity/EntityType";
    private static final String LOOT_TABLES = "org/bukkit/loot/LootTables";
    private static final String DISPLAY_SLOT = "org/bukkit/scoreboard/DisplaySlot";
    private static final String MATERIAL = "org/bukkit/Material";
    private static final String MAP_VIEW = "org/bukkit/map/MapView";
    private static final String OLD_ALIGNMENT = "org/bukkit/entity/TextDisplay$TextAligment";
    private static final String ALIGNMENT = "org/bukkit/entity/TextDisplay$TextAlignment";
    private static final String CRAFT = "org/bukkit/craftbukkit/";

    private static final String MAP_BY_SHORT = "(S)Lorg/bukkit/map/MapView;";
    private static final String BUKKIT_PROFILE = "()Lorg/bukkit/profile/PlayerProfile;";
    private static final String BUKKIT_DISPLAY = ")Lorg/bukkit/advancement/AdvancementDisplay;";
    private static final String TRISTATE_VOID = "(Lnet/kyori/adventure/util/TriState;)V";
    private static final String EGG_STACK = "(Lorg/bukkit/entity/EntityType;)Lorg/bukkit/inventory/ItemStack;";

    /** 변환기가 클래스를 열어 볼지 고르는 바이트 열(상수 풀에 하나라도 있어야 바꿀 것이 있다). */
    static final String[] OWNERS = {BIOME, ENTITY_TYPE, LOOT_TABLES, DISPLAY_SLOT, MATERIAL, MAP_VIEW, OLD_ALIGNMENT,
            BUKKIT_PROFILE, BUKKIT_DISPLAY, TRISTATE_VOID, EGG_STACK};

    /** 입자 이름 → 레지스트리 키 이름(소문자로 바꾸기 전). 여기 없으면 이름 그대로다(CraftParticle 의 키). */
    private static final Map<String, String> PARTICLE_KEYS = Map.ofEntries(
            Map.entry("EXPLOSION_NORMAL", "POOF"), Map.entry("EXPLOSION_LARGE", "EXPLOSION"), Map.entry("EXPLOSION_HUGE", "EXPLOSION_EMITTER"),
            Map.entry("FIREWORKS_SPARK", "FIREWORK"), Map.entry("WATER_BUBBLE", "BUBBLE"), Map.entry("WATER_SPLASH", "SPLASH"),
            Map.entry("WATER_WAKE", "FISHING"), Map.entry("SUSPENDED", "UNDERWATER"), Map.entry("SUSPENDED_DEPTH", "UNDERWATER"),
            Map.entry("CRIT_MAGIC", "ENCHANTED_HIT"), Map.entry("SMOKE_NORMAL", "SMOKE"), Map.entry("SMOKE_LARGE", "LARGE_SMOKE"),
            Map.entry("SPELL", "EFFECT"), Map.entry("SPELL_INSTANT", "INSTANT_EFFECT"), Map.entry("SPELL_MOB", "ENTITY_EFFECT"),
            Map.entry("SPELL_MOB_AMBIENT", "AMBIENT_ENTITY_EFFECT"),
            Map.entry("SPELL_WITCH", "WITCH"), Map.entry("DRIP_WATER", "DRIPPING_WATER"), Map.entry("DRIP_LAVA", "DRIPPING_LAVA"),
            Map.entry("VILLAGER_ANGRY", "ANGRY_VILLAGER"), Map.entry("VILLAGER_HAPPY", "HAPPY_VILLAGER"), Map.entry("TOWN_AURA", "MYCELIUM"),
            Map.entry("ENCHANTMENT_TABLE", "ENCHANT"), Map.entry("REDSTONE", "DUST"), Map.entry("SNOWBALL", "ITEM_SNOWBALL"),
            Map.entry("SNOW_SHOVEL", "ITEM_SNOWBALL"), Map.entry("SLIME", "ITEM_SLIME"), Map.entry("ITEM_CRACK", "ITEM"),
            Map.entry("BLOCK_CRACK", "BLOCK"), Map.entry("BLOCK_DUST", "BLOCK"), Map.entry("WATER_DROP", "RAIN"),
            Map.entry("MOB_APPEARANCE", "ELDER_GUARDIAN"), Map.entry("TOTEM", "TOTEM_OF_UNDYING"));

    /** 입자 상수 이름 → 레지스트리 키 이름(없으면 그대로). */
    public static String particle(String name) { return PARTICLE_KEYS.getOrDefault(name, name); }

    private static final Map<String, String> BIOME_RENAMES = Map.ofEntries(
            Map.entry("NETHER", "NETHER_WASTES"), Map.entry("TALL_BIRCH_FOREST", "OLD_GROWTH_BIRCH_FOREST"),
            Map.entry("GIANT_TREE_TAIGA", "OLD_GROWTH_PINE_TAIGA"), Map.entry("GIANT_SPRUCE_TAIGA", "OLD_GROWTH_SPRUCE_TAIGA"),
            Map.entry("SNOWY_TUNDRA", "SNOWY_PLAINS"), Map.entry("JUNGLE_EDGE", "SPARSE_JUNGLE"), Map.entry("STONE_SHORE", "STONY_SHORE"),
            Map.entry("MOUNTAINS", "WINDSWEPT_HILLS"), Map.entry("WOODED_MOUNTAINS", "WINDSWEPT_FOREST"),
            Map.entry("GRAVELLY_MOUNTAINS", "WINDSWEPT_GRAVELLY_HILLS"), Map.entry("SHATTERED_SAVANNA", "WINDSWEPT_SAVANNA"),
            Map.entry("WOODED_BADLANDS_PLATEAU", "WOODED_BADLANDS"));

    private static final Map<String, String> MATERIAL_RENAMES = Map.of(
            "CACTUS_GREEN", "GREEN_DYE", "DANDELION_YELLOW", "YELLOW_DYE", "ROSE_RED", "RED_DYE", "SIGN", "OAK_SIGN", "WALL_SIGN", "OAK_WALL_SIGN",
            "ZOMBIE_PIGMAN_SPAWN_EGG", "ZOMBIFIED_PIGLIN_SPAWN_EGG", "GRASS_PATH", "DIRT_PATH");

    private static final Map<String, Map<String, String>> FIELDS = Map.of(
            BIOME, BIOME_RENAMES, ENTITY_TYPE, Map.of("PIG_ZOMBIE", "ZOMBIFIED_PIGLIN"),
            LOOT_TABLES, Map.of("ZOMBIE_PIGMAN", "ZOMBIFIED_PIGLIN"), MATERIAL, MATERIAL_RENAMES);

    private ApiRenames() {}

    /** owner 의 정적 필드 이름을 이 서버의 이름으로. 바꿀 것이 없으면 그대로. */
    static String field(String owner, String name) {
        if (owner.equals(DISPLAY_SLOT) && name.startsWith("SIDEBAR_") && !name.startsWith("SIDEBAR_TEAM_")) return name.replace("SIDEBAR_", "SIDEBAR_TEAM_");
        Map<String, String> m = FIELDS.get(owner);
        return m == null ? name : m.getOrDefault(name, name);
    }

    /** 철자를 고친 열거형({@code TextAligment})의 이름·서술자. 바꿀 것이 없으면 그대로. */
    static String type(String s) { return s.contains(OLD_ALIGNMENT) ? s.replace(OLD_ALIGNMENT, ALIGNMENT) : s; }

    /** 메서드 호출 하나를 새 꼴로 쓴다. 바꿀 것이 없으면 아무것도 쓰지 않고 false. */
    static boolean method(MethodVisitor out, int opcode, String owner, String name, String desc, boolean itf) {
        if (owner.equals(MATERIAL)) {
            boolean values = opcode == Opcodes.INVOKESTATIC && name.equals("values") && desc.equals("()[Lorg/bukkit/Material;");
            boolean ordinal = opcode == Opcodes.INVOKEVIRTUAL && name.equals("ordinal") && desc.equals("()I");
            if (values) out.visitMethodInsn(Opcodes.INVOKESTATIC, INTERNAL, "valuesMaterial", desc, false);
            if (ordinal) out.visitMethodInsn(Opcodes.INVOKESTATIC, INTERNAL, "ordinalMaterial", "(Lorg/bukkit/Material;)I", false);
            return values || ordinal;
        }
        if (owner.equals(MAP_VIEW) && name.equals("getId") && desc.equals("()S")) {
            out.visitMethodInsn(opcode, owner, name, "()I", itf);
            return true;
        }
        if (name.equals("getMap") && desc.equals(MAP_BY_SHORT) && (owner.equals("org/bukkit/Bukkit") || owner.equals("org/bukkit/Server"))) {
            out.visitMethodInsn(opcode, owner, name, "(I)Lorg/bukkit/map/MapView;", itf);
            return true;
        }
        if (owner.equals(OLD_ALIGNMENT) || desc.contains(OLD_ALIGNMENT)) {
            out.visitMethodInsn(opcode, type(owner), name, type(desc), itf);
            return true;
        }
        if (name.equals("getPlayerProfile") && desc.equals(BUKKIT_PROFILE) && (owner.equals("org/bukkit/OfflinePlayer") || owner.equals("org/bukkit/entity/Player"))) {
            out.visitMethodInsn(opcode, owner, name, "()Lcom/destroystokyo/paper/profile/PlayerProfile;", itf);
            return true;
        }
        if (owner.equals("org/bukkit/advancement/Advancement") && name.equals("getDisplay") && desc.endsWith(BUKKIT_DISPLAY)) {
            String craft = CRAFT + "advancement/CraftAdvancement";
            out.visitTypeInsn(Opcodes.CHECKCAST, craft);
            out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, craft, "getDisplay0", desc, false);
            return true;
        }
        if (owner.equals("org/bukkit/WorldCreator") && name.equals("keepSpawnLoaded") && desc.equals(TRISTATE_VOID)) {
            out.visitMethodInsn(opcode, owner, name, "(Lnet/kyori/adventure/util/TriState;)Lorg/bukkit/WorldCreator;", itf);
            out.visitInsn(Opcodes.POP);
            return true;
        }
        if (owner.equals("org/bukkit/inventory/ItemFactory") && name.equals("getSpawnEgg") && desc.equals(EGG_STACK)) {
            String craft = CRAFT + "inventory/CraftItemFactory";
            out.visitInsn(Opcodes.SWAP);
            out.visitTypeInsn(Opcodes.CHECKCAST, craft);
            out.visitInsn(Opcodes.SWAP);
            out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, craft, "getSpawnEgg0", desc, false);
            return true;
        }
        return false;
    }

    /** {@code Material.values()} 다리: 옛(LEGACY_) 상수를 뺀 새 배열(CraftLegacy.modern_values). */
    public static org.bukkit.Material[] valuesMaterial() { return ModernMaterials.ALL.clone(); }

    /** {@code Material.ordinal()} 다리(CraftLegacy.modern_ordinal): 옛 상수의 번호는 {@link #valuesMaterial()} 밖이라 거절한다. */
    public static int ordinalMaterial(org.bukkit.Material material) {
        if (material.isLegacy()) throw new NoSuchFieldError("Legacy field ordinal: " + material);
        return material.ordinal();
    }

    /** 처음 부를 때 한 번 거른다(enum 값은 바뀌지 않는다). 플러그인마다 돌며 부르는 일이 잦다. */
    private static final class ModernMaterials {
        static final org.bukkit.Material[] ALL = java.util.Arrays.stream(org.bukkit.Material.values()).filter(m -> !m.isLegacy()).toArray(org.bukkit.Material[]::new);
    }
}
