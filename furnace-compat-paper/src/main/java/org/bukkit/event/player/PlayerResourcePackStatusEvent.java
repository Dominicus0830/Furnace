package org.bukkit.event.player;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/** 플레이어가 리소스 팩 요청에 응답했다(Paper 1.21.1 과 같은 모양 — 응답마다, 중간 상태 포함). */
public class PlayerResourcePackStatusEvent extends PlayerEvent {
    private static final HandlerList handlers = new HandlerList();

    private final Status status;



    @Deprecated
    /**
     * @deprecated Hash does not seem to ever be set
     */
    public String getHash() {
        return this.hash;
    }



    public Status getStatus() { return status; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    /** 바닐라 ServerboundResourcePackPacket.Action 과 같은 순서. */
    public enum Status {
        /**
         * The resource pack has been successfully downloaded and applied to the
         * client.
         */
        SUCCESSFULLY_LOADED,
        /**
         * The client refused to accept the resource pack.
         */
        DECLINED,
        /**
         * The client accepted the pack, but download failed.
         */
        FAILED_DOWNLOAD,
        /**
         * The client accepted the pack and is beginning a download of it.
         */
        ACCEPTED
    }

    @Deprecated
    private final String hash;

    public PlayerResourcePackStatusEvent(@NotNull final Player who, @NotNull Status resourcePackStatus) {
        super(who);
        this.hash = null; // Paper
        this.status = resourcePackStatus;
    }

    @Deprecated // Paper
    public PlayerResourcePackStatusEvent(final Player who, Status resourcePackStatus, String hash) {
        super(who);
        this.hash = hash; // Paper
        this.status = resourcePackStatus;
    }
}
