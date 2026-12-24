// 작은 패킷 이어 쓰기: 클라이언트가 받는 바이트가 하나씩 쓴 것과 같고, 처리기가 끼어든 연결은 예전처럼 하나씩 쓴다.
package org.domi.furnace.server.net.io;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.PacketTap;
import org.domi.furnace.server.net.auth.CipherEncoder;
import org.domi.furnace.server.net.protocol.Packet;
import org.junit.jupiter.api.Test;

class PacketRunTest {

    /** 본문이 size 바이트인 패킷. */
    private record Sized(int id, int size) implements Packet {
        @Override public void write(ByteBuf buf) {
            Random r = new Random(size * 31L + id);
            for (int i = 0; i < size; i++) buf.writeByte(r.nextInt(4));
        }
    }

    private static CipherEncoder cipher() throws Exception {
        Cipher c = Cipher.getInstance("AES/CFB8/NoPadding");
        byte[] key = new byte[16];
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(key));
        return new CipherEncoder(c);
    }

    private static List<ByteBuf> messages(EmbeddedChannel ch) {
        ch.runPendingTasks();
        List<ByteBuf> out = new ArrayList<>();
        ByteBuf b;
        while ((b = ch.readOutbound()) != null) out.add(b);
        return out;
    }

    private static byte[] bytes(List<ByteBuf> parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (ByteBuf b : parts) {
            byte[] a = new byte[b.readableBytes()];
            b.readBytes(a);
            b.release();
            out.writeBytes(a);
        }
        return out.toByteArray();
    }

    private static List<Packet> packets() {
        List<Packet> list = new ArrayList<>();
        Random r = new Random(5);
        for (int i = 0; i < 9000; i++) list.add(new Sized(r.nextInt(300), r.nextInt(14)));
        for (int size : new int[] {126, 127, 128, 253, 254, 255, 256, 257, 5000, 40_000, 3}) list.add(new Sized(46, size));   // 길이 1·2·3바이트, 압축 경계
        for (int i = 0; i < 50; i++) list.add(new Sized(1, i));
        return list;
    }

    private static Player player(EmbeddedChannel ch) { return new Player(1, new UUID(0, 1), "A", ch); }

    @Test
    void sameBytesAsOneByOne() throws Exception {
        for (int mode = 0; mode < 4; mode++) {   // 압축·암호화 있고 없고
            List<ChannelHandler[]> pipes = new ArrayList<>();
            for (int k = 0; k < 2; k++) {
                List<ChannelHandler> hs = new ArrayList<>();
                if ((mode & 1) != 0) hs.add(cipher());
                hs.add(new FrameEncoder());
                if ((mode & 2) != 0) hs.add(new CompressionEncoder(256));
                pipes.add(hs.toArray(new ChannelHandler[0]));
            }
            var one = new EmbeddedChannel(pipes.get(0));
            var all = new EmbeddedChannel(pipes.get(1));
            Player a = player(one), b = player(all);
            List<ByteBuf> x = new ArrayList<>();
            for (Packet p : packets()) {
                a.send(p);
                x.addAll(messages(one));   // 시험용 채널은 쓰기·flush 안에서 줄 선 작업을 또 돌린다 — 그때그때 비운다
            }
            b.sendAll(packets());
            List<ByteBuf> y = messages(all);
            assertTrue(y.size() < 30, "이어 써야 한다: " + y.size());
            assertArrayEquals(bytes(x), bytes(y), "mode " + mode);
        }
    }

    @Test
    void unknownHandlerOrTapSeesEachPacket() {
        for (boolean nearSocket : new boolean[] {true, false}) {
            int[] seen = new int[1];
            var spy = new ChannelOutboundHandlerAdapter() {
                @Override public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
                    seen[0]++;
                    ctx.write(msg, promise);
                }
            };
            var ch = nearSocket ? new EmbeddedChannel(spy, new FrameEncoder()) : new EmbeddedChannel(new FrameEncoder(), spy);
            player(ch).sendAll(List.of(new Sized(1, 2), new Sized(2, 3), new Sized(3, 4)));
            bytes(messages(ch));
            assertTrue(seen[0] >= 3, "처리기가 패킷마다 봐야 한다: " + seen[0]);
        }
        List<Integer> tapped = new ArrayList<>();
        var ch = new EmbeddedChannel(new FrameEncoder());
        Player p = player(ch);
        ch.attr(PacketTap.KEY).set(new PacketTap() {
            @Override public boolean watches(Packet q) { return q.id() < 10; }
            @Override public Packet outbound(Packet q) {
                tapped.add(q.id());
                if (q.id() == 3) p.send(new Sized(20, 0));   // 리스너 안에서 보낸 것은 지금 패킷 앞, 이미 이은 것 뒤
                return q.id() == 2 ? null : q;
            }
            @Override public ByteBuf inbound(int packetId, ByteBuf body, boolean pluginPacket) { return body; }
        });
        p.sendAll(List.of(new Sized(1, 0), new Sized(11, 0), new Sized(12, 0), new Sized(2, 0), new Sized(13, 0), new Sized(3, 0), new Sized(14, 0)));
        assertArrayEquals(new byte[] {1, 1, 1, 11, 1, 12, 1, 13, 1, 20, 1, 3, 1, 14}, bytes(messages(ch)));
        assertEquals(List.of(1, 2, 3, 20), tapped);
    }

    @Test
    void gatheredPacketsKeepTheirPlace() {
        var ch = new EmbeddedChannel(new FrameEncoder());
        Player p = player(ch);
        p.beginGather();
        p.send(new Sized(1, 0));
        p.send(new Sized(2, 0));
        assertEquals(List.of(), messages(ch), "모으는 동안은 나가지 않는다");
        p.sendBundle(List.of(new Sized(3, 0)));   // 다른 길로 보내면 모은 것이 앞에
        List<ByteBuf> out = messages(ch);
        p.send(new Sized(4, 0));
        p.send(new Sized(5, 0), () -> true);
        out.addAll(messages(ch));
        p.send(new Sized(6, 0));
        assertEquals(List.of(), messages(ch));
        p.endGather();
        p.send(new Sized(7, 0));
        out.addAll(messages(ch));
        assertArrayEquals(new byte[] {1, 1, 1, 2, 1, 0, 1, 3, 1, 0, 1, 4, 1, 5, 1, 6, 1, 7}, bytes(out));
    }
}
