package org.bukkit.event.player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

public class PlayerQuitEvent extends PlayerEvent {

    private String quitMessage;

    private final QuitReason reason;

    public PlayerQuitEvent(Player who, String quitMessage) {
        this(who, quitMessage, QuitReason.DISCONNECTED);
    }

    public PlayerQuitEvent(Player who, String quitMessage, QuitReason reason) {
        super(who);
        this.quitMessage = quitMessage;
        this.reason = reason == null ? QuitReason.DISCONNECTED : reason;
    }

    /** Paper: 같은 메시지의 Component 형 생성자. */
    public PlayerQuitEvent(Player who, @Nullable Component quitMessage, QuitReason reason) {
        this(who, quitMessage == null ? null : LegacyComponentSerializer.legacySection().serialize(quitMessage), reason);
    }

    /** Paper: 연결이 끊긴 이유. */
    public QuitReason getReason() { return reason; }

    public String getQuitMessage() { return quitMessage; }

    public void setQuitMessage(String quitMessage) { this.quitMessage = quitMessage; }

    /** Paper: 같은 메시지의 Component 형(없으면 null). */
    public @Nullable Component quitMessage() { return quitMessage == null ? null : LegacyComponentSerializer.legacySection().deserialize(quitMessage); }

    public void quitMessage(@Nullable Component message) { quitMessage = message == null ? null : LegacyComponentSerializer.legacySection().serialize(message); }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    public enum QuitReason {
        /**
         * The player left on their own behalf.
         * <p>
         * This does not mean they pressed the disconnect button in their client, but rather that the client severed the
         * connection themselves. This may occur if no keep-alive packet is received on their side, among other things.
         */
        DISCONNECTED,

        /**
         * The player was kicked from the server.
         */
        KICKED,

        /**
         * The player has timed out.
         */
        TIMED_OUT,

        /**
         * The player's connection has entered an erroneous state.
         * <p>
         * Reasons for this may include invalid packets, invalid data, and uncaught exceptions in the packet handler,
         * among others.
         */
        ERRONEOUS_STATE,
    }
}
