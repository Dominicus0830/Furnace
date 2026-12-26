package net.minecraft.network;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 패킷 바이트 버퍼 shim(Mojang 이름, N3 1단계). 바닐라처럼 netty {@link ByteBuf} 를 감싸 위임하고(읽기·쓰기 위치도 안쪽 버퍼와 같다),
 * 프로토콜의 값 형식(가변 길이 정수·문자열·UUID·블록 위치 등)을 읽고 쓰는 도우미를 더한다.
 * <p>
 * 위임 메서드(아래 "위임" 구간)는 netty 4.1.115 {@code ByteBuf} 의 추상 메서드를 기계적으로 만든 것이다
 * ({@code tools/compat/gen-friendly-bytebuf.py}). 바닐라 1.20.1 처럼 쓰기·위치 옮기기 등은 반환형이 {@code FriendlyByteBuf}(공변)이고, 새 버퍼를 주는 것
 * (copy·slice·duplicate·readBytes(int) 등)과 order·unwrap·asReadOnly 만 {@code ByteBuf} 다. 도우미는 프로토콜 형식(가변 정수·UTF-8 문자열)을 새로 쓴 것이다.
 * 나머지 도우미(codec·EnumSet·Either·GameProfile 등)는 Paper 몸통을 껍데기가 채운다.
 * 묶음·선택 값·번호·NBT·키·벡터 도우미는 Axiom·VeinMiner 같은 플러그인 메시지 코덱이 쓰는 것을 바닐라 바이트코드대로 옮겼다(1번 묶음).
 */
public class FriendlyByteBuf extends ByteBuf {

    private static final int MAX_VARINT_BYTES = 5;
    /** 바닐라 문자열 상한(UTF-16 코드 유닛 수). */
    private static final int MAX_STRING = 32767;
    /** 바닐라: 패킷 NBT 바이트 한도 2 MiB. */
    public static final int DEFAULT_NBT_QUOTA = 2097152;

    private final ByteBuf source;

    public FriendlyByteBuf(ByteBuf source) { this.source = source; }

    // ---------------------------------------------------------------- 프로토콜 형식 도우미

    public static int getVarIntSize(int value) {
        for (int i = 1; i < MAX_VARINT_BYTES; i++) if ((value & -1 << i * 7) == 0) return i;
        return MAX_VARINT_BYTES;
    }

    private static final int MAX_VARLONG_BYTES = 10;

    public static int getVarLongSize(long value) {
        for (int i = 1; i < MAX_VARLONG_BYTES; i++) if ((value & -1L << i * 7) == 0L) return i;
        return MAX_VARLONG_BYTES;
    }

    public int readVarInt() {
        int result = 0;
        for (int shift = 0; shift < MAX_VARINT_BYTES * 7; shift += 7) {
            byte b = readByte();
            result |= (b & 0x7F) << shift;
            if ((b & 0x80) != 128) return result;
        }
        throw new RuntimeException("VarInt too big");
    }

    public FriendlyByteBuf writeVarInt(int value) {
        while ((value & -128) != 0) {
            writeByte(value & 0x7F | 0x80);
            value >>>= 7;
        }
        writeByte(value);
        return this;
    }

    public long readVarLong() {
        long result = 0;
        int i = 0;
        byte b;
        do {
            b = readByte();
            result |= (long) (b & 127) << i++ * 7;
            if (i > MAX_VARLONG_BYTES) throw new RuntimeException("VarLong too big");
        } while ((b & 128) == 128);
        return result;
    }

    public FriendlyByteBuf writeVarLong(long value) {
        while ((value & -128L) != 0L) {
            writeByte((int) (value & 127L) | 128);
            value >>>= 7;
        }
        writeByte((int) value);
        return this;
    }

    public String readUtf() { return readUtf(MAX_STRING); }

    public String readUtf(int maxLength) {
        int maxBytes = maxLength * 3;
        int n = readVarInt();
        if (n > maxBytes) throw new DecoderException("The received encoded string buffer length is longer than maximum allowed (" + n + " > " + maxBytes + ")");
        if (n < 0) throw new DecoderException("The received encoded string buffer length is less than zero! Weird string!");
        String out = toString(readerIndex(), n, java.nio.charset.StandardCharsets.UTF_8);
        readerIndex(readerIndex() + n);
        if (out.length() > maxLength) throw new DecoderException("The received string length is longer than maximum allowed (" + out.length() + " > " + maxLength + ")");
        return out;
    }

    public FriendlyByteBuf writeUtf(String value) { return writeUtf(value, MAX_STRING); }

    public FriendlyByteBuf writeUtf(String value, int maxLength) {
        if (value.length() > maxLength) throw new EncoderException("String too big (was " + value.length() + " characters, max " + maxLength + ")");
        byte[] bytes = value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int maxBytes = maxLength * 3;
        if (bytes.length > maxBytes) throw new EncoderException("String too big (was " + bytes.length + " bytes encoded, max " + maxBytes + ")");
        writeVarInt(bytes.length);
        writeBytes(bytes);
        return this;
    }

    public UUID readUUID() { return new UUID(readLong(), readLong()); }

    public FriendlyByteBuf writeUUID(UUID value) {
        writeLong(value.getMostSignificantBits());
        writeLong(value.getLeastSignificantBits());
        return this;
    }

    public byte[] readByteArray() { return readByteArray(readableBytes()); }

    public byte[] readByteArray(int maxLength) {
        int n = readVarInt();
        if (n > maxLength) throw new DecoderException("ByteArray with size " + n + " is bigger than allowed " + maxLength);
        byte[] out = new byte[n];
        readBytes(out);
        return out;
    }

    public FriendlyByteBuf writeByteArray(byte[] value) {
        writeVarInt(value.length);
        writeBytes(value);
        return this;
    }

    public int[] readVarIntArray() {
        int n = readVarInt();
        if (n > readableBytes()) throw new io.netty.handler.codec.DecoderException("VarIntArray with size " + n + " is bigger than allowed " + readableBytes());
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = readVarInt();
        return out;
    }

    public FriendlyByteBuf writeVarIntArray(int[] value) {
        writeVarInt(value.length);
        for (int v : value) writeVarInt(v);
        return this;
    }

    /** 바닐라: VarInt 개수 뒤 VarInt 번호들(태그 묶음 등). */
    public it.unimi.dsi.fastutil.ints.IntList readIntIdList() {
        int n = readVarInt();
        it.unimi.dsi.fastutil.ints.IntList out = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (int i = 0; i < n; i++) out.add(readVarInt());
        return out;
    }

    public void writeIntIdList(it.unimi.dsi.fastutil.ints.IntList list) {
        writeVarInt(list.size());
        for (int i = 0; i < list.size(); i++) writeVarInt(list.getInt(i));
    }

    public long[] readLongArray() {
        int n = readVarInt();
        if (n > readableBytes() / 8) throw new io.netty.handler.codec.DecoderException("LongArray with size " + n + " is bigger than allowed " + readableBytes() / 8);
        long[] out = new long[n];
        for (int i = 0; i < n; i++) out[i] = readLong();
        return out;
    }

    public FriendlyByteBuf writeLongArray(long[] value) {
        writeVarInt(value.length);
        for (long v : value) writeLong(v);
        return this;
    }

    public BlockPos readBlockPos() { return BlockPos.of(readLong()); }

    public FriendlyByteBuf writeBlockPos(BlockPos pos) {
        writeLong(pos.asLong());
        return this;
    }

    public net.minecraft.world.level.ChunkPos readChunkPos() { return new net.minecraft.world.level.ChunkPos(readLong()); }

    public FriendlyByteBuf writeChunkPos(net.minecraft.world.level.ChunkPos pos) {
        writeLong(pos.toLong());
        return this;
    }

    public net.minecraft.core.SectionPos readSectionPos() { return net.minecraft.core.SectionPos.of(readLong()); }

    public FriendlyByteBuf writeSectionPos(net.minecraft.core.SectionPos pos) {
        writeLong(pos.asLong());
        return this;
    }

    public java.util.Date readDate() { return new java.util.Date(readLong()); }

    public FriendlyByteBuf writeDate(java.util.Date date) {
        writeLong(date.getTime());
        return this;
    }

    public java.time.Instant readInstant() { return java.time.Instant.ofEpochMilli(readLong()); }

    public void writeInstant(java.time.Instant instant) { writeLong(instant.toEpochMilli()); }

    public java.util.BitSet readBitSet() { return java.util.BitSet.valueOf(readLongArray()); }

    public void writeBitSet(java.util.BitSet bits) { writeLongArray(bits.toLongArray()); }

    public java.util.BitSet readFixedBitSet(int size) {
        byte[] bytes = new byte[net.minecraft.util.Mth.positiveCeilDiv(size, 8)];
        readBytes(bytes);
        return java.util.BitSet.valueOf(bytes);
    }

    public void writeFixedBitSet(java.util.BitSet bits, int size) {
        if (bits.length() > size) {
            int length = bits.length();
            throw new io.netty.handler.codec.EncoderException("BitSet is larger than expected size (" + length + ">" + size + ")");
        }
        byte[] bytes = bits.toByteArray();
        writeBytes(java.util.Arrays.copyOf(bytes, net.minecraft.util.Mth.positiveCeilDiv(size, 8)));
    }

    public ResourceLocation readResourceLocation() { return new ResourceLocation(readUtf(MAX_STRING)); }

    public FriendlyByteBuf writeResourceLocation(ResourceLocation id) {
        writeUtf(id.toString());
        return this;
    }

    public <T extends Enum<T>> T readEnum(Class<T> type) { return type.getEnumConstants()[readVarInt()]; }

    public FriendlyByteBuf writeEnum(Enum<?> value) { return writeVarInt(value.ordinal()); }

    // ---------------------------------------------------------------- 묶음·선택 값·번호·NBT·키·벡터 (바닐라 1.20.1 과 같은 바이트·예외)

    public static <T> IntFunction<T> limitValue(IntFunction<T> function, int limit) {
        return i -> {
            if (i > limit) throw new DecoderException("Value " + i + " is larger than limit " + limit);
            return function.apply(i);
        };
    }

    public <T, C extends Collection<T>> C readCollection(IntFunction<C> collectionFactory, FriendlyByteBuf.Reader<T> decoder) {
        int n = readVarInt();
        C out = collectionFactory.apply(n);
        for (int i = 0; i < n; i++) out.add(decoder.apply(this));
        return out;
    }

    public <T> void writeCollection(Collection<T> collection, FriendlyByteBuf.Writer<T> encoder) {
        writeVarInt(collection.size());
        for (T v : collection) encoder.accept(this, v);
    }

    public <T> List<T> readList(FriendlyByteBuf.Reader<T> decoder) {
        return readCollection(ArrayList::new, decoder);
    }

    public <K, V, M extends Map<K, V>> M readMap(IntFunction<M> mapFactory, FriendlyByteBuf.Reader<K> keyDecoder, FriendlyByteBuf.Reader<V> valueDecoder) {
        int n = readVarInt();
        M out = mapFactory.apply(n);
        for (int i = 0; i < n; i++) {
            K k = keyDecoder.apply(this);
            V v = valueDecoder.apply(this);
            out.put(k, v);
        }
        return out;
    }

    /** 바닐라는 Maps.newHashMapWithExpectedSize(guava 32.1.2: n<3 이면 n+1, 아니면 ceil(n/0.75)) — HashMap.newHashMap 과 표 크기가 같다. */
    public <K, V> Map<K, V> readMap(FriendlyByteBuf.Reader<K> keyDecoder, FriendlyByteBuf.Reader<V> valueDecoder) {
        return readMap(HashMap::newHashMap, keyDecoder, valueDecoder);
    }

    public <K, V> void writeMap(Map<K, V> map, FriendlyByteBuf.Writer<K> keyEncoder, FriendlyByteBuf.Writer<V> valueEncoder) {
        writeVarInt(map.size());
        map.forEach((k, v) -> {
            keyEncoder.accept(this, k);
            valueEncoder.accept(this, v);
        });
    }

    public <T> T readNullable(FriendlyByteBuf.Reader<T> reader) { return readBoolean() ? reader.apply(this) : null; }

    public <T> void writeNullable(T value, FriendlyByteBuf.Writer<T> writer) {
        writeBoolean(value != null);
        if (value != null) writer.accept(this, value);
    }

    public <T> java.util.Optional<T> readOptional(FriendlyByteBuf.Reader<T> reader) {
        return readBoolean() ? java.util.Optional.of(reader.apply(this)) : java.util.Optional.empty();
    }

    public <T> void writeOptional(java.util.Optional<T> value, FriendlyByteBuf.Writer<T> writer) {
        writeBoolean(value.isPresent());
        if (value.isPresent()) writer.accept(this, value.get());
    }

    /** 바닐라: 값의 번호를 쓴다(표에 없으면 IllegalArgumentException). */
    public <T> void writeId(net.minecraft.core.IdMap<T> registry, T value) {
        int id = registry.getId(value);
        if (id == -1) throw new IllegalArgumentException("Can't find id for '" + value + "' in map " + registry);
        writeVarInt(id);
    }

    public <T> T readById(net.minecraft.core.IdMap<T> registry) { return registry.byId(readVarInt()); }

    /** 바닐라 1.20.1 패킷 NBT: 없으면 0 한 바이트, 있으면 빈 이름이 붙은 묶음. */
    public FriendlyByteBuf writeNbt(CompoundTag tag) {
        if (tag == null) {
            writeByte(0);
            return this;
        }
        try {
            NbtIo.write(tag, new io.netty.buffer.ByteBufOutputStream(this));
        } catch (Exception e) {
            throw new EncoderException(e);
        }
        return this;
    }

    public CompoundTag readNbt() { return readNbt(new NbtAccounter(DEFAULT_NBT_QUOTA)); }

    /** 0 이면 null. 바닐라처럼 IOException 은 EncoderException 으로 싼다. */
    public CompoundTag readNbt(NbtAccounter accounter) {
        int at = readerIndex();
        if (readByte() == 0) return null;
        readerIndex(at);
        try {
            return NbtIo.read(new io.netty.buffer.ByteBufInputStream(this), accounter);
        } catch (IOException e) {
            throw new EncoderException(e);
        }
    }

    // ---------------------------------------------------------------- 글·아이템

    /** 바닐라 MAX_COMPONENT_STRING_LENGTH. */
    public static final int MAX_COMPONENT_STRING_LENGTH = 262144;

    /** Paper: 채널이 정한 번역 언어(보낼 때만 쓴다). */
    public java.util.Locale adventure$locale;

    public Component readComponent() {
        Component c = Component.Serializer.fromJson(readUtf(MAX_COMPONENT_STRING_LENGTH));
        if (c == null) throw new DecoderException("Received unexpected null component");
        return c;
    }

    public FriendlyByteBuf writeComponent(Component text) { return writeUtf(Component.Serializer.toJson(text), MAX_COMPONENT_STRING_LENGTH); }

    /** 아이템 하나(번호·개수·NBT). 바이트는 서버의 같은 코덱이 만든다. */
    public FriendlyByteBuf writeItem(net.minecraft.world.item.ItemStack stack) {
        writeBytes(org.domi.furnace.compat.nms.NmsChunks.bridge().itemStackWireBytes(stack.furnaceValue()));
        return this;
    }

    public net.minecraft.world.item.ItemStack readItem() {
        var w = org.domi.furnace.compat.nms.NmsChunks.bridge().readItemStackWire(nioBuffer(readerIndex(), readableBytes()));
        skipBytes(w.length());
        return w.stack().isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : net.minecraft.world.item.ItemStack.fromFurnace(w.stack(), w.stack().amount());
    }

    public net.minecraft.core.GlobalPos readGlobalPos() {
        ResourceKey<net.minecraft.world.level.Level> dimension = readResourceKey(net.minecraft.core.registries.Registries.DIMENSION);
        return net.minecraft.core.GlobalPos.of(dimension, readBlockPos());
    }

    public void writeGlobalPos(net.minecraft.core.GlobalPos pos) {
        writeResourceKey(pos.dimension());
        writeBlockPos(pos.pos());
    }

    public <T> ResourceKey<T> readResourceKey(ResourceKey<? extends Registry<T>> registryKey) {
        return ResourceKey.create(registryKey, readResourceLocation());
    }

    public void writeResourceKey(ResourceKey<?> key) { writeResourceLocation(key.location()); }

    public BlockHitResult readBlockHitResult() {
        BlockPos pos = readBlockPos();
        Direction direction = readEnum(Direction.class);
        float x = readFloat();
        float y = readFloat();
        float z = readFloat();
        boolean inside = readBoolean();
        return new BlockHitResult(new Vec3(pos.getX() + (double) x, pos.getY() + (double) y, pos.getZ() + (double) z), direction, pos, inside);
    }

    public void writeBlockHitResult(BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        writeBlockPos(pos);
        writeEnum(hit.getDirection());
        Vec3 at = hit.getLocation();
        writeFloat((float) (at.x - pos.getX()));
        writeFloat((float) (at.y - pos.getY()));
        writeFloat((float) (at.z - pos.getZ()));
        writeBoolean(hit.isInside());
    }

    public Vector3f readVector3f() { return new Vector3f(readFloat(), readFloat(), readFloat()); }

    public void writeVector3f(Vector3f v) {
        writeFloat(v.x());
        writeFloat(v.y());
        writeFloat(v.z());
    }

    public Quaternionf readQuaternion() { return new Quaternionf(readFloat(), readFloat(), readFloat(), readFloat()); }

    public void writeQuaternion(Quaternionf q) {
        writeFloat(q.x);
        writeFloat(q.y);
        writeFloat(q.z);
        writeFloat(q.w);
    }

    /** 바닐라: 값 하나를 읽는 함수. */
    @FunctionalInterface
    public interface Reader<T> extends java.util.function.Function<FriendlyByteBuf, T> {
        default Reader<java.util.Optional<T>> asOptional() { return buf -> buf.readOptional(this); }
    }

    /** 바닐라: 값 하나를 쓰는 함수. */
    @FunctionalInterface
    public interface Writer<T> extends java.util.function.BiConsumer<FriendlyByteBuf, T> {
        default Writer<java.util.Optional<T>> asOptional() { return (buf, value) -> buf.writeOptional(value, this); }
    }

    // ---------------------------------------------------------------- 위임 (tools/compat/gen-friendly-bytebuf.py)
    // ByteBuf 가 선언하지 않고 ReferenceCounted 에서 물려받는 것(생성기가 못 본다)
    @Override public int refCnt() { return source.refCnt(); }
    @Override public boolean release() { return source.release(); }
    @Override public boolean release(int p0) { return source.release(p0); }


    @Override public int capacity() { return source.capacity(); }
    @Override public FriendlyByteBuf capacity(int p0) { source.capacity(p0); return this; }
    @Override public int maxCapacity() { return source.maxCapacity(); }
    @Override public io.netty.buffer.ByteBufAllocator alloc() { return source.alloc(); }
    @Override public java.nio.ByteOrder order() { return source.order(); }
    @Override public io.netty.buffer.ByteBuf order(java.nio.ByteOrder p0) { return source.order(p0); }
    @Override public io.netty.buffer.ByteBuf unwrap() { return source.unwrap(); }
    @Override public boolean isDirect() { return source.isDirect(); }
    @Override public boolean isReadOnly() { return source.isReadOnly(); }
    @Override public io.netty.buffer.ByteBuf asReadOnly() { return source.asReadOnly(); }
    @Override public int readerIndex() { return source.readerIndex(); }
    @Override public FriendlyByteBuf readerIndex(int p0) { source.readerIndex(p0); return this; }
    @Override public int writerIndex() { return source.writerIndex(); }
    @Override public FriendlyByteBuf writerIndex(int p0) { source.writerIndex(p0); return this; }
    @Override public FriendlyByteBuf setIndex(int p0, int p1) { source.setIndex(p0, p1); return this; }
    @Override public int readableBytes() { return source.readableBytes(); }
    @Override public int writableBytes() { return source.writableBytes(); }
    @Override public int maxWritableBytes() { return source.maxWritableBytes(); }
    @Override public boolean isReadable() { return source.isReadable(); }
    @Override public boolean isReadable(int p0) { return source.isReadable(p0); }
    @Override public boolean isWritable() { return source.isWritable(); }
    @Override public boolean isWritable(int p0) { return source.isWritable(p0); }
    @Override public FriendlyByteBuf clear() { source.clear(); return this; }
    @Override public FriendlyByteBuf markReaderIndex() { source.markReaderIndex(); return this; }
    @Override public FriendlyByteBuf resetReaderIndex() { source.resetReaderIndex(); return this; }
    @Override public FriendlyByteBuf markWriterIndex() { source.markWriterIndex(); return this; }
    @Override public FriendlyByteBuf resetWriterIndex() { source.resetWriterIndex(); return this; }
    @Override public FriendlyByteBuf discardReadBytes() { source.discardReadBytes(); return this; }
    @Override public FriendlyByteBuf discardSomeReadBytes() { source.discardSomeReadBytes(); return this; }
    @Override public FriendlyByteBuf ensureWritable(int p0) { source.ensureWritable(p0); return this; }
    @Override public int ensureWritable(int p0, boolean p1) { return source.ensureWritable(p0, p1); }
    @Override public boolean getBoolean(int p0) { return source.getBoolean(p0); }
    @Override public byte getByte(int p0) { return source.getByte(p0); }
    @Override public short getUnsignedByte(int p0) { return source.getUnsignedByte(p0); }
    @Override public short getShort(int p0) { return source.getShort(p0); }
    @Override public short getShortLE(int p0) { return source.getShortLE(p0); }
    @Override public int getUnsignedShort(int p0) { return source.getUnsignedShort(p0); }
    @Override public int getUnsignedShortLE(int p0) { return source.getUnsignedShortLE(p0); }
    @Override public int getMedium(int p0) { return source.getMedium(p0); }
    @Override public int getMediumLE(int p0) { return source.getMediumLE(p0); }
    @Override public int getUnsignedMedium(int p0) { return source.getUnsignedMedium(p0); }
    @Override public int getUnsignedMediumLE(int p0) { return source.getUnsignedMediumLE(p0); }
    @Override public int getInt(int p0) { return source.getInt(p0); }
    @Override public int getIntLE(int p0) { return source.getIntLE(p0); }
    @Override public long getUnsignedInt(int p0) { return source.getUnsignedInt(p0); }
    @Override public long getUnsignedIntLE(int p0) { return source.getUnsignedIntLE(p0); }
    @Override public long getLong(int p0) { return source.getLong(p0); }
    @Override public long getLongLE(int p0) { return source.getLongLE(p0); }
    @Override public char getChar(int p0) { return source.getChar(p0); }
    @Override public float getFloat(int p0) { return source.getFloat(p0); }
    @Override public double getDouble(int p0) { return source.getDouble(p0); }
    @Override public FriendlyByteBuf getBytes(int p0, io.netty.buffer.ByteBuf p1) { source.getBytes(p0, p1); return this; }
    @Override public FriendlyByteBuf getBytes(int p0, io.netty.buffer.ByteBuf p1, int p2) { source.getBytes(p0, p1, p2); return this; }
    @Override public FriendlyByteBuf getBytes(int p0, io.netty.buffer.ByteBuf p1, int p2, int p3) { source.getBytes(p0, p1, p2, p3); return this; }
    @Override public FriendlyByteBuf getBytes(int p0, byte[] p1) { source.getBytes(p0, p1); return this; }
    @Override public FriendlyByteBuf getBytes(int p0, byte[] p1, int p2, int p3) { source.getBytes(p0, p1, p2, p3); return this; }
    @Override public FriendlyByteBuf getBytes(int p0, java.nio.ByteBuffer p1) { source.getBytes(p0, p1); return this; }
    @Override public FriendlyByteBuf getBytes(int p0, java.io.OutputStream p1, int p2) throws java.io.IOException { source.getBytes(p0, p1, p2); return this; }
    @Override public int getBytes(int p0, java.nio.channels.GatheringByteChannel p1, int p2) throws java.io.IOException { return source.getBytes(p0, p1, p2); }
    @Override public int getBytes(int p0, java.nio.channels.FileChannel p1, long p2, int p3) throws java.io.IOException { return source.getBytes(p0, p1, p2, p3); }
    @Override public java.lang.CharSequence getCharSequence(int p0, int p1, java.nio.charset.Charset p2) { return source.getCharSequence(p0, p1, p2); }
    @Override public FriendlyByteBuf setBoolean(int p0, boolean p1) { source.setBoolean(p0, p1); return this; }
    @Override public FriendlyByteBuf setByte(int p0, int p1) { source.setByte(p0, p1); return this; }
    @Override public FriendlyByteBuf setShort(int p0, int p1) { source.setShort(p0, p1); return this; }
    @Override public FriendlyByteBuf setShortLE(int p0, int p1) { source.setShortLE(p0, p1); return this; }
    @Override public FriendlyByteBuf setMedium(int p0, int p1) { source.setMedium(p0, p1); return this; }
    @Override public FriendlyByteBuf setMediumLE(int p0, int p1) { source.setMediumLE(p0, p1); return this; }
    @Override public FriendlyByteBuf setInt(int p0, int p1) { source.setInt(p0, p1); return this; }
    @Override public FriendlyByteBuf setIntLE(int p0, int p1) { source.setIntLE(p0, p1); return this; }
    @Override public FriendlyByteBuf setLong(int p0, long p1) { source.setLong(p0, p1); return this; }
    @Override public FriendlyByteBuf setLongLE(int p0, long p1) { source.setLongLE(p0, p1); return this; }
    @Override public FriendlyByteBuf setChar(int p0, int p1) { source.setChar(p0, p1); return this; }
    @Override public FriendlyByteBuf setFloat(int p0, float p1) { source.setFloat(p0, p1); return this; }
    @Override public FriendlyByteBuf setDouble(int p0, double p1) { source.setDouble(p0, p1); return this; }
    @Override public FriendlyByteBuf setBytes(int p0, io.netty.buffer.ByteBuf p1) { source.setBytes(p0, p1); return this; }
    @Override public FriendlyByteBuf setBytes(int p0, io.netty.buffer.ByteBuf p1, int p2) { source.setBytes(p0, p1, p2); return this; }
    @Override public FriendlyByteBuf setBytes(int p0, io.netty.buffer.ByteBuf p1, int p2, int p3) { source.setBytes(p0, p1, p2, p3); return this; }
    @Override public FriendlyByteBuf setBytes(int p0, byte[] p1) { source.setBytes(p0, p1); return this; }
    @Override public FriendlyByteBuf setBytes(int p0, byte[] p1, int p2, int p3) { source.setBytes(p0, p1, p2, p3); return this; }
    @Override public FriendlyByteBuf setBytes(int p0, java.nio.ByteBuffer p1) { source.setBytes(p0, p1); return this; }
    @Override public int setBytes(int p0, java.io.InputStream p1, int p2) throws java.io.IOException { return source.setBytes(p0, p1, p2); }
    @Override public int setBytes(int p0, java.nio.channels.ScatteringByteChannel p1, int p2) throws java.io.IOException { return source.setBytes(p0, p1, p2); }
    @Override public int setBytes(int p0, java.nio.channels.FileChannel p1, long p2, int p3) throws java.io.IOException { return source.setBytes(p0, p1, p2, p3); }
    @Override public FriendlyByteBuf setZero(int p0, int p1) { source.setZero(p0, p1); return this; }
    @Override public int setCharSequence(int p0, java.lang.CharSequence p1, java.nio.charset.Charset p2) { return source.setCharSequence(p0, p1, p2); }
    @Override public boolean readBoolean() { return source.readBoolean(); }
    @Override public byte readByte() { return source.readByte(); }
    @Override public short readUnsignedByte() { return source.readUnsignedByte(); }
    @Override public short readShort() { return source.readShort(); }
    @Override public short readShortLE() { return source.readShortLE(); }
    @Override public int readUnsignedShort() { return source.readUnsignedShort(); }
    @Override public int readUnsignedShortLE() { return source.readUnsignedShortLE(); }
    @Override public int readMedium() { return source.readMedium(); }
    @Override public int readMediumLE() { return source.readMediumLE(); }
    @Override public int readUnsignedMedium() { return source.readUnsignedMedium(); }
    @Override public int readUnsignedMediumLE() { return source.readUnsignedMediumLE(); }
    @Override public int readInt() { return source.readInt(); }
    @Override public int readIntLE() { return source.readIntLE(); }
    @Override public long readUnsignedInt() { return source.readUnsignedInt(); }
    @Override public long readUnsignedIntLE() { return source.readUnsignedIntLE(); }
    @Override public long readLong() { return source.readLong(); }
    @Override public long readLongLE() { return source.readLongLE(); }
    @Override public char readChar() { return source.readChar(); }
    @Override public float readFloat() { return source.readFloat(); }
    @Override public double readDouble() { return source.readDouble(); }
    @Override public io.netty.buffer.ByteBuf readBytes(int p0) { return source.readBytes(p0); }
    @Override public io.netty.buffer.ByteBuf readSlice(int p0) { return source.readSlice(p0); }
    @Override public io.netty.buffer.ByteBuf readRetainedSlice(int p0) { return source.readRetainedSlice(p0); }
    @Override public FriendlyByteBuf readBytes(io.netty.buffer.ByteBuf p0) { source.readBytes(p0); return this; }
    @Override public FriendlyByteBuf readBytes(io.netty.buffer.ByteBuf p0, int p1) { source.readBytes(p0, p1); return this; }
    @Override public FriendlyByteBuf readBytes(io.netty.buffer.ByteBuf p0, int p1, int p2) { source.readBytes(p0, p1, p2); return this; }
    @Override public FriendlyByteBuf readBytes(byte[] p0) { source.readBytes(p0); return this; }
    @Override public FriendlyByteBuf readBytes(byte[] p0, int p1, int p2) { source.readBytes(p0, p1, p2); return this; }
    @Override public FriendlyByteBuf readBytes(java.nio.ByteBuffer p0) { source.readBytes(p0); return this; }
    @Override public FriendlyByteBuf readBytes(java.io.OutputStream p0, int p1) throws java.io.IOException { source.readBytes(p0, p1); return this; }
    @Override public int readBytes(java.nio.channels.GatheringByteChannel p0, int p1) throws java.io.IOException { return source.readBytes(p0, p1); }
    @Override public java.lang.CharSequence readCharSequence(int p0, java.nio.charset.Charset p1) { return source.readCharSequence(p0, p1); }
    @Override public int readBytes(java.nio.channels.FileChannel p0, long p1, int p2) throws java.io.IOException { return source.readBytes(p0, p1, p2); }
    @Override public FriendlyByteBuf skipBytes(int p0) { source.skipBytes(p0); return this; }
    @Override public FriendlyByteBuf writeBoolean(boolean p0) { source.writeBoolean(p0); return this; }
    @Override public FriendlyByteBuf writeByte(int p0) { source.writeByte(p0); return this; }
    @Override public FriendlyByteBuf writeShort(int p0) { source.writeShort(p0); return this; }
    @Override public FriendlyByteBuf writeShortLE(int p0) { source.writeShortLE(p0); return this; }
    @Override public FriendlyByteBuf writeMedium(int p0) { source.writeMedium(p0); return this; }
    @Override public FriendlyByteBuf writeMediumLE(int p0) { source.writeMediumLE(p0); return this; }
    @Override public FriendlyByteBuf writeInt(int p0) { source.writeInt(p0); return this; }
    @Override public FriendlyByteBuf writeIntLE(int p0) { source.writeIntLE(p0); return this; }
    @Override public FriendlyByteBuf writeLong(long p0) { source.writeLong(p0); return this; }
    @Override public FriendlyByteBuf writeLongLE(long p0) { source.writeLongLE(p0); return this; }
    @Override public FriendlyByteBuf writeChar(int p0) { source.writeChar(p0); return this; }
    @Override public FriendlyByteBuf writeFloat(float p0) { source.writeFloat(p0); return this; }
    @Override public FriendlyByteBuf writeDouble(double p0) { source.writeDouble(p0); return this; }
    @Override public FriendlyByteBuf writeBytes(io.netty.buffer.ByteBuf p0) { source.writeBytes(p0); return this; }
    @Override public FriendlyByteBuf writeBytes(io.netty.buffer.ByteBuf p0, int p1) { source.writeBytes(p0, p1); return this; }
    @Override public FriendlyByteBuf writeBytes(io.netty.buffer.ByteBuf p0, int p1, int p2) { source.writeBytes(p0, p1, p2); return this; }
    @Override public FriendlyByteBuf writeBytes(byte[] p0) { source.writeBytes(p0); return this; }
    @Override public FriendlyByteBuf writeBytes(byte[] p0, int p1, int p2) { source.writeBytes(p0, p1, p2); return this; }
    @Override public FriendlyByteBuf writeBytes(java.nio.ByteBuffer p0) { source.writeBytes(p0); return this; }
    @Override public int writeBytes(java.io.InputStream p0, int p1) throws java.io.IOException { return source.writeBytes(p0, p1); }
    @Override public int writeBytes(java.nio.channels.ScatteringByteChannel p0, int p1) throws java.io.IOException { return source.writeBytes(p0, p1); }
    @Override public int writeBytes(java.nio.channels.FileChannel p0, long p1, int p2) throws java.io.IOException { return source.writeBytes(p0, p1, p2); }
    @Override public FriendlyByteBuf writeZero(int p0) { source.writeZero(p0); return this; }
    @Override public int writeCharSequence(java.lang.CharSequence p0, java.nio.charset.Charset p1) { return source.writeCharSequence(p0, p1); }
    @Override public int indexOf(int p0, int p1, byte p2) { return source.indexOf(p0, p1, p2); }
    @Override public int bytesBefore(byte p0) { return source.bytesBefore(p0); }
    @Override public int bytesBefore(int p0, byte p1) { return source.bytesBefore(p0, p1); }
    @Override public int bytesBefore(int p0, int p1, byte p2) { return source.bytesBefore(p0, p1, p2); }
    @Override public int forEachByte(io.netty.util.ByteProcessor p0) { return source.forEachByte(p0); }
    @Override public int forEachByte(int p0, int p1, io.netty.util.ByteProcessor p2) { return source.forEachByte(p0, p1, p2); }
    @Override public int forEachByteDesc(io.netty.util.ByteProcessor p0) { return source.forEachByteDesc(p0); }
    @Override public int forEachByteDesc(int p0, int p1, io.netty.util.ByteProcessor p2) { return source.forEachByteDesc(p0, p1, p2); }
    @Override public io.netty.buffer.ByteBuf copy() { return source.copy(); }
    @Override public io.netty.buffer.ByteBuf copy(int p0, int p1) { return source.copy(p0, p1); }
    @Override public io.netty.buffer.ByteBuf slice() { return source.slice(); }
    @Override public io.netty.buffer.ByteBuf retainedSlice() { return source.retainedSlice(); }
    @Override public io.netty.buffer.ByteBuf slice(int p0, int p1) { return source.slice(p0, p1); }
    @Override public io.netty.buffer.ByteBuf retainedSlice(int p0, int p1) { return source.retainedSlice(p0, p1); }
    @Override public io.netty.buffer.ByteBuf duplicate() { return source.duplicate(); }
    @Override public io.netty.buffer.ByteBuf retainedDuplicate() { return source.retainedDuplicate(); }
    @Override public int nioBufferCount() { return source.nioBufferCount(); }
    @Override public java.nio.ByteBuffer nioBuffer() { return source.nioBuffer(); }
    @Override public java.nio.ByteBuffer nioBuffer(int p0, int p1) { return source.nioBuffer(p0, p1); }
    @Override public java.nio.ByteBuffer internalNioBuffer(int p0, int p1) { return source.internalNioBuffer(p0, p1); }
    @Override public java.nio.ByteBuffer[] nioBuffers() { return source.nioBuffers(); }
    @Override public java.nio.ByteBuffer[] nioBuffers(int p0, int p1) { return source.nioBuffers(p0, p1); }
    @Override public boolean hasArray() { return source.hasArray(); }
    @Override public byte[] array() { return source.array(); }
    @Override public int arrayOffset() { return source.arrayOffset(); }
    @Override public boolean hasMemoryAddress() { return source.hasMemoryAddress(); }
    @Override public long memoryAddress() { return source.memoryAddress(); }
    @Override public java.lang.String toString(java.nio.charset.Charset p0) { return source.toString(p0); }
    @Override public java.lang.String toString(int p0, int p1, java.nio.charset.Charset p2) { return source.toString(p0, p1, p2); }
    @Override public int hashCode() { return source.hashCode(); }
    @Override public boolean equals(java.lang.Object p0) { return source.equals(p0); }
    @Override public int compareTo(io.netty.buffer.ByteBuf p0) { return source.compareTo(p0); }
    @Override public java.lang.String toString() { return source.toString(); }
    @Override public FriendlyByteBuf retain(int p0) { source.retain(p0); return this; }
    @Override public FriendlyByteBuf retain() { source.retain(); return this; }
    @Override public FriendlyByteBuf touch() { source.touch(); return this; }
    @Override public FriendlyByteBuf touch(java.lang.Object p0) { source.touch(p0); return this; }

}
