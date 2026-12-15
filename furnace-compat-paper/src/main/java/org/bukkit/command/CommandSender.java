package org.bukkit.command;

import java.util.UUID;
import net.kyori.adventure.audience.MessageType;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.bukkit.Server;
import org.bukkit.permissions.Permissible;

/** Paper 처럼 Adventure {@link net.kyori.adventure.audience.Audience} 다 — 컴포넌트 메시지·액션바·제목·소리는 구현(플레이어·콘솔)이 받는다. */
public interface CommandSender extends net.kyori.adventure.audience.Audience, Permissible {

    void sendMessage(String message);

    void sendMessage(String... messages);

    /** Paper·Spigot: 보낸 이 UUID 는 무시하고 글만 보낸다(Paper 구현이 모두 그렇다). Paper 에서는 추상 — 옛 구현도 돌게 기본 몸을 둔다. */
    default void sendMessage(java.util.UUID sender, String message) { sendMessage(message); }

    default void sendMessage(java.util.UUID sender, String... messages) { sendMessage(messages); }

    Server getServer();

    String getName();

    /** Paper name(): 보내는 이 이름 글. Paper 에서는 추상 — 기본은 {@link #getName()} 그대로(콘솔·명령 블록과 같다). */
    default net.kyori.adventure.text.Component name() { return net.kyori.adventure.text.Component.text(getName()); }

    /** Paper 기본 몸: 컴포넌트를 § 글로 바꿔 {@link #sendMessage(String)} 로(플레이어·콘솔은 덮어써 서식 그대로 보낸다). */
    @Override
    @SuppressWarnings("deprecation")
    default void sendMessage(net.kyori.adventure.identity.Identity source, net.kyori.adventure.text.Component message,
                             net.kyori.adventure.audience.MessageType type) {
        sendMessage(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(message));
    }

    /** Paper sendRichMessage: MiniMessage 글을 풀어 보낸다. */
    default void sendRichMessage(String message) {
        sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(message));
    }

    default void sendRichMessage(String message, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... resolvers) {
        sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(message, resolvers));
    }

    /** Paper sendPlainMessage: 서식 없는 글 그대로. */
    default void sendPlainMessage(String message) { sendMessage(net.kyori.adventure.text.Component.text(message)); }

    /** Spigot 채팅 컴포넌트 보내기(Paper 1.21.1 CommandSender.Spigot). 기본 몸은 Paper 처럼 UnsupportedOperationException. */
    class Spigot {

        @Deprecated
        public void sendMessage(net.md_5.bungee.api.chat.BaseComponent component) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        public void sendMessage(net.md_5.bungee.api.chat.BaseComponent... components) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        public void sendMessage(java.util.UUID sender, net.md_5.bungee.api.chat.BaseComponent component) { throw new UnsupportedOperationException("Not supported yet."); }

        @Deprecated
        public void sendMessage(java.util.UUID sender, net.md_5.bungee.api.chat.BaseComponent... components) { throw new UnsupportedOperationException("Not supported yet."); }
    }

    /**
     * Paper 의 서버 쪽 보내는 이(콘솔·명령 블록 — CraftBukkit ServerCommandSender)처럼 컴포넌트를 옛 § 글로 바꿔 sendMessage(String) 로 보낸다.
     * 엔티티·플레이어는 덮어쓴다.
     */
    default Spigot spigot() { return org.domi.furnace.compat.paper.BungeeChat.legacySpigot(this); }

    /**
     * Sends the component to the sender
     *
     * <p>If this sender does not support sending full components then
     * the component will be sent as legacy text.</p>
     *
     * @param component the component to send
     * @deprecated use {@link #sendMessage(Identity, Component, MessageType)} instead
     */
    @Deprecated
    default void sendMessage(@NotNull net.md_5.bungee.api.chat.BaseComponent component) {
        this.sendMessage(component.toLegacyText());
    }

    /**
     * Sends an array of components as a single message to the sender
     *
     * <p>If this sender does not support sending full components then
     * the components will be sent as legacy text.</p>
     *
     * @param components the components to send
     * @deprecated use {@link #sendMessage(Identity, Component, MessageType)} instead
     */
    @Deprecated
    default void sendMessage(@NotNull net.md_5.bungee.api.chat.BaseComponent... components) {
        this.sendMessage(new net.md_5.bungee.api.chat.TextComponent(components).toLegacyText());
    }
}
