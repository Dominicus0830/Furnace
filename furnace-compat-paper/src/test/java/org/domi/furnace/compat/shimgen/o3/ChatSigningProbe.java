package org.domi.furnace.compat.shimgen.o3;

import java.security.KeyPairGenerator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FilterMask;
import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.chat.RemoteChatSession;
import net.minecraft.network.chat.SignedMessageBody;
import net.minecraft.network.chat.SignedMessageLink;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.world.entity.player.ProfilePublicKey;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.plugin.PlayerHandle;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/** 채팅 서명 칸 — shim 쪽. {@link ChatSigningShellTest} 가 전체 껍데기 로더에 올려 부른다. 플러그인의 GETFIELD 는 링커가 {@link FieldRedirects} 로 바꾼다. */
public final class ChatSigningProbe {
    private ChatSigningProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static MessageSignature signature(int fill) {
        byte[] b = new byte[256];
        java.util.Arrays.fill(b, (byte) fill);
        return new MessageSignature(b);
    }

    private static PlayerChatMessage message(UUID sender, String text, MessageSignature signature, FilterMask mask) {
        return new PlayerChatMessage(new SignedMessageLink(0, sender, UUID.randomUUID()), signature,
                new SignedMessageBody(text, Instant.now().truncatedTo(ChronoUnit.MILLIS), 7L, new LastSeenMessages(List.of())), null, mask);
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer a = server.join("ChatA"), b = server.join("ChatB");
            server.awaitPlayersTicking();
            var sp = ((CraftPlayer) Bukkit.getPlayer(a.uuid())).getHandle();
            var other = ((CraftPlayer) Bukkit.getPlayer(b.uuid())).getHandle();
            var listener = sp.connection;
            var state = ((PlayerHandle) a.player()).handle().chat();
            var type = (ChatType.Bound) ShimBlockComponentsProbe.call(ChatType.class, "bind", ChatType.class.getField("CHAT").get(null),
                    net.minecraft.server.MinecraftServer.getServer().registryAccess(), Component.literal(other.getScoreboardName()));

            values(out, listener, state, a);
            sending(out, a, b, listener, type);

            // 세션 바꾸기: 해독 세션은 바로, 플레이어 세션과 탭 목록은 채팅 사슬의 다음 차례에
            var keys = KeyPairGenerator.getInstance("RSA");
            keys.initialize(1024);
            var session = new RemoteChatSession(UUID.randomUUID(), new ProfilePublicKey(new ProfilePublicKey.Data(
                    Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS), keys.generateKeyPair().getPublic(), new byte[] {1, 2, 3})));
            b.clearReceived();
            ShimBlockComponentsProbe.call(listener, "resetPlayerChatState", session);
            check(out, "decoding session", session.sessionId(), FieldRedirects.get$ServerGamePacketListenerImpl$chatSession(listener).sessionId());
            server.tickUntil(() -> state.announcedSession() != null, "chat session announced");
            check(out, "player session", session.sessionId(), FieldRedirects.get$ServerPlayer$chatSession(sp).sessionId());
            b.awaitPacket(PacketTypes.Clientbound.PLAYER_INFO_UPDATE, p -> p.toString().contains(session.sessionId().toString()));
            ShimBlockComponentsProbe.call(sp, "setChatSession", (Object) null);
            check(out, "player session cleared", null, FieldRedirects.get$ServerPlayer$chatSession(sp));
            check(out, "decoding session stays", session.sessionId(), state.session().sessionId());

            // 도배 셈: 빼는 글머리는 세지 않고, 세는 글은 200 을 넘으면 끊는다
            org.domi.furnace.compat.paper.PaperChat.install(org.domi.furnace.api.Furnace.server());   // Bukkit 플러그인을 올릴 때 하는 일
            var before = org.spigotmc.SpigotConfig.spamExclusions;
            org.spigotmc.SpigotConfig.spamExclusions = List.of("/skip");
            try {
                for (int i = 0; i < 30; i++) ShimBlockComponentsProbe.call(listener, "detectRateSpam", "/skip me");
                server.tick(3);
                check(out, "excluded messages do not count", true, a.isConnected());
                for (int i = 0; i < 30; i++) ShimBlockComponentsProbe.call(listener, "detectRateSpam", "hello");
                server.tickUntil(() -> !a.isConnected(), "kicked for spam");
            } finally {
                org.spigotmc.SpigotConfig.spamExclusions = before;
            }
            b.close();
        } finally {
            server.close();
        }
        return out;
    }

    /** 해독기·본 메시지·서명 기억·사슬이 서버 값과 같은 것인가. */
    private static void values(List<String> out, net.minecraft.server.network.ServerGamePacketListenerImpl listener,
                               org.domi.furnace.server.chat.PlayerChatState state, TestPlayer a) throws Exception {
        var decoder = FieldRedirects.get$ServerGamePacketListenerImpl$signedMessageDecoder(listener);
        check(out, "same decoder", decoder, FieldRedirects.get$ServerGamePacketListenerImpl$signedMessageDecoder(listener));
        var plain = decoder.unpack(null, new SignedMessageBody("hi", Instant.now(), 0L, new LastSeenMessages(List.of())));
        check(out, "decoded content", "hi", plain.signedContent());
        check(out, "decoded sender", a.uuid(), plain.link().sender());

        var seen = FieldRedirects.get$ServerGamePacketListenerImpl$lastSeenMessages(listener);
        int tracked = state.lastSeen.trackedMessagesCount();
        seen.addPending(signature(1));
        check(out, "tracked on the server", tracked + 1, state.lastSeen.trackedMessagesCount());
        check(out, "tracked", tracked + 1, seen.trackedMessagesCount());
        BitSet ack = new BitSet();
        ack.set(19);
        var last = seen.applyUpdate(new LastSeenMessages.Update(1, ack, (byte) 0));
        check(out, "acknowledged", List.of(signature(1)), last.entries());
        try {
            seen.applyOffset(500);
            out.add("bad offset must be refused");
        } catch (Exception e) {
            // 바닐라 1.21.8 은 어긋난 번호를 예외로 알린다(껍데기 메서드는 throws 를 안 적어 이름으로 본다)
            check(out, "bad offset", net.minecraft.network.chat.LastSeenMessagesValidator.ValidationException.class, e.getClass());
        }

        var cache = FieldRedirects.get$ServerGamePacketListenerImpl$messageSignatureCache(listener);
        check(out, "unknown signature", -1, cache.pack(signature(2)));
        cache.push(new SignedMessageBody("x", Instant.now(), 0L, new LastSeenMessages(List.of())), signature(2));
        int id = cache.pack(signature(2));
        check(out, "remembered", signature(2), cache.unpack(id));
        check(out, "remembered on the server", true, state.withSignatures(c -> c.unpack(id)) != null);

        // 사슬: 앞 일이 끝나야 뒤 일이 돈다
        var chain = FieldRedirects.get$ServerGamePacketListenerImpl$chatMessageChain(listener);
        List<Integer> order = java.util.Collections.synchronizedList(new ArrayList<>());
        CompletableFuture<Integer> first = new CompletableFuture<>();
        CompletableFuture<Void> done = new CompletableFuture<>();
        chain.append(first, order::add);
        chain.append(CompletableFuture.completedFuture(2), v -> {
            order.add(v);
            done.complete(null);
        });
        check(out, "waits for the first", List.of(), List.copyOf(order));
        first.complete(1);
        done.get(10, TimeUnit.SECONDS);
        check(out, "in order", List.of(1, 2), List.copyOf(order));
    }

    /** Paper 의 보내기 몸통: 서명 채팅, 가린 글자, 서명 없는 채팅, 숨긴 이. */
    private static void sending(List<String> out, TestPlayer a, TestPlayer b, net.minecraft.server.network.ServerGamePacketListenerImpl listener, ChatType.Bound type) throws Exception {
        var chat = PacketTypes.Clientbound.PLAYER_CHAT;
        var disguised = PacketTypes.Clientbound.DISGUISED_CHAT;
        a.clearReceived();
        listener.sendPlayerChatMessage(message(b.uuid(), "signed", signature(3), FilterMask.PASS_THROUGH), type);
        a.flushReceived();
        check(out, "signed chat", 1, a.received(chat).size());

        a.clearReceived();
        FilterMask mask = new FilterMask(6);
        mask.setFiltered(2);
        listener.sendPlayerChatMessage(message(b.uuid(), "masked", null, mask), type);
        a.flushReceived();
        check(out, "partial mask", true, a.received(chat).toString().contains("PARTIALLY_FILTERED"));

        a.clearReceived();
        ShimBlockComponentsProbe.call(listener, "sendDisguisedChatMessage", Component.literal("plain"), type);
        a.flushReceived();
        check(out, "disguised chat", 1, a.received(disguised).size());

        // 플러그인이 직접 만든 서명 채팅 패킷
        a.clearReceived();
        var m = message(b.uuid(), "packet", null, FilterMask.FULLY_FILTERED);
        listener.send(new ClientboundPlayerChatPacket(0, b.uuid(), 0, null, new SignedMessageBody.Packed("packet", m.signedBody().timeStamp(), 7L,
                new LastSeenMessages.Packed(List.of(new MessageSignature.Packed(signature(4))))), Component.literal("shown"), FilterMask.FULLY_FILTERED, type));
        a.flushReceived();
        String sent = a.received(chat).toString();
        check(out, "own chat packet", true, sent.contains("packet") && sent.contains("FULLY_FILTERED"));

        // 접속 안 한 이와 숨긴 이의 채팅은 서명 없는 채팅으로
        a.clearReceived();
        listener.sendPlayerChatMessage(message(UUID.randomUUID(), "stranger", null, FilterMask.PASS_THROUGH), type);
        CraftPlayer pa = (CraftPlayer) Bukkit.getPlayer(a.uuid());
        check(out, "sees the other", true, pa.canSeePlayer(b.uuid()));
        a.player().hideEntity(null, b.player());
        check(out, "does not see the other", false, pa.canSeePlayer(b.uuid()));
        listener.sendPlayerChatMessage(message(b.uuid(), "hidden", null, FilterMask.PASS_THROUGH), type);
        a.flushReceived();
        check(out, "signed chat from unseen players", 0, a.received(chat).size());
        check(out, "disguised chat from unseen players", 2, a.received(disguised).size());
        a.player().showEntity(null, b.player());
        check(out, "stranger", false, pa.canSeePlayer(UUID.randomUUID()));
    }
}
