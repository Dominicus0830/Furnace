package org.bukkit.craftbukkit.entity;

/** ENDER_DRAGON 의 감싸개(Paper CraftEnderDragon 이름·상위). */
public class CraftEnderDragon extends org.bukkit.craftbukkit.entity.CraftMob implements org.bukkit.entity.EnderDragon, org.bukkit.craftbukkit.entity.CraftEnemy {

    public CraftEnderDragon(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftEnderDragon(server, entity)}. */
    public CraftEnderDragon(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.boss.enderdragon.EnderDragon entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    private volatile java.util.Set<org.bukkit.entity.ComplexEntityPart> parts;

    /** Paper: 바닐라 subEntities 순서(머리·목·몸통·꼬리 3·날개 2)의 부분들, 같은 객체를 돌려준다. */
    @Override
    public java.util.Set<org.bukkit.entity.ComplexEntityPart> getParts() {
        var cur = parts;
        if (cur != null) return cur;
        var boxes = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::dragonPartBoxes, null, "EnderDragon#getParts");
        var set = new java.util.LinkedHashSet<org.bukkit.entity.ComplexEntityPart>();
        if (boxes != null) {
            for (int i = 0; i < boxes.size(); i++) set.add(new CraftEnderDragonPart(new org.domi.furnace.compat.paper.DragonPartHandle(furnaceHandle(), i, boxes.get(i))));
            parts = cur = java.util.Collections.unmodifiableSet(set);
            return cur;
        }
        return java.util.Collections.emptySet();
    }

    @Override public org.bukkit.entity.EnderDragon.Phase getPhase() { return org.bukkit.entity.EnderDragon.Phase.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::dragonPhase, 0, "EnderDragon#getPhase")]; }

    @Override
    public void setPhase(org.bukkit.entity.EnderDragon.Phase phase) {
        int id = phase.ordinal();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setDragonPhase(id), "EnderDragon#setPhase");
    }

    /** Paper: 이 드래곤이 그 월드 전투의 드래곤일 때만(바닐라 EnderDragon.dragonFight). */
    @Override
    public org.bukkit.boss.DragonBattle getDragonBattle() {
        boolean fight = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::dragonHasFight, false, "EnderDragon#getDragonBattle");
        return fight ? new org.bukkit.craftbukkit.boss.CraftDragonBattle(((org.bukkit.craftbukkit.CraftWorld) getWorld()).furnaceHandle().dimension()) : null;
    }

    @Override
    public org.bukkit.boss.BossBar getBossBar() {
        org.bukkit.boss.DragonBattle battle = getDragonBattle();
        return battle != null ? battle.getBossBar() : null;
    }

    @Override public int getDeathAnimationTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::dragonDeathTicks, 0, "EnderDragon#getDeathAnimationTicks"); }

    @Override
    public org.bukkit.Location getPodium() {
        org.domi.furnace.api.world.BlockPos p = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::dragonPodium, null, "EnderDragon#getPodium");
        return new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z());
    }

    @Override
    public void setPodium(org.bukkit.Location location) {
        org.domi.furnace.api.world.BlockPos p = null;
        if (location != null) {
            if (!location.getWorld().equals(getWorld())) throw new IllegalArgumentException("You cannot set a podium in a different world to where the dragon is");
            p = new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        }
        org.domi.furnace.api.world.BlockPos fp = p;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setDragonPodium(fp), "EnderDragon#setPodium");
    }
}
