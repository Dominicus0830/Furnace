// 번개가 월드에 들어가기 직전에 불린다(Paper LightningStrikeEvent). 취소하면 번개가 생기지 않는다.
// 원인: COMMAND(/summon), CUSTOM(플러그인 API 스폰), SPAWNER, TRIDENT(삼지창 channeling), ENCHANTMENT(그 밖의 마법 부여),
// TRAP(스켈레톤 말 함정), WEATHER(천둥 날씨), UNKNOWN. 번개를 직접 만드는 서버 코드는 원인을 정해 이 이벤트를 먼저 부른다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class LightningStrikeEvent extends EntityEvent implements Cancellable {
    public enum Cause { COMMAND, CUSTOM, SPAWNER, TRIDENT, TRAP, WEATHER, ENCHANTMENT, UNKNOWN }

    private final Cause cause;
    private boolean cancelled;

    public LightningStrikeEvent(Entity lightning, Cause cause) {
        super(lightning);
        this.cause = cause;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public Cause cause() { return cause; }
}
