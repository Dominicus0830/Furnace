package org.bukkit.craftbukkit.entity;

/** GUARDIAN 의 감싸개(Paper CraftGuardian 이름·상위). */
public class CraftGuardian extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Guardian {

    public CraftGuardian(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftGuardian(server, entity)}. */
    public CraftGuardian(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Guardian entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override
    public void setTarget(org.bukkit.entity.LivingEntity target) {
        super.setTarget(target);
        if (target == null) org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setGuardianActiveTarget(0), "Guardian#setTarget");
    }

    @Override
    public boolean setLaser(boolean activated) {
        if (activated) {
            org.bukkit.craftbukkit.entity.CraftLivingEntity target = getTarget();
            if (target == null) return false;
            int id = target.getEntityId();
            org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setGuardianActiveTarget(id), "Guardian#setLaser");
        } else {
            org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setGuardianActiveTarget(0), "Guardian#setLaser");
        }
        return true;
    }

    @Override public boolean hasLaser() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::guardianHasLaser, false, "Guardian#hasLaser"); }

    @Override public int getLaserDuration() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::guardianLaserDuration, 0, "Guardian#getLaserDuration"); }

    @Override
    public void setLaserTicks(int ticks) {
        com.google.common.base.Preconditions.checkArgument(ticks >= -10, "ticks must be >= %s. Given %s", -10, ticks);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setGuardianLaserTicks(ticks), "Guardian#setLaserTicks");
    }

    @Override public int getLaserTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::guardianLaserTicks, -10, "Guardian#getLaserTicks"); }

    @Override public boolean isElder() { return false; }

    @Override public void setElder(boolean shouldBeElder) { throw new UnsupportedOperationException("Not supported."); }

    @Override public boolean isMoving() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::guardianMoving, false, "Guardian#isMoving"); }
}
