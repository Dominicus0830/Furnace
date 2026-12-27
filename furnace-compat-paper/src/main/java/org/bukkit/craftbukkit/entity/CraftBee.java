package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** BEE 의 감싸개(Paper CraftBee). */
public class CraftBee extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Bee {

    private static final Class<MobState> M = MobState.class;

    public CraftBee(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftBee(server, entity)}. */
    public CraftBee(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Bee entity) { super(server, entity); }

    private org.bukkit.Location at(org.domi.furnace.api.world.BlockPos p) { return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z()); }

    private static org.domi.furnace.api.world.BlockPos pos(org.bukkit.Location l) {
        return l == null ? null : new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ());
    }

    @Override public org.bukkit.Location getHive() { return at(EntityStates.read(furnaceHandle(), M, MobState::beeHive, null, "Bee#getHive")); }

    @Override
    public void setHive(org.bukkit.Location location) {
        Preconditions.checkArgument(location == null || getWorld().equals(location.getWorld()), "Hive must be in same world");
        var p = pos(location);
        EntityStates.write(furnaceHandle(), M, s -> s.setBeeHive(p), "Bee#setHive");
    }

    @Override public org.bukkit.Location getFlower() { return at(EntityStates.read(furnaceHandle(), M, MobState::beeFlower, null, "Bee#getFlower")); }

    @Override
    public void setFlower(org.bukkit.Location location) {
        Preconditions.checkArgument(location == null || getWorld().equals(location.getWorld()), "Flower must be in same world");
        var p = pos(location);
        EntityStates.write(furnaceHandle(), M, s -> s.setBeeFlower(p), "Bee#setFlower");
    }

    @Override public boolean hasNectar() { return EntityStates.read(furnaceHandle(), M, MobState::beeNectar, false, "Bee#hasNectar"); }

    @Override public void setHasNectar(boolean nectar) { EntityStates.write(furnaceHandle(), M, s -> s.setBeeNectar(nectar), "Bee#setHasNectar"); }

    @Override public boolean hasStung() { return EntityStates.read(furnaceHandle(), M, MobState::beeStung, false, "Bee#hasStung"); }

    @Override public void setHasStung(boolean stung) { EntityStates.write(furnaceHandle(), M, s -> s.setBeeStung(stung), "Bee#setHasStung"); }

    @Override public int getAnger() { return EntityStates.read(furnaceHandle(), M, MobState::angerTime, 0, "Bee#getAnger"); }

    @Override public void setAnger(int anger) { EntityStates.write(furnaceHandle(), M, s -> s.setAngerTime(anger), "Bee#setAnger"); }

    @Override public int getCannotEnterHiveTicks() { return EntityStates.read(furnaceHandle(), M, MobState::beeHiveCooldown, 0, "Bee#getCannotEnterHiveTicks"); }

    @Override public void setCannotEnterHiveTicks(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setBeeHiveCooldown(ticks), "Bee#setCannotEnterHiveTicks"); }

    @Override
    public void setRollingOverride(net.kyori.adventure.util.TriState rolling) {
        Boolean v = rolling.toBoolean();
        EntityStates.write(furnaceHandle(), M, s -> s.setBeeRollingOverride(v), "Bee#setRollingOverride");
    }

    @Override
    public net.kyori.adventure.util.TriState getRollingOverride() {
        return net.kyori.adventure.util.TriState.byBoolean(EntityStates.read(furnaceHandle(), M, MobState::beeRollingOverride, null, "Bee#getRollingOverride"));
    }

    @Override public boolean isRolling() { return getRollingOverride().toBooleanOrElse(EntityStates.read(furnaceHandle(), M, MobState::beeRolling, false, "Bee#isRolling")); }

    @Override public void setCropsGrownSincePollination(int crops) { EntityStates.write(furnaceHandle(), M, s -> s.setBeeCropsGrown(crops), "Bee#setCropsGrownSincePollination"); }

    @Override public int getCropsGrownSincePollination() { return EntityStates.read(furnaceHandle(), M, MobState::beeCropsGrown, 0, "Bee#getCropsGrownSincePollination"); }

    @Override public void setTicksSincePollination(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setBeeTicksSincePollination(ticks), "Bee#setTicksSincePollination"); }

    @Override public int getTicksSincePollination() { return EntityStates.read(furnaceHandle(), M, MobState::beeTicksSincePollination, 0, "Bee#getTicksSincePollination"); }
}
