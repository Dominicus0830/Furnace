// Paper WorldBorderCenterChangeEvent: 경계 중심이 바뀌기 직전. 새 중심을 바꾸거나 취소할 수 있다(Furnace 서버 설정자에서 불린다).
package io.papermc.paper.event.world.border;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

public class WorldBorderCenterChangeEvent extends WorldBorderEvent implements Cancellable {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final Location oldCenter;
    private Location newCenter;
    private boolean cancelled;

    public WorldBorderCenterChangeEvent(World world, WorldBorder worldBorder, Location oldCenter, Location newCenter) {
        super(world, worldBorder);
        this.oldCenter = oldCenter;
        this.newCenter = newCenter;
    }

    public Location getOldCenter() { return oldCenter; }

    public Location getNewCenter() { return newCenter; }

    public void setNewCenter(Location newCenter) { this.newCenter = newCenter; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }
}
