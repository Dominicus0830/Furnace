// 살아 있는 엔티티(플레이어 포함)의 상태 효과가 걸리거나 바뀌거나 지워지기 직전에(Paper EntityPotionEffectEvent) 그 엔티티의 소유 스레드에서 불린다.
// 취소하면 그 변경이 없던 일이 된다. 이미 같은 종류가 있을 때 override 를 바꾸면 새 값으로 덮을지를 플러그인이 정한다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.MobEffect;
import org.domi.furnace.api.event.Cancellable;

public final class EntityPotionEffectEvent extends EntityEvent implements Cancellable {

    /** 무엇 때문에 바뀌는가(Paper EntityPotionEffectEvent.Cause 와 같은 이름·순서). */
    public enum Cause {
        AREA_EFFECT_CLOUD, ARROW, ATTACK, AXOLOTL, BEACON, COMMAND, CONDUIT, CONVERSION, DEATH, DOLPHIN, EXPIRATION, FOOD, ILLUSION, MILK,
        PATROL_CAPTAIN, PLUGIN, POTION_DRINK, POTION_SPLASH, SPIDER_SPAWN, TOTEM, TURTLE_HELMET, UNKNOWN, VILLAGER_TRADE, WARDEN, WITHER_ROSE
    }

    /** 어떤 변경인가: 새로 걸림, 같은 종류 갱신, 전부 지우기(우유·죽음·/effect clear)로 지움, 하나 지움(끝남 포함). */
    public enum Action { ADDED, CHANGED, CLEARED, REMOVED }

    private final MobEffect oldEffect;
    private final MobEffect newEffect;
    private final Cause cause;
    private final Action action;
    private boolean override;
    private boolean cancelled;

    public EntityPotionEffectEvent(Entity entity, MobEffect oldEffect, MobEffect newEffect, Cause cause, Action action, boolean override) {
        super(entity);
        if (oldEffect == null && newEffect == null) throw new IllegalStateException("Old and new potion effect are both null");
        this.oldEffect = oldEffect;
        this.newEffect = newEffect;
        this.cause = cause;
        this.action = action;
        this.override = override;
    }

    /** 바뀌기 전 효과(새로 걸리면 null). */
    public MobEffect oldEffect() { return oldEffect; }

    /** 바뀐 뒤 효과(지워지면 null). */
    public MobEffect newEffect() { return newEffect; }

    public Cause cause() { return cause; }

    public Action action() { return action; }

    /** 바뀌는 효과 종류 키. */
    public String modifiedType() { return oldEffect == null ? newEffect.type() : oldEffect.type(); }

    /** 이미 같은 종류가 있을 때 새 값으로 덮는가. 처음 값은 바닐라 규칙(더 세거나 더 긴 쪽)의 결과다. */
    public boolean override() { return override; }

    public void override(boolean override) { this.override = override; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
