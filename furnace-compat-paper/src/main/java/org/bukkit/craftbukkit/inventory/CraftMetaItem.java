// Paper 1.20.1 의 기본 ItemMeta — 아이템 태그의 칸을 필드로 풀어 들고, 스택에 넣을 때 다시 태그로 쓴다.
// 아는 이름이 아닌 최상위 태그는 unhandledTags 에 그대로 들고 있다가 되쓴다(플러그인이 읽고 다시 써도 사라지지 않는다).
package org.bukkit.craftbukkit.inventory;

import com.destroystokyo.paper.Namespaced;
import com.destroystokyo.paper.NamespacedTag;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.craftbukkit.CraftEquipmentSlot;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.craftbukkit.util.CraftNBTTagConfigSerializer;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BlockDataMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.persistence.PersistentDataContainer;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemTag;
import org.domi.furnace.compat.paper.CompatBlockData;
import org.domi.furnace.compat.paper.ItemTags;
import org.domi.furnace.compat.paper.MetaKind;
import org.spigotmc.ValidateUtils;

@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaItem implements ItemMeta, Damageable, Repairable, BlockDataMeta {

    static final ItemMetaKey NAME = new ItemMetaKey("Name", "display-name");
    static final ItemMetaKey LOCNAME = new ItemMetaKey("LocName", "loc-name");
    static final ItemMetaKey DISPLAY = new ItemMetaKey("display");
    static final ItemMetaKey LORE = new ItemMetaKey("Lore", "lore");
    static final ItemMetaKey CUSTOM_MODEL_DATA = new ItemMetaKey("CustomModelData", "custom-model-data");
    static final ItemMetaKey ENCHANTMENTS = new ItemMetaKey("Enchantments", "enchants");
    static final ItemMetaKey ENCHANTMENTS_ID = new ItemMetaKey("id");
    static final ItemMetaKey ENCHANTMENTS_LVL = new ItemMetaKey("lvl");
    static final ItemMetaKey REPAIR = new ItemMetaKey("RepairCost", "repair-cost");
    static final ItemMetaKey ATTRIBUTES = new ItemMetaKey("AttributeModifiers", "attribute-modifiers");
    static final ItemMetaKey ATTRIBUTES_IDENTIFIER = new ItemMetaKey("AttributeName");
    static final ItemMetaKey ATTRIBUTES_NAME = new ItemMetaKey("Name");
    static final ItemMetaKey ATTRIBUTES_VALUE = new ItemMetaKey("Amount");
    static final ItemMetaKey ATTRIBUTES_TYPE = new ItemMetaKey("Operation");
    static final ItemMetaKey ATTRIBUTES_UUID_HIGH = new ItemMetaKey("UUIDMost");
    static final ItemMetaKey ATTRIBUTES_UUID_LOW = new ItemMetaKey("UUIDLeast");
    static final ItemMetaKey ATTRIBUTES_SLOT = new ItemMetaKey("Slot");
    static final ItemMetaKey HIDEFLAGS = new ItemMetaKey("HideFlags", "ItemFlags");
    static final ItemMetaKey UNBREAKABLE = new ItemMetaKey("Unbreakable");
    static final ItemMetaKey DAMAGE = new ItemMetaKey("Damage");
    static final ItemMetaKey BLOCK_DATA = new ItemMetaKey("BlockStateTag");
    static final ItemMetaKey BUKKIT_CUSTOM_TAG = new ItemMetaKey("PublicBukkitValues");
    static final ItemMetaKey CAN_DESTROY = new ItemMetaKey("CanDestroy");
    static final ItemMetaKey CAN_PLACE_ON = new ItemMetaKey("CanPlaceOn");

    private static final CraftPersistentDataTypeRegistry DATA_TYPE_REGISTRY = new CraftPersistentDataTypeRegistry();

    /** 이름·번역용 이름·설명은 글 JSON 그대로 든다. */
    private String displayName;
    private String locName;
    private List<String> lore;
    private Integer customModelData;
    private CompoundTag blockData;
    private EnchantmentMap enchantments;
    private Multimap<Attribute, AttributeModifier> attributeModifiers;
    private int repairCost;
    private int hideFlag;
    private boolean unbreakable;
    private int damage;
    private Set<Namespaced> placeableKeys = new HashSet<>();
    private Set<Namespaced> destroyableKeys = new HashSet<>();
    private CompoundTag internalTag;
    Map<String, Tag> unhandledTags = new TreeMap<>();
    private CraftPersistentDataContainer persistentDataContainer = new CraftPersistentDataContainer(DATA_TYPE_REGISTRY);
    /** 글을 저장한 판(옛 판 글이면 읽는 규칙이 다르다). 대개 지금 판이다. */
    private int version = CraftMagicNumbers.INSTANCE.getDataVersion();

    // ------------------------------------------------------------------ 만들기

    /** 다른 메타에서 이 종류로 옮긴다(이 종류가 아는 칸만 간다). null 이면 빈 메타. */
    CraftMetaItem(CraftMetaItem meta) {
        if (meta == null) return;
        displayName = meta.displayName;
        locName = meta.locName;
        if (meta.lore != null) lore = new ArrayList<>(meta.lore);
        customModelData = meta.customModelData;
        blockData = meta.blockData;
        if (meta.enchantments != null) enchantments = new EnchantmentMap(meta.enchantments);
        if (meta.hasAttributeModifiers()) attributeModifiers = LinkedHashMultimap.create(meta.attributeModifiers);
        repairCost = meta.repairCost;
        hideFlag = meta.hideFlag;
        unbreakable = meta.unbreakable;
        damage = meta.damage;
        if (meta.hasPlaceableKeys()) placeableKeys = new HashSet<>(meta.placeableKeys);
        if (meta.hasDestroyableKeys()) destroyableKeys = new HashSet<>(meta.destroyableKeys);
        meta.unhandledTags.forEach((key, tag) -> unhandledTags.put(key, tag.copy()));
        if (!meta.persistentDataContainer.isEmpty()) persistentDataContainer.putAll(meta.persistentDataContainer.toTagCompound());
        internalTag = meta.internalTag;
        if (internalTag != null) deserializeInternal(internalTag, meta);
        version = meta.version;
    }

    /** 아이템 태그에서 읽는다. 받은 태그는 고치지 않고, 들고 있을 조각은 사본으로 둔다. */
    CraftMetaItem(CompoundTag tag) {
        if (tag.contains(DISPLAY.NBT)) {
            CompoundTag display = tag.getCompound(DISPLAY.NBT);
            var limits = io.papermc.paper.configuration.GlobalConfiguration.get().itemValidation;
            if (display.contains(NAME.NBT)) displayName = ValidateUtils.limit(display.getString(NAME.NBT), limits.displayName);
            if (display.contains(LOCNAME.NBT)) locName = ValidateUtils.limit(display.getString(LOCNAME.NBT), 8192);
            if (display.contains(LORE.NBT)) {
                ListTag list = display.getList(LORE.NBT, Tag.TAG_STRING);
                lore = new ArrayList<>(list.size());
                for (int i = 0; i < list.size(); i++) lore.add(ValidateUtils.limit(list.getString(i), limits.loreLine));
            }
        }
        if (tag.contains(CUSTOM_MODEL_DATA.NBT, Tag.TAG_INT)) customModelData = tag.getInt(CUSTOM_MODEL_DATA.NBT);
        if (tag.contains(BLOCK_DATA.NBT, Tag.TAG_COMPOUND)) blockData = tag.getCompound(BLOCK_DATA.NBT).copy();
        enchantments = buildEnchantments(tag, ENCHANTMENTS);
        attributeModifiers = buildModifiers(tag, ATTRIBUTES);
        if (tag.contains(REPAIR.NBT)) repairCost = tag.getInt(REPAIR.NBT);
        if (tag.contains(HIDEFLAGS.NBT)) hideFlag = tag.getInt(HIDEFLAGS.NBT);
        if (tag.contains(UNBREAKABLE.NBT)) unbreakable = tag.getBoolean(UNBREAKABLE.NBT);
        if (tag.contains(DAMAGE.NBT)) damage = tag.getInt(DAMAGE.NBT);
        if (tag.contains(BUKKIT_CUSTOM_TAG.NBT)) persistentDataContainer.putAll(tag.getCompound(BUKKIT_CUSTOM_TAG.NBT));
        if (tag.contains(CAN_DESTROY.NBT)) readKeys(tag.getList(CAN_DESTROY.NBT, Tag.TAG_STRING), destroyableKeys);
        if (tag.contains(CAN_PLACE_ON.NBT)) readKeys(tag.getList(CAN_PLACE_ON.NBT, Tag.TAG_STRING), placeableKeys);
        Set<String> handled = getHandledTags();
        for (String key : tag.getAllKeys()) {
            if (!handled.contains(key)) unhandledTags.put(key, tag.get(key).copy());
        }
    }

    private void readKeys(ListTag from, Set<Namespaced> to) {
        for (int i = 0; i < from.size(); i++) {
            Namespaced key = deserializeNamespaced(from.getString(i));
            if (key != null) to.add(key);
        }
    }

    static EnchantmentMap buildEnchantments(CompoundTag tag, ItemMetaKey key) {
        if (!tag.contains(key.NBT)) return null;
        ListTag list = tag.getList(key.NBT, Tag.TAG_COMPOUND);
        EnchantmentMap out = new EnchantmentMap();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Enchantment enchant = Enchantment.getByKey(CraftNamespacedKey.fromStringOrNull(entry.getString(ENCHANTMENTS_ID.NBT)));
            if (enchant != null) out.put(enchant, 0xffff & entry.getShort(ENCHANTMENTS_LVL.NBT));
        }
        return out;
    }

    static Multimap<Attribute, AttributeModifier> buildModifiers(CompoundTag tag, ItemMetaKey key) {
        Multimap<Attribute, AttributeModifier> out = LinkedHashMultimap.create();
        if (!tag.contains(key.NBT, Tag.TAG_LIST)) return out;
        ListTag list = tag.getList(key.NBT, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            // 바닐라 AttributeModifier.load: UUID 나 연산 번호를 못 읽으면 그 항목은 없는 것이다
            int operation = entry.getInt(ATTRIBUTES_TYPE.NBT);
            if (entry.isEmpty() || !entry.hasUUID("UUID") || operation < 0 || operation >= AttributeModifier.Operation.values().length) continue;
            Attribute attribute = attribute(entry.getString(ATTRIBUTES_IDENTIFIER.NBT));
            if (attribute == null) continue;
            UUID id = entry.getUUID("UUID");
            String name = entry.getString(ATTRIBUTES_NAME.NBT);
            double amount = entry.getDouble(ATTRIBUTES_VALUE.NBT);
            AttributeModifier.Operation op = AttributeModifier.Operation.values()[operation];
            EquipmentSlot slot = entry.contains(ATTRIBUTES_SLOT.NBT, Tag.TAG_STRING) ? slot(entry.getString(ATTRIBUTES_SLOT.NBT)) : null;
            out.put(attribute, slot == null ? new AttributeModifier(id, name, amount, op) : new AttributeModifier(id, name, amount, op, slot));
        }
        return out;
    }

    /** 태그의 속성 이름(1.16 이전 이름도) → Bukkit 속성. 모르면 null. */
    private static Attribute attribute(String nms) {
        String name = org.bukkit.craftbukkit.attribute.CraftAttributeMap.convertIfNeeded(nms);
        if (name == null || name.isEmpty()) return null;
        try {
            return org.bukkit.craftbukkit.attribute.CraftAttributeMap.fromMinecraft(name);
        } catch (RuntimeException badName) {
            return null;
        }
    }

    private static EquipmentSlot slot(String name) {
        if (name.isEmpty()) return null;
        try {
            return CraftEquipmentSlot.getSlot(net.minecraft.world.entity.EquipmentSlot.byName(name.toLowerCase(Locale.ROOT)));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    /** 설정 파일에서 되읽는다({@link #serialize()} 의 맵). */
    CraftMetaItem(Map<String, Object> map) {
        displayName = CraftChatMessage.fromJSONOrStringOrNullToJSON(SerializableMeta.getString(map, NAME.BUKKIT, true));
        locName = CraftChatMessage.fromJSONOrStringOrNullToJSON(SerializableMeta.getString(map, LOCNAME.BUKKIT, true));
        Iterable<?> lines = SerializableMeta.getObject(Iterable.class, map, LORE.BUKKIT, true);
        if (lines != null) safelyAdd(lines, lore = new ArrayList<>(), true);
        Integer model = SerializableMeta.getObject(Integer.class, map, CUSTOM_MODEL_DATA.BUKKIT, true);
        if (model != null) setCustomModelData(model);
        Map<?, ?> block = SerializableMeta.getObject(Map.class, map, BLOCK_DATA.BUKKIT, true);
        if (block != null) blockData = (CompoundTag) CraftNBTTagConfigSerializer.deserialize(block);
        enchantments = buildEnchantments(map, ENCHANTMENTS);
        attributeModifiers = buildModifiers(map, ATTRIBUTES);
        Integer cost = SerializableMeta.getObject(Integer.class, map, REPAIR.BUKKIT, true);
        if (cost != null) setRepairCost(cost);
        Iterable<?> flags = SerializableMeta.getObject(Iterable.class, map, HIDEFLAGS.BUKKIT, true);
        if (flags != null) {
            for (Object flag : flags) {
                try {
                    addItemFlags(ItemFlag.valueOf((String) flag));
                } catch (IllegalArgumentException unknown) {
                    // 모르는 이름은 넘어간다
                }
            }
        }
        Boolean unbreaking = SerializableMeta.getObject(Boolean.class, map, UNBREAKABLE.BUKKIT, true);
        if (unbreaking != null) setUnbreakable(unbreaking);
        Integer wear = SerializableMeta.getObject(Integer.class, map, DAMAGE.BUKKIT, true);
        if (wear != null) setDamage(wear);
        readKeys(SerializableMeta.getObject(Iterable.class, map, CAN_PLACE_ON.BUKKIT, true), placeableKeys);
        readKeys(SerializableMeta.getObject(Iterable.class, map, CAN_DESTROY.BUKKIT, true), destroyableKeys);

        String internal = SerializableMeta.getString(map, "internal", true);
        if (internal != null) {
            try {
                internalTag = NbtIo.readCompressed(new ByteArrayInputStream(Base64.getDecoder().decode(internal)));
                deserializeInternal(internalTag, map);
                Set<String> handled = getHandledTags();
                for (String key : internalTag.getAllKeys()) {
                    if (!handled.contains(key)) unhandledTags.put(key, internalTag.get(key));
                }
            } catch (IOException e) {
                Logger.getLogger(CraftMetaItem.class.getName()).log(Level.SEVERE, null, e);
            }
        }
        Map<?, ?> values = SerializableMeta.getObject(Map.class, map, BUKKIT_CUSTOM_TAG.BUKKIT, true);
        if (values != null) persistentDataContainer.putAll((CompoundTag) CraftNBTTagConfigSerializer.deserialize(values));
    }

    private void readKeys(Iterable<?> from, Set<Namespaced> to) {
        if (from == null) return;
        for (Object raw : from) {
            Namespaced key = deserializeNamespaced((String) raw);
            if (key != null) to.add(key);
        }
    }

    /** 설정 파일의 "internal" 묶음에서 종류별 값을 읽는다. context 는 되읽던 맵이나 옮겨 온 메타다. */
    void deserializeInternal(CompoundTag tag, Object context) {
        if (tag.contains(ATTRIBUTES.NBT, Tag.TAG_LIST)) attributeModifiers = buildModifiers(tag, ATTRIBUTES);
    }

    static EnchantmentMap buildEnchantments(Map<String, Object> map, ItemMetaKey key) {
        Map<?, ?> from = SerializableMeta.getObject(Map.class, map, key.BUKKIT, true);
        if (from == null) return null;
        EnchantmentMap out = new EnchantmentMap();
        for (Map.Entry<?, ?> entry : from.entrySet()) {
            String name = entry.getKey().toString();
            Enchantment enchant = Enchantment.getByName(name.equals("SWEEPING") ? "SWEEPING_EDGE" : name);
            if (enchant != null && entry.getValue() instanceof Integer level) out.put(enchant, level);
        }
        return out;
    }

    static Multimap<Attribute, AttributeModifier> buildModifiers(Map<String, Object> map, ItemMetaKey key) {
        Map<?, ?> from = SerializableMeta.getObject(Map.class, map, key.BUKKIT, true);
        Multimap<Attribute, AttributeModifier> out = LinkedHashMultimap.create();
        if (from == null) return out;
        for (Object raw : from.keySet()) {
            if (!(raw instanceof String name) || name.isEmpty()) continue;
            List<?> modifiers = SerializableMeta.getObject(List.class, from, name, true);
            if (modifiers == null || modifiers.isEmpty()) return out;   // Paper: 빈 목록을 만나면 거기서 멈춘다
            Attribute attribute;
            try {
                attribute = Attribute.valueOf(name.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException unknown) {
                continue;
            }
            for (Object o : modifiers) if (o instanceof AttributeModifier modifier) out.put(attribute, modifier);
        }
        return out;
    }

    // ------------------------------------------------------------------ Furnace 스택과 오가기(호환 모듈 전용 — ItemMetaBridge)

    /** 스택의 메타(종류에 맞는 하위 형). 공기는 null. */
    static CraftMetaItem of(ItemStack stack) {
        if (stack.type().equals("minecraft:air")) return null;
        MetaKind kind = MetaKind.of(stack.type());
        // Paper: 태그가 없으면 빈 메타에서 시작한다(물약의 기본 종류 등은 태그가 있을 때와 같다)
        return stack.tag().present() ? read(kind, stack.type(), ItemTags.read(stack.tag())) : convert(kind, stack.type(), null);
    }

    /**
     * ItemStack#setItemMeta 의 몸통(Paper CraftItemStack#setItemMeta). 빈 메타면 태그를 뺀 스택, 이 아이템에 붙일 수 없는 종류면 null,
     * 이 계층이 만든 메타가 아니면 IllegalArgumentException. meta 는 null 이 아니다.
     */
    static ItemStack putInto(ItemMeta meta, ItemStack cur) {
        if (!(meta instanceof CraftMetaItem from)) {
            throw new IllegalArgumentException("Meta of " + meta.getClass() + " not created by " + CraftItemFactory.class.getName());
        }
        if (from.isEmpty()) return cur.withTag(ItemTag.NONE);
        Material type = Material.matchMaterial(cur.type());
        if (type != null && !from.applicableTo(type)) return null;
        CraftMetaItem to = convert(MetaKind.of(cur.type()), cur.type(), from);
        if (to == null) return cur;
        String updated = cur.type();
        if (type != null) {
            Material next = to.updateMaterial(type);
            if (next != type) updated = next.getKey().toString();
        }
        CompoundTag tag = new CompoundTag();
        to.applyToItem(tag);
        ItemStack out = new ItemStack(updated, cur.amount(), ItemTags.write(tag));
        return to.version > 0 && to.version < CraftMagicNumbers.INSTANCE.getDataVersion() ? upgraded(out, to.version) : out;
    }

    /** 옛 판에서 저장한 메타를 넣은 스택을 지금 판으로 고친다(Paper ItemStack#convertStack). */
    private static ItemStack upgraded(ItemStack stack, int version) {
        var saved = new org.domi.furnace.api.nbt.NbtCompound();
        saved.putString("id", stack.type());
        saved.putByte("Count", (byte) stack.amount());
        if (stack.tag().present()) saved.putCompound("tag", stack.tag().nbt());
        saved = org.domi.furnace.api.Furnace.server().dataFixer().fixItemStack(saved, version);
        return new ItemStack(saved.getString("id"), stack.amount(),
                saved.contains("tag") ? ItemTags.write(CompoundTag.fromFurnace(saved.getCompound("tag"))) : ItemTag.NONE);
    }

    /** 태그에서 종류별 메타를 만든다. enum switch 는 {@code CraftMetaItem$1} 을 만들어 Paper 의 같은 이름 클래스와 겹치므로 if 로 고른다. */
    static CraftMetaItem read(MetaKind kind, String type, CompoundTag tag) {
        if (kind == MetaKind.UNSPECIFIC) return new CraftMetaItem(tag);
        if (kind == MetaKind.SKULL) return new CraftMetaSkull(tag);
        if (kind == MetaKind.MAP) return new CraftMetaMap(tag);
        if (kind == MetaKind.BANNER) return new CraftMetaBanner(tag);
        if (kind == MetaKind.ARMOR) return new CraftMetaArmor(tag);
        if (kind == MetaKind.LEATHER_ARMOR) return new CraftMetaLeatherArmor(tag);
        if (kind == MetaKind.COLORABLE_ARMOR) return new CraftMetaColorableArmor(tag);
        if (kind == MetaKind.POTION) return new CraftMetaPotion(tag);
        if (kind == MetaKind.FIREWORK) return new CraftMetaFirework(tag);
        if (kind == MetaKind.FIREWORK_EFFECT) return new CraftMetaCharge(tag);
        if (kind == MetaKind.WRITABLE_BOOK) return new CraftMetaBook(tag);
        if (kind == MetaKind.WRITTEN_BOOK) return new CraftMetaBookSigned(tag);
        if (kind == MetaKind.KNOWLEDGE_BOOK) return new CraftMetaKnowledgeBook(tag);
        if (kind == MetaKind.ENCHANTED) return new CraftMetaEnchantedBook(tag);
        if (kind == MetaKind.BUNDLE) return new CraftMetaBundle(tag);
        if (kind == MetaKind.COMPASS) return new CraftMetaCompass(tag);
        if (kind == MetaKind.CROSSBOW) return new CraftMetaCrossbow(tag);
        if (kind == MetaKind.SUSPICIOUS_STEW) return new CraftMetaSuspiciousStew(tag);
        if (kind == MetaKind.SPAWN_EGG) return new CraftMetaSpawnEgg(tag);
        if (kind == MetaKind.TROPICAL_FISH_BUCKET) return new CraftMetaTropicalFishBucket(tag);
        if (kind == MetaKind.AXOLOTL_BUCKET) return new CraftMetaAxolotlBucket(tag);
        if (kind == MetaKind.ARMOR_STAND) return new CraftMetaArmorStand(tag);
        if (kind == MetaKind.ENTITY_TAG) return new CraftMetaEntityTag(tag);
        if (kind == MetaKind.MUSIC_INSTRUMENT) return new CraftMetaMusicInstrument(tag);
        return new CraftMetaBlockState(tag, Material.matchMaterial(type));
    }

    /** 다른 메타(null 이면 빈 것)를 이 종류로(Paper CraftItemFactory#getItemMeta(Material, CraftMetaItem)): 이미 그 종류면 같은 객체, 아니면 새로. */
    static CraftMetaItem convert(MetaKind kind, String type, CraftMetaItem meta) {
        if (kind == MetaKind.UNSPECIFIC) return new CraftMetaItem(meta);
        if (kind == MetaKind.SKULL) return meta instanceof CraftMetaSkull ? meta : new CraftMetaSkull(meta);
        if (kind == MetaKind.MAP) return meta instanceof CraftMetaMap ? meta : new CraftMetaMap(meta);
        if (kind == MetaKind.BANNER) return meta instanceof CraftMetaBanner ? meta : new CraftMetaBanner(meta);
        if (kind == MetaKind.ARMOR) return meta != null && meta.getClass() == CraftMetaArmor.class ? meta : new CraftMetaArmor(meta);
        if (kind == MetaKind.LEATHER_ARMOR) return meta instanceof CraftMetaLeatherArmor ? meta : new CraftMetaLeatherArmor(meta);
        if (kind == MetaKind.COLORABLE_ARMOR) return meta instanceof CraftMetaColorableArmor ? meta : new CraftMetaColorableArmor(meta);
        if (kind == MetaKind.POTION) return meta instanceof CraftMetaPotion ? meta : new CraftMetaPotion(meta);
        if (kind == MetaKind.FIREWORK) return meta instanceof CraftMetaFirework ? meta : new CraftMetaFirework(meta);
        if (kind == MetaKind.FIREWORK_EFFECT) return meta instanceof CraftMetaCharge ? meta : new CraftMetaCharge(meta);
        if (kind == MetaKind.WRITABLE_BOOK) return meta != null && meta.getClass() == CraftMetaBook.class ? meta : new CraftMetaBook(meta);
        if (kind == MetaKind.WRITTEN_BOOK) return meta instanceof CraftMetaBookSigned ? meta : new CraftMetaBookSigned(meta);
        if (kind == MetaKind.KNOWLEDGE_BOOK) return meta instanceof CraftMetaKnowledgeBook ? meta : new CraftMetaKnowledgeBook(meta);
        if (kind == MetaKind.ENCHANTED) return meta instanceof CraftMetaEnchantedBook ? meta : new CraftMetaEnchantedBook(meta);
        if (kind == MetaKind.BUNDLE) return meta instanceof CraftMetaBundle ? meta : new CraftMetaBundle(meta);
        if (kind == MetaKind.COMPASS) return meta instanceof CraftMetaCompass ? meta : new CraftMetaCompass(meta);
        if (kind == MetaKind.CROSSBOW) return meta instanceof CraftMetaCrossbow ? meta : new CraftMetaCrossbow(meta);
        if (kind == MetaKind.SUSPICIOUS_STEW) return meta instanceof CraftMetaSuspiciousStew ? meta : new CraftMetaSuspiciousStew(meta);
        if (kind == MetaKind.SPAWN_EGG) return meta instanceof CraftMetaSpawnEgg ? meta : new CraftMetaSpawnEgg(meta);
        if (kind == MetaKind.TROPICAL_FISH_BUCKET) return meta instanceof CraftMetaTropicalFishBucket ? meta : new CraftMetaTropicalFishBucket(meta);
        if (kind == MetaKind.AXOLOTL_BUCKET) return meta instanceof CraftMetaAxolotlBucket ? meta : new CraftMetaAxolotlBucket(meta);
        if (kind == MetaKind.ARMOR_STAND) return meta instanceof CraftMetaArmorStand ? meta : new CraftMetaArmorStand(meta);
        if (kind == MetaKind.ENTITY_TAG) return meta instanceof CraftMetaEntityTag ? meta : new CraftMetaEntityTag(meta);
        if (kind == MetaKind.MUSIC_INSTRUMENT) return meta instanceof CraftMetaMusicInstrument ? meta : new CraftMetaMusicInstrument(meta);
        return new CraftMetaBlockState(meta, Material.matchMaterial(type));
    }

    // ------------------------------------------------------------------ 태그로 쓰기

    void applyToItem(CompoundTag itemTag) {
        if (hasDisplayName()) setDisplayTag(itemTag, NAME.NBT, StringTag.valueOf(displayName));
        if (hasLocalizedName()) setDisplayTag(itemTag, LOCNAME.NBT, StringTag.valueOf(locName));
        if (lore != null) setDisplayTag(itemTag, LORE.NBT, createStringList(lore));
        if (hasCustomModelData()) itemTag.putInt(CUSTOM_MODEL_DATA.NBT, customModelData);
        if (hasBlockData()) itemTag.put(BLOCK_DATA.NBT, blockData);
        if (hideFlag != 0) itemTag.putInt(HIDEFLAGS.NBT, hideFlag);
        applyEnchantments(enchantments, itemTag, ENCHANTMENTS);
        applyModifiers(attributeModifiers, itemTag, ATTRIBUTES);
        if (hasRepairCost()) itemTag.putInt(REPAIR.NBT, repairCost);
        if (isUnbreakable()) itemTag.putBoolean(UNBREAKABLE.NBT, unbreakable);
        if (hasDamage()) itemTag.putInt(DAMAGE.NBT, damage);
        if (hasPlaceableKeys()) itemTag.put(CAN_PLACE_ON.NBT, createNonComponentStringList(names(placeableKeys)));
        if (hasDestroyableKeys()) itemTag.put(CAN_DESTROY.NBT, createNonComponentStringList(names(destroyableKeys)));
        for (Map.Entry<String, Tag> e : unhandledTags.entrySet()) itemTag.put(e.getKey(), e.getValue());
        if (!persistentDataContainer.isEmpty()) itemTag.put(BUKKIT_CUSTOM_TAG.NBT, persistentDataContainer.toTagCompound());
    }

    private static List<String> names(Set<Namespaced> keys) {
        List<String> out = new ArrayList<>(keys.size());
        for (Namespaced key : keys) out.add(key.toString());
        return out;
    }

    /** 글자 그대로의 목록. null·빈 목록은 null. */
    static ListTag createNonComponentStringList(List<String> list) {
        if (list == null || list.isEmpty()) return null;
        ListTag out = new ListTag();
        for (String s : list) out.add(StringTag.valueOf(s));
        return out;
    }

    ListTag createStringList(List<String> list) {
        if (list == null) return null;
        ListTag out = new ListTag();
        // 1.13 이전 판의 설명은 JSON 이 아니라 옛 글이었다
        boolean plain = version > 0 && version < 1803;
        for (String s : list) out.add(StringTag.valueOf(plain ? CraftChatMessage.fromJSONComponent(s) : s));
        return out;
    }

    static void applyEnchantments(Map<Enchantment, Integer> enchantments, CompoundTag tag, ItemMetaKey key) {
        if (enchantments == null) return;
        ListTag list = new ListTag();
        for (Map.Entry<Enchantment, Integer> entry : enchantments.entrySet()) {
            CompoundTag sub = new CompoundTag();
            sub.putString(ENCHANTMENTS_ID.NBT, entry.getKey().getKey().toString());
            sub.putShort(ENCHANTMENTS_LVL.NBT, entry.getValue().shortValue());
            list.add(sub);
        }
        tag.put(key.NBT, list);
    }

    static void applyModifiers(Multimap<Attribute, AttributeModifier> modifiers, CompoundTag tag, ItemMetaKey key) {
        if (modifiers == null || modifiers.isEmpty()) return;
        ListTag list = new ListTag();
        for (Map.Entry<Attribute, AttributeModifier> entry : modifiers.entries()) {
            AttributeModifier modifier = entry.getValue();
            if (entry.getKey() == null || modifier == null) continue;
            CompoundTag sub = new CompoundTag();
            sub.putString(ATTRIBUTES_NAME.NBT, modifier.getName());
            sub.putDouble(ATTRIBUTES_VALUE.NBT, modifier.getAmount());
            sub.putInt(ATTRIBUTES_TYPE.NBT, modifier.getOperation().ordinal());
            sub.putUUID("UUID", modifier.getUniqueId());
            sub.putString(ATTRIBUTES_IDENTIFIER.NBT, entry.getKey().getKey().toString());
            if (modifier.getSlot() != null) {
                var slot = CraftEquipmentSlot.getNMS(modifier.getSlot());
                if (slot != null) sub.putString(ATTRIBUTES_SLOT.NBT, slot.getName());
            }
            list.add(sub);
        }
        tag.put(key.NBT, list);
    }

    void setDisplayTag(CompoundTag tag, String key, Tag value) {
        CompoundTag display = tag.getCompound(DISPLAY.NBT);
        if (!tag.contains(DISPLAY.NBT)) tag.put(DISPLAY.NBT, display);
        display.put(key, value);
    }

    boolean applicableTo(Material type) { return type != Material.AIR; }

    boolean isEmpty() {
        return !(hasDisplayName() || hasLocalizedName() || hasEnchants() || lore != null || hasCustomModelData() || hasBlockData() || hasRepairCost()
                || !unhandledTags.isEmpty() || !persistentDataContainer.isEmpty() || hideFlag != 0 || isUnbreakable() || hasDamage()
                || hasAttributeModifiers() || hasPlaceableKeys() || hasDestroyableKeys());
    }

    // ------------------------------------------------------------------ 이름·설명

    @Override
    public net.kyori.adventure.text.Component displayName() {
        return displayName == null ? null : net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(displayName);
    }

    @Override
    public void displayName(net.kyori.adventure.text.Component displayName) {
        this.displayName = displayName == null ? null : net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(displayName);
    }

    @Override
    public String getDisplayName() { return CraftChatMessage.fromJSONComponent(displayName); }

    @Override
    public net.md_5.bungee.api.chat.BaseComponent[] getDisplayNameComponent() {
        return displayName == null ? new net.md_5.bungee.api.chat.BaseComponent[0] : net.md_5.bungee.chat.ComponentSerializer.parse(displayName);
    }

    @Override
    public final void setDisplayName(String name) { displayName = CraftChatMessage.fromStringOrNullToJSON(name); }

    @Override
    public void setDisplayNameComponent(net.md_5.bungee.api.chat.BaseComponent[] component) {
        displayName = net.md_5.bungee.chat.ComponentSerializer.toString(component);
    }

    @Override
    public boolean hasDisplayName() { return displayName != null; }

    @Override
    public String getLocalizedName() { return CraftChatMessage.fromJSONComponent(locName); }

    @Override
    public void setLocalizedName(String name) { locName = CraftChatMessage.fromStringOrNullToJSON(name); }

    @Override
    public boolean hasLocalizedName() { return locName != null; }

    @Override
    public boolean hasLore() { return lore != null && !lore.isEmpty(); }

    @Override
    public List<net.kyori.adventure.text.Component> lore() {
        return lore != null ? io.papermc.paper.adventure.PaperAdventure.asAdventureFromJson(lore) : null;
    }

    @Override
    public void lore(List<? extends net.kyori.adventure.text.Component> lore) {
        this.lore = lore != null ? io.papermc.paper.adventure.PaperAdventure.asJson(lore) : null;
    }

    @Override
    public List<String> getLore() {
        if (lore == null) return null;
        List<String> out = new ArrayList<>(lore.size());
        for (String json : lore) out.add(CraftChatMessage.fromJSONComponent(json));
        return out;
    }

    @Override
    public List<net.md_5.bungee.api.chat.BaseComponent[]> getLoreComponents() {
        if (lore == null) return null;
        List<net.md_5.bungee.api.chat.BaseComponent[]> out = new ArrayList<>(lore.size());
        for (String json : lore) out.add(net.md_5.bungee.chat.ComponentSerializer.parse(json));
        return out;
    }

    @Override
    public void setLore(List<String> lore) {
        if (lore == null || lore.isEmpty()) this.lore = null;
        else replaceLore(lore);
    }

    @Override
    public void setLoreComponents(List<net.md_5.bungee.api.chat.BaseComponent[]> lore) {
        if (lore == null) this.lore = null;
        else replaceLore(lore);
    }

    private void replaceLore(List<?> lines) {
        if (lore == null) lore = new ArrayList<>(lines.size());
        else lore.clear();
        safelyAdd(lines, lore, false);
    }

    /** 줄을 글 JSON 으로 바꿔 더한다. null 은 빈 글, 글·BungeeCord 글이 아닌 것은 IllegalArgumentException. */
    static void safelyAdd(Iterable<?> addFrom, Collection<String> addTo, boolean possiblyJsonInput) {
        if (addFrom == null) return;
        for (Object line : addFrom) {
            if (line == null) {
                addTo.add(CraftChatMessage.toJSON(net.minecraft.network.chat.Component.empty()));
            } else if (line instanceof String text) {
                addTo.add(possiblyJsonInput ? CraftChatMessage.fromJSONOrStringToJSON(text) : CraftChatMessage.fromStringToJSON(text));
            } else if (line instanceof net.md_5.bungee.api.chat.BaseComponent[] parts) {
                addTo.add(net.md_5.bungee.chat.ComponentSerializer.toString(parts));
            } else {
                throw new IllegalArgumentException(addFrom + " cannot contain non-string " + line.getClass().getName());
            }
        }
    }

    // ------------------------------------------------------------------ 마법 부여

    @Override
    public boolean hasEnchant(Enchantment ench) {
        Preconditions.checkArgument(ench != null, "Enchantment cannot be null");
        return hasEnchants() && enchantments.containsKey(ench);
    }

    @Override
    public int getEnchantLevel(Enchantment ench) {
        Preconditions.checkArgument(ench != null, "Enchantment cannot be null");
        Integer level = hasEnchants() ? enchantments.get(ench) : null;
        return level == null ? 0 : level;
    }

    @Override
    public Map<Enchantment, Integer> getEnchants() { return hasEnchants() ? ImmutableSortedMap.copyOfSorted(enchantments) : ImmutableMap.of(); }

    @Override
    public boolean addEnchant(Enchantment ench, int level, boolean ignoreRestrictions) {
        Preconditions.checkArgument(ench != null, "Enchantment cannot be null");
        if (enchantments == null) enchantments = new EnchantmentMap();
        if (!ignoreRestrictions && (level < ench.getStartLevel() || level > ench.getMaxLevel())) return false;
        Integer old = enchantments.put(ench, level);
        return old == null || old != level;
    }

    @Override
    public boolean removeEnchant(Enchantment ench) {
        Preconditions.checkArgument(ench != null, "Enchantment cannot be null");
        boolean removed = hasEnchants() && enchantments.remove(ench) != null;
        if (enchantments != null && enchantments.isEmpty()) enchantments = null;
        return removed;
    }

    @Override
    public boolean hasEnchants() { return enchantments != null && !enchantments.isEmpty(); }

    @Override
    public boolean hasConflictingEnchant(Enchantment ench) { return checkConflictingEnchants(enchantments, ench); }

    static boolean checkConflictingEnchants(Map<Enchantment, Integer> enchantments, Enchantment ench) {
        if (enchantments == null) return false;
        for (Enchantment e : enchantments.keySet()) if (e.conflictsWith(ench)) return true;
        return false;
    }

    // ------------------------------------------------------------------ 숨김 깃발

    @Override
    public void addItemFlags(ItemFlag... hideFlags) {
        for (ItemFlag f : hideFlags) hideFlag |= getBitModifier(f);
    }

    @Override
    public void removeItemFlags(ItemFlag... hideFlags) {
        for (ItemFlag f : hideFlags) hideFlag &= ~getBitModifier(f);
    }

    @Override
    public Set<ItemFlag> getItemFlags() {
        Set<ItemFlag> out = EnumSet.noneOf(ItemFlag.class);
        for (ItemFlag f : ItemFlag.values()) if (hasItemFlag(f)) out.add(f);
        return out;
    }

    @Override
    public boolean hasItemFlag(ItemFlag flag) {
        int bit = getBitModifier(flag);
        return (hideFlag & bit) == bit;
    }

    /** byte 라서 여덟째 깃발(HIDE_ARMOR_TRIM)은 음수 비트가 된다 — Paper 가 저장하는 값과 같다. */
    private byte getBitModifier(ItemFlag hideFlag) { return (byte) (1 << hideFlag.ordinal()); }

    // ------------------------------------------------------------------ 모델 번호·블록 상태·수리 비용·부서지지 않음·내구도

    @Override
    public boolean hasCustomModelData() { return customModelData != null; }

    @Override
    public int getCustomModelData() {
        Preconditions.checkState(hasCustomModelData(), "We don't have CustomModelData! Check hasCustomModelData first!");
        return customModelData;
    }

    @Override
    public void setCustomModelData(Integer data) { customModelData = data; }

    @Override
    public boolean hasBlockData() { return blockData != null; }

    /** 그 재료의 기본 상태에 담긴 속성 가운데 그 블록이 받는 것만 입힌다(바닐라 BlockItem.getBlockState). */
    @Override
    public BlockData getBlockData(Material material) {
        org.bukkit.craftbukkit.block.data.CraftBlockData data = (org.bukkit.craftbukkit.block.data.CraftBlockData) org.bukkit.craftbukkit.block.data.CraftBlockData.newData(material, null);
        if (hasBlockData()) {
            for (String name : blockData.getAllKeys()) {
                String value = blockData.get(name).getAsString();
                if (data.hasProp(name) && data.propValues(name).contains(value)) data.setRawProp(name, value);
            }
        }
        return data;
    }

    @Override
    public void setBlockData(BlockData blockData) {
        if (blockData == null) {
            this.blockData = null;
            return;
        }
        CompoundTag tag = new CompoundTag();
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) blockData).furnace().properties().forEach(tag::putString);
        this.blockData = tag;
    }

    @Override
    public boolean hasRepairCost() { return repairCost > 0; }

    @Override
    public int getRepairCost() { return repairCost; }

    @Override
    public void setRepairCost(int cost) { repairCost = cost; }

    @Override
    public boolean isUnbreakable() { return unbreakable; }

    @Override
    public void setUnbreakable(boolean unbreakable) { this.unbreakable = unbreakable; }

    @Override
    public boolean hasDamage() { return damage > 0; }

    @Override
    public int getDamage() { return damage; }

    @Override
    public void setDamage(int damage) { this.damage = damage; }

    // ------------------------------------------------------------------ 속성

    @Override
    public boolean hasAttributeModifiers() { return attributeModifiers != null && !attributeModifiers.isEmpty(); }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers() {
        return hasAttributeModifiers() ? ImmutableMultimap.copyOf(attributeModifiers) : null;
    }

    private void checkAttributeList() {
        if (attributeModifiers == null) attributeModifiers = LinkedHashMultimap.create();
    }

    private static boolean in(AttributeModifier modifier, EquipmentSlot slot) { return modifier.getSlot() == null || modifier.getSlot() == slot; }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot) {
        checkAttributeList();
        Multimap<Attribute, AttributeModifier> out = LinkedHashMultimap.create();
        for (Map.Entry<Attribute, AttributeModifier> e : attributeModifiers.entries()) if (in(e.getValue(), slot)) out.put(e.getKey(), e.getValue());
        return out;
    }

    @Override
    public Collection<AttributeModifier> getAttributeModifiers(Attribute attribute) {
        Preconditions.checkNotNull(attribute, "Attribute cannot be null");
        checkAttributeList();   // Paper 는 새 메타에서 NullPointerException 을 낸다 — 플러그인이 실패하지 않게 빈 표로 본다
        return attributeModifiers.containsKey(attribute) ? ImmutableList.copyOf(attributeModifiers.get(attribute)) : null;
    }

    @Override
    public boolean addAttributeModifier(Attribute attribute, AttributeModifier modifier) {
        Preconditions.checkNotNull(attribute, "Attribute cannot be null");
        Preconditions.checkNotNull(modifier, "AttributeModifier cannot be null");
        checkAttributeList();
        for (AttributeModifier other : attributeModifiers.values()) {
            Preconditions.checkArgument(!other.getUniqueId().equals(modifier.getUniqueId()),
                    "Cannot register AttributeModifier. Modifier is already applied! %s", modifier);
        }
        return attributeModifiers.put(attribute, modifier);
    }

    /** 비운 항목(null)은 넘겨받은 쪽에서도 지운다(Paper). */
    @Override
    public void setAttributeModifiers(Multimap<Attribute, AttributeModifier> attributeModifiers) {
        if (attributeModifiers == null || attributeModifiers.isEmpty()) {
            this.attributeModifiers = LinkedHashMultimap.create();
            return;
        }
        checkAttributeList();
        this.attributeModifiers.clear();
        for (Iterator<Map.Entry<Attribute, AttributeModifier>> it = attributeModifiers.entries().iterator(); it.hasNext(); ) {
            Map.Entry<Attribute, AttributeModifier> next = it.next();
            if (next.getKey() == null || next.getValue() == null) it.remove();
            else this.attributeModifiers.put(next.getKey(), next.getValue());
        }
    }

    @Override
    public boolean removeAttributeModifier(Attribute attribute) {
        Preconditions.checkNotNull(attribute, "Attribute cannot be null");
        checkAttributeList();
        return !attributeModifiers.removeAll(attribute).isEmpty();
    }

    @Override
    public boolean removeAttributeModifier(EquipmentSlot slot) {
        checkAttributeList();
        return attributeModifiers.entries().removeIf(e -> in(e.getValue(), slot));
    }

    @Override
    public boolean removeAttributeModifier(Attribute attribute, AttributeModifier modifier) {
        Preconditions.checkNotNull(attribute, "Attribute cannot be null");
        Preconditions.checkNotNull(modifier, "AttributeModifier cannot be null");
        checkAttributeList();
        return attributeModifiers.entries().removeIf(e -> e.getKey() == null || e.getValue() == null
                || e.getKey() == attribute && e.getValue().getUniqueId().equals(modifier.getUniqueId()));
    }

    private static boolean compareModifiers(Multimap<Attribute, AttributeModifier> first, Multimap<Attribute, AttributeModifier> second) {
        return first.size() == second.size() && second.entries().containsAll(first.entries());
    }

    // ------------------------------------------------------------------ 영속 데이터

    @Override
    public String getAsString() {
        CompoundTag tag = new CompoundTag();
        applyToItem(tag);
        return tag.toString();
    }

    @Override
    public org.bukkit.inventory.meta.tags.CustomItemTagContainer getCustomTagContainer() {
        return new org.bukkit.craftbukkit.inventory.tags.DeprecatedCustomTagContainer(getPersistentDataContainer());
    }

    @Override
    public PersistentDataContainer getPersistentDataContainer() { return persistentDataContainer; }

    // ------------------------------------------------------------------ 같음·사본

    @Override
    public final boolean equals(Object object) {
        if (object == this) return true;
        return object instanceof CraftMetaItem other && CraftItemFactory.instance().equals(this, other);
    }

    /** 모든 종류가 가진 칸이 같은가. */
    boolean equalsCommon(CraftMetaItem that) {
        return Objects.equals(displayName, that.displayName)
                && Objects.equals(locName, that.locName)
                && (hasEnchants() ? that.hasEnchants() && enchantments.equals(that.enchantments) : !that.hasEnchants())
                && Objects.equals(lore, that.lore)
                && Objects.equals(customModelData, that.customModelData)
                && Objects.equals(blockData, that.blockData)
                && (hasRepairCost() ? repairCost == that.repairCost : !that.hasRepairCost())
                && (hasAttributeModifiers() ? that.hasAttributeModifiers() && compareModifiers(attributeModifiers, that.attributeModifiers)
                        : !that.hasAttributeModifiers())
                && unhandledTags.equals(that.unhandledTags)
                && persistentDataContainer.equals(that.persistentDataContainer)
                && hideFlag == that.hideFlag
                && unbreakable == that.unbreakable
                && (hasDamage() ? damage == that.damage : !that.hasDamage())
                && version == that.version
                && placeableKeys.equals(that.placeableKeys)
                && destroyableKeys.equals(that.destroyableKeys);
    }

    /** 종류별 칸이 같은가. 상대가 이 종류가 아니면 종류별 값이 비어 있을 때만 참이다. */
    boolean notUncommon(CraftMetaItem meta) { return true; }

    @Override
    public final int hashCode() { return applyHash(); }

    int applyHash() {
        int hash = 3;
        hash = 61 * hash + (hasDisplayName() ? displayName.hashCode() : 0);
        hash = 61 * hash + (hasLocalizedName() ? locName.hashCode() : 0);
        hash = 61 * hash + (lore != null ? lore.hashCode() : 0);
        hash = 61 * hash + (hasCustomModelData() ? customModelData.hashCode() : 0);
        hash = 61 * hash + (hasBlockData() ? blockData.hashCode() : 0);
        hash = 61 * hash + (hasEnchants() ? enchantments.hashCode() : 0);
        hash = 61 * hash + (hasRepairCost() ? repairCost : 0);
        hash = 61 * hash + unhandledTags.hashCode();
        hash = 61 * hash + (!persistentDataContainer.isEmpty() ? persistentDataContainer.hashCode() : 0);
        hash = 61 * hash + hideFlag;
        hash = 61 * hash + (isUnbreakable() ? 1231 : 1237);
        hash = 61 * hash + (hasDamage() ? damage : 0);
        hash = 61 * hash + (hasAttributeModifiers() ? attributeModifiers.hashCode() : 0);
        hash = 61 * hash + version;
        hash = 61 * hash + (hasPlaceableKeys() ? placeableKeys.hashCode() : 0);
        return 61 * hash + (hasDestroyableKeys() ? destroyableKeys.hashCode() : 0);
    }

    @Override
    public CraftMetaItem clone() {
        CraftMetaItem c;
        try {
            c = (CraftMetaItem) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new Error(e);
        }
        if (lore != null) c.lore = new ArrayList<>(lore);
        if (enchantments != null) c.enchantments = new EnchantmentMap(enchantments);
        if (hasAttributeModifiers()) c.attributeModifiers = LinkedHashMultimap.create(attributeModifiers);
        else if (attributeModifiers != null) c.attributeModifiers = LinkedHashMultimap.create();
        c.persistentDataContainer = new CraftPersistentDataContainer(persistentDataContainer.getTagsCloned(), DATA_TYPE_REGISTRY);
        c.unhandledTags = new TreeMap<>(unhandledTags);
        c.unhandledTags.replaceAll((key, tag) -> tag.copy());
        c.placeableKeys = new HashSet<>(placeableKeys);
        c.destroyableKeys = new HashSet<>(destroyableKeys);
        return c;
    }

    // ------------------------------------------------------------------ 설정 파일

    @Override
    public final Map<String, Object> serialize() {
        ImmutableMap.Builder<String, Object> map = ImmutableMap.builder();
        map.put(SerializableMeta.TYPE_FIELD, SerializableMeta.classMap.get(getClass()));
        serialize(map);
        return map.build();
    }

    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        if (hasDisplayName()) builder.put(NAME.BUKKIT, displayName);
        if (hasLocalizedName()) builder.put(LOCNAME.BUKKIT, locName);
        if (lore != null) builder.put(LORE.BUKKIT, ImmutableList.copyOf(lore));
        if (hasCustomModelData()) builder.put(CUSTOM_MODEL_DATA.BUKKIT, customModelData);
        if (hasBlockData()) builder.put(BLOCK_DATA.BUKKIT, CraftNBTTagConfigSerializer.serialize(blockData));
        serializeEnchantments(enchantments, builder, ENCHANTMENTS);
        serializeModifiers(attributeModifiers, builder, ATTRIBUTES);
        if (hasRepairCost()) builder.put(REPAIR.BUKKIT, repairCost);
        List<String> flags = new ArrayList<>();
        for (ItemFlag flag : getItemFlags()) flags.add(flag.name());
        if (!flags.isEmpty()) builder.put(HIDEFLAGS.BUKKIT, flags);
        if (isUnbreakable()) builder.put(UNBREAKABLE.BUKKIT, unbreakable);
        if (hasDamage()) builder.put(DAMAGE.BUKKIT, damage);
        if (hasPlaceableKeys()) builder.put(CAN_PLACE_ON.BUKKIT, names(placeableKeys));
        if (hasDestroyableKeys()) builder.put(CAN_DESTROY.BUKKIT, names(destroyableKeys));

        Map<String, Tag> internalTags = new HashMap<>(unhandledTags);
        serializeInternal(internalTags);
        if (!internalTags.isEmpty()) {
            CompoundTag internal = new CompoundTag();
            internalTags.forEach(internal::put);
            try {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                NbtIo.writeCompressed(internal, bytes);
                builder.put("internal", Base64.getEncoder().encodeToString(bytes.toByteArray()));
            } catch (IOException e) {
                Logger.getLogger(CraftMetaItem.class.getName()).log(Level.SEVERE, null, e);
            }
        }
        if (!persistentDataContainer.isEmpty()) builder.put(BUKKIT_CUSTOM_TAG.BUKKIT, persistentDataContainer.serialize());
        return builder;
    }

    /** 설정 파일의 "internal" 묶음에 넣을 종류별 태그를 더한다. */
    void serializeInternal(Map<String, Tag> unhandledTags) {}

    /** 이 메타가 아이템 종류를 바꾸는가(1.20.1 에서는 생성 알만). */
    Material updateMaterial(Material material) { return material; }

    static void serializeEnchantments(Map<Enchantment, Integer> enchantments, ImmutableMap.Builder<String, Object> builder, ItemMetaKey key) {
        if (enchantments == null || enchantments.isEmpty()) return;
        ImmutableMap.Builder<String, Integer> out = ImmutableMap.builder();
        for (Map.Entry<Enchantment, Integer> e : enchantments.entrySet()) out.put(e.getKey().getName(), e.getValue());
        builder.put(key.BUKKIT, out.build());
    }

    static void serializeModifiers(Multimap<Attribute, AttributeModifier> modifiers, ImmutableMap.Builder<String, Object> builder, ItemMetaKey key) {
        if (modifiers == null || modifiers.isEmpty()) return;
        Map<String, List<Object>> out = new LinkedHashMap<>();
        for (Attribute attribute : modifiers.keySet()) if (attribute != null) out.put(attribute.name(), new ArrayList<>(modifiers.get(attribute)));
        builder.put(key.BUKKIT, out);
    }

    @Override
    public final String toString() { return SerializableMeta.classMap.get(getClass()) + "_META:" + serialize(); }

    public int getVersion() { return version; }

    @Override
    public void setVersion(int version) { this.version = version; }

    /** 메타가 풀어 들고 있는 태그 이름 — 이 밖의 최상위 태그는 모두 그대로 보존한다(Paper 와 같은 목록). */
    public static synchronized Set<String> getHandledTags() {
        if (handledTags == null) handledTags = Set.copyOf(List.of(
            DISPLAY.NBT, CUSTOM_MODEL_DATA.NBT, BLOCK_DATA.NBT, REPAIR.NBT, ENCHANTMENTS.NBT, HIDEFLAGS.NBT, UNBREAKABLE.NBT, DAMAGE.NBT,
            BUKKIT_CUSTOM_TAG.NBT, ATTRIBUTES.NBT, ATTRIBUTES_IDENTIFIER.NBT, ATTRIBUTES_NAME.NBT, ATTRIBUTES_VALUE.NBT, ATTRIBUTES_UUID_HIGH.NBT,
            ATTRIBUTES_UUID_LOW.NBT, ATTRIBUTES_SLOT.NBT, CAN_DESTROY.NBT, CAN_PLACE_ON.NBT,
            CraftMetaArmor.TRIM.NBT, CraftMetaArmor.TRIM_MATERIAL.NBT, CraftMetaArmor.TRIM_PATTERN.NBT,
            CraftMetaMap.MAP_SCALING.NBT, CraftMetaMap.MAP_COLOR.NBT, CraftMetaMap.MAP_ID.NBT,
            CraftMetaPotion.POTION_EFFECTS.NBT, CraftMetaPotion.DEFAULT_POTION.NBT, CraftMetaPotion.POTION_COLOR.NBT,
            CraftMetaSkull.SKULL_OWNER.NBT, CraftMetaSkull.SKULL_PROFILE.NBT, CraftMetaSpawnEgg.ENTITY_TAG.NBT, CraftMetaBlockState.BLOCK_ENTITY_TAG.NBT,
            CraftMetaBook.BOOK_TITLE.NBT, CraftMetaBook.BOOK_AUTHOR.NBT, CraftMetaBook.BOOK_PAGES.NBT, CraftMetaBook.RESOLVED.NBT, CraftMetaBook.GENERATION.NBT,
            CraftMetaFirework.FIREWORKS.NBT, CraftMetaEnchantedBook.STORED_ENCHANTMENTS.NBT, CraftMetaCharge.EXPLOSION.NBT,
            CraftMetaKnowledgeBook.BOOK_RECIPES.NBT, CraftMetaTropicalFishBucket.VARIANT.NBT, CraftMetaAxolotlBucket.VARIANT.NBT,
            CraftMetaCrossbow.CHARGED.NBT, CraftMetaCrossbow.CHARGED_PROJECTILES.NBT, CraftMetaSuspiciousStew.EFFECTS.NBT,
            CraftMetaArmorStand.INVISIBLE.NBT, CraftMetaArmorStand.NO_BASE_PLATE.NBT, CraftMetaArmorStand.SHOW_ARMS.NBT,
            CraftMetaArmorStand.SMALL.NBT, CraftMetaArmorStand.MARKER.NBT,
            CraftMetaCompass.LODESTONE_DIMENSION.NBT, CraftMetaCompass.LODESTONE_POS.NBT, CraftMetaCompass.LODESTONE_TRACKED.NBT,
            CraftMetaBundle.ITEMS.NBT, CraftMetaMusicInstrument.GOAT_HORN_INSTRUMENT.NBT).stream().distinct().toList());
        return handledTags;
    }

    /** 하위 클래스의 이름표를 모으므로 처음 물을 때 만든다. */
    private static Set<String> handledTags;


    // ------------------------------------------------------------------ 모험 모드: 부술 수 있는·놓을 수 있는 블록

    @Override
    @Deprecated
    public Set<Material> getCanDestroy() { return hasDestroyableKeys() ? materials(destroyableKeys) : Collections.emptySet(); }

    @Override
    @Deprecated
    public void setCanDestroy(Set<Material> canDestroy) {
        Preconditions.checkArgument(canDestroy != null, "Cannot replace with null set!");
        replaceMaterials(destroyableKeys, canDestroy);
    }

    @Override
    @Deprecated
    public Set<Material> getCanPlaceOn() { return hasPlaceableKeys() ? materials(placeableKeys) : Collections.emptySet(); }

    @Override
    @Deprecated
    public void setCanPlaceOn(Set<Material> canPlaceOn) {
        Preconditions.checkArgument(canPlaceOn != null, "Cannot replace with null set!");
        replaceMaterials(placeableKeys, canPlaceOn);
    }

    @Override
    public Set<Namespaced> getDestroyableKeys() { return hasDestroyableKeys() ? new HashSet<>(destroyableKeys) : Collections.emptySet(); }

    @Override
    public void setDestroyableKeys(Collection<Namespaced> canDestroy) { replaceKeys(destroyableKeys, canDestroy); }

    @Override
    public Set<Namespaced> getPlaceableKeys() { return hasPlaceableKeys() ? new HashSet<>(placeableKeys) : Collections.emptySet(); }

    @Override
    public void setPlaceableKeys(Collection<Namespaced> canPlaceOn) { replaceKeys(placeableKeys, canPlaceOn); }

    @Override
    public boolean hasPlaceableKeys() { return !placeableKeys.isEmpty(); }

    @Override
    public boolean hasDestroyableKeys() { return !destroyableKeys.isEmpty(); }

    private static void replaceKeys(Set<Namespaced> keys, Collection<Namespaced> next) {
        Preconditions.checkArgument(next != null, "Cannot replace with null collection!");
        for (Namespaced key : next) {
            Preconditions.checkArgument(key instanceof NamespacedKey || key instanceof NamespacedTag, "Can only use NamespacedKey or NamespacedTag objects!");
        }
        keys.clear();
        keys.addAll(next);
    }

    private static void replaceMaterials(Set<Namespaced> keys, Set<Material> next) {
        for (Material m : next) if (m.isLegacy()) throw new IllegalArgumentException("Set must not contain any legacy materials!");
        keys.clear();
        for (Material m : next) keys.add(m.getKey());
    }

    private static Set<Material> materials(Set<Namespaced> keys) {
        Set<Material> out = new HashSet<>();
        for (Namespaced key : keys) {
            Material material = key instanceof NamespacedKey ? Material.matchMaterial(key.toString(), false) : null;
            if (material != null) out.add(material);
        }
        return out;
    }

    /** 태그의 블록 이름({@code minecraft:stone[…]})이나 블록 태그({@code #minecraft:logs}) → 키. 없는 이름이거나 문법이 틀리면 null. */
    private static Namespaced deserializeNamespaced(String raw) {
        boolean isTag = raw.startsWith("#");
        try {
            if (!isTag) {
                NamespacedKey block = CraftNamespacedKey.fromString(org.domi.furnace.api.world.BlockData.parse(raw).type());
                return net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(org.bukkit.craftbukkit.util.CraftNamespacedKey.toMinecraft(block)) ? block : null;
            }
            int end = 1;
            while (end < raw.length() && net.minecraft.resources.ResourceLocation.isAllowedInResourceLocation(raw.charAt(end))) end++;
            NamespacedKey key = CraftNamespacedKey.fromString(raw.substring(1, end));
            if (org.bukkit.Bukkit.getTag(org.bukkit.Tag.REGISTRY_BLOCKS, key, Material.class) == null) return null;
            return new NamespacedTag(key.getNamespace(), key.getKey());
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    // ------------------------------------------------------------------

    /** 키 이름 순서로 놓이는 마법 부여 표. */
    private static class EnchantmentMap extends TreeMap<Enchantment, Integer> {

        private EnchantmentMap() { super(Comparator.comparing(e -> e.getKey().toString())); }

        private EnchantmentMap(Map<Enchantment, Integer> enchantments) {
            this();
            putAll(enchantments);
        }

        @Override
        public EnchantmentMap clone() { return (EnchantmentMap) super.clone(); }
    }

    /** 한 칸의 두 이름: 태그 이름과 설정 파일 이름. */
    static class ItemMetaKey {

        /** 이름이 한쪽에만 쓰임을 적는 표시(Paper 와 같은 이름). */
        @Retention(RetentionPolicy.SOURCE)
        @Target(ElementType.FIELD)
        @interface Specific {
            enum To { BUKKIT, NBT }

            To value();
        }

        final String BUKKIT;
        final String NBT;

        ItemMetaKey(String both) { this(both, both); }

        ItemMetaKey(String nbt, String bukkit) {
            NBT = nbt;
            BUKKIT = bukkit;
        }
    }

    /** 설정 파일의 {@code ==: ItemMeta} 를 되읽는 쪽 — {@code meta-type} 으로 종류를 고른다. */
    @SerializableAs("ItemMeta")
    public static final class SerializableMeta implements ConfigurationSerializable {

        static final String TYPE_FIELD = "meta-type";
        static final ImmutableMap<Class<? extends CraftMetaItem>, String> classMap = ImmutableMap.<Class<? extends CraftMetaItem>, String>builder()
                .put(CraftMetaArmor.class, "ARMOR")
                .put(CraftMetaArmorStand.class, "ARMOR_STAND")
                .put(CraftMetaBanner.class, "BANNER")
                .put(CraftMetaBlockState.class, "TILE_ENTITY")
                .put(CraftMetaBook.class, "BOOK")
                .put(CraftMetaBookSigned.class, "BOOK_SIGNED")
                .put(CraftMetaSkull.class, "SKULL")
                .put(CraftMetaLeatherArmor.class, "LEATHER_ARMOR")
                .put(CraftMetaColorableArmor.class, "COLORABLE_ARMOR")
                .put(CraftMetaMap.class, "MAP")
                .put(CraftMetaPotion.class, "POTION")
                .put(CraftMetaSpawnEgg.class, "SPAWN_EGG")
                .put(CraftMetaEnchantedBook.class, "ENCHANTED")
                .put(CraftMetaFirework.class, "FIREWORK")
                .put(CraftMetaCharge.class, "FIREWORK_EFFECT")
                .put(CraftMetaKnowledgeBook.class, "KNOWLEDGE_BOOK")
                .put(CraftMetaTropicalFishBucket.class, "TROPICAL_FISH_BUCKET")
                .put(CraftMetaAxolotlBucket.class, "AXOLOTL_BUCKET")
                .put(CraftMetaCrossbow.class, "CROSSBOW")
                .put(CraftMetaSuspiciousStew.class, "SUSPICIOUS_STEW")
                .put(CraftMetaEntityTag.class, "ENTITY_TAG")
                .put(CraftMetaCompass.class, "COMPASS")
                .put(CraftMetaBundle.class, "BUNDLE")
                .put(CraftMetaMusicInstrument.class, "MUSIC_INSTRUMENT")
                .put(CraftMetaItem.class, "UNSPECIFIC")
                .build();
        static final ImmutableMap<String, Constructor<? extends CraftMetaItem>> constructorMap = constructors();

        private SerializableMeta() {}

        private static ImmutableMap<String, Constructor<? extends CraftMetaItem>> constructors() {
            ImmutableMap.Builder<String, Constructor<? extends CraftMetaItem>> out = ImmutableMap.builder();
            for (Map.Entry<Class<? extends CraftMetaItem>, String> e : classMap.entrySet()) {
                try {
                    out.put(e.getValue(), e.getKey().getDeclaredConstructor(Map.class));
                } catch (NoSuchMethodException missing) {
                    throw new AssertionError(missing);
                }
            }
            return out.build();
        }

        /** 종류가 없으면 NoSuchElementException, 모르는 종류면 IllegalArgumentException. */
        public static ItemMeta deserialize(Map<String, Object> map) throws Throwable {
            Preconditions.checkArgument(map != null, "Cannot deserialize null map");
            String type = getString(map, TYPE_FIELD, false);
            Constructor<? extends CraftMetaItem> constructor = constructorMap.get(type);
            if (constructor == null) throw new IllegalArgumentException(type + " is not a valid meta-type");
            try {
                return constructor.newInstance(map);
            } catch (InstantiationException | IllegalAccessException e) {
                throw new AssertionError(e);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        @Override
        public Map<String, Object> serialize() { throw new AssertionError(); }

        static String getString(Map<?, ?> map, Object field, boolean nullable) { return getObject(String.class, map, field, nullable); }

        static boolean getBoolean(Map<?, ?> map, Object field) {
            Boolean value = getObject(Boolean.class, map, field, true);
            return value != null && value;
        }

        static <T> T getObject(Class<T> clazz, Map<?, ?> map, Object field, boolean nullable) {
            Object object = map.get(field);
            if (clazz.isInstance(object)) return clazz.cast(object);
            if (object != null) throw new IllegalArgumentException(field + "(" + object + ") is not a valid " + clazz);
            if (!nullable) throw new NoSuchElementException(map + " does not contain " + field);
            return null;
        }
    }
}
