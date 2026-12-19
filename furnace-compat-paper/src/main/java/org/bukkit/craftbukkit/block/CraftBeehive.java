package org.bukkit.craftbukkit.block;

import org.bukkit.Location;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftBeehive: 벌집 블록 상태. 꽃 위치는 사본 NBT(flower_pos int[3])에서, 진정 상태는 서버 값(모닥불 연기). */
public class CraftBeehive extends CraftBlockEntityState implements org.bukkit.block.Beehive {

    private static final String FLOWER = "flower_pos";

    public CraftBeehive(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public Location getFlower() {
        int[] a = snapshotNbt().getIntArray(FLOWER);
        if (a.length != 3) return null;
        return new Location(isPlaced() ? getWorld() : null, a[0], a[1], a[2]);
    }

    @Override
    public void setFlower(Location location) {
        if (location != null && isPlaced() && !getWorld().equals(location.getWorld())) throw new IllegalArgumentException("Flower must be in same world");
        if (location == null) snapshotNbt().remove(FLOWER);
        else snapshotNbt().putIntArray(FLOWER, new int[] {location.getBlockX(), location.getBlockY(), location.getBlockZ()});
    }

    @Override
    public boolean isSedated() {
        if (!isPlaced()) return false;
        return Compat.furnace().world(dimension()).beehiveSedatedNow(position()).orElse(false);
    }
}
