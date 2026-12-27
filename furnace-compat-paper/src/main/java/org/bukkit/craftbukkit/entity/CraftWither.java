package org.bukkit.craftbukkit.entity;

/** WITHER 의 감싸개(Paper CraftWither 이름·상위). */
public class CraftWither extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Wither, com.destroystokyo.paper.entity.CraftRangedEntity {

    /** Paper: 만들 때 한 번 감싼 bossEvent(같은 객체를 돌려준다). */
    private final org.bukkit.boss.BossBar bossBar;

    public CraftWither(org.domi.furnace.api.entity.Mob handle) {
        super(handle);
        bossBar = new org.domi.furnace.compat.paper.WitherBossBar(handle);
    }

    public CraftWither(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.boss.wither.WitherBoss entity) {
        super(server, entity);
        bossBar = furnaceRoot() instanceof CraftWither w && w != this ? w.bossBar : new org.domi.furnace.compat.paper.WitherBossBar(furnaceHandle());
    }

    /** Paper Boss#getBossBar(위더): 위더의 보스바 — 이름·색·깃발·보는 사람을 바꾸면 그 위더 막대가 바뀐다. */
    @Override
    public org.bukkit.boss.BossBar getBossBar() { return bossBar; }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override
    public org.bukkit.entity.LivingEntity getTarget(org.bukkit.entity.Wither.Head head) {
        com.google.common.base.Preconditions.checkArgument(head != null, "head cannot be null");
        int h = head.ordinal();
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, s -> s.witherHeadTargetUuid(h), null, "Wither#getTarget");
        return id == null ? null : (org.bukkit.entity.LivingEntity) org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public void setTarget(org.bukkit.entity.Wither.Head head, org.bukkit.entity.LivingEntity livingEntity) {
        com.google.common.base.Preconditions.checkArgument(head != null, "head cannot be null");
        int id = livingEntity != null ? livingEntity.getEntityId() : 0;
        switch (head) {
            case CENTER -> org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWitherHeadTarget0(id), "Wither#setTarget");
            case LEFT -> org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWitherHeadTarget1(id), "Wither#setTarget");
            case RIGHT -> org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWitherHeadTarget2(id), "Wither#setTarget");
        }
    }

    @Override public int getInvulnerableTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::witherInvulnerableTicks, 0, "Wither#getInvulnerableTicks"); }

    @Override public void setInvulnerableTicks(int ticks) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWitherInvulnerableTicks(ticks), "Wither#setInvulnerableTicks"); }

    @Override public int getInvulnerabilityTicks() { return getInvulnerableTicks(); }

    @Override
    public void setInvulnerabilityTicks(int ticks) {
        com.google.common.base.Preconditions.checkArgument(ticks >= 0, "ticks must be >=0");
        setInvulnerableTicks(ticks);
    }

    @Override public void enterInvulnerabilityPhase() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWitherEnterInvulnerability(true), "Wither#enterInvulnerabilityPhase"); }

    @Override public boolean isCharged() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::witherCharged, false, "Wither#isCharged"); }

    @Override public boolean canTravelThroughPortals() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::witherCanTravelThroughPortals, false, "Wither#canTravelThroughPortals"); }

    @Override public void setCanTravelThroughPortals(boolean value) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWitherCanTravelThroughPortals(value), "Wither#setCanTravelThroughPortals"); }
}
