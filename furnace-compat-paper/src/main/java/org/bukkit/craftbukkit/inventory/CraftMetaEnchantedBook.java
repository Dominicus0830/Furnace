package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

/** 마법이 부여된 책: 담긴 마법(StoredEnchantments). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaEnchantedBook extends CraftMetaItem implements EnchantmentStorageMeta {

    static final ItemMetaKey STORED_ENCHANTMENTS = new ItemMetaKey("StoredEnchantments", "stored-enchants");

    private Map<Enchantment, Integer> enchantments;

    /** Paper 그대로: 담긴 마법이 아니라 <b>붙은</b> 마법이 있을 때만 옮긴다(없으면 종류를 바꿀 때 담긴 마법이 사라진다). */
    CraftMetaEnchantedBook(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaEnchantedBook that && that.hasEnchants() && that.enchantments != null) enchantments = new LinkedHashMap<>(that.enchantments);
    }

    CraftMetaEnchantedBook(CompoundTag tag) {
        super(tag);
        if (tag.contains(STORED_ENCHANTMENTS.NBT)) enchantments = buildEnchantments(tag, STORED_ENCHANTMENTS);
    }

    CraftMetaEnchantedBook(Map<String, Object> map) {
        super(map);
        enchantments = buildEnchantments(map, STORED_ENCHANTMENTS);
    }

    @Override
    void applyToItem(CompoundTag itemTag) {
        super.applyToItem(itemTag);
        applyEnchantments(enchantments, itemTag, STORED_ENCHANTMENTS);
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.ENCHANTED_BOOK; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isEnchantedEmpty(); }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaEnchantedBook that)
                || (hasStoredEnchants() ? that.hasStoredEnchants() && enchantments.equals(that.enchantments) : !that.hasStoredEnchants());
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaEnchantedBook || isEnchantedEmpty()); }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasStoredEnchants() ? CraftMetaEnchantedBook.class.hashCode() ^ (61 * hash + enchantments.hashCode()) : hash;
    }

    @Override
    public CraftMetaEnchantedBook clone() {
        CraftMetaEnchantedBook c = (CraftMetaEnchantedBook) super.clone();
        if (enchantments != null) c.enchantments = new LinkedHashMap<>(enchantments);
        return c;
    }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        serializeEnchantments(enchantments, builder, STORED_ENCHANTMENTS);
        return builder;
    }

    boolean isEnchantedEmpty() { return !hasStoredEnchants(); }

    @Override
    public boolean hasStoredEnchant(Enchantment ench) { return hasStoredEnchants() && enchantments.containsKey(ench); }

    @Override
    public int getStoredEnchantLevel(Enchantment ench) {
        Integer level = hasStoredEnchants() ? enchantments.get(ench) : null;
        return level == null ? 0 : level;
    }

    @Override
    public Map<Enchantment, Integer> getStoredEnchants() { return hasStoredEnchants() ? ImmutableMap.copyOf(enchantments) : ImmutableMap.of(); }

    @Override
    public boolean addStoredEnchant(Enchantment ench, int level, boolean ignoreRestrictions) {
        if (enchantments == null) enchantments = new LinkedHashMap<>(4);
        if (!ignoreRestrictions && (level < ench.getStartLevel() || level > ench.getMaxLevel())) return false;
        Integer old = enchantments.put(ench, level);
        return old == null || old != level;
    }

    @Override
    public boolean removeStoredEnchant(Enchantment ench) { return hasStoredEnchants() && enchantments.remove(ench) != null; }

    @Override
    public boolean hasStoredEnchants() { return enchantments != null && !enchantments.isEmpty(); }

    @Override
    public boolean hasConflictingStoredEnchant(Enchantment ench) { return checkConflictingEnchants(enchantments, ench); }
}
