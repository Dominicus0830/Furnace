package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** FROG 의 감싸개(Paper CraftFrog 이름·상위). */
public class CraftFrog extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Frog {

    private static final Class<MobState> M = MobState.class;

    public CraftFrog(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftFrog(server, entity)}. */
    public CraftFrog(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.frog.Frog entity) { super(server, entity); }

    @Override
    public org.bukkit.entity.Entity getTongueTarget() {
        java.util.UUID id = EntityStates.read(furnaceHandle(), M, MobState::frogTongueTarget, null, "Frog#getTongueTarget");
        return id == null ? null : org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public void setTongueTarget(org.bukkit.entity.Entity target) {
        java.util.UUID id = target == null ? null : target.getUniqueId();
        EntityStates.write(furnaceHandle(), M, s -> s.setFrogTongueTarget(id), "Frog#setTongueTarget");
    }

    @Override
    public Variant getVariant() {
        return org.bukkit.Registry.FROG_VARIANT.get(CraftVillager.key(EntityStates.read(furnaceHandle(), M, MobState::frogVariant, "minecraft:temperate", "Frog#getVariant")));
    }

    @Override
    public void setVariant(Variant variant) {
        com.google.common.base.Preconditions.checkArgument(variant != null, "variant");
        String key = variant.getKey().toString();
        EntityStates.write(furnaceHandle(), M, s -> s.setFrogVariant(key), "Frog#setVariant");
    }

}
