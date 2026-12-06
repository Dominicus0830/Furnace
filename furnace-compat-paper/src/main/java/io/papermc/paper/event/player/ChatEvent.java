package io.papermc.paper.event.player;

import io.papermc.paper.chat.ChatRenderer;
import java.util.Set;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/** 채팅의 동기판(낡음, Paper 1.21.1 과 같다): 처리기가 있으면 AsyncChatEvent 뒤에 주 스레드에서 불리고 채팅은 그 결과를 기다린다. */
@Deprecated
public final class ChatEvent extends AbstractChatEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    public ChatEvent(Player player, Set<Audience> viewers, ChatRenderer renderer, Component message, Component originalMessage, SignedMessage signedMessage) {
        super(false, player, viewers, renderer, message, originalMessage, signedMessage);
    }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }
}
