package io.papermc.paper.event.player;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/**
 * 명령의 메시지 인자(/say·/me·/msg·/teammsg, 플러그인 명령의 signedMessage 인자) 꾸밈(Paper 1.21.1 과 같다). 명령을 낸 이가 플레이어가 아니면 player 는 null.
 */
public class AsyncChatCommandDecorateEvent extends AsyncChatDecorateEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();



    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }

    @ApiStatus.Internal
    public AsyncChatCommandDecorateEvent(boolean async, @Nullable Player player, @NotNull Component originalMessage, @NotNull Component result) {
        super(async, player, originalMessage, result);
    }
}
