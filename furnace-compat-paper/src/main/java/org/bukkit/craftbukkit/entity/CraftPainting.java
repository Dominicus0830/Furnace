package org.bukkit.craftbukkit.entity;

import org.bukkit.Art;
import org.domi.furnace.api.entity.ObjectState;
import org.domi.furnace.compat.paper.EntityStates;

/** PAINTING 의 감싸개(Paper CraftPainting). */
public class CraftPainting extends org.bukkit.craftbukkit.entity.CraftHanging implements org.bukkit.entity.Painting {

    public CraftPainting(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftPainting(server, entity)}. */
    public CraftPainting(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.decoration.Painting entity) { super(server, entity); }

    @Override
    public Art getArt() {
        String v = EntityStates.read(furnaceHandle(), O, ObjectState::paintingVariant, "minecraft:kebab", "Painting#getArt");
        String key = v.substring(v.indexOf(':') + 1);
        for (Art a : Art.values()) if (a.getKey().getKey().equals(key)) return a;
        throw new IllegalStateException("unknown painting variant " + v);
    }

    @Override
    public boolean setArt(Art art) { return setArt(art, false); }

    @Override
    public boolean setArt(Art art, boolean force) {
        com.google.common.base.Preconditions.checkArgument(art != null, "Art cannot be null");
        String name = art.getKey().toString();
        return EntityStates.change(furnaceHandle(), O, s -> s.setPaintingVariant(name, force), false, "Painting#setArt");
    }

    @Override
    public String toString() { return "CraftPainting{art=" + getArt() + "}"; }
}
