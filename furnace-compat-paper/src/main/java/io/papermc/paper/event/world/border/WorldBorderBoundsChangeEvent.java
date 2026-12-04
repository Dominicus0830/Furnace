// Paper WorldBorderBoundsChangeEvent: 경계 크기가 바뀌기 직전(즉시 INSTANT_MOVE / 서서히 STARTED_MOVE). 새 크기·시간을 바꾸거나 취소할 수 있다.
package io.papermc.paper.event.world.border;

import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

public class WorldBorderBoundsChangeEvent extends WorldBorderEvent implements Cancellable {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private Type type;
    private final double oldSize;
    private double newSize;
    private long duration;
    private boolean cancelled;

    public WorldBorderBoundsChangeEvent(World world, WorldBorder worldBorder, Type type, double oldSize, double newSize, long duration) {
        super(world, worldBorder);
        this.type = type;
        this.oldSize = oldSize;
        this.newSize = newSize;
        this.duration = duration;
    }

    public Type getType() { return type; }

    public double getOldSize() { return oldSize; }

    public double getNewSize() { return newSize; }

    public void setNewSize(double newSize) { this.newSize = newSize; }

    /** 서서히 바뀔 때의 시간(ms). */
    public long getDuration() { return duration; }

    public void setDuration(long duration) { this.duration = duration; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }

    public enum Type { STARTED_MOVE, INSTANT_MOVE }
}
