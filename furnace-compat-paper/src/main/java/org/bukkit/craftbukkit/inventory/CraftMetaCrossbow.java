// Paper 1.21.1 CraftMetaCrossbow — 장전된 것은 minecraft:charged_projectiles(아이템 목록).
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.compat.paper.ItemLists;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaCrossbow extends CraftMetaItem implements CrossbowMeta {

    CraftMetaCrossbow(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.CROSSBOW; }

    static final String COMPONENT = "minecraft:charged_projectiles";

    @Override
    public boolean hasChargedProjectiles() { return !ItemLists.read(work, COMPONENT).isEmpty(); }

    @Override
    public List<org.bukkit.inventory.ItemStack> getChargedProjectiles() { return ImmutableList.copyOf(ItemLists.read(work, COMPONENT)); }

    @Override
    public void setChargedProjectiles(List<org.bukkit.inventory.ItemStack> items) {
        clearComponent(COMPONENT);
        if (items == null) return;
        for (org.bukkit.inventory.ItemStack item : items) addChargedProjectile(item);
    }

    @Override
    public void addChargedProjectile(org.bukkit.inventory.ItemStack item) {
        Preconditions.checkArgument(item != null, "item");
        Preconditions.checkArgument(!item.isEmpty(), "Item cannot be empty");
        List<org.bukkit.inventory.ItemStack> list = new ArrayList<>(ItemLists.read(work, COMPONENT));
        list.add(item);
        setComponent(COMPONENT, ItemLists.write(list));
    }

    @Override
    public CraftMetaCrossbow clone() { return (CraftMetaCrossbow) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasChargedProjectiles()) out.put("charged-projectiles", getChargedProjectiles());
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (!(map.get("charged-projectiles") instanceof Iterable<?> it)) return;
        for (Object o : it) if (o instanceof org.bukkit.inventory.ItemStack item && !item.isEmpty()) addChargedProjectile(item);
    }
}
