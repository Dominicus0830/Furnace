// 소켓 없는 접속 통로 — 플러그인이 만든 플레이어의 것(docs/compat/plugin-made-player-2026-12-23.md 5장).
package org.domi.furnace.server.net;

import io.netty.channel.AbstractChannel;
import io.netty.channel.ChannelConfig;
import io.netty.channel.ChannelMetadata;
import io.netty.channel.ChannelOutboundBuffer;
import io.netty.channel.ChannelPromise;
import io.netty.channel.DefaultChannelConfig;
import io.netty.channel.EventLoop;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;

/**
 * 이벤트 루프에 등록하는 통로. 읽는 것이 없고 쓰는 것은 모두 버린다(받을 클라이언트가 없다 — Paper 는 {@code EmbeddedChannel} 이면 쌓아 두어 샌다,
 * 결과는 같다). 닫으면 보통 접속처럼 {@code channelInactive} 가 와서 퇴장 처리가 돈다.
 */
final class DrivenChannel extends AbstractChannel {

    private static final ChannelMetadata METADATA = new ChannelMetadata(false);
    private final ChannelConfig config = new DefaultChannelConfig(this);
    private final InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
    private volatile boolean open = true;

    DrivenChannel() {
        super(null);
    }

    @Override protected AbstractUnsafe newUnsafe() {
        return new AbstractUnsafe() {
            @Override public void connect(SocketAddress remote, SocketAddress local, ChannelPromise promise) {
                safeSetFailure(promise, new UnsupportedOperationException());
            }
        };
    }

    @Override protected boolean isCompatible(EventLoop loop) { return true; }
    @Override protected SocketAddress localAddress0() { return address; }
    @Override protected SocketAddress remoteAddress0() { return address; }
    @Override protected void doBind(SocketAddress local) {}
    @Override protected void doDisconnect() { doClose(); }
    @Override protected void doClose() { open = false; }
    @Override protected void doBeginRead() {}

    @Override protected void doWrite(ChannelOutboundBuffer in) {
        while (in.current() != null) in.remove();   // remove 가 버퍼를 놓는다
    }

    @Override public ChannelConfig config() { return config; }
    @Override public boolean isOpen() { return open; }
    @Override public boolean isActive() { return open; }
    @Override public ChannelMetadata metadata() { return METADATA; }
}
