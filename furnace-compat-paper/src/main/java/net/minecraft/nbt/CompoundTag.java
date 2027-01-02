package net.minecraft.nbt;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 묶음 태그(가변, Mojang 이름 shim, H7b, 등급 A). 저장은 바닐라처럼 HashMap 이라 키 순서(keySet)도 같다. getXxx 는 종류가 다르거나
 * 없으면 빈 Optional, getXxxOr 는 기본값(1.21.5+). merge 는 묶음끼리
 * 재귀로 합치고 나머지는 사본으로 덮는다(바닐라와 같다). Furnace 값({@link org.domi.furnace.api.nbt.NbtCompound})과는 {@link #fromFurnace}·
 * {@link #furnace} 로 오간다(깊은 사본).
 */
// 바닐라는 final 이지만 쓰기 통과 사본(NmsWatchedTags)이 상속한다
public non-sealed class CompoundTag implements Tag {

    /** 바닐라 {@code CompoundTag.TYPE}: 이 클래스 안의 익명 종류(이름·표시 이름·isValue 는 바닐라 1.21.1 jar 와 대조). */
    public static final TagType<CompoundTag> TYPE = new TagType.VariableSize<>() {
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
    public Set<String> keySet() { return tags.keySet(); }

    public java.util.Collection<Tag> values() { return tags.values(); }

    public void forEach(java.util.function.BiConsumer<String, Tag> action) { tags.forEach(action); }

    @Override
    public byte getId() { return TAG_COMPOUND; }

    @Override
    public TagType<CompoundTag> getType() { return TYPE; }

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

    /** 이전 값(없으면 null). */
    public Tag put(String key, Tag tag) { return tags.put(key, tag); }

    public void putByte(String key, byte v) { tags.put(key, ByteTag.valueOf(v)); }

    public void putShort(String key, short v) { tags.put(key, ShortTag.valueOf(v)); }

    public void putInt(String key, int v) { tags.put(key, IntTag.valueOf(v)); }

    public void putLong(String key, long v) { tags.put(key, LongTag.valueOf(v)); }

    public void putFloat(String key, float v) { tags.put(key, FloatTag.valueOf(v)); }

    public void putDouble(String key, double v) { tags.put(key, DoubleTag.valueOf(v)); }

    public void putString(String key, String v) { tags.put(key, StringTag.valueOf(v)); }

    public void putByteArray(String key, byte[] v) { tags.put(key, new ByteArrayTag(v)); }

    public void putIntArray(String key, int[] v) { tags.put(key, new IntArrayTag(v)); }

    public void putLongArray(String key, long[] v) { tags.put(key, new LongArrayTag(v)); }

    public void putBoolean(String key, boolean v) { tags.put(key, ByteTag.valueOf(v)); }

    public Tag get(String key) { return tags.get(key); }

    public boolean contains(String key) { return tags.containsKey(key); }

    private java.util.Optional<Tag> optional(String key) { return java.util.Optional.ofNullable(tags.get(key)); }

    public java.util.Optional<Byte> getByte(String key) { return optional(key).flatMap(Tag::asByte); }

    public byte getByteOr(String key, byte def) { return tags.get(key) instanceof NumericTag n ? n.byteValue() : def; }

    public java.util.Optional<Short> getShort(String key) { return optional(key).flatMap(Tag::asShort); }

    public short getShortOr(String key, short def) { return tags.get(key) instanceof NumericTag n ? n.shortValue() : def; }

    public java.util.Optional<Integer> getInt(String key) { return optional(key).flatMap(Tag::asInt); }

    public int getIntOr(String key, int def) { return tags.get(key) instanceof NumericTag n ? n.intValue() : def; }

    public java.util.Optional<Long> getLong(String key) { return optional(key).flatMap(Tag::asLong); }

    public long getLongOr(String key, long def) { return tags.get(key) instanceof NumericTag n ? n.longValue() : def; }

    public java.util.Optional<Float> getFloat(String key) { return optional(key).flatMap(Tag::asFloat); }

    public float getFloatOr(String key, float def) { return tags.get(key) instanceof NumericTag n ? n.floatValue() : def; }

    public java.util.Optional<Double> getDouble(String key) { return optional(key).flatMap(Tag::asDouble); }

    public double getDoubleOr(String key, double def) { return tags.get(key) instanceof NumericTag n ? n.doubleValue() : def; }

    public java.util.Optional<String> getString(String key) { return optional(key).flatMap(Tag::asString); }

    public String getStringOr(String key, String def) { return tags.get(key) instanceof StringTag s ? s.value() : def; }

    public java.util.Optional<byte[]> getByteArray(String key) { return optional(key).flatMap(Tag::asByteArray); }

    public java.util.Optional<int[]> getIntArray(String key) { return optional(key).flatMap(Tag::asIntArray); }

    public java.util.Optional<long[]> getLongArray(String key) { return optional(key).flatMap(Tag::asLongArray); }

    public java.util.Optional<CompoundTag> getCompound(String key) { return optional(key).flatMap(Tag::asCompound); }

    public CompoundTag getCompoundOrEmpty(String key) { return getCompound(key).orElseGet(CompoundTag::new); }

    public java.util.Optional<ListTag> getList(String key) { return optional(key).flatMap(Tag::asList); }

    public ListTag getListOrEmpty(String key) { return getList(key).orElseGet(ListTag::new); }

    public java.util.Optional<Boolean> getBoolean(String key) { return optional(key).flatMap(Tag::asBoolean); }

    public boolean getBooleanOr(String key, boolean def) { return getByteOr(key, (byte) (def ? 1 : 0)) != 0; }

    @Override
    public java.util.Optional<CompoundTag> asCompound() { return java.util.Optional.of(this); }

    public void remove(String key) { tags.remove(key); }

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
            if (t instanceof CompoundTag c && tags.get(k) instanceof CompoundTag mine) mine.merge(c);
            else put(k, t.copy());
        }
        return this;
    }

    // 코덱 읽기·쓰기(1.21.5+). DataFixerUpper 는 부를 때만 필요하다(클래스 초기화에는 쓰지 않는다)

    public <T> void store(String key, com.mojang.serialization.Codec<T> codec, T value) { store(key, codec, NbtOps.INSTANCE, value); }

    public <T> void storeNullable(String key, com.mojang.serialization.Codec<T> codec, T value) {
        if (value != null) store(key, codec, value);
    }

    public <T> void store(String key, com.mojang.serialization.Codec<T> codec, com.mojang.serialization.DynamicOps<Tag> ops, T value) {
        put(key, codec.encodeStart(ops, value).getOrThrow());
    }

    public <T> void storeNullable(String key, com.mojang.serialization.Codec<T> codec, com.mojang.serialization.DynamicOps<Tag> ops, T value) {
        if (value != null) store(key, codec, ops, value);
    }

    public <T> void store(com.mojang.serialization.MapCodec<T> codec, T value) { store(codec, NbtOps.INSTANCE, value); }

    public <T> void store(com.mojang.serialization.MapCodec<T> codec, com.mojang.serialization.DynamicOps<Tag> ops, T value) {
        merge((CompoundTag) codec.codec().encodeStart(ops, value).getOrThrow());
    }

    public <T> java.util.Optional<T> read(String key, com.mojang.serialization.Codec<T> codec) { return read(key, codec, NbtOps.INSTANCE); }

    public <T> java.util.Optional<T> read(String key, com.mojang.serialization.Codec<T> codec, com.mojang.serialization.DynamicOps<Tag> ops) {
        Tag tag = get(key);
        if (tag == null) return java.util.Optional.empty();
        return codec.parse(ops, tag).resultOrPartial(e -> org.slf4j.LoggerFactory.getLogger(CompoundTag.class).error("Failed to read field ({}={}): {}", key, tag, e));
    }

    public <T> java.util.Optional<T> read(com.mojang.serialization.MapCodec<T> codec) { return read(codec, NbtOps.INSTANCE); }

    public <T> java.util.Optional<T> read(com.mojang.serialization.MapCodec<T> codec, com.mojang.serialization.DynamicOps<Tag> ops) {
        return codec.decode(ops, ops.getMap(this).getOrThrow())
                .resultOrPartial(e -> org.slf4j.LoggerFactory.getLogger(CompoundTag.class).error("Failed to read value ({}): {}", this, e));
    }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof CompoundTag c && tags.equals(c.tags); }

    @Override
    public int hashCode() { return tags.hashCode(); }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
