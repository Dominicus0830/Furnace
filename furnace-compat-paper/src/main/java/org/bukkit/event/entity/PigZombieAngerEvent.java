package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.entity.PigZombie;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/** 좀비 피글린이 화낼 시간을 정한 직후(Paper). 취소하면 화난 대상을 지운다. */
public class PigZombieAngerEvent extends EntityEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    private boolean canceled;
    private final Entity target;
    private int newAnger;

    public PigZombieAngerEvent(PigZombie pigZombie, Entity target, int newAnger) {
        super(pigZombie);
        this.target = target;
        this.newAnger = newAnger;
    }

    /** 화난 대상(없으면 null). */
    public Entity getTarget() { return target; }

    /** 화낼 틱 수. */
    public int getNewAnger() { return newAnger; }

    public void setNewAnger(int newAnger) { this.newAnger = newAnger; }

    @Override
    public PigZombie getEntity() { return (PigZombie) entity; }

    @Override
    public boolean isCancelled() { return canceled; }

    @Override
    public void setCancelled(boolean cancel) { canceled = cancel; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
