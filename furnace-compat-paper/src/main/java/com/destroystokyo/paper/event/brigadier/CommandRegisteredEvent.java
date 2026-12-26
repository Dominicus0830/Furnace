package com.destroystokyo.paper.event.brigadier;

import com.destroystokyo.paper.brigadier.BukkitBrigadierCommand;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import org.bukkit.Warning;
import org.bukkit.command.Command;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.server.ServerEvent;

/**
 * Paper 1.21.1 API: Bukkit 명령을 Brigadier 트리에 넣을 때 부르던 옛 이벤트.
 * Paper 1.21.1 은 Bukkit 명령을 바로 디스패처에 넣으므로(BukkitCommandNode) 이 이벤트를 부르는 곳이 없다 — Furnace 도 부르지 않는다.
 * 구독(@EventHandler)은 그대로 받는다(cloud·commodore 옛 경로가 클래스가 있는지만 보고 구독한다).
 */
@Deprecated(since = "1.20.6")
@Warning(reason = "This event has been superseded by the Commands API and will be removed in a future release. Listen to LifecycleEvents.COMMANDS instead.", value = true)
public class CommandRegisteredEvent<S extends com.destroystokyo.paper.brigadier.BukkitBrigadierCommandSource> extends ServerEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();
    private final String commandLabel;
    private final Command command;
    private final BukkitBrigadierCommand<S> brigadierCommand;
    private final RootCommandNode<S> root;
    private final ArgumentCommandNode<S, String> defaultArgs;
    private LiteralCommandNode<S> literal;
    private boolean rawCommand = false;
    private boolean cancelled = false;

    public CommandRegisteredEvent(String commandLabel, BukkitBrigadierCommand<S> brigadierCommand, Command command, RootCommandNode<S> root,
            LiteralCommandNode<S> literal, ArgumentCommandNode<S, String> defaultArgs) {
        this.commandLabel = commandLabel;
        this.brigadierCommand = brigadierCommand;
        this.command = command;
        this.root = root;
        this.literal = literal;
        this.defaultArgs = defaultArgs;
    }

    public String getCommandLabel() { return this.commandLabel; }

    public BukkitBrigadierCommand<S> getBrigadierCommand() { return this.brigadierCommand; }

    public Command getCommand() { return this.command; }

    public RootCommandNode<S> getRoot() { return this.root; }

    public ArgumentCommandNode<S, String> getDefaultArgs() { return this.defaultArgs; }

    public LiteralCommandNode<S> getLiteral() { return this.literal; }

    public void setLiteral(LiteralCommandNode<S> literal) { this.literal = literal; }

    public boolean isRawCommand() { return this.rawCommand; }

    public void setRawCommand(final boolean rawCommand) { this.rawCommand = rawCommand; }

    @Override
    public boolean isCancelled() { return this.cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
