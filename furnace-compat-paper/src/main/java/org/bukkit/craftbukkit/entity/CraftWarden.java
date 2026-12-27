package org.bukkit.craftbukkit.entity;

/** WARDEN 의 감싸개(Paper CraftWarden 이름·상위). */
public class CraftWarden extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Warden {

    public CraftWarden(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftWarden(server, entity)}. */
    public CraftWarden(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.warden.Warden entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public int getAnger() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::wardenTargetAnger, 0, "Warden#getAnger"); }

    @Override
    public int getAnger(org.bukkit.entity.Entity entity) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        java.util.UUID id = entity.getUniqueId();
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, s -> s.wardenAnger(id), 0, "Warden#getAnger");
    }

    @Override public int getHighestAnger() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::wardenHighestAnger, 0, "Warden#getHighestAnger"); }

    @Override
    public void increaseAnger(org.bukkit.entity.Entity entity, int increase) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        java.util.UUID id = entity.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.wardenIncreaseAnger(id, increase), "Warden#increaseAnger");
    }

    @Override
    public void setAnger(org.bukkit.entity.Entity entity, int anger) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        java.util.UUID id = entity.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.wardenSetAnger(id, anger), "Warden#setAnger");
    }

    @Override
    public void clearAnger(org.bukkit.entity.Entity entity) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        java.util.UUID id = entity.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.wardenClearAnger(id), "Warden#clearAnger");
    }

    @Override
    public org.bukkit.entity.LivingEntity getEntityAngryAt() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::wardenAngryAt, null, "Warden#getEntityAngryAt");
        return id == null ? null : (org.bukkit.entity.LivingEntity) org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public void setDisturbanceLocation(org.bukkit.Location location) {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        org.domi.furnace.api.world.BlockPos pos = new org.domi.furnace.api.world.BlockPos((int) Math.floor(location.getX()), (int) Math.floor(location.getY()), (int) Math.floor(location.getZ()));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.wardenDisturbance(pos), "Warden#setDisturbanceLocation");
    }

    @Override
    public org.bukkit.entity.Warden.AngerLevel getAngerLevel() {
        return switch (org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::wardenAngerLevel, 0, "Warden#getAngerLevel")) {
            case 0 -> org.bukkit.entity.Warden.AngerLevel.CALM;
            case 1 -> org.bukkit.entity.Warden.AngerLevel.AGITATED;
            case 2 -> org.bukkit.entity.Warden.AngerLevel.ANGRY;
            default -> throw new MatchException(null, null);
        };
    }
}
