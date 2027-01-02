// 접속 하나의 채팅 서명 상태 다리 구현 — 값은 모두 그 플레이어의 PlayerChatState 에 있다(설계 docs/compat/player-lifecycle-chat-signing-2026-12-23.md).
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.domi.furnace.api.internal.ChatSigning;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.chat.LastSeenMessages;
import org.domi.furnace.server.chat.MessageSignature;
import org.domi.furnace.server.chat.PlayerChatMessage;
import org.domi.furnace.server.chat.PlayerChatState;
import org.domi.furnace.server.chat.ProfilePublicKey;
import org.domi.furnace.server.chat.RemoteChatSession;
import org.domi.furnace.server.chat.SignedMessageBody;
import org.domi.furnace.server.chat.SignedMessageChain;
import org.domi.furnace.server.chat.SignedMessageLink;
import org.domi.furnace.server.entity.Player;

final class ChatSigningImpl implements ChatSigning {

    private final ServerCore core;
    private final Player p;
    private final PlayerChatState chat;
    private volatile boolean closed;

    ChatSigningImpl(ServerCore core, Player p) {
        this.core = core;
        this.p = p;
        this.chat = p.chat();
    }

    // ------------------------------------------------------------------ 값 바꾸기

    static Internals.ChatSession view(RemoteChatSession s) {
        if (s == null) return null;
        var k = s.profilePublicKey().data();
        return new Internals.ChatSession(s.sessionId(), k.expiresAt(), k.key(), k.keySignature().clone());
    }

    private static RemoteChatSession session(Internals.ChatSession s) {
        return new RemoteChatSession(s.sessionId(), new ProfilePublicKey(new ProfilePublicKey.Data(s.expiresAt(), s.key(), s.keySignature().clone())));
    }

    private static MessageSignature signature(byte[] b) { return b == null ? null : new MessageSignature(b.clone()); }

    private static byte[] bytes(MessageSignature s) { return s == null ? null : s.bytes().clone(); }

    private static SignedMessageBody body(Body b) {
        return new SignedMessageBody(b.content(), b.timestamp(), b.salt(), new LastSeenMessages(b.lastSeen().stream().map(ChatSigningImpl::signature).toList()));
    }

    private static List<byte[]> bytes(LastSeenMessages seen) { return seen.entries().stream().map(ChatSigningImpl::bytes).toList(); }

    static PlayerChatMessage message(Message m) {
        return new PlayerChatMessage(new SignedMessageLink(m.index(), m.sender(), m.sessionId()), signature(m.signature()), body(m.body()), m.unsignedContent(), m.fullyFiltered());
    }

    static Message describe(PlayerChatMessage m) {
        var b = m.signedBody();
        return new Message(m.link().index(), m.link().sender(), m.link().sessionId(), bytes(m.signature()),
                new Body(b.content(), b.timeStamp(), b.salt(), bytes(b.lastSeen())), m.unsignedContent(), m.fullyFiltered());
    }

    // ------------------------------------------------------------------ 해독기

    @Override
    public Object unpack(byte[] signature, Body body) throws DecodeFailure {
        var decoder = chat.decoder();
        try {
            var m = decoder.unpack(signature(signature), body(body));
            // chat.strict-order=false: 순서가 어긋난 메시지는 사슬에는 이었지만 버린다
            if (decoder.consumeOutOfOrder()) throw new DecodeFailure(SignedMessageChain.DecodeException.OUT_OF_ORDER_CHAT);
            return m;
        } catch (SignedMessageChain.DecodeException e) {
            throw new DecodeFailure(e.component());
        }
    }

    @Override
    public void breakChain() { chat.decoder().setChainBroken(); }

    // ------------------------------------------------------------------ 본 메시지·서명 기억

    @Override
    public void addPending(byte[] signature) { chat.lastSeen.addPending(signature(signature)); }

    @Override
    public int trackedMessages() { return chat.lastSeen.trackedMessagesCount(); }

    @Override
    public boolean applyOffset(int offset) { return chat.lastSeen.applyOffset(offset); }

    @Override
    public List<byte[]> applyUpdate(int offset, java.util.BitSet acknowledged) {
        return chat.lastSeen.applyUpdate(new LastSeenMessages.Update(offset, acknowledged, (byte) 0)).map(ChatSigningImpl::bytes).orElse(null);
    }

    @Override
    public int packSignature(byte[] signature) { return chat.withSignatures(c -> c.pack(signature(signature))); }

    @Override
    public byte[] unpackSignature(int id) { return chat.withSignatures(c -> bytes(c.unpack(id))); }

    @Override
    public void remember(Body body, byte[] signature) {
        chat.withSignatures(c -> {
            c.push(body(body), signature(signature));
            return null;
        });
    }

    // ------------------------------------------------------------------ 사슬·세션·보내기

    @Override
    public <T> void append(CompletableFuture<T> future, Consumer<T> then) {
        java.util.Objects.requireNonNull(future, "future");
        java.util.Objects.requireNonNull(then, "then");
        chat.chain().appendThen(() -> future.thenAcceptAsync(v -> {
            if (!closed && !p.isDisconnected()) then.accept(v);
        }, org.domi.furnace.server.chat.ChatChain.executor()));
    }

    @Override
    public void close() { closed = true; }

    @Override
    public Internals.ChatSession session() { return view(chat.session()); }

    @Override
    public void resetSession(Internals.ChatSession session) {
        var s = session(session);
        chat.decodeWith(s);
        chat.chain().appendGlobal(core.scheduler().global(), () -> core.announceChatSession(p, s));
    }

    @Override
    public void announceSession(Internals.ChatSession session) { chat.announce(session == null ? null : session(session)); }

    @Override
    public void detectSpam(String message) { core.detectRateSpam(p, message); }

    @Override
    public void send(Object handle, java.util.BitSet mask, String chatType, Text name, Text target) {
        var bound = ChatInternalsImpl.bound(chatType, name, target);
        var m = (PlayerChatMessage) handle;
        if (p.isDisconnected()) return;
        if (bound == null) p.sendSystemMessage(m.decoratedContent(), false);   // paper:raw 가 없는 레지스트리 — 같은 줄을 시스템 메시지로
        else core.sendPlayerChatMessage(p, m, mask, bound);
    }

    @Override
    public void track(Object handle) {
        if (!chat.track((PlayerChatMessage) handle)) core.tooManyPendingChats(p);
    }
}
