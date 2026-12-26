package net.minecraft.nbt;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 묶음 태그(가변, Mojang 이름 shim, H7b, 등급 A). 저장은 바닐라처럼 HashMap 이라 키 순서(getAllKeys)도 같다. getXxx 는 종류가 다르거나
 * 없으면 기본값(0·""·빈 배열·새 묶음/리스트 — 넣지는 않는다), contains(키, 99) 는 수 아무거나, UUID 는 int 4개 배열. merge 는 묶음끼리
 * 재귀로 합치고 나머지는 사본으로 덮는다(바닐라와 같다). Furnace 값({@link org.domi.furnace.api.nbt.NbtCompound})과는 {@link #fromFurnace}·
 * {@link #furnace} 로 오간다(깊은 사본).
 */
public class CompoundTag implements Tag {

    /** 바닐라 {@code CompoundTag.TYPE}: 이 클래스 안의 익명 종류(이름·표시 이름·isValue 는 바닐라 1.20.1 jar 와 대조). */
    public static final TagType<CompoundTag> TYPE = new TagType<>() {
        @Override public String getName() { return "COMPOUND"; }
        @Override public String getPrettyName() { return "TAG_Compound"; }
    };

    private final Map<String, Tag> tags;

    public CompoundTag() { this(new HashMap<>()); }

    protected CompoundTag(Map<String, Tag> tags) { this.tags = tags; }

    /** 호환 모듈 전용 — Furnace 값의 깊은 사본. */
    public static CompoundTag fromFurnace(org.domi.furnace.api.nbt.NbtCompound c) { return (CompoundTag) NbtBridge.fromFurnace(c); }

    /** 호환 모듈 전용 — 지금 값의 깊은 사본. */
    public org.domi.furnace.api.nbt.NbtCompound furnace() { return (org.domi.furnace.api.nbt.NbtCompound) NbtBridge.toFurnace(this); }

    /** 바닐라와 같이 살아 있는 항목 집합(NbtOps·코덱이 훑는다). */
    public Set<Map.Entry<String, Tag>> entrySet() { return tags.entrySet(); }

    /** 바닐라 shallowCopy: 값 태그는 그대로 두고 묶음만 새로 만든다. */
    public CompoundTag shallowCopy() { return new CompoundTag(new HashMap<>(tags)); }

    /** 바닐라와 같이 살아 있는 키 집합. */
    public Set<String> getAllKeys() { return tags.keySet(); }

    @Override
    public byte getId() { return TAG_COMPOUND; }

    @Override
    public void write(java.io.DataOutput output) throws java.io.IOException {
        // 바닐라: 키마다 번호·이름·몸통, 끝은 0. 키 차례는 이 묶음의 지도 차례다(바닐라 fastutil 지도와는 차례가 다를 수 있다 — 읽으면 같은 값)
        for (Map.Entry<String, Tag> e : tags.entrySet()) {
            Tag t = e.getValue();
            output.writeByte(t.getId());
            if (t.getId() != TAG_END) {
                output.writeUTF(e.getKey());
                t.write(output);
            }
        }
        output.writeByte(TAG_END);
    }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() {
        int size = 48;
        for (Map.Entry<String, Tag> e : tags.entrySet()) {
            size += 28 + 2 * e.getKey().length();
            size += 36;
            size += e.getValue().sizeInBytes();
        }
        return size;
    }

    public int size() { return tags.size(); }

    public boolean isEmpty() { return tags.isEmpty(); }

    /** null 값은 바닐라와 같은 문구로 IllegalArgumentException. 이전 값(없으면 null). */
    public Tag put(String key, Tag tag) {
        if (tag == null) throw new IllegalArgumentException("Invalid null NBT value with key " + key);
        return store(key, tag);
    }

    /** 호환 모듈 전용: 이 묶음(과 안쪽)이 바뀔 때 부를 것 — 칸에 묶인 아이템 스택의 태그가 쓴다({@link NbtBridge#watch}). */
    private Runnable watcher;

    void furnaceWatch(Runnable w) {
        watcher = w;
        for (Tag t : tags.values()) NbtBridge.watch(t, w);
    }

    private Tag store(String key, Tag tag) {
        Tag old = tags.put(key, tag);
        Runnable w = watcher;
        if (w != null) {
            NbtBridge.watch(tag, w);
            w.run();
        }
        return old;
    }

    public void putByte(String key, byte v) { store(key, ByteTag.valueOf(v)); }

    public void putShort(String key, short v) { store(key, ShortTag.valueOf(v)); }

    public void putInt(String key, int v) { store(key, IntTag.valueOf(v)); }

    public void putLong(String key, long v) { store(key, LongTag.valueOf(v)); }

    public void putUUID(String key, UUID id) { store(key, new IntArrayTag(uuidInts(id))); }

    public void putFloat(String key, float v) { store(key, FloatTag.valueOf(v)); }

    public void putDouble(String key, double v) { store(key, DoubleTag.valueOf(v)); }

    public void putString(String key, String v) { store(key, StringTag.valueOf(v)); }

    public void putByteArray(String key, byte[] v) { store(key, new ByteArrayTag(v)); }

    public void putByteArray(String key, java.util.List<Byte> v) { store(key, new ByteArrayTag(v)); }

    public void putIntArray(String key, int[] v) { store(key, new IntArrayTag(v)); }

    public void putIntArray(String key, java.util.List<Integer> v) { store(key, new IntArrayTag(v)); }

    public void putLongArray(String key, long[] v) { store(key, new LongArrayTag(v)); }

    public void putLongArray(String key, java.util.List<Long> v) { store(key, new LongArrayTag(v)); }

    public void putBoolean(String key, boolean v) { store(key, ByteTag.valueOf(v)); }

    public Tag get(String key) { return tags.get(key); }

    /** 없으면 0. */
    public byte getTagType(String key) {
        Tag t = tags.get(key);
        return t == null ? TAG_END : t.getId();
    }

    public boolean contains(String key) { return tags.containsKey(key); }

    /** type 99 = 수 태그 아무거나(1~6). */
    public boolean contains(String key, int type) {
        int t = getTagType(key);
        if (t == type) return true;
        if (type != TAG_ANY_NUMERIC) return false;
        return t >= TAG_BYTE && t <= TAG_DOUBLE;
    }

    public boolean hasUUID(String key) { return tags.get(key) instanceof IntArrayTag a && a.getAsIntArray().length == 4; }

    /** int 4개 배열이 아니면 바닐라처럼 IllegalArgumentException. */
    /** 바닐라 TagType.getName() — 1.20.1 jar 의 각 TagType 익명 클래스 상수로 확인. */
    static String typeName(byte id) {
        return switch (id) {
            case TAG_END -> "END";
            case TAG_BYTE -> "BYTE";
            case TAG_SHORT -> "SHORT";
            case TAG_INT -> "INT";
            case TAG_LONG -> "LONG";
            case TAG_FLOAT -> "FLOAT";
            case TAG_DOUBLE -> "DOUBLE";
            case TAG_BYTE_ARRAY -> "BYTE[]";
            case TAG_STRING -> "STRING";
            case TAG_LIST -> "LIST";
            case TAG_COMPOUND -> "COMPOUND";
            case TAG_INT_ARRAY -> "INT[]";
            case TAG_LONG_ARRAY -> "LONG[]";
            default -> "UNKNOWN_" + id;
        };
    }

    public UUID getUUID(String key) {
        Tag t = tags.get(key);
        // 바닐라 NbtUtils.loadUUID: 키가 없으면 NPE(tag.getType()), 종류 이름은 TagType.getName()("INT[]" 등) — 1.20.1 jar uq 로 확인
        if (t == null) throw new NullPointerException();
        if (!(t instanceof IntArrayTag a)) throw new IllegalArgumentException("Expected UUID-Tag to be of type INT[], but found " + typeName(t.getId()) + ".");
        int[] v = a.getAsIntArray();
        if (v.length != 4) throw new IllegalArgumentException("Expected UUID-Array to be of length 4, but found " + v.length + ".");
        return new UUID((long) v[0] << 32 | (long) v[1] & 4294967295L, (long) v[2] << 32 | (long) v[3] & 4294967295L);
    }

    private static int[] uuidInts(UUID id) {
        long m = id.getMostSignificantBits(), l = id.getLeastSignificantBits();
        return new int[] {(int) (m >> 32), (int) m, (int) (l >> 32), (int) l};
    }

    private NumericTag num(String key) { return contains(key, TAG_ANY_NUMERIC) ? (NumericTag) tags.get(key) : null; }

    public byte getByte(String key) { NumericTag n = num(key); return n == null ? 0 : n.getAsByte(); }

    public short getShort(String key) { NumericTag n = num(key); return n == null ? 0 : n.getAsShort(); }

    public int getInt(String key) { NumericTag n = num(key); return n == null ? 0 : n.getAsInt(); }

    public long getLong(String key) { NumericTag n = num(key); return n == null ? 0L : n.getAsLong(); }

    public float getFloat(String key) { NumericTag n = num(key); return n == null ? 0.0F : n.getAsFloat(); }

    public double getDouble(String key) { NumericTag n = num(key); return n == null ? 0.0 : n.getAsDouble(); }

    public String getString(String key) { return contains(key, TAG_STRING) ? tags.get(key).getAsString() : ""; }

    public byte[] getByteArray(String key) { return contains(key, TAG_BYTE_ARRAY) ? ((ByteArrayTag) tags.get(key)).getAsByteArray() : new byte[0]; }

    public int[] getIntArray(String key) { return contains(key, TAG_INT_ARRAY) ? ((IntArrayTag) tags.get(key)).getAsIntArray() : new int[0]; }

    public long[] getLongArray(String key) { return contains(key, TAG_LONG_ARRAY) ? ((LongArrayTag) tags.get(key)).getAsLongArray() : new long[0]; }

    public CompoundTag getCompound(String key) { return contains(key, TAG_COMPOUND) ? (CompoundTag) tags.get(key) : new CompoundTag(); }

    /** 리스트가 아니거나, 비지 않았는데 원소 종류가 다르면 새 빈 리스트. */
    public ListTag getList(String key, int type) {
        if (getTagType(key) == TAG_LIST) {
            ListTag l = (ListTag) tags.get(key);
            if (!l.isEmpty() && l.getElementType() != type) return new ListTag();
            return l;
        }
        return new ListTag();
    }

    public boolean getBoolean(String key) { return getByte(key) != 0; }

    public void remove(String key) {
        if (tags.remove(key) != null && watcher != null) watcher.run();
    }

    @Override
    public CompoundTag copy() {
        Map<String, Tag> c = new HashMap<>(tags.size() * 4 / 3 + 1);
        tags.forEach((k, v) -> c.put(k, v.copy()));
        return new CompoundTag(c);
    }

    /** 다른 묶음을 이 묶음에 합친다(묶음끼리는 재귀, 나머지는 사본으로 덮기). 자기 자신을 돌려준다. */
    public CompoundTag merge(CompoundTag other) {
        for (String k : other.tags.keySet()) {
            Tag t = other.tags.get(k);
            if (t.getId() == TAG_COMPOUND) {
                if (contains(k, TAG_COMPOUND)) {
                    getCompound(k).merge((CompoundTag) t);
                } else {
                    put(k, t.copy());
                }
            } else {
                put(k, t.copy());
            }
        }
        return this;
    }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof CompoundTag c && tags.equals(c.tags); }

    @Override
    public int hashCode() { return tags.hashCode(); }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
