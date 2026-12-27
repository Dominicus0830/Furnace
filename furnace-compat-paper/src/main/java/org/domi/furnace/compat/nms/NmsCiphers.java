package org.domi.furnace.compat.nms;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.MessageToMessageDecoder;
import io.netty.handler.codec.MessageToMessageEncoder;
import java.security.GeneralSecurityException;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;

/** 플러그인이 만든 연결의 바이트 암호(AES/CFB8, 열쇠가 곧 첫 값 — 바닐라 {@code Crypt.getCipher}). 진짜 접속은 서버가 건다. */
public final class NmsCiphers {

    private NmsCiphers() {}

    /** 바닐라와 같은 이름·자리: 푸는 것은 {@code "splitter"} 앞, 감싸는 것은 {@code "prepender"} 앞. */
    public static void install(ChannelPipeline pipeline, SecretKey key) throws GeneralSecurityException {
        Cipher in = cipher(Cipher.DECRYPT_MODE, key), out = cipher(Cipher.ENCRYPT_MODE, key);
        pipeline.addBefore("splitter", "decrypt", new MessageToMessageDecoder<ByteBuf>() {
            @Override
            protected void decode(ChannelHandlerContext ctx, ByteBuf msg, List<Object> to) throws GeneralSecurityException { to.add(run(ctx, in, msg)); }
        });
        pipeline.addBefore("prepender", "encrypt", new MessageToMessageEncoder<ByteBuf>() {
            @Override
            protected void encode(ChannelHandlerContext ctx, ByteBuf msg, List<Object> to) throws GeneralSecurityException { to.add(run(ctx, out, msg)); }
        });
    }

    private static Cipher cipher(int mode, SecretKey key) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/CFB8/NoPadding");
        c.init(mode, key, new IvParameterSpec(key.getEncoded()));
        return c;
    }

    private static ByteBuf run(ChannelHandlerContext ctx, Cipher cipher, ByteBuf from) throws GeneralSecurityException {
        byte[] bytes = new byte[from.readableBytes()];
        from.readBytes(bytes);
        byte[] done = cipher.update(bytes);
        ByteBuf to = ctx.alloc().buffer(bytes.length);
        return done == null ? to : to.writeBytes(done);
    }
}
