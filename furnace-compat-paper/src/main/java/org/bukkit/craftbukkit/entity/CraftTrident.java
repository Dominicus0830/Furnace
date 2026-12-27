package org.bukkit.craftbukkit.entity;

/** TRIDENT 의 감싸개(Paper CraftTrident 이름·상위). */
public class CraftTrident extends org.bukkit.craftbukkit.entity.CraftArrow implements org.bukkit.entity.Trident {

    public CraftTrident(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftTrident(server, entity)}. */
    public CraftTrident(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ThrownTrident entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    @Override public int getLoyaltyLevel() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::tridentLoyalty, 0, "Trident#getLoyaltyLevel"); }

    @Override
    public void setLoyaltyLevel(int loyaltyLevel) {
        if (!(0 <= loyaltyLevel && loyaltyLevel <= 127)) throw new IllegalArgumentException("The loyalty level has to be between 0 and 127");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setTridentLoyalty(loyaltyLevel), "Trident#setLoyaltyLevel");
    }

    @Override public boolean hasGlint() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::tridentFoil, false, "Trident#hasGlint"); }

    @Override public void setGlint(boolean glint) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setTridentFoil(glint), "Trident#setGlint"); }

    @Override public boolean hasDealtDamage() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::tridentDealtDamage, false, "Trident#hasDealtDamage"); }

    @Override public void setHasDealtDamage(boolean hasDealtDamage) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setTridentDealtDamage(hasDealtDamage), "Trident#setHasDealtDamage"); }

    @Override
    public org.bukkit.inventory.ItemStack getItem() { return getItemStack().clone(); }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) {
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.ProjectileState.class, s -> s.setTridentItem(f), "Trident#setItem");
    }
}
