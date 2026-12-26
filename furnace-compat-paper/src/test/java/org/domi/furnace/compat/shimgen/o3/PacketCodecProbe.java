package org.domi.furnace.compat.shimgen.o3;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import java.util.Map;
import java.util.TreeMap;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.PacketDelivery;
import org.domi.furnace.compat.nms.ServerboundBridge;
import org.domi.furnace.test.FurnaceTestServer;

/** {@link PacketCodecShellTest} 의 shim 쪽: 플러그인이 쓰는 바로 그 코덱({@code GameProtocols…bind(…).codec()})으로 읽고 다시 쓴다. 전체 껍데기 로더에서 돈다. */
public final class PacketCodecProbe {

    private PacketCodecProbe() {}

    private static FurnaceTestServer server;

    public static void init() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(1);
    }

    private static PacketFlow flow(boolean cb) { return cb ? PacketFlow.CLIENTBOUND : PacketFlow.SERVERBOUND; }

    /** 조각(번호 + 본문)을 바닐라 1.20.1 처럼 {@code ConnectionProtocol#createPacket} 으로 읽는다. 남은 바이트는 {@code in} 에 있다. */
    private static Packet<?> read(boolean cb, ByteBuf in) {
        FriendlyByteBuf buf = new FriendlyByteBuf(in);
        int id = buf.readVarInt();
        return ConnectionProtocol.PLAY.createPacket(flow(cb), id, buf);
    }

    public static void close() {
        if (server != null) server.close();
        server = null;
    }

    /** 읽어서 다시 쓴 바이트. 실패하면 가장 안쪽 까닭 글. */
    public static Object rewrite(boolean cb, byte[] frame) {
        try {
            ByteBuf in = Unpooled.wrappedBuffer(frame);
            Packet<?> packet = read(cb, in);
            if (in.isReadable()) return "left " + in.readableBytes() + " bytes unread";
            FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
            out.writeVarInt(ConnectionProtocol.PLAY.getPacketId(flow(cb), packet));
            packet.write(out);
            return ByteBufUtil.getBytes(out);
        } catch (Throwable t) {
            Throwable root = t;
            while (root.getCause() != null) root = root.getCause();
            StackTraceElement at = root.getStackTrace().length == 0 ? null : root.getStackTrace()[0];
            return root.getClass().getSimpleName() + ": " + root.getMessage() + " @" + at;
        }
    }

    /**
     * 서버가 주고받는 패킷을 리스너에게 보여 주고 되돌리는 길: 조각 → 서버 패킷 → NMS 패킷 → 서버 패킷 → 조각. 다시 쓴 바이트(실패하면 까닭 글)이고,
     * 손대지 않았을 때 "안 바뀜"으로 알아보는지도 본다. 서버가 스스로는 만들지 않는 값(범위를 벗어난 무작위 조각)이면 null.
     */
    public static Object shown(boolean cb, byte[] frame) {
        var codec = org.domi.furnace.api.internal.Internals.get().packetCodec();
        var dir = cb ? org.domi.furnace.api.packet.PacketDirection.CLIENTBOUND : org.domi.furnace.api.packet.PacketDirection.SERVERBOUND;
        org.domi.furnace.api.packet.Packet value;
        try {
            ByteBuf in = Unpooled.wrappedBuffer(frame);
            int id = new FriendlyByteBuf(in).readVarInt();
            value = codec.decode(dir, id, ByteBufUtil.getBytes(in)).packet();
            codec.encode(value);
        } catch (IllegalArgumentException refused) {
            return null;
        }
        try {
            org.domi.furnace.api.packet.Packet back;
            if (cb) {
                back = PacketDelivery.convert(PacketDelivery.fromFurnace(value));
                if (!back.equals(PacketDelivery.convert(PacketDelivery.fromFurnace(value)))) return "two conversions of the same packet differ";
            } else {
                var v = (org.domi.furnace.api.packet.ServerboundPacket) value;
                var b = ServerboundBridge.toFurnace(ServerboundBridge.fromFurnace(v));
                if (!ServerboundBridge.same(b, ServerboundBridge.toFurnace(ServerboundBridge.fromFurnace(v)))) return "two conversions of the same packet differ";
                back = b;
            }
            var e = codec.encode(back);
            ByteBuf out = Unpooled.buffer();
            new FriendlyByteBuf(out).writeVarInt(e.id());
            return ByteBufUtil.getBytes(out.writeBytes(e.body()));
        } catch (Throwable t) {
            return t.getClass().getSimpleName() + ": " + t.getMessage();
        }
    }

    /** 리스너에게 보여 줄 수 없는 play 종류("방향/이름" → 까닭). */
    public static Map<String, String> notShown() {
        Map<String, String> out = new TreeMap<>();
        for (var d : PacketSchema.current().packets()) {
            if (!java.util.Set.of("game", "common", "cookie", "ping").contains(d.state())) continue;
            var t = org.domi.furnace.api.packet.PacketTypes.byName(d.direction(), "minecraft:" + d.wireName());
            if (t == null) continue;
            boolean cb = d.direction() == org.domi.furnace.api.packet.PacketDirection.CLIENTBOUND;
            String why = cb ? PacketDelivery.irreversibleReason(t) : ServerboundBridge.refusal(t);
            if (why != null) out.put((cb ? "clientbound/" : "serverbound/") + d.wireName(), why);
        }
        return out;
    }

    /** 이 조각을 읽고 남기는 바이트 수(못 읽으면 -1). 본문 뒤에 군더더기가 붙은 패킷을 가려낼 수 있나 본다. */
    public static int left(boolean cb, byte[] frame) {
        try {
            ByteBuf in = Unpooled.wrappedBuffer(frame);
            read(cb, in);
            return in.readableBytes();
        } catch (Throwable t) {
            return -1;
        }
    }
}
