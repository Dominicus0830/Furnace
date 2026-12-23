package org.domi.furnace.compat.nms;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.util.AttributeKey;
import io.netty.util.ReferenceCountUtil;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.network.Connection;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.internal.SharedFrame;
import org.domi.furnace.api.internal.WireInternals;
import org.domi.furnace.compat.CompatInternals;

/**
 * 진짜 접속 채널과 플러그인이 보는 가상 채널({@link VirtualChannel})을 잇는 처리기. 압축·암호화 안쪽(서버 접속 처리기 바로 앞)에 달려, 패킷 하나의 본문
 * ([VarInt id][본문])을 가상 파이프라인의 바닐라와 같은 자리로 흘린다.
 *
 * <pre>
 * 받기: 소켓 → 복호화·프레임·압축 풀기 → [이 처리기] → 가상 "splitter" … 플러그인 … "decoder" → 서버
 * 보내기: 서버 → [이 처리기] → 가상 "encoder" … 플러그인 … "splitter" → 끝 처리기 → 압축·프레임·암호화 → 소켓
 * </pre>
 *
 * 접속이 열릴 때 끼어든 플러그인이 있는 접속에만 단다({@link ServerChannels}). 모든 일은 그 접속의 네트워크 스레드에서 일어난다. 게임에 들어간 뒤 바이트를 보는
 * 플러그인 처리기가 없으면(패킷 객체만 보는 ProtocolLib 등) 가상 파이프라인을 거치지 않고 바로 지나간다({@link Connection#compatBytesUnseen}).
 */
public final class WireLink extends ChannelDuplexHandler implements VirtualChannel.Loop {

    static final AttributeKey<WireLink> KEY = AttributeKey.valueOf("furnace:compat_wire");

    static final String NAME = "plugin_bytes";

    private final Channel real;
    private final Connection connection;
    private final WireInternals server;
    private volatile ChannelHandlerContext ctx;

    /** 지금 쓰는 중인 공유 프레임 — 플러그인이 바꾸지 않고 끝까지 오면 압축된 원래 것을 그대로 내보낸다. 네트워크 스레드 전용. */
    private SharedFrame shared;
    private boolean closed;

    /** 서버가 보내는 중(그 호출 안)인 깊이와, 그동안 플러그인이 서버에 넣은 받은 본문들. 네트워크 스레드 전용. */
    private int writing;
    private final java.util.ArrayDeque<Object> late = new java.util.ArrayDeque<>();

    WireLink(Channel real) {
        this.real = real;
        this.server = CompatInternals.get().wire(real);
        this.connection = Connection.compatOpen(this);
    }

    public Connection connection() { return connection; }

    public Channel real() { return real; }

    /** 이 접속의 단계와 받기 제한. */
    public WireInternals server() { return server; }

    /** 진짜 채널에 단다. 가상 파이프라인은 이미 다 만들어져 있어야 한다. */
    void attach() {
        real.attr(KEY).set(this);
        real.pipeline().addBefore(Internals.PACKET_BYTES_BEFORE, NAME, this);
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) { this.ctx = ctx; }

    // ------------------------------------------------------------------ 네트워크 스레드

    @Override
    public boolean inNetworkThread() { return real.eventLoop().inEventLoop(); }

    @Override
    public void execute(Runnable task) {
        try {
            real.eventLoop().execute(task);
        } catch (RejectedExecutionException closedLoop) {
            // 서버가 꺼져 루프가 끝났다 — 끊긴 접속이라 할 일이 없다
        }
    }

    // ------------------------------------------------------------------ 진짜 채널 → 가상 파이프라인

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (!(msg instanceof ByteBuf)) {
            ctx.fireChannelRead(msg);
            return;
        }
        if (!server.admit()) {   // 속도 제한을 넘었거나 끊는 중 — 플러그인에 일을 시키지 않는다
            ReferenceCountUtil.release(msg);
            return;
        }
        if (server.stage() == WireInternals.Stage.PLAY || !server.defer(() -> read(msg))) read(msg);
    }

    private void read(Object msg) {
        if (connection.compatBytesUnseen()) toServer(msg);
        else connection.compatWireRead(msg);
    }

    @Override
    public void channelReadComplete(ChannelHandlerContext ctx) {
        if (!connection.compatBytesUnseen()) connection.compatWireReadComplete();
        ctx.fireChannelReadComplete();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        closed = true;
        dropLate();
        connection.disconnected();
        ctx.fireChannelInactive();
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        if (connection.compatBytesUnseen()) {
            ctx.write(msg, promise);
            return;
        }
        ByteBuf body;
        SharedFrame frame = msg instanceof ByteBuf ? null : CompatInternals.get().sharedFrame(msg);
        if (msg instanceof ByteBuf b) {
            body = b;
        } else if (frame != null) {
            body = ctx.alloc().buffer(5 + frame.body().length);
            ByteBufs.writeVarInt(body, frame.packetId());
            body.writeBytes(frame.body());
        } else {
            ctx.write(msg, promise);
            return;
        }
        SharedFrame outer = shared;
        shared = frame;
        writing++;
        try {
            connection.compatWireWrite(body, promise);
        } finally {
            writing--;
            shared = outer;
        }
    }

    @Override
    public void flush(ChannelHandlerContext ctx) {
        if (connection.compatBytesUnseen()) ctx.flush();
        else connection.compatWireFlush();
    }

    // ------------------------------------------------------------------ 가상 파이프라인 → 진짜 채널 (네트워크 스레드)

    /** 가상 파이프라인을 끝까지 지난 보내는 본문. */
    public void toSocket(ByteBuf body, ChannelPromise done) {
        if (!body.isReadable()) {   // 플러그인이 비워서 버린 패킷(packetevents 의 취소)
            body.release();
            done.trySuccess();
            return;
        }
        ChannelPromise p = ctx.newPromise();
        p.addListener(f -> {
            if (f.isSuccess()) done.trySuccess();
            else done.tryFailure(f.cause());
        });
        SharedFrame f = shared;
        if (f != null && unchanged(f, body)) {
            shared = null;
            body.release();
            ctx.write(f.message(), p);
            return;
        }
        ctx.write(body, p);
    }

    private static boolean unchanged(SharedFrame f, ByteBuf body) {
        byte[] was = f.body();
        int id = ByteBufs.varIntSize(f.packetId());
        if (body.readableBytes() != id + was.length || ByteBufs.getVarInt(body, body.readerIndex()) != f.packetId()) return false;
        int at = body.readerIndex() + id;
        // 청크 본문은 수만 바이트다 — ByteBufUtil 은 8바이트씩 범위 검사를 하며 읽고, ByteBuffer 비교는 JDK 가 한꺼번에 견준다
        if (body.nioBufferCount() == 1) return body.nioBuffer(at, was.length).equals(java.nio.ByteBuffer.wrap(was));
        return ByteBufUtil.equals(body, at, io.netty.buffer.Unpooled.wrappedBuffer(was), 0, was.length);
    }

    public void flushSocket() { ctx.flush(); }

    /**
     * 가상 파이프라인을 끝까지 지난 받은 본문. 플러그인이 보내는 패킷을 보는 도중에 넣은 것(옛 클라이언트 대신 하는 구성 끝 응답 등)은 서버의 그 보내기가
     * 끝난 뒤에 넘긴다 — 바닐라도 처리는 주 스레드로 미뤄져 보내는 코드 한가운데로 되돌아 들어오지 않는다. 그 뒤에 온 것도 줄 끝에 서서 순서를 지킨다.
     */
    public void toServer(Object body) {
        if (closed || body instanceof ByteBuf b && !b.isReadable()) {   // 빈 것 = 플러그인이 비워서 버린 패킷. 바닐라의 decoder 도 읽지 않는다
            ReferenceCountUtil.release(body);
        } else if (writing > 0 || !late.isEmpty()) {
            if (late.isEmpty()) execute(this::deliverLate);
            late.add(body);
        } else {
            ctx.fireChannelRead(body);
        }
    }

    private void deliverLate() {
        for (int n = late.size(); n > 0 && !closed; n--) ctx.fireChannelRead(late.poll());
        if (closed) dropLate();
        else if (!late.isEmpty()) execute(this::deliverLate);
    }

    private void dropLate() {
        for (Object o; (o = late.poll()) != null; ) ReferenceCountUtil.release(o);
    }

    /** 플러그인 처리기가 던져 아무도 삼키지 않은 오류 — 바닐라처럼 접속 처리기가 까닭을 알리고 끊는다. */
    public void failed(Throwable cause) { ctx.fireExceptionCaught(cause); }

    /** 플러그인이 가상 채널을 닫았다 — 진짜 접속을 닫는다. */
    public void close() { real.close(); }

    public boolean isClosed() { return closed; }

    /** 이 플레이어 접속에 붙은 것(없으면 null). */
    static WireLink of(Object realChannel) { return realChannel instanceof Channel c ? c.attr(KEY).get() : null; }

    private static final class ByteBufs {
        static void writeVarInt(ByteBuf out, int v) {
            while ((v & ~0x7F) != 0) {
                out.writeByte((v & 0x7F) | 0x80);
                v >>>= 7;
            }
            out.writeByte(v);
        }

        static int varIntSize(int v) { return v == 0 ? 1 : (38 - Integer.numberOfLeadingZeros(v)) / 7; }

        static int getVarInt(ByteBuf in, int at) {
            int out = 0;
            for (int i = 0; i < 5 && at + i < in.writerIndex(); i++) {
                byte b = in.getByte(at + i);
                out |= (b & 0x7F) << (7 * i);
                if (b >= 0) return out;
            }
            return -1;
        }
    }
}
