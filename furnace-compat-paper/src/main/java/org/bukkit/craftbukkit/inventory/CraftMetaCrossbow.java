package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.domi.furnace.compat.paper.ItemLists;

/** 쇠뇌: 장전 여부(Charged — 메타를 쓰면 늘 적힌다)와 장전된 것(ChargedProjectiles). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaCrossbow extends CraftMetaItem implements CrossbowMeta {

    static final ItemMetaKey CHARGED = new ItemMetaKey("Charged", "charged");
    static final ItemMetaKey CHARGED_PROJECTILES = new ItemMetaKey("ChargedProjectiles", "charged-projectiles");

    private boolean charged;
    private List<ItemStack> chargedProjectiles;

    CraftMetaCrossbow(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaCrossbow other)) return;
        charged = other.charged;
        if (other.hasChargedProjectiles()) chargedProjectiles = new ArrayList<>(other.chargedProjectiles);
    }

    CraftMetaCrossbow(CompoundTag tag) {
        super(tag);
        charged = tag.getBoolean(CHARGED.NBT);
        ListTag list = tag.getList(CHARGED_PROJECTILES.NBT, Tag.TAG_COMPOUND);
        if (!list.isEmpty()) chargedProjectiles = ItemLists.read(list);
    }

    CraftMetaCrossbow(Map<String, Object> map) {
        super(map);
        Boolean wasCharged = SerializableMeta.getObject(Boolean.class, map, CHARGED.BUKKIT, true);
        if (wasCharged != null) charged = wasCharged;
        Iterable<?> from = SerializableMeta.getObject(Iterable.class, map, CHARGED_PROJECTILES.BUKKIT, true);
        if (from == null) return;
        for (Object o : from) if (o instanceof ItemStack item) addChargedProjectile(item);
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        tag.putBoolean(CHARGED.NBT, charged);
        if (hasChargedProjectiles()) tag.put(CHARGED_PROJECTILES.NBT, ItemLists.write(chargedProjectiles));
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.CROSSBOW; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isCrossbowEmpty(); }

    boolean isCrossbowEmpty() { return !hasChargedProjectiles(); }

    @Override
    public boolean hasChargedProjectiles() { return chargedProjectiles != null; }

    @Override
    public List<ItemStack> getChargedProjectiles() { return chargedProjectiles == null ? ImmutableList.of() : ImmutableList.copyOf(chargedProjectiles); }

    @Override
    public void setChargedProjectiles(List<ItemStack> projectiles) {
        chargedProjectiles = null;
        charged = false;
        if (projectiles == null) return;
        for (ItemStack item : projectiles) addChargedProjectile(item);
    }

    @Override
    public void addChargedProjectile(ItemStack item) {
        Preconditions.checkArgument(item != null, "item");
        Material type = item.getType();
        // 바닐라 ArrowItem 은 화살·분광 화살·물약 화살 셋이다
        Preconditions.checkArgument(type == Material.FIREWORK_ROCKET || type == Material.ARROW || type == Material.SPECTRAL_ARROW || type == Material.TIPPED_ARROW,
                "Item %s is not an arrow or firework rocket", item);
        if (chargedProjectiles == null) chargedProjectiles = new ArrayList<>();
        charged = true;
        chargedProjectiles.add(item);
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaCrossbow that) || charged == that.charged
                && (hasChargedProjectiles() ? that.hasChargedProjectiles() && chargedProjectiles.equals(that.chargedProjectiles) : !that.hasChargedProjectiles());
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaCrossbow || isCrossbowEmpty()); }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        if (!hasChargedProjectiles()) return hash;
        return CraftMetaCrossbow.class.hashCode() ^ (61 * (61 * hash + (charged ? 1 : 0)) + chargedProjectiles.hashCode());
    }

    @Override
    public CraftMetaCrossbow clone() { return (CraftMetaCrossbow) super.clone(); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        builder.put(CHARGED.BUKKIT, charged);
        if (hasChargedProjectiles()) builder.put(CHARGED_PROJECTILES.BUKKIT, chargedProjectiles);
        return builder;
    }
}
