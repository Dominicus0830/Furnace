// 연결 하나에 붙는 플러그인 패킷 가로채기 지점(play 단계에서만 붙는다). 두 메서드 모두 그 연결의 이벤트 루프에서만 불린다.
// 구독자가 없는 종류는 곧바로 그대로 돌려준다(배열 한 칸 확인).
package org.domi.furnace.server.net;

import io.netty.buffer.ByteBuf;
import io.netty.util.AttributeKey;
import org.domi.furnace.server.net.protocol.Packet;

public interface PacketTap {

    AttributeKey<PacketTap> KEY = AttributeKey.valueOf("furnace:packet_tap");

    /** 서버→클라이언트. null 이면 버린다, 아니면 보낼 패킷(그대로거나 바뀐 것). */
    Packet outbound(Packet packet);

    /** {@link #outbound} 가 이 패킷에 무언가 할 수 있는가. 거짓이면 부르지 않아도 된다(그대로 돌려줄 것이다). */
    default boolean watches(Packet packet) { return true; }

    /** 접속 걸개(플러그인의 netty 처리기)가 걸려 있어 번들을 통째로 보여 줘야 하는가. 거짓이면 번들 안의 패킷을 하나씩 {@link #outbound} 에 넘긴다. */
    default boolean tapsBundles() { return false; }

    /** 번들 하나(구분자 없이, {@link #tapsBundles} 가 참일 때만). 보낼 패킷 목록을 돌려준다 — 비었으면 번들을 버린다. 빠진 패킷은 여기서 놓는다. */
    default java.util.List<Packet> outboundBundle(java.util.List<Packet> packets) { return packets; }

    /**
     * 클라이언트→서버. body 는 id 뒤의 본문(읽기 위치를 옮기지 않는다). null 이면 버린다, body 그대로면 원래대로 처리,
     * 다른 ByteBuf 면 [VarInt id][본문] 새 프레임 — 부른 쪽이 처리 뒤 release 한다.
     */
    ByteBuf inbound(int packetId, ByteBuf body, boolean pluginPacket);
}
