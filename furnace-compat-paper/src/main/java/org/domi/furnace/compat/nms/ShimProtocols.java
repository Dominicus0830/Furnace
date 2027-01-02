package org.domi.furnace.compat.nms;

import io.netty.buffer.ByteBuf;
import java.util.function.Function;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.codec.IdDispatchCodec;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.BundlerInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.PacketType;
import net.minecraft.network.protocol.SimpleUnboundProtocol;
import net.minecraft.network.protocol.UnboundProtocol;

/**
 * 생성된 {@code *Protocols} shim 이 쓰는 도우미(N3 1단계). 패킷 종류 목록(번호 순서)에서 바닐라 모양의 {@link SimpleUnboundProtocol} 와
 * 묶은 {@link ProtocolInfo} 를 만든다. 코덱은 바닐라처럼 "번호(VarInt) + 본문"이고 본문은 종류마다 {@link NmsPacketCodecs} 가 읽고 쓴다.
 * 본문 코덱이 받는 버퍼는 묶을 때 준 함수가 감싼 것이다(바닐라: {@code RegistryFriendlyByteBuf.decorator(…)}).
 */
public final class ShimProtocols {

    private ShimProtocols() {}

    public static <T extends PacketListener> SimpleUnboundProtocol<T, ByteBuf> unbound(ConnectionProtocol id, PacketFlow flow, PacketType<?>... types) {
        return new UnboundImpl<>(id, flow, types);
    }

    /** 문맥을 받는 꼴(게임 서버 쪽). 문맥은 크리에이티브 칸 패킷을 걸러 내는 데만 쓰고, 그 검사는 서버 본체가 패킷을 받을 때 한다. */
    public static <T extends PacketListener, C> UnboundProtocol<T, ByteBuf, C> contextUnbound(ConnectionProtocol id, PacketFlow flow, PacketType<?>... types) {
        var simple = new UnboundImpl<T>(id, flow, types);
        return new UnboundProtocol<>() {
            @Override public ProtocolInfo<T> bind(Function<ByteBuf, ByteBuf> bufferFactory, C context) { return simple.bind(bufferFactory); }

            @Override public ProtocolInfo.Details details() { return simple; }
        };
    }

    private static final class UnboundImpl<T extends PacketListener> implements SimpleUnboundProtocol<T, ByteBuf>, ProtocolInfo.Details {
        private final ConnectionProtocol id;
        private final PacketFlow flow;
        private final PacketType<?>[] types;

        UnboundImpl(ConnectionProtocol id, PacketFlow flow, PacketType<?>[] types) {
            this.id = id;
            this.flow = flow;
            this.types = types.clone();
        }

        @Override
        public ProtocolInfo<T> bind(Function<ByteBuf, ByteBuf> bufferFactory) {
            IdDispatchCodec.Builder<ByteBuf, Packet<?>, PacketType<?>> builder = IdDispatchCodec.builder(NmsPacketCodecs.typeGetter(types));
            for (PacketType<?> t : types) builder.add(t, NmsPacketCodecs.serializer(id, t, bufferFactory));
            @SuppressWarnings("unchecked")
            StreamCodec<ByteBuf, Packet<? super T>> codec = (StreamCodec<ByteBuf, Packet<? super T>>) (StreamCodec<?, ?>) builder.build();
            return new BoundImpl<>(id, flow, codec);
        }

        @Override public ProtocolInfo.Details details() { return this; }

        @Override public ConnectionProtocol id() { return id; }

        @Override public PacketFlow flow() { return flow; }

        @Override
        public void listPackets(PacketVisitor visitor) {
            for (int i = 0; i < types.length; i++) visitor.accept(types[i], i);
        }
    }

    private static final class BoundImpl<T extends PacketListener> implements ProtocolInfo<T> {
        private final ConnectionProtocol id;
        private final PacketFlow flow;
        private final StreamCodec<ByteBuf, Packet<? super T>> codec;

        BoundImpl(ConnectionProtocol id, PacketFlow flow, StreamCodec<ByteBuf, Packet<? super T>> codec) {
            this.id = id;
            this.flow = flow;
            this.codec = codec;
        }

        @Override public ConnectionProtocol id() { return id; }

        @Override public PacketFlow flow() { return flow; }

        @Override public StreamCodec<ByteBuf, Packet<? super T>> codec() { return codec; }

        @Override public BundlerInfo bundlerInfo() { return BundlerInfo.EMPTY; }
    }
}
