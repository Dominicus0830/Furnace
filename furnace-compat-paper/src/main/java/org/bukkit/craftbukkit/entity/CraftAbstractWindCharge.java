// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftAbstractWindCharge 와 같은 자리의 중간 계층(T-264). */
public abstract class CraftAbstractWindCharge extends org.bukkit.craftbukkit.entity.CraftFireball implements org.bukkit.entity.AbstractWindCharge {

    protected CraftAbstractWindCharge(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftAbstractWindCharge(server, entity)}. */
    public CraftAbstractWindCharge(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge entity) { super(server, entity); }

    @Override
    public void explode() {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.ProjectileState.class, org.domi.furnace.api.entity.ProjectileState::windChargeExplode, "AbstractWindCharge#explode");
    }
}
