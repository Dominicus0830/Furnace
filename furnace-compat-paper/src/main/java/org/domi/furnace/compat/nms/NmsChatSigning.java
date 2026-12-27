package org.domi.furnace.compat.nms;

import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FilterMask;
import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.chat.LastSeenMessagesValidator;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.MessageSignatureCache;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.chat.RemoteChatSession;
import net.minecraft.network.chat.SignedMessageBody;
import net.minecraft.network.chat.SignedMessageChain;
import net.minecraft.network.chat.SignedMessageLink;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.FutureChain;
import net.minecraft.util.TaskChainer;
import net.minecraft.world.entity.player.ProfilePublicKey;
import org.bukkit.event.player.PlayerKickEvent;
import org.domi.furnace.api.internal.ChatInternals;
import org.domi.furnace.api.internal.ChatSigning;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.nms.link.LinkTarget;

/**
 * 접속의 채팅 서명 상태(설계 docs/compat/player-lifecycle-chat-signing-2026-12-23.md). {@code ServerGamePacketListenerImpl} 의 해독기·본 메시지 검증기·
 * 서명 기억·채팅 사슬 칸은 서버 값({@link ChatSigning})을 보는 하위 클래스다 — 그래서 그 칸을 쓰는 Paper 몸통이 그대로 돈다.
 * 보내기·세션 바꾸기·도배 셈은 서버의 그 일을 부른다(서버 잠금 안에서 한 번에 해야 클라이언트의 서명 기억과 어긋나지 않는다).
 */
public final class NmsChatSigning {

    private NmsChatSigning() {}

    /** 접속 하나의 보기 넷(처리기가 하나 들고 있어 물을 때마다 같은 객체다 — Paper 몸통은 이 객체를 잠근다). 저마다 처음 물을 때 만든다. */
    public static final class Views {
        private final ChatSigning server;
        private final net.minecraft.server.level.ServerPlayer player;
        private Decoder decoder;
        private Validator lastSeen;
        private Cache signatures;
        private Chain chain;
        private RemoteChatSession session;

        public Views(ServerGamePacketListenerImpl listener) {
            this.player = listener.player;
            this.server = chat().signing(listener.player.getBukkitEntity().furnaceHandle());
        }

        private synchronized Decoder decoder() {
            if (decoder == null) decoder = new Decoder(server);
            return decoder;
        }

        private synchronized Validator lastSeen() {
            if (lastSeen == null) lastSeen = new Validator(server);
            return lastSeen;
        }

        private synchronized Cache signatures() {
            if (signatures == null) signatures = new Cache(server);
            return signatures;
        }

        private synchronized Chain chain() {
            if (chain == null) chain = new Chain(server);
            return chain;
        }

        /** 같은 세션이면 같은 객체(키 서명 배열 때문에 레코드 equals 가 배열 동일성을 본다). 플레이어 칸과 같은 세션이면 그 객체다. */
        private synchronized RemoteChatSession session() {
            var now = server.session();
            var announced = NmsServerFields.playerChatSession(player);
            var made = NmsChatSigning.session(now, announced);
            return session = made == announced ? made : NmsChatSigning.session(now, session);
        }
    }

    /** 떨어진 처리기의 채팅 서명 칸(Paper 생성자가 만드는 것과 같다: 서명 없는 해독기·본 메시지 20개·새 서명 기억·새 사슬). */
    public static final class Own {
        final SignedMessageChain.Decoder decoder;
        final LastSeenMessagesValidator lastSeen = new LastSeenMessagesValidator(20);
        final MessageSignatureCache signatures = new MessageSignatureCache(128);
        final FutureChain chain = new FutureChain(java.util.concurrent.ForkJoinPool.commonPool());

        public Own(net.minecraft.server.level.ServerPlayer player) {
            var sender = player.getUUID();
            this.decoder = (signature, body) -> {
                if (org.bukkit.Bukkit.getServer().isEnforcingSecureProfiles()) {
                    throw Decoder.sneaky(new SignedMessageChain.DecodeException(
                            net.minecraft.network.chat.Component.translatable("chat.disabled.missingProfileKey"), false,
                            org.bukkit.event.player.PlayerKickEvent.Cause.UNKNOWN));
                }
                // Paper PlayerChatMessage.unsigned(sender, content)
                return new PlayerChatMessage(new SignedMessageLink(0, sender, new java.util.UUID(0L, 0L)), null,
                        new SignedMessageBody(body.content(), java.time.Instant.now(), 0L, new LastSeenMessages(List.of())), null, FilterMask.PASS_THROUGH, null);
            };
        }
    }

    private static ChatInternals chat() { return org.domi.furnace.compat.CompatInternals.get().chat(); }

    // ------------------------------------------------------------------ 칸(=> 줄)

    public static SignedMessageChain.Decoder decoder(ServerGamePacketListenerImpl self) { return self.compatOwn() ? self.furnaceOwnChat().decoder : self.furnaceChat().decoder(); }

    public static LastSeenMessagesValidator lastSeen(ServerGamePacketListenerImpl self) { return self.compatOwn() ? self.furnaceOwnChat().lastSeen : self.furnaceChat().lastSeen(); }

    public static MessageSignatureCache signatures(ServerGamePacketListenerImpl self) { return self.compatOwn() ? self.furnaceOwnChat().signatures : self.furnaceChat().signatures(); }

    public static FutureChain chain(ServerGamePacketListenerImpl self) { return self.compatOwn() ? self.furnaceOwnChat().chain : self.furnaceChat().chain(); }

    public static RemoteChatSession session(ServerGamePacketListenerImpl self) { return self.compatOwn() ? null : self.furnaceChat().session(); }

    // ------------------------------------------------------------------ 손 몸통이 부르는 것

    /** {@code resetPlayerChatState}. */
    public static void reset(ServerGamePacketListenerImpl self, RemoteChatSession session) { self.furnaceChat().server.resetSession(session(session)); }

    /** {@code updateChatOrder}: 순서의 기준 시각은 서버가 가진다. seen 에는 비교에 쓴 시각을 남긴다(Paper 몸통이 경고에 적는다). */
    public static boolean updateChatOrder(ServerGamePacketListenerImpl self, java.time.Instant time, java.util.concurrent.atomic.AtomicReference<java.time.Instant> seen) {
        if (self.compatOwn()) return !time.isBefore(seen.get()) && set(seen, time);   // 떨어진 처리기: 서버에 물을 접속이 없다
        boolean ok = self.furnaceChat().server.updateChatOrder(time);
        seen.set(self.furnaceChat().server.lastChatTime());
        return ok;
    }

    private static boolean set(java.util.concurrent.atomic.AtomicReference<java.time.Instant> ref, java.time.Instant value) {
        ref.set(value);
        return true;
    }

    /** {@code detectRateSpam}. */
    public static void detectSpam(ServerGamePacketListenerImpl self, String message) { self.furnaceChat().server.detectSpam(message); }

    /** {@code addPendingMessage}. */
    public static void track(ServerGamePacketListenerImpl self, PlayerChatMessage message) { self.furnaceChat().server.track(server(message)); }

    /** {@code sendPlayerChatMessage}. */
    public static void send(ServerGamePacketListenerImpl self, PlayerChatMessage message, ChatType.Bound type) {
        String key = ChatValues.chatTypeKey(type, "ServerGamePacketListenerImpl#sendPlayerChatMessage params");
        self.furnaceChat().server.send(server(message), partial(message.filterMask()), key, Component.furnace(type.name()),
                type.targetName() == null ? null : Component.furnace(type.targetName()));
    }

    // ------------------------------------------------------------------ 값 바꾸기

    private static final ProfilePublicKey.Data NO_KEY = null;

    static RemoteChatSession session(Internals.ChatSession s, RemoteChatSession cached) {
        if (s == null) return null;
        var k = cached == null ? NO_KEY : cached.profilePublicKey().data();
        if (k != null && cached.sessionId().equals(s.sessionId()) && k.expiresAt().equals(s.expiresAt()) && k.key().equals(s.key())) return cached;
        return new RemoteChatSession(s.sessionId(), new ProfilePublicKey(new ProfilePublicKey.Data(s.expiresAt(), s.key(), s.keySignature())));
    }

    static Internals.ChatSession session(RemoteChatSession s) {
        if (s == null) return null;
        var k = s.profilePublicKey().data();
        return new Internals.ChatSession(s.sessionId(), k.expiresAt(), k.key(), k.keySignature());
    }

    private static byte[] bytes(MessageSignature s) { return s == null ? null : s.bytes(); }

    private static MessageSignature signature(byte[] b) { return b == null ? null : new MessageSignature(b); }

    private static List<byte[]> bytes(LastSeenMessages seen) { return seen.entries().stream().map(MessageSignature::bytes).toList(); }

    private static LastSeenMessages seen(List<byte[]> entries) { return new LastSeenMessages(entries.stream().map(MessageSignature::new).toList()); }

    private static ChatSigning.Body body(SignedMessageBody b) { return new ChatSigning.Body(b.content(), b.timeStamp(), b.salt(), bytes(b.lastSeen())); }

    /** NMS 메시지 → 서버 안쪽 메시지. */
    static Object server(PlayerChatMessage m) {
        var link = m.link();
        return chat().message(new ChatSigning.Message(link.index(), link.sender(), link.sessionId(), bytes(m.signature()), body(m.signedBody()),
                m.unsignedContent() == null ? null : Component.furnace(m.unsignedContent()), m.filterMask().isFullyFiltered()));
    }

    /** 서버 안쪽 메시지 → NMS 메시지. */
    static PlayerChatMessage nms(Object handle) {
        var m = chat().describe(handle);
        var b = m.body();
        return new PlayerChatMessage(new SignedMessageLink(m.index(), m.sender(), m.sessionId()), signature(m.signature()),
                new SignedMessageBody(b.content(), b.timestamp(), b.salt(), seen(b.lastSeen())),
                m.unsignedContent() == null ? null : Component.fromFurnace(m.unsignedContent()), m.fullyFiltered() ? FilterMask.FULLY_FILTERED : FilterMask.PASS_THROUGH, null);
    }

    /** 일부만 가린 마스크의 글자 자리, 그 밖에는 null. */
    static BitSet partial(FilterMask mask) {
        if (mask.isEmpty() || mask.isFullyFiltered()) return null;
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            FilterMask.write(buf, mask);
            buf.readVarInt();   // PARTIALLY_FILTERED
            return buf.readBitSet();
        } finally {
            buf.release();
        }
    }

    // ------------------------------------------------------------------ 서버 값을 보는 하위 클래스

    private static final class Decoder implements SignedMessageChain.Decoder {
        private final ChatSigning server;

        Decoder(ChatSigning server) { this.server = server; }

        @Override
        public PlayerChatMessage unpack(MessageSignature signature, SignedMessageBody body) {
            try {
                return nms(server.unpack(bytes(signature), body(body)));
            } catch (ChatSigning.DecodeFailure e) {
                throw sneaky(new SignedMessageChain.DecodeException(Component.fromFurnace(e.reason()), e.disconnect(), kickCause(e.reason())));
            }
        }

        /** 컴파일용 틀에는 throws 절이 없다 — 실행 때의 Paper 인터페이스는 이 예외를 선언한다. */
        @SuppressWarnings("unchecked")
        private static <X extends Throwable> RuntimeException sneaky(Throwable t) throws X { throw (X) t; }

        /** Paper 가 그 실패에 다는 킥 까닭. */
        private static PlayerKickEvent.Cause kickCause(Text reason) {
            String json = reason.toJson();
            if (json.contains("chat.disabled.expiredProfileKey")) return PlayerKickEvent.Cause.EXPIRED_PROFILE_PUBLIC_KEY;
            if (json.contains("multiplayer.disconnect.unsigned_chat")) return PlayerKickEvent.Cause.UNSIGNED_CHAT;
            return PlayerKickEvent.Cause.UNKNOWN;
        }
    }

    private static final class Validator extends LastSeenMessagesValidator {
        private final ChatSigning server;

        Validator(ChatSigning server) {
            super(LastSeenMessages.LAST_SEEN_MESSAGES_MAX_LENGTH);
            this.server = server;
        }

        @Override
        public void addPending(MessageSignature signature) { server.addPending(signature.bytes()); }

        @Override
        public int trackedMessagesCount() { return server.trackedMessages(); }

        @Override
        public boolean applyOffset(int offset) { return server.applyOffset(offset); }

        @Override
        public Optional<LastSeenMessages> applyUpdate(LastSeenMessages.Update update) {
            return Optional.ofNullable(server.applyUpdate(update.offset(), update.acknowledged())).map(NmsChatSigning::seen);
        }
    }

    private static final class Cache extends MessageSignatureCache {
        private final ChatSigning server;

        Cache(ChatSigning server) {
            super(0);   // 값은 서버에
            this.server = server;
        }

        @Override
        public int pack(MessageSignature signature) { return server.packSignature(signature.bytes()); }

        @Override
        public MessageSignature unpack(int id) { return signature(server.unpackSignature(id)); }

        @Override
        public void push(PlayerChatMessage message) { server.remember(body(message.signedBody()), bytes(message.signature())); }
    }

    private static final class Chain extends FutureChain {
        private final ChatSigning server;

        Chain(ChatSigning server) {
            super(Runnable::run);   // 실행기는 서버 사슬의 것
            this.server = server;
        }

        @Override
        public void append(TaskChainer.DelayedTask task) {
            // 앞 일이 끝난 뒤 시작하고, 뒤 일은 이 일이 끝나기를 기다린다
            CompletableFuture<Object> done = new CompletableFuture<>();
            server.append(CompletableFuture.completedFuture(task), t -> {
                try {
                    t.submit(Runnable::run).whenComplete((r, e) -> done.complete(null));
                } catch (Throwable e) {
                    done.complete(null);
                    throw e;
                }
            });
            server.append(done, r -> { });
        }

        @Override
        public void close() { server.close(); }
    }

    // ------------------------------------------------------------------ 연결 줄(7-network.links)

    /** {@code PlayerChatMessage#withUnsignedContent}: 서명한 글과 같은 내용이면 서명 안 된 내용을 두지 않는다(Paper 는 꾸밈 없는 Adventure 글도 글자로 견준다). */
    @LinkTarget(check = "pure")
    public static PlayerChatMessage withUnsignedContent(PlayerChatMessage self, Component content) {
        boolean same = content instanceof io.papermc.paper.adventure.AdventureComponent a
                ? self.signedContent().equals(plain(a.adventure$component()))
                : content.equals(Component.literal(self.signedContent()));
        return new PlayerChatMessage(self.link(), self.signature(), self.signedBody(), same ? null : content, self.filterMask(), self.result());
    }

    /** Paper AdventureCodecs#tryCollapseToString: 자식도 꾸밈도 없는 글이면 그 글자, 아니면 null. */
    private static String plain(net.kyori.adventure.text.Component c) {
        return c instanceof net.kyori.adventure.text.TextComponent t && c.children().isEmpty() && c.style().isEmpty() ? t.content() : null;
    }
}
