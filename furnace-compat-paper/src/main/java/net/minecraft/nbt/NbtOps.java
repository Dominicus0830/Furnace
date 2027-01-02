package net.minecraft.nbt;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/**
 * NBT 용 DataFixerUpper 연산(Mojang 이름 shim, T-191/T-200). 바닐라 {@code NbtOps} 를 옮겼다: 수·문자열 만들기, 리스트 모으기
 * (배열 태그에 다른 종류를 넣으면 리스트가 된다 — 1.21.5 부터 리스트는 종류를 섞어 담는다), 묶음 합치기·훑기, {@code convertTo}. 이 클래스는 DataFixerUpper 가
 * 있어야 올라간다(없는 서버에서는 쓸 일이 없다 — FAWE 처럼 DFU 를 쓰는 플러그인이 있으면 서버가 그 묶음을 붙인다). 바닐라 {@code NbtRecordBuilder} 대신
 * 기본 {@code mapBuilder()} 를 쓴다(결과 태그는 같다 — 키 순서는 둘 다 HashMap).
 */
public class NbtOps implements DynamicOps<Tag> {

    public static final NbtOps INSTANCE = new NbtOps();

    protected NbtOps() {}

    @Override
    public Tag empty() { return EndTag.INSTANCE; }

    @Override
    public <U> U convertTo(DynamicOps<U> out, Tag tag) {
        return switch (tag.getId()) {
            case 0 -> out.empty();
            case 1 -> out.createByte(((NumericTag) tag).byteValue());
            case 2 -> out.createShort(((NumericTag) tag).shortValue());
            case 3 -> out.createInt(((NumericTag) tag).intValue());
            case 4 -> out.createLong(((NumericTag) tag).longValue());
            case 5 -> out.createFloat(((NumericTag) tag).floatValue());
            case 6 -> out.createDouble(((NumericTag) tag).doubleValue());
            case 7 -> out.createByteList(ByteBuffer.wrap(((ByteArrayTag) tag).getAsByteArray()));
            case 8 -> out.createString(((StringTag) tag).value());
            case 9 -> this.convertList(out, tag);
            case 10 -> this.convertMap(out, tag);
            case 11 -> out.createIntList(Arrays.stream(((IntArrayTag) tag).getAsIntArray()));
            case 12 -> out.createLongList(Arrays.stream(((LongArrayTag) tag).getAsLongArray()));
            default -> throw new IllegalStateException("Unknown tag type: " + tag);
        };
    }

    @Override
    public DataResult<Number> getNumberValue(Tag tag) {
        if (tag instanceof NumericTag n) return DataResult.success(n.box());
        return DataResult.error(() -> "Not a number");
    }

    @Override
    public Tag createNumeric(Number n) { return DoubleTag.valueOf(n.doubleValue()); }

    @Override
    public Tag createByte(byte v) { return ByteTag.valueOf(v); }

    @Override
    public Tag createShort(short v) { return ShortTag.valueOf(v); }

    @Override
    public Tag createInt(int v) { return IntTag.valueOf(v); }

    @Override
    public Tag createLong(long v) { return LongTag.valueOf(v); }

    @Override
    public Tag createFloat(float v) { return FloatTag.valueOf(v); }

    @Override
    public Tag createDouble(double v) { return DoubleTag.valueOf(v); }

    @Override
    public Tag createBoolean(boolean v) { return ByteTag.valueOf(v); }

    @Override
    public DataResult<String> getStringValue(Tag tag) {
        if (tag instanceof StringTag s) return DataResult.success(s.value());
        return DataResult.error(() -> "Not a string");
    }

    @Override
    public Tag createString(String s) { return StringTag.valueOf(s); }

    @Override
    public DataResult<Tag> mergeToList(Tag list, Tag value) {
        return createCollector(list)
                .map(c -> DataResult.success(c.accept(value).result()))
                .orElseGet(() -> DataResult.error(() -> "mergeToList called with not a list: " + list, list));
    }

    @Override
    public DataResult<Tag> mergeToList(Tag list, List<Tag> values) {
        return createCollector(list)
                .map(c -> DataResult.success(c.acceptAll(values).result()))
                .orElseGet(() -> DataResult.error(() -> "mergeToList called with not a list: " + list, list));
    }

    @Override
    public DataResult<Tag> mergeToMap(Tag map, Tag key, Tag value) {
        if (!(map instanceof CompoundTag) && !(map instanceof EndTag)) return DataResult.error(() -> "mergeToMap called with not a map: " + map, map);
        if (!(key instanceof StringTag k)) return DataResult.error(() -> "key is not a string: " + key, map);
        CompoundTag out = map instanceof CompoundTag c ? c.shallowCopy() : new CompoundTag();
        out.put(k.value(), value);
        return DataResult.success(out);
    }

    @Override
    public DataResult<Tag> mergeToMap(Tag map, MapLike<Tag> values) {
        if (!(map instanceof CompoundTag) && !(map instanceof EndTag)) return DataResult.error(() -> "mergeToMap called with not a map: " + map, map);
        CompoundTag out = map instanceof CompoundTag c ? c.shallowCopy() : new CompoundTag();
        java.util.ArrayList<Tag> missed = new java.util.ArrayList<>();
        values.entries().forEach(e -> {
            Tag key = e.getFirst();
            if (key instanceof StringTag k) out.put(k.value(), e.getSecond());
            else missed.add(key);
        });
        if (!missed.isEmpty()) return DataResult.error(() -> "some keys are not strings: " + missed, out);
        return DataResult.success(out);
    }

    @Override
    public DataResult<Tag> mergeToMap(Tag map, Map<Tag, Tag> values) {
        if (!(map instanceof CompoundTag) && !(map instanceof EndTag)) return DataResult.error(() -> "mergeToMap called with not a map: " + map, map);
        CompoundTag out = map instanceof CompoundTag c ? c.shallowCopy() : new CompoundTag();
        java.util.ArrayList<Tag> missed = new java.util.ArrayList<>();
        for (Map.Entry<Tag, Tag> e : values.entrySet()) {
            Tag key = e.getKey();
            if (key instanceof StringTag k) out.put(k.value(), e.getValue());
            else missed.add(key);
        }
        if (!missed.isEmpty()) return DataResult.error(() -> "some keys are not strings: " + missed, out);
        return DataResult.success(out);
    }

    @Override
    public DataResult<Stream<Pair<Tag, Tag>>> getMapValues(Tag tag) {
        if (tag instanceof CompoundTag c) return DataResult.success(c.entrySet().stream().map(e -> Pair.of(createString(e.getKey()), e.getValue())));
        return DataResult.error(() -> "Not a map: " + tag);
    }

    @Override
    public DataResult<Consumer<BiConsumer<Tag, Tag>>> getMapEntries(Tag tag) {
        if (tag instanceof CompoundTag c) {
            return DataResult.success(consumer -> {
                for (Map.Entry<String, Tag> e : c.entrySet()) consumer.accept(createString(e.getKey()), e.getValue());
            });
        }
        return DataResult.error(() -> "Not a map: " + tag);
    }

    @Override
    public DataResult<MapLike<Tag>> getMap(Tag tag) {
        if (tag instanceof CompoundTag c) {
            return DataResult.success(new MapLike<Tag>() {
                @Override
                public Tag get(Tag key) {
                    if (key instanceof StringTag k) return c.get(k.value());
                    throw new UnsupportedOperationException("Cannot get map entry with non-string key: " + key);
                }

                @Override
                public Tag get(String key) { return c.get(key); }

                @Override
                public Stream<Pair<Tag, Tag>> entries() {
                    return c.entrySet().stream().map(e -> Pair.of(NbtOps.this.createString(e.getKey()), e.getValue()));
                }

                @Override
                public String toString() { return "MapLike[" + c + "]"; }
            });
        }
        return DataResult.error(() -> "Not a map: " + tag);
    }

    @Override
    public Tag createMap(Stream<Pair<Tag, Tag>> map) {
        CompoundTag out = new CompoundTag();
        map.forEach(p -> out.put(((StringTag) p.getFirst()).value(), p.getSecond()));
        return out;
    }

    @Override
    public DataResult<Stream<Tag>> getStream(Tag tag) {
        if (tag instanceof CollectionTag c) return DataResult.success(c.stream());
        return DataResult.error(() -> "Not a list");
    }

    @Override
    public DataResult<Consumer<Consumer<Tag>>> getList(Tag tag) {
        if (tag instanceof CollectionTag c) return DataResult.success(c::forEach);
        return DataResult.error(() -> "Not a list: " + tag);
    }

    @Override
    public DataResult<ByteBuffer> getByteBuffer(Tag tag) {
        if (tag instanceof ByteArrayTag a) return DataResult.success(ByteBuffer.wrap(a.getAsByteArray()));
        return DynamicOps.super.getByteBuffer(tag);
    }

    @Override
    public Tag createByteList(ByteBuffer buffer) {
        ByteBuffer dup = buffer.duplicate().clear();
        byte[] data = new byte[buffer.capacity()];
        dup.get(0, data, 0, data.length);
        return new ByteArrayTag(data);
    }

    @Override
    public DataResult<IntStream> getIntStream(Tag tag) {
        if (tag instanceof IntArrayTag a) return DataResult.success(Arrays.stream(a.getAsIntArray()));
        return DynamicOps.super.getIntStream(tag);
    }

    @Override
    public Tag createIntList(IntStream stream) { return new IntArrayTag(stream.toArray()); }

    @Override
    public DataResult<LongStream> getLongStream(Tag tag) {
        if (tag instanceof LongArrayTag a) return DataResult.success(Arrays.stream(a.getAsLongArray()));
        return DynamicOps.super.getLongStream(tag);
    }

    @Override
    public Tag createLongList(LongStream stream) { return new LongArrayTag(stream.toArray()); }

    @Override
    public Tag createList(Stream<Tag> stream) { return new ListTag(stream.collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new))); }

    @Override
    public Tag remove(Tag tag, String key) {
        if (tag instanceof CompoundTag c) {
            CompoundTag copy = c.shallowCopy();
            copy.remove(key);
            return copy;
        }
        return tag;
    }

    @Override
    public String toString() { return "NBT"; }

    private static Optional<ListCollector> createCollector(Tag tag) {
        if (tag instanceof EndTag) return Optional.of(new GenericListCollector(new ListTag()));
        if (!(tag instanceof CollectionTag c)) return Optional.empty();
        if (c.isEmpty()) return Optional.of(new GenericListCollector(new ListTag()));
        return Optional.of(switch (c) {
            case ListTag l -> new GenericListCollector(new ListTag(new java.util.ArrayList<>(l)));
            case ByteArrayTag a -> new ByteListCollector(a.getAsByteArray());
            case IntArrayTag a -> new IntListCollector(a.getAsIntArray());
            case LongArrayTag a -> new LongListCollector(a.getAsLongArray());
        });
    }

    // ------------------------------------------------------------------ 리스트 모으기(바닐라 NbtOps$*ListCollector)

    interface ListCollector {
        ListCollector accept(Tag tag);

        default ListCollector acceptAll(Iterable<Tag> tags) {
            ListCollector c = this;
            for (Tag t : tags) c = c.accept(t);
            return c;
        }

        Tag result();
    }

    static final class GenericListCollector implements ListCollector {
        private final ListTag result;

        GenericListCollector(ListTag result) { this.result = result; }

        @Override
        public ListCollector accept(Tag tag) {
            result.add(tag);
            return this;
        }

        @Override
        public Tag result() { return result; }
    }

    static final class ByteListCollector implements ListCollector {
        private byte[] values;
        private int size;

        ByteListCollector(byte[] all) {
            values = Arrays.copyOf(all, Math.max(all.length, 8));
            size = all.length;
        }

        @Override
        public ListCollector accept(Tag tag) {
            if (tag instanceof ByteTag t) {
                if (size == values.length) values = Arrays.copyOf(values, size * 2);
                values[size++] = t.byteValue();
                return this;
            }
            ListTag list = new ListTag();
            for (int i = 0; i < size; i++) list.add(ByteTag.valueOf(values[i]));
            return new GenericListCollector(list).accept(tag);
        }

        @Override
        public Tag result() { return new ByteArrayTag(Arrays.copyOf(values, size)); }
    }

    static final class IntListCollector implements ListCollector {
        private int[] values;
        private int size;

        IntListCollector(int[] all) {
            values = Arrays.copyOf(all, Math.max(all.length, 8));
            size = all.length;
        }

        @Override
        public ListCollector accept(Tag tag) {
            if (tag instanceof IntTag t) {
                if (size == values.length) values = Arrays.copyOf(values, size * 2);
                values[size++] = t.intValue();
                return this;
            }
            ListTag list = new ListTag();
            for (int i = 0; i < size; i++) list.add(IntTag.valueOf(values[i]));
            return new GenericListCollector(list).accept(tag);
        }

        @Override
        public Tag result() { return new IntArrayTag(Arrays.copyOf(values, size)); }
    }

    static final class LongListCollector implements ListCollector {
        private long[] values;
        private int size;

        LongListCollector(long[] all) {
            values = Arrays.copyOf(all, Math.max(all.length, 8));
            size = all.length;
        }

        @Override
        public ListCollector accept(Tag tag) {
            if (tag instanceof LongTag t) {
                if (size == values.length) values = Arrays.copyOf(values, size * 2);
                values[size++] = t.longValue();
                return this;
            }
            ListTag list = new ListTag();
            for (int i = 0; i < size; i++) list.add(LongTag.valueOf(values[i]));
            return new GenericListCollector(list).accept(tag);
        }

        @Override
        public Tag result() { return new LongArrayTag(Arrays.copyOf(values, size)); }
    }
}
