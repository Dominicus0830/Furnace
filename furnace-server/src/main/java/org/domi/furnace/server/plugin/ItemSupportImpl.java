// 아이템 컴포넌트·영속 데이터의 서버 구현. API 스택은 컴포넌트를 SNBT 로 들고 있고, 서버는 컴포넌트마다 코덱(정규 값)이 있다 —
// 읽기는 SNBT → 코덱 정규 값 → API 타입, 쓰기는 그 반대로 코덱을 거쳐 바닐라 규칙(범위·필수 필드)을 지킨다.
// 영속 데이터는 Paper 와 같은 자리(custom_data 의 PublicBukkitValues)에 둔다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import org.domi.furnace.api.item.AttributeModifiers;
import org.domi.furnace.api.item.DyedColor;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemComponentPatch;
import org.domi.furnace.api.item.ItemComponentPatchDecoding;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemEnchantments;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemSupport;
import org.domi.furnace.api.item.Marker;
import org.domi.furnace.api.item.Rarity;
import org.domi.furnace.api.item.TooltipDisplay;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.persistence.PersistentDataView;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.item.CodecException;
import org.domi.furnace.server.item.Codecs;
import org.domi.furnace.server.item.ComponentType;
import org.domi.furnace.server.item.DataComponents;
import org.domi.furnace.server.item.ItemPrototypes;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.item.Val;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

public final class ItemSupportImpl implements ItemSupport {

    public static final ItemSupportImpl INSTANCE = new ItemSupportImpl();

    static final String CUSTOM_DATA = "minecraft:custom_data";
    /** Paper 가 아이템 영속 데이터를 두는 custom_data 안의 키. */
    static final String PUBLIC_BUKKIT_VALUES = "PublicBukkitValues";

    private ItemSupportImpl() {}

    /** 정규 값 ↔ API 값. write 는 코덱이 읽는 JSON 꼴 값을 돌려준다. */
    private record Adapter<T>(Function<Object, T> read, Function<T, Object> write) {}

    private static final Map<String, Adapter<?>> ADAPTERS = new HashMap<>();

    private static <T> void add(ItemComponent<T> c, Function<Object, T> read, Function<T, Object> write) {
        ADAPTERS.put(c.id(), new Adapter<>(read, write));
    }

    private static AttributeModifiers.Display display(Object v) {
        if (v == null) return AttributeModifiers.Display.DEFAULT;
        Map<String, Object> m = Val.map(v);
        return switch (Val.string(m.get("type"))) {
            case "hidden" -> AttributeModifiers.Display.HIDDEN;
            case "override" -> new AttributeModifiers.Display.Override(Codecs.text(m.get("value")));
            default -> AttributeModifiers.Display.DEFAULT;
        };
    }

    private static void addInt(ItemComponent<Integer> c) { add(c, v -> Val.number(v).intValue(), i -> i); }

    private static void addMarker(ItemComponent<Marker> c) { add(c, v -> Marker.PRESENT, m -> new LinkedHashMap<String, Object>()); }

    /** 레코드의 목록 칸(없으면 빈 목록). */
    private static <T> List<T> each(Map<String, Object> m, String key, java.util.function.Function<Object, T> read) {
        Object v = m.get(key);
        return v == null ? List.of() : Val.list(v).stream().map(read).toList();
    }

    private static ItemEnchantments enchantments(Object v) {
        Map<String, Integer> levels = new LinkedHashMap<>();
        for (var e : Val.map(v).entrySet()) levels.put(e.getKey(), Val.number(e.getValue()).intValue());
        return new ItemEnchantments(levels);
    }

    private static Object enchantments(ItemEnchantments e) {
        return new LinkedHashMap<String, Object>(e.levels());
    }

    static {
        add(ItemComponents.CUSTOM_NAME, Codecs::text, Codecs::textValue);
        add(ItemComponents.ITEM_NAME, Codecs::text, Codecs::textValue);
        add(ItemComponents.LORE, v -> {
            List<Text> out = new ArrayList<>();
            for (Object o : Val.list(v)) out.add(Codecs.text(o));
            return out;
        }, l -> {
            List<Object> out = new ArrayList<>();
            for (Text t : l) out.add(Codecs.textValue(t));
            return out;
        });
        add(ItemComponents.RARITY, v -> Rarity.byId(Val.string(v)), Rarity::id);
        addInt(ItemComponents.MAX_STACK_SIZE);
        addInt(ItemComponents.MAX_DAMAGE);
        addInt(ItemComponents.DAMAGE);
        addInt(ItemComponents.REPAIR_COST);
        addInt(ItemComponents.MAP_COLOR);
        addInt(ItemComponents.MAP_ID);
        addInt(ItemComponents.OMINOUS_BOTTLE_AMPLIFIER);
        add(ItemComponents.CUSTOM_MODEL_DATA, v -> {
            Map<String, Object> m = Val.map(v);
            return new org.domi.furnace.api.item.CustomModelData(each(m, "floats", o -> Val.number(o).floatValue()), each(m, "flags", Val::bool),
                    each(m, "strings", Val::string), each(m, "colors", o -> Val.number(o).intValue()));
        }, d -> {
            Map<String, Object> m = new LinkedHashMap<>();
            if (!d.floats().isEmpty()) m.put("floats", d.floats());
            if (!d.flags().isEmpty()) m.put("flags", d.flags());
            if (!d.strings().isEmpty()) m.put("strings", d.strings());
            if (!d.colors().isEmpty()) m.put("colors", d.colors());
            return m;
        });
        addMarker(ItemComponents.UNBREAKABLE);
        add(ItemComponents.ENCHANTMENTS, ItemSupportImpl::enchantments, ItemSupportImpl::enchantments);
        add(ItemComponents.STORED_ENCHANTMENTS, ItemSupportImpl::enchantments, ItemSupportImpl::enchantments);
        add(ItemComponents.ENCHANTMENT_GLINT_OVERRIDE, Val::bool, b -> b);
        add(ItemComponents.DYED_COLOR, v -> new DyedColor(Val.number(v).intValue()), DyedColor::rgb);
        add(ItemComponents.ATTRIBUTE_MODIFIERS, v -> {
            List<AttributeModifiers.Entry> out = new ArrayList<>();
            for (Object o : Val.list(v)) {
                Map<String, Object> e = Val.map(o);
                Object slot = e.get("slot");
                out.add(new AttributeModifiers.Entry(Val.string(e.get("type")), Val.string(e.get("id")), Val.number(e.get("amount")).doubleValue(),
                        AttributeModifiers.Operation.byId(Val.string(e.get("operation"))), slot == null ? "any" : Val.string(slot), display(e.get("display"))));
            }
            return new AttributeModifiers(out);
        }, a -> {
            List<Object> list = new ArrayList<>();
            for (var e : a.modifiers()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("type", e.attribute());
                m.put("id", e.id());
                m.put("amount", e.amount());
                m.put("operation", e.operation().id());
                m.put("slot", e.slot());
                switch (e.display()) {
                    case AttributeModifiers.Display.Default d -> { }
                    case AttributeModifiers.Display.Hidden h -> m.put("display", Map.of("type", "hidden"));
                    case AttributeModifiers.Display.Override o -> m.put("display", Map.of("type", "override", "value", Codecs.textValue(o.text())));
                }
                list.add(m);
            }
            return list;
        });
        add(ItemComponents.TOOLTIP_DISPLAY, v -> {
            Map<String, Object> m = Val.map(v);
            return new TooltipDisplay(m.get("hide_tooltip") != null && Val.bool(m.get("hide_tooltip")),
                    new java.util.LinkedHashSet<>(each(m, "hidden_components", Val::string)));
        }, d -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("hide_tooltip", d.hideTooltip());
            m.put("hidden_components", new ArrayList<Object>(d.hiddenComponents()));
            return m;
        });
        add(ItemComponents.DAMAGE_RESISTANT, v -> Val.string(Val.map(v).get("types")), s -> Map.of("types", s));
        addMarker(ItemComponents.INTANGIBLE_PROJECTILE);
        add(ItemComponents.LOCK, v -> {
            String name = org.domi.furnace.server.item.LockCode.keyName(v);
            return name == null ? "" : name;
        }, s -> org.domi.furnace.server.item.LockCode.named(s).predicate());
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

    // ------------------------------------------------------------------ 컴포넌트

    private static ComponentType type(ItemComponent<?> c) {
        ComponentType t = DataComponents.byName(c.id());
        if (t == null) throw new IllegalArgumentException("unknown component: " + c.id());
        return t;
    }

    @SuppressWarnings("unchecked")
    private static <T> Adapter<T> adapter(ItemComponent<T> c) {
        Adapter<?> a = ADAPTERS.get(c.id());
        if (a == null) throw new IllegalArgumentException("this component has no typed value support: " + c.id() + " - use ItemComponent.raw");
        return (Adapter<T>) a;
    }

    private static IllegalArgumentException bad(ItemComponent<?> c, RuntimeException e) {
        return new IllegalArgumentException(c.id() + " value does not satisfy the rules: " + e.getMessage(), e);
    }

    /** 스택에 붙은 값(정규), 없으면 아이템 기본값, 지워졌으면 null. */
    private static Object effective(ItemStack s, ComponentType t) {
        if (s.removedComponents().contains(t.name())) return null;
        String snbt = s.components().get(t.name());
        if (snbt == null) return ItemPrototypes.defaultValue(s.type(), t.name());
        if (t.isTransient()) return Snbt.parse(snbt);
        Object known = org.domi.furnace.server.item.ComponentPatch.knownValue(s.components(), s.removedComponents(), t.name());
        return known != null ? known : t.normalize(Snbt.parse(snbt));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(ItemStack stack, ItemComponent<T> component) {
        ComponentType t = type(component);
        try {
            Object v = effective(stack, t);
            if (v == null) return null;
            if (component.isRaw()) {
                if (t.isTransient()) throw new IllegalArgumentException(t.name() + " is a transient component and cannot be read as a string");
                String known = org.domi.furnace.server.item.ComponentPatch.knownSnbt(stack.components(), stack.removedComponents(), t.name());
                return (T) (known != null ? known : Snbt.write(t.persistent().toNbt(v)));
            }
            return adapter(component).read().apply(v);
        } catch (CodecException | ClassCastException e) {
            throw bad(component, e);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> ItemStack set(ItemStack stack, ItemComponent<T> component, T value) {
        ComponentType t = type(component);
        if (t.isTransient()) throw new IllegalArgumentException(t.name() + " is a transient component");
        Object norm;
        try {
            Object in = component.isRaw() ? Snbt.parse((String) value) : adapter(component).write().apply(value);
            norm = t.normalize(in);
        } catch (CodecException | ClassCastException e) {
            throw bad(component, e);
        }
        Object def = ItemPrototypes.defaultValue(stack.type(), t.name());
        if (def != null && t.same(norm, def)) return stripped(stack, t.name());
        return stack.withComponent(t.name(), Snbt.write(t.persistent().toNbt(norm)));
    }

    @Override
    public ItemStack remove(ItemStack stack, ItemComponent<?> component) {
        ComponentType t = type(component);
        if (ItemPrototypes.defaultValue(stack.type(), t.name()) != null) return stack.withoutComponent(t.name());
        return stripped(stack, t.name());
    }

    /** 패치에서 그 컴포넌트의 흔적(값·지움 표시)을 모두 뗀다. */
    private static ItemStack stripped(ItemStack s, String id) {
        if (!s.components().containsKey(id) && !s.removedComponents().contains(id)) return s;
        TreeMap<String, String> m = new TreeMap<>(s.components());
        m.remove(id);
        TreeSet<String> r = new TreeSet<>(s.removedComponents());
        r.remove(id);
        return new ItemStack(s.type(), s.amount(), m, r);
    }

    @Override
    public Set<String> defaultComponentIds(String itemType) { return java.util.Collections.unmodifiableSet(ItemPrototypes.defaults(itemType).keySet()); }

    // ------------------------------------------------------------------ 패치 저장 꼴(DataComponentPatch.CODEC)

    @Override
    public org.domi.furnace.api.nbt.NbtCompound encodeComponentPatch(Map<String, String> components, Set<String> removed) {
        try {
            return ApiNbt.toApi(org.domi.furnace.server.item.ComponentPatch.fromApi(components, removed).toNbt());
        } catch (CodecException | org.domi.furnace.api.nbt.SnbtParseException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> encodeComponentPatchValues(Map<String, String> components, Set<String> removed) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> tree = (Map<String, Object>) jsonTree(org.domi.furnace.server.item.ComponentPatch.fromApi(components, removed).toCodecMap());
            return tree;
        } catch (CodecException | org.domi.furnace.api.nbt.SnbtParseException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    /** 정규 값 → 플러그인 API 가 줄 수 있는 JSON 꼴 값(맵·리스트·문자열·참거짓·수, NBT 로 저장되는 부분은 API NBT). */
    private static Object jsonTree(Object v) {
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (var e : m.entrySet()) out.put((String) e.getKey(), jsonTree(e.getValue()));
            return out;
        }
        if (v instanceof java.util.List<?> l) {
            java.util.List<Object> out = new java.util.ArrayList<>(l.size());
            for (Object o : l) out.add(jsonTree(o));
            return out;
        }
        if (v instanceof String || v instanceof Boolean || v instanceof Number) return v;
        if (v instanceof NbtCompound || v instanceof org.domi.furnace.server.net.io.nbt.NbtList || v instanceof org.domi.furnace.server.net.io.nbt.NbtArray
                || v instanceof byte[] || v instanceof int[] || v instanceof long[]) {
            return ApiNbt.toApiValue(v);
        }
        throw new IllegalStateException("Unsupported component value: " + v.getClass().getName());
    }

    @Override
    public ItemComponentPatchDecoding decodeComponentPatchPartial(org.domi.furnace.api.nbt.NbtCompound nbt) {
        var partial = org.domi.furnace.server.item.ComponentPatch.fromCodecPartial(ApiNbt.toServer(nbt));
        Map<String, String> set = new LinkedHashMap<>();
        Set<String> gone = new java.util.LinkedHashSet<>();
        for (var e : partial.patch().entries().entrySet()) {
            if (e.getValue() == null) gone.add(e.getKey());
            else set.put(e.getKey(), Snbt.write(DataComponents.require(e.getKey()).persistent().toNbt(e.getValue())));
        }
        return new ItemComponentPatchDecoding(new ItemComponentPatch(set, gone), partial.errors(), partial.failedKeys());
    }

    @Override
    public <T> String componentSnbt(ItemComponent<T> component, T value) {
        ComponentType t = type(component);
        if (t.isTransient()) throw new IllegalArgumentException(t.name() + " is a transient component");
        try {
            Object in = component.isRaw() ? Snbt.parse((String) value) : adapter(component).write().apply(value);
            return Snbt.write(t.persistent().toNbt(t.normalize(in)));
        } catch (CodecException | ClassCastException e) {
            throw bad(component, e);
        }
    }

    @Override
    public byte[] encodeComponentValue(String component, String snbt) {
        io.netty.buffer.ByteBuf out = io.netty.buffer.Unpooled.buffer();
        try {
            ComponentType t = DataComponents.require(component);
            t.network().write(out, t.normalize(Snbt.parse(snbt)));
            byte[] b = new byte[out.readableBytes()];
            out.readBytes(b);
            return b;
        } catch (CodecException | org.domi.furnace.api.nbt.SnbtParseException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        } finally {
            out.release();
        }
    }

    @Override
    public org.domi.furnace.api.item.ItemComponentWireValue decodeComponentValue(String component, java.nio.ByteBuffer bytes) {
        io.netty.buffer.ByteBuf in = io.netty.buffer.Unpooled.wrappedBuffer(bytes.slice());
        try {
            ComponentType t = DataComponents.require(component);
            Object v = t.network().read(in);
            Object nbt = t.isTransient() ? v : t.persistent().toNbt(v);
            return new org.domi.furnace.api.item.ItemComponentWireValue(Snbt.write(nbt), in.readerIndex());
        } catch (CodecException | IndexOutOfBoundsException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        } finally {
            in.release();
        }
    }

    @Override
    public ItemStack applyComponentPatch(ItemStack stack, ItemComponentPatch patch) {
        ItemStack out = stack;
        for (var e : patch.set().entrySet()) out = set(out, ItemComponent.raw(e.getKey()), e.getValue());
        for (String id : patch.removed()) out = remove(out, ItemComponent.raw(id));
        return out;
    }

    // ------------------------------------------------------------------ 영속 데이터

    /** 스택의 custom_data(없으면 새 빈 compound). 값이 compound 가 아니면 비어 있는 것으로 본다. */
    private static NbtCompound customData(ItemStack s) {
        String snbt = s.components().get(CUSTOM_DATA);
        if (snbt == null) return new NbtCompound();
        return Snbt.parse(snbt) instanceof NbtCompound c ? c : new NbtCompound();
    }

    @Override
    public PersistentDataView persistentData(ItemStack stack) {
        NbtCompound root = customData(stack);
        return NbtPersistentData.snapshot(root.tags().get(PUBLIC_BUKKIT_VALUES) instanceof NbtCompound c ? c : null);
    }

    @Override
    public ItemStack editPersistentData(ItemStack stack, Consumer<PersistentDataContainer> edit) {
        NbtCompound root = customData(stack);
        NbtCompound values = root.tags().get(PUBLIC_BUKKIT_VALUES) instanceof NbtCompound c ? c.copy() : new NbtCompound();
        String before = Snbt.write(values);
        edit.accept(new NbtPersistentData(values, false));
        if (Snbt.write(values).equals(before)) return stack;
        if (values.tags().isEmpty()) root.tags().remove(PUBLIC_BUKKIT_VALUES);
        else root.tags().put(PUBLIC_BUKKIT_VALUES, values);
        if (root.tags().isEmpty()) return stripped(stack, CUSTOM_DATA);
        return stack.withComponent(CUSTOM_DATA, Snbt.write(root));
    }

    // ------------------------------------------------------------------ 스택 저장 꼴

    @Override public org.domi.furnace.api.nbt.NbtCompound toNbt(ItemStack stack) { return ItemSerialization.toNbt(stack); }

    @Override public ItemStack fromNbt(org.domi.furnace.api.nbt.NbtCompound tag) { return ItemSerialization.fromNbt(tag); }

    @Override public byte[] toBytes(ItemStack stack) { return ItemSerialization.toBytes(stack); }

    @Override public ItemStack fromBytes(byte[] bytes) { return ItemSerialization.fromBytes(bytes); }

    @Override public Map<String, Object> toJson(ItemStack stack) { return ItemSerialization.toJson(stack); }

    @Override public ItemStack fromJson(Map<String, Object> json) { return ItemSerialization.fromJson(json); }
}
