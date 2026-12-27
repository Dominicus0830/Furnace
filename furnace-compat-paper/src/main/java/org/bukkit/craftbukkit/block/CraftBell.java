package org.bukkit.craftbukkit.block;

import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftBell: 종 블록 상태. 흔들림·공명은 상태를 만든 때의 서버 값(스냅숏), ring 은 BellBlock.attemptToRing. */
public class CraftBell extends CraftBlockEntityState implements org.bukkit.block.Bell {

    private final boolean shaking;
    private final int ticks;
    private final boolean resonating;

    public CraftBell(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
        int[] v = dimension == null ? null : Compat.furnace().world(dimension).bellStateNow(pos).orElse(null);
        this.shaking = v != null && v[0] != 0;
        this.ticks = v == null ? 0 : v[1];
        this.resonating = v != null && v[2] != 0;
    }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftBell(org.bukkit.World world, net.minecraft.world.level.block.entity.BellBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public boolean ring(Entity entity, BlockFace direction) {
        if (direction != null && !direction.isCartesian()) throw new IllegalArgumentException("direction must be cartesian, given " + direction);
        if (!isPlaced()) return false;   // Paper: 월드에서 블록 엔티티를 못 얻으면 false
        int source = entity == null ? -1 : entity.getEntityId();
        String face = direction == null ? null : direction.name().toLowerCase(java.util.Locale.ROOT);
        return Compat.furnace().world(dimension()).ringBellNow(position(), source, face);
    }

    @Override public boolean ring(Entity entity) { return ring(entity, null); }

    @Override public boolean ring(BlockFace direction) { return ring(null, direction); }

    @Override public boolean ring() { return ring(null, null); }

    @Override public boolean isShaking() { return shaking; }

    @Override public int getShakingTicks() { return ticks; }

    @Override public boolean isResonating() { return resonating; }

    @Override public int getResonatingTicks() { return resonating ? ticks : 0; }
}
