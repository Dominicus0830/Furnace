// 아웃바운드 프레임 payload 앞에 VarInt 길이 프리픽스를 붙이는 인코더. 작은 프레임은 flush 때까지 버퍼 하나에 이어 붙여 한 번에 내보낸다 —
// 사람이 몰린 곳은 한 순간에 작은 패킷을 수만 개 쓰는데, 하나씩 내보내면 패킷마다 버퍼·대기열 칸·소켓 벡터 한 칸이 든다. 나가는 바이트와 차례는 같다.
package org.domi.furnace.server.net.io;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandler;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.CorruptedFrameException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.auth.CipherEncoder;

@VanillaPort("net.minecraft.network.Varint21LengthFieldPrepender")
public final class FrameEncoder extends ChannelOutboundHandlerAdapter {

    /** 이어 붙인 것이 이만큼 되면 flush 를 기다리지 않고 다음 단계로 넘긴다 — netty 스레드 캐시가 돌려 쓰는 가장 큰 크기. */
    static final int RUN_MAX = 32 * 1024;
    /** 이보다 큰 본문(청크 등)은 베끼지 않고 길이만 이어 붙인 뒤 그대로 넘긴다. */
    private static final int COPY_MAX = 4 * 1024;
    /** 처음 잡는 크기. 모자라면 두 배씩 는다. */
    private static final int RUN_START = 1024;
    private static final int LENGTH_MAX = 5;

    private ByteBuf run;
    /** 이어 붙인 프레임들을 쓴 쪽이 기다리는 약속 — 이어 붙인 것이 소켓으로 나갈 때 함께 끝난다. */
    private List<ChannelPromise> waiting;

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        if (!(msg instanceof ByteBuf body)) {
            writeRun(ctx);
            ctx.write(msg, promise);
            return;
        }
        int n = body.readableBytes();
        if (n > COPY_MAX) {
            writeBig(ctx, body, n, promise);
            return;
        }
        try {
            ByteBuf out = room(ctx, n + LENGTH_MAX);
            Types.writeVarInt(out, n);
            out.writeBytes(body);
        } finally {
            body.release();
        }
        if (promise.isVoid()) return;
        if (waiting == null) waiting = new ArrayList<>();
        waiting.add(promise);
    }

    private void writeBig(ChannelHandlerContext ctx, ByteBuf body, int n, ChannelPromise promise) {
        try {
            if (!joinedAllowed(ctx)) {   // 플러그인 처리기는 길이와 본문을 한 덩이로 본다
                writeRun(ctx);
                ByteBuf whole = ctx.alloc().ioBuffer(n + LENGTH_MAX);
                Types.writeVarInt(whole, n);
                whole.writeBytes(body);
                body.release();
                body = whole;
            } else {
                Types.writeVarInt(room(ctx, LENGTH_MAX), n);
                writeRun(ctx);
            }
        } catch (RuntimeException | Error e) {
            body.release();
            throw e;
        }
        ctx.write(body, promise);
    }

    /** 프레임(길이까지)을 {@code need} 바이트 안에서 바로 이어 쓸 버퍼. 다음 호출 전까지만 쓴다. */
    ByteBuf room(ChannelHandlerContext ctx, int need) {
        if (run != null && run.readableBytes() + need > RUN_MAX) writeRun(ctx);
        if (run == null) run = ctx.alloc().ioBuffer(Math.max(RUN_START, need));
        return run;
    }

    /** 이어 붙인 것을 다음 단계로 넘긴다(flush 는 하지 않는다). */
    void writeRun(ChannelHandlerContext ctx) {
        ByteBuf all = run;
        if (all == null) return;
        List<ChannelPromise> waited = waiting;
        run = null;
        waiting = null;
        if (!all.isReadable()) {
            all.release();
            return;
        }
        ChannelPromise done = ctx.newPromise();
        if (waited != null) {
            done.addListener(f -> {
                for (ChannelPromise p : waited) {
                    if (f.isSuccess()) p.trySuccess();
                    else p.tryFailure(f.cause());
                }
            });
        }
        if (joinedAllowed(ctx)) ctx.write(all, done);
        else writeOneByOne(ctx, all, done);
    }

    /** 소켓까지 가는 길에 서버가 모르는 처리기(플러그인)가 있으면 예전처럼 프레임마다 보여 준다. */
    private boolean joinedAllowed(ChannelHandlerContext ctx) {
        for (Map.Entry<String, ChannelHandler> e : ctx.pipeline()) {
            ChannelHandler h = e.getValue();
            if (h == this) return true;
            if (h instanceof ChannelOutboundHandler && h.getClass() != CipherEncoder.class
                    && h.getClass() != io.netty.handler.timeout.ReadTimeoutHandler.class) return false;
        }
        return true;   // 파이프라인에서 막 빠진 참 — 앞에 모르는 처리기는 없었다
    }

    private static void writeOneByOne(ChannelHandlerContext ctx, ByteBuf all, ChannelPromise done) {
        try {
            while (true) {
                int start = all.readerIndex();
                int n = Types.readVarInt(all);
                int end = all.readerIndex() + n;
                if (n < 0 || end > all.writerIndex()) throw new CorruptedFrameException("frame length " + n);
                boolean last = end == all.writerIndex();
                ByteBuf one = all.retainedSlice(start, end - start);
                all.readerIndex(end);
                if (last) {
                    ctx.write(one, done);
                    return;
                }
                ctx.write(one);
            }
        } finally {
            all.release();
        }
    }

    @Override
    public void flush(ChannelHandlerContext ctx) {
        writeRun(ctx);
        ctx.flush();
    }

    @Override
    public void disconnect(ChannelHandlerContext ctx, ChannelPromise promise) {
        writeRun(ctx);
        ctx.disconnect(promise);
    }

    @Override
    public void close(ChannelHandlerContext ctx, ChannelPromise promise) {
        writeRun(ctx);
        ctx.close(promise);
    }

    @Override
    public void deregister(ChannelHandlerContext ctx, ChannelPromise promise) {
        writeRun(ctx);
        ctx.deregister(promise);
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) { writeRun(ctx); }

    /** 이어 붙인 것을 지금 넘긴다 — 이 단계 뒤에 암호화를 끼우기 전에(앞서 쓴 것은 암호화하지 않은 채 나가야 한다). 채널 이벤트 루프에서. */
    public static void writePending(io.netty.channel.Channel ch) {
        ChannelHandlerContext ctx = ch.pipeline().context(FrameEncoder.class);
        if (ctx != null) ((FrameEncoder) ctx.handler()).writeRun(ctx);
    }
}
