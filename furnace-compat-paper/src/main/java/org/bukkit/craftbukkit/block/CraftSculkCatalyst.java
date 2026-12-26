// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 sculk_catalyst 의 블록 상태(Paper CraftSculkCatalyst 이름). */
public class CraftSculkCatalyst extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.SculkCatalyst {

    public CraftSculkCatalyst(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public void bloom(org.bukkit.block.Block block, int charge) { throw new org.domi.furnace.compat.paper.UnsupportedFeature("SculkCatalyst#bloom", "the server has no call that blooms a catalyst"); }

    @Override
    public void bloom(io.papermc.paper.math.Position position, int charge) { throw new org.domi.furnace.compat.paper.UnsupportedFeature("SculkCatalyst#bloom", "the server has no call that blooms a catalyst"); }
}
