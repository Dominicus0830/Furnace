// 채팅 다리 구현: 뒷단계·꾸밈 훅을 들고(서버마다 하나), 서명 메시지·위장 채팅을 한 사람에게 보낸다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.internal.ChatInternals;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.chat.ChatType;
import org.domi.furnace.server.chat.PlayerChatMessage;

public final class ChatInternalsImpl implements ChatInternals {

    private final PluginHost host;
    private volatile Phase phase;
    private volatile Decorator decorator;

    ChatInternalsImpl(PluginHost host) { this.host = host; }

    @Override
    public void phase(Phase phase) { this.phase = phase; }

    @Override
    public java.util.concurrent.CompletableFuture<Signed> commandMessage(org.domi.furnace.api.command.CommandSourceView source, String argument,
                                                                         org.domi.furnace.api.command.VanillaArg.Message message) {
        if (!(message instanceof VanillaArgs.Message m)) throw new IllegalArgumentException("not a message argument read by this server: " + message);
        var src = VanillaArgs.source(host, source);
        if (VanillaArgs.serverThread()) {
            // 서버 스레드(플러그인 명령 본문)에서는 바로 푼다 — 전역에서 끝나는 future 를 전역에서 기다리면 멈춘다
            try (var access = org.domi.furnace.server.world.RegionBorrow.open()) {
                var resolved = org.domi.furnace.server.command.arguments.MessageArgument.resolveChatMessageNow(src, m.message(), argument);
                if (!decoratesCommands()) return java.util.concurrent.CompletableFuture.completedFuture(view(resolved));
                // 꾸밈은 비동기 이벤트라 채팅 실행기에서 돌고 거기서 끝난다(서버 스레드에서 기다려도 풀리게)
                return java.util.concurrent.CompletableFuture.supplyAsync(() -> view(decorateCommand(src.getPlayer(), resolved)),
                        org.domi.furnace.server.chat.ChatChain.executor());
            } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException e) {
                return java.util.concurrent.CompletableFuture.failedFuture(VanillaArgs.error(e));
            }
        }
        return org.domi.furnace.server.command.arguments.MessageArgument.resolveChatMessage(src, m.message(), argument)
                .thenCompose(resolved -> !decoratesCommands() ? java.util.concurrent.CompletableFuture.completedFuture(resolved)
                        : java.util.concurrent.CompletableFuture.supplyAsync(() -> decorateCommand(src.getPlayer(), resolved), org.domi.furnace.server.chat.ChatChain.executor()))
                .thenApply(ChatInternalsImpl::view);
    }

    @Override
    public void decorator(Decorator decorator) { this.decorator = decorator; }

    /** 할 일이 있는 뒷단계가 있는가. */
    public boolean phaseActive() {
        Phase p = phase;
        return p != null && p.active();
    }

    /** 뒷단계를 돌린다(없으면 아무 일도 없다) — Furnace AsyncChatEvent 처리기가 다 끝난 뒤. */
    public void runPhase(org.domi.furnace.api.event.player.AsyncChatEvent event, PlayerChatMessage message) {
        Phase p = phase;
        if (p != null) p.run(event, view(message));
    }

    /** 꾸밈(Paper ChatDecorator 자리). 없으면 받은 그대로. */
    public Text decorate(org.domi.furnace.server.entity.Player player, Text message) {
        Decorator d = decorator;
        if (d == null || !d.active()) return message;
        return d.decorate(host.player(player), message);
    }

    /** 명령의 메시지 인자를 꾸미는 처리기가 있는가. */
    public boolean decoratesCommands() {
        Decorator d = decorator;
        return d != null && d.activeForCommands();
    }

    /** 명령 메시지 꾸밈(Paper MessageArgument 의 ChatDecorator 자리). player 는 명령을 낸 플레이어(아니면 null). */
    public PlayerChatMessage decorateCommand(org.domi.furnace.server.entity.Player player, PlayerChatMessage message) {
        Decorator d = decorator;
        if (d == null) return message;
        return message.withUnsignedContent(d.decorateCommand(player == null ? null : host.player(player), message.decoratedContent()));
    }

    /** 서버 메시지를 다리 보기로. */
    static Signed view(PlayerChatMessage m) {
        return new Signed(m.sender(), m.signedContent(), m.unsignedContent(), m.timeStamp(), m.signedBody().salt(),
                m.signature() == null ? null : m.signature().bytes().clone(), m);
    }

    @Override
    public Object withUnsignedContent(Object handle, Text unsigned) {
        PlayerChatMessage m = (PlayerChatMessage) handle;
        return unsigned == null
                ? new PlayerChatMessage(m.link(), m.signature(), m.signedBody(), null, m.fullyFiltered())
                : m.withUnsignedContent(unsigned);
    }

    @Override
    public void sendSigned(org.domi.furnace.api.entity.Player receiver, Object handle, String chatType, Text name, Text target) {
        PlayerChatMessage m = (PlayerChatMessage) handle;
        var bound = bound(chatType, name, target);
        if (bound == null) {
            raw(receiver, m.decoratedContent());
            return;
        }
        var p = live(receiver);
        if (p != null) host.core().sendChatMessage(p, m, false, bound);
    }

    @Override
    public void sendDisguised(org.domi.furnace.api.entity.Player receiver, Text message, String chatType, Text name, Text target) {
        var bound = bound(chatType, name, target);
        if (bound == null) {
            raw(receiver, message);
            return;
        }
        var p = live(receiver);
        if (p == null || !p.chat().acceptsChatMessages()) return;   // 바닐라 sendChatMessage: 채팅을 모두 보는 설정일 때만
        p.send(new org.domi.furnace.server.net.protocol.play.DisguisedChatPacket(message, bound));
    }

    /** paper:raw 가 레지스트리에 없을 때(Paper 내장 팩이 꺼진 데이터 팩 없는 서버·시험) — 같은 줄(내용 그대로)을 채팅 시스템 메시지로. */
    private void raw(org.domi.furnace.api.entity.Player receiver, Text content) {
        var p = live(receiver);
        if (p != null && p.chat().acceptsChatMessages()) p.sendSystemMessage(content, false);
    }


    private org.domi.furnace.server.entity.Player live(org.domi.furnace.api.entity.Player receiver) {
        return host.core().playerByUuid(receiver.uniqueId());
    }

    /** Paper toHandle: 레지스트리에 없는 채팅 타입이면 getHolderOrThrow 와 같은 예외. paper:raw 가 없을 때만 null(내용 그대로 보냄). */
    static ChatType.Bound bound(String key, Text name, Text target) {
        ChatType type = ChatType.byKey(key);
        if (type == ChatType.PAPER_RAW && !type.registered()) return null;
        if (type == null || !type.registered()) {
            throw new IllegalStateException("Missing key in ResourceKey[minecraft:root / minecraft:chat_type]: ResourceKey[minecraft:chat_type / " + key + "]");
        }
        return new ChatType.Bound(type, name, target);
    }

    @Override
    public org.domi.furnace.api.internal.ChatSigning signing(org.domi.furnace.api.entity.Player player) {
        if (!(player instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a player of this server: " + player);
        return new ChatSigningImpl(host.core(), ph.handle());
    }

    @Override
    public Object message(org.domi.furnace.api.internal.ChatSigning.Message m) { return ChatSigningImpl.message(m); }

    @Override
    public org.domi.furnace.api.internal.ChatSigning.Message describe(Object handle) { return ChatSigningImpl.describe((PlayerChatMessage) handle); }

    @Override
    public void spamExclusions(java.util.function.Supplier<java.util.List<String>> prefixes) { host.core().spamExclusions(prefixes); }
}
