package net.minecraft.server.network;

import io.netty.channel.ChannelFuture;
import java.util.Collections;
import java.util.List;
import java.util.ArrayList;

/**
 * 서버 접속 수신 shim(Mojang 이름, N3 2단계): 서버 소켓 채널 목록({@link #channels}).
 * ProtocolLib 같은 패킷 라이브러리는 이 목록을 자기 목록으로 갈아 끼워 새 접속마다 파이프라인 초기화에 끼어든다.
 * <p>
 * 목록에는 진짜 소켓 채널 대신 바닐라와 같은 모양의 가상 채널이 하나 있다({@link org.domi.furnace.compat.nms.ServerChannels}). 플러그인이 거기에 처리기를 달거나
 * 접속 초기화를 바꿔 끼우면 그 뒤 새 접속의 패킷 바이트가 바닐라와 같은 이름의 가상 파이프라인을 지난다.
 * 목록 필드 이름·모양(제네릭 {@code List<ChannelFuture>}, 바꿔 끼울 수 있는 일반 필드)은 바닐라와 같다.
 */
class ServerConnectionListener {

    /** 바닐라: 서버 소켓 채널의 bind 결과들. 라이브러리가 {@code ListeningList} 로 갈아 끼운다. */
    private List<ChannelFuture> channels = Collections.synchronizedList(new ArrayList<>());

    /** 바닐라: 지금 열린 연결들(형식 인자는 NMS {@code Connection} — 이 단계에서는 비어 있다). */
    private final List<net.minecraft.network.Connection> connections = Collections.synchronizedList(new ArrayList<>());

    /** 호환 모듈 전용. */
    public ServerConnectionListener() {
        channels.add(org.domi.furnace.compat.nms.ServerChannels.listening());
        org.domi.furnace.compat.nms.ServerChannels.install();
    }

    /** 바닐라: 지금 열린 연결들. 지금은 설정 단계로 되돌려 잡아 둔 접속만 담는다({@code /debugconfig unconfig} 가 여기서 찾는다). */
    public List<net.minecraft.network.Connection> getConnections() {
        connections.removeIf(c -> c.getPacketListener() instanceof ServerConfigurationPacketListenerImpl held && !held.compatHeld());
        return connections;
    }
}
