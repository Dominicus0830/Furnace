package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.ExplosiveState;
import org.domi.furnace.compat.paper.EntityStates;

/** TNT 의 감싸개(Paper CraftTNTPrimed 이름·상위). */
public class CraftTNTPrimed extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.TNTPrimed {

    private static final Class<ExplosiveState> X = ExplosiveState.class;

    public CraftTNTPrimed(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftTNTPrimed(server, entity)}. */
    public CraftTNTPrimed(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.item.PrimedTnt entity) { super(server, entity); }

    @Override public float getYield() { return EntityStates.read(furnaceHandle(), X, ExplosiveState::yield, 4.0F, "Explosive#getYield"); }

    @Override public void setYield(float yield) { EntityStates.write(furnaceHandle(), X, s -> s.setYield(yield), "Explosive#setYield"); }

    @Override public boolean isIncendiary() { return EntityStates.read(furnaceHandle(), X, ExplosiveState::incendiary, false, "Explosive#isIncendiary"); }

    @Override public void setIsIncendiary(boolean isIncendiary) { EntityStates.write(furnaceHandle(), X, s -> s.setIncendiary(isIncendiary), "Explosive#setIsIncendiary"); }

    private static final Class<org.domi.furnace.api.entity.ObjectState> O = org.domi.furnace.api.entity.ObjectState.class;

    @Override public int getFuseTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::tntFuse, 0, "TNTPrimed#getFuseTicks"); }

    @Override public void setFuseTicks(int fuseTicks) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setTntFuse(fuseTicks), "TNTPrimed#setFuseTicks"); }

    @Override
    public org.bukkit.entity.Entity getSource() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::tntSource, null, "TNTPrimed#getSource");
        return id == null ? null : org.bukkit.Bukkit.getEntity(id);
    }

    /** Paper: 살아있는 엔티티만 원인으로 받고, 그 밖이면 없앤다. */
    @Override
    public void setSource(org.bukkit.entity.Entity source) {
        java.util.UUID id = source instanceof org.bukkit.entity.LivingEntity ? source.getUniqueId() : null;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setTntSource(id), "TNTPrimed#setSource");
    }

    @Override
    public void setBlockData(org.bukkit.block.data.BlockData data) {
        com.google.common.base.Preconditions.checkArgument(data != null, "The visual block data of this tnt cannot be null. To reset it just set to the TNT default block data");
        org.domi.furnace.api.world.BlockData d = ((org.bukkit.craftbukkit.block.data.CraftBlockData) data).furnace();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setTntBlock(d), "TNTPrimed#setBlockData");
    }

    @Override
    public org.bukkit.block.data.BlockData getBlockData() {
        return org.domi.furnace.compat.paper.CompatBlockData.of(org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::tntBlock, null, "TNTPrimed#getBlockData"));
    }
}
