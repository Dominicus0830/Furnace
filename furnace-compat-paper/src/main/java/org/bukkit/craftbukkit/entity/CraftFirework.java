package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.ProjectileState;
import org.domi.furnace.compat.paper.EntityStates;

/** FIREWORK_ROCKET 의 감싸개(Paper CraftFirework — 서버 폭죽 로켓의 life·lifetime·붙은 대상·아이템을 ProjectileState 로 읽고 쓴다). */
public class CraftFirework extends org.bukkit.craftbukkit.entity.CraftProjectile implements org.bukkit.entity.Firework {

    private static final Class<ProjectileState> P = ProjectileState.class;

    public CraftFirework(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftFirework(server, entity)}. */
    public CraftFirework(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.FireworkRocketEntity entity) { super(server, entity); }

    @Override
    public String toString() { return "CraftFirework"; }

    @Override
    public boolean setAttachedTo(org.bukkit.entity.LivingEntity entity) {
        if (isDetonated()) return false;
        java.util.UUID id = entity == null ? null : entity.getUniqueId();
        return EntityStates.change(furnaceHandle(), P, s -> s.setFireworkAttachedTo(id), false, "Firework#setAttachedTo");
    }

    @Override
    public org.bukkit.entity.LivingEntity getAttachedTo() {
        java.util.UUID id = EntityStates.read(furnaceHandle(), P, ProjectileState::fireworkAttachedTo, null, "Firework#getAttachedTo");
        if (id == null) return null;
        org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayer(id);
        if (p != null) return p;
        return org.bukkit.Bukkit.getEntity(id) instanceof org.bukkit.entity.LivingEntity le ? le : null;
    }

    @Override
    public boolean setLife(int ticks) {
        Preconditions.checkArgument(ticks >= 0, "ticks must be greater than or equal to 0");
        if (isDetonated()) return false;
        EntityStates.write(furnaceHandle(), P, s -> s.setFireworkLife(ticks), "Firework#setLife");
        return true;
    }

    @Override
    public int getLife() { return getTicksFlown(); }

    @Override
    public boolean setMaxLife(int ticks) {
        Preconditions.checkArgument(ticks > 0, "ticks must be greater than 0");
        if (isDetonated()) return false;
        EntityStates.write(furnaceHandle(), P, s -> s.setFireworkLifetime(ticks), "Firework#setMaxLife");
        return true;
    }

    @Override
    public int getMaxLife() { return getTicksToDetonate(); }

    @Override
    public void detonate() { setLife(getMaxLife() + 1); }

    @Override
    public boolean isDetonated() { return getTicksFlown() > getTicksToDetonate(); }

    @Override
    public boolean isShotAtAngle() { return EntityStates.read(furnaceHandle(), P, ProjectileState::fireworkShotAtAngle, false, "Firework#isShotAtAngle"); }

    @Override
    public void setShotAtAngle(boolean shotAtAngle) { EntityStates.write(furnaceHandle(), P, s -> s.setFireworkShotAtAngle(shotAtAngle), "Firework#setShotAtAngle"); }

    @Override
    public java.util.UUID getSpawningEntity() { return EntityStates.read(furnaceHandle(), P, ProjectileState::fireworkSpawningEntity, null, "Firework#getSpawningEntity"); }

    @Override
    public org.bukkit.inventory.ItemStack getItem() {
        var f = EntityStates.read(furnaceHandle(), P, ProjectileState::fireworkItem, org.domi.furnace.api.item.ItemStack.EMPTY, "Firework#getItem");
        return org.domi.furnace.compat.paper.CompatItems.copyOf(f);
    }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack itemStack) {
        var f = itemStack == null ? null : org.domi.furnace.compat.paper.CompatItems.toFurnace(itemStack);
        EntityStates.write(furnaceHandle(), P, s -> s.setFireworkItem(f), "Firework#setItem");
    }

    @Override
    public org.bukkit.inventory.meta.FireworkMeta getFireworkMeta() {
        return (org.bukkit.inventory.meta.FireworkMeta) getItem().getItemMeta();
    }

    @Override
    public void setFireworkMeta(org.bukkit.inventory.meta.FireworkMeta meta) {
        org.bukkit.inventory.ItemStack item = getItem();
        item.setItemMeta(meta);
        setItem(item);
        // Paper(EntityFireworks 생성자 복사): 비행 시간이 바뀌면 폭발 시각도 다시 정한다
        java.util.Random r = java.util.concurrent.ThreadLocalRandom.current();
        setTicksToDetonate(10 * (1 + meta.getPower()) + r.nextInt(6) + r.nextInt(7));
    }

    @Override
    public int getTicksFlown() { return EntityStates.read(furnaceHandle(), P, ProjectileState::fireworkLife, 0, "Firework#getTicksFlown"); }

    @Override
    public void setTicksFlown(int ticks) { EntityStates.write(furnaceHandle(), P, s -> s.setFireworkLife(ticks), "Firework#setTicksFlown"); }

    @Override
    public int getTicksToDetonate() { return EntityStates.read(furnaceHandle(), P, ProjectileState::fireworkLifetime, 0, "Firework#getTicksToDetonate"); }

    @Override
    public void setTicksToDetonate(int ticks) { EntityStates.write(furnaceHandle(), P, s -> s.setFireworkLifetime(ticks), "Firework#setTicksToDetonate"); }
}
