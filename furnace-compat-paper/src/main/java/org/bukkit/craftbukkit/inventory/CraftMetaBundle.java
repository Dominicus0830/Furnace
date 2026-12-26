package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;
import org.domi.furnace.compat.paper.ItemLists;

/** 꾸러미: 든 아이템(Items). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaBundle extends CraftMetaItem implements BundleMeta {

    static final ItemMetaKey ITEMS = new ItemMetaKey("Items", "items");

    private List<ItemStack> items;

    CraftMetaBundle(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaBundle other && other.hasItems()) items = new ArrayList<>(other.items);
    }

    CraftMetaBundle(CompoundTag tag) {
        super(tag);
        if (tag.contains(ITEMS.NBT, Tag.TAG_LIST)) addFilled(ItemLists.read(tag.getList(ITEMS.NBT, Tag.TAG_COMPOUND)));
    }

    CraftMetaBundle(Map<String, Object> map) {
        super(map);
        Iterable<?> from = SerializableMeta.getObject(Iterable.class, map, ITEMS.BUKKIT, true);
        if (from != null) addFilled(from);
    }

    private void addFilled(Iterable<?> from) {
        for (Object o : from) if (o instanceof ItemStack item && !item.getType().isAir()) addItem(item);
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (hasItems()) tag.put(ITEMS.NBT, ItemLists.write(items));
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.BUNDLE; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isBundleEmpty(); }

    boolean isBundleEmpty() { return !hasItems(); }

    @Override
    public boolean hasItems() { return items != null && !items.isEmpty(); }

    @Override
    public List<ItemStack> getItems() { return items == null ? ImmutableList.of() : ImmutableList.copyOf(items); }

    @Override
    public void setItems(List<ItemStack> items) {
        this.items = null;
        if (items == null) return;
        for (ItemStack item : items) addItem(item);
    }

    @Override
    public void addItem(ItemStack item) {
        Preconditions.checkArgument(item != null && !item.getType().isAir(), "item is null or air");
        if (items == null) items = new ArrayList<>();
        items.add(item);
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaBundle that) || (hasItems() ? that.hasItems() && items.equals(that.items) : !that.hasItems());
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaBundle || isBundleEmpty()); }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasItems() ? CraftMetaBundle.class.hashCode() ^ (61 * hash + items.hashCode()) : hash;
    }

    @Override
    public CraftMetaBundle clone() { return (CraftMetaBundle) super.clone(); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasItems()) builder.put(ITEMS.BUKKIT, items);
        return builder;
    }
}
