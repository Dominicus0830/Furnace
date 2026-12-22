// Paper 1.21.1 CraftMetaEnchantedBook — 책에 담긴 마법은 minecraft:stored_enchantments 컴포넌트.
package org.bukkit.craftbukkit.inventory;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemEnchantments;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
class CraftMetaEnchantedBook extends CraftMetaItem implements EnchantmentStorageMeta {

    CraftMetaEnchantedBook(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.ENCHANTED; }

    static final String STORED = "minecraft:stored_enchantments";

    private ItemEnchantments stored() {
        ItemEnchantments e = work.get(ItemComponents.STORED_ENCHANTMENTS);
        return e == null ? ItemEnchantments.EMPTY : e;
    }

    private void store(ItemEnchantments e) {
        if (e.isEmpty() && e.showInTooltip()) clearComponent(STORED);
        else work = work.with(ItemComponents.STORED_ENCHANTMENTS, e);
    }

    @Override
    ItemStack finishApply(ItemStack r) {
        ItemEnchantments e = r.get(ItemComponents.STORED_ENCHANTMENTS);
        boolean hide = flags.contains(ItemFlag.HIDE_STORED_ENCHANTS);
        if (e == null) return hide ? r.with(ItemComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY.withShowInTooltip(false)) : r;
        return e.showInTooltip() == !hide ? r : r.with(ItemComponents.STORED_ENCHANTMENTS, e.withShowInTooltip(!hide));
    }

    @Override
    public boolean hasStoredEnchants() { return !stored().isEmpty(); }

    @Override
    public boolean hasStoredEnchant(Enchantment ench) { return stored().level(ench.getKey().toString()) > 0; }

    @Override
    public int getStoredEnchantLevel(Enchantment ench) { return stored().level(ench.getKey().toString()); }

    @Override
    public Map<Enchantment, Integer> getStoredEnchants() {
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        for (var e : stored().levels().entrySet()) {
            Enchantment k = Enchantment.fromKey(e.getKey());
            if (k != null) out.put(k, e.getValue());
        }
        return com.google.common.collect.ImmutableMap.copyOf(out);
    }

    @Override
    public boolean addStoredEnchant(Enchantment ench, int level, boolean ignoreLevelRestriction) {
        Objects.requireNonNull(ench, "Enchantment cannot be null");
        if (!ignoreLevelRestriction && (level < ench.getStartLevel() || level > ench.getMaxLevel())) return false;
        if (level < 1 || level > 255) return false;   // 컴포넌트가 담을 수 있는 범위
        ItemEnchantments cur = stored();
        String key = ench.getKey().toString();
        if (cur.level(key) == level) return false;
        store(cur.with(key, level));
        return true;
    }

    @Override
    public boolean removeStoredEnchant(Enchantment ench) {
        ItemEnchantments cur = stored();
        String key = ench.getKey().toString();
        if (cur.level(key) == 0) return false;
        store(cur.without(key));
        return true;
    }

    @Override
    public boolean hasConflictingStoredEnchant(Enchantment ench) {
        for (Enchantment e : getStoredEnchants().keySet()) if (e.conflictsWith(ench)) return true;
        return false;
    }

    /** 읽어 온 아이템의 "툴팁에 숨김"을 표시 항목으로 옮긴다. */
    static void flagsOf(ItemStack w, EnumSet<ItemFlag> flags) {
        ItemEnchantments e = w.get(ItemComponents.STORED_ENCHANTMENTS);
        if (e != null && !e.showInTooltip()) flags.add(ItemFlag.HIDE_STORED_ENCHANTS);
    }

    @Override
    public CraftMetaEnchantedBook clone() { return (CraftMetaEnchantedBook) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        ItemEnchantments e = stored();
        if (!e.isEmpty()) out.put("stored-enchants", new LinkedHashMap<String, Integer>(e.levels()));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (!(map.get("stored-enchants") instanceof Map<?, ?> m)) return;
        for (var e : m.entrySet()) {
            Enchantment known = Enchantment.fromKey(e.getKey().toString());
            if (known != null && e.getValue() instanceof Integer lv) addStoredEnchant(known, lv, true);
        }
        if (flags.contains(ItemFlag.HIDE_STORED_ENCHANTS)) work = work.with(ItemComponents.STORED_ENCHANTMENTS, stored().withShowInTooltip(false));
    }
}
