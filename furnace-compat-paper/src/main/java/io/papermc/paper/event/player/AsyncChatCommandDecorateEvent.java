package io.papermc.paper.event.player;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/**
 * 서명 명령 인자(/say·/me·/msg 등의 메시지 인자) 꾸밈(Paper 1.21.1 과 같다).
 *
 * <p>Furnace 와 다른 점: 서버가 아직 명령 인자를 꾸미지 않아 불리지 않는다.
 */
public class AsyncChatCommandDecorateEvent extends AsyncChatDecorateEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    public AsyncChatCommandDecorateEvent(Player player, Component originalMessage) { super(player, originalMessage); }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }
}
