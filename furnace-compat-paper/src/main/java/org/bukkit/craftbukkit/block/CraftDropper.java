// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 dropper 의 블록 상태(Paper CraftDropper 이름). */
public class CraftDropper extends org.bukkit.craftbukkit.block.CraftLootable implements org.bukkit.block.Dropper {

    public CraftDropper(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public void drop() { throw new org.domi.furnace.compat.paper.UnsupportedFeature("Dropper#drop", "the server has no call that fires a dropper"); }
}
