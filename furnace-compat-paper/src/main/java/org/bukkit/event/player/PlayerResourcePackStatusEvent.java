package org.bukkit.event.player;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/** 플레이어가 리소스 팩 요청에 응답했다(Paper 1.21.1 과 같은 모양 — 응답마다, 중간 상태 포함). */
public class PlayerResourcePackStatusEvent extends PlayerEvent {
    private static final HandlerList handlers = new HandlerList();
    private final UUID id;
    private final Status status;

    public PlayerResourcePackStatusEvent(Player who, UUID id, Status resourcePackStatus) {
        super(who);
        this.id = id;
        this.status = resourcePackStatus;
    }

    /** Paper: 늘 null(옛 API). */
    @Deprecated
    public String getHash() { return null; }

    public UUID getID() { return id; }

    public Status getStatus() { return status; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    /** 바닐라 ServerboundResourcePackPacket.Action 과 같은 순서. */
    public enum Status {
        SUCCESSFULLY_LOADED,
        DECLINED,
        FAILED_DOWNLOAD,
        ACCEPTED,
        DOWNLOADED,
        INVALID_URL,
        FAILED_RELOAD,
        DISCARDED
    }
}
