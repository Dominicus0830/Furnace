package org.bukkit.plugin.messaging;

import io.papermc.paper.connection.PlayerConnection; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.NotNull; // api-copy:import
import org.bukkit.entity.Player;

/** 플러그인 채널로 온 메시지를 받는다. Furnace 는 전역 스레드("주 스레드")에서 부른다 — Paper 의 주 스레드와 같은 자리. */
public interface PluginMessageListener {

    void onPluginMessageReceived(String channel, Player player, byte[] message);

    // api-copy:begin m45
    /**
     * A method that will be invoked when a PluginMessageSource sends a plugin
     * message on a registered channel.
     * <p>
     * Called for both joined players and players in the configuration stage.
     *
     * @param channel Channel that the message was sent through.
     * @param connection Source of the message.
     * @param message The raw message that was sent.
     */
    @ApiStatus.Experimental
    default void onPluginMessageReceived(@NotNull String channel, @NotNull PlayerConnection connection, byte @NotNull [] message) {
    }
    // api-copy:end m45
}
