package io.papermc.paper.chat;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** 채팅 한 줄을 받는 사람마다 만든다(Paper 1.21.1 과 같다). {@link io.papermc.paper.event.player.AbstractChatEvent#renderer(ChatRenderer)}. */
@FunctionalInterface
public interface ChatRenderer {

    Component render(Player source, Component sourceDisplayName, Component message, Audience viewer);

    /** 바닐라 서식 {@code chat.type.text}(이름, 내용). */
    static ChatRenderer defaultRenderer() {
        return new ViewerUnawareImpl.Default((source, sourceDisplayName, message) -> Component.translatable("chat.type.text", sourceDisplayName, message));
    }

    /** 받는 사람과 상관없는 렌더러 — 한 번만 만들어 모두에게 같은 줄을 보낸다. */
    static ChatRenderer viewerUnaware(ViewerUnaware renderer) { return new ViewerUnawareImpl(renderer); }

    /** 기본 렌더러 표시. */
    interface Default extends ChatRenderer, ViewerUnaware {}

    @FunctionalInterface
    interface ViewerUnaware {
        Component render(Player source, Component sourceDisplayName, Component message);
    }
}
