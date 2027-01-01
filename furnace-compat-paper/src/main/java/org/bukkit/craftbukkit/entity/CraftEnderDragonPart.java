package org.bukkit.craftbukkit.entity;

/** Paper CraftEnderDragonPart: 체력·피해는 모두 본체 드래곤에 위임한다. */
public class CraftEnderDragonPart extends org.bukkit.craftbukkit.entity.CraftComplexPart implements org.bukkit.entity.EnderDragonPart {

    public CraftEnderDragonPart(org.domi.furnace.compat.paper.DragonPartHandle handle) { super(handle); }

    /** Paper {@code CraftEnderDragonPart(server, entity)}. */
    public CraftEnderDragonPart(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.boss.EnderDragonPart entity) { super(server, entity); }

    @Override public org.bukkit.entity.EnderDragon getParent() { return (org.bukkit.entity.EnderDragon) super.getParent(); }

    @Override public String toString() { return "CraftEnderDragonPart"; }

    /** Paper getHandle() 은 그 부위(EnderDragonPart) 자체다 — 본체 종류의 엔티티 shim 이 아니다. */
    @Override
    protected net.minecraft.world.entity.Entity createHandle() {
        return org.domi.furnace.compat.nms.NmsKinds.create("net.minecraft.world.entity.boss.EnderDragonPart", net.minecraft.world.entity.Entity.class, this);
    }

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
