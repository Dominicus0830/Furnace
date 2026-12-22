package org.domi.furnace.compat.nms;

import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;

/**
 * 플러그인이 NMS 처리 메서드({@code player.connection.handle…(packet)})를 직접 부른 것: 그 플레이어의 클라이언트가 보낸 것처럼 서버에 넣는다.
 * Paper 처럼 패킷 리스너·netty 처리기는 거치지 않고 서버의 검사와 처리만 받는다. 접속이 끝난 플레이어면 아무 일도 없다.
 * <b>Paper 와 다른 점</b>: Paper 는 주 스레드에서 부르면 돌아오기 전에 처리하지만, 여기서는 그 접속의 네트워크 스레드 차례에 처리한다.
 * 서버가 모르는 종류는 {@link ServerboundBridge} 가 까닭과 함께 던진다.
 */
public final class NmsInbound {
    private NmsInbound() {}

    public static void receive(ServerCommonPacketListenerImpl listener, Packet<?> packet) {
        java.util.Objects.requireNonNull(packet, "packet");
        org.domi.furnace.api.Furnace.server().packets().receiveSilently(listener.furnacePlayer(), ServerboundBridge.toFurnace(packet));
    }
}
