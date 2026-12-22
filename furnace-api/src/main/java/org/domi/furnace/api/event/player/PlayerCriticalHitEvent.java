// 플레이어가 생물을 근접 공격할 때 치명타인지 정하는 자리. 공격자를 가진 region 스레드에서 피해 이벤트보다 먼저 불린다.
// 처리기가 없으면 바닐라 그대로다(떨어지는 중·땅에 닿지 않음·세게 때림 … 이면 1.5배).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;

public final class PlayerCriticalHitEvent extends PlayerEvent {

    private final Entity target;
    private final boolean vanillaCritical;
    private boolean critical;
    private float multiplier = 1.5F;

    public PlayerCriticalHitEvent(Player player, Entity target, boolean vanillaCritical) {
        super(player);
        this.target = target;
        this.vanillaCritical = vanillaCritical;
        this.critical = vanillaCritical;
    }

    public Entity target() { return target; }

    /** 바닐라 규칙으로는 치명타인가(바꾸기 전 값). */
    public boolean vanillaCritical() { return vanillaCritical; }

    /** 치명타로 칠 것인가. 처음 값은 {@link #vanillaCritical()}. */
    public boolean critical() { return critical; }

    /** 치명타를 끄거나 억지로 낸다. 치명타면 휩쓸기 대신 치명타 소리·입자가 난다(바닐라 규칙). */
    public void setCritical(boolean critical) { this.critical = critical; }

    /** 치명타일 때 무기 피해(마법 부여 몫 제외)에 곱하는 값. 기본 1.5. */
    public float multiplier() { return multiplier; }

    public void setMultiplier(float multiplier) {
        if (!(multiplier >= 0f) || multiplier == Float.POSITIVE_INFINITY) throw new IllegalArgumentException("multiplier must be a finite number of at least 0: " + multiplier);
        this.multiplier = multiplier;
    }
}
