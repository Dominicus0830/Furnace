// 접속 하나의 패킷 걸개(서버 쪽 형식) — 호환 계층이 플러그인의 netty 처리기에게 그 플레이어의 패킷을 보여 줄 때 쓴다.
// 종류별 구독(PacketServiceImpl 의 표)과 따로 접속마다 하나 걸린다. 규약은 api.internal.ConnectionInternals.Tap 과 같고 ConnectionInternalsImpl 이 잇는다.
package org.domi.furnace.server.plugin.packet;

import java.util.List;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.ServerboundPacket;

public interface ConnectionTap {

    boolean wantsOutbound(PacketType<?> type);

    boolean wantsInbound(PacketType<?> type);

    /** 같은 객체 = 손대지 않음, null = 버림, 다른 객체 = 대신 보낼 것. body 는 이미 써 둔 본문(id 빼고) — 없으면 null. */
    ClientboundPacket outbound(ClientboundPacket packet, byte[] body);

    /** 보낼 순서대로 받은 {@link Item} 이나 새 {@link ClientboundPacket}. 비었거나 null 이면 번들을 버린다. */
    List<?> outboundBundle(List<Item> items);

    /** 같은 객체 = 손대지 않음, null = 버림, 다른 객체 = 대신 처리할 것. */
    ServerboundPacket inbound(ServerboundPacket packet);

    /** 번들 안의 패킷 하나. value 는 풀 수 없거나 보지 않는 종류면 null. */
    record Item(org.domi.furnace.server.net.protocol.Packet packet, ClientboundPacket value) {}
}
