// 한 연결에 잇달아 보내는 작은 패킷 여럿을 버퍼 하나에 프레임까지 만들어 이어 쓴다(엔티티가 많은 곳의 움직임 패킷은 틱마다 수천 개다).
// 하나씩 쓰면 패킷마다 버퍼 셋(본문·압축 표시·길이)과 파이프라인 통과, 소켓 벡터 한 칸이 든다. 클라이언트가 받는 바이트는 하나씩 쓴 것과 같다.
package org.domi.furnace.server.net.io;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandler;
import java.util.Map;
import org.domi.furnace.server.net.PacketTaps;
import org.domi.furnace.server.net.auth.CipherEncoder;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.LevelChunkWithLight;

/** 채널 이벤트 루프에서만, 작업 하나 안에서만 쓴다. {@link #close} 를 꼭 부른다(남은 것을 쓴다). */
public final class PacketRun implements AutoCloseable {

    /** 버퍼 크기 — netty 스레드 캐시가 돌려 쓰는 가장 큰 크기(32KiB). */
    private static final int BUFFER = 32 * 1024;

    private final Channel channel;
    private final ChannelHandlerContext frames;
    /** 압축 임계값. 압축 단계가 없으면 -1. */
    private final int threshold;
    private ByteBuf out, one;

    private PacketRun(Channel channel, ChannelHandlerContext frames, int threshold) {
        this.channel = channel;
        this.frames = frames;
        this.threshold = threshold;
    }

    /**
     * 이어 쓸 수 있는 연결이면 만든다. 송신 길에 서버가 모르는 처리기(플러그인)가 있으면 null — 그쪽은 프레임을 하나씩 봐야 하므로
     * 부른 쪽이 예전처럼 하나씩 쓴다.
     */
    public static PacketRun open(Channel ch) {
        ChannelHandlerContext frames = ch.pipeline().context(FrameEncoder.class);
        if (frames == null) return null;
        int threshold = -1;
        for (Map.Entry<String, ChannelHandler> e : ch.pipeline()) {
            ChannelHandler h = e.getValue();
            if (!(h instanceof ChannelOutboundHandler)) continue;
            Class<?> c = h.getClass();
            if (c == CompressionEncoder.class) threshold = ((CompressionEncoder) h).threshold();
            else if (c != FrameEncoder.class && c != CipherEncoder.class && c != io.netty.handler.timeout.ReadTimeoutHandler.class) return null;
        }
        return new PacketRun(ch, frames, threshold);
    }

    /** 패킷 하나를 잇는다. 쓰다 예외가 나면 그 패킷만 빠진다. 플러그인이 취소해 안 보냈으면 거짓. */
    public boolean add(Packet packet) {
        boolean watched = PacketTaps.watches(channel, packet);
        if (watched || packet instanceof LevelChunkWithLight) {   // 가로채기(리스너가 그 자리에서 다른 패킷을 쓸 수 있다)·공유 압축 프레임은 예전 길로
            flushRun();
            Object msg = watched ? SharedChunkFrames.encode(channel, packet) : SharedChunkFrames.encodeTapped(channel, packet);
            if (msg == null) return false;
            channel.write(msg);
            return true;
        }
        if (one == null) one = channel.alloc().buffer();
        one.clear();
        Types.writeVarInt(one, packet.id());
        packet.write(one);
        int len = one.readableBytes();
        if (threshold >= 0 && len >= threshold) {   // 압축할 패킷 — 압축 단계가 맡는다
            flushRun();
            ByteBuf big = one;
            one = null;
            channel.write(big);
            return true;
        }
        int body = threshold >= 0 ? len + 1 : len;
        if (out != null && out.readableBytes() + body + 5 > BUFFER) flushRun();
        if (out == null) out = channel.alloc().ioBuffer(BUFFER);
        Types.writeVarInt(out, body);
        if (threshold >= 0) out.writeByte(0);   // 비압축 표시(CompressionEncoder 와 같다)
        out.writeBytes(one);
        return true;
    }

    /** 이은 것을 길이 단계 다음 자리부터 내보낸다(압축·길이는 이미 붙였다). */
    private void flushRun() {
        if (out == null) return;
        ByteBuf run = out;
        out = null;
        frames.write(run);
    }

    @Override
    public void close() {
        if (one != null) {
            one.release();
            one = null;
        }
        flushRun();
    }
}
