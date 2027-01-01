package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** CREEPER 의 감싸개(Paper CraftCreeper 이름·상위). */
public class CraftCreeper extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Creeper {

    private static final Class<MobState> M = MobState.class;

    public CraftCreeper(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCreeper(server, entity)}. */
    public CraftCreeper(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Creeper entity) { super(server, entity); }

    @Override public boolean isPowered() { return EntityStates.read(furnaceHandle(), M, MobState::creeperPowered, false, "Creeper#isPowered"); }

    /** Paper: 구조물 생성 중이 아니면 CreeperPowerEvent(SET_ON·SET_OFF) — 값이 같아도 낸다. */
    @Override public void setPowered(boolean value) { EntityStates.write(furnaceHandle(), M, s -> s.setCreeperPowered(value), "Creeper#setPowered"); }

    @Override
    public void setMaxFuseTicks(int ticks) {
        Preconditions.checkArgument(ticks >= 0, "ticks < 0");
        EntityStates.write(furnaceHandle(), M, s -> s.setCreeperMaxFuse(ticks), "Creeper#setMaxFuseTicks");
    }

    @Override public int getMaxFuseTicks() { return EntityStates.read(furnaceHandle(), M, MobState::creeperMaxFuse, 30, "Creeper#getMaxFuseTicks"); }

    @Override
    public void setFuseTicks(int ticks) {
        Preconditions.checkArgument(ticks >= 0, "ticks < 0");
        Preconditions.checkArgument(ticks <= getMaxFuseTicks(), "ticks > maxFuseTicks");
        EntityStates.write(furnaceHandle(), M, s -> s.setCreeperFuse(ticks), "Creeper#setFuseTicks");
    }

    @Override public int getFuseTicks() { return EntityStates.read(furnaceHandle(), M, MobState::creeperFuse, 0, "Creeper#getFuseTicks"); }

    @Override
    public void setExplosionRadius(int radius) {
        Preconditions.checkArgument(radius >= 0, "radius < 0");
        EntityStates.write(furnaceHandle(), M, s -> s.setCreeperExplosionRadius(radius), "Creeper#setExplosionRadius");
    }

    @Override public int getExplosionRadius() { return EntityStates.read(furnaceHandle(), M, MobState::creeperExplosionRadius, 3, "Creeper#getExplosionRadius"); }

    @Override public void explode() { EntityStates.write(furnaceHandle(), M, MobState::creeperExplode, "Creeper#explode"); }

    @Override
    public void ignite(org.bukkit.entity.Entity entity) {
        Preconditions.checkNotNull(entity, "entity cannot be null");
        java.util.UUID id = ((CraftEntity) entity).furnaceHandle().uniqueId();
        EntityStates.write(furnaceHandle(), M, s -> s.creeperIgnite(id), "Creeper#ignite");
    }

    @Override public void ignite() { EntityStates.write(furnaceHandle(), M, s -> s.creeperIgnite(null), "Creeper#ignite"); }

    @Override
    public org.bukkit.entity.Entity getIgniter() {
        java.util.UUID id = EntityStates.read(furnaceHandle(), M, MobState::creeperIgniter, null, "Creeper#getIgniter");
        return id == null ? null : org.bukkit.Bukkit.getEntity(id);
    }

    @Override public void setIgnited(boolean ignited) { EntityStates.write(furnaceHandle(), M, s -> s.setCreeperIgnited(ignited), "Creeper#setIgnited"); }

    @Override public boolean isIgnited() { return EntityStates.read(furnaceHandle(), M, MobState::creeperIgnited, false, "Creeper#isIgnited"); }
}
