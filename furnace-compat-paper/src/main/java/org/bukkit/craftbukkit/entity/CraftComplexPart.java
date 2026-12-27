package org.bukkit.craftbukkit.entity;

/** Paper CraftComplexPart: 여러 몸통 엔티티의 한 부분 — 유효성은 본체를 따른다. */
public class CraftComplexPart extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.ComplexEntityPart {

    public CraftComplexPart(org.domi.furnace.compat.paper.DragonPartHandle handle) { super(handle); }

    /** Paper {@code CraftComplexPart(server, entity)}. */
    public CraftComplexPart(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.boss.EnderDragonPart entity) { super(server, entity); }

    @Override public org.bukkit.entity.ComplexLivingEntity getParent() {
        return (org.bukkit.entity.ComplexLivingEntity) org.domi.furnace.compat.paper.Compat.entity(((org.domi.furnace.compat.paper.DragonPartHandle) furnaceHandle()).parent());
    }

    @Override public org.bukkit.event.entity.EntityDamageEvent getLastDamageCause() { return getParent().getLastDamageCause(); }

    @Override public void setLastDamageCause(org.bukkit.event.entity.EntityDamageEvent event) { getParent().setLastDamageCause(event); }

    @Override public boolean isValid() { return getParent().isValid(); }

    @Override public String toString() { return "CraftComplexPart"; }
}
