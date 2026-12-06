package org.bukkit.event.entity;

import org.bukkit.entity.Creeper;
import org.bukkit.entity.LightningStrike;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/** 크리퍼가 충전되거나 풀리기 직전(Paper). 취소하면 충전 상태가 그대로다. */
public class CreeperPowerEvent extends EntityEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    private boolean canceled;
    private final PowerCause cause;
    private LightningStrike bolt;

    public CreeperPowerEvent(Creeper creeper, LightningStrike bolt, PowerCause cause) {
        this(creeper, cause);
        this.bolt = bolt;
    }

    public CreeperPowerEvent(Creeper creeper, PowerCause cause) {
        super(creeper);
        this.cause = cause;
    }

    @Override
    public boolean isCancelled() { return canceled; }

    @Override
    public void setCancelled(boolean cancel) { canceled = cancel; }

    @Override
    public Creeper getEntity() { return (Creeper) entity; }

    /** 맞은 번개(까닭이 LIGHTNING 이 아니면 null). */
    public LightningStrike getLightning() { return bolt; }

    public PowerCause getCause() { return cause; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    /** 충전 까닭. */
    public enum PowerCause {
        /** 번개를 맞음. */
        LIGHTNING,
        /** 플러그인이 충전함. */
        SET_ON,
        /** 플러그인이 충전을 풂. */
        SET_OFF
    }
}
