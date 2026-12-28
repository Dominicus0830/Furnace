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

    /** 이 접속의 지금 처리기. */
    static final AttributeKey<ConnectionHandler> HANDLER = AttributeKey.valueOf("furnace:connection_handler");

    /** 플러그인이 만든 채널(프로세스 안 연결)의 클라이언트 주소 — 그 채널의 주소 칸은 쓸 수 없다. */
    static final AttributeKey<java.util.function.Supplier<java.net.SocketAddress>> ADOPTED_REMOTE = AttributeKey.valueOf("furnace:adopted_remote");

    private final Channel channel;
    private final Attribute<ConnectionHandler> handler;

    public WireAccess(Channel channel) {
        this.channel = channel;
        this.handler = channel.attr(HANDLER);
    }

    public boolean encrypted() { return channel.pipeline().get("decrypt") != null; }

    /** 이 접속의 암호를 켠다(로그인을 스스로 처리하는 플러그인). 이미 켜져 있으면 그대로 둔다. */
    public void encrypt(javax.crypto.SecretKey secret) throws java.security.GeneralSecurityException {
        if (!encrypted()) encrypt(channel, secret);
    }

    /** 바닐라 Connection.setupEncryption. 암호는 가장 바깥: 수신은 프레임 분리 전에 풀고, 송신은 프레임(·압축) 뒤에 감싼다. */
    static void encrypt(Channel channel, javax.crypto.SecretKey secret) throws java.security.GeneralSecurityException {
        var decrypt = org.domi.furnace.server.net.auth.Crypt.getCipher(javax.crypto.Cipher.DECRYPT_MODE, secret);
        var encrypt = org.domi.furnace.server.net.auth.Crypt.getCipher(javax.crypto.Cipher.ENCRYPT_MODE, secret);
        org.domi.furnace.server.net.io.FrameEncoder.writePending(channel);
        channel.pipeline().addBefore("frameDecoder", "decrypt", new org.domi.furnace.server.net.auth.CipherDecoder(decrypt));
        channel.pipeline().addBefore("frameDecoder", "encrypt", new org.domi.furnace.server.net.auth.CipherEncoder(encrypt));
    }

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

    public void verify(java.util.UUID id, String name, java.util.List<String[]> properties, java.net.SocketAddress address) {
        ConnectionHandler h = handler.get();
        if (h == null) return;
        var list = new java.util.ArrayList<org.domi.furnace.server.players.GameProfile.Property>(properties.size());
        for (String[] p : properties) list.add(new org.domi.furnace.server.players.GameProfile.Property(p[0], p[1], p[2]));
        h.verifyAs(new org.domi.furnace.server.players.GameProfile(id, name, java.util.List.copyOf(list)), address);
    }

    public void dropped() {
        ConnectionHandler h = handler.get();
        if (h != null) h.dropped();
    }
}
