package io.papermc.paper.event.player;

import io.papermc.paper.chat.ChatRenderer;
import java.util.Set;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/** 채팅(비동기, 채팅 실행기 스레드). 옛 AsyncPlayerChatEvent 처리기가 모두 끝난 뒤 불린다(Paper 1.21.1 과 같다). */

public final class AsyncChatEvent extends AbstractChatEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    public AsyncChatEvent(boolean async, Player player, Set<Audience> viewers, ChatRenderer renderer, Component message, Component originalMessage, SignedMessage signedMessage) {
        super(async, player, viewers, renderer, message, originalMessage, signedMessage);
    }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }
}
