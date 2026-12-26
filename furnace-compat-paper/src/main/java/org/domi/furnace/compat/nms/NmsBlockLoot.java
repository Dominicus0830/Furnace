package org.domi.furnace.compat.nms;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code lootTable =>}·{@code lootTableSeed =>} 줄, 2026-12-22): 전리품 용기·솔질 블록·장식 단지가 아직 풀지 않은 전리품 표
 * (없으면 null)와 시드. 대입은 값만 바꾼다 — 표를 지워도 칸을 채우지 않고, 넣어도 칸을 비우지 않는다(바닐라 필드 그대로). 월드 밖은 저장 꼴 {@code LootTable}·
 * {@code LootTableSeed}(바닐라처럼 시드 0 은 적지 않는다).
 */
public final class NmsBlockLoot {

    private NmsBlockLoot() {}

    private static final String C = "ContainerBlockEntity#", B = "BrushableBlockEntity#";

    public static ResourceLocation table(BlockEntity be) { return get(be, C + "lootTable"); }

    public static void table(BlockEntity be, ResourceLocation v) { set(be, C + "lootTable", v); }

    public static long seed(BlockEntity be) { return seed(be, C + "lootSeed"); }

    public static void seed(BlockEntity be, long v) { setSeed(be, C + "lootSeed", v); }

    public static ResourceLocation brushable(BlockEntity be) { return get(be, B + "lootTable"); }

    public static void brushable(BlockEntity be, ResourceLocation v) { set(be, B + "lootTable", v); }

    private static ResourceLocation get(BlockEntity be, String key) { return NmsBlockEntityState.name(be, key, "LootTable"); }

    private static void set(BlockEntity be, String key, ResourceLocation v) { NmsBlockEntityState.name(be, key, "LootTable", v); }

    private static long seed(BlockEntity be, String key) { return (Long) NmsBlockEntityState.read(be, key, n -> n.getLong("LootTableSeed")); }

    private static void setSeed(BlockEntity be, String key, long v) {
        NmsBlockEntityState.write(be, key, v, n -> {
            if (v == 0L) n.remove("LootTableSeed");
            else n.putLong("LootTableSeed", v);
        });
    }
}
