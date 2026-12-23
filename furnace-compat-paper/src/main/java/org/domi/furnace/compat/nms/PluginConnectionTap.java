// 플러그인이 placeNewPlayer 에 넘긴 Connection 이 send 를 재정의했으면, 서버가 보내는 패킷을 그 객체에 보여 준다(Paper 는 그 객체로 보낸다).
package org.domi.furnace.compat.nms;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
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
    /** 한 칸짜리 {@code send(Packet)} 를 재정의했는가. 아니면 바닐라 순서(2칸 → 3칸)로 부른다. */
    private final boolean single;
    private boolean failed;

    private PluginConnectionTap(Connection connection, boolean single) {
        this.connection = connection;
        this.single = single;
    }

    /** 그 객체가 {@code send} 를 재정의했으면 걸개, 아니면 null(패킷을 만들지 않는다). */
    public static PluginConnectionTap of(Connection connection) {
        if (connection == null) return null;
        boolean single = false, other = false;
        for (Class<?> k = connection.getClass(); k != Connection.class; k = k.getSuperclass()) {
            single |= declaresSend(k, Packet.class);
            other |= declaresSend(k, Packet.class, PacketSendListener.class) || declaresSend(k, Packet.class, PacketSendListener.class, boolean.class);
        }
        return single || other ? new PluginConnectionTap(connection, single) : null;
    }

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
            if (PacketDelivery.quickRefusal(value) == null) {
                Packet<?> packet = PacketDelivery.fromFurnace(value);
                if (single) connection.send(packet);
                else connection.send(packet, (PacketSendListener) null);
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
