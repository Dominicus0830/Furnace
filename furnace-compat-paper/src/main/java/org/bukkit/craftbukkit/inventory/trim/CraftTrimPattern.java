package org.bukkit.craftbukkit.inventory.trim;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/** Paper CraftTrimPattern: 키마다 한 객체만 만든다({@link org.domi.furnace.compat.paper.TrimRegistry}). */
public final class CraftTrimPattern implements TrimPattern {

    private final NamespacedKey key;

    public CraftTrimPattern(NamespacedKey key) { this.key = key; }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public String toString() { return "TrimPattern{" + key + "}"; }
}
