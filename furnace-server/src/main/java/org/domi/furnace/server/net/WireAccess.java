package org.domi.furnace.server.net;

import io.netty.channel.Channel;
import io.netty.util.Attribute;
import io.netty.util.AttributeKey;
import org.domi.furnace.server.net.protocol.ConnectionState;

/**
 * 통로에 플러그인이 끼어든 접속의 단계와 속도 제한 — 서버 쪽 모양. 호환 다리({@code InternalsImpl})가 {@code api.internal.WireInternals} 로 감싼다
 * (docs/ops/adapter-boundary.md ③).
 */
public final class WireAccess {

    /** 이 접속의 지금 처리기(게임 중 설정 단계로 돌아가면 새 처리기로 바뀐다). */
    static final AttributeKey<ConnectionHandler> HANDLER = AttributeKey.valueOf("furnace:connection_handler");

    private final Attribute<ConnectionHandler> handler;

    public WireAccess(Channel channel) { this.handler = channel.attr(HANDLER); }

    public ConnectionState stage() {
        ConnectionHandler h = handler.get();
        return h == null ? ConnectionState.PLAY : h.stage();
    }

    public boolean admit() {
        ConnectionHandler h = handler.get();
        return h == null || h.admit();
    }

    public boolean defer(Runnable task) {
        ConnectionHandler h = handler.get();
        return h != null && h.defer(task);
    }

    public void dropped() {
        ConnectionHandler h = handler.get();
        if (h != null) h.dropped();
    }
}
