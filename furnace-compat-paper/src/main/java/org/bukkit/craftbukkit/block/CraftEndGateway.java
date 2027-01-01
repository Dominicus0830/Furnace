// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 end_gateway 의 블록 상태(Paper CraftEndGateway 이름). */
public class CraftEndGateway extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.EndGateway {

    public CraftEndGateway(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftEndGateway(org.bukkit.World world, net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public org.bukkit.Location getExitLocation() {
        if (!snapshotNbt().contains("exit_portal")) return null;
        int[] p = snapshotNbt().getIntArray("exit_portal");   // 1.21.1 NbtUtils.writeBlockPos
        if (p.length != 3) return null;
        return new org.bukkit.Location(isPlaced() ? getWorld() : null, p[0], p[1], p[2]);
    }

    @Override
    public void setExitLocation(org.bukkit.Location location) {
        if (location == null) {
            snapshotNbt().remove("exit_portal");
            return;
        }
        if (location.getWorld() != null && !java.util.Objects.equals(location.getWorld(), getWorld())) {
            throw new IllegalArgumentException("Cannot set exit location to different world");
        }
        snapshotNbt().putIntArray("exit_portal", new int[] {location.getBlockX(), location.getBlockY(), location.getBlockZ()});
    }

    @Override
    public boolean isExactTeleport() { return snapshotNbt().getBoolean("ExactTeleport"); }

    @Override
    public void setExactTeleport(boolean exact) { snapshotNbt().putBoolean("ExactTeleport", exact); }

    @Override
    public long getAge() { return snapshotNbt().getLong("Age"); }

    @Override
    public void setAge(long age) { snapshotNbt().putLong("Age", age); }
}
