package org.domi.furnace.compat.nms;

import io.netty.buffer.Unpooled;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.BundleDelimiterPacket;
import net.minecraft.network.protocol.Packet;
import org.domi.furnace.api.internal.PacketCodecInternals;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.ServerboundPacket;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.api.packet.schema.ProtocolIds;
import org.domi.furnace.compat.CompatInternals;

/**
 * NMS 패킷 ↔ 와이어 바이트(번호 뺀 본문). 바닐라의 번호표({@code ConnectionProtocol})와 파이프라인의 인코더·디코더가 쓴다.
 *
 * <p>길은 둘이고 종류마다 규칙 하나로 고른다.
 * <ol>
 *   <li>패킷 클래스에 {@code (FriendlyByteBuf)} 생성자가 있으면 그것과 {@link Packet#write} — 전체 껍데기에서는 Paper 몸통 그대로라 버퍼를 직접 읽고 쓴다.</li>
 *   <li>없으면 서버 코덱 다리({@link #bridge}): shim ↔ Furnace 패킷 ↔ 서버가 접속자와 주고받을 때 쓰는 코덱. 생성 shim 가운데 바닐라 몸통이
 *       그대로 돌 수 없는 종류는 생성기가 두 몸통에 이 다리를 넣고 {@link BridgedBody} 를 단다.</li>
 * </ol>
 * 어느 쪽이든 못 바꾸는 값은 까닭을 밝혀 던진다(틀린 바이트를 내지 않는다).
 */
public final class NmsPacketCodecs {

    private NmsPacketCodecs() {}

    /** 서버 코덱이 아는 연결 단계. */
    private static final String PLAY = "game";

    /** 한 종류의 본문 읽기와 쓰기. */
    interface Body {
        Packet<?> read(FriendlyByteBuf in);

        void write(FriendlyByteBuf out, Packet<?> packet);
    }

    private static final Map<PacketDef, Body> BODIES = new ConcurrentHashMap<>();

    /** 이 종류의 본문(첫 사용 때 고른다 — 번호표를 만들 때 패킷 클래스 백여 개를 초기화하지 않는다). */
    private static Body body(PacketDef d) { return BODIES.computeIfAbsent(d, NmsPacketCodecs::choose); }

    private static Body choose(PacketDef d) {
        if (d.wireName().equals("bundle_delimiter")) return DELIMITER;
        Constructor<?> own = bufferConstructor(d);
        if (own != null) return new Own(own);
        if (!d.state().equals(PLAY)) {
            return refused(d.binaryName(), "the packet class has no buffer constructor and the server codec bridge covers the play stage only");
        }
        return new Bridge(d);
    }

    /** 바닐라 {@code ConnectionProtocol#createPacket} 의 한 종류. */
    public static Packet<?> read(PacketDef d, FriendlyByteBuf in) { return body(d).read(in); }

    /** 바닐라 {@code Packet#write} 가 shim 에 없을 때의 몸통. */
    public static void write(Packet<?> packet, FriendlyByteBuf out) {
        PacketDef d = PacketSchema.current().packetByClass(packet.getClass().getName())
                .orElseThrow(() -> new UnsupportedNmsCall("Packet#write(" + packet.getClass().getName() + ")", "no packet kind is known for this class"));
        if (!d.state().equals(PLAY)) throw new UnsupportedNmsCall("Packet#write(" + d.binaryName() + ")", "the server codec bridge covers the play stage only");
        new Bridge(d).write(out, packet);
    }

    // ------------------------------------------------------------------ 패킷 클래스 자신의 몸통

    private static Constructor<?> bufferConstructor(PacketDef d) {
        try {
            Constructor<?> c = Class.forName(d.binaryName(), true, NmsPacketCodecs.class.getClassLoader()).getDeclaredConstructor(FriendlyByteBuf.class);
            c.setAccessible(true);
            return c;
        } catch (NoSuchMethodException e) {
            return null;
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(d.binaryName(), e);
        }
    }

    private record Own(Constructor<?> reader) implements Body {
        @Override
        public Packet<?> read(FriendlyByteBuf in) {
            try {
                return (Packet<?>) reader.newInstance(in);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException r) throw r;
                if (e.getCause() instanceof Error r) throw r;
                throw new IllegalStateException(e.getCause());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public void write(FriendlyByteBuf out, Packet<?> packet) { packet.write(out); }
    }

    /** 패킷 클래스가 스스로 읽고 쓰는 길. 없거나 서버 코덱 다리({@link #bridge})면 null. */
    static Body ownBody(PacketDef d) {
        Constructor<?> c = bufferConstructor(d);
        return c == null || c.getDeclaringClass().isAnnotationPresent(BridgedBody.class) ? null : new Own(c);
    }

    /** 이 종류의 본문을 읽고 쓸 길이 있는가({@link #choose} 가 까닭을 밝혀 거절하는 종류가 아닌가). 전체 껍데기가 없으면 play 밖 단계의 종류는 없다. */
    static boolean readable(PacketDef d) { return d.state().equals(PLAY) || bufferConstructor(d) != null; }

    private static Body refused(String what, String why) {
        return new Body() {
            @Override public Packet<?> read(FriendlyByteBuf in) { throw new UnsupportedNmsCall("packet codec " + what, why); }

            @Override public void write(FriendlyByteBuf out, Packet<?> packet) { throw new UnsupportedNmsCall("packet codec " + what, why); }
        };
    }

    /** 묶음 구분자: 본문이 없다. 바닐라는 읽을 때 늘 번호표의 그 객체를 돌려준다. */
    private static final Body DELIMITER = new Body() {
        private final Packet<?> instance = new BundleDelimiterPacket<>();

        @Override public Packet<?> read(FriendlyByteBuf in) { return instance; }

        @Override public void write(FriendlyByteBuf out, Packet<?> packet) {}
    };

    /** 바닐라 번호표가 읽어 주는 묶음 구분자(묶음 정보와 같은 객체여야 한다). */
    public static BundleDelimiterPacket<?> delimiter() { return (BundleDelimiterPacket<?>) DELIMITER.read(null); }

    // ------------------------------------------------------------------ 서버 코덱 다리

    /** 생성 shim 의 버퍼 생성자·{@code write}: 서버 코덱 다리("상태/방향/와이어 이름"). */
    static Body bridge(String schemaKey) {
        String[] k = schemaKey.split("/");
        return new Bridge(PacketSchema.current().packet(k[0], PacketDirection.valueOf(k[1].toUpperCase(Locale.ROOT)), k[2])
                .orElseThrow(() -> new IllegalArgumentException("unknown packet kind: " + schemaKey)));
    }

    private record Bridge(PacketDef d) implements Body {
        private boolean clientbound() { return d.direction() == PacketDirection.CLIENTBOUND; }

        @Override
        public void write(FriendlyByteBuf out, Packet<?> v) {
            out.writeBytes(codec().encode(clientbound() ? PacketDelivery.convert(v) : ServerboundBridge.toFurnace(v)).body());
        }

        @Override
        public Packet<?> read(FriendlyByteBuf in) {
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
        Integer id = Ids.PLAY_IDS.get(d);
        if (id == null) throw new UnsupportedNmsCall("packet codec " + d.binaryName(), "this kind has no number in the play protocol");
        return id;
    }

    private static final class Ids {
        static final Map<PacketDef, Integer> PLAY_IDS = new HashMap<>();
        static {
            for (PacketDirection dir : PacketDirection.values()) {
                for (ProtocolIds.Entry e : ProtocolIds.current().entries(PLAY, dir)) {
                    PLAY_IDS.put(PacketSchema.current().packet(e.holder(), dir, e.wireName()).orElseThrow(), e.id());
                }
            }
        }
    }

    /** 이 모듈 전용: 본문만 담은 바이트 배열로. */
    static byte[] bytes(Body body, Packet<?> packet) {
        FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
        body.write(out, packet);
        return io.netty.buffer.ByteBufUtil.getBytes(out);
    }
}
