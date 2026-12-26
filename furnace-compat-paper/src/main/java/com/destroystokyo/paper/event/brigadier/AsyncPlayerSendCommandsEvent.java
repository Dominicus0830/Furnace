package com.destroystokyo.paper.event.brigadier;

import com.mojang.brigadier.tree.RootCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * 플레이어에게 명령 트리를 보내기 직전에 두 번 불린다(Paper): 먼저 비동기({@link #hasFiredAsync()} 가 false), 이어서 전역 스레드에서 동기(true).
 * {@link #getCommandNode()} 의 루트를 고치면 고친 트리가 클라이언트로 간다.
 */
public class AsyncPlayerSendCommandsEvent<S extends CommandSourceStack> extends PlayerEvent {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final RootCommandNode<S> node;
    private final boolean hasFiredAsync;

    public AsyncPlayerSendCommandsEvent(Player player, RootCommandNode<S> node, boolean hasFiredAsync) {
        super(player, !org.bukkit.Bukkit.isPrimaryThread());
        this.node = node;
        this.hasFiredAsync = hasFiredAsync;
    }

    public RootCommandNode<S> getCommandNode() { return node; }

    /** 비동기 단계를 이미 거쳤는가(두 번째 호출이면 true). */
    public boolean hasFiredAsync() { return hasFiredAsync; }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }
}
