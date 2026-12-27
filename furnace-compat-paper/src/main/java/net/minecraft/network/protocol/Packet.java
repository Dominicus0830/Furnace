package net.minecraft.network.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketListener;

/**
 * 패킷 shim(Mojang 이름, H7c). 이 모듈의 clientbound 패킷 shim 은 Furnace 패킷으로 바뀌어 나간다
 * (손으로 쓴 것은 {@link org.domi.furnace.compat.nms.NmsPacket}, 스키마로 생성한 것은 {@link org.domi.furnace.compat.nms.SchemaPacketBridge}).
 * 플러그인이 이 인터페이스를 직접 구현한 패킷은 보낼 수 없다(UnsupportedNmsCall).
 */
public interface Packet<T extends PacketListener> {

    /** 바닐라: 번호를 뺀 본문을 쓴다. 전체 껍데기에서는 패킷 클래스마다 Paper 몸통이 이것을 덮는다. */
    default void write(FriendlyByteBuf buf) { org.domi.furnace.compat.nms.NmsPacketCodecs.write(this, buf); }

    /**
     * 바닐라: 처리기의 이 패킷용 메서드를 부른다. 서버 쪽 처리기면 {@code connection.handle…(packet)} 과 같이 그 플레이어가 보낸 것처럼 서버에 넣는다.
     * 클라이언트 쪽 처리기는 이 서버에 없다.
     */
    default void handle(T listener) {
        if (listener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl server) {
            org.domi.furnace.compat.nms.NmsInbound.receive(server, this);
            return;
        }
        throw new UnsupportedOperationException("Packet#handle needs a server-side packet listener: " + listener);
    }

    /** 바닐라: 처리 중 예외가 나도 연결을 끊지 않아도 되는가. */
    default boolean isSkippable() { return false; }
}
