// 플러그인이 placeNewPlayer 에 넘긴 Connection 이 send 를 재정의했으면, 서버가 보내는 패킷을 그 객체에 보여 준다(Paper 는 그 객체로 보낸다).
package org.domi.furnace.compat.nms;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.domi.furnace.api.internal.ConnectionInternals;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.ServerboundPacket;
import org.slf4j.LoggerFactory;

/**
 * 받을 클라이언트가 없는 접속의 걸개: 패킷을 NMS 패킷으로 바꿔 플러그인의 {@code Connection#send} 에 넘기고 버린다. Paper 와 다른 점: 부른 스레드가 아니라 그 접속의
 * 이벤트 루프에서 부른다. NMS 패킷으로 못 바꾸는 종류는 보이지 않는다.
 */
public final class PluginConnectionTap implements ConnectionInternals.Tap {

    private final Connection connection;
    /** 접속시킨 객체 — 플러그인이 {@code connection} 처리기를 갈아 끼웠으면 Paper 처럼 그 처리기로 보낸다. */
    private final net.minecraft.server.level.ServerPlayer player;
    private boolean failed;

    private PluginConnectionTap(Connection connection, net.minecraft.server.level.ServerPlayer player) {
        this.connection = connection;
        this.player = player;
    }

    /** 접속시킨 플레이어의 걸개. 연결도 처리기도 {@code send} 를 재정의하지 않았으면 패킷을 만들지 않고 버린다. */
    public static PluginConnectionTap of(Connection connection, net.minecraft.server.level.ServerPlayer player) {
        return connection == null ? null : new PluginConnectionTap(connection, player);
    }

    private static final ClassValue<Integer> SENDS = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> type) {
            int found = 0;
            for (Class<?> k = type; k != null && k != Connection.class && k != net.minecraft.server.network.ServerGamePacketListenerImpl.class; k = k.getSuperclass()) {
                if (declaresSend(k, Packet.class)) found |= 1;
                if (declaresSend(k, Packet.class, io.netty.channel.ChannelFutureListener.class) || declaresSend(k, Packet.class, io.netty.channel.ChannelFutureListener.class, boolean.class)) found |= 2;
            }
            return found;
        }
    };

    private static boolean declaresSend(Class<?> k, Class<?>... params) {
        try {
            k.getDeclaredMethod("send", params);
            return true;
        } catch (NoSuchMethodException none) {
            return false;
        }
    }

    @Override
    public boolean wantsOutbound(PacketType<?> type) { return PacketDelivery.reversible(type); }

    @Override
    public boolean wantsInbound(PacketType<?> type) { return false; }

    @Override
    public ClientboundPacket outbound(ClientboundPacket value) {
        try {
            var listener = player.connection;
            boolean replaced = listener != null && SENDS.get(listener.getClass()) != 0;
            int sends = replaced ? 0 : SENDS.get(connection.getClass());
            if ((replaced || sends != 0) && PacketDelivery.quickRefusal(value) == null) {
                Packet<?> packet = PacketDelivery.fromFurnace(value);
                if (replaced) listener.send(packet);
                else if ((sends & 1) != 0) connection.send(packet);   // 한 칸짜리를 재정의하지 않았으면 바닐라 순서(2칸 → 3칸)
                else connection.send(packet, (io.netty.channel.ChannelFutureListener) null);
            }
        } catch (RuntimeException | LinkageError e) {   // 플러그인 코드 또는 바꾸지 못하는 값
            if (!failed) {
                failed = true;
                LoggerFactory.getLogger("furnace.compat").warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.plugin-connection-send-failed", value.type()), e);
            }
        }
        return null;   // 받을 클라이언트가 없다
    }

    @Override
    public java.util.List<?> outboundBundle(java.util.List<ConnectionInternals.BundleItem> items) {
        for (var item : items) if (item.packet() != null) outbound(item.packet());
        return java.util.List.of();
    }

    @Override
    public ServerboundPacket inbound(ServerboundPacket value) { return value; }
}
