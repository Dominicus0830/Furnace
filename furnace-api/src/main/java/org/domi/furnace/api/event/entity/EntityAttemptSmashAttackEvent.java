// 철퇴로 때린 뒤 내려찍기 효과를 낼지 정할 때 불린다(Paper EntityAttemptSmashAttackEvent).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.item.ItemStack;

public final class EntityAttemptSmashAttackEvent extends EntityEvent {

    public enum Result { DEFAULT, ALLOW, DENY }

    private final Entity target;
    private final ItemStack weapon;
    private final boolean originalResult;
    private Result result = Result.DEFAULT;

    public EntityAttemptSmashAttackEvent(Entity attacker, Entity target, ItemStack weapon, boolean originalResult) {
        super(attacker);
        this.target = target;
        this.weapon = weapon;
        this.originalResult = originalResult;
    }

    public Entity target() { return target; }

    public ItemStack weapon() { return weapon; }

    /** 바닐라 조건(낙하 거리·겉날개)으로 본 결과. */
    public boolean originalResult() { return originalResult; }

    public Result result() { return result; }

    public void result(Result result) { this.result = java.util.Objects.requireNonNull(result); }

    public boolean allowed() { return result == Result.ALLOW || originalResult && result == Result.DEFAULT; }
}
