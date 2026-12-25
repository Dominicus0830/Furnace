// Bukkit PersistentDataContainer 를 Furnace 영속 데이터 위에 덮어씌우는 층 — 읽기는 원본(읽기 전용 보기)을 보고, 쓰기는 모아 두었다가
// 아이템 메타를 ItemStack 에 돌려놓을 때(applyTo) 한꺼번에 적용한다. 원본이 없으면(새 컨테이너·중첩) 메모리 안 값만 쓴다.
package org.domi.furnace.compat.paper;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.ListPersistentDataType;
import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.domi.furnace.api.persistence.PersistentDataView;

public final class ItemPdc implements PersistentDataContainer, PersistentDataAdapterContext, PdcBody {

    /** 바뀐 값: Furnace 종류와 기본 종류 값. 지운 키는 null. */
    private record Value(org.domi.furnace.api.persistence.PersistentDataType<?> type, Object value) {}

    /** 단일 값 종류(NBT 태그 번호 순서 — 1~12 중 목록(9)을 뺀 것). */
    private static final org.domi.furnace.api.persistence.PersistentDataType<?>[] SCALARS = {
        org.domi.furnace.api.persistence.PersistentDataType.BYTE, org.domi.furnace.api.persistence.PersistentDataType.SHORT,
        org.domi.furnace.api.persistence.PersistentDataType.INTEGER, org.domi.furnace.api.persistence.PersistentDataType.LONG,
        org.domi.furnace.api.persistence.PersistentDataType.FLOAT, org.domi.furnace.api.persistence.PersistentDataType.DOUBLE,
        org.domi.furnace.api.persistence.PersistentDataType.STRING, org.domi.furnace.api.persistence.PersistentDataType.BYTE_ARRAY,
        org.domi.furnace.api.persistence.PersistentDataType.INTEGER_ARRAY, org.domi.furnace.api.persistence.PersistentDataType.LONG_ARRAY,
        org.domi.furnace.api.persistence.PersistentDataType.TAG_CONTAINER};

    /** 이 종류로 저장될 값 — 호출 스레드에서 미리 만들어 두었다가(prepare) 소유 스레드에서 넣는다. */
    record Prepared(org.domi.furnace.api.persistence.PersistentDataType<?> type, Object stored) {}

    private final PersistentDataView view;
    private final Map<String, Value> changes = new LinkedHashMap<>();

    public ItemPdc(PersistentDataView view) { this.view = view; }

    /** 감싼 CraftPersistentDataContainer 의 어댑터 문맥(없으면 이 몸 — 감싸지 않은 내부 쓰임). */
    private PersistentDataAdapterContext context;

    @Override
    public void useContext(PersistentDataAdapterContext context) { this.context = context; }

    private PersistentDataAdapterContext ctx() { return context != null ? context : this; }

    public ItemPdc copy() {
        ItemPdc c = new ItemPdc(view);
        for (var e : changes.entrySet()) c.changes.put(e.getKey(), e.getValue() == null ? null : copyValue(e.getValue()));
        return c;
    }

    private static Value copyValue(Value v) { return new Value(v.type(), copyPrim(v.value())); }

    /** 값의 깊은 복사: 중첩 컨테이너·배열·목록을 새로 만든다(꺼낸 값을 고쳐도 저장된 값이 안 바뀌게). */
    private static Object copyPrim(Object o) {
        if (o instanceof ItemPdc p) return p.copy();
        if (o instanceof org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer w && PdcViews.body(w) instanceof ItemPdc p) return p.copy();
        if (o instanceof PersistentDataContainer c) return copyNested(c);
        if (o instanceof byte[] a) return a.clone();
        if (o instanceof int[] a) return a.clone();
        if (o instanceof long[] a) return a.clone();
        if (o instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object e : l) out.add(copyPrim(Objects.requireNonNull(e, "a list cannot contain null")));
            return out;
        }
        return o;
    }

    public boolean dirty() { return !changes.isEmpty(); }

    // ------------------------------------------------------------------ 종류 대응

    /** Bukkit 종류 → 저장 종류. 목록 종류는 원소의 기본 종류로 따진다(BOOLEAN 목록은 byte 목록). */
    static org.domi.furnace.api.persistence.PersistentDataType<?> furnaceType(PersistentDataType<?, ?> type) {
        if (type instanceof ListPersistentDataType<?, ?> l) {
            return org.domi.furnace.api.persistence.PersistentDataType.list(furnaceType(l.elementType()));
        }
        Class<?> primitive = type.getPrimitiveType();
        if (primitive == PersistentDataContainer[].class) {
            return org.domi.furnace.api.persistence.PersistentDataType.list(org.domi.furnace.api.persistence.PersistentDataType.TAG_CONTAINER);
        }
        if (List.class.isAssignableFrom(primitive)) throw new IllegalArgumentException("list types must be created with PersistentDataType.LIST: " + type);
        return furnaceType(primitive);
    }

    private static org.domi.furnace.api.persistence.PersistentDataType<?> furnaceType(Class<?> primitive) {
        if (primitive == Byte.class) return org.domi.furnace.api.persistence.PersistentDataType.BYTE;
        if (primitive == Short.class) return org.domi.furnace.api.persistence.PersistentDataType.SHORT;
        if (primitive == Integer.class) return org.domi.furnace.api.persistence.PersistentDataType.INTEGER;
        if (primitive == Long.class) return org.domi.furnace.api.persistence.PersistentDataType.LONG;
        if (primitive == Float.class) return org.domi.furnace.api.persistence.PersistentDataType.FLOAT;
        if (primitive == Double.class) return org.domi.furnace.api.persistence.PersistentDataType.DOUBLE;
        if (primitive == String.class) return org.domi.furnace.api.persistence.PersistentDataType.STRING;
        if (primitive == byte[].class) return org.domi.furnace.api.persistence.PersistentDataType.BYTE_ARRAY;
        if (primitive == int[].class) return org.domi.furnace.api.persistence.PersistentDataType.INTEGER_ARRAY;
        if (primitive == long[].class) return org.domi.furnace.api.persistence.PersistentDataType.LONG_ARRAY;
        if (PersistentDataContainer.class.isAssignableFrom(primitive)) return org.domi.furnace.api.persistence.PersistentDataType.TAG_CONTAINER;
        throw new IllegalArgumentException("cannot be stored as a primitive type: " + primitive.getName());
    }

    private static PersistentDataType<?, ?> bukkitType(org.domi.furnace.api.persistence.PersistentDataType<?> t) {
        if (t.elementType() != null) return PersistentDataType.LIST.listTypeFrom(bukkitType(t.elementType()));
        if (t == org.domi.furnace.api.persistence.PersistentDataType.BYTE) return PersistentDataType.BYTE;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.SHORT) return PersistentDataType.SHORT;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.INTEGER) return PersistentDataType.INTEGER;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.LONG) return PersistentDataType.LONG;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.FLOAT) return PersistentDataType.FLOAT;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.DOUBLE) return PersistentDataType.DOUBLE;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.STRING) return PersistentDataType.STRING;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.BYTE_ARRAY) return PersistentDataType.BYTE_ARRAY;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.INTEGER_ARRAY) return PersistentDataType.INTEGER_ARRAY;
        if (t == org.domi.furnace.api.persistence.PersistentDataType.LONG_ARRAY) return PersistentDataType.LONG_ARRAY;
        return PersistentDataType.TAG_CONTAINER;
    }

    /** 키가 뜻하는 값(바뀐 것 → 원본). 없으면 null. 원본 값은 종류 없이 한 번에 읽고(raw) 모양에서 종류를 정한다. */
    private Value lookup(String key) {
        if (changes.containsKey(key)) return changes.get(key);
        if (view == null) return null;
        Object raw = view.raw(key);
        if (raw == null) return null;
        Object v = fromView(raw);
        return new Value(typeOf(v), v);
    }

    /** 메모리 값의 종류: 단일 값은 그 종류, 중첩 컨테이너는 TAG_CONTAINER, 목록은 첫 원소 종류의 목록(빈 목록은 byte 목록). */
    static org.domi.furnace.api.persistence.PersistentDataType<?> typeOf(Object v) {
        if (v instanceof List<?> l) {
            // 원소 종류는 첫 "비지 않은" 원소로 — [[],["a"]] 의 첫 원소(빈 목록)가 종류를 정하지 않는다
            org.domi.furnace.api.persistence.PersistentDataType<?> elem = null;
            for (Object e : l) {
                if (!(e instanceof List<?> x && x.isEmpty())) {
                    elem = typeOf(e);
                    break;
                }
            }
            if (elem == null) elem = l.isEmpty() ? SCALARS[0] : org.domi.furnace.api.persistence.PersistentDataType.list(SCALARS[0]);
            return org.domi.furnace.api.persistence.PersistentDataType.list(elem);
        }
        if (v instanceof PersistentDataContainer || v instanceof PersistentDataView) return org.domi.furnace.api.persistence.PersistentDataType.TAG_CONTAINER;
        return furnaceType(v.getClass());
    }

    /** 원본에서 읽은 값을 메모리 값으로 — 중첩 컨테이너는 복사한다. */
    private static Object fromView(Object v) {
        if (v instanceof PersistentDataView c) return detached(c);
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object e : l) out.add(fromView(e));
            return out;
        }
        return v;
    }

    /** get 용 깊은 검사: 값이 want 종류로 읽히는가(빈 목록은 어떤 목록 종류로도 읽힌다 — NBT 의 빈 목록은 원소 종류가 없다. 목록의 목록은 안쪽까지 같은 규칙). */
    private static boolean matches(Value v, org.domi.furnace.api.persistence.PersistentDataType<?> want) { return deepMatches(v.value(), want); }

    private static boolean deepMatches(Object value, org.domi.furnace.api.persistence.PersistentDataType<?> want) {
        if (want.elementType() == null) return !(value instanceof List) && typeOf(value).equals(want);
        if (!(value instanceof List<?> l)) return false;
        for (Object e : l) if (!deepMatches(e, want.elementType())) return false;
        return true;
    }

    /**
     * has 용 얕은 검사(Paper matchesListTag): 바깥 목록의 원소 종류만 본다 — 원하는 원소가 목록이면 저장된 원소도 목록이기만 하면 참이고
     * 안쪽 원소 종류는 get 때 걸린다. 빈 목록은 어떤 목록 종류와도 맞는다.
     */
    private static boolean shallowMatches(Object value, org.domi.furnace.api.persistence.PersistentDataType<?> want) {
        if (want.elementType() == null) return !(value instanceof List) && typeOf(value).equals(want);
        if (!(value instanceof List<?> l)) return false;
        if (l.isEmpty()) return true;
        Object first = l.get(0);
        var elem = want.elementType();
        return elem.elementType() != null ? first instanceof List : !(first instanceof List) && typeOf(first).equals(elem);
    }

    /** 중첩 컨테이너를 메모리로 복사한다 — 원본(엔티티 콜백 안의 살아 있는 값)을 콜백 밖으로 들고 나가지 않게. */
    private static ItemPdc detached(PersistentDataView nested) {
        ItemPdc copy = new ItemPdc(null);
        ItemPdc src = new ItemPdc(nested);
        for (String k : nested.keys()) {
            Value v = src.lookup(k);
            if (v != null) copy.changes.put(k, copyValue(v));
        }
        return copy;
    }

    private boolean exists(String key) {
        if (changes.containsKey(key)) return changes.get(key) != null;
        return view != null && view.raw(key) != null;
    }

    // ------------------------------------------------------------------ Bukkit PersistentDataContainer

    @Override
    public <P, C> void set(NamespacedKey key, PersistentDataType<P, C> type, C value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(type, "type");
        put(key.toString(), prepare(type, value, ctx()));
    }

    /** 호출 스레드에서 값을 저장 꼴로 바꿔 둔다(사용자 종류의 코드·종류 검사가 소유 스레드에서 돌지 않게). 값은 복사된다. */
    static <P, C> Prepared prepare(PersistentDataType<P, C> type, C value, PersistentDataAdapterContext context) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(value, "value");
        var ft = furnaceType(type);
        P prim = type.toPrimitive(value, context);
        Object stored = prim instanceof PersistentDataContainer[] arr ? java.util.Arrays.asList(arr) : prim;
        return new Prepared(ft, copyPrim(Objects.requireNonNull(stored, "toPrimitive returned null")));
    }

    void put(String key, Prepared p) { changes.put(key, new Value(p.type(), p.stored())); }

    @Override
    public <P, C> boolean has(NamespacedKey key, PersistentDataType<P, C> type) {
        Value v = lookup(key.toString());
        return v != null && shallowMatches(v.value(), furnaceType(type));
    }

    @Override
    public boolean has(NamespacedKey key) { return exists(key.toString()); }

    @SuppressWarnings("unchecked")
    @Override
    public <P, C> C get(NamespacedKey key, PersistentDataType<P, C> type) {
        Value v = lookup(key.toString());
        if (v == null) {
            if (exists(key.toString())) throw new IllegalArgumentException("The found object is of a type Furnace's compat layer does not read (" + key + ")");
            return null;
        }
        if (!matches(v, furnaceType(type))) {
            throw new IllegalArgumentException("The found object is of the type " + v.type() + ", which is not the expected " + type.getPrimitiveType().getSimpleName());
        }
        Object prim = exposed(copyPrim(v.value()));
        if (type.getPrimitiveType() == PersistentDataContainer[].class) prim = ((List<?>) prim).toArray(new PersistentDataContainer[0]);
        return type.fromPrimitive((P) prim, ctx());
    }

    /** 꺼내는 값의 중첩 묶음을 플러그인이 받는 CraftPersistentDataContainer 로 감싼다(Paper 와 같은 클래스). */
    private static Object exposed(Object o) {
        if (o instanceof ItemPdc p) return PdcViews.craft(p);
        if (o instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object e : l) out.add(exposed(e));
            return out;
        }
        return o;
    }

    @Override
    public <P, C> C getOrDefault(NamespacedKey key, PersistentDataType<P, C> type, C defaultValue) {
        C v = get(key, type);
        return v != null ? v : defaultValue;
    }

    /** 지금 있는 키(키 형식과 상관없이). */
    private Set<String> rawKeys() {
        Set<String> keys = new LinkedHashSet<>();
        if (view != null) keys.addAll(view.keys());
        for (var e : changes.entrySet()) {
            if (e.getValue() == null) keys.remove(e.getKey());
            else keys.add(e.getKey());
        }
        return keys;
    }

    @Override
    public Set<NamespacedKey> getKeys() {
        // Paper: split(":", 2) 가 둘로 나뉠 때만 키로 낸다(콜론이 없는 원시 키는 빠지고, 형식이 틀린 이름은 NamespacedKey 가 IllegalArgumentException)
        Set<NamespacedKey> out = new LinkedHashSet<>();
        for (String k : rawKeys()) {
            String[] parts = k.split(":", 2);
            if (parts.length == 2) out.add(new NamespacedKey(parts[0], parts[1]));
        }
        return out;
    }

    @Override
    public void remove(NamespacedKey key) {
        Objects.requireNonNull(key, "key");
        if (exists(key.toString())) changes.put(key.toString(), null);
    }

    @Override
    public void removeRaw(String key) {
        if (exists(key)) changes.put(key, null);
    }

    @Override
    public boolean isEmpty() {
        if (view != null) {
            for (String k : view.keys()) if (!changes.containsKey(k) || changes.get(k) != null) return false;
        }
        for (var e : changes.entrySet()) if (e.getValue() != null) return false;
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public void copyTo(PersistentDataContainer other, boolean replace) {
        Objects.requireNonNull(other, "other");
        if (other instanceof org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer w) other = PdcViews.body(w);
        if (other instanceof ItemPdc o) {
            // Paper 는 원시 맵을 그대로 복사한다(콜론 없는 키도 옮겨진다)
            for (String k : rawKeys()) {
                if (!replace && o.exists(k)) continue;
                Value v = lookup(k);
                if (v == null) throw new org.domi.furnace.compat.paper.UnsupportedFeature("PersistentDataContainer#copyTo(" + k + ")", "the compat layer cannot read the value kind of this key (list of lists, etc.)");
                o.changes.put(k, copyValue(v));
            }
            return;
        }
        for (NamespacedKey k : getKeys()) {
            if (!replace && other.has(k)) continue;
            Value v = lookup(k.toString());
            if (v == null) throw new org.domi.furnace.compat.paper.UnsupportedFeature("PersistentDataContainer#copyTo(" + k + ")", "the compat layer cannot read the value kind of this key (list of lists, etc.)");
            other.set(k, (PersistentDataType) bukkitType(v.type()), v.value());
        }
    }

    @Override
    public PersistentDataAdapterContext getAdapterContext() { return ctx(); }

    @Override
    public PersistentDataContainer newPersistentDataContainer() { return PdcViews.craft(new ItemPdc(null)); }

    // ------------------------------------------------------------------ Furnace 로 쓰기

    /** 바뀐 것을 Furnace 컨테이너에 적용한다(ItemStack#withPersistentData 콜백 안에서). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void applyTo(org.domi.furnace.api.persistence.PersistentDataContainer target) {
        for (var e : changes.entrySet()) {
            Value v = e.getValue();
            if (v == null) {
                target.remove(e.getKey());
                continue;
            }
            target.setRaw(e.getKey(), toFurnace(v.value(), target));
        }
    }

    /** 메모리 값 → Furnace 값(중첩 컨테이너는 target 이 만든 빈 컨테이너에 채운다). */
    private static Object toFurnace(Object o, org.domi.furnace.api.persistence.PersistentDataContainer target) {
        if (o instanceof PersistentDataContainer nested) {
            var child = target.newContainer();
            ((ItemPdc) (nested instanceof ItemPdc ip ? ip : copyNested(nested))).applyTo(child);
            return child;
        }
        if (o instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object e : l) out.add(toFurnace(e, target));
            return out;
        }
        return o;
    }

    /** 사용자가 직접 구현한 컨테이너(드묾)는 복사해서 쓴다. */
    private static ItemPdc copyNested(PersistentDataContainer other) {
        ItemPdc c = new ItemPdc(null);
        other.copyTo(c, true);
        return c;
    }


    // ------------------------------------------------------------------ Furnace NBT compound (블록 엔티티 PublicBukkitValues)

    /** Furnace NBT compound(블록 엔티티 PublicBukkitValues 사본) → 메모리 컨테이너. */
    static ItemPdc fromNbt(org.domi.furnace.api.nbt.NbtCompound c) {
        ItemPdc out = new ItemPdc(null);
        for (var e : c.entries()) {
            Object v = fromNbtValue(e.getValue());
            out.changes.put(e.getKey(), new Value(typeOf(v), v));
        }
        return out;
    }

    private static Object fromNbtValue(Object v) {
        if (v instanceof org.domi.furnace.api.nbt.NbtCompound c) return fromNbt(c);
        if (v instanceof org.domi.furnace.api.nbt.NbtList l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object x : l.values()) out.add(fromNbtValue(x));
            return out;
        }
        return copyPrim(v);
    }

    /** 지금 내용 → Furnace NBT compound. */
    org.domi.furnace.api.nbt.NbtCompound toNbt() {
        var out = new org.domi.furnace.api.nbt.NbtCompound();
        for (String k : rawKeys()) {
            Value v = lookup(k);
            if (v != null) out.put(k, toNbtValue(v.value()));
        }
        return out;
    }

    private static Object toNbtValue(Object o) {
        if (o instanceof ItemPdc p) return p.toNbt();
        if (o instanceof PersistentDataContainer c) return copyNested(c).toNbt();
        if (o instanceof List<?> l) {
            var out = new org.domi.furnace.api.nbt.NbtList();
            for (Object e : l) out.add(toNbtValue(e));
            return out;
        }
        return copyPrim(o);
    }

    // ------------------------------------------------------------------ NBT 바이트 (serializeToBytes / readFromBytes)

    private static final int TAG_END = 0, TAG_BYTE = 1, TAG_SHORT = 2, TAG_INT = 3, TAG_LONG = 4, TAG_FLOAT = 5, TAG_DOUBLE = 6,
            TAG_BYTE_ARRAY = 7, TAG_STRING = 8, TAG_LIST = 9, TAG_COMPOUND = 10, TAG_INT_ARRAY = 11, TAG_LONG_ARRAY = 12;
    private static final int MAX_DEPTH = 512;

    /** SCALARS 와 같은 순서의 NBT 태그 번호. */
    private static final int[] SCALAR_TAGS = {TAG_BYTE, TAG_SHORT, TAG_INT, TAG_LONG, TAG_FLOAT, TAG_DOUBLE, TAG_STRING,
            TAG_BYTE_ARRAY, TAG_INT_ARRAY, TAG_LONG_ARRAY, TAG_COMPOUND};

    private static int tagId(org.domi.furnace.api.persistence.PersistentDataType<?> t) {
        if (t.elementType() != null) return TAG_LIST;
        for (int i = 0; i < SCALARS.length; i++) if (SCALARS[i] == t) return SCALAR_TAGS[i];
        throw new IllegalArgumentException("unknown type: " + t);
    }

    /** 값 하나의 NBT 태그 번호(값의 모양으로 — 목록의 안쪽 목록은 저마다 자기 원소 종류를 가진다). */
    private static int tagOf(Object v) { return v instanceof List ? TAG_LIST : tagId(typeOf(v)); }

    /**
     * 내용을 Paper 와 같은 바이트로 낸다: 압축 없는 이름 없는 compound(종류 10, 빈 이름, 항목들, 끝 0).
     * 항목 순서는 Paper 가 쓰는 해시 맵 순서를 따른다. 호환 계층이 읽지 못하는 값 종류가 있으면 IOException.
     */
    @Override
    public byte[] serializeToBytes() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(TAG_COMPOUND);
            out.writeUTF("");
            writeCompound(out, 0);
        }
        return bytes.toByteArray();
    }

    @Override
    public void readFromBytes(byte[] bytes, boolean clear) throws IOException {
        if (clear) clearAll();   // Paper 는 파싱 전에 비운다 — 잘린 바이트에 실패해도 컨테이너는 이미 비어 있다
        mergeFrom(parse(bytes), false);
    }

    void clearAll() {
        for (String k : rawKeys()) changes.put(k, null);
    }

    /** parsed 의 내용을 넣는다(clear 면 먼저 비운다). */
    void mergeFrom(ItemPdc parsed, boolean clear) {
        if (clear) clearAll();
        for (var e : parsed.changes.entrySet()) changes.put(e.getKey(), copyValue(e.getValue()));
    }

    private void writeCompound(DataOutputStream out, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("the container is nested too deeply");
        Map<String, Value> ordered = new HashMap<>();
        for (String k : rawKeys()) {
            Value v = lookup(k);
            if (v == null) throw new IOException("cannot be exported because the compat layer cannot read this value type: " + k);
            ordered.put(k, v);
        }
        // Paper: customDataTags(java.util.HashMap) 순회 순서로 new CompoundTag()(fastutil Object2ObjectOpenHashMap(8, 0.8f))에 put → 그 keySet 순서로 쓴다
        for (String k : PaperCompoundOrder.order(ordered.keySet())) {
            Value v = ordered.get(k);
            out.writeByte(tagOf(v.value()));
            out.writeUTF(k);
            writePayload(out, v.value(), depth);
        }
        out.writeByte(TAG_END);
    }

    private static void writePayload(DataOutputStream out, Object v, int depth) throws IOException {
        switch (tagOf(v)) {
            case TAG_BYTE -> out.writeByte((Byte) v);
            case TAG_SHORT -> out.writeShort((Short) v);
            case TAG_INT -> out.writeInt((Integer) v);
            case TAG_LONG -> out.writeLong((Long) v);
            case TAG_FLOAT -> out.writeFloat((Float) v);
            case TAG_DOUBLE -> out.writeDouble((Double) v);
            case TAG_STRING -> out.writeUTF((String) v);
            case TAG_BYTE_ARRAY -> {
                byte[] a = (byte[]) v;
                out.writeInt(a.length);
                out.write(a);
            }
            case TAG_INT_ARRAY -> {
                int[] a = (int[]) v;
                out.writeInt(a.length);
                for (int x : a) out.writeInt(x);
            }
            case TAG_LONG_ARRAY -> {
                long[] a = (long[]) v;
                out.writeInt(a.length);
                for (long x : a) out.writeLong(x);
            }
            case TAG_COMPOUND -> ((ItemPdc) v).writeCompound(out, depth + 1);
            default -> {
                List<?> list = (List<?>) v;
                out.writeByte(list.isEmpty() ? TAG_END : tagOf(list.get(0)));
                out.writeInt(list.size());
                for (Object e : list) writePayload(out, e, depth + 1);
            }
        }
    }

    /** 바이트를 읽어 메모리 컨테이너로(IOException: 꼴이 틀렸거나 호환 계층이 다루지 못하는 값). */
    static ItemPdc parse(byte[] bytes) throws IOException {
        Objects.requireNonNull(bytes, "bytes");
        try (DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(bytes))) {
            if (in.readByte() != TAG_COMPOUND) throw new IOException("Root tag must be a named compound tag");
            in.readUTF();
            return readCompound(in, 0);
        }
    }

    private static ItemPdc readCompound(DataInputStream in, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("NBT is nested too deeply");
        ItemPdc out = new ItemPdc(null);
        while (true) {
            int id = in.readByte();
            if (id == TAG_END) return out;
            String key = in.readUTF();
            if (id == TAG_LIST) {
                List<Object> list = readList(in, depth);
                out.changes.put(key, new Value(typeOf(list), list));
                continue;
            }
            out.changes.put(key, new Value(scalarType(id), readPayload(in, id, depth)));
        }
    }

    /** 목록: 원소는 단일 값이거나 또 목록이다(목록의 목록 — 바깥 원소 종류만 하나면 되고 안쪽 목록의 원소 종류는 서로 달라도 된다, 바닐라 ListTag 와 같다). */
    private static List<Object> readList(DataInputStream in, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("NBT is nested too deeply");
        int elemId = in.readByte();
        int n = in.readInt();
        if (n < 0) throw new IOException("NBT length is negative");
        if (n == 0) return new ArrayList<>();
        if (elemId == TAG_END) throw new IOException("a non-empty list has element type END");
        if (elemId == TAG_LIST) {
            checkLength(in, n, 5);
            List<Object> items = new ArrayList<>(n);
            for (int i = 0; i < n; i++) items.add(readList(in, depth + 1));
            return items;
        }
        scalarType(elemId);   // 알 수 없는 태그 번호면 IOException
        checkLength(in, n, 1);
        List<Object> items = new ArrayList<>(n);   // 길이를 남은 바이트로 확인한 뒤에 잡는다(잘못된 바이트로 큰 배열을 잡지 않게)
        for (int i = 0; i < n; i++) items.add(readPayload(in, elemId, depth + 1));
        return items;
    }

    /** 단일 값 태그 번호 → 종류. 목록(9)은 따로 읽는다. */
    private static org.domi.furnace.api.persistence.PersistentDataType<?> scalarType(int id) throws IOException {
        for (int i = 0; i < SCALARS.length; i++) if (SCALAR_TAGS[i] == id) return SCALARS[i];
        throw new IOException("unknown NBT tag type: " + id);
    }

    private static void checkLength(DataInputStream in, int length, int unit) throws IOException {
        if (length < 0 || (long) length * unit > in.available()) throw new IOException("NBT length exceeds the remaining bytes: " + length);
    }

    private static Object readPayload(DataInputStream in, int id, int depth) throws IOException {
        return switch (id) {
            case TAG_BYTE -> in.readByte();
            case TAG_SHORT -> in.readShort();
            case TAG_INT -> in.readInt();
            case TAG_LONG -> in.readLong();
            case TAG_FLOAT -> in.readFloat();
            case TAG_DOUBLE -> in.readDouble();
            case TAG_STRING -> in.readUTF();
            case TAG_BYTE_ARRAY -> {
                int n = in.readInt();
                checkLength(in, n, 1);
                byte[] a = new byte[n];
                in.readFully(a);
                yield a;
            }
            case TAG_INT_ARRAY -> {
                int n = in.readInt();
                checkLength(in, n, 4);
                int[] a = new int[n];
                for (int i = 0; i < n; i++) a[i] = in.readInt();
                yield a;
            }
            case TAG_LONG_ARRAY -> {
                int n = in.readInt();
                checkLength(in, n, 8);
                long[] a = new long[n];
                for (int i = 0; i < n; i++) a[i] = in.readLong();
                yield a;
            }
            default -> readCompound(in, depth + 1);
        };
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ItemPdc p)) return false;
        Set<NamespacedKey> a = getKeys();
        if (!a.equals(p.getKeys())) return false;
        for (NamespacedKey k : a) {
            Value x = lookup(k.toString()), y = p.lookup(k.toString());
            if (x == null || y == null) return false;
            if (!valueEquals(x.value(), y.value())) return false;
        }
        return true;
    }

    private static boolean valueEquals(Object a, Object b) {
        if (a instanceof byte[] x && b instanceof byte[] y) return java.util.Arrays.equals(x, y);
        if (a instanceof int[] x && b instanceof int[] y) return java.util.Arrays.equals(x, y);
        if (a instanceof long[] x && b instanceof long[] y) return java.util.Arrays.equals(x, y);
        if (a instanceof List<?> x && b instanceof List<?> y) {
            if (x.size() != y.size()) return false;
            for (int i = 0; i < x.size(); i++) if (!valueEquals(x.get(i), y.get(i))) return false;
            return true;
        }
        return Objects.equals(a, b);
    }

    @Override
    public int hashCode() { return getKeys().hashCode(); }
}
