package org.domi.furnace.server.net;

import io.netty.channel.Channel;
import org.domi.furnace.server.entity.Player;

/**
 * 접속 통로에 플러그인이 끼어들 때만 거는 걸개 — 서버 쪽 모양. 접속 코드는 이 형식만 알고, 호환 다리({@code InternalsImpl})가
 * {@code api.internal.ChannelHook} 을 감싸 단다(docs/ops/adapter-boundary.md ③).
 */
public interface ChannelHooks {

    /** 새 접속의 통로가 만들어졌다(그 접속의 네트워크 스레드, 핸드셰이크 바이트를 읽기 전). */
    void opened(Channel channel);

    /** 압축 처리기를 막 달았다(네트워크 스레드). */
    void compressed(Channel channel);

    /** 플레이어가 생겨 들어가려 한다(첫 play 패킷 전, 들어가는 일을 하는 스레드). */
    void entering(Channel channel, Player player);
}
