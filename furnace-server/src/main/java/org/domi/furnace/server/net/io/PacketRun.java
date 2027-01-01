// 한 연결에 잇달아 보내는 작은 패킷 여럿을 길이 단계(FrameEncoder)의 이어 쓰기 버퍼에 프레임까지 만들어 바로 쓴다(엔티티가 많은 곳의 움직임 패킷은 틱마다 수천 개다).
// 하나씩 쓰면 패킷마다 버퍼 둘(본문·압축 표시)과 파이프라인 통과가 든다. 클라이언트가 받는 바이트는 하나씩 쓴 것과 같다.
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

/** 채널 이벤트 루프에서만, 작업 하나 안에서만 쓴다. {@link #close} 를 꼭 부른다. 쓴 뒤 flush 는 부른 쪽이 건다. */
public final class PacketRun implements AutoCloseable {

    private final Channel channel;
    private final ChannelHandlerContext frames;
    private final FrameEncoder encoder;
    /** 압축 단계. 없으면 null. */
    private final CompressionEncoder compressor;
    private ByteBuf one;

    private PacketRun(Channel channel, ChannelHandlerContext frames, CompressionEncoder compressor) {
        this.channel = channel;
        this.frames = frames;
        this.encoder = (FrameEncoder) frames.handler();
        this.compressor = compressor;
    }

    /**
     * 이어 쓸 수 있는 연결이면 만든다. 송신 길에 서버가 모르는 처리기(플러그인)가 있으면 null — 그쪽은 프레임을 하나씩 봐야 하므로
     * 부른 쪽이 예전처럼 하나씩 쓴다.
     */
    public static PacketRun open(Channel ch) {
        ChannelHandlerContext frames = ch.pipeline().context(FrameEncoder.class);
        if (frames == null) return null;
        CompressionEncoder compressor = null;
        for (Map.Entry<String, ChannelHandler> e : ch.pipeline()) {
            ChannelHandler h = e.getValue();
            if (!(h instanceof ChannelOutboundHandler)) continue;
            Class<?> c = h.getClass();
            if (c == CompressionEncoder.class) compressor = (CompressionEncoder) h;
            else if (c != FrameEncoder.class && c != CipherEncoder.class && c != io.netty.handler.timeout.ReadTimeoutHandler.class) return null;
        }
        return new PacketRun(ch, frames, compressor);
    }

    /** 패킷 하나를 잇는다. 쓰다 예외가 나면 그 패킷만 빠진다. 플러그인이 취소해 안 보냈으면 거짓. */
    public boolean add(Packet packet) {
        boolean watched = PacketTaps.watches(channel, packet);
        if (watched || packet instanceof LevelChunkWithLight) {   // 가로채기(리스너가 그 자리에서 다른 패킷을 쓸 수 있다)·공유 압축 프레임은 예전 길로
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
        if (len > FrameEncoder.RUN_MAX / 2 || compressor != null && len >= compressor.threshold()) {   // 압축할(또는 큰) 패킷 — 파이프라인이 맡는다
            ByteBuf big = one;
            one = null;
            channel.write(big);
            return true;
        }
        ByteBuf out = encoder.room(frames, len + 1 + 5);
        Types.writeVarInt(out, compressor != null ? len + 1 : len);
        if (compressor != null) out.writeByte(0);   // 비압축 표시(CompressionEncoder 와 같다)
        out.writeBytes(one);
        return true;
    }

    /**
     * 번들 하나를 구분자까지 통째로 잇는다. 이 연결의 어떤 패킷 리스너도 보지 않을 때만 쓰고 참을 돌려준다 — 거짓이면 아무것도 쓰지 않았다.
     * 프레임을 다 만든 뒤에 쓰므로 만들다 예외가 나면 구분자가 열린 채 남지 않는다.
     */
    public boolean addBundle(PacketBundle bundle) {
        if (PacketTaps.tapsBundles(channel)) return false;
        java.util.List<Packet> packets = bundle.packets();
        for (int i = 0; i < packets.size(); i++) if (PacketTaps.watches(channel, packets.get(i))) return false;
        byte[] bytes = bundle.frames(compressor);
        if (bytes.length > FrameEncoder.RUN_MAX) {
            encoder.writeRun(frames);
            frames.write(io.netty.buffer.Unpooled.wrappedBuffer(bytes));
        } else {
            encoder.room(frames, bytes.length).writeBytes(bytes);
        }
        return true;
    }

    @Override
    public void close() {
        if (one != null) {
            one.release();
            one = null;
        }
    }
}
