package org.bukkit.event.player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import org.bukkit.event.HandlerList;

public class PlayerJoinEvent extends PlayerEvent {

    private String joinMessage;

    public PlayerJoinEvent(Player playerJoined, String joinMessage) {
        super(playerJoined);
        this.joinMessage = joinMessage;
    }

    /** 입장 메시지(레거시 § 서식 문자열). 없애려면 null. */
    public String getJoinMessage() { return joinMessage; }

    public void setJoinMessage(String joinMessage) { this.joinMessage = joinMessage; }

    /** Paper: 같은 메시지의 Component 형(없으면 null). */
    public @Nullable Component joinMessage() { return joinMessage == null ? null : LegacyComponentSerializer.legacySection().deserialize(joinMessage); }

    public void joinMessage(@Nullable Component message) { joinMessage = message == null ? null : LegacyComponentSerializer.legacySection().serialize(message); }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
