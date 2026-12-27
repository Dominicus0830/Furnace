package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftThrowableProjectile 와 같은 자리의 중간 계층(T-264). */
public abstract class CraftThrowableProjectile extends org.bukkit.craftbukkit.entity.CraftProjectile implements org.bukkit.entity.ThrowableProjectile {

    protected CraftThrowableProjectile(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftThrowableProjectile(server, entity)}. */
    public CraftThrowableProjectile(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ThrowableItemProjectile entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    @Override
    public org.bukkit.inventory.ItemStack getItem() {
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::throwableItem, org.domi.furnace.api.item.ItemStack.EMPTY, "ThrowableProjectile#getItem");
        return org.domi.furnace.compat.paper.CompatItems.copyOf(f);
    }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) {
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setThrowableItem(f), "ThrowableProjectile#setItem");
    }
}
