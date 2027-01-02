package org.domi.furnace.compat.nms;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.SimpleUnboundProtocol;
import net.minecraft.network.protocol.UnboundProtocol;
import org.domi.furnace.api.internal.WireInternals.Stage;

/**
 * 접속 단계마다의 패킷 표와 바이트 ↔ NMS 패킷({@link WireLink} 가 지나는 본문 [VarInt id][본문]). 게임에 들어가기 전 단계의 패킷은 서버가 값으로 주고받지
 * 않으므로 여기서 바닐라 코덱으로 읽어 플러그인 처리기에 보이고 다시 쓴다.
 */
public final class WirePackets {

    private WirePackets() {}

    /** 단계 하나, 방향 하나. 번호마다 패킷 클래스 이름과 읽고 쓸 수 있는지. */
    private static final class Table {
        final ProtocolInfo<PacketListener> info;
        final List<String> classes = new ArrayList<>();
        final List<Boolean> readable = new ArrayList<>();

        private Table(ProtocolInfo<?> info, ProtocolInfo.DetailsProvider template) {
            @SuppressWarnings("unchecked")
            var i = (ProtocolInfo<PacketListener>) info;
            this.info = i;
            template.details().listPackets((type, id) -> {
                var d = NmsPacketCodecs.def(type);
                classes.add(d == null ? "" : d.binaryName());
                readable.add(d != null && NmsPacketCodecs.readable(d));
            });
        }

        /** 게임에 들어가기 전 단계. */
        static Table before(SimpleUnboundProtocol<?, ?> t) { return new Table(bound(t, b -> b instanceof FriendlyByteBuf f ? f : new FriendlyByteBuf(b)), t); }

        static Table play(SimpleUnboundProtocol<?, ?> t) { return new Table(bound(t, WirePackets::registries), t); }

        /** 받는 play 표: 창조 모드 칸 쓰기의 아이템을 읽을지는 접속마다 다르지만, 여기서는 읽어 보이기만 하므로 늘 읽는다(막는 것은 서버의 일이다). */
        @SuppressWarnings("unchecked")
        static Table playIn(UnboundProtocol<?, ?, net.minecraft.network.protocol.game.GameProtocols.Context> t) {
            return new Table(((UnboundProtocol<PacketListener, ByteBuf, net.minecraft.network.protocol.game.GameProtocols.Context>) t).bind(WirePackets::registries, () -> true), t);
        }

        @SuppressWarnings("unchecked")
        private static ProtocolInfo<?> bound(SimpleUnboundProtocol<?, ?> t, java.util.function.Function<ByteBuf, ByteBuf> buffer) {
            return ((SimpleUnboundProtocol<PacketListener, ByteBuf>) t).bind(buffer);
        }
    }

    /** 바닐라처럼 play 단계의 버퍼는 레지스트리를 안다. 서버가 바뀔 수 있어 쓸 때 묻는다. */
    private static RegistryFriendlyByteBuf registries(ByteBuf b) {
        return b instanceof RegistryFriendlyByteBuf r ? r : new RegistryFriendlyByteBuf(b, net.minecraft.server.MinecraftServer.getServer().registryAccess());
    }

    /** play 표는 접속마다 쓰므로 다른 단계의 패킷 클래스를 함께 올리지 않는다. */
    private static final class Play {
        static final Table IN = Table.playIn(net.minecraft.network.protocol.game.GameProtocols.SERVERBOUND_TEMPLATE),
                OUT = Table.play(net.minecraft.network.protocol.game.GameProtocols.CLIENTBOUND_TEMPLATE);
    }

    private static final class Before {
        static final Table HANDSHAKE = Table.before(net.minecraft.network.protocol.handshake.HandshakeProtocols.SERVERBOUND_TEMPLATE),
                STATUS_IN = Table.before(net.minecraft.network.protocol.status.StatusProtocols.SERVERBOUND_TEMPLATE),
                STATUS_OUT = Table.before(net.minecraft.network.protocol.status.StatusProtocols.CLIENTBOUND_TEMPLATE),
                LOGIN_IN = Table.before(net.minecraft.network.protocol.login.LoginProtocols.SERVERBOUND_TEMPLATE),
                LOGIN_OUT = Table.before(net.minecraft.network.protocol.login.LoginProtocols.CLIENTBOUND_TEMPLATE),
                CONFIGURATION_IN = Table.before(net.minecraft.network.protocol.configuration.ConfigurationProtocols.SERVERBOUND_TEMPLATE),
                CONFIGURATION_OUT = Table.before(net.minecraft.network.protocol.configuration.ConfigurationProtocols.CLIENTBOUND_TEMPLATE);
    }

    private static Table table(Stage stage, PacketFlow flow) {
        boolean in = flow == PacketFlow.SERVERBOUND;
        return switch (stage) {
            case HANDSHAKE -> in ? Before.HANDSHAKE : Before.LOGIN_OUT;   // 핸드셰이크에는 서버가 보내는 패킷이 없다
            case STATUS -> in ? Before.STATUS_IN : Before.STATUS_OUT;
            case LOGIN -> in ? Before.LOGIN_IN : Before.LOGIN_OUT;
            case CONFIGURATION -> in ? Before.CONFIGURATION_IN : Before.CONFIGURATION_OUT;
            case PLAY -> in ? Play.IN : Play.OUT;
        };
    }

    /** 파이프라인의 {@code "decoder"}·{@code "encoder"} 가 알리는 단계. */
    public static ProtocolInfo<PacketListener> info(Stage stage, PacketFlow flow) { return table(stage, flow).info; }

    // ------------------------------------------------------------------ 보여 줄 종류

    /** 패킷 라이브러리는 리스너가 없어도 이 둘로 접속자의 프로토콜 번호와 이름을 익힌다(그래야 다른 패킷 이벤트에 플레이어가 담긴다). */
    private static final Set<String> ALWAYS = Set.of("net.minecraft.network.protocol.handshake.ClientIntentionPacket",
            "net.minecraft.network.protocol.login.ServerboundHelloPacket");

    private static volatile Set<String> listened = ALWAYS;

    /** 패킷 라이브러리의 리스너가 듣는 패킷 클래스. 그 밖의 종류는 게임에 들어가기 전에도 값으로 풀지 않는다. */
    public static void listen(Collection<Class<?>> classes) {
        Set<String> out = new java.util.HashSet<>(ALWAYS);
        for (Class<?> c : classes) out.add(c.getName());
        listened = Set.copyOf(out);
    }

    /**
     * 이 패킷을 값으로 풀어 처리기에 보일 것인가.
     *
     * @param all 어떤 종류를 볼지 알 수 없는 처리기(netty 처리기를 직접 단 플러그인)가 있는가
     */
    public static boolean shows(Stage stage, PacketFlow flow, ByteBuf body, boolean all) {
        Table t = table(stage, flow);
        int id = id(body);
        if (id < 0 || id >= t.classes.size()) return false;   // 모르는 번호는 서버가 처리한다(끊는다)
        String name = t.classes.get(id);
        if (!all && !listened.contains(name)) return false;
        if (t.readable.get(id)) return true;
        boolean out = flow == PacketFlow.CLIENTBOUND;
        NmsCaller.warnOnceAs(name.substring(name.lastIndexOf('.') + 1), "wire-show", out ? "compat.pl-out-show-failed" : "compat.pl-in-show-failed",
                "the packet class has no codec");
        return false;
    }

    private static int id(ByteBuf body) {
        int v = 0;
        for (int i = 0; i < 5 && i < body.readableBytes(); i++) {
            byte b = body.getByte(body.readerIndex() + i);
            v |= (b & 0x7F) << (7 * i);
            if (b >= 0) return v;
        }
        return -1;
    }

    // ------------------------------------------------------------------ 바이트 ↔ 값

    /** 본문(번호부터)을 패킷으로. 읽는 자리는 움직이지 않는다. 남는 바이트가 있으면 바닐라 디코더처럼 던진다. */
    public static Packet<?> read(Stage stage, PacketFlow flow, ByteBuf body) throws java.io.IOException {
        ByteBuf in = body.duplicate();
        Packet<?> p = codec(stage, flow).decode(in);
        if (in.isReadable()) {
            throw new java.io.IOException("Packet " + stage.name().toLowerCase(java.util.Locale.ROOT) + " (" + p.getClass().getSimpleName()
                    + ") was larger than I expected, found " + in.readableBytes() + " bytes extra whilst reading packet");
        }
        return p;
    }

    /** 패킷을 본문(번호부터)으로. 이 단계의 패킷이 아니면 던진다. */
    public static ByteBuf write(Stage stage, PacketFlow flow, Packet<?> packet) {
        ByteBuf out = Unpooled.buffer();
        codec(stage, flow).encode(out, packet);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static StreamCodec<ByteBuf, Packet<?>> codec(Stage stage, PacketFlow flow) {
        return (StreamCodec<ByteBuf, Packet<?>>) (StreamCodec<?, ?>) info(stage, flow).codec();
    }
}
