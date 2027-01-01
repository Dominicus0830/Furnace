// Bukkit ItemMeta — 아이템의 컴포넌트를 사본으로 들고 있다가 ItemStack#setItemMeta 때 돌려놓는다(Bukkit 과 같은 "사본" 규칙).
// 종류별 하위 형(가죽 방어구·머리·현수막 …, MetaKind)은 이 클래스를 이어받아 같은 컴포넌트 사본 위에서 자기 값을 읽고 쓴다.
// T-264 P2b: Paper 와 같은 이름·접근(패키지 전용). 꾸러미 밖(Bukkit ItemStack 등)은 ItemMetaBridge → CraftAccess 핸들로만 들어온다.
package org.bukkit.craftbukkit.inventory;

import org.domi.furnace.compat.paper.AdventureBridge;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.persistence.PersistentDataContainer;
import org.domi.furnace.api.item.AttributeModifiers;
import org.domi.furnace.api.item.DyedColor;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemEnchantments;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.Unbreakable;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.ItemMetaSerialization;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;
import org.domi.furnace.compat.paper.UnsupportedFeature;

// Paper 의 CraftMetaItem 처럼 {@code ==: ItemMeta} 로 저장되고 SerializableMeta 가 되읽는다(ItemMetaSerialization)
@DelegateDeserialization(SerializableMeta.class)
class CraftMetaItem implements ItemMeta, Damageable, Repairable, org.bukkit.inventory.meta.BlockDataMeta {

    ItemStack work;
    final EnumSet<ItemFlag> flags;
    final ItemPdc pdc;

    CraftMetaItem(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        this.work = work;
        this.flags = flags;
        this.pdc = pdc;
    }

    /** 이 메타의 종류(하위 형이 덮어쓴다). */
    MetaKind kind() { return MetaKind.UNSPECIFIC; }

    /** 스택 종류에 맞는 하위 형으로, 스택의 지금 컴포넌트에서 사본을 만든다. 공기는 null(Paper 와 같다). */
    static CraftMetaItem of(ItemStack stack) {
        if (stack.type().equals("minecraft:air")) return null;
        return of(MetaKind.of(stack.type()), stack);
    }

    /** 종류를 정해서 만든다(되읽기는 아이템 종류를 몰라 임시 종류 위에서 만든다). */
    static CraftMetaItem of(MetaKind kind, ItemStack stack) {
        ItemStack w = new ItemStack(stack.type(), 1, stack.components(), stack.removedComponents());
        EnumSet<ItemFlag> flags = EnumSet.noneOf(ItemFlag.class);
        ItemEnchantments ench = w.get(ItemComponents.ENCHANTMENTS);
        if (ench != null && !ench.showInTooltip()) flags.add(ItemFlag.HIDE_ENCHANTS);
        AttributeModifiers attrs = w.get(ItemComponents.ATTRIBUTE_MODIFIERS);
        if (attrs != null && !attrs.showInTooltip()) flags.add(ItemFlag.HIDE_ATTRIBUTES);
        Unbreakable unb = w.get(ItemComponents.UNBREAKABLE);
        if (unb != null && !unb.showInTooltip()) flags.add(ItemFlag.HIDE_UNBREAKABLE);
        if (w.has(ItemComponents.HIDE_ADDITIONAL_TOOLTIP)) flags.add(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        DyedColor dye = w.get(ItemComponents.DYED_COLOR);
        if (dye != null && !dye.showInTooltip()) flags.add(ItemFlag.HIDE_DYE);
        CraftMetaEnchantedBook.flagsOf(w, flags);
        if (!adventureShows(w, "minecraft:can_break")) flags.add(ItemFlag.HIDE_DESTROYS);
        if (!adventureShows(w, "minecraft:can_place_on")) flags.add(ItemFlag.HIDE_PLACED_ON);
        return create(kind, w, flags, new ItemPdc(stack.persistentData()));
    }

    /** can_break·can_place_on 의 show_in_tooltip(없는 컴포넌트·칸은 보임). */
    private static boolean adventureShows(ItemStack w, String id) {
        String snbt = w.components().get(id);
        if (snbt == null) return true;
        NbtCompound c = NbtCompound.parse(snbt);
        return !c.contains("show_in_tooltip") || c.getBoolean("show_in_tooltip");
    }

    /** can_break·can_place_on 의 show_in_tooltip 을 맞춘 스택(컴포넌트가 없으면 그대로). */
    private static ItemStack withAdventureShows(ItemStack r, String id, boolean show) {
        String snbt = r.components().get(id);
        if (snbt == null || adventureShows(r, id) == show) return r;
        NbtCompound c = NbtCompound.parse(snbt);
        c.putBoolean("show_in_tooltip", show);
        return r.withComponent(id, Snbt.write(c));
    }

    /**
     * 종류별 하위 형을 만든다(Paper 의 종류별 생성자 표 자리). enum switch 는 switch 표 클래스({@code CraftMetaItem$1})를 만들어 Paper 의
     * 같은 이름 클래스와 겹치므로 if 로 고른다.
     */
    static CraftMetaItem create(MetaKind kind, ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        if (kind == MetaKind.SKULL) return new CraftMetaSkull(work, flags, pdc);
        if (kind == MetaKind.MAP) return new CraftMetaMap(work, flags, pdc);
        if (kind == MetaKind.BANNER) return new CraftMetaBanner(work, flags, pdc);
        if (kind == MetaKind.ARMOR) return new CraftMetaArmor(work, flags, pdc);
        if (kind == MetaKind.LEATHER_ARMOR) return new CraftMetaLeatherArmor(work, flags, pdc);
        if (kind == MetaKind.POTION) return new CraftMetaPotion(work, flags, pdc);
        if (kind == MetaKind.COLORABLE_ARMOR) return new CraftMetaColorableArmor(work, flags, pdc);
        if (kind == MetaKind.FIREWORK) return new CraftMetaFirework(work, flags, pdc);
        if (kind == MetaKind.FIREWORK_EFFECT) return new CraftMetaCharge(work, flags, pdc);
        if (kind == MetaKind.WRITABLE_BOOK) return new CraftMetaBook(work, flags, pdc);
        if (kind == MetaKind.WRITTEN_BOOK) return new CraftMetaBookSigned(work, flags, pdc);
        if (kind == MetaKind.KNOWLEDGE_BOOK) return new CraftMetaKnowledgeBook(work, flags, pdc);
        if (kind == MetaKind.ENCHANTED) return new CraftMetaEnchantedBook(work, flags, pdc);
        if (kind == MetaKind.BUNDLE) return new CraftMetaBundle(work, flags, pdc);
        if (kind == MetaKind.COMPASS) return new CraftMetaCompass(work, flags, pdc);
        if (kind == MetaKind.CROSSBOW) return new CraftMetaCrossbow(work, flags, pdc);
        if (kind == MetaKind.SUSPICIOUS_STEW) return new CraftMetaSuspiciousStew(work, flags, pdc);
        if (kind == MetaKind.SPAWN_EGG) return new CraftMetaSpawnEgg(work, flags, pdc);
        if (kind == MetaKind.TROPICAL_FISH_BUCKET) return new CraftMetaTropicalFishBucket(work, flags, pdc);
        if (kind == MetaKind.ARMOR_STAND) return new CraftMetaArmorStand(work, flags, pdc);
        if (kind == MetaKind.AXOLOTL_BUCKET) return new CraftMetaAxolotlBucket(work, flags, pdc);
        if (kind == MetaKind.OMINOUS_BOTTLE) return new CraftMetaOminousBottle(work, flags, pdc);
        if (kind == MetaKind.MUSIC_INSTRUMENT) return new CraftMetaMusicInstrument(work, flags, pdc);
        if (kind == MetaKind.SHIELD) return new CraftMetaShield(work, flags, pdc);
        if (kind == MetaKind.BLOCK_STATE) return new CraftMetaBlockState(work, flags, pdc);
        return new CraftMetaItem(work, flags, pdc);
    }

    /**
     * ItemStack#setItemMeta 의 몸통(Paper CraftItemStack#setItemMeta). 비었으면 구성 요소를 모두 뺀 스택, 이 아이템에 붙일 수 없는 종류면 null,
     * 이 계층이 만든 메타가 아니면 IllegalArgumentException. meta 는 null 이 아니다.
     */
    static ItemStack putInto(ItemMeta meta, ItemStack cur) {
        if (!(meta instanceof CraftMetaItem cm)) throw new IllegalArgumentException("Meta of " + meta.getClass() + " not created by " + CraftItemFactory.class.getName());
        if (cm.isEmpty()) return new ItemStack(cur.type(), cur.amount());
        if (!cm.appliesToItem(cur.type())) return null;
        return cm.asKind(MetaKind.of(cur.type())).applyTo(cur);
    }

    /** 이 메타를 stack 에 적용한 새 스택(종류·개수는 stack 그대로). */
    ItemStack applyTo(ItemStack stack) {
        ItemStack r = new ItemStack(stack.type(), stack.amount(), work.components(), work.removedComponents());

        // Paper: 마법 부여·속성 칸이 null(아이템 패치에 없음)이면 숨김 플래그만으로는 컴포넌트를 만들지 않는다 — 종류 기본값의 빈 목록은 칸이 아니다
        if (patched("minecraft:enchantments")) {
            ItemEnchantments ench = r.get(ItemComponents.ENCHANTMENTS);
            boolean show = !flags.contains(ItemFlag.HIDE_ENCHANTS);
            if (ench.showInTooltip() != show) r = r.with(ItemComponents.ENCHANTMENTS, ench.withShowInTooltip(show));
        }
        if (hasModifierSlot()) {
            r = r.with(ItemComponents.ATTRIBUTE_MODIFIERS,
                    new AttributeModifiers(work.get(ItemComponents.ATTRIBUTE_MODIFIERS).modifiers(), !flags.contains(ItemFlag.HIDE_ATTRIBUTES)));
        }
        if (r.get(ItemComponents.UNBREAKABLE) != null) r = r.with(ItemComponents.UNBREAKABLE, new Unbreakable(!flags.contains(ItemFlag.HIDE_UNBREAKABLE)));
        DyedColor dye = r.get(ItemComponents.DYED_COLOR);
        if (dye != null) r = r.with(ItemComponents.DYED_COLOR, new DyedColor(dye.rgb(), !flags.contains(ItemFlag.HIDE_DYE)));
        r = withAdventureShows(r, "minecraft:can_break", !flags.contains(ItemFlag.HIDE_DESTROYS));
        r = withAdventureShows(r, "minecraft:can_place_on", !flags.contains(ItemFlag.HIDE_PLACED_ON));
        boolean hideExtra = flags.contains(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        if (hideExtra && !r.has(ItemComponents.HIDE_ADDITIONAL_TOOLTIP)) r = r.with(ItemComponents.HIDE_ADDITIONAL_TOOLTIP);
        if (!hideExtra && r.has(ItemComponents.HIDE_ADDITIONAL_TOOLTIP)) r = r.without(ItemComponents.HIDE_ADDITIONAL_TOOLTIP);

        // 메타는 0 으로 정한 내구도를 들고 있지만 스택에 넣으면 종류 기본값과 같아 사라진다(Paper applyComponents)
        if ("0".equals(r.components().get("minecraft:damage"))) r = r.with(ItemComponents.DAMAGE, 0);

        r = finishApply(r);
        if (pdc.dirty()) r = r.withPersistentData(pdc::applyTo);
        return r;
    }

    /** 종류별로 표시 항목을 컴포넌트에 반영한다(applyTo 끝, 영속 데이터를 쓰기 전). */
    ItemStack finishApply(ItemStack r) { return r; }

    // ------------------------------------------------------------------ 이름·설명

    @Override
    public boolean hasDisplayName() { return work.get(ItemComponents.CUSTOM_NAME) != null; }

    @Override
    public String getDisplayName() { return Compat.legacy(work.get(ItemComponents.CUSTOM_NAME)); }

    @Override
    public void setDisplayName(String name) {
        work = name == null ? work.without(ItemComponents.CUSTOM_NAME) : work.with(ItemComponents.CUSTOM_NAME, Compat.text(name));
    }

    @Override
    public boolean hasItemName() { return work.components().containsKey("minecraft:item_name"); }

    @Override
    public String getItemName() { return hasItemName() ? Compat.legacy(work.get(ItemComponents.ITEM_NAME)) : null; }

    @Override
    public void setItemName(String name) {
        work = name == null ? work.without(ItemComponents.ITEM_NAME) : work.with(ItemComponents.ITEM_NAME, Compat.text(name));
    }

    @Override
    public boolean hasLore() {
        List<Text> l = work.get(ItemComponents.LORE);
        return l != null && !l.isEmpty();
    }

    @Override
    public List<String> getLore() {
        List<Text> l = work.get(ItemComponents.LORE);
        if (l == null || l.isEmpty()) return null;
        List<String> out = new ArrayList<>(l.size());
        for (Text t : l) out.add(Compat.legacy(t));
        return out;
    }

    @Override
    public void setLore(List<String> lore) {
        checkLoreLines(lore);
        emptyLore = false;
        if (lore == null || lore.isEmpty()) {
            work = work.without(ItemComponents.LORE);
            return;
        }
        List<Text> l = new ArrayList<>(lore.size());
        for (String s : lore) l.add(Compat.text(s == null ? "" : s));
        work = work.with(ItemComponents.LORE, l);
    }

    /** Paper 메타의 lore 칸: 아이템 패치에 설명이 있을 때만(종류 기본값의 빈 설명은 없음 = null). */
    private List<Text> loreSlot() {
        if (work.components().containsKey("minecraft:lore")) return work.get(ItemComponents.LORE);
        return emptyLore ? List.of() : null;
    }

    /**
     * Paper 메타는 lore([])·setLoreComponents([]) 뒤 빈 목록을 들고 있다(스택에 넣으면 종류 기본값과 같아 사라진다). 스택 컴포넌트로는 구별되지 않아
     * 따로 든다 — 다른 설명 쓰기가 지운다. 같음·직렬화는 hasLore 로 보므로 Paper 처럼 null 과 같다.
     */
    boolean emptyLore;

    /** Paper: 설명은 256 줄까지. */
    private static void checkLoreLines(List<?> lore) {
        if (lore != null && lore.size() > 256) throw new IllegalArgumentException("lore cannot have more than 256 lines");
    }

    // ---- Adventure·BungeeCord 판(Paper CraftMetaItem — 같은 칸을 읽고 쓴다)

    /** 붙인 이름(없으면 null). */
    @Override
    public net.kyori.adventure.text.Component displayName() { return AdventureBridge.component(work.get(ItemComponents.CUSTOM_NAME)); }

    @Override
    public void displayName(net.kyori.adventure.text.Component displayName) {
        work = displayName == null ? work.without(ItemComponents.CUSTOM_NAME) : work.with(ItemComponents.CUSTOM_NAME, AdventureBridge.text(displayName));
    }

    /** 기본 아이템 이름(없으면 빈 글 — Paper asAdventure(null)). */
    @Override
    public net.kyori.adventure.text.Component itemName() {
        Text t = hasItemName() ? work.get(ItemComponents.ITEM_NAME) : null;
        return t == null ? net.kyori.adventure.text.Component.empty() : AdventureBridge.component(t);
    }

    @Override
    public void itemName(net.kyori.adventure.text.Component name) {
        work = name == null ? work.without(ItemComponents.ITEM_NAME) : work.with(ItemComponents.ITEM_NAME, AdventureBridge.text(name));
    }

    /** 설명 줄(없으면 null). 빈 목록으로 둔 설명은 빈 목록. */
    @Override
    public List<net.kyori.adventure.text.Component> lore() {
        List<Text> l = loreSlot();
        if (l == null) return null;
        List<net.kyori.adventure.text.Component> out = new ArrayList<>(l.size());
        for (Text t : l) out.add(AdventureBridge.component(t));
        return out;
    }

    /** Paper: null 이면 지우고, 빈 목록이면 빈 설명 칸을 둔다(문자열 판 setLore 와 다르다). */
    @Override
    public void lore(List<? extends net.kyori.adventure.text.Component> lore) {
        checkLoreLines(lore);
        emptyLore = lore != null && lore.isEmpty();
        if (lore == null) {
            work = work.without(ItemComponents.LORE);
            return;
        }
        List<Text> l = new ArrayList<>(lore.size());
        for (net.kyori.adventure.text.Component c : lore) l.add(AdventureBridge.text(c));
        work = work.with(ItemComponents.LORE, l);
    }

    @Override
    public net.md_5.bungee.api.chat.BaseComponent[] getDisplayNameComponent() {
        Text t = work.get(ItemComponents.CUSTOM_NAME);
        return t == null ? new net.md_5.bungee.api.chat.BaseComponent[0] : net.md_5.bungee.chat.ComponentSerializer.parse(t.toJson());
    }

    @Override
    public void setDisplayNameComponent(net.md_5.bungee.api.chat.BaseComponent[] component) {
        work = work.with(ItemComponents.CUSTOM_NAME, org.domi.furnace.compat.paper.BungeeChat.toText(component));
    }

    @Override
    public List<net.md_5.bungee.api.chat.BaseComponent[]> getLoreComponents() {
        List<Text> l = loreSlot();
        if (l == null) return null;
        List<net.md_5.bungee.api.chat.BaseComponent[]> out = new ArrayList<>(l.size());
        for (Text t : l) out.add(net.md_5.bungee.chat.ComponentSerializer.parse(t.toJson()));
        return out;
    }

    /** Paper: null 이면 지우고, 빈 목록이면 빈 설명 칸(null 줄은 빈 글). */
    @Override
    public void setLoreComponents(List<net.md_5.bungee.api.chat.BaseComponent[]> lore) {
        checkLoreLines(lore);
        emptyLore = lore != null && lore.isEmpty();
        if (lore == null) {
            work = work.without(ItemComponents.LORE);
            return;
        }
        List<Text> l = new ArrayList<>(lore.size());
        for (net.md_5.bungee.api.chat.BaseComponent[] line : lore) l.add(line == null ? Text.empty() : org.domi.furnace.compat.paper.BungeeChat.toText(line));
        work = work.with(ItemComponents.LORE, l);
    }

    @Override
    public boolean hasCustomModelData() { return work.get(ItemComponents.CUSTOM_MODEL_DATA) != null; }

    @Override
    public int getCustomModelData() {
        var v = work.get(ItemComponents.CUSTOM_MODEL_DATA);
        if (v == null) throw new IllegalStateException("We don't have CustomModelData! Check hasCustomModelData first!");
        if (v.floats().isEmpty()) throw new IllegalStateException("No numeric custom model data");
        return v.floats().get(0).intValue();
    }

    @Override
    public void setCustomModelData(Integer data) {
        work = data == null ? work.without(ItemComponents.CUSTOM_MODEL_DATA) : work.with(ItemComponents.CUSTOM_MODEL_DATA, org.domi.furnace.api.item.CustomModelData.of(data));
    }

    @Override
    public org.bukkit.inventory.meta.components.CustomModelDataComponent getCustomModelDataComponent() {
        var v = work.get(ItemComponents.CUSTOM_MODEL_DATA);
        return new org.bukkit.craftbukkit.inventory.components.CraftCustomModelDataComponent(v == null ? net.minecraft.world.item.component.CustomModelData.EMPTY
                : new net.minecraft.world.item.component.CustomModelData(v.floats(), v.flags(), v.strings(), v.colors()));
    }

    @Override
    public void setCustomModelDataComponent(org.bukkit.inventory.meta.components.CustomModelDataComponent customModelData) {
        if (customModelData == null) {
            work = work.without(ItemComponents.CUSTOM_MODEL_DATA);
            return;
        }
        var v = ((org.bukkit.craftbukkit.inventory.components.CraftCustomModelDataComponent) customModelData).getHandle();
        work = work.with(ItemComponents.CUSTOM_MODEL_DATA, new org.domi.furnace.api.item.CustomModelData(v.floats(), v.flags(), v.strings(), v.colors()));
    }

    // ------------------------------------------------------------------ 마법 부여

    private ItemEnchantments enchants() {
        ItemEnchantments e = work.get(ItemComponents.ENCHANTMENTS);
        return e == null ? ItemEnchantments.EMPTY : e;
    }

    @Override
    public boolean hasEnchants() { return !enchants().isEmpty(); }

    @Override
    public boolean hasEnchant(Enchantment ench) { return enchants().level(ench.getKey().toString()) > 0; }

    @Override
    public int getEnchantLevel(Enchantment ench) { return enchants().level(ench.getKey().toString()); }

    @Override
    public Map<Enchantment, Integer> getEnchants() {
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        for (var e : enchants().levels().entrySet()) {
            Enchantment k = Enchantment.fromKey(e.getKey());
            if (k != null) out.put(k, e.getValue());
        }
        return out;
    }

    @Override
    public boolean addEnchant(Enchantment ench, int level, boolean ignoreLevelRestriction) {
        Objects.requireNonNull(ench, "Enchantment cannot be null");
        if (level < 1 || level > 255) return false;
        ItemEnchantments cur = enchants();
        String key = ench.getKey().toString();
        if (cur.level(key) == level) return false;
        work = work.with(ItemComponents.ENCHANTMENTS, cur.with(key, level));
        return true;
    }

    @Override
    public boolean removeEnchant(Enchantment ench) {
        ItemEnchantments cur = enchants();
        String key = ench.getKey().toString();
        if (cur.level(key) == 0) return false;
        ItemEnchantments next = cur.without(key);
        work = next.isEmpty() && next.showInTooltip() ? unpatched("minecraft:enchantments") : work.with(ItemComponents.ENCHANTMENTS, next);
        return true;
    }

    /** Paper: 마법 부여 칸을 비운다(패치에서 뺀다 — 종류 기본값의 빈 목록으로 돌아간다). */
    @Override
    public void removeEnchantments() {
        if (hasEnchants()) work = unpatched("minecraft:enchantments");
    }

    /** Paper checkConflictingEnchants: 들고 있는 마법 부여 중 하나라도 ench 와 충돌하면(같은 것 포함) 참. */
    @Override
    public boolean hasConflictingEnchant(Enchantment ench) {
        for (Enchantment e : getEnchants().keySet()) if (e.conflictsWith(ench)) return true;
        return false;
    }

    /** 패치에 그 컴포넌트가 있는가(Paper 메타 칸은 아이템 패치에서만 읽는다 — 종류 기본값은 "없음"). */
    final boolean patched(String id) { return work.components().containsKey(id); }

    /** 패치에서 그 컴포넌트의 값·지움 표시를 뗀 사본(Paper 메타 칸이 null 이면 적용 때 그 컴포넌트를 쓰지 않는 것과 같다). */
    final ItemStack unpatched(String id) {
        if (!work.components().containsKey(id) && !work.removedComponents().contains(id)) return work;
        java.util.TreeMap<String, String> m = new java.util.TreeMap<>(work.components());
        m.remove(id);
        java.util.TreeSet<String> r = new java.util.TreeSet<>(work.removedComponents());
        r.remove(id);
        return new ItemStack(work.type(), work.amount(), m, r);
    }

    // ------------------------------------------------------------------ 표시 항목

    /** 호환 계층이 숨길 수 없는 표시 항목(그 컴포넌트가 아이템에 있을 때만 문제다). */
    private String unsupportedComponent(ItemFlag f) {
        if (kind().handledComponents().contains("minecraft:trim") && f == ItemFlag.HIDE_ARMOR_TRIM) return null;   // 장식 메타가 직접 반영한다
        // enum switch 는 switch 표 클래스(CraftMetaItem$1)를 만들어 Paper 의 같은 이름과 겹친다 — if 로 고른다
        if (f == ItemFlag.HIDE_ARMOR_TRIM) return "minecraft:trim";
        return null;
    }

    @Override
    public void addItemFlags(ItemFlag... itemFlags) {
        for (ItemFlag f : itemFlags) {
            String c = unsupportedComponent(f);
            if (c != null && work.components().containsKey(c)) {
                throw new UnsupportedFeature("ItemMeta#addItemFlags(" + f + ")", "the API cannot change the visibility of the " + c + " component yet");
            }
            flags.add(f);
        }
    }

    @Override
    public void removeItemFlags(ItemFlag... itemFlags) {
        for (ItemFlag f : itemFlags) {
            String c = unsupportedComponent(f);
            if (c != null && work.components().containsKey(c) && flags.contains(f)) {
                throw new UnsupportedFeature("ItemMeta#removeItemFlags(" + f + ")", "the API cannot change the visibility of the " + c + " component yet");
            }
            flags.remove(f);
        }
    }

    @Override
    public Set<ItemFlag> getItemFlags() { return java.util.Collections.unmodifiableSet(EnumSet.copyOf(flags)); }

    @Override
    public boolean hasItemFlag(ItemFlag flag) { return flags.contains(flag); }

    @Override
    public boolean isUnbreakable() { return work.get(ItemComponents.UNBREAKABLE) != null; }

    @Override
    public void setUnbreakable(boolean unbreakable) {
        if (!unbreakable) work = work.without(ItemComponents.UNBREAKABLE);
        else if (!isUnbreakable()) work = work.with(ItemComponents.UNBREAKABLE, new Unbreakable(true));
    }

    @Override
    public boolean isFireResistant() { return patched("minecraft:damage_resistant") && "#minecraft:is_fire".equals(work.get(ItemComponents.DAMAGE_RESISTANT)); }

    /** Paper: 거짓이면 칸을 비운다(종류 기본값 — 네더라이트 등 — 은 남는다). */
    @Override
    public void setFireResistant(boolean fireResistant) {
        work = fireResistant ? work.with(ItemComponents.DAMAGE_RESISTANT, "#minecraft:is_fire") : unpatched("minecraft:damage_resistant");
    }

    @Override
    public boolean isHideTooltip() { return work.has(ItemComponents.HIDE_TOOLTIP); }

    @Override
    public void setHideTooltip(boolean hideTooltip) {
        work = hideTooltip ? work.with(ItemComponents.HIDE_TOOLTIP) : work.without(ItemComponents.HIDE_TOOLTIP);
    }

    @Override
    public boolean hasEnchantmentGlintOverride() { return patched("minecraft:enchantment_glint_override"); }

    @Override
    public Boolean getEnchantmentGlintOverride() {
        Boolean v = hasEnchantmentGlintOverride() ? work.get(ItemComponents.ENCHANTMENT_GLINT_OVERRIDE) : null;
        if (v == null) throw new IllegalStateException("We don't have an enchantment_glint_override! Check hasEnchantmentGlintOverride first!");
        return v;
    }

    @Override
    public void setEnchantmentGlintOverride(Boolean override) {
        work = override == null ? unpatched("minecraft:enchantment_glint_override") : work.with(ItemComponents.ENCHANTMENT_GLINT_OVERRIDE, override);
    }

    // ---- 최대 묶음 수·희귀도(Paper: 패치 칸만)

    @Override
    public boolean hasMaxStackSize() { return patched("minecraft:max_stack_size"); }

    @Override
    public int getMaxStackSize() {
        if (!hasMaxStackSize()) throw new IllegalStateException("We don't have max_stack_size! Check hasMaxStackSize first!");
        return work.get(ItemComponents.MAX_STACK_SIZE);
    }

    @Override
    public void setMaxStackSize(Integer max) {
        if (max != null && max <= 0) throw new IllegalArgumentException("max_stack_size must be > 0");
        if (max != null && max > 99) throw new IllegalArgumentException("max_stack_size must be <= 99");
        work = max == null ? unpatched("minecraft:max_stack_size") : work.with(ItemComponents.MAX_STACK_SIZE, max);
    }

    @Override
    public boolean hasFood() { return patched("minecraft:food"); }

    @Override
    public org.bukkit.inventory.meta.components.FoodComponent getFood() {
        return hasFood() ? org.domi.furnace.compat.paper.ComponentCodecs.foodFrom(work.components().get("minecraft:food")) : org.domi.furnace.compat.paper.ComponentCodecs.defaultFood();
    }

    @Override
    public void setFood(org.bukkit.inventory.meta.components.FoodComponent food) {
        if (food == null) clearComponent("minecraft:food");
        else setComponent("minecraft:food", org.domi.furnace.compat.paper.ComponentCodecs.foodTo(food));
    }

    // ---- 1.21.2+ 컴포넌트(Paper: 패치 칸만 본다)

    @Override
    public boolean hasEnchantable() { return patched("minecraft:enchantable"); }

    @Override
    public int getEnchantable() {
        com.google.common.base.Preconditions.checkState(hasEnchantable(), "We don't have Enchantable! Check hasEnchantable first!");
        return nbt("minecraft:enchantable").getInt("value");
    }

    @Override
    public void setEnchantable(Integer enchantable) {
        com.google.common.base.Preconditions.checkArgument(enchantable == null || enchantable > 0, "Enchantability must be positive");
        if (enchantable == null) clearComponent("minecraft:enchantable");
        else {
            NbtCompound c = new NbtCompound();
            c.putInt("value", enchantable);
            setComponent("minecraft:enchantable", Snbt.write(c));
        }
    }

    @Override
    public boolean hasTooltipStyle() { return patched("minecraft:tooltip_style"); }

    @Override
    public org.bukkit.NamespacedKey getTooltipStyle() { return keyComponent("minecraft:tooltip_style"); }

    @Override
    public void setTooltipStyle(org.bukkit.NamespacedKey tooltipStyle) { setKeyComponent("minecraft:tooltip_style", tooltipStyle); }

    @Override
    public boolean hasItemModel() { return patched("minecraft:item_model"); }

    @Override
    public org.bukkit.NamespacedKey getItemModel() { return keyComponent("minecraft:item_model"); }

    @Override
    public void setItemModel(org.bukkit.NamespacedKey itemModel) { setKeyComponent("minecraft:item_model", itemModel); }

    private org.bukkit.NamespacedKey keyComponent(String id) {
        return patched(id) && org.domi.furnace.api.nbt.Snbt.parse(work.components().get(id)) instanceof String v ? org.bukkit.NamespacedKey.fromString(v) : null;
    }

    private void setKeyComponent(String id, org.bukkit.NamespacedKey key) {
        if (key == null) clearComponent(id);
        else setComponent(id, org.domi.furnace.api.nbt.Snbt.write(key.toString()));
    }

    private NbtCompound nbt(String id) { return NbtCompound.parse(work.components().get(id)); }

    @Override
    public boolean isGlider() { return patched("minecraft:glider"); }

    @Override
    public void setGlider(boolean glider) {
        if (glider) setComponent("minecraft:glider", "{}");
        else clearComponent("minecraft:glider");
    }

    @Override
    public boolean hasDamageResistant() { return patched("minecraft:damage_resistant"); }

    @Override
    public org.bukkit.Tag<org.bukkit.damage.DamageType> getDamageResistant() {
        if (!hasDamageResistant()) return null;
        String types = work.get(ItemComponents.DAMAGE_RESISTANT);
        return org.bukkit.Bukkit.getTag("damage_types", org.bukkit.NamespacedKey.fromString(types.substring(1)), org.bukkit.damage.DamageType.class);
    }

    @Override
    public void setDamageResistant(org.bukkit.Tag<org.bukkit.damage.DamageType> tag) {
        if (tag == null) clearComponent("minecraft:damage_resistant");
        else work = work.with(ItemComponents.DAMAGE_RESISTANT, "#" + ((org.bukkit.craftbukkit.tag.CraftDamageTag) tag).getKey());
    }

    @Override
    public boolean hasUseRemainder() { return patched("minecraft:use_remainder"); }

    @Override
    public org.bukkit.inventory.ItemStack getUseRemainder() {
        if (!hasUseRemainder()) return null;
        return org.domi.furnace.compat.paper.CompatItems.copyOf(ItemStack.fromNbt(nbt("minecraft:use_remainder")));
    }

    @Override
    public void setUseRemainder(org.bukkit.inventory.ItemStack remainder) {
        com.google.common.base.Preconditions.checkArgument(remainder == null || !remainder.isEmpty(), "Item cannot be empty");
        if (remainder == null) clearComponent("minecraft:use_remainder");
        else setComponent("minecraft:use_remainder", Snbt.write(org.domi.furnace.compat.paper.CompatItems.toFurnace(remainder).toNbt()));
    }

    @Override
    public boolean hasUseCooldown() { return patched("minecraft:use_cooldown"); }

    @Override
    public org.bukkit.inventory.meta.components.UseCooldownComponent getUseCooldown() {
        return hasUseCooldown() ? org.bukkit.craftbukkit.inventory.components.CraftUseCooldownComponent.fromNbt(nbt("minecraft:use_cooldown"))
                : org.bukkit.craftbukkit.inventory.components.CraftUseCooldownComponent.defaults();
    }

    @Override
    public void setUseCooldown(org.bukkit.inventory.meta.components.UseCooldownComponent cooldown) {
        if (cooldown == null) clearComponent("minecraft:use_cooldown");
        else setComponent("minecraft:use_cooldown",
                Snbt.write(((org.bukkit.craftbukkit.inventory.components.CraftUseCooldownComponent) cooldown).toNbt()));
    }

    @Override
    public boolean hasEquippable() { return patched("minecraft:equippable"); }

    @Override
    public org.bukkit.inventory.meta.components.EquippableComponent getEquippable() {
        return hasEquippable() ? org.bukkit.craftbukkit.inventory.components.CraftEquippableComponent.fromNbt(nbt("minecraft:equippable"))
                : org.bukkit.craftbukkit.inventory.components.CraftEquippableComponent.defaults();
    }

    @Override
    public void setEquippable(org.bukkit.inventory.meta.components.EquippableComponent equippable) {
        if (equippable == null) clearComponent("minecraft:equippable");
        else setComponent("minecraft:equippable",
                Snbt.write(((org.bukkit.craftbukkit.inventory.components.CraftEquippableComponent) equippable).toNbt()));
    }

    @Override
    public boolean hasTool() { return patched("minecraft:tool"); }

    @Override
    public org.bukkit.inventory.meta.components.ToolComponent getTool() {
        return hasTool() ? org.domi.furnace.compat.paper.ComponentCodecs.toolFrom(work.components().get("minecraft:tool")) : org.domi.furnace.compat.paper.ComponentCodecs.defaultTool();
    }

    @Override
    public void setTool(org.bukkit.inventory.meta.components.ToolComponent tool) {
        if (tool == null) clearComponent("minecraft:tool");
        else setComponent("minecraft:tool", org.domi.furnace.compat.paper.ComponentCodecs.toolTo(tool));
    }

    @Override
    public boolean hasRarity() { return patched("minecraft:rarity"); }

    @Override
    public org.bukkit.inventory.ItemRarity getRarity() {
        if (!hasRarity()) throw new IllegalStateException("We don't have rarity! Check hasRarity first!");
        return org.bukkit.inventory.ItemRarity.valueOf(work.get(ItemComponents.RARITY).name());
    }

    @Override
    public void setRarity(org.bukkit.inventory.ItemRarity rarity) {
        work = rarity == null ? unpatched("minecraft:rarity") : work.with(ItemComponents.RARITY, org.domi.furnace.api.item.Rarity.valueOf(rarity.name()));
    }

    // ---- 옛 지역 이름(Paper 1.21.1: 칸이 없어 표시 이름을 돌려준다)

    @Override
    public boolean hasLocalizedName() { return false; }

    @Override
    public String getLocalizedName() { return getDisplayName(); }

    @Override
    public void setLocalizedName(String name) {}

    /** Paper: 되읽기 때 쓰는 데이터 버전 칸 — 이 계층은 늘 현재 판으로 읽으므로 쓰지 않는다. */
    @Override
    public void setVersion(int version) {}

    // ------------------------------------------------------------------ 속성 수정자
    // Paper: 아이템 패치에 attribute_modifiers 가 있을 때만 칸이 있다(없으면 null — 종류 기본값은 들지 않는다). 순서는 LinkedHashMultimap.

    private com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> modifiers() {
        if (!hasModifierSlot()) return null;
        com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> out =
                com.google.common.collect.LinkedHashMultimap.create();
        AttributeModifiers attrs = work.get(ItemComponents.ATTRIBUTE_MODIFIERS);
        for (AttributeModifiers.Entry e : attrs.modifiers()) {
            org.bukkit.attribute.Attribute a = org.bukkit.attribute.Attribute.byKey(org.bukkit.NamespacedKey.fromString(e.attribute()));
            if (a == null) continue;
            out.put(a, new org.bukkit.attribute.AttributeModifier(org.bukkit.NamespacedKey.fromString(e.id()), e.amount(),
                    org.bukkit.attribute.AttributeModifier.Operation.values()[e.operation().ordinal()],
                    org.bukkit.inventory.EquipmentSlotGroup.getByName(e.slot())));
        }
        return out;
    }

    /**
     * 종류 기본값과 같은 속성을 직접 넣었다(빈 목록이 기본값인 아이템에 빈 목록, 검에 검의 기본 속성). 스택 컴포넌트에서는 기본값과 같아 사라지므로
     * 따로 든다 — Paper 는 이 칸이 있어야 {@link ItemFlag#HIDE_ATTRIBUTES} 가 먹는다.
     */
    boolean defaultModifiers;

    /** Paper {@code attributeModifiers != null}. */
    private boolean hasModifierSlot() { return defaultModifiers || patched("minecraft:attribute_modifiers"); }

    private void modifiers(com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> m) {
        defaultModifiers = false;
        if (m == null) {
            work = unpatched("minecraft:attribute_modifiers");
            return;
        }
        List<AttributeModifiers.Entry> l = new ArrayList<>(m.size());
        for (Map.Entry<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> e : m.entries()) {
            org.bukkit.attribute.AttributeModifier mod = e.getValue();
            l.add(new AttributeModifiers.Entry(e.getKey().getKey().toString(), mod.getKey().toString(), mod.getAmount(),
                    AttributeModifiers.Operation.values()[mod.getOperation().ordinal()], mod.getSlotGroup().toString()));
        }
        AttributeModifiers cur = patched("minecraft:attribute_modifiers") ? work.get(ItemComponents.ATTRIBUTE_MODIFIERS) : null;
        // 종류 기본값과 같으면 패치에서 빠진다(바닐라 패치 규칙 — Paper 도 적용 때 같다)
        work = work.with(ItemComponents.ATTRIBUTE_MODIFIERS, new AttributeModifiers(l, cur == null || cur.showInTooltip()));
        defaultModifiers = !patched("minecraft:attribute_modifiers");
    }

    @Override
    public boolean hasAttributeModifiers() {
        var m = modifiers();
        return m != null && !m.isEmpty();
    }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getAttributeModifiers() {
        var m = modifiers();
        return m != null && !m.isEmpty() ? com.google.common.collect.ImmutableMultimap.copyOf(m) : null;
    }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getAttributeModifiers(org.bukkit.inventory.EquipmentSlot slot) {
        com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> out = com.google.common.collect.LinkedHashMultimap.create();
        var m = modifiers();
        if (m == null) return out;
        for (var e : m.entries()) if (e.getValue().getSlotGroup().test(slot)) out.put(e.getKey(), e.getValue());
        return out;
    }

    @Override
    public java.util.Collection<org.bukkit.attribute.AttributeModifier> getAttributeModifiers(org.bukkit.attribute.Attribute attribute) {
        Objects.requireNonNull(attribute, "Attribute cannot be null");
        var m = modifiers();
        if (m == null) return null;
        return m.containsKey(attribute) ? com.google.common.collect.ImmutableList.copyOf(m.get(attribute)) : null;
    }

    @Override
    public boolean addAttributeModifier(org.bukkit.attribute.Attribute attribute, org.bukkit.attribute.AttributeModifier modifier) {
        Objects.requireNonNull(attribute, "Attribute cannot be null");
        Objects.requireNonNull(modifier, "AttributeModifier cannot be null");
        var m = modifiers();
        if (m != null) {
            for (var e : m.entries()) {
                if (e.getValue().getKey().equals(modifier.getKey()) && e.getKey() == attribute) {
                    throw new IllegalArgumentException(String.format("Cannot register AttributeModifier. Modifier is already applied! %s", modifier));
                }
            }
        } else {
            m = com.google.common.collect.LinkedHashMultimap.create();
        }
        boolean r = m.put(attribute, modifier);
        modifiers(m);
        return r;
    }

    @Override
    public void setAttributeModifiers(com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> attributeModifiers) {
        if (attributeModifiers == null) {
            modifiers(null);
            return;
        }
        com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> m = com.google.common.collect.LinkedHashMultimap.create();
        // Paper: 키나 값이 null 인 짝은 넘겨준 모음에서 지우고(iterator.remove) 건너뛴다
        var it = attributeModifiers.entries().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (e.getKey() == null || e.getValue() == null) {
                it.remove();
                continue;
            }
            m.put(e.getKey(), e.getValue());
        }
        modifiers(m);
    }

    @Override
    public boolean removeAttributeModifier(org.bukkit.attribute.Attribute attribute) {
        Objects.requireNonNull(attribute, "Attribute cannot be null");
        var m = modifiers();
        if (m == null) return false;
        boolean r = !m.removeAll(attribute).isEmpty();
        if (r) modifiers(m);
        return r;
    }

    @Override
    public boolean removeAttributeModifier(org.bukkit.inventory.EquipmentSlot slot) {
        var m = modifiers();
        if (m == null) return false;
        int removed = 0;
        for (var it = m.entries().iterator(); it.hasNext(); ) {
            if (it.next().getValue().getSlotGroup().test(slot)) {
                it.remove();
                removed++;
            }
        }
        if (removed > 0) modifiers(m);
        return removed > 0;
    }

    @Override
    public boolean removeAttributeModifier(org.bukkit.attribute.Attribute attribute, org.bukkit.attribute.AttributeModifier modifier) {
        Objects.requireNonNull(attribute, "Attribute cannot be null");
        Objects.requireNonNull(modifier, "AttributeModifier cannot be null");
        var m = modifiers();
        if (m == null) return false;
        int removed = 0;
        for (var it = m.entries().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (e.getKey() == attribute && e.getValue().getKey().equals(modifier.getKey())) {
                it.remove();
                removed++;
            }
        }
        if (removed > 0) modifiers(m);
        return removed > 0;
    }

    // ------------------------------------------------------------------ 문자열 표현

    /** 컴포넌트 문자열 {@code [키=값,…]}(minecraft: 접두 생략, 지운 컴포넌트는 {@code !키={}}). 가정: Paper 의 출력 틀을 바닐라 /give 틀로 맞췄다. */
    @Override
    public String getAsComponentString() {
        ItemStack e = effective();
        StringBuilder sb = new StringBuilder("[");
        java.util.TreeMap<String, String> all = new java.util.TreeMap<>();
        for (Map.Entry<String, String> c : e.components().entrySet()) all.put(shortId(c.getKey()), c.getValue());
        for (String r : e.removedComponents()) all.put("!" + shortId(r), "{}");
        boolean first = true;
        for (Map.Entry<String, String> c : all.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append(c.getKey()).append('=').append(c.getValue());
        }
        return sb.append(']').toString();
    }

    private static String shortId(String id) { return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id; }

    @Override
    public String getAsString() { return getAsComponentString(); }

    // ------------------------------------------------------------------ 모험 모드 블록 목록(can_break·can_place_on)

    /** 컴포넌트의 직접 지정 블록 키(태그·빈 술어는 건너뛴다). 없으면 null. */
    private Set<com.destroystokyo.paper.Namespaced> adventureKeys(String id) {
        String snbt = work.components().get(id);
        if (snbt == null) return null;
        Set<com.destroystokyo.paper.Namespaced> out = new java.util.LinkedHashSet<>();
        for (Object p : NbtCompound.parse(snbt).getList("predicates").values()) {
            if (!(p instanceof NbtCompound pc) || !pc.contains("blocks")) continue;
            Object b = pc.get("blocks");
            if (b instanceof String one) addKey(out, one);
            else if (b instanceof NbtList l) for (Object o : l.values()) if (o instanceof String k) addKey(out, k);
        }
        return out;
    }

    private static void addKey(Set<com.destroystokyo.paper.Namespaced> out, String key) {
        if (key.startsWith("#")) return;
        org.bukkit.NamespacedKey k = org.bukkit.NamespacedKey.fromString(key);
        if (k != null) out.add(k);
    }

    private void setAdventureKeys(String id, java.util.Collection<? extends com.destroystokyo.paper.Namespaced> keys, ItemFlag hide) {
        if (keys == null || keys.isEmpty()) { work = unpatched(id); return; }
        NbtList preds = new NbtList();
        for (com.destroystokyo.paper.Namespaced k : keys) {
            NbtCompound pc = new NbtCompound();
            pc.putString("blocks", k.getNamespace() + ":" + k.getKey());
            preds.add(pc);
        }
        NbtCompound c = new NbtCompound();
        c.putList("predicates", preds);
        c.putBoolean("show_in_tooltip", !flags.contains(hide));
        work = work.withComponent(id, Snbt.write(c));
    }

    private static Set<org.bukkit.Material> materialsOf(Set<com.destroystokyo.paper.Namespaced> keys) {
        Set<org.bukkit.Material> out = new java.util.HashSet<>();
        if (keys != null) for (com.destroystokyo.paper.Namespaced k : keys) {
            org.bukkit.Material m = org.bukkit.Material.matchMaterial(k.getNamespace() + ":" + k.getKey());
            if (m != null) out.add(m);
        }
        return out;
    }

    private static Set<com.destroystokyo.paper.Namespaced> keysOf(Set<org.bukkit.Material> materials) {
        Set<com.destroystokyo.paper.Namespaced> out = new java.util.LinkedHashSet<>();
        if (materials != null) for (org.bukkit.Material m : materials) out.add(m.getKey());
        return out;
    }

    @Override
    public boolean hasDestroyableKeys() { Set<?> k = adventureKeys("minecraft:can_break"); return k != null && !k.isEmpty(); }

    @Override
    public Set<com.destroystokyo.paper.Namespaced> getDestroyableKeys() {
        Set<com.destroystokyo.paper.Namespaced> k = adventureKeys("minecraft:can_break");
        return k == null ? Set.of() : k;
    }

    @Override
    public void setDestroyableKeys(java.util.Collection<com.destroystokyo.paper.Namespaced> keys) { setAdventureKeys("minecraft:can_break", keys, ItemFlag.HIDE_DESTROYS); }

    @Override
    public boolean hasPlaceableKeys() { Set<?> k = adventureKeys("minecraft:can_place_on"); return k != null && !k.isEmpty(); }

    @Override
    public Set<com.destroystokyo.paper.Namespaced> getPlaceableKeys() {
        Set<com.destroystokyo.paper.Namespaced> k = adventureKeys("minecraft:can_place_on");
        return k == null ? Set.of() : k;
    }

    @Override
    public void setPlaceableKeys(java.util.Collection<com.destroystokyo.paper.Namespaced> keys) { setAdventureKeys("minecraft:can_place_on", keys, ItemFlag.HIDE_PLACED_ON); }

    @Override
    public Set<org.bukkit.Material> getCanDestroy() { return materialsOf(adventureKeys("minecraft:can_break")); }

    @Override
    public void setCanDestroy(Set<org.bukkit.Material> canDestroy) { setAdventureKeys("minecraft:can_break", keysOf(canDestroy), ItemFlag.HIDE_DESTROYS); }

    @Override
    public Set<org.bukkit.Material> getCanPlaceOn() { return materialsOf(adventureKeys("minecraft:can_place_on")); }

    @Override
    public void setCanPlaceOn(Set<org.bukkit.Material> canPlaceOn) { setAdventureKeys("minecraft:can_place_on", keysOf(canPlaceOn), ItemFlag.HIDE_PLACED_ON); }

    // ------------------------------------------------------------------ Damageable·Repairable

    @Override
    public boolean hasDamage() { return work.damage() > 0; }

    @Override
    public int getDamage() { return work.damage(); }

    @Override
    public void setDamage(int damage) {
        // 0 은 종류 기본값이라 타입 있는 쓰기가 칸을 떼어 버린다 — Paper 메타는 0 으로 정했다는 사실을 들고 다니므로 칸을 직접 둔다
        work = damage == 0 ? work.withComponent("minecraft:damage", "0") : work.with(ItemComponents.DAMAGE, damage);
    }

    /** Paper: damage 칸이 정해졌는가(0 으로 정했어도 참). */
    @Override
    public boolean hasDamageValue() { return patched("minecraft:damage"); }

    /** Paper: 칸을 비워 종류 기본값(0)으로 되돌린다. */
    @Override
    public void resetDamage() { work = unpatched("minecraft:damage"); }

    @Override
    public boolean hasMaxDamage() { return patched("minecraft:max_damage"); }

    @Override
    public int getMaxDamage() {
        if (!hasMaxDamage()) throw new IllegalStateException("We don't have max_damage! Check hasMaxDamage first!");
        return work.get(ItemComponents.MAX_DAMAGE);
    }

    @Override
    public void setMaxDamage(Integer maxDamage) {
        if (maxDamage != null && maxDamage <= 0) throw new IllegalArgumentException("max_damage must be > 0");
        work = maxDamage == null ? unpatched("minecraft:max_damage") : work.with(ItemComponents.MAX_DAMAGE, maxDamage);
    }

    @Override
    public boolean hasRepairCost() { return getRepairCost() > 0; }

    @Override
    public int getRepairCost() {
        Integer v = work.get(ItemComponents.REPAIR_COST);
        return v == null ? 0 : v;
    }

    @Override
    public void setRepairCost(int cost) { work = work.with(ItemComponents.REPAIR_COST, cost); }

    // ------------------------------------------------------------------ 블록 상태(minecraft:block_state)

    @Override
    public boolean hasBlockData() { return work.components().containsKey("minecraft:block_state"); }

    /** 그 재료의 기본 상태에 담긴 속성 가운데 그 블록이 받는 것만 입힌다(바닐라 BlockItemStateProperties#apply). */
    @Override
    public org.bukkit.block.data.BlockData getBlockData(org.bukkit.Material material) {
        var data = (org.bukkit.craftbukkit.block.data.CraftBlockData) org.bukkit.craftbukkit.block.data.CraftBlockData.newData(material, null);
        String raw = work.components().get("minecraft:block_state");
        if (raw != null && org.domi.furnace.api.nbt.Snbt.parse(raw) instanceof org.domi.furnace.api.nbt.NbtCompound tag) {
            for (String name : tag.keys()) {
                if (data.hasProp(name) && data.propValues(name).contains(tag.getString(name))) data.setRawProp(name, tag.getString(name));
            }
        }
        return data;
    }

    @Override
    public void setBlockData(org.bukkit.block.data.BlockData blockData) {
        if (blockData == null) {
            clearComponent("minecraft:block_state");
            return;
        }
        var tag = new org.domi.furnace.api.nbt.NbtCompound();
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) blockData).furnace().properties().forEach(tag::putString);
        setComponent("minecraft:block_state", org.domi.furnace.api.nbt.Snbt.write(tag));
    }

    // ------------------------------------------------------------------ 직렬화

    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> out = ItemMetaSerialization.serialize(this, kind(), work, effective(), flags);
        serializeKind(out);
        return out;
    }

    /** 직렬화 전용: 지금 컴포넌트(영속 데이터의 바뀐 것은 아직 안 들어 있다). */
    ItemStack work() { return work; }

    /** 직렬화 전용: 살아 있는 표시 항목 집합(읽을 때 채운다). */
    EnumSet<ItemFlag> flagSet() { return flags; }

    /** 직렬화 전용: 영속 데이터의 바뀐 것까지 반영한 컴포넌트. */
    ItemStack effective() { return pdc.dirty() ? work.withPersistentData(pdc::applyTo) : work; }

    // ------------------------------------------------------------------ 영속 데이터·같음·사본

    /** 플러그인이 받는 묶음(Paper 처럼 메타마다 하나, 같은 객체) — 몸은 {@link #pdc}. */
    private PersistentDataContainer pdcView;

    @Override
    public PersistentDataContainer getPersistentDataContainer() {
        PersistentDataContainer v = pdcView;
        if (v == null) pdcView = v = org.domi.furnace.compat.paper.PdcViews.craft(pdc);
        return v;
    }

    @Override
    public CraftMetaItem clone() {
        CraftMetaItem c = create(kind(), work, EnumSet.copyOf(flags), pdc.copy());
        c.emptyLore = emptyLore;
        c.defaultModifiers = defaultModifiers;
        return c;
    }

    /**
     * 다른 종류의 메타로 옮긴다(Paper CraftItemFactory#asMetaFor). 같은 종류면 자기 자신. 일반 메타로 옮길 때는 지금 종류가 맡던 값을 버리고,
     * 일반 메타에서 옮길 때는 컴포넌트가 모두 따라간다(Paper 의 unhandled 가 그 컴포넌트를 들고 다닌다).
     */
    CraftMetaItem asKind(MetaKind target) {
        if (target == kind() && target != MetaKind.UNSPECIFIC) return this;
        ItemStack w = work;
        if (kind() != MetaKind.UNSPECIFIC && kind() != target) {
            // 목적지 종류도 맡는 컴포넌트(가죽 말 갑옷 ↔ 가죽 방어구의 염색 색)는 남긴다 — Paper 는 이 옮김에서 색을 잃지만 같은 컴포넌트라 잃을 이유가 없다
            Map<String, String> comps = new java.util.TreeMap<>(w.components());
            comps.keySet().removeAll(kind().handledComponents());
            for (String id : target.handledComponents()) if (work.components().containsKey(id)) comps.put(id, work.components().get(id));
            w = new ItemStack(w.type(), w.amount(), comps, w.removedComponents());
            w = CraftMetaBook.convertPages(kind(), target, work, w);
        }
        CraftMetaItem c = create(target, w, EnumSet.copyOf(flags), pdc.copy());
        c.emptyLore = emptyLore;
        c.defaultModifiers = defaultModifiers;
        return c;
    }

    /** 아무것도 정하지 않은 메타인가(Paper CraftMetaItem#isEmpty). 비어 있으면 setItemMeta 가 아이템의 컴포넌트를 모두 지운다. */
    boolean isEmpty() { return work.components().isEmpty() && work.removedComponents().isEmpty() && flags.isEmpty() && pdc.isEmpty(); }

    /** 이 메타를 붙일 수 있는 아이템 종류인가(Paper CraftMetaItem#applicableTo). 공기와 아이템이 아닌 것은 안 된다. */
    boolean appliesToItem(String itemType) {
        if (itemType.equals("minecraft:air")) return false;
        org.bukkit.Material m = org.bukkit.Material.matchMaterial(itemType);
        if (m != null && !m.isItem()) return false;
        return kind() == MetaKind.UNSPECIFIC || kind().accepts(MetaKind.of(itemType));
    }

    /** 컴포넌트를 정해진 값(SNBT)으로 둔다. */
    final void setComponent(String id, String snbt) { work = work.withComponent(id, snbt); }

    /**
     * 컴포넌트를 "정하지 않은" 상태로 되돌린다 — 값도 지움 표시도 없앤다(Paper 는 적용할 때 정한 것만 쓰므로 아이템 종류의 기본값이 남는다).
     * 기본값이 있는 컴포넌트(현수막의 빈 무늬 목록)에 지움 표시가 남으면 같은 현수막끼리 쌓이지 않는다.
     */
    final void clearComponent(String id) {
        if (!work.components().containsKey(id) && !work.removedComponents().contains(id)) return;
        Map<String, String> comps = new java.util.TreeMap<>(work.components());
        comps.remove(id);
        Set<String> removed = new java.util.TreeSet<>(work.removedComponents());
        removed.remove(id);
        work = new ItemStack(work.type(), work.amount(), comps, removed);
    }

    /** 직렬화 전용: 종류별 키를 맵에 적는다. */
    void serializeKind(Map<String, Object> out) {}

    /** 직렬화 전용: 맵의 종류별 키를 읽어 들인다. */
    void deserializeKind(Map<String, Object> map) {}

    @Override
    public boolean equals(Object o) {
        // 종류는 보지 않는다(Paper 도 한쪽의 종류별 값이 비어 있으면 종류가 달라도 같다): 컴포넌트가 같으면 아이템에 적용한 결과가 같다.
        // 설정·스트림에서 되읽은 메타는 아직 어느 아이템 종류에도 붙지 않았다
        return o instanceof CraftMetaItem m && m.work().components().equals(work().components()) && m.work().removedComponents().equals(work().removedComponents())
                && m.flags.equals(flags) && m.pdc.equals(pdc);
    }

    @Override
    public int hashCode() { return Objects.hash(work().components(), work().removedComponents(), flags, pdc); }

    @Override
    public String toString() { return "ItemMeta" + work.components() + flags; }

    // 1.21.4: customName 은 displayName(custom_name 컴포넌트)의 새 이름이다
    @Override
    public net.kyori.adventure.text.Component customName() { return displayName(); }

    @Override
    public void customName(net.kyori.adventure.text.Component customName) { displayName(customName); }

    @Override
    public boolean hasCustomName() { return hasDisplayName(); }
}
