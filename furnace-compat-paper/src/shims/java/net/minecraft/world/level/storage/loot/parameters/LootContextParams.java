package net.minecraft.world.level.storage.loot.parameters;

import net.minecraft.resources.ResourceLocation;

/** 바닐라 1.20.1 의 전리품 매개변수 열 개와 CraftBukkit 이 더한 약탈 값 하나(값 형식은 필드 제네릭 그대로). */
class LootContextParams {

    public static final LootContextParam<net.minecraft.world.entity.Entity> THIS_ENTITY = create("this_entity");
    public static final LootContextParam<net.minecraft.world.entity.player.Player> LAST_DAMAGE_PLAYER = create("last_damage_player");
    public static final LootContextParam<net.minecraft.world.damagesource.DamageSource> DAMAGE_SOURCE = create("damage_source");
    public static final LootContextParam<net.minecraft.world.entity.Entity> KILLER_ENTITY = create("killer_entity");
    public static final LootContextParam<net.minecraft.world.entity.Entity> DIRECT_KILLER_ENTITY = create("direct_killer_entity");
    public static final LootContextParam<net.minecraft.world.phys.Vec3> ORIGIN = create("origin");
    public static final LootContextParam<net.minecraft.world.level.block.state.BlockState> BLOCK_STATE = create("block_state");
    public static final LootContextParam<net.minecraft.world.level.block.entity.BlockEntity> BLOCK_ENTITY = create("block_entity");
    public static final LootContextParam<net.minecraft.world.item.ItemStack> TOOL = create("tool");
    public static final LootContextParam<Float> EXPLOSION_RADIUS = create("explosion_radius");
    public static final LootContextParam<Integer> LOOTING_MOD = new LootContextParam<>(new ResourceLocation("bukkit:looting_mod"));

    private static <T> LootContextParam<T> create(String name) { return new LootContextParam<>(new ResourceLocation(name)); }
}
