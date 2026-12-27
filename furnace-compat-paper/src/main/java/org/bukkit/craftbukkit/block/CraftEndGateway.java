package org.bukkit.craftbukkit.block;

/** 엔드 관문 블록 상태(NBT: Age, ExactTeleport, ExitPortal). */
public class CraftEndGateway extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.EndGateway {

    public CraftEndGateway(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftEndGateway(org.bukkit.World world, net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public org.bukkit.Location getExitLocation() {
        if (!snapshotNbt().contains("ExitPortal")) return null;
        var p = snapshotNbt().getCompound("ExitPortal");
        return new org.bukkit.Location(isPlaced() ? getWorld() : null, p.getInt("X"), p.getInt("Y"), p.getInt("Z"));
    }

    @Override
    public void setExitLocation(org.bukkit.Location location) {
        if (location == null) {
            snapshotNbt().remove("ExitPortal");
            return;
        }
        if (location.getWorld() != null && !java.util.Objects.equals(location.getWorld(), getWorld())) {
            throw new IllegalArgumentException("Cannot set exit location to different world");
        }
        snapshotNbt().putCompound("ExitPortal", new org.domi.furnace.api.nbt.NbtCompound()
                .putInt("X", location.getBlockX()).putInt("Y", location.getBlockY()).putInt("Z", location.getBlockZ()));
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
