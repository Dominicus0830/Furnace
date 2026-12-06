package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/** 생물이 체력을 되찾기 직전(Paper LivingEntity.heal). 취소하면 회복하지 않고, 양을 바꾸면 그만큼 회복한다. */
public class EntityRegainHealthEvent extends EntityEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    private boolean cancelled;
    private double amount;
    private final RegainReason regainReason;
    private final boolean isFastRegen;

    public EntityRegainHealthEvent(Entity entity, double amount, RegainReason regainReason) { this(entity, amount, regainReason, false); }

    public EntityRegainHealthEvent(Entity entity, double amount, RegainReason regainReason, boolean isFastRegen) {
        super(entity);
        this.amount = amount;
        this.regainReason = regainReason;
        this.isFastRegen = isFastRegen;
    }

    /** 포화로 빨리 회복하는 중인가(플레이어 SATIATED). */
    public boolean isFastRegen() { return isFastRegen; }

    public double getAmount() { return amount; }

    public void setAmount(double amount) { this.amount = amount; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { cancelled = cancel; }

    public RegainReason getRegainReason() { return regainReason; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    /** 회복 까닭. */
    public enum RegainReason {
        REGEN,
        SATIATED,
        EATING,
        ENDER_CRYSTAL,
        MAGIC,
        MAGIC_REGEN,
        WITHER_SPAWN,
        WITHER,
        CUSTOM
    }
}
