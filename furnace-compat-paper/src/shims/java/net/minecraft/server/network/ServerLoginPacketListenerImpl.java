package net.minecraft.server.network;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;

/**
 * 로그인 단계의 처리자. 로그인 자체는 서버({@code ConnectionHandler})가 하고, 이 객체는 플러그인이 로그인 단계에서 보고 부르는 자리다:
 * 로그인 인사를 가로챈 플러그인(Floodgate)이 {@link #startClientVerification} 으로 자기 프로필을 넘기면 서버가 그 프로필로 잇는다.
 */
class ServerLoginPacketListenerImpl {

    public GameProfile authenticatedProfile;

    public final Connection connection;

    public ServerLoginPacketListenerImpl(net.minecraft.server.MinecraftServer server, Connection connection, boolean transferred) {
        this.connection = connection;
    }

    /** 바닐라: 이유를 알리고 끊는다. */
    public void disconnect(Component reason) {
        connection.send(new net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket(reason));
        connection.disconnect(reason);
    }

    /** Spigot: 글로 끊는다. */
    public void disconnect(String reason) { disconnect(Component.literal(reason)); }

    /** Paper: 사전 로그인 이벤트 — 서버가 {@link #startClientVerification} 에 이어 부르므로 여기서는 아무것도 하지 않는다(두 번 불리지 않게). */
    private GameProfile callPlayerPreLoginEvents(GameProfile profile) { return profile; }

    /** 바닐라: 이 프로필로 검증을 시작한다. */
    void startClientVerification(GameProfile profile) {
        authenticatedProfile = profile;
        connection.compatVerify(profile);
    }
}
