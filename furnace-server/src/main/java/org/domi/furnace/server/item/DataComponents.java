// 바닐라 데이터 컴포넌트 전부(DataComponents) — 레지스트리 순서 = 네트워크 id.
// 각 종류의 저장 코덱·네트워크 코덱은 바닐라 레코드 코덱과 같은 필드 이름·기본값·생략 규칙을 따른다.
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;

import static org.domi.furnace.server.item.NCodec.f;
import static org.domi.furnace.server.item.NCodec.fDef;
import static org.domi.furnace.server.item.NCodec.fOpt;
import static org.domi.furnace.server.item.PCodec.opt;
import static org.domi.furnace.server.item.PCodec.optEmpty;
import static org.domi.furnace.server.item.PCodec.record;
import static org.domi.furnace.server.item.PCodec.req;

@VanillaPort("net.minecraft.core.component.DataComponents")
public final class DataComponents {
    private DataComponents() {}

    private static final List<ComponentType> ALL = new ArrayList<>();
    private static final Map<String, ComponentType> BY_NAME = new HashMap<>();
    private static final Map<ComponentType, Integer> IDS = new HashMap<>();

    private static ComponentType reg(String name, PCodec persistent, NCodec network) {
        ComponentType t = new ComponentType("minecraft:" + name, persistent, network);
        IDS.put(t, ALL.size());
        ALL.add(t);
        BY_NAME.put(t.name(), t);
        return t;
    }

    public static ComponentType byName(String name) {
        ComponentType t = BY_NAME.get(name);
        if (t == null && name.indexOf(':') < 0) t = BY_NAME.get("minecraft:" + name);
        return t;
    }

    public static ComponentType require(String name) {
        ComponentType t = byName(name);
        if (t == null) throw new CodecException("No element " + name + " in registry minecraft:data_component_type");
        return t;
    }

    public static int networkId(ComponentType t) { return IDS.get(t); }

    public static ComponentType byNetworkId(int id) {
        if (id < 0 || id >= ALL.size()) throw new CodecException("Unknown data component type id: " + id);
        return ALL.get(id);
    }

    public static int count() { return ALL.size(); }

    public static List<ComponentType> all() { return List.copyOf(ALL); }

    // ------------------------------------------------------------------ 공통 조각

    private static final PCodec TEXT = Codecs.TEXT_TREE;

    /** ItemEnchantments: {인챈트: 1..255}. */
    private static final PCodec ENCHANTMENTS = PCodec.map(PCodec.registryId("minecraft:enchantment"), PCodec.intRange(1, 255));
    private static final NCodec ENCHANTMENTS_STREAM = NCodec.map(NCodec.registryId("minecraft:enchantment"), NCodec.VAR_INT, Integer.MAX_VALUE);

    /** 툴팁에서 감추기(TooltipDisplay): 통째로 감추거나 컴포넌트마다 감춘다. */
    private static final PCodec TOOLTIP_DISPLAY = record(opt("hide_tooltip", PCodec.BOOL, false),
            opt("hidden_components", new PCodec() {
                public Object normalize(Object in) { return require((String) PCodec.RESOURCE_LOCATION.normalize(in)).name(); }
                public Object toNbt(Object v) { return v; }
            }.listOf().post(DataComponents::distinct), List.of()));
    private static final NCodec TOOLTIP_DISPLAY_STREAM = NCodec.record(fDef("hide_tooltip", NCodec.BOOL, false),
            fDef("hidden_components", NCodec.VAR_INT.map(id -> byNetworkId((Integer) id).name(), n -> networkId(require((String) n)))
                    .listOf().map(DataComponents::distinct, v -> v), List.of()));

    private static Object distinct(Object list) { return new ArrayList<>(new java.util.LinkedHashSet<>(Val.list(list))); }

    // 블록 술어(AdventureModePredicate)
    private static final PCodec VALUE_MATCHER = new PCodec() {
        private final PCodec ranged = record(optEmpty("min", PCodec.STRING), optEmpty("max", PCodec.STRING));
        public Object normalize(Object in) { return in instanceof String s ? s : ranged.normalize(in); }
        public Object toNbt(Object v) { return v instanceof String s ? s : ranged.toNbt(v); }
    };
    private static final PCodec STATE_PROPERTIES = PCodec.map(PCodec.STRING, VALUE_MATCHER);
    /** NbtPredicate: TagParser.LENIENT_CODEC — SNBT 문자열(쓸 때 이 꼴)이나 compound. 정규 값은 NbtCompound. */
    private static final PCodec NBT_PREDICATE = new PCodec() {
        public Object normalize(Object in) { return PCodec.COMPOUND.normalize(in); }
        public Object toNbt(Object v) { return Snbt.write(v); }
    };
    private static final PCodec BLOCK_PREDICATE = PCodec.lazy(() -> record(optEmpty("blocks", Codecs.holderSet("minecraft:block")),
            optEmpty("state", STATE_PROPERTIES), optEmpty("nbt", NBT_PREDICATE),
            opt("components", ItemPredicates.EXACT_COMPONENTS, Map.of()), opt("predicates", ItemPredicates.PARTIAL_COMPONENTS, Map.of())));
    /** ExtraCodecs.compactListCodec(블록 술어, 비지 않은 리스트): 하나면 그 술어만, 아니면 리스트. */
    private static final PCodec ADVENTURE_PREDICATE = new PCodec() {
        private final PCodec list = BLOCK_PREDICATE.listOf().validate(v -> !((List<?>) v).isEmpty(), v -> "List must have contents");
        public Object normalize(Object in) { return Val.isList(in) ? compact(list.normalize(in)) : BLOCK_PREDICATE.normalize(in); }
        public Object toNbt(Object v) { return Val.isList(v) ? list.toNbt(v) : BLOCK_PREDICATE.toNbt(v); }
    };

    private static Object compact(Object list) { return ((List<?>) list).size() == 1 ? ((List<?>) list).get(0) : list; }

    private static final NCodec VALUE_MATCHER_STREAM = new NCodec() {
        private final NCodec ranged = NCodec.record(fOpt("min", NCodec.STRING), fOpt("max", NCodec.STRING));
        public Object read(io.netty.buffer.ByteBuf buf) { return buf.readBoolean() ? NCodec.STRING.read(buf) : ranged.read(buf); }
        public void write(io.netty.buffer.ByteBuf buf, Object v) {
            buf.writeBoolean(v instanceof String);
            if (v instanceof String) NCodec.STRING.write(buf, v);
            else ranged.write(buf, v);
        }
    };
    private static final NCodec STATE_PROPERTIES_STREAM = new NCodec() {
        public Object read(io.netty.buffer.ByteBuf buf) {
            int n = org.domi.furnace.server.net.io.Types.readVarInt(buf);
            Map<String, Object> m = new LinkedHashMap<>();
            for (int k = 0; k < n; k++) {
                String name = (String) NCodec.STRING.read(buf);
                m.put(name, VALUE_MATCHER_STREAM.read(buf));
            }
            return m;
        }
        public void write(io.netty.buffer.ByteBuf buf, Object v) {
            Map<String, Object> m = Val.map(v);
            org.domi.furnace.server.net.io.Types.writeVarInt(buf, m.size());
            for (var e : m.entrySet()) {
                NCodec.STRING.write(buf, e.getKey());
                VALUE_MATCHER_STREAM.write(buf, e.getValue());
            }
        }
    };
    /** DataComponentExactPredicate: (종류 번호, 값) 리스트. */
    private static final NCodec EXACT_COMPONENTS_STREAM = new NCodec() {
        public Object read(io.netty.buffer.ByteBuf buf) {
            int n = org.domi.furnace.server.net.io.Types.readVarInt(buf);
            Map<String, Object> m = new LinkedHashMap<>();
            for (int k = 0; k < n; k++) {
                ComponentType t = byNetworkId(org.domi.furnace.server.net.io.Types.readVarInt(buf));
                m.put(t.name(), t.network().read(buf));
            }
            return m;
        }
        public void write(io.netty.buffer.ByteBuf buf, Object v) {
            Map<String, Object> m = Val.map(v);
            org.domi.furnace.server.net.io.Types.writeVarInt(buf, m.size());
            for (var e : m.entrySet()) {
                ComponentType t = require(e.getKey());
                org.domi.furnace.server.net.io.Types.writeVarInt(buf, networkId(t));
                t.network().write(buf, e.getValue());
            }
        }
    };
    /** DataComponentPredicate.STREAM_CODEC: (술어 종류 번호, 술어 NBT) 리스트, 많아야 64개. */
    private static final NCodec PARTIAL_COMPONENTS_STREAM = new NCodec() {
        public Object read(io.netty.buffer.ByteBuf buf) {
            int n = org.domi.furnace.server.net.io.Types.readVarInt(buf);
            if (n > 64) throw new CodecException(n + " elements exceeded max size of: 64");
            Map<String, Object> m = new LinkedHashMap<>();
            for (int k = 0; k < n; k++) {
                String type = (String) NCodec.enumById(ItemPredicates.SUB_PREDICATE_TYPES).read(buf);
                Object tag = NbtVals.readNetwork(buf);
                if (tag == null) throw new CodecException("Missing component predicate value");
                m.put(type, tag);
            }
            return ItemPredicates.PARTIAL_COMPONENTS.normalize(m);
        }
        public void write(io.netty.buffer.ByteBuf buf, Object v) {
            var c = (org.domi.furnace.server.net.io.nbt.NbtCompound) ItemPredicates.PARTIAL_COMPONENTS.toNbt(v);
            org.domi.furnace.server.net.io.Types.writeVarInt(buf, c.tags().size());
            for (var e : c.tags().entrySet()) {
                NCodec.enumById(ItemPredicates.SUB_PREDICATE_TYPES).write(buf, e.getKey());
                NbtVals.writeNetwork(buf, e.getValue());
            }
        }
    };
    private static final NCodec BLOCK_PREDICATE_STREAM = NCodec.record(fOpt("blocks", NCodec.holderSet("minecraft:block")),
            fOpt("state", STATE_PROPERTIES_STREAM), fOpt("nbt", NCodec.COMPOUND),
            fDef("components", EXACT_COMPONENTS_STREAM, Map.of()), fDef("predicates", PARTIAL_COMPONENTS_STREAM, Map.of()));
    private static final NCodec ADVENTURE_PREDICATE_STREAM = BLOCK_PREDICATE_STREAM.listOf()
            .map(DataComponents::compact, v -> Val.isList(v) ? v : List.of(v));

    // 속성 변경치
    private static final List<String> OPERATIONS = List.of("add_value", "add_multiplied_base", "add_multiplied_total");
    private static final List<String> SLOT_GROUPS = List.of("any", "mainhand", "offhand", "hand", "feet", "legs", "chest", "head", "armor", "body", "saddle");
    /** 속성 줄을 툴팁에 어떻게 보일지: 그대로, 감춤, 다른 글로. */
    private static final List<String> DISPLAY_TYPES = List.of("default", "hidden", "override");
    private static final PCodec ATTRIBUTE_ENTRY = record(req("type", PCodec.registryId("minecraft:attribute")),
            req("id", PCodec.RESOURCE_LOCATION), req("amount", PCodec.DOUBLE), req("operation", PCodec.enumByName(OPERATIONS)),
            opt("slot", PCodec.enumByName(SLOT_GROUPS), "any"), opt("display", new PCodec() {
                public Object normalize(Object in) {
                    Map<String, Object> m = Val.map(in);
                    Object type = m.get("type");
                    if (type == null) throw new CodecException("Input does not contain a key [type]: MapLike[" + Val.describe(m) + "]");
                    type = PCodec.enumByName(DISPLAY_TYPES).normalize(type);
                    if (!type.equals("override")) return new LinkedHashMap<>(Map.of("type", type));
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("value", record(req("value", TEXT)).normalize(m) instanceof Map<?, ?> v ? v.get("value") : null);
                    out.put("type", type);
                    return out;
                }
                public Object toNbt(Object v) {
                    Map<String, Object> m = Val.map(v);
                    var c = new org.domi.furnace.server.net.io.nbt.NbtCompound();
                    if (m.get("value") != null) c.put("value", TEXT.toNbt(m.get("value")));
                    c.putString("type", (String) m.get("type"));
                    return c;
                }
            }, Map.of("type", "default")));
    private static final PCodec ATTRIBUTE_MODIFIERS = ATTRIBUTE_ENTRY.listOf();
    private static final NCodec ATTRIBUTE_ENTRY_STREAM = NCodec.record(f("type", NCodec.registryId("minecraft:attribute")),
            f("id", NCodec.RESOURCE_LOCATION), f("amount", NCodec.DOUBLE), f("operation", NCodec.enumById(OPERATIONS)),
            fDef("slot", NCodec.enumById(SLOT_GROUPS), "any"), fDef("display", new NCodec() {
                public Object read(io.netty.buffer.ByteBuf buf) {
                    Object type = NCodec.enumById(DISPLAY_TYPES).read(buf);
                    Map<String, Object> out = new LinkedHashMap<>();
                    if (type.equals("override")) out.put("value", NCodec.TEXT.read(buf));
                    out.put("type", type);
                    return out;
                }
                public void write(io.netty.buffer.ByteBuf buf, Object v) {
                    Map<String, Object> m = Val.map(v);
                    NCodec.enumById(DISPLAY_TYPES).write(buf, m.get("type"));
                    if (m.get("type").equals("override")) NCodec.TEXT.write(buf, m.get("value"));
                }
            }, Map.of("type", "default")));
    private static final NCodec ATTRIBUTE_MODIFIERS_STREAM = ATTRIBUTE_ENTRY_STREAM.listOf();

    // 상태 효과
    /** MobEffectInstance.Details — 숨은 효과는 같은 모양으로 재귀. show_icon 은 없으면 show_particles 와 같고, 쓸 때는 항상 쓴다. */
    private static final PCodec EFFECT_DETAILS = PCodec.lazy(() -> new PCodec() {
        private final PCodec base = record(opt("amplifier", Codecs.UNSIGNED_BYTE, 0), opt("duration", PCodec.INT, 0),
                opt("ambient", PCodec.BOOL, false), opt("show_particles", PCodec.BOOL, true), optEmpty("show_icon", PCodec.BOOL),
                optEmpty("hidden_effect", DataComponents.EFFECT_DETAILS));
        @SuppressWarnings("unchecked")
        public Object normalize(Object in) {
            Map<String, Object> m = (Map<String, Object>) base.normalize(in);
            if (!m.containsKey("show_icon")) {
                Map<String, Object> out = new LinkedHashMap<>();
                for (var e : m.entrySet()) {
                    if (e.getKey().equals("hidden_effect")) out.put("show_icon", PCodec.get(m, "show_particles", true));
                    out.put(e.getKey(), e.getValue());
                }
                if (!out.containsKey("show_icon")) out.put("show_icon", PCodec.get(m, "show_particles", true));
                return out;
            }
            return m;
        }
        public Object toNbt(Object v) { return base.toNbt(v); }
    });
    private static final PCodec EFFECT_INSTANCE = new PCodec() {
        public Object normalize(Object in) {
            Map<String, Object> m = Val.map(in);
            if (m.get("id") == null) throw new CodecException("No key id in MapLike[" + Val.describe(m) + "]");
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", PCodec.registryId("minecraft:mob_effect").normalize(m.get("id")));
            out.putAll(Val.map(EFFECT_DETAILS.normalize(m)));
            return out;
        }
        public Object toNbt(Object v) {
            Map<String, Object> m = Val.map(v);
            org.domi.furnace.server.net.io.nbt.NbtCompound c = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            c.putString("id", (String) m.get("id"));
            Map<String, Object> details = new LinkedHashMap<>(m);
            details.remove("id");
            c.tags().putAll(((org.domi.furnace.server.net.io.nbt.NbtCompound) EFFECT_DETAILS.toNbt(details)).tags());
            return c;
        }
    };
    private static final NCodec EFFECT_DETAILS_STREAM = NCodec.lazy(() -> NCodec.record(fDef("amplifier", NCodec.VAR_INT, 0),
            fDef("duration", NCodec.VAR_INT, 0), fDef("ambient", NCodec.BOOL, false), fDef("show_particles", NCodec.BOOL, true),
            f("show_icon", NCodec.BOOL), fOpt("hidden_effect", DataComponents.EFFECT_DETAILS_STREAM)));
    private static final NCodec EFFECT_INSTANCE_STREAM = new NCodec() {
        public Object read(io.netty.buffer.ByteBuf buf) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", NCodec.registryId("minecraft:mob_effect").read(buf));
            out.putAll(Val.map(EFFECT_DETAILS_STREAM.read(buf)));
            return out;
        }
        public void write(io.netty.buffer.ByteBuf buf, Object v) {
            Map<String, Object> m = Val.map(v);
            NCodec.registryId("minecraft:mob_effect").write(buf, m.get("id"));
            EFFECT_DETAILS_STREAM.write(buf, m);
        }
    };

    private static Object stripHidden(Object effect) {
        Map<String, Object> m = Val.map(effect);
        if (!m.containsKey("hidden_effect")) return effect;
        Map<String, Object> out = new LinkedHashMap<>(m);
        out.remove("hidden_effect");
        return out;
    }

    private static final PCodec FOOD = record(req("nutrition", PCodec.NON_NEGATIVE_INT), req("saturation", PCodec.FLOAT),
            opt("can_always_eat", PCodec.BOOL, false));
    private static final NCodec FOOD_STREAM = NCodec.record(f("nutrition", NCodec.VAR_INT), f("saturation", NCodec.FLOAT),
            fDef("can_always_eat", NCodec.BOOL, false));

    // 먹고 마신 뒤의 효과(ConsumeEffect: type 으로 갈리는 레코드, 레지스트리 순서 = 네트워크 id)
    private static final List<String> CONSUME_EFFECT_TYPES = List.of("minecraft:apply_effects", "minecraft:remove_effects",
            "minecraft:clear_all_effects", "minecraft:teleport_randomly", "minecraft:play_sound");
    private static final Map<String, PCodec> CONSUME_EFFECT_FIELDS = Map.of(
            "minecraft:apply_effects", record(req("effects", EFFECT_INSTANCE.listOf()), opt("probability", PCodec.floatRange(0f, 1f, null), 1.0f)),
            "minecraft:remove_effects", record(req("effects", Codecs.holderSet("minecraft:mob_effect"))),
            "minecraft:clear_all_effects", record(),
            "minecraft:teleport_randomly", record(opt("diameter", PCodec.POSITIVE_FLOAT, 16.0f)),
            "minecraft:play_sound", record(req("sound", Codecs.SOUND_EVENT)));
    private static final Map<String, NCodec> CONSUME_EFFECT_STREAMS = Map.of(
            "minecraft:apply_effects", NCodec.record(f("effects", EFFECT_INSTANCE_STREAM.listOf()), fDef("probability", NCodec.FLOAT, 1.0f)),
            "minecraft:remove_effects", NCodec.record(f("effects", NCodec.holderSet("minecraft:mob_effect"))),
            "minecraft:clear_all_effects", NCodec.record(),
            "minecraft:teleport_randomly", NCodec.record(fDef("diameter", NCodec.FLOAT, 16.0f)),
            "minecraft:play_sound", NCodec.record(f("sound", Codecs.SOUND_EVENT_STREAM)));

    private static Map<String, Object> typed(String type, Object fields) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", type);
        out.putAll(Val.map(fields));
        return out;
    }

    private static final PCodec CONSUME_EFFECT = new PCodec() {
        public Object normalize(Object in) {
            Map<String, Object> m = Val.map(in);
            if (!(m.get("type") instanceof String t)) throw new CodecException("Input does not contain a key [type]: MapLike[" + Val.describe(m) + "]");
            String type = t.indexOf(':') < 0 ? "minecraft:" + t : t;
            PCodec fields = CONSUME_EFFECT_FIELDS.get(type);
            if (fields == null) throw new CodecException("Unknown registry key in ResourceKey[minecraft:root / minecraft:consume_effect_type]: " + type);
            return typed(type, fields.normalize(in));
        }
        public Object toNbt(Object v) {
            Map<String, Object> m = new LinkedHashMap<>(Val.map(v));
            String type = (String) m.remove("type");
            var c = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            c.putString("type", type);
            c.tags().putAll(((org.domi.furnace.server.net.io.nbt.NbtCompound) CONSUME_EFFECT_FIELDS.get(type).toNbt(m)).tags());
            return c;
        }
    };
    private static final NCodec CONSUME_EFFECT_STREAM = new NCodec() {
        public Object read(io.netty.buffer.ByteBuf buf) {
            String type = (String) NCodec.enumById(CONSUME_EFFECT_TYPES).read(buf);
            return typed(type, CONSUME_EFFECT_STREAMS.get(type).read(buf));
        }
        public void write(io.netty.buffer.ByteBuf buf, Object v) {
            String type = (String) Val.map(v).get("type");
            NCodec.enumById(CONSUME_EFFECT_TYPES).write(buf, type);
            CONSUME_EFFECT_STREAMS.get(type).write(buf, v);
        }
    };

    private static final List<String> USE_ANIMATIONS = List.of("none", "eat", "drink", "block", "bow", "spear", "crossbow", "spyglass", "toot_horn", "brush", "bundle");
    private static final PCodec CONSUMABLE = record(opt("consume_seconds", PCodec.NON_NEGATIVE_FLOAT, 1.6f),
            opt("animation", PCodec.enumByName(USE_ANIMATIONS), "eat"), opt("sound", Codecs.SOUND_EVENT, "minecraft:entity.generic.eat"),
            opt("has_consume_particles", PCodec.BOOL, true), opt("on_consume_effects", CONSUME_EFFECT.listOf(), List.of()));
    private static final NCodec CONSUMABLE_STREAM = NCodec.record(fDef("consume_seconds", NCodec.FLOAT, 1.6f),
            fDef("animation", NCodec.enumById(USE_ANIMATIONS), "eat"), fDef("sound", Codecs.SOUND_EVENT_STREAM, "minecraft:entity.generic.eat"),
            fDef("has_consume_particles", NCodec.BOOL, true), fDef("on_consume_effects", CONSUME_EFFECT_STREAM.listOf(), List.of()));

    /** TagKey.hashedCodec: 저장은 "#태그", 네트워크는 태그 이름. 정규 값은 "#태그". */
    private static final PCodec HASHED_TAG = PCodec.STRING.validate(v -> ((String) v).startsWith("#"), v -> "Not a tag id")
            .post(v -> "#" + PCodec.RESOURCE_LOCATION.normalize(((String) v).substring(1)));
    private static final NCodec HASHED_TAG_STREAM = NCodec.RESOURCE_LOCATION.map(v -> "#" + v, v -> ((String) v).substring(1));
    private static final PCodec DAMAGE_RESISTANT = record(req("types", HASHED_TAG));
    private static final NCodec DAMAGE_RESISTANT_STREAM = NCodec.record(f("types", HASHED_TAG_STREAM));

    // 무기·막기
    private static final PCodec WEAPON = record(opt("item_damage_per_attack", PCodec.NON_NEGATIVE_INT, 1),
            opt("disable_blocking_for_seconds", PCodec.NON_NEGATIVE_FLOAT, 0.0f));
    private static final NCodec WEAPON_STREAM = NCodec.record(fDef("item_damage_per_attack", NCodec.VAR_INT, 1),
            fDef("disable_blocking_for_seconds", NCodec.FLOAT, 0.0f));
    private static final List<Object> DEFAULT_REDUCTIONS = List.of(Map.of("base", 0.0f, "factor", 1.0f));
    private static final Map<String, Object> DEFAULT_ITEM_DAMAGE = Map.of("threshold", 1.0f, "base", 0.0f, "factor", 1.0f);
    private static final PCodec BLOCKS_ATTACKS = record(opt("block_delay_seconds", PCodec.NON_NEGATIVE_FLOAT, 0.0f),
            opt("disable_cooldown_scale", PCodec.NON_NEGATIVE_FLOAT, 1.0f),
            opt("damage_reductions", record(opt("horizontal_blocking_angle", PCodec.POSITIVE_FLOAT, 90.0f),
                    optEmpty("type", Codecs.holderSet("minecraft:damage_type")), req("base", PCodec.FLOAT), req("factor", PCodec.FLOAT)).listOf(), DEFAULT_REDUCTIONS),
            opt("item_damage", record(req("threshold", PCodec.NON_NEGATIVE_FLOAT), req("base", PCodec.FLOAT), req("factor", PCodec.FLOAT)), DEFAULT_ITEM_DAMAGE),
            optEmpty("bypassed_by", HASHED_TAG), optEmpty("block_sound", Codecs.SOUND_EVENT), optEmpty("disabled_sound", Codecs.SOUND_EVENT));
    private static final NCodec BLOCKS_ATTACKS_STREAM = NCodec.record(fDef("block_delay_seconds", NCodec.FLOAT, 0.0f),
            fDef("disable_cooldown_scale", NCodec.FLOAT, 1.0f),
            fDef("damage_reductions", NCodec.record(fDef("horizontal_blocking_angle", NCodec.FLOAT, 90.0f),
                    fOpt("type", NCodec.holderSet("minecraft:damage_type")), f("base", NCodec.FLOAT), f("factor", NCodec.FLOAT)).listOf(), DEFAULT_REDUCTIONS),
            fDef("item_damage", NCodec.record(f("threshold", NCodec.FLOAT), f("base", NCodec.FLOAT), f("factor", NCodec.FLOAT)), DEFAULT_ITEM_DAMAGE),
            fOpt("bypassed_by", HASHED_TAG_STREAM), fOpt("block_sound", Codecs.SOUND_EVENT_STREAM), fOpt("disabled_sound", Codecs.SOUND_EVENT_STREAM));

    // 모델 값
    /** RGB_COLOR_CODEC: 수 하나, 또는 0~1 실수 셋(불투명 색). */
    static final PCodec RGB_COLOR = PCodec.alternative(PCodec.INT, PCodec.list(PCodec.FLOAT, 3, 3), v -> {
        List<Object> c = Val.list(v);
        return 0xFF000000 | channel(c.get(0)) << 16 | channel(c.get(1)) << 8 | channel(c.get(2));
    });

    private static int channel(Object v) { return (int) Math.floor((Float) v * 255.0F) & 0xFF; }

    private static final PCodec CUSTOM_MODEL = record(opt("floats", PCodec.FLOAT.listOf(), List.of()), opt("flags", PCodec.BOOL.listOf(), List.of()),
            opt("strings", PCodec.STRING.listOf(), List.of()), opt("colors", RGB_COLOR.listOf(), List.of()));
    private static final NCodec CUSTOM_MODEL_STREAM = NCodec.record(fDef("floats", NCodec.FLOAT.listOf(), List.of()), fDef("flags", NCodec.BOOL.listOf(), List.of()),
            fDef("strings", NCodec.STRING.listOf(), List.of()), fDef("colors", NCodec.INT.listOf(), List.of()));

    // 장비
    private static final List<String> EQUIPMENT_SLOTS = List.of("mainhand", "feet", "legs", "chest", "head", "offhand", "body", "saddle");   // 네트워크 번호 순
    private static final PCodec EQUIPPABLE = record(req("slot", PCodec.enumByName(EQUIPMENT_SLOTS)),
            opt("equip_sound", Codecs.SOUND_EVENT, "minecraft:item.armor.equip_generic"), optEmpty("asset_id", PCodec.RESOURCE_LOCATION),
            optEmpty("camera_overlay", PCodec.RESOURCE_LOCATION), optEmpty("allowed_entities", Codecs.holderSet("minecraft:entity_type")),
            opt("dispensable", PCodec.BOOL, true), opt("swappable", PCodec.BOOL, true), opt("damage_on_hurt", PCodec.BOOL, true),
            opt("equip_on_interact", PCodec.BOOL, false), opt("can_be_sheared", PCodec.BOOL, false),
            opt("shearing_sound", Codecs.SOUND_EVENT, "minecraft:item.shears.snip"));
    private static final NCodec EQUIPPABLE_STREAM = NCodec.record(f("slot", NCodec.enumById(EQUIPMENT_SLOTS)),
            fDef("equip_sound", Codecs.SOUND_EVENT_STREAM, "minecraft:item.armor.equip_generic"), fOpt("asset_id", NCodec.RESOURCE_LOCATION),
            fOpt("camera_overlay", NCodec.RESOURCE_LOCATION), fOpt("allowed_entities", NCodec.holderSet("minecraft:entity_type")),
            fDef("dispensable", NCodec.BOOL, true), fDef("swappable", NCodec.BOOL, true), fDef("damage_on_hurt", NCodec.BOOL, true),
            fDef("equip_on_interact", NCodec.BOOL, false), fDef("can_be_sheared", NCodec.BOOL, false),
            fDef("shearing_sound", Codecs.SOUND_EVENT_STREAM, "minecraft:item.shears.snip"));

    // 도구
    private static final PCodec TOOL_RULE = record(req("blocks", Codecs.holderSet("minecraft:block")),
            optEmpty("speed", PCodec.POSITIVE_FLOAT), optEmpty("correct_for_drops", PCodec.BOOL));
    private static final PCodec TOOL = record(req("rules", TOOL_RULE.listOf()), opt("default_mining_speed", PCodec.FLOAT, 1.0f),
            opt("damage_per_block", PCodec.NON_NEGATIVE_INT, 1), opt("can_destroy_blocks_in_creative", PCodec.BOOL, true));
    private static final NCodec TOOL_RULE_STREAM = NCodec.record(f("blocks", NCodec.holderSet("minecraft:block")),
            fOpt("speed", NCodec.FLOAT), fOpt("correct_for_drops", NCodec.BOOL));
    private static final NCodec TOOL_STREAM = NCodec.record(f("rules", TOOL_RULE_STREAM.listOf()),
            fDef("default_mining_speed", NCodec.FLOAT, 1.0f), fDef("damage_per_block", NCodec.VAR_INT, 1),
            fDef("can_destroy_blocks_in_creative", NCodec.BOOL, true));

    // 염색·지도
    private static final PCodec MAP_DECORATION = record(req("type", PCodec.registryId("minecraft:map_decoration_type")),
            req("x", PCodec.DOUBLE), req("z", PCodec.DOUBLE), req("rotation", PCodec.FLOAT));

    // 물약
    private static final PCodec POTION_CONTENTS = PCodec.alternative(
            record(optEmpty("potion", PCodec.registryId("minecraft:potion")), optEmpty("custom_color", PCodec.INT),
                    opt("custom_effects", EFFECT_INSTANCE.listOf(), List.of()), optEmpty("custom_name", PCodec.STRING)),
            PCodec.registryId("minecraft:potion"), p -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("potion", p);
                return m;
            });
    private static final NCodec POTION_CONTENTS_STREAM = NCodec.record(fOpt("potion", NCodec.registryId("minecraft:potion")),
            fOpt("custom_color", NCodec.INT), fDef("custom_effects", EFFECT_INSTANCE_STREAM.listOf(), List.of()), fOpt("custom_name", NCodec.STRING));
    private static final PCodec STEW_EFFECT = record(req("id", PCodec.registryId("minecraft:mob_effect")), PCodec.optLenient("duration", PCodec.INT, 160));
    private static final NCodec STEW_EFFECT_STREAM = NCodec.record(f("id", NCodec.registryId("minecraft:mob_effect")),
            fDef("duration", NCodec.VAR_INT, 160));

    // 책
    /** Filterable<T>: {raw, filtered?} 또는 T 그대로. 정규 값은 언제나 {raw, filtered?}. */
    private static PCodec filterable(PCodec inner) {
        return PCodec.alternative(record(req("raw", inner), optEmpty("filtered", inner)), inner, v -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("raw", v);
            return m;
        });
    }

    private static NCodec filterableStream(NCodec inner) {
        return NCodec.record(f("raw", inner), fOpt("filtered", inner));
    }

    private static final PCodec WRITABLE_BOOK = record(opt("pages", PCodec.list(filterable(PCodec.string(1024)), 0, 100), List.of()));
    private static final NCodec WRITABLE_BOOK_STREAM = NCodec.record(fDef("pages",
            NCodec.list(filterableStream(NCodec.string(1024)), 100), List.of()));
    private static final PCodec WRITTEN_BOOK = record(req("title", filterable(PCodec.string(32))), req("author", PCodec.STRING),
            opt("generation", PCodec.intRange(0, 3), 0), opt("pages", filterable(Codecs.textTree(32767)).listOf(), List.of()),
            opt("resolved", PCodec.BOOL, false));
    private static final NCodec WRITTEN_BOOK_STREAM = NCodec.record(f("title", filterableStream(NCodec.string(32))),
            f("author", NCodec.STRING), fDef("generation", NCodec.VAR_INT, 0),
            fDef("pages", filterableStream(NCodec.TEXT).listOf(), List.of()), fDef("resolved", NCodec.BOOL, false));

    // 갑옷 장식
    /** ExtraCodecs.RESOURCE_PATH_CODEC. */
    private static final PCodec RESOURCE_PATH = PCodec.STRING.validate(v -> org.domi.furnace.server.data.ResourceId.tryParse("minecraft:" + v) != null,
            v -> "Invalid string to use as a resource path element: " + v);
    private static final PCodec TRIM_MATERIAL_DIRECT = record(req("asset_name", RESOURCE_PATH),
            opt("override_armor_assets", PCodec.map(PCodec.RESOURCE_LOCATION, RESOURCE_PATH), Map.of()),
            req("description", Codecs.TEXT_TREE));
    private static final PCodec TRIM_PATTERN_DIRECT = record(req("asset_id", PCodec.RESOURCE_LOCATION),
            req("description", Codecs.TEXT_TREE), PCodec.orElse("decal", PCodec.BOOL, false));
    private static final PCodec TRIM = record(req("material", Codecs.holder("minecraft:trim_material", TRIM_MATERIAL_DIRECT)),
            req("pattern", Codecs.holder("minecraft:trim_pattern", TRIM_PATTERN_DIRECT)));
    private static final NCodec TRIM_MATERIAL_DIRECT_STREAM = NCodec.record(f("asset_name", NCodec.STRING),
            fDef("override_armor_assets", NCodec.map(NCodec.RESOURCE_LOCATION, NCodec.STRING, Integer.MAX_VALUE), Map.of()),
            f("description", Codecs.TEXT_TREE_STREAM));
    private static final NCodec TRIM_PATTERN_DIRECT_STREAM = NCodec.record(f("asset_id", NCodec.RESOURCE_LOCATION),
            f("description", Codecs.TEXT_TREE_STREAM), f("decal", NCodec.BOOL));
    private static final NCodec TRIM_PATTERN_STREAM = NCodec.holder("minecraft:trim_pattern", TRIM_PATTERN_DIRECT_STREAM);
    private static final NCodec TRIM_STREAM = NCodec.record(f("material", NCodec.holder("minecraft:trim_material", TRIM_MATERIAL_DIRECT_STREAM)),
            f("pattern", TRIM_PATTERN_STREAM));

    /** TrimPattern.STREAM_CODEC: 무늬 홀더(조합법 화면의 장식 칸). */
    public static void writeTrimPattern(io.netty.buffer.ByteBuf buf, Object pattern) { TRIM_PATTERN_STREAM.write(buf, pattern); }


    // 엔티티·블록 엔티티 데이터
    private static final PCodec CUSTOM_DATA_WITH_ID = PCodec.COMPOUND.validate(v -> ((org.domi.furnace.server.net.io.nbt.NbtCompound) v).tags().get("id") instanceof String,
            v -> "Missing id for entity in: " + Snbt.write(v));

    // 악기·음반
    private static final PCodec INSTRUMENT_DIRECT = record(req("sound_event", Codecs.SOUND_EVENT), req("use_duration", PCodec.POSITIVE_FLOAT),
            req("range", PCodec.POSITIVE_FLOAT), req("description", Codecs.TEXT_TREE));
    private static final NCodec INSTRUMENT_DIRECT_STREAM = NCodec.record(f("sound_event", Codecs.SOUND_EVENT_STREAM),
            f("use_duration", NCodec.FLOAT), f("range", NCodec.FLOAT), f("description", Codecs.TEXT_TREE_STREAM));
    private static final PCodec JUKEBOX_SONG_DIRECT = record(req("sound_event", Codecs.SOUND_EVENT), req("description", Codecs.TEXT_TREE),
            req("length_in_seconds", PCodec.POSITIVE_FLOAT), req("comparator_output", PCodec.intRange(0, 15)));
    private static final NCodec JUKEBOX_SONG_DIRECT_STREAM = NCodec.record(f("sound_event", Codecs.SOUND_EVENT_STREAM),
            f("description", Codecs.TEXT_TREE_STREAM), f("length_in_seconds", NCodec.FLOAT), f("comparator_output", NCodec.VAR_INT));
    /**
     * EitherHolder(음반·악기·장식 재료·닭 변종): 저장 코덱으로 읽으면 레지스트리 홀더, 아이템 기본값(Item.Properties)은 키만 가진 꼴이라
     * 바닐라에서 둘은 같지 않다. 홀더의 정규 값은 이름(또는 직접 값), 키만 가진 꼴은 {{@link #KEY_ONLY}: 이름}. 저장·JSON 으로는 둘 다 이름이다.
     */
    public static final String KEY_ONLY = "furnace:key_only";

    private static PCodec eitherHolder(PCodec holder) {
        return new PCodec() {
            public Object normalize(Object in) { return keyOnly(in) != null ? in : holder.normalize(in); }
            public Object toNbt(Object v) { return keyOnly(v) != null ? keyOnly(v) : holder.toNbt(v); }
        };
    }

    /** 네트워크: either(홀더, 키) — 01 + 홀더, 00 + 키 이름. */
    private static NCodec eitherHolderStream(NCodec holder) {
        return new NCodec() {
            public Object read(io.netty.buffer.ByteBuf buf) {
                return buf.readBoolean() ? holder.read(buf) : new LinkedHashMap<>(Map.of(KEY_ONLY, NCodec.RESOURCE_LOCATION.read(buf)));
            }
            public void write(io.netty.buffer.ByteBuf buf, Object v) {
                String key = keyOnly(v);
                buf.writeBoolean(key == null);
                if (key != null) NCodec.RESOURCE_LOCATION.write(buf, key);
                else holder.write(buf, v);
            }
        };
    }

    /** 키만 가진 꼴이면 그 이름, 아니면 null. */
    static String keyOnly(Object v) { return v instanceof Map<?, ?> m && m.get(KEY_ONLY) instanceof String s ? s : null; }

    /** EitherHolder 정규 값의 이름(EitherHolder.key) — 직접 값이면 null. */
    public static String eitherKey(Object v) { return v instanceof String s ? s : keyOnly(v); }

    /** 아이템 기본값을 키만 가진 꼴로 들고 있는 종류들. */
    private static final java.util.Set<String> KEY_ONLY_DEFAULTS = java.util.Set.of("minecraft:jukebox_playable", "minecraft:instrument",
            "minecraft:provides_trim_material", "minecraft:chicken/variant");

    /** 아이템 기본값으로 쓸 정규 값: EitherHolder 종류면 키만 가진 꼴. */
    static Object prototypeValue(String component, Object v) {
        return v instanceof String s && KEY_ONLY_DEFAULTS.contains(component) ? Map.of(KEY_ONLY, s) : v;
    }

    // 자석석 추적기
    private static final PCodec GLOBAL_POS = record(req("dimension", PCodec.RESOURCE_LOCATION), req("pos", Codecs.BLOCK_POS));
    private static final NCodec GLOBAL_POS_STREAM = NCodec.record(f("dimension", NCodec.RESOURCE_LOCATION), f("pos", Codecs.BLOCK_POS_STREAM));
    private static final PCodec LODESTONE = record(optEmpty("target", GLOBAL_POS), opt("tracked", PCodec.BOOL, true));
    private static final NCodec LODESTONE_STREAM = NCodec.record(fOpt("target", GLOBAL_POS_STREAM), fDef("tracked", NCodec.BOOL, true));

    // 폭죽
    private static final List<String> FIREWORK_SHAPES = List.of("small_ball", "large_ball", "star", "creeper", "burst");
    private static final PCodec INT_LIST = PCodec.INT.listOf();
    private static final NCodec INT_LIST_STREAM = NCodec.INT.listOf();
    private static final PCodec FIREWORK_EXPLOSION = record(req("shape", PCodec.enumByName(FIREWORK_SHAPES)),
            opt("colors", INT_LIST, List.of()), opt("fade_colors", INT_LIST, List.of()),
            opt("has_trail", PCodec.BOOL, false), opt("has_twinkle", PCodec.BOOL, false));
    private static final NCodec FIREWORK_EXPLOSION_STREAM = NCodec.record(f("shape", NCodec.enumById(FIREWORK_SHAPES)),
            fDef("colors", INT_LIST_STREAM, List.of()), fDef("fade_colors", INT_LIST_STREAM, List.of()),
            fDef("has_trail", NCodec.BOOL, false), fDef("has_twinkle", NCodec.BOOL, false));
    private static final PCodec FIREWORKS = record(opt("flight_duration", Codecs.UNSIGNED_BYTE, 0),
            opt("explosions", PCodec.list(FIREWORK_EXPLOSION, 0, 256), List.of()));
    private static final NCodec FIREWORKS_STREAM = NCodec.record(fDef("flight_duration", NCodec.VAR_INT, 0),
            fDef("explosions", NCodec.list(FIREWORK_EXPLOSION_STREAM, 256), List.of()));

    // 플레이어 머리·마네킹의 프로필(ResolvableProfile): 저장 꼴은 name·id·properties 와 겉모습 덮어쓰기(PlayerSkin.Patch) 네 칸이 한 층이다
    private static final PCodec SKIN_MODEL = PCodec.enumByName(List.of("slim", "wide"));
    private static final PCodec PROFILE = PCodec.alternative(
            record(optEmpty("name", Codecs.PLAYER_NAME), optEmpty("id", Codecs.UUID_CODEC), opt("properties", Codecs.PROPERTY_MAP, List.of()),
                    optEmpty("texture", PCodec.RESOURCE_LOCATION), optEmpty("cape", PCodec.RESOURCE_LOCATION),
                    optEmpty("elytra", PCodec.RESOURCE_LOCATION), optEmpty("model", SKIN_MODEL)),
            Codecs.PLAYER_NAME, n -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", n);
                return m;
            });
    private static final NCodec PROFILE_STREAM = profileStream();

    /** ResolvableProfile.STREAM_CODEC: either(GameProfile, Partial) 뒤에 PlayerSkin.Patch. 이름과 UUID 가 둘 다 있으면 GameProfile 쪽이다. */
    private static NCodec profileStream() {
        NCodec name = NCodec.string(16);
        NCodec complete = NCodec.record(f("id", Codecs.UUID_STREAM), f("name", name), fDef("properties", Codecs.PROPERTY_MAP_STREAM, List.of()));
        NCodec partial = NCodec.record(fOpt("name", name), fOpt("id", Codecs.UUID_STREAM), fDef("properties", Codecs.PROPERTY_MAP_STREAM, List.of()));
        NCodec patch = NCodec.record(fOpt("texture", NCodec.RESOURCE_LOCATION), fOpt("cape", NCodec.RESOURCE_LOCATION),
                fOpt("elytra", NCodec.RESOURCE_LOCATION),
                fOpt("model", NCodec.BOOL.map(b -> (Boolean) b ? "slim" : "wide", s -> "slim".equals(s))));
        return new NCodec() {
            public Object read(io.netty.buffer.ByteBuf buf) {
                Map<String, Object> out = new LinkedHashMap<>(Val.map((buf.readBoolean() ? complete : partial).read(buf)));
                out.putAll(Val.map(patch.read(buf)));
                return out;
            }
            public void write(io.netty.buffer.ByteBuf buf, Object v) {
                Map<String, Object> m = Val.map(v);
                boolean both = m.containsKey("id") && m.containsKey("name");
                buf.writeBoolean(both);
                (both ? complete : partial).write(buf, v);
                patch.write(buf, v);
            }
        };
    }

    // 깃발
    private static final PCodec BANNER_PATTERN_DIRECT = record(req("asset_id", PCodec.RESOURCE_LOCATION), req("translation_key", PCodec.STRING));
    private static final NCodec BANNER_PATTERN_DIRECT_STREAM = NCodec.record(f("asset_id", NCodec.RESOURCE_LOCATION), f("translation_key", NCodec.STRING));
    private static final PCodec BANNER_LAYER = record(req("pattern", Codecs.holder("minecraft:banner_pattern", BANNER_PATTERN_DIRECT)),
            req("color", Codecs.DYE_COLOR));
    private static final NCodec BANNER_LAYER_STREAM = NCodec.record(f("pattern", NCodec.holder("minecraft:banner_pattern", BANNER_PATTERN_DIRECT_STREAM)),
            f("color", Codecs.DYE_COLOR_STREAM));

    // 용기
    private static final PCodec CONTAINER_SLOT = record(req("slot", PCodec.intRange(0, 255)), req("item", ItemStackCodecs.ITEM_STACK));
    /** ItemContainerContents: 읽을 때 칸 번호로 모으고(같은 칸은 나중 것이 이김) 쓸 때는 칸 번호 순서. */
    private static final PCodec CONTAINER = PCodec.list(CONTAINER_SLOT, 0, 256).post(v -> {
        java.util.TreeMap<Integer, Object> bySlot = new java.util.TreeMap<>();
        for (Object o : Val.list(v)) bySlot.put((Integer) Val.map(o).get("slot"), o);
        return new ArrayList<>(bySlot.values());
    });
    /** 네트워크는 빈 칸을 포함한 아이템 리스트 — 저장 꼴(칸 번호 + 아이템)로 바꿔 둔다. */
    private static final NCodec CONTAINER_STREAM = NCodec.list(ItemStackCodecs.OPTIONAL_STREAM, 256).map(l -> {
        List<Object> slots = new ArrayList<>();
        List<Object> items = Val.list(l);
        for (int k = 0; k < items.size(); k++) {
            if (items.get(k) == null) continue;
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("slot", k);
            s.put("item", items.get(k));
            slots.add(s);
        }
        return slots;
    }, v -> {
        int size = 0;
        for (Object o : Val.list(v)) size = Math.max(size, (Integer) Val.map(o).get("slot") + 1);
        List<Object> items = new ArrayList<>();
        for (int k = 0; k < size; k++) items.add(null);
        for (Object o : Val.list(v)) items.set((Integer) Val.map(o).get("slot"), Val.map(o).get("item"));
        return items;
    });

    /** PotDecorations: 0..4 개 아이템(벽돌 = 빈 칸), 쓸 때는 언제나 4개(빈 칸은 벽돌). 정규 값은 4개 리스트. */
    private static final String BRICK = "minecraft:brick";
    private static Object pot4(Object v) {
        List<Object> l = new ArrayList<>(Val.list(v));
        while (l.size() < 4) l.add(BRICK);
        return l;
    }
    private static final PCodec POT_DECORATIONS = PCodec.list(PCodec.registryId("minecraft:item"), 0, 4).post(DataComponents::pot4);
    private static final NCodec POT_DECORATIONS_STREAM = NCodec.list(NCodec.registryId("minecraft:item"), 4).map(DataComponents::pot4, v -> v);

    private static final PCodec BEE = record(opt("entity_data", PCodec.COMPOUND, new org.domi.furnace.server.net.io.nbt.NbtCompound()),
            req("ticks_in_hive", PCodec.INT), req("min_ticks_in_hive", PCodec.INT));
    private static final NCodec BEE_STREAM = NCodec.record(fDef("entity_data", NCodec.COMPOUND, new org.domi.furnace.server.net.io.nbt.NbtCompound()), f("ticks_in_hive", NCodec.VAR_INT),
            f("min_ticks_in_hive", NCodec.VAR_INT));

    private static final PCodec SEEDED_LOOT = record(req("loot_table", PCodec.RESOURCE_LOCATION), opt("seed", PCodec.LONG, 0L));

    // ------------------------------------------------------------------ 등록(바닐라 순서)

    public static final ComponentType CUSTOM_DATA = reg("custom_data", PCodec.COMPOUND, null);
    public static final ComponentType MAX_STACK_SIZE = reg("max_stack_size", PCodec.intRange(1, 99), NCodec.VAR_INT);
    public static final ComponentType MAX_DAMAGE = reg("max_damage", PCodec.POSITIVE_INT, NCodec.VAR_INT);
    public static final ComponentType DAMAGE = reg("damage", PCodec.NON_NEGATIVE_INT, NCodec.VAR_INT);
    public static final ComponentType UNBREAKABLE = reg("unbreakable", PCodec.UNIT, NCodec.UNIT);
    public static final ComponentType CUSTOM_NAME = reg("custom_name", TEXT, NCodec.TEXT);
    public static final ComponentType ITEM_NAME = reg("item_name", TEXT, NCodec.TEXT);
    public static final ComponentType ITEM_MODEL = reg("item_model", PCodec.RESOURCE_LOCATION, NCodec.RESOURCE_LOCATION);
    public static final ComponentType LORE = reg("lore", PCodec.list(TEXT, 0, 256), NCodec.list(NCodec.TEXT, 256));
    public static final ComponentType RARITY = reg("rarity", PCodec.enumByName(List.of("common", "uncommon", "rare", "epic")),
            NCodec.enumById(List.of("common", "uncommon", "rare", "epic")));
    public static final ComponentType ENCHANTMENTS_TYPE = reg("enchantments", ENCHANTMENTS, ENCHANTMENTS_STREAM);
    public static final ComponentType CAN_PLACE_ON = reg("can_place_on", ADVENTURE_PREDICATE, ADVENTURE_PREDICATE_STREAM);
    public static final ComponentType CAN_BREAK = reg("can_break", ADVENTURE_PREDICATE, ADVENTURE_PREDICATE_STREAM);
    public static final ComponentType ATTRIBUTE_MODIFIERS_TYPE = reg("attribute_modifiers", ATTRIBUTE_MODIFIERS, ATTRIBUTE_MODIFIERS_STREAM);
    public static final ComponentType CUSTOM_MODEL_DATA = reg("custom_model_data", CUSTOM_MODEL, CUSTOM_MODEL_STREAM);
    public static final ComponentType TOOLTIP_DISPLAY_TYPE = reg("tooltip_display", TOOLTIP_DISPLAY, TOOLTIP_DISPLAY_STREAM);
    public static final ComponentType REPAIR_COST = reg("repair_cost", PCodec.NON_NEGATIVE_INT, NCodec.VAR_INT);
    public static final ComponentType CREATIVE_SLOT_LOCK = reg("creative_slot_lock", null, NCodec.UNIT);
    public static final ComponentType ENCHANTMENT_GLINT_OVERRIDE = reg("enchantment_glint_override", PCodec.BOOL, NCodec.BOOL);
    public static final ComponentType INTANGIBLE_PROJECTILE = reg("intangible_projectile", PCodec.UNIT, null);
    public static final ComponentType FOOD_TYPE = reg("food", FOOD, FOOD_STREAM);
    public static final ComponentType CONSUMABLE_TYPE = reg("consumable", CONSUMABLE, CONSUMABLE_STREAM);
    public static final ComponentType USE_REMAINDER = reg("use_remainder", ItemStackCodecs.ITEM_STACK, ItemStackCodecs.STREAM);
    public static final ComponentType USE_COOLDOWN = reg("use_cooldown", record(req("seconds", PCodec.POSITIVE_FLOAT), optEmpty("cooldown_group", PCodec.RESOURCE_LOCATION)),
            NCodec.record(f("seconds", NCodec.FLOAT), fOpt("cooldown_group", NCodec.RESOURCE_LOCATION)));
    public static final ComponentType DAMAGE_RESISTANT_TYPE = reg("damage_resistant", DAMAGE_RESISTANT, DAMAGE_RESISTANT_STREAM);
    public static final ComponentType TOOL_TYPE = reg("tool", TOOL, TOOL_STREAM);
    public static final ComponentType WEAPON_TYPE = reg("weapon", WEAPON, WEAPON_STREAM);
    public static final ComponentType ENCHANTABLE = reg("enchantable", record(req("value", PCodec.POSITIVE_INT)), NCodec.record(f("value", NCodec.VAR_INT)));
    public static final ComponentType EQUIPPABLE_TYPE = reg("equippable", EQUIPPABLE, EQUIPPABLE_STREAM);
    public static final ComponentType REPAIRABLE = reg("repairable", record(req("items", Codecs.holderSet("minecraft:item"))),
            NCodec.record(f("items", NCodec.holderSet("minecraft:item"))));
    public static final ComponentType GLIDER = reg("glider", PCodec.UNIT, NCodec.UNIT);
    public static final ComponentType TOOLTIP_STYLE = reg("tooltip_style", PCodec.RESOURCE_LOCATION, NCodec.RESOURCE_LOCATION);
    public static final ComponentType DEATH_PROTECTION = reg("death_protection", record(opt("death_effects", CONSUME_EFFECT.listOf(), List.of())),
            NCodec.record(fDef("death_effects", CONSUME_EFFECT_STREAM.listOf(), List.of())));
    public static final ComponentType BLOCKS_ATTACKS_TYPE = reg("blocks_attacks", BLOCKS_ATTACKS, BLOCKS_ATTACKS_STREAM);
    public static final ComponentType STORED_ENCHANTMENTS = reg("stored_enchantments", ENCHANTMENTS, ENCHANTMENTS_STREAM);
    public static final ComponentType DYED_COLOR_TYPE = reg("dyed_color", RGB_COLOR, NCodec.INT);
    public static final ComponentType MAP_COLOR = reg("map_color", PCodec.INT, NCodec.INT);
    public static final ComponentType MAP_ID = reg("map_id", PCodec.INT, NCodec.VAR_INT);
    public static final ComponentType MAP_DECORATIONS = reg("map_decorations", PCodec.map(PCodec.STRING, MAP_DECORATION), null);
    public static final ComponentType MAP_POST_PROCESSING = reg("map_post_processing", null, NCodec.enumById(List.of("lock", "scale")));
    public static final ComponentType CHARGED_PROJECTILES = reg("charged_projectiles", ItemStackCodecs.ITEM_STACK.listOf(), ItemStackCodecs.STREAM.listOf());
    public static final ComponentType BUNDLE_CONTENTS = reg("bundle_contents",
            ItemStackCodecs.ITEM_STACK.listOf().validate(org.domi.furnace.server.menu.BundleContents::weightFits, v -> "Excessive total bundle weight"),
            ItemStackCodecs.STREAM.listOf().map(v -> {
                if (!org.domi.furnace.server.menu.BundleContents.weightFits(v)) throw new CodecException("Excessive total bundle weight");
                return v;
            }, v -> v));
    /** PotionContents.customEffects 는 복사본을 내고 복사본에는 숨은 효과가 없다 — 저장·전송·비교·쓰기 어디에도 나오지 않으므로 정규 값에서 뺀다. */
    public static final ComponentType POTION_CONTENTS_TYPE = reg("potion_contents", POTION_CONTENTS.post(DataComponents::withoutHidden),
            POTION_CONTENTS_STREAM.map(DataComponents::withoutHidden, v -> v));

    private static Object withoutHidden(Object potion) {
        Map<String, Object> m = Val.map(potion);
        if (!(m.get("custom_effects") instanceof List<?> effects) || effects.isEmpty()) return potion;
        Map<String, Object> out = new LinkedHashMap<>(m);
        List<Object> l = new ArrayList<>();
        for (Object e : effects) l.add(stripHidden(e));
        out.put("custom_effects", l);
        return out;
    }
    public static final ComponentType POTION_DURATION_SCALE = reg("potion_duration_scale", PCodec.NON_NEGATIVE_FLOAT, NCodec.FLOAT);
    public static final ComponentType SUSPICIOUS_STEW_EFFECTS = reg("suspicious_stew_effects", STEW_EFFECT.listOf(), STEW_EFFECT_STREAM.listOf());
    public static final ComponentType WRITABLE_BOOK_CONTENT = reg("writable_book_content", WRITABLE_BOOK, WRITABLE_BOOK_STREAM);
    public static final ComponentType WRITTEN_BOOK_CONTENT = reg("written_book_content", WRITTEN_BOOK, WRITTEN_BOOK_STREAM);
    public static final ComponentType TRIM_TYPE = reg("trim", TRIM, TRIM_STREAM);
    public static final ComponentType DEBUG_STICK_STATE = reg("debug_stick_state", PCodec.map(PCodec.registryId("minecraft:block"), PCodec.STRING), null);
    public static final ComponentType ENTITY_DATA = reg("entity_data", CUSTOM_DATA_WITH_ID, NCodec.COMPOUND);
    public static final ComponentType BUCKET_ENTITY_DATA = reg("bucket_entity_data", PCodec.COMPOUND, NCodec.COMPOUND);
    public static final ComponentType BLOCK_ENTITY_DATA = reg("block_entity_data", CUSTOM_DATA_WITH_ID, NCodec.COMPOUND);
    public static final ComponentType INSTRUMENT = reg("instrument", eitherHolder(Codecs.holder("minecraft:instrument", INSTRUMENT_DIRECT)),
            eitherHolderStream(NCodec.holder("minecraft:instrument", INSTRUMENT_DIRECT_STREAM)));
    public static final ComponentType PROVIDES_TRIM_MATERIAL = reg("provides_trim_material", eitherHolder(Codecs.holder("minecraft:trim_material", TRIM_MATERIAL_DIRECT)),
            eitherHolderStream(NCodec.holder("minecraft:trim_material", TRIM_MATERIAL_DIRECT_STREAM)));
    public static final ComponentType OMINOUS_BOTTLE_AMPLIFIER = reg("ominous_bottle_amplifier", PCodec.intRange(0, 4), NCodec.VAR_INT);
    public static final ComponentType JUKEBOX_PLAYABLE_TYPE = reg("jukebox_playable", eitherHolder(PCodec.registryId("minecraft:jukebox_song")),
            eitherHolderStream(NCodec.holder("minecraft:jukebox_song", JUKEBOX_SONG_DIRECT_STREAM)));
    public static final ComponentType PROVIDES_BANNER_PATTERNS = reg("provides_banner_patterns", HASHED_TAG, HASHED_TAG_STREAM);
    public static final ComponentType RECIPES = reg("recipes", PCodec.RESOURCE_LOCATION.listOf(), null);
    public static final ComponentType LODESTONE_TRACKER = reg("lodestone_tracker", LODESTONE, LODESTONE_STREAM);
    public static final ComponentType FIREWORK_EXPLOSION_TYPE = reg("firework_explosion", FIREWORK_EXPLOSION, FIREWORK_EXPLOSION_STREAM);
    public static final ComponentType FIREWORKS_TYPE = reg("fireworks", FIREWORKS, FIREWORKS_STREAM);
    public static final ComponentType PROFILE_TYPE = reg("profile", PROFILE, PROFILE_STREAM);
    public static final ComponentType NOTE_BLOCK_SOUND = reg("note_block_sound", PCodec.RESOURCE_LOCATION, NCodec.RESOURCE_LOCATION);
    public static final ComponentType BANNER_PATTERNS = reg("banner_patterns", BANNER_LAYER.listOf(), BANNER_LAYER_STREAM.listOf());
    public static final ComponentType BASE_COLOR = reg("base_color", Codecs.DYE_COLOR, Codecs.DYE_COLOR_STREAM);
    public static final ComponentType POT_DECORATIONS_TYPE = reg("pot_decorations", POT_DECORATIONS, POT_DECORATIONS_STREAM);
    public static final ComponentType CONTAINER_TYPE = reg("container", CONTAINER, CONTAINER_STREAM);
    public static final ComponentType BLOCK_STATE = reg("block_state", PCodec.map(PCodec.STRING, PCodec.STRING),
            NCodec.map(NCodec.STRING, NCodec.STRING, Integer.MAX_VALUE));
    public static final ComponentType BEES = reg("bees", BEE.listOf(), BEE_STREAM.listOf());
    /** 열쇠 조건(ItemPredicate, {@link LockCode}). */
    public static final ComponentType LOCK = reg("lock", ItemPredicates.CODEC, null);
    public static final ComponentType CONTAINER_LOOT = reg("container_loot", SEEDED_LOOT, null);
    public static final ComponentType BREAK_SOUND = reg("break_sound", Codecs.SOUND_EVENT, Codecs.SOUND_EVENT_STREAM);

    // 엔티티 변종(스폰 알·통 등에서 태어날 때 그대로 넘어간다)
    private static ComponentType registryVariant(String name, String registry) {
        return reg(name, PCodec.registryId(registry), NCodec.registryId(registry));
    }

    private static ComponentType enumVariant(String name, NCodec.OutOfBounds bounds, String... names) {
        return reg(name, PCodec.enumByName(List.of(names)), NCodec.enumById(List.of(names), bounds));
    }

    private static ComponentType dye(String name) { return reg(name, Codecs.DYE_COLOR, Codecs.DYE_COLOR_STREAM); }

    /** 번호가 이어지지 않는 열거형: 모르는 번호는 첫 이름. */
    private static ComponentType sparseVariant(String name, List<String> names, int... ids) {
        return reg(name, PCodec.enumByName(names), NCodec.VAR_INT.map(id -> {
            for (int k = 0; k < ids.length; k++) if (ids[k] == (Integer) id) return names.get(k);
            return names.get(0);
        }, n -> ids[names.indexOf((String) n)]));
    }

    public static final ComponentType VILLAGER_VARIANT = registryVariant("villager/variant", "minecraft:villager_type");
    public static final ComponentType WOLF_VARIANT = registryVariant("wolf/variant", "minecraft:wolf_variant");
    public static final ComponentType WOLF_SOUND_VARIANT = registryVariant("wolf/sound_variant", "minecraft:wolf_sound_variant");
    public static final ComponentType WOLF_COLLAR = dye("wolf/collar");
    public static final ComponentType FOX_VARIANT = enumVariant("fox/variant", NCodec.OutOfBounds.ZERO, "red", "snow");
    public static final ComponentType SALMON_SIZE = enumVariant("salmon/size", NCodec.OutOfBounds.CLAMP, "small", "medium", "large");
    public static final ComponentType PARROT_VARIANT = enumVariant("parrot/variant", NCodec.OutOfBounds.CLAMP, "red_blue", "blue", "green", "yellow_blue", "gray");
    public static final ComponentType TROPICAL_FISH_PATTERN = sparseVariant("tropical_fish/pattern", List.of("kob", "sunstreak", "snooper", "dasher", "brinely",
            "spotty", "flopper", "stripey", "glitter", "blockfish", "betty", "clayfish"), 0, 1 << 8, 2 << 8, 3 << 8, 4 << 8, 5 << 8,
            1, 1 | 1 << 8, 1 | 2 << 8, 1 | 3 << 8, 1 | 4 << 8, 1 | 5 << 8);   // 큰 물고기 1, 무늬 번호 << 8
    public static final ComponentType TROPICAL_FISH_BASE_COLOR = dye("tropical_fish/base_color");
    public static final ComponentType TROPICAL_FISH_PATTERN_COLOR = dye("tropical_fish/pattern_color");
    public static final ComponentType MOOSHROOM_VARIANT = enumVariant("mooshroom/variant", NCodec.OutOfBounds.CLAMP, "red", "brown");
    public static final ComponentType RABBIT_VARIANT = sparseVariant("rabbit/variant", List.of("brown", "white", "black", "white_splotched", "gold", "salt", "evil"),
            0, 1, 2, 3, 4, 5, 99);
    public static final ComponentType PIG_VARIANT = registryVariant("pig/variant", "minecraft:pig_variant");
    public static final ComponentType COW_VARIANT = registryVariant("cow/variant", "minecraft:cow_variant");
    public static final ComponentType CHICKEN_VARIANT = reg("chicken/variant", eitherHolder(PCodec.registryId("minecraft:chicken_variant")),
            eitherHolderStream(NCodec.registryId("minecraft:chicken_variant")));
    public static final ComponentType FROG_VARIANT = registryVariant("frog/variant", "minecraft:frog_variant");
    public static final ComponentType HORSE_VARIANT = enumVariant("horse/variant", NCodec.OutOfBounds.WRAP, "white", "creamy", "chestnut", "brown", "black", "gray", "dark_brown");
    private static final NCodec PAINTING_VARIANT_DIRECT_STREAM = NCodec.record(f("width", NCodec.VAR_INT), f("height", NCodec.VAR_INT),
            f("asset_id", NCodec.RESOURCE_LOCATION), fOpt("title", NCodec.TEXT), fOpt("author", NCodec.TEXT));
    public static final ComponentType PAINTING_VARIANT = reg("painting/variant", PCodec.registryId("minecraft:painting_variant"),
            NCodec.holder("minecraft:painting_variant", PAINTING_VARIANT_DIRECT_STREAM));
    public static final ComponentType LLAMA_VARIANT = enumVariant("llama/variant", NCodec.OutOfBounds.CLAMP, "creamy", "white", "brown", "gray");
    public static final ComponentType AXOLOTL_VARIANT = enumVariant("axolotl/variant", NCodec.OutOfBounds.ZERO, "lucy", "wild", "gold", "cyan", "blue");
    public static final ComponentType CAT_VARIANT = registryVariant("cat/variant", "minecraft:cat_variant");
    public static final ComponentType CAT_COLLAR = dye("cat/collar");
    public static final ComponentType SHEEP_COLOR = dye("sheep/color");
    public static final ComponentType SHULKER_COLOR = dye("shulker/color");
}
