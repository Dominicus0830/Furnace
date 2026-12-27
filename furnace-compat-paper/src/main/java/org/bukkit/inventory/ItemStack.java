package org.bukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.material.MaterialData;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.ItemMetaBridge;
import org.domi.furnace.compat.paper.ItemSlot;
import org.domi.furnace.compat.paper.ItemTags;
import org.domi.furnace.compat.paper.LegacyMaterials;
import org.domi.furnace.compat.paper.MetaKind;
import org.jetbrains.annotations.NotNull;

/**
 * 아이템 스택. 직접 만든 것은 값을 스스로 들고 있고, 인벤토리에서 꺼낸 것은 그 칸을 비추는 "거울"이라
 * 바꾸면 칸에 곧바로 반영된다(Bukkit 과 같다). Paper 는 메타 객체를 들지만 여기서는 아이템 태그를 들고 있다가 물을 때 메타로 푼다 —
 * 읽고 되쓰지 않은 태그는 그대로 남는다.
 * Material 로 나타낼 수 없는 아이템(데이터 팩·플러그인 아이템)의 getType 은 Paper 처럼 AIR 다(값은 그대로 남는다).
 */
public class ItemStack implements Cloneable, ConfigurationSerializable, org.bukkit.Translatable,
        net.kyori.adventure.text.event.HoverEventSource<net.kyori.adventure.text.event.HoverEvent.ShowItem>, net.kyori.adventure.translation.Translatable {

    private ItemSlot slot;
    private MaterialData data = null;
    /** 옛(LEGACY_) 상수로 만든 스택이면 그 상수, 아니면 null. 이때 칸에는 데이터 값 0 의 지금 종류를 넣어 둔다(메타의 종류가 그것을 따른다). */
    private Material legacy;

    /** 호환 모듈 전용 — 칸에 붙은 스택. */
    public ItemStack(ItemSlot slot) { this.slot = Objects.requireNonNull(slot, "slot"); }

    /** 호환 모듈 전용 — 이 스택이 읽고 쓰는 칸. */
    public final ItemSlot furnaceSlot() { return slot; }

    /** 하위 클래스용(Paper 와 같은 protected 생성자) — 공기, 개수 0. */
    protected ItemStack() { this(CompatItems.plainSlot(Material.AIR, 0)); }

    public ItemStack(Material type) { this(type, 1); }

    /**
     * 그 종류·개수의 스택. 아이템이 아닌 종류와 0 이하 개수도 그대로 들고, 인벤토리에 넣을 때 빈 칸으로 본다.
     */
    public ItemStack(Material type, int amount) {
        this(CompatItems.plainSlot(LegacyMaterials.fromLegacy(type), amount));
        if (type.isLegacy()) legacy = type;
    }

    /** 내구도(손상 값)까지 정한 스택(옛 API). 0 이 아니면 {@link #setDurability} 한다. */
    @Deprecated
    public ItemStack(Material type, int amount, short damage) { this(type, amount, damage, null); }

    /**
     * 옛 데이터 값(byte)까지 받는 생성자. 데이터 값은 레거시 Material 에만 뜻이 있어(Paper: Material.getNewData) 지금 Material 이면
     * IllegalArgumentException("Cannot get new data of Modern Material") — Paper·Spigot 과 같다.
     */
    @Deprecated
    public ItemStack(Material type, int amount, short damage, Byte data) {
        this(checkType(type), amount);
        if (damage != 0) setDurability(damage);
        if (data != null) this.data = type.getNewData(data);
    }

    private static Material checkType(Material type) {
        if (type == null) throw new IllegalArgumentException("Material cannot be null");
        return type;
    }

    /**
     * Returns an empty item stack, consists of an air material and a stack size of 0.
     *
     * Any item stack with a material of air or a stack size of 0 is seen
     * as being empty by {@link ItemStack#isEmpty}.
     */
    @NotNull
    public static ItemStack empty() {
        return new ItemStack();
    }

    public ItemStack(ItemStack stack) {
        this(CompatItems.copySlot(checkCopy(stack)));
        legacy = stack.legacy;
        if (legacy != null) data = stack.getData();
    }

    private static ItemStack checkCopy(ItemStack stack) {
        Preconditions.checkArgument(stack != null, "Cannot copy null stack");
        return stack;
    }

    /** 호환 모듈 전용 — 지금 값(Furnace 쪽 불변 스택). */
    public org.domi.furnace.api.item.ItemStack asFurnace() { return slot.get(); }

    /**
     * 호환 모듈 전용 — 이 스택의 변경 번호: 값을 바꾸는 모든 메서드(setType·setAmount·setDurability·setItemMeta·마법 부여 추가·제거)가 올린다.
     * 같은 객체의 번호가 같으면 값이 같다. 칸을 비추는 스택은 추적하지 않아 -1(비교는 값으로).
     */
    public long changeStamp() { return slot.changeStamp(); }

    public Material getType() { return legacy != null ? legacy : CompatItems.material(slot.get().type()); }

    /**
     * 호환 모듈 전용 — 서버로 보낼 값. 옛 상수로 만든 스택이면 내구도를 데이터 값으로 보고 지금 종류를 고른다(LEGACY_WOOL 에 14 면 빨간 양털.
     * Paper CraftItemStack#asNMSCopy). 그 데이터 값의 아이템이 없으면 빈 스택이다.
     */
    public final org.domi.furnace.api.item.ItemStack furnaceServerValue() {
        var value = slot.get();
        if (legacy == null) return value;
        Material now = LegacyMaterials.fromLegacyItem(legacy, getDurability());
        return now == Material.AIR ? org.domi.furnace.api.item.ItemStack.EMPTY
                : new org.domi.furnace.api.item.ItemStack(now.getKey().toString(), value.amount(), value.tag());
    }

    /** 종류를 바꾼다. 메타는 새 종류가 아는 것만 남긴다(ItemFactory#asMetaFor). */
    public void setType(Material type) {
        Preconditions.checkArgument(type != null, "Material cannot be null");
        legacy = type.isLegacy() ? type : null;
        type = LegacyMaterials.fromLegacy(type);
        var cur = slot.get();
        var next = new org.domi.furnace.api.item.ItemStack(type.getKey().toString(), cur.amount());
        ItemMeta meta = cur.tag().present() && type != Material.AIR ? getItemMeta() : null;
        if (meta != null) {
            var with = ItemMetaBridge.putInto(Bukkit.getItemFactory().asMetaFor(meta, type), next);
            if (with != null) next = with;
        }
        put(next);
        this.data = legacy == null ? null : legacy.getNewData((byte) 0);
    }

    /** 값을 바꾸되 Bukkit 쪽 개수(0·음수 포함)는 지킨다. */
    private void put(org.domi.furnace.api.item.ItemStack next) {
        int amount = slot.amount();
        slot.set(next);
        if (amount <= 0) slot.setAmount(amount);
    }

    public int getAmount() { return slot.amount(); }

    public void setAmount(int amount) { slot.setAmount(amount); }

    public boolean isEmpty() {
        if (getAmount() <= 0) return true;
        String type = slot.get().type();
        return type.equals("minecraft:air") || type.equals("minecraft:cave_air") || type.equals("minecraft:void_air");
    }

    /** 이 종류가 한 칸에 쌓이는 최대 개수. */
    public int getMaxStackSize() {
        // 목록에 없는 아이템은 실제 한도를 몰라, 더 합쳐지지 않게 지금 개수를 한도로 본다
        if (legacy == null && !isEmpty() && CompatItems.unlisted(slot.get().type())) return getAmount();
        return getType().getMaxStackSize();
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
    public MaterialData getData() {
        Material mat = org.bukkit.Bukkit.getUnsafe().toLegacy(getType());
        if (data == null && mat != null && mat.getData() != null) {
            data = mat.getNewData((byte) this.getDurability());
        }
        return data;
    }

    /** Paper: 이 종류의 MaterialData 클래스(또는 MaterialData 자체)만 받는다. */
    @Deprecated(forRemoval = true, since = "1.13")
    public void setData(MaterialData data) {
        if (data == null) {
            this.data = null;
        } else {
            Material mat = org.bukkit.Bukkit.getUnsafe().toLegacy(getType());
            if ((data.getClass() == mat.getData()) || (data.getClass() == MaterialData.class)) {
                this.data = data;
            } else {
                throw new IllegalArgumentException("Provided data is not of type " + mat.getData().getName() + ", found " + data.getClass().getName());
            }
        }
    }

    @Deprecated
    public short getDurability() { return (short) ItemTags.damage(slot.get().tag()); }

    @Deprecated
    public void setDurability(short durability) {
        var cur = slot.get();
        if (cur.type().equals("minecraft:air")) return;
        // 메타를 넣는 것만으로 태그가 늘거나(물약·현수막) 종류가 바뀌는(생성 알: 옛 내구도가 엔티티 번호) 아이템은 Paper 처럼 메타로 넣는다
        if (durability > 0 && MetaKind.writesOnDamage(cur.type())) {
            ItemMeta meta = getItemMeta();
            ((org.bukkit.inventory.meta.Damageable) meta).setDamage(durability);
            setItemMeta(meta);
            return;
        }
        // 옛 플러그인이 "아무 데이터 값"으로 쓰는 음수도 그대로 돌려준다(서버로 갈 때 0 이 된다)
        put(cur.editTag(tag -> {
            if (durability == 0) tag.remove("Damage");
            else tag.putInt("Damage", durability);
        }));
    }

    /** 내용이 있는 메타가 붙었는가. */
    public boolean hasItemMeta() { return ItemTags.hasMeta(slot.get().tag()); }

    /** 메타의 사본(재료에 맞는 종류 — 머리면 SkullMeta 등). 바꾼 뒤 {@link #setItemMeta} 로 돌려놓아야 반영된다. 공기는 null. */
    public ItemMeta getItemMeta() { return ItemMetaBridge.of(slot.get()); }

    /**
     * 메타를 넣는다(Paper CraftItemStack#setItemMeta). null 이거나 비어 있으면 태그를 모두 없앤다. 이 아이템에 붙일 수 없는 종류의 메타
     * (예: 머리 메타를 돌에)면 아무것도 바꾸지 않고 false. Furnace 가 만든 메타가 아니면 IllegalArgumentException.
     */
    public boolean setItemMeta(ItemMeta meta) {
        var cur = slot.get();
        if (meta == null) {
            put(cur.withTag(org.domi.furnace.api.item.ItemTag.NONE));
            return true;
        }
        if (!Bukkit.getItemFactory().isApplicable(meta, getType())) return false;
        var next = ItemMetaBridge.putInto(meta, cur);
        if (next == null) return false;
        if (legacy == Material.LEGACY_MONSTER_EGG && Bukkit.getItemFactory().updateMaterial(meta.clone(), legacy) != legacy) legacy = null;
        put(next);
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

    /** 다 쓰는 데 걸리는 틱(바닐라 ItemStack.getUseDuration). 빈 스택·아이템이 아닌 종류는 0. */
    public int getMaxItemUseDuration() {
        var stack = CompatItems.toFurnace(this);
        return stack.isEmpty() ? 0 : org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().itemUseDuration(stack);
    }

    /** 이 스택의 희귀도(Paper UnsafeValues#getItemStackRarity). */
    public io.papermc.paper.inventory.ItemRarity getRarity() { return Bukkit.getUnsafe().getItemStackRarity(this); }

    /** 이 스택의 사본에 마법을 건다(Paper: ItemFactory#enchantWithLevels). */
    public ItemStack enchantWithLevels(int levels, boolean allowTreasure, java.util.Random random) {
        return Bukkit.getServer().getItemFactory().enchantWithLevels(this, levels, allowTreasure, random);
    }

    // ------------------------------------------------------------------ 마법 부여

    /** 태그가 붙어 있을 때만 푼 메타, 없으면 null. */
    private ItemMeta attachedMeta() { return slot.get().tag().present() ? getItemMeta() : null; }

    public Map<Enchantment, Integer> getEnchantments() {
        ItemMeta meta = attachedMeta();
        return meta == null ? ImmutableMap.of() : meta.getEnchants();
    }

    public boolean containsEnchantment(Enchantment ench) {
        ItemMeta meta = attachedMeta();
        return meta != null && meta.hasEnchant(ench);
    }

    public int getEnchantmentLevel(Enchantment ench) {
        ItemMeta meta = attachedMeta();
        return meta == null ? 0 : meta.getEnchantLevel(ench);
    }

    /** 이 아이템에 걸 수 있는 마법을 정해진 레벨 안에서 건다. */
    public void addEnchantment(Enchantment ench, int level) {
        Preconditions.checkArgument(ench != null, "Enchantment cannot be null");
        if (level < ench.getStartLevel() || level > ench.getMaxLevel()) {
            throw new IllegalArgumentException("Enchantment level is either too low or too high (given " + level + ", bounds are "
                    + ench.getStartLevel() + " to " + ench.getMaxLevel() + ")");
        }
        if (!ench.canEnchantItem(this)) throw new IllegalArgumentException("Specified enchantment cannot be applied to this itemstack");
        addUnsafeEnchantment(ench, level);
    }

    public void addEnchantments(Map<Enchantment, Integer> enchantments) {
        Preconditions.checkArgument(enchantments != null, "Enchantments cannot be null");
        for (var e : enchantments.entrySet()) addEnchantment(e.getKey(), e.getValue());
    }

    public void addUnsafeEnchantment(Enchantment ench, int level) {
        ItemMeta meta = getItemMeta();
        if (meta == null) return;
        meta.addEnchant(ench, level, true);
        setItemMeta(meta);
    }

    public void addUnsafeEnchantments(Map<Enchantment, Integer> enchantments) {
        for (var e : enchantments.entrySet()) addUnsafeEnchantment(e.getKey(), e.getValue());
    }

    /** 지운 마법 부여의 이전 레벨(없었으면 0). */
    public int removeEnchantment(Enchantment ench) {
        int level = getEnchantmentLevel(ench);
        if (level == 0) return 0;
        ItemMeta meta = getItemMeta();
        meta.removeEnchant(ench);
        setItemMeta(meta);
        return level;
    }

    // ------------------------------------------------------------------ 직렬화

    /** Paper: 이 아이템을 NBT(gzip, DataVersion 포함) 바이트로. 빈 아이템이면 IllegalArgumentException. */
    public byte[] serializeAsBytes() { return org.bukkit.Bukkit.getUnsafe().serializeItem(this); }

    /** Paper: {@link #serializeAsBytes} 의 반대. */
    public static ItemStack deserializeBytes(byte[] bytes) { return org.bukkit.Bukkit.getUnsafe().deserializeItem(bytes); }

    /**
     * 설정·객체 스트림용 맵: v(데이터 버전), type(Material 이름), amount(1 이 아닐 때만), meta(내용이 있을 때만).
     * ConfigurationSerialization 이 {@code ==: org.bukkit.inventory.ItemStack} 와 함께 저장한다.
     */
    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("v", Bukkit.getUnsafe().getDataVersion());
        result.put("type", getType().name());
        if (getAmount() != 1) result.put("amount", getAmount());
        ItemMeta meta = getItemMeta();
        if (meta != null && !Bukkit.getItemFactory().equals(meta, null)) result.put("meta", meta);
        return result;
    }

    /**
     * {@link #serialize} 의 맵에서 되읽는다(ConfigurationSerialization 이 부른다). v 가 없으면 1.13 이전의 옛 이름·내구도이고,
     * 옛 {@code damage}·{@code enchantments} 키도 받는다. 옛 판의 메타는 저장된 판에서 지금 판으로 고쳐 읽는다.
     */
    public static ItemStack deserialize(Map<String, Object> args) {
        int version = args.containsKey("v") ? ((Number) args.get("v")).intValue() : -1;
        short damage = args.containsKey("damage") ? ((Number) args.get("damage")).shortValue() : 0;
        Material type;
        if (version < 0) {
            type = Material.getMaterial(Material.LEGACY_PREFIX + (String) args.get("type"));
            byte dataValue = type != null && type.getMaxDurability() == 0 ? (byte) damage : 0;   // 내구도 칸에 적힌 데이터 값
            type = Bukkit.getUnsafe().fromLegacy(new MaterialData(type, dataValue), true);
            if (dataValue != 0) damage = 0;
        } else {
            type = Bukkit.getUnsafe().getMaterial((String) args.get("type"), version);
        }
        int amount = args.containsKey("amount") ? ((Number) args.get("amount")).intValue() : 1;

        ItemStack result = new ItemStack(type, amount, damage);
        if (args.containsKey("enchantments")) {   // 옛 형식
            if (args.get("enchantments") instanceof Map<?, ?> raw) {
                for (var entry : raw.entrySet()) {
                    Enchantment ench = Enchantment.getByName(entry.getKey().toString());
                    if (ench != null && entry.getValue() instanceof Integer level) result.addUnsafeEnchantment(ench, level);
                }
            }
        } else if (args.get("meta") instanceof ItemMeta meta) {
            meta.setVersion(version);
            result.setItemMeta(meta);
        }
        if (version < 0 && args.containsKey("damage")) result.setDurability(damage);
        return result.ensureServerConversions();
    }

    // ------------------------------------------------------------------ 같음

    /** 종류와 메타가 같은가(개수는 보지 않는다). */
    public boolean isSimilar(ItemStack stack) {
        if (stack == null) return false;
        if (stack == this) return true;
        var a = slot.get();
        var b = stack.slot.get();
        if (legacy != null || stack.legacy != null) {
            // 옛 상수 쪽은 데이터 값까지 본 지금 종류로 견준다. 상대가 옛 상수면 늘 다르다(Paper)
            Material mine = legacy != null ? LegacyMaterials.fromLegacy(getData(), true) : getType();
            return mine == stack.getType() && getDurability() == stack.getDurability() && hasItemMeta() == stack.hasItemMeta()
                    && (!hasItemMeta() || Bukkit.getItemFactory().equals(getItemMeta(), stack.getItemMeta()));
        }
        if (!a.type().equals(b.type()) || getDurability() != stack.getDurability()) return false;
        // 태그가 달라도(모르는 마법, 빈 목록) 메타로 읽어 같으면 같은 아이템이다
        return a.tag().equals(b.tag()) || hasItemMeta() == stack.hasItemMeta() && (!hasItemMeta() || Bukkit.getItemFactory().equals(getItemMeta(), stack.getItemMeta()));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ItemStack stack)) return false;
        return getAmount() == stack.getAmount() && isSimilar(stack);
    }

    @Override
    public int hashCode() {
        int hash = 31 + (legacy != null ? legacy.name() : slot.get().type()).hashCode();
        hash = hash * 31 + getAmount();
        hash = hash * 31 + (getDurability() & 0xffff);
        return hash * 31 + (hasItemMeta() ? getItemMeta().hashCode() : 0);
    }

    /** 하위 클래스가 고친 스택도 그 클래스로 복사한다. */
    @Override
    public ItemStack clone() {
        try {
            ItemStack copy = (ItemStack) super.clone();
            copy.slot = CompatItems.copySlot(this);
            if (data != null) copy.data = data.clone();
            return copy;
        } catch (CloneNotSupportedException impossible) {
            throw new Error(impossible);
        }
    }

    @Override
    public String toString() {
        String type = slot.get().type();
        StringBuilder out = new StringBuilder("ItemStack{").append(legacy != null ? legacy.name() : type.substring(type.indexOf(':') + 1).toUpperCase(java.util.Locale.ROOT))
                .append(" x ").append(getAmount());
        if (hasItemMeta()) out.append(", ").append(getItemMeta());
        return out.append('}').toString();
    }
}
