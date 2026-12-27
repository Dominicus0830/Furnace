package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import org.domi.furnace.server.net.auth.Crypt;
import org.junit.jupiter.api.Test;

/** 로그인을 스스로 처리하는 플러그인이 접속의 암호를 켜는 길({@link WireAccess#encrypt}): 양쪽 바이트가 AES/CFB8 로 오간다. */
class WireAccessCipherTest {

    private static byte[] bytes(ByteBuf b) {
        try {
            byte[] out = new byte[b.readableBytes()];
            b.readBytes(out);
            return out;
        } finally {
            b.release();
        }
    }

    @Test
    void pluginTurnsEncryptionOnOnce() throws Exception {
        var key = new SecretKeySpec("0123456789abcdef".getBytes(), "AES");
        EmbeddedChannel ch = new EmbeddedChannel();
        ch.pipeline().addLast("frameDecoder", new ChannelHandlerAdapter() {});
        WireAccess wire = new WireAccess(ch);
        assertFalse(wire.encrypted());
        wire.encrypt(key);
        assertTrue(wire.encrypted());
        wire.encrypt(key);   // 다시 켜도 두 번 감싸지 않는다

        byte[] plain = "hello furnace".getBytes();
        byte[] sealed = Crypt.getCipher(Cipher.ENCRYPT_MODE, key).update(plain);
        ch.writeOutbound(Unpooled.copiedBuffer(plain));
        assertArrayEquals(sealed, bytes(ch.readOutbound()));
        ch.writeInbound(Unpooled.copiedBuffer(sealed));
        assertArrayEquals(plain, bytes(ch.readInbound()));
        ch.finishAndReleaseAll();
    }
}
