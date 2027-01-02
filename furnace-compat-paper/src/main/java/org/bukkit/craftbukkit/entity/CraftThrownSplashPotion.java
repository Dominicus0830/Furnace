package org.bukkit.craftbukkit.entity;

/** SPLASH_POTION 의 감싸개(Paper CraftThrownSplashPotion). */
public class CraftThrownSplashPotion extends CraftThrownPotion implements org.bukkit.entity.SplashPotion {

    public CraftThrownSplashPotion(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftThrownSplashPotion(server, entity)}. */
    public CraftThrownSplashPotion(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ThrownSplashPotion entity) { super(server, entity); }

    @Override
    org.bukkit.Material potionItem() { return org.bukkit.Material.SPLASH_POTION; }
}
