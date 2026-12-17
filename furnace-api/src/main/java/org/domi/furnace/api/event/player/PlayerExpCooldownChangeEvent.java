// 경험치 구슬 줍기 쿨다운(takeXpDelay)이 바뀌기 직전(구슬 줍기·플러그인 setExpCooldown)에 그 플레이어 쪽 스레드에서 불린다. 새 값을 바꿀 수 있다.
// 틱마다 1씩 줄어드는 것에는 불리지 않는다(Paper 와 같다).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerExpCooldownChangeEvent extends PlayerEvent {

    public enum Reason { PICKUP_ORB, PLUGIN }

    private final Reason reason;
    private int newCooldown;

    public PlayerExpCooldownChangeEvent(Player player, int newCooldown, Reason reason) {
        super(player);
        this.newCooldown = newCooldown;
        this.reason = reason;
    }

    public Reason reason() { return reason; }

    public int newCooldown() { return newCooldown; }

    public void setNewCooldown(int newCooldown) { this.newCooldown = newCooldown; }
}
