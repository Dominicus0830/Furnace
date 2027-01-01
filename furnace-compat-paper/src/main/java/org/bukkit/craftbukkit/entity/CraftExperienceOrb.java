package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.ExperienceOrbState;
import org.domi.furnace.compat.paper.EntityStates;

/** EXPERIENCE_ORB 의 감싸개(Paper CraftExperienceOrb — 핸들 필드를 그대로 읽고 쓴다). */
public class CraftExperienceOrb extends CraftEntity implements org.bukkit.entity.ExperienceOrb {

    public CraftExperienceOrb(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftExperienceOrb(server, entity)}. */
    public CraftExperienceOrb(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.ExperienceOrb entity) { super(server, entity); }

    @Override
    public int getExperience() { return EntityStates.read(furnaceHandle(), ExperienceOrbState.class, ExperienceOrbState::value, 0, "ExperienceOrb#getExperience"); }

    @Override
    public void setExperience(int value) { EntityStates.write(furnaceHandle(), ExperienceOrbState.class, s -> s.setValue(value), "ExperienceOrb#setExperience"); }

    @Override
    public int getCount() { return EntityStates.read(furnaceHandle(), ExperienceOrbState.class, ExperienceOrbState::count, 0, "ExperienceOrb#getCount"); }

    @Override
    public void setCount(int count) { EntityStates.write(furnaceHandle(), ExperienceOrbState.class, s -> s.setCount(count), "ExperienceOrb#setCount"); }

    @Override
    public java.util.UUID getTriggerEntityId() {
        return EntityStates.read(furnaceHandle(), ExperienceOrbState.class, ExperienceOrbState::triggerEntityId, null, "ExperienceOrb#getTriggerEntityId");
    }

    @Override
    public java.util.UUID getSourceEntityId() {
        return EntityStates.read(furnaceHandle(), ExperienceOrbState.class, ExperienceOrbState::sourceEntityId, null, "ExperienceOrb#getSourceEntityId");
    }

    @Override
    public SpawnReason getSpawnReason() {
        String r = EntityStates.read(furnaceHandle(), ExperienceOrbState.class, ExperienceOrbState::spawnReason, "UNKNOWN", "ExperienceOrb#getSpawnReason");
        return SpawnReason.valueOf(r);
    }

    @Override
    public String toString() { return "CraftExperienceOrb"; }
}
