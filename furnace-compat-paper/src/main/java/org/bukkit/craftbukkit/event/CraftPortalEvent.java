package org.bukkit.craftbukkit.event;

import org.bukkit.Location;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;

/** Paper 포털 이벤트의 결과(NMS {@code Entity#callPortalEvent}·{@code ServerPlayer#callPortalEvent} 가 돌려준다): 처리기들이 정한 값의 사본. */
public class CraftPortalEvent {

    private final Location to;
    private final int searchRadius;
    private final int creationRadius;
    private final boolean canCreatePortal;
    private final boolean cancelled;

    public CraftPortalEvent(EntityPortalEvent e) {
        this.to = e.getTo();
        this.searchRadius = e.getSearchRadius();
        this.cancelled = e.isCancelled();
        this.creationRadius = e.getCreationRadius();
        this.canCreatePortal = e.getCanCreatePortal();
    }

    public CraftPortalEvent(PlayerPortalEvent e) {
        this.to = e.getTo();
        this.searchRadius = e.getSearchRadius();
        this.creationRadius = e.getCreationRadius();
        this.canCreatePortal = e.getCanCreatePortal();
        this.cancelled = e.isCancelled();
    }

    public Location getTo() { return to; }

    public int getSearchRadius() { return searchRadius; }

    public int getCreationRadius() { return creationRadius; }

    public boolean getCanCreatePortal() { return canCreatePortal; }

    public boolean isCancelled() { return cancelled; }
}
