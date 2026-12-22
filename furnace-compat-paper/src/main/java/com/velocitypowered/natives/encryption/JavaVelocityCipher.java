package com.velocitypowered.natives.encryption;

import com.google.common.base.Preconditions;
import com.velocitypowered.natives.util.BufferPreference;
import io.netty.buffer.ByteBuf;
import java.security.GeneralSecurityException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.ShortBufferException;
import javax.crypto.spec.IvParameterSpec;

/** JDK 의 AES/CFB8(열쇠를 초기값으로도 쓴다 — 바닐라 프로토콜). */
public class JavaVelocityCipher implements VelocityCipher {

    public static final VelocityCipherFactory FACTORY = new VelocityCipherFactory() {
        @Override
        public VelocityCipher forEncryption(SecretKey key) throws GeneralSecurityException { return new JavaVelocityCipher(true, key); }

        @Override
        public VelocityCipher forDecryption(SecretKey key) throws GeneralSecurityException { return new JavaVelocityCipher(false, key); }
    };

    private final Cipher cipher;
    private boolean disposed;

    private JavaVelocityCipher(boolean encrypt, SecretKey key) throws GeneralSecurityException {
        cipher = Cipher.getInstance("AES/CFB8/NoPadding");
        cipher.init(encrypt ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE, key, new IvParameterSpec(key.getEncoded()));
    }

    @Override
    public void process(ByteBuf source) {
        Preconditions.checkState(!disposed, "Object already disposed");
        Preconditions.checkArgument(source.hasArray(), "No source array");
        int at = source.arrayOffset() + source.readerIndex();
        try {
            cipher.update(source.array(), at, source.readableBytes(), source.array(), at);
        } catch (ShortBufferException e) {
            throw new AssertionError("Cipher update did not operate in place and requested a larger buffer than the source buffer", e);
        }
    }

    @Override
    public void close() { disposed = true; }

    @Override
    public BufferPreference preferredBufferType() { return BufferPreference.HEAP_REQUIRED; }
}
