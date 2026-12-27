// 아이템의 타입 있는 값·영속 데이터의 서버 구현. 판에 매이지 않는 이름과 1.20.1 태그 자리 사이는 ItemValues 가 옮긴다.
// 영속 데이터는 Paper 와 같은 자리(태그의 PublicBukkitValues)에 둔다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import org.domi.furnace.api.item.AttributeModifiers;
import org.domi.furnace.api.item.DyedColor;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemEnchantments;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemSupport;
import org.domi.furnace.api.item.ItemTag;
import org.domi.furnace.api.item.Marker;
import org.domi.furnace.api.item.Rarity;
import org.domi.furnace.api.item.Unbreakable;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.persistence.PersistentDataView;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.item.CodecException;
import org.domi.furnace.server.item.FlatText;
import org.domi.furnace.server.item.ItemValues;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.item.Val;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

public final class ItemSupportImpl implements ItemSupport {

    public static final ItemSupportImpl INSTANCE = new ItemSupportImpl();

    /** Paper 가 아이템 영속 데이터를 두는 태그의 키. */
    static final String PUBLIC_BUKKIT_VALUES = "PublicBukkitValues";

    private ItemSupportImpl() {}

    /** ItemValues 의 값 ↔ API 값. */
    private record Adapter<T>(Function<Object, T> read, Function<T, Object> write) {}

    private static final Map<String, Adapter<?>> ADAPTERS = new HashMap<>();

    private static <T> void add(ItemComponent<T> c, Function<Object, T> read, Function<T, Object> write) {
        ADAPTERS.put(c.id(), new Adapter<>(read, write));
    }

    private static boolean flag(Map<String, Object> m, String key) { return !m.containsKey(key) || Val.bool(m.get(key)); }

    private static void addInt(ItemComponent<Integer> c) { add(c, v -> Val.number(v).intValue(), i -> i); }

    /** 0 이상만 받는 수. 게임은 음수 내구도를 0 으로 누르지만, 플러그인이 잘못 넣은 값은 알려 준다. */
    private static void addCount(ItemComponent<Integer> c) {
        add(c, v -> Val.number(v).intValue(), i -> {
            if (i < 0) throw new IllegalArgumentException(c.id() + " must not be negative: " + i);
            return i;
        });
    }

    private static void addMarker(ItemComponent<Marker> c) { add(c, v -> Marker.PRESENT, m -> new LinkedHashMap<String, Object>()); }

    private static ItemEnchantments enchantments(Object v) {
        Map<String, Object> m = Val.map(v);
        Map<String, Integer> levels = new LinkedHashMap<>();
        for (var e : Val.map(m.get("levels")).entrySet()) levels.put(e.getKey(), Val.number(e.getValue()).intValue());
        return new ItemEnchantments(levels, flag(m, "show_in_tooltip"));
    }

    private static Object enchantments(ItemEnchantments e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("levels", new LinkedHashMap<String, Object>(e.levels()));
        m.put("show_in_tooltip", e.showInTooltip());
        return m;
    }

    static {
        add(ItemComponents.CUSTOM_NAME, v -> FlatText.parse(Val.string(v)), Text::toJson);
        add(ItemComponents.LORE, v -> {
            List<Text> out = new ArrayList<>();
            for (Object o : Val.list(v)) out.add(FlatText.parse(Val.string(o)));
            return out;
        }, l -> {
            List<Object> out = new ArrayList<>();
            for (Text t : l) out.add(t.toJson());
            return out;
        });
        add(ItemComponents.RARITY, v -> Rarity.byId(Val.string(v)), Rarity::id);
        addInt(ItemComponents.MAX_STACK_SIZE);
        addInt(ItemComponents.MAX_DAMAGE);
        addCount(ItemComponents.DAMAGE);
        addCount(ItemComponents.REPAIR_COST);
        addInt(ItemComponents.CUSTOM_MODEL_DATA);
        addInt(ItemComponents.MAP_COLOR);
        addInt(ItemComponents.MAP_ID);
        add(ItemComponents.UNBREAKABLE, v -> new Unbreakable(flag(Val.map(v), "show_in_tooltip")), u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("show_in_tooltip", u.showInTooltip());
            return m;
        });
        add(ItemComponents.ENCHANTMENTS, ItemSupportImpl::enchantments, ItemSupportImpl::enchantments);
        add(ItemComponents.STORED_ENCHANTMENTS, ItemSupportImpl::enchantments, ItemSupportImpl::enchantments);
        add(ItemComponents.DYED_COLOR, v -> {
            Map<String, Object> m = Val.map(v);
            return new DyedColor(Val.number(m.get("rgb")).intValue(), flag(m, "show_in_tooltip"));
        }, d -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rgb", d.rgb());
            m.put("show_in_tooltip", d.showInTooltip());
            return m;
        });
        add(ItemComponents.ATTRIBUTE_MODIFIERS, v -> {
            Map<String, Object> m = Val.map(v);
            List<AttributeModifiers.Entry> out = new ArrayList<>();
            for (Object o : Val.list(m.get("modifiers"))) {
                Map<String, Object> e = Val.map(o);
                Object slot = e.get("slot");
                out.add(new AttributeModifiers.Entry(Val.string(e.get("type")), Val.string(e.get("id")), Val.number(e.get("amount")).doubleValue(),
                        AttributeModifiers.Operation.byId(Val.string(e.get("operation"))), slot == null ? "any" : Val.string(slot)));
            }
            return new AttributeModifiers(out, flag(m, "show_in_tooltip"));
        }, a -> {
            List<Object> list = new ArrayList<>();
            for (var e : a.modifiers()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("type", e.attribute());
                m.put("id", e.id());
                m.put("amount", e.amount());
                m.put("operation", e.operation().id());
                m.put("slot", e.slot());
                list.add(m);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("modifiers", list);
            m.put("show_in_tooltip", a.showInTooltip());
            return m;
        });
        addMarker(ItemComponents.HIDE_ADDITIONAL_TOOLTIP);
        addMarker(ItemComponents.FIRE_RESISTANT);
        add(ItemComponents.LOCK, Val::string, s -> s);
        add(ItemComponents.NOTE_BLOCK_SOUND, Val::string, s -> s);
        add(ItemComponents.BASE_COLOR, Val::string, s -> s);
        add(ItemComponents.RECIPES, v -> {
            List<String> out = new ArrayList<>();
            for (Object o : Val.list(v)) out.add(Val.string(o));
            return out;
        }, l -> new ArrayList<Object>(l));
        add(ItemComponents.BLOCK_STATE, v -> {
            Map<String, String> out = new LinkedHashMap<>();
            for (var e : Val.map(v).entrySet()) out.put(e.getKey(), Val.string(e.getValue()));
            return out;
        }, m -> new LinkedHashMap<String, Object>(m));
    }

    // ------------------------------------------------------------------ 값

    @SuppressWarnings("unchecked")
    private static <T> Adapter<T> adapter(ItemComponent<T> c) { return (Adapter<T>) ADAPTERS.get(c.id()); }

    private static IllegalArgumentException bad(ItemComponent<?> c, RuntimeException e) {
        return new IllegalArgumentException(c.id() + " value does not satisfy the rules: " + e.getMessage(), e);
    }

    /** 굳은 태그(없으면 null). */
    private static NbtCompound tag(ItemStack s) { return ApiConvert.tag(s.tag()).nbt(); }

    private static ItemStack withTag(ItemStack s, NbtCompound tag) {
        return s.withTag(tag.isEmpty() ? ItemTag.NONE : ItemTag.ofServer(org.domi.furnace.server.item.ItemTag.of(tag)));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(ItemStack stack, ItemComponent<T> component) {
        NbtCompound tag = tag(stack);
        try {
            if (component.isRaw()) {
                Object v = tag == null ? null : tag.tags().get(component.id());
                return v == null ? null : (T) Snbt.write(v);
            }
            Adapter<T> a = adapter(component);
            Object v = a == null ? null : ItemValues.get(stack.type(), tag, component.id());
            return v == null ? null : a.read().apply(v);
        } catch (CodecException | ClassCastException e) {
            throw bad(component, e);
        }
    }

    @Override
    public <T> ItemStack set(ItemStack stack, ItemComponent<T> component, T value) {
        NbtCompound tag = tag(stack);
        tag = tag == null ? new NbtCompound() : tag.copy();
        try {
            if (component.isRaw()) {
                tag.put(component.id(), Snbt.parse((String) value));
            } else if (adapter(component) == null || !ItemValues.set(stack.type(), tag, component.id(), adapter(component).write().apply(value))) {
                throw new IllegalArgumentException("Minecraft " + org.domi.furnace.api.GameVersion.MINECRAFT + " items cannot store " + component.id());
            }
        } catch (CodecException | ClassCastException e) {
            throw bad(component, e);
        }
        return withTag(stack, tag);
    }

    @Override
    public ItemStack remove(ItemStack stack, ItemComponent<?> component) {
        NbtCompound tag = tag(stack);
        if (tag == null) return stack;
        tag = tag.copy();
        if (component.isRaw()) tag.remove(component.id());
        else ItemValues.set(stack.type(), tag, component.id(), null);
        return withTag(stack, tag);
    }

    @Override
    public String tagSnbt(Object compiled) { return compiled.toString(); }

    // ------------------------------------------------------------------ 영속 데이터

    @Override
    public PersistentDataView persistentData(ItemStack stack) {
        NbtCompound tag = tag(stack);
        return NbtPersistentData.snapshot(tag != null && tag.tags().get(PUBLIC_BUKKIT_VALUES) instanceof NbtCompound c ? c : null);
    }

    @Override
    public ItemStack editPersistentData(ItemStack stack, Consumer<PersistentDataContainer> edit) {
        NbtCompound old = tag(stack);
        NbtCompound root = old == null ? new NbtCompound() : old.copy();
        NbtCompound values = root.tags().get(PUBLIC_BUKKIT_VALUES) instanceof NbtCompound c ? c : new NbtCompound();
        NbtCompound before = values.copy();
        edit.accept(new NbtPersistentData(values, false));
        if (org.domi.furnace.server.net.io.nbt.NbtTags.equal(values, before)) return stack;
        if (values.isEmpty()) root.remove(PUBLIC_BUKKIT_VALUES);
        else root.putCompound(PUBLIC_BUKKIT_VALUES, values);
        return withTag(stack, root);
    }

    // ------------------------------------------------------------------ 스택 저장 꼴

    @Override public org.domi.furnace.api.nbt.NbtCompound toNbt(ItemStack stack) { return ItemSerialization.toNbt(stack); }

    @Override public ItemStack fromNbt(org.domi.furnace.api.nbt.NbtCompound tag) { return ItemSerialization.fromNbt(tag); }

    @Override public byte[] toBytes(ItemStack stack) { return ItemSerialization.toBytes(stack); }

    @Override public ItemStack fromBytes(byte[] bytes) { return ItemSerialization.fromBytes(bytes); }

    @Override public Map<String, Object> toJson(ItemStack stack) { return ItemSerialization.toJson(stack); }

    @Override public ItemStack fromJson(Map<String, Object> json) { return ItemSerialization.fromJson(json); }
}
