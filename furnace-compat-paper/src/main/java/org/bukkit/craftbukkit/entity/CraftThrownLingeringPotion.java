package org.bukkit.craftbukkit.entity;

/** LINGERING_POTION 의 감싸개(Paper CraftThrownLingeringPotion). */
public class CraftThrownLingeringPotion extends CraftThrownPotion implements org.bukkit.entity.LingeringPotion {

    public CraftThrownLingeringPotion(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftThrownLingeringPotion(server, entity)}. */
    public CraftThrownLingeringPotion(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ThrownLingeringPotion entity) { super(server, entity); }

    @Override
    org.bukkit.Material potionItem() { return org.bukkit.Material.LINGERING_POTION; }
}
