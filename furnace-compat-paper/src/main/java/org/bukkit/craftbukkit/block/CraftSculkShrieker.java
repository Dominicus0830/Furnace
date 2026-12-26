// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 sculk_shrieker 의 블록 상태(Paper CraftSculkShrieker 이름). */
public class CraftSculkShrieker extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.SculkShrieker {

    public CraftSculkShrieker(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public int getWarningLevel() { return snapshotNbt().getInt("warning_level"); }

    @Override
    public void setWarningLevel(int level) { snapshotNbt().putInt("warning_level", level); }

    @Override
    public void tryShriek(org.bukkit.entity.Player player) { throw new org.domi.furnace.compat.paper.UnsupportedFeature("SculkShrieker#tryShriek", "the server has no call that makes a shrieker shriek"); }
}
