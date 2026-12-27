// Paper 채팅 단계(io.papermc.paper.adventure.ChatProcessor·ImprovedChatDecorator 자리).
//
// 서버 채팅 다리(ChatInternals)에 꽂혀 Paper 순서를 지킨다:
//   서명 확인 → AsyncChatDecorateEvent(꾸밈) → Furnace AsyncChatEvent(= 옛 Bukkit AsyncPlayerChatEvent 처리기 전부)
//   → 새 Paper AsyncChatEvent(옛 이벤트 결과를 이어받음) → (처리기가 있으면) 낡은 동기 ChatEvent 를 주 스레드에서 기다림.
// 새 이벤트가 바꾼 취소·내용·렌더러·받는 사람은 Furnace 이벤트에 되돌려 써서 서버가 보낸다. 플레이어·콘솔이 아닌 받는 사람(플러그인 Audience)에게는
// Paper ViewersOutgoingChat 처럼 여기서 서명 메시지 보기로 보낸다.
package org.domi.furnace.compat.paper;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AbstractChatEvent;
import io.papermc.paper.event.player.AsyncChatDecorateEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.event.player.ChatEvent;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.HandlerList;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.internal.ChatInternals;
import org.domi.furnace.api.text.Text;

public final class PaperChat implements ChatInternals.Phase, ChatInternals.Decorator {

    static final PaperChat INSTANCE = new PaperChat();

    /** Paper ChatProcessor.PAPER_RAW — 렌더러가 바뀐 채팅의 채팅 타입(내용만, "%s"). */
    public static final Key PAPER_RAW = Key.key("paper", "raw");

    private PaperChat() {}

    /** 이 서버의 채팅 다리에 꽂는다(여러 번 불러도 같다). 다리가 없는 서버(시험용 가짜)면 아무 일도 없다. */
    public static void install(Furnace server) {
        try {
            var chat = org.domi.furnace.compat.CompatInternals.of(server).chat();
            chat.phase(INSTANCE);
            chat.decorator(INSTANCE);
            chat.spamExclusions(() -> org.spigotmc.SpigotConfig.spamExclusions);
        } catch (UnsupportedOperationException ignored) {
            // 채팅 다리가 없는 서버
        }
    }

    /** Paper canYouHearMe. */
    private static boolean heard(HandlerList list) { return list.getRegisteredListeners().length > 0; }

    @Override
    public boolean active() {
        return heard(AsyncChatEvent.getHandlerList()) || heard(ChatEvent.getHandlerList()) || heard(AsyncChatDecorateEvent.getHandlerList())
                || heard(org.bukkit.event.player.PlayerChatEvent.getHandlerList());
    }

    // ---- 꾸밈 ----

    /** Paper ImprovedChatDecorator: 취소되면 받은 그대로. */
    @Override
    public Text decorate(org.domi.furnace.api.entity.Player player, Text message) {
        if (!heard(AsyncChatDecorateEvent.getHandlerList())) return message;
        var event = new AsyncChatDecorateEvent(true, Compat.player(player), AdventureBridge.component(message), AdventureBridge.component(message));
        return event.callEvent() ? AdventureBridge.textOrEmpty(event.result()) : message;
    }

    @Override
    public boolean activeForCommands() { return heard(io.papermc.paper.event.player.AsyncChatCommandDecorateEvent.getHandlerList()); }

    /** Paper ImprovedChatDecorator 의 명령 쪽: 자기 처리기 목록을 쓰는 하위 이벤트를 부른다. */
    @Override
    public Text decorateCommand(org.domi.furnace.api.entity.Player player, Text message) {
        var event = new io.papermc.paper.event.player.AsyncChatCommandDecorateEvent(true, player == null ? null : Compat.player(player), AdventureBridge.component(message), AdventureBridge.component(message));
        return event.callEvent() ? AdventureBridge.textOrEmpty(event.result()) : message;
    }

    // ---- 새 채팅 이벤트 ----

    @Override
    public void run(org.domi.furnace.api.event.player.AsyncChatEvent f, ChatInternals.Signed signed) {
        boolean async = heard(AsyncChatEvent.getHandlerList());
        boolean sync = heard(ChatEvent.getHandlerList());
        if (heard(org.bukkit.event.player.PlayerChatEvent.getHandlerList())) legacySync(f);
        if (!async && !sync) return;
        CraftPlayer player = (CraftPlayer) Compat.player(f.player());
        View view = new View(signed, signed.handle());
        Component original = AdventureBridge.component(signed.unsignedContent() != null ? signed.unsignedContent() : Text.text(signed.signedContent()));
        ChatRenderer renderer = f.renderer() == null ? ChatRenderer.defaultRenderer() : paperRenderer(f.renderer());
        Component message = AdventureBridge.component(f.message());
        Set<UUID> before = new HashSet<>();
        Set<Audience> viewers = new LinkedHashSet<>();
        for (var p : f.recipientsTouched() ? f.recipients() : Furnace.server().onlinePlayers()) {
            before.add(p.uniqueId());
            viewers.add(Compat.player(p));
        }
        viewers.add(Bukkit.getConsoleSender());

        AbstractChatEvent result = new AsyncChatEvent(true, player, viewers, renderer, message, original, view);
        result.setCancelled(f.isCancelled());   // 옛 이벤트의 취소 상태를 이어받는다
        if (async) Bukkit.getPluginManager().callEvent(result);
        if (sync) {   // Paper: 낡은 동기 ChatEvent 는 주 스레드에서, 채팅은 그 결과를 기다린다
            AbstractChatEvent a = result;
            ChatEvent se = new ChatEvent(player, a.viewers(), a.renderer(), a.message(), original, view);
            se.setCancelled(a.isCancelled());
            Furnace.server().scheduler().global().execute(PrimaryThread.marked(() -> Bukkit.getPluginManager().callEvent(se))).join();
            result = se;
        }

        f.setCancelled(result.isCancelled());
        if (!result.message().equals(message)) f.message(AdventureBridge.textOrEmpty(result.message()));
        if (result.renderer() != renderer) f.renderer(result.renderer() instanceof ChatRenderer.Default ? null : furnaceRenderer(result.renderer()));
        Set<UUID> after = new HashSet<>();
        Set<Audience> foreign = new LinkedHashSet<>();
        for (Audience a : result.viewers()) {
            if (a instanceof CraftPlayer c) after.add(c.getUniqueId());
            else if (!(a instanceof ConsoleCommandSender)) foreign.add(a);
        }
        if (!after.equals(before)) {
            var recipients = f.recipients();
            recipients.clear();
            for (var p : Furnace.server().onlinePlayers()) if (after.contains(p.uniqueId())) recipients.add(p);
        }
        if (!result.isCancelled() && !foreign.isEmpty()) sendForeign(player, result, f.renderer() != null, foreign, view);
    }

    /**
     * Paper ChatProcessor: 낡은 동기 PlayerChatEvent 처리기가 있으면 옛 비동기 이벤트 결과(내용·서식·받는 사람·취소)로 만들어 주 스레드(전역)에서 내고
     * 기다린 뒤, 그 결과가 새 채팅 이벤트의 입력이 된다. Furnace·Paper 플러그인이 정한 렌더러는 옛 서식이 없으니 기본 서식으로 보이고,
     * 처리기가 서식을 안 바꾸면 그 렌더러가 남는다.
     */
    @SuppressWarnings("deprecation")
    private static void legacySync(org.domi.furnace.api.event.player.AsyncChatEvent f) {
        String known = Mappings.legacyFormat(f);
        String format = known == null ? Mappings.DEFAULT_LEGACY_FORMAT : known;
        String message = Compat.legacy(f.message());
        var se = new org.bukkit.event.player.PlayerChatEvent(Compat.player(f.player()), message, format, Mappings.chatRecipients(f));
        se.setCancelled(f.isCancelled());
        Furnace.server().scheduler().global().execute(PrimaryThread.marked(() -> Bukkit.getPluginManager().callEvent(se))).join();
        f.setCancelled(se.isCancelled());
        if (!se.getMessage().equals(message)) Mappings.pushChatMessage(f, se.getMessage());
        if (!se.getFormat().equals(format)) Mappings.applyLegacyFormat(f, se.getFormat());
    }

    /** Paper ViewersOutgoingChat: 플레이어·콘솔이 아닌 받는 사람에게 서명 메시지 보기(렌더러가 바뀌면 그 줄을 서명 안 된 내용으로, 채팅 타입 paper:raw). */
    private static void sendForeign(CraftPlayer player, AbstractChatEvent e, boolean formatChanged, Set<Audience> foreign, View view) {
        Component displayName = player.displayName();
        var type = formatChanged ? net.kyori.adventure.chat.ChatType.chatType(PAPER_RAW) : net.kyori.adventure.chat.ChatType.CHAT;
        var bound = type.bind(displayName);
        boolean messageChanged = !e.message().equals(e.originalMessage());
        for (Audience a : foreign) {
            View v = formatChanged ? view.withUnsigned(e.renderer().render(player, displayName, e.message(), a))
                    : messageChanged ? view.withUnsigned(e.message()) : view;
            a.sendMessage(v, bound);
        }
    }

    /** Furnace 렌더러를 Paper 렌더러로(옛 이벤트 서식이나 Furnace 플러그인이 정한 것). */
    private static ChatRenderer paperRenderer(org.domi.furnace.api.event.player.ChatRenderer r) {
        return (source, name, message, viewer) -> AdventureBridge.component(
                r.render(((CraftPlayer) source).furnaceHandle(), AdventureBridge.textOrEmpty(name), AdventureBridge.textOrEmpty(message), furnaceViewer(viewer)));
    }

    /** Paper 렌더러를 Furnace 렌더러로 — 서버가 받는 사람마다(콘솔 로그 한 번 포함) 부른다. */
    private static org.domi.furnace.api.event.player.ChatRenderer furnaceRenderer(ChatRenderer r) {
        return (source, name, message, viewer) -> AdventureBridge.textOrEmpty(
                r.render(Compat.player(source), AdventureBridge.component(name), AdventureBridge.component(message), bukkitViewer(viewer)));
    }

    private static org.domi.furnace.api.audience.Audience furnaceViewer(Audience viewer) {
        return viewer instanceof CraftPlayer c ? c.furnaceHandle() : Furnace.server().console();
    }

    private static Audience bukkitViewer(org.domi.furnace.api.audience.Audience viewer) {
        return viewer instanceof org.domi.furnace.api.entity.Player p ? Compat.player(p) : Bukkit.getConsoleSender();
    }

    /**
     * Paper PlayerChatMessage.AdventureView 자리: 서버 채팅 메시지의 Adventure 보기. CraftPlayer.sendMessage(SignedMessage, ChatType.Bound) 에 넘기면
     * 서명 메시지 그대로 간다.
     */
    /** 서명 정보의 Adventure 보기(Paper PlayerChatMessage#adventureView). */
    public static SignedMessage adventureView(ChatInternals.Signed signed) { return new View(signed, signed.handle()); }

    public static final class View implements SignedMessage {
        private final ChatInternals.Signed signed;
        private final Object handle;
        private final Component unsigned;

        View(ChatInternals.Signed signed, Object handle) {
            this(signed, handle, signed.unsignedContent() == null ? null : AdventureBridge.component(signed.unsignedContent()));
        }

        private View(ChatInternals.Signed signed, Object handle, Component unsigned) {
            this.signed = signed;
            this.handle = handle;
            this.unsigned = unsigned;
        }

        /** 서명 안 된 내용만 바꾼 보기(원문과 같으면 서명 안 된 내용 없음). */
        View withUnsigned(Component content) {
            Object h = org.domi.furnace.compat.CompatInternals.get().chat().withUnsignedContent(handle, AdventureBridge.textOrEmpty(content));
            Text t = AdventureBridge.textOrEmpty(content);
            boolean same = t.toJson().equals(Text.text(signed.signedContent()).toJson());
            return new View(signed, h, same ? null : content);
        }

        /** 서버 안쪽 메시지(채팅 다리 sendSigned 에 넘긴다). */
        public Object handle() { return handle; }

        @Override
        public Instant timestamp() { return signed.timestamp(); }

        @Override
        public long salt() { return signed.salt(); }

        @Override
        public Signature signature() {
            byte[] b = signed.signature();
            return b == null ? null : SignedMessage.signature(b.clone());
        }

        @Override
        public Component unsignedContent() { return unsigned; }

        @Override
        public String message() { return signed.signedContent(); }

        @Override
        public Identity identity() {
            return signed.sender().equals(new UUID(0L, 0L)) ? Identity.nil() : Identity.identity(signed.sender());
        }
    }
}
