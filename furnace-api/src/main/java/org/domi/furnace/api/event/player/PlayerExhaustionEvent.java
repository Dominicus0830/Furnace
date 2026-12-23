// 움직임, 전투, 회복 같은 까닭으로 플레이어의 허기 소모가 쌓이기 직전에 플레이어를 가진 region 스레드에서 불린다. 양을 바꿀 수 있고, 취소하면 쌓이지 않는다.
// 걷기와 웅크리기는 양이 0 이어도 불린다. 창조와 관전 모드에서는 불리지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerExhaustionEvent extends PlayerEvent implements Cancellable {

    private final Reason reason;
    private float exhaustion;
    private boolean cancelled;

    public PlayerExhaustionEvent(Player player, Reason reason, float exhaustion) {
        super(player);
        this.reason = reason;
        this.exhaustion = exhaustion;
    }

    /** 쌓이는 까닭. */
    public Reason reason() { return reason; }

    /** 쌓일 양. 4 가 모이면 포화나 배고픔이 1 줄어든다. */
    public float exhaustion() { return exhaustion; }

    public void exhaustion(float exhaustion) { this.exhaustion = exhaustion; }

    /** 쌓이는 까닭: 블록 캐기, 허기 효과, 피해, 공격, 달리며 뛰기, 뛰기, 헤엄, 물속 걷기, 물 위 걷기, 달리기, 웅크리기, 걷기, 회복, 그 밖(플러그인). */
    public enum Reason { BLOCK_MINED, HUNGER_EFFECT, DAMAGED, ATTACK, JUMP_SPRINT, JUMP, SWIM, WALK_UNDERWATER, WALK_ON_WATER, SPRINT, CROUCH, WALK, REGEN, UNKNOWN }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
