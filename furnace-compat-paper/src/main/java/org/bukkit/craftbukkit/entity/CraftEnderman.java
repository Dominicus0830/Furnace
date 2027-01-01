package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** ENDERMAN 의 감싸개(Paper CraftEnderman). */
public class CraftEnderman extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Enderman {

    private static final Class<MobState> M = MobState.class;

    public CraftEnderman(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftEnderman(server, entity)}. */
    public CraftEnderman(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.EnderMan entity) { super(server, entity); }

    @Override
    public org.bukkit.block.data.BlockData getCarriedBlock() {
        org.domi.furnace.api.world.BlockData d = EntityStates.read(furnaceHandle(), M, MobState::endermanCarried, null, "Enderman#getCarriedBlock");
        return d == null ? null : org.domi.furnace.compat.paper.CompatBlockData.of(d);
    }

    @Override
    public void setCarriedBlock(org.bukkit.block.data.BlockData blockData) {
        org.domi.furnace.api.world.BlockData d = blockData == null ? null : ((org.bukkit.craftbukkit.block.data.CraftBlockData) blockData).furnace();
        EntityStates.write(furnaceHandle(), M, s -> s.setEndermanCarried(d), "Enderman#setCarriedBlock");
    }

    @Override public boolean isScreaming() { return EntityStates.read(furnaceHandle(), M, MobState::endermanScreaming, false, "Enderman#isScreaming"); }

    @Override public void setScreaming(boolean screaming) { EntityStates.write(furnaceHandle(), M, s -> s.setEndermanScreaming(screaming), "Enderman#setScreaming"); }

    @Override public boolean hasBeenStaredAt() { return EntityStates.read(furnaceHandle(), M, MobState::endermanStaredAt, false, "Enderman#hasBeenStaredAt"); }

    @Override public void setHasBeenStaredAt(boolean hasBeenStaredAt) { EntityStates.write(furnaceHandle(), M, s -> s.setEndermanStaredAt(hasBeenStaredAt), "Enderman#setHasBeenStaredAt"); }

    @Override public boolean teleportRandomly() { return teleport(); }

    @Override public boolean teleport() { return EntityStates.change(furnaceHandle(), M, MobState::endermanTeleport, false, "Enderman#teleport"); }

    @Override
    public boolean teleportTowards(org.bukkit.entity.Entity entity) {
        Preconditions.checkArgument(entity != null, "entity cannot be null");
        java.util.UUID id = entity.getUniqueId();
        return EntityStates.change(furnaceHandle(), M, s -> s.endermanTeleportTowards(id), false, "Enderman#teleportTowards");
    }

    @Override
    public org.bukkit.material.MaterialData getCarriedMaterial() {
        org.bukkit.block.data.BlockData d = getCarriedBlock();
        return new org.bukkit.material.MaterialData(d == null ? org.bukkit.Material.AIR : d.getMaterial());
    }

    @Override
    public void setCarriedMaterial(org.bukkit.material.MaterialData data) {
        setCarriedBlock(data.getItemType().createBlockData());
    }
}
