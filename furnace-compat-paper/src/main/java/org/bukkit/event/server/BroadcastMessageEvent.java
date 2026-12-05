package org.bukkit.event.server;

import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/** Paper 1.21.1: 서버 전체 알림(Server#broadcast) 직전. 받는 사람 모음은 고칠 수 있고, 취소하면 아무에게도 가지 않는다. */
public class BroadcastMessageEvent extends ServerEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();
    private Component message;
    private final Set<CommandSender> recipients;
    private boolean cancelled;

    @Deprecated
    public BroadcastMessageEvent(String message, Set<CommandSender> recipients) { this(false, message, recipients); }

    @Deprecated
    public BroadcastMessageEvent(boolean isAsync, String message, Set<CommandSender> recipients) {
        this(isAsync, LegacyComponentSerializer.legacySection().deserialize(message), recipients);
    }

    public BroadcastMessageEvent(Component message, Set<CommandSender> recipients) { this(false, message, recipients); }

    public BroadcastMessageEvent(boolean isAsync, Component message, Set<CommandSender> recipients) {
        super(isAsync);
        this.message = message;
        this.recipients = recipients;
    }

    public Component message() { return message; }

    public void message(Component message) { this.message = message; }

    @Deprecated
    public String getMessage() { return LegacyComponentSerializer.legacySection().serialize(message); }

    @Deprecated
    public void setMessage(String message) { this.message = LegacyComponentSerializer.legacySection().deserialize(message); }

    public Set<CommandSender> getRecipients() { return recipients; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
