// Paper 1.21.1 CraftMetaBundle — 든 것은 minecraft:bundle_contents(아이템 목록).
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BundleMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.compat.paper.ItemLists;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaBundle extends CraftMetaItem implements BundleMeta {

    CraftMetaBundle(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.BUNDLE; }

    static final String COMPONENT = "minecraft:bundle_contents";

    @Override
    public boolean hasItems() { return !ItemLists.read(work, COMPONENT).isEmpty(); }

    @Override
    public List<org.bukkit.inventory.ItemStack> getItems() { return ImmutableList.copyOf(ItemLists.read(work, COMPONENT)); }

    @Override
    public void setItems(List<org.bukkit.inventory.ItemStack> items) {
        clearComponent(COMPONENT);
        if (items == null) return;
        for (org.bukkit.inventory.ItemStack item : items) addItem(item);
    }

    @Override
    public void addItem(org.bukkit.inventory.ItemStack item) {
        Preconditions.checkArgument(item != null && !item.isEmpty(), "item is null or empty");
        List<org.bukkit.inventory.ItemStack> list = new ArrayList<>(ItemLists.read(work, COMPONENT));
        list.add(item);
        setComponent(COMPONENT, ItemLists.write(list));
    }

    @Override
    public CraftMetaBundle clone() { return (CraftMetaBundle) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasItems()) out.put("items", getItems());
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (!(map.get("items") instanceof Iterable<?> it)) return;
        for (Object o : it) if (o instanceof org.bukkit.inventory.ItemStack item && !item.isEmpty()) addItem(item);
    }
}
