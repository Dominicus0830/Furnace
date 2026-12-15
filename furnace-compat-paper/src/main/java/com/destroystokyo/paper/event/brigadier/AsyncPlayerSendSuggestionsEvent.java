package com.destroystokyo.paper.event.brigadier;

import com.mojang.brigadier.suggestion.Suggestions;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * 클라이언트에 명령 자동완성 응답을 보내기 직전에 불린다(Paper). 응답이 비면 취소된 채로 불리고, 후보를 바꾸면 바꾼 목록이 나간다.
 * 비동기 여부는 부르는 스레드가 전역(메인) 스레드가 아닌지로 정한다.
 */
public class AsyncPlayerSendSuggestionsEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private boolean cancelled = false;
    private Suggestions suggestions;
    private final String buffer;

    public AsyncPlayerSendSuggestionsEvent(Player player, Suggestions suggestions, String buffer) {
        super(player, !org.bukkit.Bukkit.isPrimaryThread());
        this.suggestions = suggestions;
        this.buffer = buffer;
    }

    /** 클라이언트가 보낸 명령 줄. */
    public String getBuffer() { return buffer; }

    public Suggestions getSuggestions() { return suggestions; }

    public void setSuggestions(Suggestions suggestions) { this.suggestions = suggestions; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }
}
