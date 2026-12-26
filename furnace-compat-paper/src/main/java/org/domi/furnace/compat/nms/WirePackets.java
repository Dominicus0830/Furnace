package org.domi.furnace.compat.nms;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.domi.furnace.api.internal.WireInternals.Stage;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.api.packet.schema.ProtocolIds;

/**
 * 접속 단계마다의 패킷 표와 바이트 ↔ NMS 패킷({@link WireLink} 가 지나는 본문 [VarInt id][본문]). 게임에 들어가기 전 단계의 패킷은 서버가 값으로 주고받지
 * 않으므로 여기서 바닐라 코덱으로 읽어 플러그인 처리기에 보이고 다시 쓴다.
 */
public final class WirePackets {

    private WirePackets() {}

    /** 단계 하나, 방향 하나. 번호마다 패킷 클래스 이름과 읽고 쓸 수 있는지. */
    private static final class Table {
        final List<String> classes = new ArrayList<>();
        final List<Boolean> readable = new ArrayList<>();

        Table(String protocol, PacketDirection direction) {
            for (ProtocolIds.Entry e : ProtocolIds.current().entries(protocol, direction)) {
                PacketDef d = PacketSchema.current().packet(e.holder(), direction, e.wireName()).orElse(null);
                classes.add(d == null ? "" : d.binaryName());
                readable.add(d != null && NmsPacketCodecs.readable(d));
            }
        }
    }

    /** play 표는 접속마다 쓰므로 다른 단계의 패킷 클래스를 함께 올리지 않는다. */
    private static final class Play {
        static final Table IN = new Table("game", PacketDirection.SERVERBOUND), OUT = new Table("game", PacketDirection.CLIENTBOUND);
    }

    private static final class Before {
        static final Table HANDSHAKE = new Table("handshake", PacketDirection.SERVERBOUND),
                STATUS_IN = new Table("status", PacketDirection.SERVERBOUND), STATUS_OUT = new Table("status", PacketDirection.CLIENTBOUND),
                LOGIN_IN = new Table("login", PacketDirection.SERVERBOUND), LOGIN_OUT = new Table("login", PacketDirection.CLIENTBOUND);
    }

    private static Table table(Stage stage, PacketFlow flow) {
        boolean in = flow == PacketFlow.SERVERBOUND;
        return switch (stage) {
            case HANDSHAKE -> in ? Before.HANDSHAKE : Before.LOGIN_OUT;   // 핸드셰이크에는 서버가 보내는 패킷이 없다
            case STATUS -> in ? Before.STATUS_IN : Before.STATUS_OUT;
            case LOGIN -> in ? Before.LOGIN_IN : Before.LOGIN_OUT;
            case PLAY -> in ? Play.IN : Play.OUT;
        };
    }

    /** 이 단계의 바닐라 이름. 핸드셰이크에는 서버가 보내는 패킷이 없어 로그인 것으로 답한다({@link #table} 과 같다). */
    public static ConnectionProtocol protocol(Stage stage, PacketFlow flow) {
        return switch (stage) {
            case HANDSHAKE -> flow == PacketFlow.SERVERBOUND ? ConnectionProtocol.HANDSHAKING : ConnectionProtocol.LOGIN;
            case STATUS -> ConnectionProtocol.STATUS;
            case LOGIN -> ConnectionProtocol.LOGIN;
            case PLAY -> ConnectionProtocol.PLAY;
        };
    }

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
        return read(protocol(stage, flow), flow, body.duplicate());
    }

    /** 바닐라 디코더의 몸통: 번호와 본문을 읽고, 모르는 번호나 남는 바이트는 바닐라와 같은 글로 던진다. */
    public static Packet<?> read(ConnectionProtocol protocol, PacketFlow flow, ByteBuf body) throws java.io.IOException {
        FriendlyByteBuf in = new FriendlyByteBuf(body);
        int id = in.readVarInt();
        Packet<?> p = protocol.createPacket(flow, id, in);
        if (p == null) throw new java.io.IOException("Bad packet id " + id);
        if (in.readableBytes() > 0) {
            throw new java.io.IOException("Packet " + protocol.getId() + "/" + id + " (" + p.getClass().getSimpleName() + ") was larger than I expected, found "
                    + in.readableBytes() + " bytes extra whilst reading packet " + id);
        }
        return p;
    }

    /** 패킷을 본문(번호부터)으로. 이 단계의 패킷이 아니면 던진다. */
    public static ByteBuf write(Stage stage, PacketFlow flow, Packet<?> packet) {
        ConnectionProtocol protocol = protocol(stage, flow);
        int id = protocol.getPacketId(flow, packet);
        if (id == ConnectionProtocol.NOT_REGISTERED) throw new IllegalArgumentException("Can't serialize unregistered packet: " + packet.getClass().getName());
        FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
        out.writeVarInt(id);
        packet.write(out);
        return out;
    }
}
