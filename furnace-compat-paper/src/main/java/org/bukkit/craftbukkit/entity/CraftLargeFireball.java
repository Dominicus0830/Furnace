package org.bukkit.craftbukkit.entity;

/** FIREBALL 의 감싸개(Paper CraftLargeFireball 이름·상위). */
public class CraftLargeFireball extends org.bukkit.craftbukkit.entity.CraftSizedFireball implements org.bukkit.entity.LargeFireball {

    public CraftLargeFireball(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftLargeFireball(server, entity)}. */
    public CraftLargeFireball(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.LargeFireball entity) { super(server, entity); }

    /** Paper: 세기와 함께 ExplosionPower 도 정수로 바꾼다(서버 상태 손잡이가 둘 다 쓴다). */
    @Override
    public void setYield(float yield) { super.setYield(yield); }
}
