// 새 판의 컴포넌트 이름(minecraft:custom_name …) ↔ 1.20.1 아이템 태그의 자리. 판에 매이지 않는 플러그인 API(ItemComponents)와
// 전리품·조합법 쪽 코드가 이 이름으로 값을 읽고 쓴다. 값 모양은 새 판의 저장 꼴(JSON 나무: Map·List·String·Boolean·수)이다.
// 1.20.1 에 없는 값(item_name, hide_tooltip 등)은 읽으면 null 이고 쓰면 false 를 돌려준다. 종류에 매인 값(최대 개수 등)은 읽기만 된다.
package org.domi.furnace.server.item;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

public final class ItemValues {
    private ItemValues() {}

    private static final byte COMPOUND = NbtIo.TAG_COMPOUND, STRING = NbtIo.TAG_STRING;

    /** 값 하나의 자리. write 가 null 이면 읽기만. 지우기는 write 에 null 을 준다. */
    private record Slot(Function<NbtCompound, Object> read, BiConsumer<NbtCompound, Object> write) {}

    private static final Map<String, Slot> SLOTS = new HashMap<>();

    private static String full(String name) { return name.indexOf(':') < 0 ? "minecraft:" + name : name; }

    /**
     * 그 값(태그에 적힌 것, 없으면 아이템 종류의 기본값). 없거나 1.20.1 에 없는 값이면 null. tag 는 null 일 수 있다.
     */
    public static Object get(String item, NbtCompound tag, String name) {
        name = full(name);
        ItemProps.Props p = ItemProps.of(item);
        NbtCompound t = tag == null ? new NbtCompound() : tag;
        switch (name) {
            case "minecraft:max_stack_size": return p.maxStackSize();
            case "minecraft:max_damage": return p.depletable() ? p.maxDamage() : null;
            case "minecraft:damage": return p.depletable() ? (Object) t.getInt("Damage") : null;
            case "minecraft:fire_resistant": return p.fireResistant() ? Map.of() : null;
            case "minecraft:rarity": return p.rarity();
            case "minecraft:repair_cost": return t.contains("RepairCost", 3) ? t.getInt("RepairCost") : 0;
            case "minecraft:lore": {
                Object v = SLOTS.get(name).read.apply(t);
                return v == null ? List.of() : v;
            }
            case "minecraft:enchantments": {
                Object v = SLOTS.get(name).read.apply(t);
                return v == null && !item.equals("minecraft:enchanted_book") ? enchantments(Map.of(), true) : v;
            }
            case "minecraft:stored_enchantments": {
                Object v = SLOTS.get(name).read.apply(t);
                return v == null && item.equals("minecraft:enchanted_book") ? enchantments(Map.of(), true) : v;
            }
            case "minecraft:attribute_modifiers": {
                if (t.contains("AttributeModifiers", NbtIo.TAG_LIST)) return attributes(ItemTools.attributeEntries(t.getList("AttributeModifiers", COMPOUND)), shown(t, 2));
                return attributes(p.attributes(), shown(t, 2));
            }
            case "minecraft:bundle_contents": {
                Object v = SLOTS.get(name).read.apply(t);
                return v == null && item.equals("minecraft:bundle") ? List.of() : v;
            }
            default: {
                Slot s = SLOTS.get(name);
                return s == null ? null : s.read.apply(t);
            }
        }
    }

    /** tag 를 고쳐 그 값을 적는다(value 가 null 이면 지운다). 1.20.1 에 적을 자리가 없으면 아무것도 하지 않고 false. */
    public static boolean set(String item, NbtCompound tag, String name, Object value) {
        Slot s = SLOTS.get(full(name));
        if (s == null || s.write == null) return false;
        s.write.accept(tag, value);
        return true;
    }

    /** 1.20.1 태그에 자리가 있는 값인가. */
    public static boolean writable(String name) {
        Slot s = SLOTS.get(full(name));
        return s != null && s.write != null;
    }

    // ------------------------------------------------------------------ 도우미

    private static void slot(String name, Function<NbtCompound, Object> read, BiConsumer<NbtCompound, Object> write) {
        SLOTS.put("minecraft:" + name, new Slot(read, write));
    }

    private static boolean shown(NbtCompound t, int bit) { return (t.getInt("HideFlags") & bit) == 0; }

    private static void show(NbtCompound t, int bit, boolean show) {
        int f = t.getInt("HideFlags"), n = show ? f & ~bit : f | bit;
        if (n == f) return;
        if (n == 0) t.remove("HideFlags");
        else t.putInt("HideFlags", n);
    }

    private static boolean flag(Map<String, Object> m, String key) { return !m.containsKey(key) || Val.bool(m.get(key)); }

    private static int num(Map<String, Object> m, String key, int def) { return m.get(key) == null ? def : Val.number(m.get(key)).intValue(); }

    /** 묶음 parent 안의 키 하나를 적거나 지운다. 지워서 묶음이 비면 묶음도 지운다. */
    private static void nested(NbtCompound t, String parent, String key, Object v) {
        if (v != null) {
            ItemTools.element(t, parent).put(key, v);
            return;
        }
        if (!(t.tags().get(parent) instanceof NbtCompound c)) return;
        c.remove(key);
        if (c.isEmpty()) t.remove(parent);
    }

    private static void top(NbtCompound t, String key, Object v) {
        if (v == null) t.remove(key);
        else t.put(key, v);
    }

    private static void number(String name, String key) {
        slot(name, t -> t.contains(key, 99) ? t.getInt(key) : null, (t, v) -> top(t, key, v == null ? null : Val.number(v).intValue()));
    }

    /** 블록 엔티티 태그 안의 글자 하나. */
    private static void blockString(String name, String key) {
        slot(name, t -> t.getCompound("BlockEntityTag").contains(key, STRING) ? t.getCompound("BlockEntityTag").getString(key) : null,
                (t, v) -> nested(t, "BlockEntityTag", key, v == null ? null : Val.string(v)));
    }

    private static NbtList strings(List<Object> l) {
        NbtList out = new NbtList(STRING);
        for (Object o : l) out.add(Val.string(o));
        return out;
    }

    private static List<Object> strings(NbtList l) {
        List<Object> out = new ArrayList<>(l.size());
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }

    private static List<Object> ints(int[] a) {
        List<Object> out = new ArrayList<>(a.length);
        for (int i : a) out.add(i);
        return out;
    }

    private static int[] ints(Object l) {
        if (l == null) return new int[0];
        List<Object> v = Val.list(l);
        int[] a = new int[v.size()];
        for (int i = 0; i < a.length; i++) a[i] = Val.number(v.get(i)).intValue();
        return a;
    }

    private static int dye(String name) {
        for (int i = 0; i < 16; i++) if (ItemNames.dyeName(i).equals(name)) return i;
        throw new CodecException("Unknown color: " + name);
    }

    // ------------------------------------------------------------------ 인챈트·속성

    private static Map<String, Object> enchantments(Map<String, Object> levels, boolean show) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("levels", new LinkedHashMap<>(levels));
        m.put("show_in_tooltip", show);
        return m;
    }

    private static void enchantmentSlot(String name, String key, int hide) {
        slot(name, t -> {
            if (!t.contains(key, NbtIo.TAG_LIST)) return null;
            Map<String, Object> levels = new LinkedHashMap<>();
            ItemTag.Enchants e = ItemTag.Enchants.of(t, key);
            for (int i = 0; i < e.size(); i++) if (e.ids()[i] != null) levels.put(e.ids()[i], e.levels()[i]);
            return enchantments(levels, shown(t, hide));
        }, (t, v) -> {
            if (v == null) {
                t.remove(key);
                show(t, hide, true);
                return;
            }
            Map<String, Object> m = Val.map(v);
            Map<String, Integer> levels = new LinkedHashMap<>();
            Map<String, Object> src = m.get("levels") instanceof Map<?, ?> ? Val.map(m.get("levels")) : m;
            for (var e : src.entrySet()) {
                if (e.getValue() instanceof Number n) levels.put(ResourceId.parse(e.getKey()).toString(), n.intValue());
            }
            if (levels.isEmpty()) t.remove(key);
            else t.putList(key, EnchantTools.list(levels));
            show(t, hide, !(m.get("show_in_tooltip") instanceof Boolean b) || b);
        });
    }

    private static final String[] OPERATIONS = {"add_value", "add_multiplied_base", "add_multiplied_total"};

    private static Map<String, Object> attributes(List<ItemTools.AttributeEntry> entries, boolean show) {
        List<Object> l = new ArrayList<>();
        for (var e : entries) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", e.type());
            // 이름으로 만든 UUID 면 그 이름이, 아니면 UUID 가 이 수정자를 가리킨다
            ResourceId named = e.name() == null ? null : ResourceId.tryParse(e.name());
            m.put("id", named != null && modifierId(named.toString()).equals(e.id()) ? named.toString() : "minecraft:" + e.id());
            m.put("amount", e.amount());
            m.put("operation", OPERATIONS[e.operation()]);
            m.put("slot", e.slot() == null ? "any" : e.slot());
            l.add(m);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("modifiers", l);
        m.put("show_in_tooltip", show);
        return m;
    }

    /** 이름으로 가리키는 속성 수정자의 UUID: 이름이 UUID 꼴이면 그것, 아니면 이름에서 만든다. */
    static UUID modifierId(String id) {
        String path = id.startsWith("minecraft:") ? id.substring(10) : id;
        if (path.length() == 36) {
            try {
                return UUID.fromString(path);
            } catch (IllegalArgumentException e) {
                // UUID 가 아닌 이름
            }
        }
        return UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8));
    }

    private static NbtList attributeList(List<Object> modifiers) {
        NbtList out = new NbtList(COMPOUND);
        for (Object o : modifiers) {
            Map<String, Object> m = Val.map(o);
            String op = Val.string(m.get("operation")), slot = m.get("slot") == null ? "any" : Val.string(m.get("slot"));
            int operation = List.of(OPERATIONS).indexOf(op);
            if (operation < 0) throw new CodecException("Unknown operation: " + op);
            // 1.20.1 은 칸 하나 또는 모든 칸만 적을 수 있다 — 묶음 이름은 칸마다 한 줄씩 적는다
            String[] slots = switch (slot) {
                case "any" -> new String[] {null};
                case "hand" -> new String[] {"mainhand", "offhand"};
                case "armor" -> new String[] {"feet", "legs", "chest", "head"};
                case "mainhand", "offhand", "feet", "legs", "chest", "head" -> new String[] {slot};
                default -> throw new CodecException("Unknown slot: " + slot);
            };
            UUID id = modifierId(ResourceId.parse(Val.string(m.get("id"))).toString());
            for (String s : slots) {
                NbtCompound e = new NbtCompound();
                e.putString("AttributeName", Val.string(m.get("type")));
                e.putString("Name", Val.string(m.get("id")));
                e.putDouble("Amount", Val.number(m.get("amount")).doubleValue());
                e.putInt("Operation", operation);
                long hi = id.getMostSignificantBits(), lo = id.getLeastSignificantBits();
                e.putIntArray("UUID", new int[] {(int) (hi >> 32), (int) hi, (int) (lo >> 32), (int) lo});
                if (s != null) e.putString("Slot", s);
                out.add(e);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 안에 든 아이템

    /** 새 판 꼴 {id, count, components} → 1.20.1 저장 NBT. */
    private static NbtCompound saveEmbedded(Object v) {
        if (v instanceof NbtCompound c) return c.copy();
        Map<String, Object> m = Val.map(v);
        String item = ResourceId.parse(Val.string(m.get("id"))).toString();
        NbtCompound out = new NbtCompound(), tag = m.get("tag") instanceof NbtCompound t ? t.copy() : new NbtCompound();
        if (m.get("components") instanceof Map<?, ?>) {
            for (var e : Val.map(m.get("components")).entrySet()) set(item, tag, e.getKey(), e.getValue());
        }
        out.putString("id", item);
        out.putByte("Count", (byte) num(m, "count", 1));
        if (!tag.isEmpty()) out.putCompound("tag", tag);
        return out;
    }

    /** 1.20.1 저장 NBT → {id, count, tag}. */
    private static Map<String, Object> embedded(NbtCompound c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getString("id"));
        m.put("count", (int) c.getByte("Count"));
        if (c.tags().get("tag") instanceof NbtCompound t) m.put("tag", t.copy());
        return m;
    }

    private static List<Object> embeddedAll(NbtList l) {
        List<Object> out = new ArrayList<>(l.size());
        for (int i = 0; i < l.size(); i++) out.add(embedded(l.getCompound(i)));
        return out;
    }

    private static NbtList embeddedList(List<Object> l) {
        NbtList out = new NbtList(COMPOUND);
        for (Object o : l) out.add(saveEmbedded(o));
        return out;
    }

    // ------------------------------------------------------------------ 폭죽·책

    private static final List<String> SHAPES = List.of("small_ball", "large_ball", "star", "creeper", "burst");

    private static Map<String, Object> explosion(NbtCompound e) {
        Map<String, Object> m = new LinkedHashMap<>();
        int type = e.getByte("Type");
        m.put("shape", SHAPES.get(type < 0 || type >= SHAPES.size() ? 0 : type));
        m.put("colors", ints(e.getIntArray("Colors")));
        m.put("fade_colors", ints(e.getIntArray("FadeColors")));
        m.put("has_trail", e.getBoolean("Trail"));
        m.put("has_twinkle", e.getBoolean("Flicker"));
        return m;
    }

    private static NbtCompound saveExplosion(Object v) {
        Map<String, Object> m = Val.map(v);
        NbtCompound e = new NbtCompound();
        int type = SHAPES.indexOf(m.get("shape") == null ? "small_ball" : Val.string(m.get("shape")));
        if (type < 0) throw new CodecException("Unknown shape: " + m.get("shape"));
        e.putByte("Type", (byte) type);
        e.putIntArray("Colors", ints(m.get("colors")));
        int[] fade = ints(m.get("fade_colors"));
        if (fade.length > 0) e.putIntArray("FadeColors", fade);
        if (m.get("has_trail") != null && Val.bool(m.get("has_trail"))) e.putBoolean("Trail", true);
        if (m.get("has_twinkle") != null && Val.bool(m.get("has_twinkle"))) e.putBoolean("Flicker", true);
        return e;
    }

    /** 걸러진 글이 따로 있을 수 있는 글({raw, filtered}) 또는 글자 그대로. */
    private static String raw(Object v) { return v instanceof Map<?, ?> m ? Val.string(m.get("raw")) : Val.string(v); }

    private static NbtList pages(Object v) {
        NbtList out = new NbtList(STRING);
        if (v != null) for (Object o : Val.list(v)) out.add(raw(o));
        return out;
    }

    static {
        // ---- 이름·설명
        slot("custom_name", t -> t.getCompound("display").contains("Name", STRING) ? t.getCompound("display").getString("Name") : null,
                (t, v) -> nested(t, "display", "Name", v == null ? null : Val.string(v)));
        slot("lore", t -> t.getCompound("display").contains("Lore", NbtIo.TAG_LIST) ? strings(t.getCompound("display").getList("Lore", STRING)) : null,
                (t, v) -> nested(t, "display", "Lore", v == null || Val.list(v).isEmpty() ? null : strings(Val.list(v))));
        slot("map_color", t -> t.getCompound("display").contains("MapColor", 99) ? t.getCompound("display").getInt("MapColor") : null,
                (t, v) -> nested(t, "display", "MapColor", v == null ? null : Val.number(v).intValue()));
        slot("dyed_color", t -> {
            if (!t.getCompound("display").contains("color", 99)) return null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rgb", t.getCompound("display").getInt("color"));
            m.put("show_in_tooltip", shown(t, 64));
            return m;
        }, (t, v) -> {
            Map<String, Object> m = v == null ? null : v instanceof Number n ? Map.of("rgb", n) : Val.map(v);
            nested(t, "display", "color", m == null ? null : Val.number(m.get("rgb")).intValue());
            show(t, 64, m == null || flag(m, "show_in_tooltip"));
        });
        slot("hide_additional_tooltip", t -> shown(t, 32) ? null : Map.of(), (t, v) -> show(t, 32, v == null));

        // ---- 수치
        slot("damage", null, (t, v) -> top(t, "Damage", v == null ? null : Math.max(0, Val.number(v).intValue())));
        slot("repair_cost", null, (t, v) -> top(t, "RepairCost", v == null || Val.number(v).intValue() == 0 ? null : Val.number(v).intValue()));
        number("custom_model_data", "CustomModelData");
        number("map_id", "map");
        slot("map_post_processing", t -> t.getBoolean("map_to_lock") ? "lock" : t.contains("map_scale_direction", 99) ? "scale" : null, (t, v) -> {
            t.remove("map_to_lock");
            t.remove("map_scale_direction");
            if (v == null) return;
            if (Val.string(v).equals("lock")) t.putBoolean("map_to_lock", true);
            else t.putInt("map_scale_direction", 1);
        });
        slot("unbreakable", t -> {
            if (!t.getBoolean("Unbreakable")) return null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("show_in_tooltip", shown(t, 4));
            return m;
        }, (t, v) -> {
            top(t, "Unbreakable", v == null ? null : (byte) 1);
            show(t, 4, v == null || flag(Val.map(v), "show_in_tooltip"));
        });
        enchantmentSlot("enchantments", "Enchantments", 1);
        enchantmentSlot("stored_enchantments", "StoredEnchantments", 32);
        slot("attribute_modifiers", null, (t, v) -> {
            Map<String, Object> m = v == null ? null : v instanceof List<?> l ? Map.of("modifiers", l) : Val.map(v);
            top(t, "AttributeModifiers", m == null ? null : attributeList(Val.list(m.get("modifiers"))));
            show(t, 2, m == null || flag(m, "show_in_tooltip"));
        });

        // ---- 블록 엔티티 태그
        blockString("lock", "Lock");
        blockString("note_block_sound", "note_block_sound");
        slot("base_color", t -> t.getCompound("BlockEntityTag").contains("Base", 99) ? ItemNames.dyeName(t.getCompound("BlockEntityTag").getInt("Base")) : null,
                (t, v) -> nested(t, "BlockEntityTag", "Base", v == null ? null : dye(Val.string(v))));
        slot("banner_patterns", t -> {
            if (!t.getCompound("BlockEntityTag").contains("Patterns", NbtIo.TAG_LIST)) return null;
            NbtList l = t.getCompound("BlockEntityTag").getList("Patterns", COMPOUND);
            List<Object> out = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) {
                String pattern = BannerPatterns.byHash(l.getCompound(i).getString("Pattern"));
                if (pattern == null) continue;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("pattern", pattern);
                m.put("color", ItemNames.dyeName(l.getCompound(i).getInt("Color")));
                out.add(m);
            }
            return out;
        }, (t, v) -> {
            if (v == null || Val.list(v).isEmpty()) {
                nested(t, "BlockEntityTag", "Patterns", null);
                return;
            }
            NbtList l = new NbtList(COMPOUND);
            for (Object o : Val.list(v)) {
                Map<String, Object> m = Val.map(o);
                String hash = BannerPatterns.hash(ResourceId.parse(Val.string(m.get("pattern"))).toString());
                if (hash == null) throw new CodecException("Unknown banner pattern: " + m.get("pattern"));
                NbtCompound e = new NbtCompound();
                e.putString("Pattern", hash);
                e.putInt("Color", dye(Val.string(m.get("color"))));
                l.add(e);
            }
            nested(t, "BlockEntityTag", "Patterns", l);
        });
        slot("pot_decorations", t -> t.getCompound("BlockEntityTag").contains("sherds", NbtIo.TAG_LIST)
                        ? strings(t.getCompound("BlockEntityTag").getList("sherds", STRING)) : null,
                (t, v) -> nested(t, "BlockEntityTag", "sherds", v == null || Val.list(v).isEmpty() ? null : strings(Val.list(v))));
        slot("container", t -> {
            if (!t.getCompound("BlockEntityTag").contains("Items", NbtIo.TAG_LIST)) return null;
            NbtList l = t.getCompound("BlockEntityTag").getList("Items", COMPOUND);
            List<Object> out = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("slot", l.getCompound(i).getByte("Slot") & 255);
                m.put("item", embedded(l.getCompound(i)));
                out.add(m);
            }
            return out;
        }, (t, v) -> {
            if (v == null) {
                nested(t, "BlockEntityTag", "Items", null);
                return;
            }
            NbtList l = new NbtList(COMPOUND);
            for (Object o : Val.list(v)) {
                Map<String, Object> m = Val.map(o);
                NbtCompound e = saveEmbedded(m.get("item"));
                e.putByte("Slot", (byte) num(m, "slot", 0));
                l.add(e);
            }
            nested(t, "BlockEntityTag", "Items", l);
        });
        slot("container_loot", t -> {
            NbtCompound be = t.getCompound("BlockEntityTag");
            if (!be.contains("LootTable", STRING)) return null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("loot_table", be.getString("LootTable"));
            m.put("seed", be.getLong("LootTableSeed"));
            return m;
        }, (t, v) -> {
            Map<String, Object> m = v == null ? null : Val.map(v);
            nested(t, "BlockEntityTag", "LootTable", m == null ? null : Val.string(m.get("loot_table")));
            long seed = m == null || m.get("seed") == null ? 0L : Val.number(m.get("seed")).longValue();
            nested(t, "BlockEntityTag", "LootTableSeed", seed == 0L ? null : seed);
        });
        slot("bees", t -> t.getCompound("BlockEntityTag").contains("Bees", NbtIo.TAG_LIST) ? t.getCompound("BlockEntityTag").getList("Bees", COMPOUND).copy() : null,
                (t, v) -> nested(t, "BlockEntityTag", "Bees", v == null ? null : v instanceof NbtList l ? l.copy() : Snbt.fromJsonLike(v)));

        // ---- 태그 통째·엔티티·블록 상태
        slot("custom_data", t -> t.isEmpty() ? null : t.copy(), (t, v) -> {
            t.tags().clear();
            if (v != null) t.tags().putAll((v instanceof NbtCompound c ? c.copy() : (NbtCompound) Snbt.fromJsonLike(v)).tags());
        });
        for (String[] e : new String[][] {{"block_entity_data", "BlockEntityTag"}, {"entity_data", "EntityTag"}}) {
            slot(e[0], t -> t.tags().get(e[1]) instanceof NbtCompound c ? c.copy() : null,
                    (t, v) -> top(t, e[1], v == null ? null : v instanceof NbtCompound c ? c.copy() : Snbt.fromJsonLike(v)));
        }
        slot("block_state", t -> {
            if (!(t.tags().get("BlockStateTag") instanceof NbtCompound c)) return null;
            Map<String, Object> m = new LinkedHashMap<>();
            for (var e : c.tags().entrySet()) if (e.getValue() instanceof String || e.getValue() instanceof Number) m.put(e.getKey(), e.getValue().toString());
            return m;
        }, (t, v) -> {
            if (v == null || Val.map(v).isEmpty()) {
                t.remove("BlockStateTag");
                return;
            }
            NbtCompound c = new NbtCompound();
            for (var e : Val.map(v).entrySet()) c.putString(e.getKey(), Val.string(e.getValue()));
            t.putCompound("BlockStateTag", c);
        });
        slot("recipes", t -> t.contains("Recipes", NbtIo.TAG_LIST) ? strings(t.getList("Recipes", STRING)) : null,
                (t, v) -> top(t, "Recipes", v == null ? null : strings(Val.list(v))));

        // ---- 물약·스튜
        slot("potion_contents", t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            if (t.contains("Potion", STRING)) m.put("potion", PotionItems.potion(t.getString("Potion")));
            if (t.contains("CustomPotionColor", 99)) m.put("custom_color", t.getInt("CustomPotionColor"));
            List<Object> effects = new ArrayList<>();
            for (MobEffectInstance e : PotionItems.customEffects(t)) {
                Map<String, Object> x = new LinkedHashMap<>();
                x.put("id", e.effect().name());
                x.put("amplifier", e.amplifier());
                x.put("duration", e.duration());
                x.put("ambient", e.ambient());
                x.put("show_particles", e.visible());
                x.put("show_icon", e.showIcon());
                effects.add(x);
            }
            if (!effects.isEmpty()) m.put("custom_effects", effects);
            return m.isEmpty() ? null : m;
        }, (t, v) -> {
            t.remove("Potion");
            t.remove("CustomPotionColor");
            t.remove("CustomPotionEffects");
            if (v == null) return;
            Map<String, Object> m = v instanceof String s ? Map.of("potion", s) : Val.map(v);
            if (m.get("potion") != null) t.putString("Potion", ResourceId.parse(Val.string(m.get("potion"))).toString());
            if (m.get("custom_color") != null) t.putInt("CustomPotionColor", Val.number(m.get("custom_color")).intValue());
            if (m.get("custom_effects") == null) return;
            List<MobEffectInstance> effects = new ArrayList<>();
            for (Object o : Val.list(m.get("custom_effects"))) {
                Map<String, Object> x = Val.map(o);
                effects.add(new MobEffectInstance(effect(x.get("id")), num(x, "duration", 0), num(x, "amplifier", 0),
                        x.get("ambient") != null && Val.bool(x.get("ambient")), flag(x, "show_particles"),
                        x.get("show_icon") == null ? flag(x, "show_particles") : Val.bool(x.get("show_icon"))));
            }
            PotionItems.putCustomEffects(t, effects);
        });
        slot("suspicious_stew_effects", t -> {
            NbtList l = t.getList("Effects", COMPOUND);
            if (l.size() == 0) return null;
            List<Object> out = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) {
                MobEffect e = MobEffect.byId(l.getCompound(i).getInt("EffectId"));
                if (e == null) continue;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", e.name());
                m.put("duration", l.getCompound(i).contains("EffectDuration", 99) ? l.getCompound(i).getInt("EffectDuration") : 160);
                out.add(m);
            }
            return out;
        }, (t, v) -> {
            if (v == null) {
                t.remove("Effects");
                return;
            }
            NbtList l = new NbtList(COMPOUND);
            for (Object o : Val.list(v)) {
                NbtCompound e = new NbtCompound();
                e.putInt("EffectId", effect(Val.map(o).get("id")).registryId());
                e.putInt("EffectDuration", num(Val.map(o), "duration", 160));
                l.add(e);
            }
            t.putList("Effects", l);
        });

        // ---- 책·폭죽
        slot("written_book_content", t -> {
            if (!t.contains("title", STRING) && !t.contains("author", STRING) && !t.contains("generation", 99)) return null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("title", t.getString("title"));
            m.put("author", t.getString("author"));
            m.put("generation", t.getInt("generation"));
            m.put("pages", strings(t.getList("pages", STRING)));
            m.put("resolved", t.getBoolean("resolved"));
            return m;
        }, (t, v) -> {
            for (String k : new String[] {"title", "filtered_title", "author", "generation", "pages", "filtered_pages", "resolved"}) t.remove(k);
            if (v == null) return;
            Map<String, Object> m = Val.map(v);
            t.putString("title", m.get("title") == null ? "" : raw(m.get("title")));
            t.putString("author", m.get("author") == null ? "" : Val.string(m.get("author")));
            if (num(m, "generation", 0) != 0) t.putInt("generation", num(m, "generation", 0));
            t.putList("pages", pages(m.get("pages")));
            if (m.get("resolved") != null && Val.bool(m.get("resolved"))) t.putBoolean("resolved", true);
        });
        slot("writable_book_content", t -> {
            if (!t.contains("pages", NbtIo.TAG_LIST)) return null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("pages", strings(t.getList("pages", STRING)));
            return m;
        }, (t, v) -> top(t, "pages", v == null ? null : pages(Val.map(v).get("pages"))));
        slot("fireworks", t -> {
            if (!(t.tags().get("Fireworks") instanceof NbtCompound f)) return null;
            List<Object> explosions = new ArrayList<>();
            NbtList l = f.getList("Explosions", COMPOUND);
            for (int i = 0; i < l.size(); i++) explosions.add(explosion(l.getCompound(i)));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("flight_duration", (int) f.getByte("Flight"));
            m.put("explosions", explosions);
            return m;
        }, (t, v) -> {
            if (v == null) {
                t.remove("Fireworks");
                return;
            }
            NbtCompound f = new NbtCompound();
            NbtList l = new NbtList(COMPOUND);
            if (Val.map(v).get("explosions") != null) for (Object o : Val.list(Val.map(v).get("explosions"))) l.add(saveExplosion(o));
            f.putByte("Flight", (byte) num(Val.map(v), "flight_duration", 0));
            if (l.size() > 0) f.putList("Explosions", l);
            t.putCompound("Fireworks", f);
        });
        slot("firework_explosion", t -> t.tags().get("Explosion") instanceof NbtCompound e ? explosion(e) : null,
                (t, v) -> top(t, "Explosion", v == null ? null : saveExplosion(v)));

        // ---- 안에 든 아이템
        slot("bundle_contents", t -> t.contains("Items", NbtIo.TAG_LIST) ? embeddedAll(t.getList("Items", COMPOUND)) : null,
                (t, v) -> top(t, "Items", v == null || Val.list(v).isEmpty() ? null : embeddedList(Val.list(v))));
        slot("charged_projectiles", t -> t.getBoolean("Charged") ? embeddedAll(t.getList("ChargedProjectiles", COMPOUND)) : null, (t, v) -> {
            boolean loaded = v != null && !Val.list(v).isEmpty();
            top(t, "ChargedProjectiles", loaded ? embeddedList(Val.list(v)) : null);
            top(t, "Charged", loaded ? (byte) 1 : null);
        });

        // ---- 그 밖
        slot("instrument", t -> t.contains("instrument", STRING) ? t.getString("instrument") : null,
                (t, v) -> top(t, "instrument", v == null ? null : Val.string(v)));
        slot("trim", t -> {
            if (!(t.tags().get("Trim") instanceof NbtCompound c)) return null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("material", c.getString("material"));
            m.put("pattern", c.getString("pattern"));
            return m;
        }, (t, v) -> {
            if (v == null) {
                t.remove("Trim");
                return;
            }
            NbtCompound c = new NbtCompound();
            c.putString("material", Val.string(Val.map(v).get("material")));
            c.putString("pattern", Val.string(Val.map(v).get("pattern")));
            t.putCompound("Trim", c);
        });
        slot("map_decorations", t -> t.contains("Decorations", NbtIo.TAG_LIST) ? t.getList("Decorations", COMPOUND).copy() : null,
                (t, v) -> top(t, "Decorations", v == null ? null : v instanceof NbtList l ? l.copy() : Snbt.fromJsonLike(v)));
        slot("profile", t -> t.tags().get("SkullOwner") instanceof NbtCompound c ? c.copy() : t.tags().get("SkullOwner"),
                (t, v) -> top(t, "SkullOwner", v instanceof NbtCompound c ? c.copy() : v instanceof Map<?, ?> ? profile(Val.map(v)) : v));
        slot("lodestone_tracker", t -> {
            if (!t.contains("LodestoneTracked") && !t.contains("LodestonePos")) return null;
            Map<String, Object> m = new LinkedHashMap<>();
            if (t.contains("LodestonePos") && t.contains("LodestoneDimension")) {
                NbtCompound p = t.getCompound("LodestonePos");
                Map<String, Object> target = new LinkedHashMap<>();
                target.put("dimension", t.getString("LodestoneDimension"));
                target.put("pos", new ArrayList<Object>(List.of(p.getInt("X"), p.getInt("Y"), p.getInt("Z"))));
                m.put("target", target);
            }
            m.put("tracked", t.getBoolean("LodestoneTracked"));
            return m;
        }, (t, v) -> {
            t.remove("LodestonePos");
            t.remove("LodestoneDimension");
            t.remove("LodestoneTracked");
            if (v == null) return;
            Map<String, Object> m = Val.map(v);
            if (m.get("target") != null) {
                int[] pos = ints(Val.map(m.get("target")).get("pos"));
                NbtCompound p = new NbtCompound();
                p.putInt("X", pos[0]);
                p.putInt("Y", pos[1]);
                p.putInt("Z", pos[2]);
                t.putCompound("LodestonePos", p);
                t.putString("LodestoneDimension", Val.string(Val.map(m.get("target")).get("dimension")));
            }
            t.putBoolean("LodestoneTracked", flag(m, "tracked"));
        });
    }

    private static MobEffect effect(Object id) {
        MobEffect e = MobEffect.byName(ResourceId.parse(Val.string(id)).toString());
        if (e == null) throw new CodecException("Unknown effect: " + id);
        return e;
    }

    /** {name, id, properties} → NbtUtils.writeGameProfile 꼴 {Name, Id, Properties}. */
    private static NbtCompound profile(Map<String, Object> m) {
        NbtCompound c = new NbtCompound();
        if (m.get("name") != null) c.putString("Name", Val.string(m.get("name")));
        if (m.get("id") != null) c.putIntArray("Id", ints(m.get("id")));
        if (m.get("properties") != null) {
            NbtCompound props = new NbtCompound();
            for (Object o : Val.list(m.get("properties"))) {
                Map<String, Object> p = Val.map(o);
                NbtCompound e = new NbtCompound();
                e.putString("Value", Val.string(p.get("value")));
                if (p.get("signature") != null) e.putString("Signature", Val.string(p.get("signature")));
                ItemTools.list(props, Val.string(p.get("name")), COMPOUND).add(e);
            }
            if (!props.isEmpty()) c.putCompound("Properties", props);
        }
        return c;
    }
}
