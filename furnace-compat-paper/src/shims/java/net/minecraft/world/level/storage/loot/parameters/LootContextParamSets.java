package net.minecraft.world.level.storage.loot.parameters;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.context.ContextKeySet;

/** 바닐라 1.21.3 의 전리품 매개변수 묶음 23개 — 필수·허용 키와 등록 이름은 바닐라 클래스를 실행해 읽은 값이다(2026-11-27). */
class LootContextParamSets {

    /** 호환 모듈 전용: 서버가 알려 준 매개변수 집합 이름(minecraft:chest …)의 집합. 모르는 이름이면 바닐라처럼 generic 이 아니라 오류. */
    public static ContextKeySet furnaceByName(String name) {
        ContextKeySet set = REGISTRY.get(ResourceLocation.parse(name));
        if (set == null) throw new IllegalArgumentException("Unknown loot parameter set: " + name);
        return set;
    }

    /** Paper 와 같은 형식이어야 한다 — 코덱(Paper 몸통)이 이 표의 뒤집은 보기로 이름을 찾는다. */
    private static final BiMap<ResourceLocation, ContextKeySet> REGISTRY = HashBiMap.create();

    public static final ContextKeySet EMPTY = register("empty", new ContextKeySet.Builder().build());
    public static final ContextKeySet CHEST = register("chest", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).optional(LootContextParams.THIS_ENTITY).build());
    public static final ContextKeySet COMMAND = register("command", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).optional(LootContextParams.THIS_ENTITY).build());
    public static final ContextKeySet SELECTOR = register("selector", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).required(LootContextParams.THIS_ENTITY).build());
    public static final ContextKeySet FISHING = register("fishing", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).required(LootContextParams.TOOL).optional(LootContextParams.THIS_ENTITY).build());
    public static final ContextKeySet ENTITY = register("entity", new ContextKeySet.Builder().required(LootContextParams.THIS_ENTITY).required(LootContextParams.ORIGIN).required(LootContextParams.DAMAGE_SOURCE).optional(LootContextParams.ATTACKING_ENTITY).optional(LootContextParams.DIRECT_ATTACKING_ENTITY).optional(LootContextParams.LAST_DAMAGE_PLAYER).build());
    public static final ContextKeySet EQUIPMENT = register("equipment", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).required(LootContextParams.THIS_ENTITY).build());
    public static final ContextKeySet ARCHAEOLOGY = register("archaeology", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).required(LootContextParams.THIS_ENTITY).required(LootContextParams.TOOL).build());
    public static final ContextKeySet GIFT = register("gift", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).required(LootContextParams.THIS_ENTITY).build());
    public static final ContextKeySet PIGLIN_BARTER = register("barter", new ContextKeySet.Builder().required(LootContextParams.THIS_ENTITY).build());
    public static final ContextKeySet VAULT = register("vault", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).optional(LootContextParams.THIS_ENTITY).optional(LootContextParams.TOOL).build());
    public static final ContextKeySet ADVANCEMENT_REWARD = register("advancement_reward", new ContextKeySet.Builder().required(LootContextParams.THIS_ENTITY).required(LootContextParams.ORIGIN).build());
    public static final ContextKeySet ADVANCEMENT_ENTITY = register("advancement_entity", new ContextKeySet.Builder().required(LootContextParams.THIS_ENTITY).required(LootContextParams.ORIGIN).build());
    public static final ContextKeySet ADVANCEMENT_LOCATION = register("advancement_location", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).required(LootContextParams.THIS_ENTITY).required(LootContextParams.TOOL).required(LootContextParams.BLOCK_STATE).build());
    public static final ContextKeySet BLOCK_USE = register("block_use", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).required(LootContextParams.THIS_ENTITY).required(LootContextParams.BLOCK_STATE).build());
    public static final ContextKeySet ALL_PARAMS = register("generic", new ContextKeySet.Builder().required(LootContextParams.THIS_ENTITY).required(LootContextParams.LAST_DAMAGE_PLAYER).required(LootContextParams.DAMAGE_SOURCE).required(LootContextParams.ATTACKING_ENTITY).required(LootContextParams.DIRECT_ATTACKING_ENTITY).required(LootContextParams.ORIGIN).required(LootContextParams.BLOCK_STATE).required(LootContextParams.BLOCK_ENTITY).required(LootContextParams.TOOL).required(LootContextParams.EXPLOSION_RADIUS).build());
    public static final ContextKeySet BLOCK = register("block", new ContextKeySet.Builder().required(LootContextParams.BLOCK_STATE).required(LootContextParams.ORIGIN).required(LootContextParams.TOOL).optional(LootContextParams.THIS_ENTITY).optional(LootContextParams.BLOCK_ENTITY).optional(LootContextParams.EXPLOSION_RADIUS).build());
    public static final ContextKeySet SHEARING = register("shearing", new ContextKeySet.Builder().required(LootContextParams.ORIGIN).required(LootContextParams.THIS_ENTITY).required(LootContextParams.TOOL).build());
    public static final ContextKeySet ENCHANTED_DAMAGE = register("enchanted_damage", new ContextKeySet.Builder().required(LootContextParams.THIS_ENTITY).required(LootContextParams.ENCHANTMENT_LEVEL).required(LootContextParams.ORIGIN).required(LootContextParams.DAMAGE_SOURCE).optional(LootContextParams.DIRECT_ATTACKING_ENTITY).optional(LootContextParams.ATTACKING_ENTITY).build());
    public static final ContextKeySet ENCHANTED_ITEM = register("enchanted_item", new ContextKeySet.Builder().required(LootContextParams.TOOL).required(LootContextParams.ENCHANTMENT_LEVEL).build());
    public static final ContextKeySet ENCHANTED_LOCATION = register("enchanted_location", new ContextKeySet.Builder().required(LootContextParams.ENCHANTMENT_LEVEL).required(LootContextParams.ORIGIN).required(LootContextParams.ENCHANTMENT_ACTIVE).required(LootContextParams.THIS_ENTITY).build());
    public static final ContextKeySet ENCHANTED_ENTITY = register("enchanted_entity", new ContextKeySet.Builder().required(LootContextParams.THIS_ENTITY).required(LootContextParams.ENCHANTMENT_LEVEL).required(LootContextParams.ORIGIN).build());
    public static final ContextKeySet HIT_BLOCK = register("hit_block", new ContextKeySet.Builder().required(LootContextParams.THIS_ENTITY).required(LootContextParams.ENCHANTMENT_LEVEL).required(LootContextParams.ORIGIN).required(LootContextParams.BLOCK_STATE).build());

    private static ContextKeySet register(String name, ContextKeySet set) {
        ResourceLocation key = ResourceLocation.withDefaultNamespace(name);
        if (REGISTRY.put(key, set) != null) throw new IllegalStateException("Loot table parameter set " + key + " is already registered");
        return set;
    }
}
