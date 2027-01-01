package org.bukkit.inventory;

import com.google.common.base.Preconditions; // api-copy:import
import io.papermc.paper.registry.RegistryKey; // api-copy:import
import java.util.Locale; // api-copy:import
import java.util.function.Consumer; // api-copy:import
import java.util.function.Predicate; // api-copy:import
import net.kyori.adventure.text.Component; // api-copy:import
import org.bukkit.Bukkit; // api-copy:import
import org.bukkit.NamespacedKey; // api-copy:import
import org.bukkit.Translatable; // api-copy:import
import org.bukkit.UndefinedNullability; // api-copy:import
import org.bukkit.Utility; // api-copy:import
import org.bukkit.inventory.meta.Damageable; // api-copy:import
import org.bukkit.material.MaterialData; // api-copy:import
import org.bukkit.persistence.PersistentDataContainer; // api-copy:import
import org.jetbrains.annotations.NotNull; // api-copy:import
import org.jetbrains.annotations.Nullable; // api-copy:import
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemEnchantments;
import org.domi.furnace.compat.paper.ItemMetaBridge;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.ItemMetaSerialization;
import org.domi.furnace.compat.paper.ItemSlot;
import org.domi.furnace.compat.paper.LegacyMaterials;
import org.domi.furnace.compat.paper.PlainSlot;

/**
 * 아이템 스택. 직접 만든 것은 값을 스스로 들고 있고, 인벤토리에서 꺼낸 것은 그 칸을 비추는 "거울"이라
 * 바꾸면 칸에 곧바로 반영된다(Bukkit 과 같다). 종류·개수·내구도·메타(이름·설명·마법 부여·영속 데이터)를 다룬다.
 * Material 로 나타낼 수 없는 아이템(데이터 팩·플러그인 아이템)의 getType 은 Paper 처럼 AIR 다(값은 그대로 남는다).
 */
public class ItemStack implements Cloneable, ConfigurationSerializable, org.bukkit.Translatable,
        net.kyori.adventure.text.event.HoverEventSource<net.kyori.adventure.text.event.HoverEvent.ShowItem>, net.kyori.adventure.translation.Translatable,
        io.papermc.paper.persistence.PersistentDataViewHolder {

    private final ItemSlot slot;
    private volatile io.papermc.paper.persistence.PersistentDataContainerView pdcView;
    private org.bukkit.material.MaterialData data = null;

    /** 호환 모듈 전용 — 칸에 붙은 스택. */
    public ItemStack(ItemSlot slot) { this.slot = Objects.requireNonNull(slot, "slot"); }

    /** 호환 모듈 전용 — 이 스택이 읽고 쓰는 칸. */
    public final ItemSlot furnaceSlot() { return slot; }

    /** 하위 클래스용(Paper 와 같은 protected 생성자) — 공기, 개수 0. */
    protected ItemStack() { this(CompatItems.plainSlot(Material.AIR, 0)); }

    public ItemStack(Material type) { this(type, 1); }

    /**
     * 그 종류·개수의 스택. Paper 1.21.1 은 아이템이 아닌 종류와 0 이하 개수를 IllegalArgumentException 으로 거절하지만(of 경유),
     * Spigot·옛 Bukkit 은 받아들이고 인벤토리에 넣을 때 빈 칸으로 본다 — 플러그인이 실패하지 않도록 옛 쪽을 따른다(of 는 Paper 그대로 거절).
     */
    public ItemStack(Material type, int amount) { this(type, amount, (short) 0, null); }

    /** 내구도(손상 값)까지 정한 스택(옛 API). 0 이 아니면 {@link #setDurability} 한다. */
    @Deprecated
    public ItemStack(Material type, int amount, short damage) { this(type, amount, damage, null); }

    /**
     * 옛 데이터 값(byte)까지 받는 생성자. 데이터 값은 레거시 Material 에만 뜻이 있어(Paper: Material.getNewData) 지금 Material 이면
     * IllegalArgumentException("Cannot get new data of Modern Material") — Paper·Spigot 과 같다.
     */
    @Deprecated
    public ItemStack(Material type, int amount, short damage, Byte data) {
        this(legacySlot(checkType(type), amount, damage, data));
        if (damage != 0) setDurability(damage);
        if (data != null) throw new IllegalArgumentException("Cannot get new data of Modern Material");
    }

    /**
     * Paper: 옛 상수는 만들 때 지금 종류로 바꾼다(UnsafeValues#fromLegacy, 아이템 우선). 내구도가 있는 종류는 데이터 값(byte)으로, 없는 종류는
     * data 가 없으면 damage 를 데이터 값으로 본다. 대응이 없으면 빈 스택.
     */
    private static ItemSlot legacySlot(Material type, int amount, short damage, Byte data) {
        if (!type.isLegacy()) return CompatItems.plainSlot(type, amount);
        int value = data != null ? data : type.getMaxDurability() > 0 ? 0 : (byte) damage;
        Material now = LegacyMaterials.fromLegacy(type, value, true);
        return CompatItems.plainSlot(now, now == Material.AIR ? 0 : amount);
    }

    private static Material checkType(Material type) {
        if (type == null) throw new IllegalArgumentException("Material cannot be null");
        return type;
    }

    /** 그 종류 한 개(Paper). 아이템이 아니면 IllegalArgumentException. */
    public static ItemStack of(Material type) { return of(type, 1); }

    /** 그 종류·개수의 스택(Paper). 아이템이 아닌 종류("X isn't an item")와 0 이하 개수("amount must be greater than 0")는 IllegalArgumentException. */
    public static ItemStack of(Material type, int amount) {
        if (!type.isItem()) throw new IllegalArgumentException(type + " isn't an item");
        if (amount <= 0) throw new IllegalArgumentException("amount must be greater than 0");
        return type.isAir() ? empty() : new ItemStack(CompatItems.plainSlot(type, amount));
    }

    /** 빈 스택(공기, 개수 0) — Paper {@code Bukkit.getUnsafe().createEmptyStack()}. */
    public static ItemStack empty() { return org.bukkit.Bukkit.getUnsafe().createEmptyStack(); }

    public ItemStack(ItemStack stack) {
        this(CompatItems.copySlot(Objects.requireNonNull(stack, "Cannot copy null stack")));
        this.data = stack.data;   // Paper: this.data = stack.getData() — 이미 정해진 값만 옮기고, 아니면 읽을 때 같은 값으로 만든다
    }

    /** 호환 모듈 전용 — 지금 값(Furnace 쪽 불변 스택). */
    public org.domi.furnace.api.item.ItemStack asFurnace() { return slot.get(); }

    /**
     * 호환 모듈 전용 — 이 스택의 변경 번호: 값을 바꾸는 모든 메서드(setType·setAmount·setDurability·setItemMeta·마법 부여 추가·제거)가 올린다.
     * 같은 객체의 번호가 같으면 값이 같다. 칸을 비추는 스택은 추적하지 않아 -1(비교는 값으로).
     */
    public long changeStamp() { return slot.changeStamp(); }

    public Material getType() { return CompatItems.material(slot.get().type()); }

    public void setType(Material type) {
        Objects.requireNonNull(type, "Material cannot be null");
        type = LegacyMaterials.fromLegacy(type);   // Paper CraftItemStack#setType: 옛 상수는 지금 종류로
        var cur = slot.get();
        int amount = slot.amount();
        // 목록에 없는 아이템은 AIR 로 읽히므로 setType(getType()) 이 지우지 않게 한다(Paper: 지금 종류와 같으면 그대로)
        if (type == Material.AIR && !cur.isEmpty() && CompatItems.unlisted(cur.type())) return;
        slot.set(new org.domi.furnace.api.item.ItemStack(type.getKey().toString(), Math.max(0, amount), cur.components(), cur.removedComponents()));
        if (amount < 0 || amount == 0) slot.setAmount(amount);
    }

    public int getAmount() { return slot.amount(); }

    public void setAmount(int amount) { slot.setAmount(amount); }

    public boolean isEmpty() { return getAmount() <= 0 || slot.get().isEmpty(); }

    /** 이 종류가 한 칸에 쌓이는 최대 개수(메타의 max_stack_size 가 있으면 그 값). */
    public int getMaxStackSize() {
        // 목록에 없는 아이템은 메타에 한도가 없으면 실제 한도를 몰라, 더 합쳐지지 않게 지금 개수를 한도로 본다
        if (!isEmpty() && CompatItems.unlisted(slot.get().type())) {
            Integer own = slot.get().get(ItemComponents.MAX_STACK_SIZE);
            return own != null ? own : getAmount();
        }
        Material m = getType();
        if (!m.isItem()) return m.getMaxStackSize();
        Integer v = slot.get().get(ItemComponents.MAX_STACK_SIZE);
        return v != null ? v : m.getMaxStackSize();
    }

    /**
     * 종류만 바꾼 새 스택(Paper CraftItemStack#withType): 개수·컴포넌트를 옮기고, 새 종류에 맞지 않는 메타는 메타 다시 넣기로 걸러진다. 공기면 빈 스택.
     */
    public ItemStack withType(Material type) {
        if (type == Material.AIR) return empty();
        var cur = slot.get();
        int amount = getAmount();
        ItemStack out = new ItemStack(new PlainSlot(new org.domi.furnace.api.item.ItemStack(type.getKey().toString(), Math.max(0, amount),
                cur.components(), cur.removedComponents()), amount));
        out.setItemMeta(out.getItemMeta());
        return out;
    }

    /** 한 개짜리 사본(Paper). */
    public ItemStack asOne() { return asQuantity(1); }

    /** 개수만 바꾼 사본(Paper). */
    public ItemStack asQuantity(int qty) {
        ItemStack c = clone();
        c.setAmount(qty);
        return c;
    }

    /** 하나 더한다(Paper) — 최대 쌓기 개수를 넘지 않는다. 이 스택을 돌려준다. */
    public ItemStack add() { return add(1); }

    public ItemStack add(int qty) {
        setAmount(Math.min(getMaxStackSize(), getAmount() + qty));
        return this;
    }

    /** 하나 뺀다(Paper) — 0 아래로 내려가지 않는다. 이 스택을 돌려준다. */
    public ItemStack subtract() { return subtract(1); }

    public ItemStack subtract(int qty) {
        setAmount(Math.max(0, getAmount() - qty));
        return this;
    }

    /**
     * Paper: 이 스택의 MaterialData. 옛 상수가 있는 종류면 처음 읽을 때 {@code toLegacy(type).getNewData(durability)} 로 만든다.
     */
    @Deprecated(forRemoval = true, since = "1.13")
    public org.bukkit.material.MaterialData getData() {
        Material mat = org.bukkit.Bukkit.getUnsafe().toLegacy(getType());
        if (data == null && mat != null && mat.getData() != null) {
            data = mat.getNewData((byte) this.getDurability());
        }
        return data;
    }

    /** Paper: 이 종류의 MaterialData 클래스(또는 MaterialData 자체)만 받는다. */
    @Deprecated(forRemoval = true, since = "1.13")
    public void setData(org.bukkit.material.MaterialData data) {
        if (data == null) {
            this.data = null;
        } else {
            Material mat = org.bukkit.Bukkit.getUnsafe().toLegacy(getType());
            if ((data.getClass() == mat.getData()) || (data.getClass() == org.bukkit.material.MaterialData.class)) {
                this.data = data;
            } else {
                throw new IllegalArgumentException("Provided data is not of type " + mat.getData().getName() + ", found " + data.getClass().getName());
            }
        }
    }

    public short getDurability() { return (short) slot.get().damage(); }

    public void setDurability(short durability) { slot.set(slot.get().with(ItemComponents.DAMAGE, (int) durability)); }

    // ------------------------------------------------------------------ 메타

    /**
     * 이 스택의 영속 데이터 읽기 전용 보기(Paper 와 같다) — 읽을 때마다 지금 칸의 데이터를 본다(스택을 고친 뒤에도 같은 보기가 새 값을 준다).
     * 쓰려면 {@link #getItemMeta()} 의 컨테이너를 고쳐 {@link #setItemMeta} 로 돌려놓는다.
     */
    @Override
    public io.papermc.paper.persistence.PersistentDataContainerView getPersistentDataContainer() {
        var v = pdcView;
        if (v == null) pdcView = v = org.domi.furnace.compat.paper.PdcViews.live(() -> slot.get().persistentData());
        return v;
    }

    public boolean hasItemMeta() {
        var s = slot.get();
        return !s.components().isEmpty() || !s.removedComponents().isEmpty();
    }

    /** 메타의 사본(재료에 맞는 종류 — 머리면 SkullMeta 등). 바꾼 뒤 {@link #setItemMeta} 로 돌려놓아야 반영된다. 공기는 null. */
    public ItemMeta getItemMeta() { return ItemMetaBridge.of(slot.get()); }

    /**
     * 메타를 넣는다(Paper CraftItemStack#setItemMeta). null 이거나 비어 있으면 메타(구성 요소)를 모두 없앤다. 이 아이템에 붙일 수 없는 종류의 메타
     * (예: 머리 메타를 돌에)면 아무것도 바꾸지 않고 false. Furnace 가 만든 메타가 아니면 IllegalArgumentException.
     */
    public boolean setItemMeta(ItemMeta meta) {
        var cur = slot.get();
        if (meta == null) {
            slot.set(new org.domi.furnace.api.item.ItemStack(cur.type(), cur.amount()));
            return true;
        }
        var next = ItemMetaBridge.putInto(meta, cur);
        if (next == null) return false;
        slot.set(next);
        return true;
    }

    /** 메타를 꺼내 고치고 다시 넣는다(Paper). 메타가 그 형이 아니면(공기 포함) 아무것도 안 하고 false. */
    public boolean editMeta(java.util.function.Consumer<? super ItemMeta> consumer) { return editMeta(ItemMeta.class, consumer); }

    public <M extends ItemMeta> boolean editMeta(Class<M> metaClass, java.util.function.Consumer<? super M> consumer) {
        ItemMeta meta = getItemMeta();
        if (metaClass.isInstance(meta)) {
            consumer.accept(metaClass.cast(meta));
            setItemMeta(meta);
            return true;
        }
        return false;
    }

    /** 설명 줄(옛 문자열). 메타나 설명이 없으면 null(Paper). */
    @Deprecated
    public java.util.List<String> getLore() {
        if (!hasItemMeta()) return null;
        ItemMeta meta = getItemMeta();
        return meta.hasLore() ? meta.getLore() : null;
    }

    /** 설명 줄(Adventure). 메타나 설명이 없으면 null(Paper). */
    public java.util.List<net.kyori.adventure.text.Component> lore() {
        if (!hasItemMeta()) return null;
        ItemMeta meta = getItemMeta();
        return meta.hasLore() ? meta.lore() : null;
    }

    /** 설명 줄을 넣는다(Paper). 메타가 없는 종류(공기)면 IllegalStateException("Cannot set lore on X"). */
    @Deprecated
    public void setLore(java.util.List<String> lore) {
        ItemMeta meta = getItemMeta();
        if (meta == null) throw new IllegalStateException("Cannot set lore on " + getType());
        meta.setLore(lore);
        setItemMeta(meta);
    }

    public void lore(java.util.List<? extends net.kyori.adventure.text.Component> lore) {
        ItemMeta meta = getItemMeta();
        if (meta == null) throw new IllegalStateException("Cannot set lore on " + getType());
        meta.lore(lore);
        setItemMeta(meta);
    }

    /** 표시 숨김 깃발을 붙인다(Paper). 메타가 없는 종류면 IllegalStateException("Cannot add flags on X"). */
    public void addItemFlags(ItemFlag... itemFlags) {
        ItemMeta meta = getItemMeta();
        if (meta == null) throw new IllegalStateException("Cannot add flags on " + getType());
        meta.addItemFlags(itemFlags);
        setItemMeta(meta);
    }

    public void removeItemFlags(ItemFlag... itemFlags) {
        ItemMeta meta = getItemMeta();
        if (meta == null) throw new IllegalStateException("Cannot remove flags on " + getType());
        meta.removeItemFlags(itemFlags);
        setItemMeta(meta);
    }

    /** 붙은 깃발(메타가 없으면 빈 집합). */
    public java.util.Set<ItemFlag> getItemFlags() {
        ItemMeta meta = getItemMeta();
        return meta == null ? java.util.Collections.emptySet() : meta.getItemFlags();
    }

    public boolean hasItemFlag(ItemFlag flag) {
        ItemMeta meta = getItemMeta();
        return meta != null && meta.hasItemFlag(flag);
    }

    // ------------------------------------------------------------------ 번역 키·수리·사용 시간(Paper)

    /** 번역 키(바닐라 Item.getDescriptionId(stack) — 물약·자석 나침반·바탕색 방패는 스택에 따라 다르다). */
    @Override
    public String getTranslationKey() { return org.bukkit.Bukkit.getUnsafe().getTranslationKey(this); }

    @Override
    public String translationKey() { return org.bukkit.Bukkit.getUnsafe().getTranslationKey(this); }

    /** 채팅용 표시 이름(Paper: ItemFactory#displayName — [이름], 희귀도 색, show_item 호버). */
    public net.kyori.adventure.text.Component displayName() { return org.bukkit.Bukkit.getServer().getItemFactory().displayName(this); }

    /** show_item 호버(Paper: ItemFactory#asHoverEvent). */
    @Override
    public net.kyori.adventure.text.event.HoverEvent<net.kyori.adventure.text.event.HoverEvent.ShowItem> asHoverEvent(
            java.util.function.UnaryOperator<net.kyori.adventure.text.event.HoverEvent.ShowItem> op) {
        return org.bukkit.Bukkit.getServer().getItemFactory().asHoverEvent(this, op);
    }

    /** 서버 언어로 편 이름(Paper: ItemFactory#getI18NDisplayName — 붙인 이름은 보지 않는다). */
    @Deprecated
    public String getI18NDisplayName() { return org.bukkit.Bukkit.getServer().getItemFactory().getI18NDisplayName(this); }

    public ItemStack damage(int amount, org.bukkit.entity.LivingEntity livingEntity) { return livingEntity.damageItemStack(this, amount); }

    /** 서버가 읽을 때 하는 변환을 거친 사본(Paper: ItemFactory#ensureServerConversions). */
    public ItemStack ensureServerConversions() { return org.bukkit.Bukkit.getServer().getItemFactory().ensureServerConversions(this); }

    /** 이 스택을 재료 repairMaterial 로 모루에서 고칠 수 있는가(Paper UnsafeValues#isValidRepairItemStack). */
    public boolean isRepairableBy(ItemStack repairMaterial) { return org.bukkit.Bukkit.getUnsafe().isValidRepairItemStack(this, repairMaterial); }

    /** 이 스택(재료)으로 toBeRepaired 를 고칠 수 있는가. */
    public boolean canRepair(ItemStack toBeRepaired) { return org.bukkit.Bukkit.getUnsafe().isValidRepairItemStack(toBeRepaired, this); }

    /** 최대 사용 틱(엔티티 없이). 쇠뇌는 엔티티가 있어야 해 UnsupportedOperationException(Paper). */
    @Deprecated
    public int getMaxItemUseDuration() { return getMaxItemUseDuration(null); }

    /** 최대 사용 틱(바닐라 ItemStack.getUseDuration(entity)). 빈 스택은 0. 엔티티 없이 쇠뇌면 UnsupportedOperationException(Paper). */
    public int getMaxItemUseDuration(org.bukkit.entity.LivingEntity entity) {
        var s = slot.get();
        if (isEmpty() || !getType().isItem()) return 0;   // 바닐라 빈 스택(공기·개수 0·아이템 아닌 종류)의 아이템은 공기 — 쇠뇌도 0
        if (entity == null && "minecraft:crossbow".equals(s.type())) {
            throw new UnsupportedOperationException("This item requires an entity to determine the max use duration");
        }
        return org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().itemUseDuration(s);
    }

    // ------------------------------------------------------------------ 마법 부여

    public Map<Enchantment, Integer> getEnchantments() {
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        ItemEnchantments e = slot.get().get(ItemComponents.ENCHANTMENTS);
        if (e == null) return out;
        for (var en : e.levels().entrySet()) {
            Enchantment k = Enchantment.fromKey(en.getKey());
            if (k != null) out.put(k, en.getValue());
        }
        return out;
    }

    public boolean containsEnchantment(Enchantment ench) { return getEnchantmentLevel(ench) > 0; }

    public int getEnchantmentLevel(Enchantment ench) {
        ItemEnchantments e = slot.get().get(ItemComponents.ENCHANTMENTS);
        return e == null ? 0 : e.level(ench.getKey().toString());
    }

    /** 레벨 1~255 이면 넣는다(Bukkit 이 하는 최대 레벨·적용 아이템 검사는 서버가 값을 알려 주지 않아 하지 않는다). */
    public void addEnchantment(Enchantment ench, int level) {
        Objects.requireNonNull(ench, "Enchantment cannot be null");
        if (level < 1 || level > 255) throw new IllegalArgumentException("Enchantment level is either too low or too high (given " + level + ", bounds are 1 to 255)");
        addUnsafeEnchantment(ench, level);
    }

    public void addEnchantments(Map<Enchantment, Integer> enchantments) {
        Objects.requireNonNull(enchantments, "Enchantments cannot be null");
        for (var e : enchantments.entrySet()) addEnchantment(e.getKey(), e.getValue());
    }

    public void addUnsafeEnchantment(Enchantment ench, int level) {
        Objects.requireNonNull(ench, "Enchantment cannot be null");
        ItemEnchantments cur = slot.get().get(ItemComponents.ENCHANTMENTS);
        slot.set(slot.get().with(ItemComponents.ENCHANTMENTS, (cur == null ? ItemEnchantments.EMPTY : cur).with(ench.getKey().toString(), level)));
    }

    public void addUnsafeEnchantments(Map<Enchantment, Integer> enchantments) {
        Objects.requireNonNull(enchantments, "Enchantments cannot be null");
        for (var e : enchantments.entrySet()) addUnsafeEnchantment(e.getKey(), e.getValue());
    }

    /** 지운 마법 부여의 이전 레벨(없었으면 0). */
    public int removeEnchantment(Enchantment ench) {
        ItemEnchantments cur = slot.get().get(ItemComponents.ENCHANTMENTS);
        int old = cur == null ? 0 : cur.level(ench.getKey().toString());
        if (old > 0) slot.set(slot.get().with(ItemComponents.ENCHANTMENTS, cur.without(ench.getKey().toString())));
        return old;
    }

    /** 마법 부여를 모두 지운다(Paper: enchantments 컴포넌트를 빈 값으로 — 아이템 기본값이면 패치에서 빠진다). 공기는 그대로. */
    public void removeEnchantments() {
        if (getType() == Material.AIR) return;
        slot.set(slot.get().with(ItemComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
    }

    // ------------------------------------------------------------------ 직렬화

    /** Paper: 이 아이템을 NBT(gzip, DataVersion 포함) 바이트로. 빈 아이템이면 IllegalArgumentException. */
    public byte[] serializeAsBytes() { return org.bukkit.Bukkit.getUnsafe().serializeItem(this); }

    /** Paper: {@link #serializeAsBytes} 의 반대. */
    public static ItemStack deserializeBytes(byte[] bytes) { return org.bukkit.Bukkit.getUnsafe().deserializeItem(bytes); }

    /**
     * 설정·객체 스트림용 맵(Paper 1.21.1 과 같은 모양): v(데이터 버전 3955), type(Material 이름), amount(1 이 아닐 때만), meta(내용이 있을 때만).
     * ConfigurationSerialization 이 {@code ==: org.bukkit.inventory.ItemStack} 와 함께 저장한다.
     */
    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("v", ItemMetaSerialization.DATA_VERSION);
        result.put("type", getType().name());
        if (getAmount() != 1) result.put("amount", getAmount());
        ItemMeta meta = getItemMeta();
        if (ItemMetaBridge.isCraftMeta(meta) && meta.serialize().size() > 1) result.put("meta", meta);
        return result;
    }

    /**
     * {@link #serialize} 의 맵에서 되읽는다(ConfigurationSerialization 이 부른다). 옛 {@code damage}·{@code enchantments} 키도 받는다.
     * Paper 처럼 v 가 없는 맵(1.13 이전 형식)은 옛 재료 이름과 damage(데이터 값)로 지금 종류를 고르고,
     * v 가 있으면 그 판의 이름을 지금 이름으로 바꾼다.
     */
    public static ItemStack deserialize(Map<String, Object> args) {
        short damage = args.containsKey("damage") ? ((Number) args.get("damage")).shortValue() : 0;
        String typeName = (String) args.get("type");
        int version = args.containsKey("v") ? ((Number) args.get("v")).intValue() : -1;
        Material type;
        if (version >= 0) {
            type = org.bukkit.Bukkit.getUnsafe().getMaterial(typeName, version);
        } else {
            Material legacy = Material.getMaterial(Material.LEGACY_PREFIX + typeName);
            if (legacy != null) {
                byte data = legacy.getMaxDurability() == 0 ? (byte) damage : 0;   // 도구의 damage 는 데이터 값이 아니라 내구도다
                type = org.bukkit.Bukkit.getUnsafe().fromLegacy(new org.bukkit.material.MaterialData(legacy, data), true);
                if (data != 0) damage = 0;
            } else {
                type = Material.getMaterial(typeName);   // 옛 표에 없는 이름은 지금 이름으로
            }
        }
        if (type == null) throw new IllegalArgumentException("Material cannot be null (type=" + typeName + ")");
        int amount = args.containsKey("amount") ? ((Number) args.get("amount")).intValue() : 1;

        ItemStack result = new ItemStack(type, amount);
        if (damage != 0) result.setDurability(damage);

        if (args.get("enchantments") instanceof Map<?, ?> raw) { // 옛 형식(deprecated)
            for (var entry : raw.entrySet()) {
                Enchantment ench = Enchantment.fromKey(entry.getKey().toString());
                if (ench != null && entry.getValue() instanceof Number level) result.addUnsafeEnchantment(ench, level.intValue());
            }
        }
        if (args.get("meta") instanceof ItemMeta meta) result.setItemMeta(meta);
        return result;
    }

    // ------------------------------------------------------------------ 데이터 구성 요소(Paper 1.21.3)

    /** 지금 값(붙은 값, 없으면 아이템 기본값). 없거나 빈 스택이면 null. */
    public <T> T getData(final io.papermc.paper.datacomponent.DataComponentType.Valued<T> type) { return org.domi.furnace.compat.paper.datacomponent.ComponentAccess.get(slot.get(), type); }

    public <T> T getDataOrDefault(final io.papermc.paper.datacomponent.DataComponentType.Valued<? extends T> type, final T fallback) {
        T value = getData(type);
        return value != null ? value : fallback;
    }

    public boolean hasData(final io.papermc.paper.datacomponent.DataComponentType type) { return org.domi.furnace.compat.paper.datacomponent.ComponentAccess.has(slot.get(), type); }

    public java.util.Set<io.papermc.paper.datacomponent.DataComponentType> getDataTypes() { return org.domi.furnace.compat.paper.datacomponent.ComponentAccess.types(slot.get()); }

    public <T> void setData(final io.papermc.paper.datacomponent.DataComponentType.Valued<T> type, final io.papermc.paper.datacomponent.DataComponentBuilder<T> builder) {
        setData(type, builder.build());
    }

    public <T> void setData(final io.papermc.paper.datacomponent.DataComponentType.Valued<T> type, final T value) { replaceData(org.domi.furnace.compat.paper.datacomponent.ComponentAccess.set(slot.get(), type, value)); }

    public void setData(final io.papermc.paper.datacomponent.DataComponentType.NonValued type) { replaceData(org.domi.furnace.compat.paper.datacomponent.ComponentAccess.set(slot.get(), type)); }

    public void unsetData(final io.papermc.paper.datacomponent.DataComponentType type) { replaceData(org.domi.furnace.compat.paper.datacomponent.ComponentAccess.unset(slot.get(), type)); }

    /** 아이템 기본값으로 되돌린다. */
    public void resetData(final io.papermc.paper.datacomponent.DataComponentType type) { replaceData(org.domi.furnace.compat.paper.datacomponent.ComponentAccess.reset(slot.get(), type)); }

    public boolean isDataOverridden(final io.papermc.paper.datacomponent.DataComponentType type) { return org.domi.furnace.compat.paper.datacomponent.ComponentAccess.isOverridden(slot.get(), type); }

    private void replaceData(final org.domi.furnace.api.item.ItemStack next) {
        if (next != slot.get()) slot.set(next);
    }

    public boolean matchesWithoutData(final ItemStack item, final java.util.Set<io.papermc.paper.datacomponent.DataComponentType> exclude) { return matchesWithoutData(item, exclude, false); }

    public boolean matchesWithoutData(final ItemStack item, final java.util.Set<io.papermc.paper.datacomponent.DataComponentType> exclude, final boolean ignoreCount) {
        if (item == this) return true;
        if (isEmpty() || item.isEmpty()) return isEmpty() && item.isEmpty();
        if (!ignoreCount && getAmount() != item.getAmount()) return false;
        if (getType() != item.getType()) return false;
        return org.domi.furnace.compat.paper.datacomponent.ComponentAccess.samePatch(slot.get(), item.slot.get(), exclude);
    }

    // ------------------------------------------------------------------ 같음

    /** 종류와 메타가 같은가(개수는 보지 않는다). */
    public boolean isSimilar(ItemStack stack) {
        if (stack == null) return false;
        if (stack == this) return true;
        return slot.get().isSimilar(stack.slot.get());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ItemStack stack)) return false;
        return getAmount() == stack.getAmount() && isSimilar(stack);
    }

    @Override
    public int hashCode() {
        var s = slot.get();
        return Objects.hash(s.type(), getAmount(), s.components(), s.removedComponents());
    }

    /** Paper: 이 아이템의 설명 줄(Bukkit.getUnsafe().computeTooltipLines). */
    public java.util.List<net.kyori.adventure.text.Component> computeTooltipLines(final io.papermc.paper.inventory.tooltip.TooltipContext tooltipContext,
                                                                                 final org.bukkit.entity.Player player) {
        return org.bukkit.Bukkit.getUnsafe().computeTooltipLines(this, tooltipContext, player);
    }

    @Override
    public ItemStack clone() { return new ItemStack(this); }

    @Override
    public String toString() {
        var s = slot.get();
        return "ItemStack{" + s.type().substring(s.type().indexOf(':') + 1).toUpperCase(java.util.Locale.ROOT) + " x " + getAmount()
                + (hasItemMeta() ? ", " + s.components() : "") + "}";
    }

    /**
     * Edits the {@link PersistentDataContainer} of this stack. The
     * {@link PersistentDataContainer} instance is only valid inside the
     * consumer.
     *
     * @param consumer the persistent data container consumer
     * @return {@code true} if the edit was successful, {@code false} otherwise. Failure to edit the persistent data
     * container may be caused by empty or invalid itemstacks.
     */
    public boolean editPersistentDataContainer(@NotNull Consumer<PersistentDataContainer> consumer) {
        return editMeta(meta -> consumer.accept(meta.getPersistentDataContainer()));
    }

    /**
     * Gets the effective name of this item stack shown to player in inventory.
     * It takes into account the display name (with italics) from the item meta,
     * the potion effect, translatable name, rarity etc.
     *
     * @return the effective name of this item stack
     */
    public @NotNull Component effectiveName() {
        return org.domi.furnace.compat.paper.AdventureBridge.component(org.domi.furnace.compat.paper.Compat.furnace().gameRegistries()
                .itemHoverName(isEmpty() ? org.domi.furnace.api.item.ItemStack.EMPTY : asFurnace()));
    }

    /**
     * Copies component values and component removals from the provided ItemStack.
     * <p>
     * Example:
     * <pre>{@code
     * Set<DataComponentType> types = Set.of(
     *     DataComponentTypes.CONSUMABLE,
     *     DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE,
     *     DataComponentTypes.RARITY
     * );
     *
     * ItemStack source = ItemStack.of(Material.ENCHANTED_GOLDEN_APPLE);
     * ItemStack target = ItemStack.of(Material.GOLDEN_CARROT);
     *
     * target.copyDataFrom(source, types::contains);
     * }</pre>
     *
     * @param source the item stack to copy from
     * @param filter predicate for which components to copy
     */
    @org.jetbrains.annotations.ApiStatus.Experimental
    public void copyDataFrom(final @NotNull ItemStack source, final @NotNull Predicate<io.papermc.paper.datacomponent.@NotNull DataComponentType> filter) {
        com.google.common.base.Preconditions.checkArgument(source != null, "source cannot be null");
        com.google.common.base.Preconditions.checkArgument(filter != null, "filter cannot be null");
        if (!isEmpty()) replaceData(org.domi.furnace.compat.paper.datacomponent.ComponentAccess.copyFrom(slot.get(), source.slot.get(), filter));
    }
}
