package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.security.KeyPairGenerator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.chat.ProfilePublicKey;
import org.domi.furnace.server.chat.RemoteChatSession;
import org.domi.furnace.server.plugin.PlayerHandle;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/**
 * 채팅 세션 필드(2026-12-18): {@code ServerPlayer.chatSession}·{@code ServerGamePacketListenerImpl.chatSession} 이 서버가 받은 서명 채팅 세션(세션 번호·만료·키·키 서명)을
 * 그대로 내고, 세션이 없으면 null, 같은 세션이면 같은 객체, 바뀌면 새 값인지 본다.
 */
class NmsChatSessionFieldTest {

    @Test
    void chatSessionFieldsShowTheServerSession() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Chatter");
            server.tick(2);
            ServerPlayer sp = ((CraftPlayer) Bukkit.getPlayer(tp.uuid())).getHandle();
            assertNull(FieldRedirects.get$ServerPlayer$chatSession(sp), "no session before the client sends one");

            var keys = KeyPairGenerator.getInstance("RSA");
            keys.initialize(1024);
            var pub = keys.generateKeyPair().getPublic();
            Instant expires = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);
            byte[] sig = {1, 2, 3};
            UUID id = UUID.randomUUID();
            var serverPlayer = ((PlayerHandle) tp.player()).handle();
            serverPlayer.chat().resetSession(new RemoteChatSession(id, new ProfilePublicKey(new ProfilePublicKey.Data(expires, pub, sig))));

            var s = FieldRedirects.get$ServerPlayer$chatSession(sp);
            assertEquals(id, s.sessionId());
            assertEquals(expires, s.profilePublicKey().data().expiresAt());
            assertEquals(pub, s.profilePublicKey().data().key());
            assertArrayEquals(sig, s.profilePublicKey().data().keySignature());
            assertSame(s, FieldRedirects.get$ServerPlayer$chatSession(sp), "same session, same object");
            assertSame(s, FieldRedirects.get$ServerGamePacketListenerImpl$chatSession(sp.connection), "the connection sees the player's session");

            UUID id2 = UUID.randomUUID();
            serverPlayer.chat().resetSession(new RemoteChatSession(id2, new ProfilePublicKey(new ProfilePublicKey.Data(expires, pub, sig))));
            var s2 = FieldRedirects.get$ServerPlayer$chatSession(sp);
            assertNotSame(s, s2);
            assertEquals(id2, s2.sessionId());
            tp.close();
        }
    }
}
