// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** CREAKING 의 감싸개(Paper CraftCreaking 이름·상위). */
public class CraftCreaking extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Creaking {

    public CraftCreaking(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override
    public void activate(org.bukkit.entity.Player player) { throw new UnsupportedOperationException("Creaking#activate is not supported by Furnace yet"); }

    @Override
    public void deactivate() { throw new UnsupportedOperationException("Creaking#deactivate is not supported by Furnace yet"); }

    @Override
    public org.bukkit.Location getHome() { throw new UnsupportedOperationException("Creaking#getHome is not supported by Furnace yet"); }

    @Override
    public boolean isActive() { throw new UnsupportedOperationException("Creaking#isActive is not supported by Furnace yet"); }
}
