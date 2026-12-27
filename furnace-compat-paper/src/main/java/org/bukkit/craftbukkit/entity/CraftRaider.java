package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** Paper 1.21.1 CraftRaider 와 같은 자리의 중간 계층(T-264). */
public abstract class CraftRaider extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Raider {

    private static final Class<MobState> M = MobState.class;

    protected CraftRaider(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftRaider(server, entity)}. */
    public CraftRaider(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.raid.Raider entity) { super(server, entity); }

    @Override
    public void setRaid(org.bukkit.Raid raid) {
        int id = raid == null ? -1 : ((org.bukkit.craftbukkit.CraftRaid) raid).furnaceId();
        EntityStates.write(furnaceHandle(), M, s -> s.setRaiderRaidId(id), "Raider#setRaid");
    }

    @Override
    public org.bukkit.Raid getRaid() {
        int id = EntityStates.read(furnaceHandle(), M, MobState::raiderRaidId, -1, "Raider#getRaid");
        if (id < 0) return null;
        for (org.bukkit.Raid raid : getWorld().getRaids()) {
            if (((org.bukkit.craftbukkit.CraftRaid) raid).furnaceId() == id) return raid;
        }
        return null;
    }

    @Override
    public int getWave() { return EntityStates.read(furnaceHandle(), M, MobState::raiderWave, 0, "Raider#getWave"); }

    @Override
    public void setWave(int wave) {
        Preconditions.checkArgument(wave >= 0, "wave must be >= 0");
        EntityStates.write(furnaceHandle(), M, s -> s.setRaiderWave(wave), "Raider#setWave");
    }

    @Override
    public org.bukkit.block.Block getPatrolTarget() {
        org.domi.furnace.api.world.BlockPos p = EntityStates.read(furnaceHandle(), M, MobState::raiderPatrolTarget, null, "Raider#getPatrolTarget");
        return p == null ? null : getWorld().getBlockAt(p.x(), p.y(), p.z());
    }

    @Override
    public void setPatrolTarget(org.bukkit.block.Block block) {
        org.domi.furnace.api.world.BlockPos p = null;
        if (block != null) {
            Preconditions.checkArgument(block.getWorld().equals(getWorld()), "Block must be in same world");
            p = new org.domi.furnace.api.world.BlockPos(block.getX(), block.getY(), block.getZ());
        }
        org.domi.furnace.api.world.BlockPos target = p;
        EntityStates.write(furnaceHandle(), M, s -> s.setRaiderPatrolTarget(target), "Raider#setPatrolTarget");
    }

    @Override
    public boolean isPatrolLeader() { return EntityStates.read(furnaceHandle(), M, MobState::raiderPatrolLeader, false, "Raider#isPatrolLeader"); }

    @Override
    public void setPatrolLeader(boolean leader) { EntityStates.write(furnaceHandle(), M, s -> s.setRaiderPatrolLeader(leader), "Raider#setPatrolLeader"); }

    @Override
    public boolean isCanJoinRaid() { return EntityStates.read(furnaceHandle(), M, MobState::raiderCanJoinRaid, false, "Raider#isCanJoinRaid"); }

    @Override
    public void setCanJoinRaid(boolean join) { EntityStates.write(furnaceHandle(), M, s -> s.setRaiderCanJoinRaid(join), "Raider#setCanJoinRaid"); }

    @Override
    public int getTicksOutsideRaid() { return EntityStates.read(furnaceHandle(), M, MobState::raiderTicksOutsideRaid, 0, "Raider#getTicksOutsideRaid"); }

    @Override
    public void setTicksOutsideRaid(int ticks) {
        Preconditions.checkArgument(ticks >= 0, "ticks must be >= 0");
        EntityStates.write(furnaceHandle(), M, s -> s.setRaiderTicksOutsideRaid(ticks), "Raider#setTicksOutsideRaid");
    }

    @Override
    public boolean isCelebrating() { return EntityStates.read(furnaceHandle(), M, MobState::raiderCelebrating, false, "Raider#isCelebrating"); }

    @Override
    public void setCelebrating(boolean celebrating) { EntityStates.write(furnaceHandle(), M, s -> s.setRaiderCelebrating(celebrating), "Raider#setCelebrating"); }

    @Override
    public org.bukkit.Sound getCelebrationSound() {
        String key = EntityStates.read(furnaceHandle(), M, MobState::raiderCelebrateSound, null, "Raider#getCelebrationSound");
        org.bukkit.Sound sound = key == null ? null : org.bukkit.Registry.SOUNDS.get(org.bukkit.NamespacedKey.fromString(key));
        if (sound == null) throw new IllegalArgumentException();
        return sound;
    }
}
