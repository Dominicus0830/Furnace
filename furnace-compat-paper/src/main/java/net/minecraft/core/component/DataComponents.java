package net.minecraft.core.component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.Unbreakable;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.nms.NmsComponentWire;
import org.domi.furnace.compat.nms.RawComponentValue;

/**
 * 데이터 컴포넌트 종류 상수(Mojang 이름 shim, 일부). 값은 Furnace 아이템 컴포넌트 API 를 거쳐 읽고 쓴다(서버가 1.21.1 저장 꼴로 바꾼다).
 */
public final class DataComponents {

    private DataComponents() {}

    public static final DataComponentType<CustomData> CUSTOM_DATA = new Type<String, CustomData>("minecraft:custom_data", ItemComponent.raw("custom_data"),
            snbt -> CustomData.of(net.minecraft.nbt.CompoundTag.fromFurnace(org.domi.furnace.api.nbt.NbtCompound.parse(snbt))), d -> d.copyTag().toString());
    public static final DataComponentType<Integer> MAX_STACK_SIZE = same("minecraft:max_stack_size", ItemComponents.MAX_STACK_SIZE);
    public static final DataComponentType<Integer> MAX_DAMAGE = same("minecraft:max_damage", ItemComponents.MAX_DAMAGE);
    public static final DataComponentType<Integer> DAMAGE = same("minecraft:damage", ItemComponents.DAMAGE);
    public static final DataComponentType<Integer> REPAIR_COST = same("minecraft:repair_cost", ItemComponents.REPAIR_COST);
    public static final DataComponentType<Component> CUSTOM_NAME = new Type<>("minecraft:custom_name", ItemComponents.CUSTOM_NAME,
            Component::fromFurnace, Component::furnace);
    public static final DataComponentType<Component> ITEM_NAME = new Type<>("minecraft:item_name", ItemComponents.ITEM_NAME,
            Component::fromFurnace, Component::furnace);
    public static final DataComponentType<CustomModelData> CUSTOM_MODEL_DATA = new Type<>("minecraft:custom_model_data",
            ItemComponents.CUSTOM_MODEL_DATA, v -> new CustomModelData(v.floats(), v.flags(), v.strings(), v.colors()),
            v -> new org.domi.furnace.api.item.CustomModelData(v.floats(), v.flags(), v.strings(), v.colors()));
    public static final DataComponentType<Unbreakable> UNBREAKABLE = new Type<org.domi.furnace.api.item.Unbreakable, Unbreakable>("minecraft:unbreakable", ItemComponents.UNBREAKABLE,
            u -> new Unbreakable(u.showInTooltip()), u -> new org.domi.furnace.api.item.Unbreakable(u.showInTooltip()));
    public static final DataComponentType<ItemLore> LORE = new Type<List<Text>, ItemLore>("minecraft:lore", ItemComponents.LORE, lines -> {
        List<Component> out = new ArrayList<>(lines.size());
        for (Text t : lines) out.add(Component.fromFurnace(t));
        return new ItemLore(out);
    }, lore -> {
        List<Text> out = new ArrayList<>(lore.lines().size());
        for (Component c : lore.lines()) out.add(Component.furnace(c));
        return out;
    });

    /** 머리 아이템의 프로필(저장 꼴: 이름 문자열 하나, 또는 {@code {name, id, properties}}). */
    public static final DataComponentType<ResolvableProfile> PROFILE = new Type<String, ResolvableProfile>("minecraft:profile", ItemComponent.raw("profile"),
            snbt -> profileFromNbt(org.domi.furnace.api.nbt.Snbt.parse(snbt)), p -> org.domi.furnace.api.nbt.Snbt.write(profileToNbt(p)));

    /** 값 클래스를 두지 않은 종류(값은 {@link RawComponentValue}): 번들 내용·컨테이너·컨테이너 loot. */
    // 꾸러미·상자 내용·상자 전리품(2026-12-20): 전체 껍데기에서는 Paper 값(BundleContents·ItemContainerContents·SeededContainerLoot)을 그 코덱으로
    // 서버 저장 꼴과 주고받는다 — Paper 몸통(ItemStack.validateComponents 가 모든 아이템 코덱 읽기에서 CONTAINER 를 본다 등)이 그 값 클래스를 기대한다.
    // 값 클래스가 없는 얇은 호환 모듈에서는 저장 꼴 SNBT 값({@link RawComponentValue}).
    public static final DataComponentType<Object> BUNDLE_CONTENTS = paperValue("minecraft:bundle_contents", "net.minecraft.world.item.component.BundleContents");
    public static final DataComponentType<Object> CONTAINER = paperValue("minecraft:container", "net.minecraft.world.item.component.ItemContainerContents");
    public static final DataComponentType<Object> CONTAINER_LOOT = paperValue("minecraft:container_loot", "net.minecraft.world.item.component.SeededContainerLoot");
    // 방어구 장식(2026-12-21): Paper 값 클래스(ArmorTrim)를 그 코덱으로 저장 꼴과 주고받는다.
    public static final DataComponentType<Object> TRIM = paperValue("minecraft:trim", "net.minecraft.world.item.equipment.trim.ArmorTrim");

    private static final java.util.concurrent.ConcurrentHashMap<String, DataComponentType<?>> BY_KEY = new java.util.concurrent.ConcurrentHashMap<>();

    static {
        for (DataComponentType<?> t : new DataComponentType<?>[] {CUSTOM_DATA, MAX_STACK_SIZE, MAX_DAMAGE, DAMAGE, REPAIR_COST, CUSTOM_NAME, ITEM_NAME,
                CUSTOM_MODEL_DATA, UNBREAKABLE, LORE, PROFILE, BUNDLE_CONTENTS, CONTAINER, CONTAINER_LOOT, TRIM}) {
            BY_KEY.put(t.furnaceKey(), t);
        }
    }

    private static ResolvableProfile profileFromNbt(Object tag) {
        var v = org.domi.furnace.compat.paper.ProfileValue.fromNbt(tag);
        if (v == null) throw new IllegalArgumentException("not a profile: " + tag);
        var props = new com.mojang.authlib.properties.PropertyMap();
        for (var p : v.properties()) props.put(p.getName(), new com.mojang.authlib.properties.Property(p.getName(), p.getValue(), p.getSignature()));
        return new ResolvableProfile(java.util.Optional.ofNullable(v.name()), java.util.Optional.ofNullable(v.id()), props);
    }

    private static Object profileToNbt(ResolvableProfile p) {
        var props = new ArrayList<com.destroystokyo.paper.profile.ProfileProperty>();
        for (var x : p.properties().values()) props.add(new com.destroystokyo.paper.profile.ProfileProperty(x.name(), x.value(), x.signature()));
        return new org.domi.furnace.compat.paper.ProfileValue(p.id().orElse(null), p.name().orElse(null), props).toNbt();
    }

    /** Paper 값 클래스의 코덱(그 클래스가 없으면 null — 얇은 호환 모듈). 처음 쓸 때 찾는다(값 클래스 초기화가 이 클래스를 읽을 수 있다). */
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<com.mojang.serialization.Codec<Object>>> PAPER_CODECS =
            new java.util.concurrent.ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    private static com.mojang.serialization.Codec<Object> paperCodec(String valueClass) {
        return PAPER_CODECS.computeIfAbsent(valueClass, n -> {
            try {
                Class<?> c = Class.forName(n, true, DataComponents.class.getClassLoader());
                return java.util.Optional.of((com.mojang.serialization.Codec<Object>) c.getField("CODEC").get(null));
            } catch (ClassNotFoundException | NoSuchFieldException e) {
                return java.util.Optional.empty();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(n + ".CODEC", e);
            }
        }).orElse(null);
    }

    private static DataComponentType<Object> paperValue(String key, String valueClass) {
        return new Type<String, Object>(key, ItemComponent.raw(key), snbt -> {
            var codec = paperCodec(valueClass);
            return codec == null ? new RawComponentValue(snbt) : org.domi.furnace.compat.nms.NmsComponentCodecs.decode(codec, key, snbt);
        }, v -> v instanceof RawComponentValue r ? r.snbt() : org.domi.furnace.compat.nms.NmsComponentCodecs.encode(paperCodec(valueClass), key, v));
    }

    /**
     * 호환 모듈 전용: 그 키의 종류(값 변환이 있으면 {@link Type}, 아니면 늘 같은 {@link Raw} 객체). 서버 레지스트리에 없는 키는
     * IllegalArgumentException(바닐라 레지스트리 조회 실패와 같은 문구) — 아무 키나 영구히 쌓지 않는다.
     */
    public static DataComponentType<?> furnaceType(String key) {
        String k = key.indexOf(':') < 0 ? "minecraft:" + key : key;
        DataComponentType<?> t = BY_KEY.get(k);
        if (t == null) {
            org.domi.furnace.compat.nms.NmsDataComponentTypes.registry();   // 서버 목록의 종류를 채운다
            t = BY_KEY.get(k);
            if (t == null) throw new IllegalArgumentException("No element " + k + " in registry minecraft:data_component_type");
        }
        return t;
    }

    /**
     * 호환 모듈 전용: Paper 몸통(이 클래스의 정적 초기화 조각)이 만든 종류를 그 키에 잇는다 — 값은 받은 종류의 코덱으로 저장 꼴과 주고받는
     * {@link Type} 이다. 손 상수가 이미 있는 키는 그 상수를 돌려준다.
     */
    public static DataComponentType<?> furnaceConnect(String key, DataComponentType<?> built) {
        return BY_KEY.compute(key, (k, old) -> old instanceof Type<?, ?> ? old : Type.coded(k, built.codec()));
    }

    /** 호환 모듈 전용: 레지스트리를 만들 때 서버 목록의 키를 등록한다(상수가 아니면 값 없는 종류). */
    public static DataComponentType<?> furnaceRegister(String key) { return BY_KEY.computeIfAbsent(key, Raw::new); }

    /** 호환 모듈 전용: 값 클래스 없이 저장 꼴 SNBT 로 값을 주고받는 종류. */
    public static final class Raw implements DataComponentType<RawComponentValue> {
        private final String key;
        private final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, RawComponentValue> wire;

        Raw(String key) {
            this.key = key;
            this.wire = NmsComponentWire.codec(key, RawComponentValue::snbt, RawComponentValue::new);
        }

        @Override
        public String furnaceKey() { return key; }

        @Override
        public net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, RawComponentValue> streamCodec() { return wire; }

        @Override
        public com.mojang.serialization.Codec<RawComponentValue> codec() {
            return org.domi.furnace.compat.nms.NmsComponentCodecs.snbt(RawComponentValue::snbt, RawComponentValue::new);
        }

        @Override
        public String toString() { return key; }
    }

    private static DataComponentType<Integer> same(String key, ItemComponent<Integer> c) { return new Type<>(key, c, Function.identity(), Function.identity()); }

    /**
     * 호환 모듈 전용: Furnace 컴포넌트 키와 값 변환을 가진 종류.
     *
     * @param <F> Furnace 값 종류
     * @param <T> NMS 값 종류
     */
    public static final class Type<F, T> implements DataComponentType<T> {
        private final String key;
        private final ItemComponent<F> furnace;
        private final Function<F, T> toNms;
        private final Function<T, F> toFurnace;

        /** Paper 몸통이 만든 종류의 코덱(없으면 null — 손 종류는 SNBT 변환 코덱, 저장하지 않는 종류는 코덱 없음). */
        private final com.mojang.serialization.Codec<T> paperCodec;
        private final boolean saved;

        Type(String key, ItemComponent<F> furnace, Function<F, T> toNms, Function<T, F> toFurnace) {
            this(key, furnace, toNms, toFurnace, null, true);
        }

        private Type(String key, ItemComponent<F> furnace, Function<F, T> toNms, Function<T, F> toFurnace, com.mojang.serialization.Codec<T> paperCodec, boolean saved) {
            this.key = key;
            this.furnace = furnace;
            this.toNms = toNms;
            this.toFurnace = toFurnace;
            this.paperCodec = paperCodec;
            this.saved = saved;
        }

        /** Paper 몸통이 만든 종류: 값은 저장 꼴 SNBT 로 서버 컴포넌트와 주고받고, 변환은 그 종류의 코덱이 한다(코덱 없으면 저장하지 않는 종류). */
        static <T> Type<String, T> coded(String key, com.mojang.serialization.Codec<T> codec) {
            return new Type<>(key, ItemComponent.raw(key), snbt -> org.domi.furnace.compat.nms.NmsComponentCodecs.decode(codec, key, snbt),
                    v -> org.domi.furnace.compat.nms.NmsComponentCodecs.encode(codec, key, v), codec, codec != null);
        }

        private volatile com.mojang.serialization.Codec<T> codec;

        /** 호환 모듈 전용: Paper 몸통이 만든 종류(값 변환이 그 종류의 코덱)인가. */
        public boolean furnacePaperBuilt() { return paperCodec != null || !saved; }

        @Override
        public com.mojang.serialization.Codec<T> codec() {
            if (!saved) return null;
            if (paperCodec != null) return paperCodec;
            var c = codec;
            if (c == null) codec = c = org.domi.furnace.compat.nms.NmsComponentCodecs.snbt(this::toSnbt, this::fromSnbt);
            return c;
        }

        @Override
        public String furnaceKey() { return key; }

        private volatile net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, T> wire;

        @Override
        public net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, T> streamCodec() {
            var w = wire;
            if (w == null) {
                wire = w = NmsComponentWire.codec(key, this::toSnbt, this::fromSnbt);
            }
            return w;
        }

        /** NMS 값 → 저장 꼴 SNBT. */
        public String toSnbt(T v) {
            return org.domi.furnace.api.item.ItemSupport.get().componentSnbt(furnace, toFurnace(v));
        }

        /** 저장 꼴 SNBT → NMS 값. */
        public T fromSnbt(String snbt) {
            return toNms(new org.domi.furnace.api.item.ItemStack("minecraft:stone", 1, java.util.Map.of(key, snbt), java.util.Set.of()).get(furnace));
        }

        public ItemComponent<F> furnace() { return furnace; }

        public T toNms(F v) { return v == null ? null : toNms.apply(v); }

        public F toFurnace(T v) { return toFurnace.apply(v); }

        @Override
        public String toString() { return key; }
    }

}
