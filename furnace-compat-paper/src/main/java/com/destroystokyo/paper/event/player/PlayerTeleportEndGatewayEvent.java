package com.destroystokyo.paper.event.player;

import org.bukkit.Location;
import org.bukkit.block.EndGateway;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * Fired when a teleport is triggered for an End Gateway
 */
public class PlayerTeleportEndGatewayEvent extends PlayerTeleportEvent {

    private final EndGateway gateway;

    @ApiStatus.Internal
    public PlayerTeleportEndGatewayEvent(final Player player, final Location from, final Location to, final EndGateway gateway) {
        super(player, from, to, PlayerTeleportEvent.TeleportCause.END_GATEWAY);
        this.gateway = gateway;
    }

    /**
     * The gateway triggering the teleport
     *
     * @return EndGateway used
     */
    public EndGateway getGateway() {
        return this.gateway;
    }

    /** 엔드 관문 이동은 도착 칸을 처리기가 못 바꾼다(Furnace 관문 이벤트는 취소만 받는다). */
    @Override
    public void setTo(final Location to) {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("PlayerTeleportEndGatewayEvent#setTo", "the end gateway teleport can only be cancelled");
    }
}
