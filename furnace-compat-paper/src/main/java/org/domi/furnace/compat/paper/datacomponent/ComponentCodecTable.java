// 컴포넌트 id → API 값 ↔ 저장 꼴(NBT). 저장 꼴은 바닐라 DataComponents 의 CODEC 을 NbtOps 로 쓴 모양이고, 서버가 다시 정규화한다.
// 읽을 때 빠진 칸은 바닐라 기본값으로 채운다.
package org.domi.furnace.compat.paper.datacomponent;

import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.block.BlockPredicate;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.item.*;
import io.papermc.paper.datacomponent.item.attribute.AttributeModifierDisplay;
import io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.item.MapPostProcessing;
import io.papermc.paper.potion.SuspiciousEffectEntry;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.set.NamedRegistryKeySetImpl;
import io.papermc.paper.registry.set.RegistryKeySet;
import io.papermc.paper.registry.set.RegistrySet;
import io.papermc.paper.registry.tag.Tag;
import io.papermc.paper.registry.tag.TagKey;
import io.papermc.paper.text.Filtered;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.util.TriState;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.banner.Pattern;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemSupport;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.CompatTags;
import org.domi.furnace.compat.paper.FireworkExplosions;
import org.domi.furnace.compat.paper.ItemNbtCodec;
import org.domi.furnace.compat.paper.ProfileValue;

final class ComponentCodecTable {

    private ComponentCodecTable() {}

    record Codec<T>(Function<Object, T> read, Function<T, Object> write) {}

    private static final Map<String, Codec<?>> CODECS = new HashMap<>();

    @SuppressWarnings("unchecked")
    static <T> Codec<T> codec(String id) {
        Codec<?> c = CODECS.get(id);
        if (c == null) throw new IllegalArgumentException("No value codec for " + id);
        return (Codec<T>) c;
    }

    private static <T> void add(String id, Function<Object, T> read, Function<T, Object> write) {
        CODECS.put("minecraft:" + id, new Codec<>(read, write));
    }

    // ------------------------------------------------------------------ 공용

    private static NbtCompound compound(Object v) { return v instanceof NbtCompound c ? c : new NbtCompound(); }

    /** NBT 목록. 바닐라 NbtOps 처럼 byte·int·long 만 든 목록은 배열 태그가 되므로 배열도 읽는다. */
    private static List<Object> list(Object v) {
        if (v instanceof NbtList l) return l.values();
        List<Object> out = new ArrayList<>();
        if (v instanceof byte[] a) for (byte b : a) out.add(b);
        else if (v instanceof int[] a) for (int i : a) out.add(i);
        else if (v instanceof long[] a) for (long i : a) out.add(i);
        return out;
    }

    private static int number(Object v) { return ((Number) v).intValue(); }

    private static boolean flag(NbtCompound c, String key, boolean fallback) { return c.contains(key) ? c.getBoolean(key) : fallback; }

    private static <T> NbtList list(Iterable<T> values, Function<T, Object> write) {
        List<Object> written = new ArrayList<>();
        for (T v : values) written.add(write.apply(v));
        // NBT 목록은 한 종류만 담는다: 글자만인 글(String)과 꾸민 글(compound)이 섞이면 글자를 {text:…} 로 올린다.
        boolean mixed = written.stream().anyMatch(o -> o instanceof NbtCompound) && written.stream().anyMatch(o -> o instanceof String);
        NbtList out = new NbtList();
        for (Object o : written) out.add(mixed && o instanceof String str ? of("text", str) : o);
        return out;
    }

    private static <T> List<T> map(Object v, Function<Object, T> read) {
        List<T> out = new ArrayList<>();
        for (Object o : list(v)) out.add(read.apply(o));
        return out;
    }

    private static NbtCompound of(String key, Object value) { return new NbtCompound().put(key, value); }

    private static Key key(Object v) { return Key.key((String) v); }

    private static NamespacedKey namespaced(String id) {
        NamespacedKey k = NamespacedKey.fromString(id);
        if (k == null) throw new IllegalArgumentException("Invalid key: " + id);
        return k;
    }

    private static <T extends Keyed> T entry(Registry<T> registry, Object id) {
        if (!(id instanceof String s)) throw new IllegalStateException("Inlined values are not supported yet in the API!");
        T value = registry.get(namespaced(s));
        if (value == null) throw new IllegalStateException("No entry " + s + " in " + registry);
        return value;
    }

    private static String id(Keyed value) { return value.getKey().toString(); }

    private static <E extends Enum<E>> String lower(E e) { return e.name().toLowerCase(Locale.ROOT); }

    private static <E extends Enum<E>> E upper(Class<E> type, String name) { return Enum.valueOf(type, name.toUpperCase(Locale.ROOT)); }

    /** 글 → 저장 태그(1.21.5+ 는 JSON 문자열이 아니라 NBT: 글자만이면 String, 아니면 compound). 서버 코덱은 아이템 API 로 빌려 쓴다. */
    private static Object text(Component c) {
        var s = ItemSupport.get().set(textHolder(), ItemComponents.CUSTOM_NAME, AdventureBridge.text(c));
        return org.domi.furnace.api.nbt.Snbt.parse(s.components().get("minecraft:custom_name"));
    }

    private static Component component(Object tag) {
        // 섞인 목록에서 꺼낸 원소는 {"":값} 으로 감싸져 있다
        if (tag instanceof NbtCompound w && w.keys().size() == 1 && w.keys().contains("")) tag = w.get("");
        var s = ItemSupport.get().set(textHolder(), ItemComponent.raw("custom_name"), org.domi.furnace.api.nbt.Snbt.write(tag));
        return AdventureBridge.component(ItemSupport.get().get(s, ItemComponents.CUSTOM_NAME));
    }

    private static org.domi.furnace.api.item.ItemStack textHolder() { return new org.domi.furnace.api.item.ItemStack("minecraft:stone", 1); }

    private static Object stack(ItemStack s) { return ItemNbtCodec.toNbt(CompatItems.toFurnace(s)); }

    private static ItemStack stack(Object tag) { return CompatItems.copyOf(ItemNbtCodec.fromNbt(compound(tag))); }

    // ------------------------------------------------------------------ 레지스트리 모음("#태그" | "id" | [id, …])

    private static <T extends Keyed> RegistryKeySet<T> keys(RegistryKey<T> registry, Object v) {
        if (v instanceof String s && s.startsWith("#")) {
            TagKey<T> tag = TagKey.create(registry, Key.key(s.substring(1)));
            String registryId = registry.key().asString(), tagId = tag.key().asString();
            return new NamedRegistryKeySetImpl<>(tag, () -> CompatTags.registries().tag(registryId, tagId).orElse(List.of()).stream()
                    .map(e -> TypedKey.create(registry, Key.key(e))).toList());
        }
        List<TypedKey<T>> out = new ArrayList<>();
        if (v instanceof String s) out.add(TypedKey.create(registry, Key.key(s)));
        else for (Object o : list(v)) out.add(TypedKey.create(registry, key(o)));
        return RegistrySet.keySet(registry, out);
    }

    private static Object keys(RegistryKeySet<?> set) {
        if (set instanceof Tag<?> tag) return "#" + tag.tagKey().key().asString();
        NbtList out = new NbtList();
        for (TypedKey<?> k : set.values()) out.add(k.key().asString());
        return out.size() == 1 ? out.get(0) : out;
    }

    // ------------------------------------------------------------------ 효과

    private static PotionEffect effect(Object v) {
        NbtCompound e = compound(v);
        PotionEffectType type = entry(Registry.EFFECT, e.getString("id"));
        boolean particles = flag(e, "show_particles", true);
        return new PotionEffect(type, e.getInt("duration"), e.getByte("amplifier") & 0xFF, e.getBoolean("ambient"), particles,
                flag(e, "show_icon", particles));
    }

    private static NbtCompound effect(PotionEffect p) {
        return new NbtCompound().putString("id", id(p.getType())).putByte("amplifier", (byte) p.getAmplifier()).putInt("duration", p.getDuration())
                .putBoolean("ambient", p.isAmbient()).putBoolean("show_particles", p.hasParticles()).putBoolean("show_icon", p.hasIcon());
    }

    private static Key sound(Object v) {
        if (v instanceof String s) return Key.key(s);
        return Key.key(compound(v).getString("sound_id"));
    }

    private static ConsumeEffect consumeEffect(Object v) {
        NbtCompound c = compound(v);
        return switch (c.getString("type")) {
            case "minecraft:apply_effects" -> new ConsumeValues.Apply(map(c.get("effects"), ComponentCodecTable::effect),
                    c.contains("probability") ? c.getFloat("probability") : 1f);
            case "minecraft:remove_effects" -> new ConsumeValues.Remove(keys(RegistryKey.MOB_EFFECT, c.get("effects")));
            case "minecraft:clear_all_effects" -> new ConsumeValues.ClearAll();
            case "minecraft:teleport_randomly" -> new ConsumeValues.Teleport(c.contains("diameter") ? c.getFloat("diameter") : 16f);
            case "minecraft:play_sound" -> new ConsumeValues.Play(sound(c.get("sound")));
            default -> throw new IllegalStateException("Unknown consume effect: " + c.getString("type"));
        };
    }

    private static NbtCompound consumeEffect(ConsumeEffect e) {
        return switch (e) {
            case ConsumeEffect.ApplyStatusEffects a -> of("type", "minecraft:apply_effects")
                    .putList("effects", list(a.effects(), ComponentCodecTable::effect)).putFloat("probability", a.probability());
            case ConsumeEffect.RemoveStatusEffects r -> of("type", "minecraft:remove_effects").put("effects", keys(r.removeEffects()));
            case ConsumeEffect.ClearAllStatusEffects c -> of("type", "minecraft:clear_all_effects");
            case ConsumeEffect.TeleportRandomly t -> of("type", "minecraft:teleport_randomly").putFloat("diameter", t.diameter());
            case ConsumeEffect.PlaySound p -> of("type", "minecraft:play_sound").putString("sound", p.sound().asString());
            default -> throw new IllegalArgumentException("Unsupported consume effect: " + e);
        };
    }

    private static List<ConsumeEffect> consumeEffects(Object v) { return map(v, ComponentCodecTable::consumeEffect); }

    private static NbtList consumeEffects(List<ConsumeEffect> effects) { return list(effects, ComponentCodecTable::consumeEffect); }

    // ------------------------------------------------------------------ 저장 꼴의 조각

    /** {id:level} 맵. */
    private static ItemEnchantments enchantments(Object v) {
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        for (var e : compound(v).entries()) out.put(entry(Registry.ENCHANTMENT, e.getKey()), number(e.getValue()));
        return new ItemValues.EnchantmentsImpl(java.util.Collections.unmodifiableMap(out));
    }

    private static Object enchantments(ItemEnchantments value) {
        NbtCompound levels = new NbtCompound();
        value.enchantments().forEach((e, level) -> levels.putInt(id(e), level));
        return levels;
    }

    /** 블록 술어 하나, 또는 술어 목록. */
    private static ItemAdventurePredicate adventure(Object v) {
        List<Object> raw = v instanceof NbtList l ? l.values() : List.of(v);
        List<BlockPredicate> out = new ArrayList<>(raw.size());
        for (Object o : raw) {
            NbtCompound p = compound(o);
            BlockPredicate.Builder b = BlockPredicate.predicate();
            if (p.contains("blocks")) b.blocks(keys(RegistryKey.BLOCK, p.get("blocks")));
            out.add(b.build());
        }
        return new ItemValues.AdventureImpl(java.util.Collections.unmodifiableList(out));
    }

    private static Object adventure(ItemAdventurePredicate value) {
        NbtList predicates = list(value.predicates(), p -> p.blocks() == null ? new NbtCompound() : of("blocks", keys(p.blocks())));
        return predicates.size() == 1 ? predicates.get(0) : predicates;
    }

    private static AttributeModifierDisplay display(Object v) {
        if (!(v instanceof NbtCompound c)) return new ItemValues.DefaultDisplay();
        return switch (c.getString("type")) {
            case "hidden" -> new ItemValues.HiddenDisplay();
            case "override" -> new ItemValues.OverrideDisplay(component(c.get("value")));
            default -> new ItemValues.DefaultDisplay();
        };
    }

    private static NbtCompound display(AttributeModifierDisplay d) {
        return switch (d) {
            case AttributeModifierDisplay.Hidden h -> of("type", "hidden");
            case AttributeModifierDisplay.OverrideText o -> of("value", text(o.text())).putString("type", "override");
            default -> of("type", "default");
        };
    }

    private static ItemAttributeModifiers attributes(Object v) {
        List<ItemAttributeModifiers.Entry> out = new ArrayList<>();
        for (Object o : list(v)) {
            NbtCompound e = compound(o);
            Attribute attribute = entry(Registry.ATTRIBUTE, e.getString("type"));
            EquipmentSlotGroup slot = e.contains("slot") ? EquipmentSlotGroup.getByName(e.getString("slot")) : EquipmentSlotGroup.ANY;
            int operation = switch (e.getString("operation")) {
                case "add_multiplied_base" -> 1;
                case "add_multiplied_total" -> 2;
                default -> 0;
            };
            out.add(new ItemValues.AttributeEntry(attribute, new AttributeModifier(namespaced(e.getString("id")), e.getDouble("amount"),
                    AttributeModifier.Operation.values()[operation], slot), display(e.get("display"))));
        }
        return new ItemValues.AttributesImpl(java.util.Collections.unmodifiableList(out));
    }

    private static Object attributes(ItemAttributeModifiers value) {
        return list(value.modifiers(), e -> {
            AttributeModifier m = e.modifier();
            String operation = switch (m.getOperation()) {
                case ADD_NUMBER -> "add_value";
                case ADD_SCALAR -> "add_multiplied_base";
                case MULTIPLY_SCALAR_1 -> "add_multiplied_total";
            };
            return new NbtCompound().putString("type", id(e.attribute())).putString("id", id(m)).putDouble("amount", m.getAmount())
                    .putString("operation", operation).putString("slot", m.getSlotGroup().toString()).putCompound("display", display(e.display()));
        });
    }

    private static DamageReduction reduction(Object v) {
        NbtCompound c = compound(v);
        return new ItemValues.DamageReductionImpl(c.contains("type") ? keys(RegistryKey.DAMAGE_TYPE, c.get("type")) : null,
                c.contains("horizontal_blocking_angle") ? c.getFloat("horizontal_blocking_angle") : 90f, c.getFloat("base"), c.getFloat("factor"));
    }

    private static NbtCompound reduction(DamageReduction d) {
        NbtCompound c = new NbtCompound().putFloat("horizontal_blocking_angle", d.horizontalBlockingAngle()).putFloat("base", d.base())
                .putFloat("factor", d.factor());
        if (d.type() != null) c.put("type", keys(d.type()));
        return c;
    }

    private static BlocksAttacks blocksAttacks(Object v) {
        NbtCompound c = compound(v);
        List<DamageReduction> reductions = c.contains("damage_reductions") ? map(c.get("damage_reductions"), ComponentCodecTable::reduction)
                : List.of(new ItemValues.DamageReductionImpl(null, 90f, 0f, 1f));
        NbtCompound damage = c.contains("item_damage") ? c.getCompound("item_damage") : null;
        return new ItemValues.BlocksAttacksImpl(c.contains("block_delay_seconds") ? c.getFloat("block_delay_seconds") : 0f,
                c.contains("disable_cooldown_scale") ? c.getFloat("disable_cooldown_scale") : 1f, java.util.Collections.unmodifiableList(reductions),
                damage == null ? new ItemValues.ItemDamageImpl(1f, 0f, 1f)
                        : new ItemValues.ItemDamageImpl(damage.getFloat("threshold"), damage.getFloat("base"), damage.getFloat("factor")),
                c.contains("bypassed_by") ? TagKey.create(RegistryKey.DAMAGE_TYPE, Key.key(c.getString("bypassed_by").substring(1))) : null,
                c.contains("block_sound") ? sound(c.get("block_sound")) : null, c.contains("disabled_sound") ? sound(c.get("disabled_sound")) : null);
    }

    private static Object blocksAttacks(BlocksAttacks b) {
        NbtCompound c = new NbtCompound().putFloat("block_delay_seconds", b.blockDelaySeconds())
                .putFloat("disable_cooldown_scale", b.disableCooldownScale()).putList("damage_reductions", list(b.damageReductions(), ComponentCodecTable::reduction))
                .putCompound("item_damage", new NbtCompound().putFloat("threshold", b.itemDamage().threshold()).putFloat("base", b.itemDamage().base())
                        .putFloat("factor", b.itemDamage().factor()));
        if (b.bypassedBy() != null) c.putString("bypassed_by", "#" + b.bypassedBy().key().asString());
        if (b.blockSound() != null) c.putString("block_sound", b.blockSound().asString());
        if (b.disableSound() != null) c.putString("disabled_sound", b.disableSound().asString());
        return c;
    }

    /** 이름이 저장 이름과 번호 순서까지 같은 열거형이 아닌 변종: names[i] 가 values()[i] 다. */
    private static <E extends Enum<E>> void variant(String id, Class<E> type, String... names) {
        List<String> order = List.of(names);
        add(id, v -> {
            int i = order.indexOf((String) v);
            return type.getEnumConstants()[i < 0 ? 0 : i];
        }, (E e) -> order.get(e.ordinal()));
    }

    private static <T extends Keyed> void registryVariant(String id, Registry<T> registry) {
        add(id, v -> entry(registry, v), (T t) -> id(t));
    }

    private static EquipmentSlot slot(String name) {
        return switch (name) {
            case "mainhand" -> EquipmentSlot.HAND;
            case "offhand" -> EquipmentSlot.OFF_HAND;
            default -> upper(EquipmentSlot.class, name);
        };
    }

    private static String slot(EquipmentSlot slot) {
        return switch (slot) {
            case HAND -> "mainhand";
            case OFF_HAND -> "offhand";
            default -> lower(slot);
        };
    }

    private static <T> Filtered<T> filtered(Object v, Function<Object, T> read) {
        if (!(v instanceof NbtCompound c && c.contains("raw"))) return Filtered.of(read.apply(v), null);
        return Filtered.of(read.apply(c.get("raw")), c.contains("filtered") ? read.apply(c.get("filtered")) : null);
    }

    private static <T> NbtCompound filteredTag(Filtered<T> value, Function<T, Object> write) {
        NbtCompound c = of("raw", write.apply(value.raw()));
        if (value.filtered() != null) c.put("filtered", write.apply(value.filtered()));
        return c;
    }

    private static List<ItemStack> stacks(Object v) { return map(v, ComponentCodecTable::stack); }

    private static NbtList stacks(List<ItemStack> items) { return list(items, ComponentCodecTable::stack); }

    private static ItemType potItem(Object id) { return "minecraft:brick".equals(id) ? null : entry(Registry.ITEM, id); }

    // ------------------------------------------------------------------ 표

    static {
        for (String id : new String[] {"max_stack_size", "max_damage", "damage", "repair_cost"}) add(id, ComponentCodecTable::number, i -> (Integer) i);
        add("enchantment_glint_override", v -> number(v) != 0, b -> (byte) (b ? 1 : 0));
        for (String id : new String[] {"item_model", "tooltip_style", "note_block_sound"}) add(id, ComponentCodecTable::key, (Key k) -> k.asString());
        add("custom_name", ComponentCodecTable::component, ComponentCodecTable::text);
        add("item_name", ComponentCodecTable::component, ComponentCodecTable::text);
        add("lore", v -> new ItemValues.ItemLoreImpl(java.util.Collections.unmodifiableList(map(v, ComponentCodecTable::component))),
                (ItemLore l) -> list(l.lines(), ComponentCodecTable::text));
        add("rarity", v -> upper(ItemRarity.class, (String) v), (ItemRarity r) -> lower(r));
        add("base_color", v -> upper(DyeColor.class, (String) v), (DyeColor c) -> lower(c));
        add("map_post_processing", v -> upper(MapPostProcessing.class, (String) v), (MapPostProcessing p) -> lower(p));
        add("enchantments", ComponentCodecTable::enchantments, ComponentCodecTable::enchantments);
        add("stored_enchantments", ComponentCodecTable::enchantments, ComponentCodecTable::enchantments);
        add("can_place_on", ComponentCodecTable::adventure, ComponentCodecTable::adventure);
        add("can_break", ComponentCodecTable::adventure, ComponentCodecTable::adventure);
        add("attribute_modifiers", ComponentCodecTable::attributes, ComponentCodecTable::attributes);
        add("custom_model_data", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.CustomModelDataImpl(list(c.get("floats")).stream().map(o -> ((Number) o).floatValue()).toList(),
                    list(c.get("flags")).stream().map(o -> ((Number) o).byteValue() != 0).toList(), list(c.get("strings")).stream().map(o -> (String) o).toList(),
                    list(c.get("colors")).stream().map(o -> Color.fromRGB(((Number) o).intValue() & 0xFFFFFF)).toList());
        }, (CustomModelData d) -> {
            NbtCompound c = new NbtCompound();
            if (!d.floats().isEmpty()) c.put("floats", list(d.floats(), f -> f));
            if (!d.flags().isEmpty()) c.put("flags", list(d.flags(), f -> (byte) (f ? 1 : 0)));
            if (!d.strings().isEmpty()) c.put("strings", list(d.strings(), s -> s));
            if (!d.colors().isEmpty()) c.put("colors", list(d.colors(), Color::asRGB));
            return c;
        });
        add("enchantable", v -> new ItemValues.EnchantableImpl(compound(v).getInt("value")), (Enchantable e) -> new NbtCompound().putInt("value", e.value()));
        add("map_id", v -> new ItemValues.MapIdImpl(number(v)), (MapId m) -> m.id());
        add("ominous_bottle_amplifier", v -> new ItemValues.OminousImpl(number(v)), (OminousBottleAmplifier o) -> o.amplifier());
        add("map_color", v -> new ItemValues.MapItemColorImpl(Color.fromRGB(number(v) & 0xFFFFFF)), (MapItemColor c) -> c.color().asRGB());
        add("dyed_color", v -> new ItemValues.DyedItemColorImpl(Color.fromRGB(number(v) & 0xFFFFFF)), (DyedItemColor d) -> d.color().asRGB());
        add("food", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.FoodImpl(c.getInt("nutrition"), c.getFloat("saturation"), c.getBoolean("can_always_eat"));
        }, (FoodProperties f) -> new NbtCompound().putInt("nutrition", f.nutrition()).putFloat("saturation", f.saturation())
                .putBoolean("can_always_eat", f.canAlwaysEat()));
        add("consumable", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.ConsumableImpl(c.contains("consume_seconds") ? c.getFloat("consume_seconds") : 1.6f,
                    c.contains("animation") ? upper(ItemUseAnimation.class, c.getString("animation")) : ItemUseAnimation.EAT,
                    c.contains("sound") ? sound(c.get("sound")) : Key.key("minecraft:entity.generic.eat"),
                    flag(c, "has_consume_particles", true), java.util.Collections.unmodifiableList(consumeEffects(c.get("on_consume_effects"))));
        }, (Consumable x) -> new NbtCompound().putFloat("consume_seconds", x.consumeSeconds()).putString("animation", lower(x.animation()))
                .putString("sound", x.sound().asString()).putBoolean("has_consume_particles", x.hasConsumeParticles())
                .putList("on_consume_effects", consumeEffects(x.consumeEffects())));
        add("death_protection", v -> new ItemValues.DeathProtectionImpl(java.util.Collections.unmodifiableList(consumeEffects(compound(v).get("death_effects")))),
                (DeathProtection d) -> new NbtCompound().putList("death_effects", consumeEffects(d.deathEffects())));
        add("use_remainder", v -> new ItemValues.UseRemainderImpl(stack(v)), (UseRemainder u) -> stack(u.transformInto()));
        add("use_cooldown", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.UseCooldownImpl(c.getFloat("seconds"), c.contains("cooldown_group") ? key(c.get("cooldown_group")) : null);
        }, (UseCooldown u) -> {
            NbtCompound c = new NbtCompound().putFloat("seconds", u.seconds());
            if (u.cooldownGroup() != null) c.putString("cooldown_group", u.cooldownGroup().asString());
            return c;
        });
        add("damage_resistant", v -> new ItemValues.DamageResistantImpl(TagKey.create(RegistryKey.DAMAGE_TYPE, Key.key(compound(v).getString("types").substring(1)))),
                (DamageResistant d) -> of("types", "#" + d.types().key().asString()));
        add("tool", v -> {
            NbtCompound c = compound(v);
            List<Tool.Rule> rules = map(c.get("rules"), o -> {
                NbtCompound r = compound(o);
                return new ItemValues.RuleImpl(keys(RegistryKey.BLOCK, r.get("blocks")), r.contains("speed") ? r.getFloat("speed") : null,
                        r.contains("correct_for_drops") ? TriState.byBoolean(r.getBoolean("correct_for_drops")) : TriState.NOT_SET);
            });
            return new ItemValues.ToolImpl(c.contains("default_mining_speed") ? c.getFloat("default_mining_speed") : 1f,
                    c.contains("damage_per_block") ? c.getInt("damage_per_block") : 1, java.util.Collections.unmodifiableList(rules),
                    flag(c, "can_destroy_blocks_in_creative", true));
        }, (Tool t) -> new NbtCompound().putList("rules", list(t.rules(), r -> {
            NbtCompound c = of("blocks", keys(r.blocks()));
            if (r.speed() != null) c.putFloat("speed", r.speed());
            if (r.correctForDrops() != TriState.NOT_SET) c.putBoolean("correct_for_drops", r.correctForDrops() == TriState.TRUE);
            return c;
        })).putFloat("default_mining_speed", t.defaultMiningSpeed()).putInt("damage_per_block", t.damagePerBlock())
                .putBoolean("can_destroy_blocks_in_creative", t.canDestroyBlocksInCreative()));
        add("equippable", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.EquippableImpl(slot(c.getString("slot")),
                    c.contains("equip_sound") ? sound(c.get("equip_sound")) : Key.key("minecraft:item.armor.equip_generic"),
                    c.contains("asset_id") ? key(c.get("asset_id")) : null,
                    c.contains("camera_overlay") ? key(c.get("camera_overlay")) : null,
                    c.contains("allowed_entities") ? keys(RegistryKey.ENTITY_TYPE, c.get("allowed_entities")) : null,
                    flag(c, "dispensable", true), flag(c, "swappable", true), flag(c, "damage_on_hurt", true), flag(c, "equip_on_interact", false),
                    flag(c, "can_be_sheared", false), c.contains("shearing_sound") ? sound(c.get("shearing_sound")) : Key.key("minecraft:item.shears.snip"));
        }, (Equippable e) -> {
            NbtCompound c = new NbtCompound().putString("slot", slot(e.slot())).putString("equip_sound", e.equipSound().asString());
            if (e.assetId() != null) c.putString("asset_id", e.assetId().asString());
            if (e.cameraOverlay() != null) c.putString("camera_overlay", e.cameraOverlay().asString());
            if (e.allowedEntities() != null) c.put("allowed_entities", keys(e.allowedEntities()));
            return c.putBoolean("dispensable", e.dispensable()).putBoolean("swappable", e.swappable()).putBoolean("damage_on_hurt", e.damageOnHurt())
                    .putBoolean("equip_on_interact", e.equipOnInteract()).putBoolean("can_be_sheared", e.canBeSheared())
                    .putString("shearing_sound", e.shearSound().asString());
        });
        add("repairable", v -> new ItemValues.RepairableImpl(keys(RegistryKey.ITEM, compound(v).get("items"))),
                (Repairable r) -> of("items", keys(r.types())));
        add("map_decorations", v -> {
            Map<String, MapDecorations.DecorationEntry> out = new LinkedHashMap<>();
            for (var e : compound(v).entries()) {
                NbtCompound d = compound(e.getValue());
                out.put(e.getKey(), new ItemValues.DecorationImpl(entry(Registry.MAP_DECORATION_TYPE, d.getString("type")), d.getDouble("x"),
                        d.getDouble("z"), d.getFloat("rotation")));
            }
            return new ItemValues.MapDecorationsImpl(java.util.Collections.unmodifiableMap(out));
        }, (MapDecorations m) -> {
            NbtCompound c = new NbtCompound();
            m.decorations().forEach((name, d) -> c.putCompound(name,
                    new NbtCompound().putString("type", id(d.type())).putDouble("x", d.x()).putDouble("z", d.z()).putFloat("rotation", d.rotation())));
            return c;
        });
        add("charged_projectiles", v -> new ItemValues.ChargedImpl(stacks(v)), (ChargedProjectiles p) -> stacks(p.projectiles()));
        add("bundle_contents", v -> new ItemValues.BundleImpl(stacks(v)), (BundleContents p) -> stacks(p.contents()));
        add("container", v -> {
            Map<Integer, ItemStack> bySlot = new TreeMap<>();
            for (Object o : list(v)) {
                NbtCompound c = compound(o);
                bySlot.put(c.getInt("slot"), stack(c.get("item")));
            }
            int size = 0;
            for (int slot : bySlot.keySet()) size = slot + 1;
            List<ItemStack> out = new ArrayList<>(size);
            for (int i = 0; i < size; i++) out.add(bySlot.containsKey(i) ? bySlot.get(i) : CompatItems.copyOf(org.domi.furnace.api.item.ItemStack.EMPTY));
            return new ItemValues.ContainerImpl(out);
        }, (ItemContainerContents x) -> {
            NbtList out = new NbtList();
            List<ItemStack> items = x.contents();
            for (int i = 0; i < items.size(); i++) {
                if (!CompatItems.toFurnace(items.get(i)).isEmpty()) out.add(new NbtCompound().putInt("slot", i).put("item", stack(items.get(i))));
            }
            return out;
        });
        add("potion_contents", v -> {
            if (v instanceof String s) return new ItemValues.PotionImpl(entry(Registry.POTION, s), null, List.of(), null);
            NbtCompound c = compound(v);
            return new ItemValues.PotionImpl(c.contains("potion") ? entry(Registry.POTION, c.getString("potion")) : null,
                    c.contains("custom_color") ? Color.fromRGB(c.getInt("custom_color") & 0xFFFFFF) : null,
                    java.util.Collections.unmodifiableList(map(c.get("custom_effects"), ComponentCodecTable::effect)),
                    c.contains("custom_name") ? c.getString("custom_name") : null);
        }, (PotionContents p) -> {
            NbtCompound c = new NbtCompound();
            if (p.potion() != null) c.putString("potion", id(p.potion()));
            if (p.customColor() != null) c.putInt("custom_color", p.customColor().asRGB());
            c.putList("custom_effects", list(p.customEffects(), ComponentCodecTable::effect));
            if (p.customName() != null) c.putString("custom_name", p.customName());
            return c;
        });
        add("suspicious_stew_effects", v -> new ItemValues.StewImpl(java.util.Collections.unmodifiableList(map(v, o -> {
            NbtCompound c = compound(o);
            return SuspiciousEffectEntry.create(entry(Registry.EFFECT, c.getString("id")), c.contains("duration") ? c.getInt("duration") : 160);
        }))), (SuspiciousStewEffects s) -> list(s.effects(), e -> new NbtCompound().putString("id", id(e.effect())).putInt("duration", e.duration())));
        add("writable_book_content", v -> new ItemValues.WritableImpl(java.util.Collections.unmodifiableList(
                        map(compound(v).get("pages"), o -> filtered(o, String.class::cast)))),
                (WritableBookContent b) -> new NbtCompound().putList("pages", list(b.pages(), p -> filteredTag(p, s -> s))));
        add("written_book_content", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.WrittenImpl(filtered(c.get("title"), String.class::cast), c.getString("author"), c.getInt("generation"),
                    java.util.Collections.unmodifiableList(map(c.get("pages"), o -> filtered(o, ComponentCodecTable::component))), c.getBoolean("resolved"));
        }, (WrittenBookContent b) -> new NbtCompound().put("title", filteredTag(b.title(), s -> s)).putString("author", b.author())
                .putInt("generation", b.generation()).putList("pages", list(b.pages(), p -> filteredTag(p, ComponentCodecTable::text)))
                .putBoolean("resolved", b.resolved()));
        add("trim", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.TrimImpl(new ArmorTrim(entry(Registry.TRIM_MATERIAL, c.get("material")), entry(Registry.TRIM_PATTERN, c.get("pattern"))));
        }, (ItemArmorTrim t) -> new NbtCompound().putString("material", id(t.armorTrim().getMaterial()))
                .putString("pattern", id(t.armorTrim().getPattern())));
        add("instrument", v -> entry(Registry.INSTRUMENT, v), (org.bukkit.MusicInstrument m) -> id(m));
        add("jukebox_playable", v -> new ItemValues.JukeboxImpl(entry(Registry.JUKEBOX_SONG, v)), (JukeboxPlayable j) -> id(j.jukeboxSong()));
        add("recipes", v -> java.util.Collections.unmodifiableList(map(v, ComponentCodecTable::key)), (List<Key> keys) -> list(keys, Key::asString));
        add("lodestone_tracker", v -> {
            NbtCompound c = compound(v);
            Location location = null;
            if (c.contains("target")) {
                NbtCompound target = c.getCompound("target");
                World world = org.bukkit.Bukkit.getWorld(namespaced(target.getString("dimension")));
                int[] pos = target.getIntArray("pos");
                if (world != null && pos.length == 3) location = new Location(world, pos[0], pos[1], pos[2]);
            }
            return new ItemValues.LodestoneImpl(location, flag(c, "tracked", true));
        }, (LodestoneTracker t) -> {
            NbtCompound c = new NbtCompound().putBoolean("tracked", t.tracked());
            Location at = t.location();
            if (at != null && at.getWorld() != null) {
                c.putCompound("target", new NbtCompound().putString("dimension", id(at.getWorld()))
                        .putIntArray("pos", new int[] {at.getBlockX(), at.getBlockY(), at.getBlockZ()}));
            }
            return c;
        });
        add("firework_explosion", v -> FireworkExplosions.read(compound(v)), (FireworkEffect e) -> FireworkExplosions.write(e));
        add("fireworks", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.FireworksImpl(java.util.Collections.unmodifiableList(map(c.get("explosions"), o -> FireworkExplosions.read(compound(o)))),
                    c.getByte("flight_duration") & 0xFF);
        }, (Fireworks f) -> new NbtCompound().putByte("flight_duration", (byte) f.flightDuration())
                .putList("explosions", list(f.effects(), FireworkExplosions::write)));
        add("profile", v -> {
            ProfileValue p = ProfileValue.fromNbt(v);
            if (p == null) throw new IllegalStateException("Invalid profile");
            return new ItemValues.ProfileImpl(p.id(), p.name(), p.properties());
        }, (ResolvableProfile p) -> new ProfileValue(p.uuid(), p.name(), new ArrayList<ProfileProperty>(p.properties())).toNbt());
        add("banner_patterns", v -> new ItemValues.BannerImpl(java.util.Collections.unmodifiableList(map(v, o -> {
            NbtCompound c = compound(o);
            if (!(c.get("pattern") instanceof String pattern)) throw new IllegalStateException("Inlined banner patterns are not supported yet in the API!");
            return new Pattern(upper(DyeColor.class, c.getString("color")), entry(Registry.BANNER_PATTERN, pattern));
        }))), (BannerPatternLayers b) -> list(b.patterns(),
                p -> new NbtCompound().putString("pattern", id(p.getPattern())).putString("color", lower(p.getColor()))));
        add("pot_decorations", v -> {
            List<Object> ids = list(v);
            ItemType[] sides = new ItemType[4];
            for (int i = 0; i < 4 && i < ids.size(); i++) sides[i] = potItem(ids.get(i));
            return new ItemValues.PotImpl(sides[0], sides[1], sides[2], sides[3]);
        }, (PotDecorations p) -> {
            NbtList out = new NbtList();
            for (ItemType side : new ItemType[] {p.back(), p.left(), p.right(), p.front()}) out.add(side == null ? "minecraft:brick" : id(side));
            return out;
        });
        add("weapon", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.WeaponImpl(c.contains("item_damage_per_attack") ? c.getInt("item_damage_per_attack") : 1,
                    c.contains("disable_blocking_for_seconds") ? c.getFloat("disable_blocking_for_seconds") : 0f);
        }, (Weapon w) -> new NbtCompound().putInt("item_damage_per_attack", w.itemDamagePerAttack())
                .putFloat("disable_blocking_for_seconds", w.disableBlockingForSeconds()));
        add("tooltip_display", v -> {
            NbtCompound c = compound(v);
            java.util.Set<DataComponentType> hidden = new java.util.LinkedHashSet<>();
            for (Object o : list(c.get("hidden_components"))) {
                DataComponentType t = DataComponentTypeRegistry.byId((String) o);
                if (t != null) hidden.add(t);
            }
            return new ItemValues.TooltipImpl(flag(c, "hide_tooltip", false), java.util.Collections.unmodifiableSet(hidden));
        }, (TooltipDisplay t) -> new NbtCompound().putBoolean("hide_tooltip", t.hideTooltip())
                .putList("hidden_components", list(t.hiddenComponents(), c -> c.getKey().toString())));
        add("blocks_attacks", ComponentCodecTable::blocksAttacks, ComponentCodecTable::blocksAttacks);
        add("potion_duration_scale", v -> ((Number) v).floatValue(), (Float f) -> f);
        add("break_sound", ComponentCodecTable::sound, (Key k) -> k.asString());
        add("provides_banner_patterns", v -> TagKey.create(RegistryKey.BANNER_PATTERN, Key.key(((String) v).substring(1))),
                (TagKey<org.bukkit.block.banner.PatternType> t) -> "#" + t.key().asString());
        add("provides_trim_material", v -> entry(Registry.TRIM_MATERIAL, v), (org.bukkit.inventory.meta.trim.TrimMaterial m) -> id(m));
        registryVariant("villager/variant", Registry.VILLAGER_TYPE);
        registryVariant("wolf/variant", Registry.WOLF_VARIANT);
        registryVariant("wolf/sound_variant", Registry.WOLF_SOUND_VARIANT);
        registryVariant("pig/variant", Registry.PIG_VARIANT);
        registryVariant("cow/variant", Registry.COW_VARIANT);
        registryVariant("chicken/variant", Registry.CHICKEN_VARIANT);
        registryVariant("frog/variant", Registry.FROG_VARIANT);
        registryVariant("cat/variant", Registry.CAT_VARIANT);
        registryVariant("painting/variant", Registry.ART);
        for (String id : new String[] {"wolf/collar", "tropical_fish/base_color", "tropical_fish/pattern_color", "cat/collar", "sheep/color", "shulker/color"}) {
            add(id, v -> upper(DyeColor.class, (String) v), (DyeColor c) -> lower(c));
        }
        variant("fox/variant", org.bukkit.entity.Fox.Type.class, "red", "snow");
        variant("salmon/size", org.bukkit.entity.Salmon.Variant.class, "small", "medium", "large");
        variant("parrot/variant", org.bukkit.entity.Parrot.Variant.class, "red_blue", "blue", "green", "yellow_blue", "gray");
        variant("tropical_fish/pattern", org.bukkit.entity.TropicalFish.Pattern.class, "kob", "sunstreak", "snooper", "dasher", "brinely", "spotty",
                "flopper", "stripey", "glitter", "blockfish", "betty", "clayfish");
        variant("mooshroom/variant", org.bukkit.entity.MushroomCow.Variant.class, "red", "brown");
        variant("rabbit/variant", org.bukkit.entity.Rabbit.Type.class, "brown", "white", "black", "white_splotched", "gold", "salt", "evil");
        variant("horse/variant", org.bukkit.entity.Horse.Color.class, "white", "creamy", "chestnut", "brown", "black", "gray", "dark_brown");
        variant("llama/variant", org.bukkit.entity.Llama.Color.class, "creamy", "white", "brown", "gray");
        variant("axolotl/variant", org.bukkit.entity.Axolotl.Variant.class, "lucy", "wild", "gold", "cyan", "blue");
        add("block_state", v -> {
            Map<String, String> out = new LinkedHashMap<>();
            for (var e : compound(v).entries()) out.put(e.getKey(), (String) e.getValue());
            return new ItemValues.BlockPropertiesImpl(java.util.Collections.unmodifiableMap(out));
        }, (BlockItemDataProperties b) -> {
            NbtCompound c = new NbtCompound();
            ((ItemValues.BlockPropertiesImpl) b).properties().forEach(c::putString);
            return c;
        });
        add("container_loot", v -> {
            NbtCompound c = compound(v);
            return new ItemValues.LootImpl(key(c.get("loot_table")), c.getLong("seed"));
        }, (SeededContainerLoot l) -> new NbtCompound().putString("loot_table", l.lootTable().asString()).putLong("seed", l.seed()));
    }
}
