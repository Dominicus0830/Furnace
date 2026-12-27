package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftSizedFireball 와 같은 자리의 중간 계층(T-264). */
public class CraftSizedFireball extends org.bukkit.craftbukkit.entity.CraftFireball implements org.bukkit.entity.SizedFireball {

    public CraftSizedFireball(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftSizedFireball(server, entity)}. */
    public CraftSizedFireball(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.Fireball entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    @Override
    public org.bukkit.inventory.ItemStack getDisplayItem() {
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::fireballDisplayItem, org.domi.furnace.api.item.ItemStack.EMPTY, "SizedFireball#getDisplayItem");
        if (f.isEmpty()) return new org.bukkit.inventory.ItemStack(org.bukkit.Material.FIRE_CHARGE);
        return org.domi.furnace.compat.paper.CompatItems.copyOf(f);
    }

    @Override
    public void setDisplayItem(org.bukkit.inventory.ItemStack item) {
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setFireballDisplayItem(f), "SizedFireball#setDisplayItem");
    }
}
