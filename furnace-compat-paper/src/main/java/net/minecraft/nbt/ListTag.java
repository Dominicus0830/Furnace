package net.minecraft.nbt;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * 리스트 태그(가변, Mojang 이름 shim). 1.21.5 부터 종류가 다른 원소를 섞어 담을 수 있다: 섞인 리스트를 이진으로 쓸 때는 원소를 {@code {"": 값}} 묶음으로
 * 감싸고 읽을 때({@link #addAndUnwrap}) 푼다. 번호로 읽는 getXxx(i) 는 범위 밖이거나 종류가 다르면 빈 Optional(get*Or 는 기본값).
 */
public final class ListTag extends AbstractList<Tag> implements CollectionTag {

    public static final TagType<ListTag> TYPE = new TagType.VariableSize<>() {
        @Override public String getName() { return "LIST"; }
        @Override public String getPrettyName() { return "TAG_List"; }
    };

    private static final String WRAPPER_MARKER = "";

    private final List<Tag> list;

    public ListTag() { this(new ArrayList<>()); }

    public ListTag(List<Tag> list) { this.list = list; }

    private static Tag tryUnwrap(CompoundTag tag) {
        Tag inner;
        if (tag.size() == 1 && (inner = tag.get(WRAPPER_MARKER)) != null) return inner;
        return tag;
    }

    private static boolean isWrapper(CompoundTag tag) { return tag.size() == 1 && tag.contains(WRAPPER_MARKER); }

    /** 이진으로 쓸 원소 꼴: 묶음 리스트(섞인 리스트 포함)에서는 묶음이 아닌 원소와 감싼 꼴의 묶음을 감싼다. */
    static Tag wrapIfNeeded(byte type, Tag tag) {
        if (type != TAG_COMPOUND) return tag;
        if (tag instanceof CompoundTag c && !isWrapper(c)) return c;
        CompoundTag wrapper = new CompoundTag();
        wrapper.put(WRAPPER_MARKER, tag);
        return wrapper;
    }

    /** 바닐라: 모두 같은 종류면 그 번호, 비었으면 0, 섞였으면 묶음(10). */
    byte identifyRawElementType() {
        byte type = TAG_END;
        for (Tag tag : list) {
            byte next = tag.getId();
            if (type == TAG_END) type = next;
            else if (type != next) return TAG_COMPOUND;
        }
        return type;
    }

    public void addAndUnwrap(Tag tag) { add(tag instanceof CompoundTag c ? tryUnwrap(c) : tag); }

    @Override
    public byte getId() { return TAG_LIST; }

    @Override
    public TagType<ListTag> getType() { return TYPE; }

    @Override
    public void write(java.io.DataOutput output) throws java.io.IOException {
        byte type = identifyRawElementType();
        output.writeByte(type);
        output.writeInt(list.size());
        for (Tag tag : list) wrapIfNeeded(type, tag).write(output);
    }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() {
        int size = 36 + 4 * list.size();
        for (Tag t : list) size += t.sizeInBytes();
        return size;
    }

    @Override
    public boolean isEmpty() { return list.isEmpty(); }

    @Override
    public int size() { return list.size(); }

    @Override
    public Tag get(int i) { return list.get(i); }

    @Override
    public Tag set(int i, Tag tag) { return list.set(i, tag); }

    @Override
    public void add(int i, Tag tag) { list.add(i, tag); }

    @Override
    public boolean setTag(int i, Tag tag) {
        list.set(i, tag);
        return true;
    }

    @Override
    public boolean addTag(int i, Tag tag) {
        list.add(i, tag);
        return true;
    }

    @Override
    public Tag remove(int i) { return list.remove(i); }

    @Override
    public void clear() { list.clear(); }

    private Tag getNullable(int i) { return i >= 0 && i < list.size() ? list.get(i) : null; }

    private Optional<Tag> getOptional(int i) { return Optional.ofNullable(getNullable(i)); }

    public Optional<CompoundTag> getCompound(int i) { return getNullable(i) instanceof CompoundTag c ? Optional.of(c) : Optional.empty(); }

    public CompoundTag getCompoundOrEmpty(int i) { return getCompound(i).orElseGet(CompoundTag::new); }

    public Optional<ListTag> getList(int i) { return getNullable(i) instanceof ListTag l ? Optional.of(l) : Optional.empty(); }

    public ListTag getListOrEmpty(int i) { return getList(i).orElseGet(ListTag::new); }

    public Optional<Short> getShort(int i) { return getOptional(i).flatMap(Tag::asShort); }

    public short getShortOr(int i, short def) { return getNullable(i) instanceof NumericTag n ? n.shortValue() : def; }

    public Optional<Integer> getInt(int i) { return getOptional(i).flatMap(Tag::asInt); }

    public int getIntOr(int i, int def) { return getNullable(i) instanceof NumericTag n ? n.intValue() : def; }

    public Optional<int[]> getIntArray(int i) { return getNullable(i) instanceof IntArrayTag a ? Optional.of(a.getAsIntArray()) : Optional.empty(); }

    public Optional<long[]> getLongArray(int i) { return getNullable(i) instanceof LongArrayTag a ? Optional.of(a.getAsLongArray()) : Optional.empty(); }

    public Optional<Double> getDouble(int i) { return getOptional(i).flatMap(Tag::asDouble); }

    public double getDoubleOr(int i, double def) { return getNullable(i) instanceof NumericTag n ? n.doubleValue() : def; }

    public Optional<Float> getFloat(int i) { return getOptional(i).flatMap(Tag::asFloat); }

    public float getFloatOr(int i, float def) { return getNullable(i) instanceof NumericTag n ? n.floatValue() : def; }

    public Optional<String> getString(int i) { return getOptional(i).flatMap(Tag::asString); }

    public String getStringOr(int i, String def) { return getNullable(i) instanceof StringTag s ? s.value() : def; }

    @Override
    public Stream<Tag> stream() { return super.stream(); }

    public Stream<CompoundTag> compoundStream() {
        return stream().mapMulti((tag, out) -> {
            if (tag instanceof CompoundTag c) out.accept(c);
        });
    }

    @Override
    public ListTag copy() {
        List<Tag> c = new ArrayList<>(list.size());
        for (Tag t : list) c.add(t.copy());
        return new ListTag(c);
    }

    @Override
    public Optional<ListTag> asList() { return Optional.of(this); }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof ListTag l && list.equals(l.list); }

    @Override
    public int hashCode() { return list.hashCode(); }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
