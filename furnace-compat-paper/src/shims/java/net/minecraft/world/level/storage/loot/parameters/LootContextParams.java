package net.minecraft.world.level.storage.loot.parameters;

import net.minecraft.util.context.ContextKey;

/** 바닐라 1.21.3 의 전리품 매개변수 열두 개(값 형식은 필드 제네릭 그대로). */
class LootContextParams {

    public static final ContextKey<net.minecraft.world.entity.Entity> THIS_ENTITY = ContextKey.vanilla("this_entity");
    public static final ContextKey<net.minecraft.world.entity.player.Player> LAST_DAMAGE_PLAYER = ContextKey.vanilla("last_damage_player");
    public static final ContextKey<net.minecraft.world.damagesource.DamageSource> DAMAGE_SOURCE = ContextKey.vanilla("damage_source");
    public static final ContextKey<net.minecraft.world.entity.Entity> ATTACKING_ENTITY = ContextKey.vanilla("attacking_entity");
    public static final ContextKey<net.minecraft.world.entity.Entity> DIRECT_ATTACKING_ENTITY = ContextKey.vanilla("direct_attacking_entity");
    public static final ContextKey<net.minecraft.world.phys.Vec3> ORIGIN = ContextKey.vanilla("origin");
    public static final ContextKey<net.minecraft.world.level.block.state.BlockState> BLOCK_STATE = ContextKey.vanilla("block_state");
    public static final ContextKey<net.minecraft.world.level.block.entity.BlockEntity> BLOCK_ENTITY = ContextKey.vanilla("block_entity");
    public static final ContextKey<net.minecraft.world.item.ItemStack> TOOL = ContextKey.vanilla("tool");
    public static final ContextKey<Float> EXPLOSION_RADIUS = ContextKey.vanilla("explosion_radius");
    public static final ContextKey<Integer> ENCHANTMENT_LEVEL = ContextKey.vanilla("enchantment_level");
    public static final ContextKey<Boolean> ENCHANTMENT_ACTIVE = ContextKey.vanilla("enchantment_active");
}
