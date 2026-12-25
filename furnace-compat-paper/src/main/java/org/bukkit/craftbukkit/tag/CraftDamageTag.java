package org.bukkit.craftbukkit.tag;

import java.util.Set;
import org.bukkit.NamespacedKey;
import org.bukkit.damage.DamageType;
import org.domi.furnace.compat.paper.CompatTags;

/** 피해 종류 태그(Paper 와 같은 이름). */
public class CraftDamageTag extends org.bukkit.craftbukkit.tag.CraftTag<DamageType> {
    public CraftDamageTag(CompatTags.Kind kind, NamespacedKey key) { super(kind, key); }

    @Override
    public boolean isTagged(DamageType item) {
        if (item == null) throw new IllegalArgumentException("item cannot be null");
        return tagged(item);
    }

    @Override
    public Set<DamageType> getValues() { return values(); }
}
