package net.minecraft.network.codec;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 번호 → 코덱 목록 shim(Mojang 이름, N3 1단계). 패킷 등록부를 읽는 플러그인(ProtocolLib 등)이 {@code byId} 목록과
 * {@link Entry} 의 {@code type()}·{@code serializer()} 로 "번호 ↔ 패킷 종류"를 얻는다. 목록의 인덱스가 와이어 번호다.
 * {@code toId} 는 바닐라처럼 fastutil 지도다(플러그인이 리플렉션으로 꺼내 그 형식으로 쓴다).
 */
class IdDispatchCodec {

    private static final int UNKNOWN_TYPE = -1;

    private final Function<V, ? extends T> typeGetter;
    private final List<Entry<B, V, T>> byId;
    private final Object2IntMap<T> toId;

    IdDispatchCodec(Function<V, ? extends T> typeGetter, List<Entry<B, V, T>> byId, Object2IntMap<T> toId) {
        this.typeGetter = typeGetter;
        this.byId = byId;
        this.toId = toId;
    }

    public static <B extends io.netty.buffer.ByteBuf, V, T> Builder<B, V, T> builder(Function<V, ? extends T> typeGetter) {
        return new Builder<>(typeGetter);
    }

    /** 번호 → 종류. 없으면 null. */
    public T typeOf(int id) { return id >= 0 && id < byId.size() ? byId.get(id).type() : null; }

    /** 종류 → 번호. 없으면 -1. */
    public int idOf(T type) { return toId.getInt(type); }

    /** 바닐라: 번호를 읽고 그 종류의 코덱으로 본문을 읽는다. 모르는 번호·본문 실패는 DecoderException. */
    @Override
    public V decode(B input) {
        int id = net.minecraft.network.VarInt.read(input);
        if (id < 0 || id >= byId.size()) throw new io.netty.handler.codec.DecoderException("Received unknown packet id " + id);
        Entry<B, V, T> entry = byId.get(id);
        try {
            return entry.serializer().decode(input);
        } catch (Exception e) {
            throw new io.netty.handler.codec.DecoderException("Failed to decode packet '" + entry.type() + "'", e);
        }
    }

    /** 바닐라: 번호를 쓰고 그 종류의 코덱으로 본문을 쓴다. 이 표에 없는 종류·본문 실패는 EncoderException. */
    @Override
    public void encode(B output, V value) {
        T type = typeGetter.apply(value);
        int id = toId.getOrDefault(type, UNKNOWN_TYPE);
        if (id == UNKNOWN_TYPE) throw new io.netty.handler.codec.EncoderException("Sending unknown packet '" + type + "'");
        net.minecraft.network.VarInt.write(output, id);
        try {
            @SuppressWarnings("unchecked")
            StreamCodec<? super B, V> serializer = (StreamCodec<? super B, V>) byId.get(id).serializer();
            serializer.encode(output, value);
        } catch (Exception e) {
            throw new io.netty.handler.codec.EncoderException("Failed to encode packet '" + type + "'", e);
        }
    }

    record Entry<B, V, T>(StreamCodec<? super B, ? extends V> serializer, T type) {}

    public static class Builder<B extends io.netty.buffer.ByteBuf, V, T> {
        private final List<Entry<B, V, T>> entries = new ArrayList<>();
        private final Function<V, ? extends T> typeGetter;

        Builder(Function<V, ? extends T> typeGetter) { this.typeGetter = typeGetter; }

        public Builder<B, V, T> add(T type, StreamCodec<? super B, ? extends V> serializer) {
            entries.add(new Entry<>(serializer, type));
            return this;
        }

        public IdDispatchCodec<B, V, T> build() {
            Object2IntOpenHashMap<T> toId = new Object2IntOpenHashMap<>();
            toId.defaultReturnValue(UNKNOWN_TYPE);
            for (int i = 0; i < entries.size(); i++) {
                if (toId.putIfAbsent(entries.get(i).type(), i) != UNKNOWN_TYPE) throw new IllegalStateException("Duplicate registration for type " + entries.get(i).type());
            }
            return new IdDispatchCodec<>(typeGetter, List.copyOf(entries), Object2IntMaps.unmodifiable(toId));
        }
    }
}
