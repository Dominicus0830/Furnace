package org.domi.furnace.compat.nms;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.PacketType;
import org.domi.furnace.api.internal.PacketCodecInternals;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.ServerboundPacket;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.compat.CompatInternals;

/**
 * NMS 패킷 ↔ 와이어 바이트(번호 뺀 본문). {@code GameProtocols…codec()} 과 패킷 클래스의 {@code STREAM_CODEC} 을 부르는 플러그인이 바닐라 1.21.1 과 같은 바이트를 얻게 한다.
 *
 * <p>길은 둘이고 종류마다 규칙 하나로 고른다.
 * <ol>
 *   <li>패킷 클래스에 {@code STREAM_CODEC} 이 있으면 그것 — 전체 껍데기에서는 Paper 몸통 그대로라 버퍼를 직접 읽고 쓴다.</li>
 *   <li>없으면 서버 코덱 다리({@link #bridge}): shim ↔ Furnace 패킷 ↔ 서버가 접속자와 주고받을 때 쓰는 코덱. 생성 shim 가운데 바닐라 몸통이
 *       그대로 돌 수 없는 종류는 생성기가 {@code STREAM_CODEC} 상수에 이 다리를 넣는다.</li>
 * </ol>
 * 어느 쪽이든 못 바꾸는 값은 까닭을 밝혀 던진다(틀린 바이트를 내지 않는다).
 */
public final class NmsPacketCodecs {

    private NmsPacketCodecs() {}

    /** 서버 코덱이 아는 연결 단계. */
    private static final Set<String> PLAY_STATES = Set.of("game", "common", "cookie", "ping");

    private record Kind(PacketDirection direction, String wireName) {}

    /** (방향, 와이어 이름) → 패킷 클래스 이름. 같은 이름이 여러 단계에 있으면 play 단계 것이 앞선다. */
    private static final Map<Kind, PacketDef> BY_WIRE = new HashMap<>();
    static {
        for (PacketDef d : PacketSchema.current().packets()) {
            Kind k = new Kind(d.direction(), d.wireName());
            if (PLAY_STATES.contains(d.state())) BY_WIRE.put(k, d);
            else BY_WIRE.putIfAbsent(k, d);
        }
    }

    private static PacketDirection direction(PacketType<?> type) {
        return type.flow() == PacketFlow.CLIENTBOUND ? PacketDirection.CLIENTBOUND : PacketDirection.SERVERBOUND;
    }

    static PacketDef def(PacketType<?> type) { return BY_WIRE.get(new Kind(direction(type), type.id().getPath())); }

    // ------------------------------------------------------------------ 종류 찾기

    /** 바닐라 {@code Packet#type()}. 손 인터페이스에는 없고 전체 껍데기에만 있어 이름으로 찾는다. */
    private static final java.lang.reflect.Method TYPE = packetMethod("type");

    private static java.lang.reflect.Method packetMethod(String name) {
        try {
            return Packet.class.getMethod(name);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /** 이 표의 패킷 클래스 → 종류. 플러그인이 만든 클래스는 바닐라처럼 자기 {@code type()} 이 답한다. */
    static Function<Packet<?>, PacketType<?>> typeGetter(PacketType<?>[] types) {
        Map<String, PacketType<?>> byClass = new HashMap<>();
        for (PacketType<?> t : types) {
            PacketDef d = def(t);
            if (d != null) byClass.put(d.binaryName(), t);
        }
        return p -> {
            PacketType<?> known = byClass.get(p.getClass().getName());
            return known != null ? known : declaredType(p);
        };
    }

    /** 바닐라 {@code Packet#type()}: 표에 있는 클래스는 표에서, 플러그인이 만든 클래스는 그 답. */
    public static PacketType<?> typeOf(Packet<?> p) {
        PacketType<?> known = Types.CLIENTBOUND.apply(p);
        return known != null ? known : Types.SERVERBOUND.apply(p);
    }

    private static final class Types {
        static final Function<Packet<?>, PacketType<?>> CLIENTBOUND = of(net.minecraft.network.protocol.game.GameProtocols.CLIENTBOUND_TEMPLATE),
                SERVERBOUND = of(net.minecraft.network.protocol.game.GameProtocols.SERVERBOUND_TEMPLATE);

        private static Function<Packet<?>, PacketType<?>> of(net.minecraft.network.ProtocolInfo.DetailsProvider template) {
            var types = new java.util.ArrayList<PacketType<?>>();
            template.details().listPackets((t, id) -> types.add(t));
            return typeGetter(types.toArray(PacketType<?>[]::new));
        }
    }

    private static final java.lang.reflect.Method LARGE_FALLBACK = packetMethod("hasLargePacketFallback");

    /** Paper {@code Packet#hasLargePacketFallback()} — {@link #TYPE} 처럼 전체 껍데기에만 있다. */
    public static boolean hasLargePacketFallback(Packet<?> p) {
        return LARGE_FALLBACK != null && (Boolean) call(LARGE_FALLBACK, p);
    }

    private static PacketType<?> declaredType(Packet<?> p) {
        return TYPE == null ? null : (PacketType<?>) call(TYPE, p);
    }

    private static Object call(java.lang.reflect.Method m, Packet<?> p) {
        try {
            return m.invoke(p);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error r) throw r;
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ 직렬화

    /** 이 종류의 본문 코덱(첫 사용 때 고른다 — 표를 만들 때 패킷 클래스 이백 개를 초기화하지 않는다). 버퍼는 묶을 때 준 함수로 감싸서 준다. */
    static StreamCodec<ByteBuf, Packet<?>> serializer(net.minecraft.network.ConnectionProtocol stage, PacketType<?> type, Function<ByteBuf, ByteBuf> buffers) {
        return new Lazy(stage, type, buffers);
    }

    private static final class Lazy implements StreamCodec<ByteBuf, Packet<?>> {
        private final net.minecraft.network.ConnectionProtocol stage;
        private final PacketType<?> type;
        private final Function<ByteBuf, ByteBuf> buffers;
        private volatile StreamCodec<ByteBuf, Packet<?>> codec;

        Lazy(net.minecraft.network.ConnectionProtocol stage, PacketType<?> type, Function<ByteBuf, ByteBuf> buffers) {
            this.stage = stage;
            this.type = type;
            this.buffers = buffers;
        }

        private StreamCodec<ByteBuf, Packet<?>> codec() {
            var c = codec;
            if (c == null) codec = c = choose(stage, type);
            return c;
        }

        @Override public Packet<?> decode(ByteBuf in) { return codec().decode(buffers.apply(in)); }

        @Override public void encode(ByteBuf out, Packet<?> value) { codec().encode(buffers.apply(out), value); }
    }

    private static StreamCodec<ByteBuf, Packet<?>> choose(net.minecraft.network.ConnectionProtocol stage, PacketType<?> type) {
        PacketDef d = def(type);
        if (d == null) return refused(type.toString(), "no packet class is known for this kind");
        if (d.wireName().equals("bundle_delimiter")) return DELIMITER;
        StreamCodec<ByteBuf, Packet<?>> own = declaredCodec(d.binaryName());
        // 서버가 보내는 플러그인 메시지는 단계마다 코덱이 따로다(설정 단계는 서버 이름표를 값으로 푼다)
        if (own == null && stage == net.minecraft.network.ConnectionProtocol.CONFIGURATION) own = declaredCodec(d.binaryName(), "CONFIG_STREAM_CODEC");
        if (own != null) return own;
        if (!PLAY_STATES.contains(d.state())) return refused(type.toString(), "the packet class has no STREAM_CODEC and the server codec bridge covers the play stage only");
        return bridge(d);
    }

    private static StreamCodec<ByteBuf, Packet<?>> declaredCodec(String className) { return declaredCodec(className, "STREAM_CODEC"); }

    @SuppressWarnings("unchecked")
    private static StreamCodec<ByteBuf, Packet<?>> declaredCodec(String className, String field) {
        try {
            var f = Class.forName(className, true, NmsPacketCodecs.class.getClassLoader()).getField(field);
            return (StreamCodec<ByteBuf, Packet<?>>) f.get(null);
        } catch (NoSuchFieldException e) {
            return null;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(className, e);
        }
    }

    /** 패킷 클래스가 스스로 읽고 쓰는 코덱. 없거나 서버 코덱 다리({@link #bridge})면 null. */
    static StreamCodec<ByteBuf, Packet<?>> ownCodec(PacketDef d) {
        StreamCodec<ByteBuf, Packet<?>> c = declaredCodec(d.binaryName());
        return c instanceof Bridge ? null : c;
    }

    /** 이 종류의 본문을 읽고 쓸 길이 있는가({@link #choose} 가 까닭을 밝혀 거절하는 종류가 아닌가). 전체 껍데기가 없으면 play 밖 단계의 종류는 없다. */
    static boolean readable(PacketDef d) { return declaredCodec(d.binaryName()) != null || PLAY_STATES.contains(d.state()); }

    private static StreamCodec<ByteBuf, Packet<?>> refused(String what, String why) {
        return StreamCodec.of((out, v) -> { throw new UnsupportedNmsCall("packet codec " + what, why); },
                in -> { throw new UnsupportedNmsCall("packet codec " + what, why); });
    }

    /** 묶음 구분자: 본문이 없다. 바닐라는 읽을 때 늘 같은 객체를 돌려준다. */
    private static final StreamCodec<ByteBuf, Packet<?>> DELIMITER = StreamCodec.of((out, v) -> {}, in -> Delimiter.INSTANCE);

    private static final class Delimiter {
        static final Packet<?> INSTANCE = new net.minecraft.network.protocol.game.ClientboundBundleDelimiterPacket();
    }

    /** 생성 shim 의 {@code STREAM_CODEC}: 서버 코덱 다리("상태/방향/와이어 이름"). */
    @SuppressWarnings("unchecked")
    public static <B extends ByteBuf, P extends Packet<?>> StreamCodec<B, P> bridge(String schemaKey) {
        String[] k = schemaKey.split("/");
        PacketDef d = BY_WIRE.get(new Kind(PacketDirection.valueOf(k[1].toUpperCase(Locale.ROOT)), k[2]));
        if (d == null) throw new IllegalArgumentException("unknown packet kind: " + schemaKey);
        return (StreamCodec<B, P>) (StreamCodec<?, ?>) bridge(d);
    }

    private static StreamCodec<ByteBuf, Packet<?>> bridge(PacketDef d) { return new Bridge(d); }

    private record Bridge(PacketDef d) implements StreamCodec<ByteBuf, Packet<?>> {
        private boolean clientbound() { return d.direction() == PacketDirection.CLIENTBOUND; }

        @Override
        public void encode(ByteBuf out, Packet<?> v) {
            out.writeBytes(codec().encode(clientbound() ? PacketDelivery.convert(v) : ServerboundBridge.toFurnace(v)).body());
        }

        @Override
        public Packet<?> decode(ByteBuf in) {
            byte[] body = new byte[in.readableBytes()];
            in.getBytes(in.readerIndex(), body);
            var read = codec().decode(d.direction(), wireId(d), body);
            in.skipBytes(read.length());   // 남은 바이트는 바닐라처럼 디코더가 보고 거절한다
            var p = read.packet();
            return clientbound() ? PacketDelivery.fromFurnace(p) : ServerboundBridge.fromFurnace((ServerboundPacket) p);
        }
    }

    private static PacketCodecInternals codec() { return CompatInternals.get().packetCodec(); }

    /** 서버 코덱의 번호 = 바닐라 play 번호표의 자리. */
    static int wireId(PacketDef d) {
        Integer id = (d.direction() == PacketDirection.CLIENTBOUND ? Ids.CLIENTBOUND : Ids.SERVERBOUND).get(d.wireName());
        if (id == null) throw new UnsupportedNmsCall("packet codec " + d.binaryName(), "this kind has no number in the play protocol");
        return id;
    }

    private static final class Ids {
        static final Map<String, Integer> CLIENTBOUND = new HashMap<>(), SERVERBOUND = new HashMap<>();
        static {
            net.minecraft.network.protocol.game.GameProtocols.CLIENTBOUND_TEMPLATE.details().listPackets((t, id) -> CLIENTBOUND.put(t.id().getPath(), id));
            net.minecraft.network.protocol.game.GameProtocols.SERVERBOUND_TEMPLATE.details().listPackets((t, id) -> SERVERBOUND.put(t.id().getPath(), id));
        }
    }
}
