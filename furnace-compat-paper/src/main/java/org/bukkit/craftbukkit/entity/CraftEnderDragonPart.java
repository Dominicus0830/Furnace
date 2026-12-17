package org.bukkit.craftbukkit.entity;

/** Paper CraftEnderDragonPart: 체력·피해는 모두 본체 드래곤에 위임한다. */
public class CraftEnderDragonPart extends org.bukkit.craftbukkit.entity.CraftComplexPart implements org.bukkit.entity.EnderDragonPart {

    public CraftEnderDragonPart(org.domi.furnace.compat.paper.DragonPartHandle handle) { super(handle); }

    @Override public org.bukkit.entity.EnderDragon getParent() { return (org.bukkit.entity.EnderDragon) super.getParent(); }

    @Override public String toString() { return "CraftEnderDragonPart"; }

    @Override public void damage(double amount, org.bukkit.damage.DamageSource source) { getParent().damage(amount, source); }

    @Override public void damage(double amount) { getParent().damage(amount); }

    @Override public void damage(double amount, org.bukkit.entity.Entity source) { getParent().damage(amount, source); }

    @Override public double getHealth() { return getParent().getHealth(); }

    @Override public void setHealth(double health) { getParent().setHealth(health); }

    @Override public void heal(double amount, org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason reason) { getParent().heal(amount, reason); }

    @Override public double getAbsorptionAmount() { return getParent().getAbsorptionAmount(); }

    @Override public void setAbsorptionAmount(double amount) { getParent().setAbsorptionAmount(amount); }

    @Override public double getMaxHealth() { return getParent().getMaxHealth(); }

    @Override public void setMaxHealth(double health) { getParent().setMaxHealth(health); }

    @Override public void resetMaxHealth() { getParent().resetMaxHealth(); }
}
