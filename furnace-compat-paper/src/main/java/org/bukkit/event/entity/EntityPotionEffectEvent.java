package org.bukkit.event.entity;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * 살아 있는 엔티티의 상태 효과가 걸리거나 바뀌거나 지워지기 직전(Paper 1.21.1 과 같다). 취소하면 그 변경이 없던 일이 된다.
 * 이미 같은 종류가 있을 때 {@link #setOverride} 로 새 값으로 덮을지를 정한다.
 */
public class EntityPotionEffectEvent extends EntityEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    private boolean cancel;
    private final PotionEffect oldEffect;
    private final PotionEffect newEffect;
    private final Cause cause;
    private final Action action;
    private boolean override;

    public EntityPotionEffectEvent(LivingEntity livingEntity, PotionEffect oldEffect, PotionEffect newEffect, Cause cause, Action action, boolean override) {
        super(livingEntity);
        this.oldEffect = oldEffect;
        this.newEffect = newEffect;
        this.cause = cause;
        this.action = action;
        this.override = override;
    }

    /** 바뀌기 전 효과(새로 걸리면 null). */
    public PotionEffect getOldEffect() { return oldEffect; }

    /** 바뀐 뒤 효과(지워지면 null). */
    public PotionEffect getNewEffect() { return newEffect; }

    public Cause getCause() { return cause; }

    public Action getAction() { return action; }

    /** 바뀌는 효과 종류. */
    public PotionEffectType getModifiedType() {
        if (oldEffect == null) return newEffect == null ? null : newEffect.getType();
        return oldEffect.getType();
    }

    /** 이미 같은 종류가 있을 때 새 값으로 덮는가. */
    public boolean isOverride() { return override; }

    public void setOverride(boolean override) { this.override = override; }

    @Override
    public boolean isCancelled() { return cancel; }

    @Override
    public void setCancelled(boolean cancel) { this.cancel = cancel; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    /** 변경 종류. */
    public enum Action {
        /** 새로 걸렸다. */
        ADDED,
        /** 같은 종류가 바뀌었다. */
        CHANGED,
        /** 전부 지우기로 지워졌다. */
        CLEARED,
        /** 하나가 지워졌다(끝남 포함). */
        REMOVED
    }

    /** 변경 원인. */
    public enum Cause {
        AREA_EFFECT_CLOUD,
        ARROW,
        ATTACK,
        AXOLOTL,
        BEACON,
        COMMAND,
        CONDUIT,
        CONVERSION,
        DEATH,
        DOLPHIN,
        EXPIRATION,
        FOOD,
        ILLUSION,
        MILK,
        /** Paper 1.21.1 에서 쓰이지 않는다. */
        @Deprecated
        PATROL_CAPTAIN,
        PLUGIN,
        POTION_DRINK,
        POTION_SPLASH,
        SPIDER_SPAWN,
        TOTEM,
        TURTLE_HELMET,
        UNKNOWN,
        VILLAGER_TRADE,
        WARDEN,
        WITHER_ROSE
    }
}
