// 플레이어가 발전 과제의 조건 하나를 채운 순간 불린다(Paper PlayerAdvancementCriterionGrantEvent). 취소하면 그 조건을 채우지 않은 것으로 되돌린다.
// 조건은 게임 안의 여러 곳에서 채워지므로 그 일이 일어난 스레드에서 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerAdvancementCriterionGrantEvent extends PlayerEvent implements Cancellable {

    private final String advancement;
    private final String criterion;
    private boolean cancelled;

    public PlayerAdvancementCriterionGrantEvent(Player player, String advancement, String criterion) {
        super(player);
        this.advancement = advancement;
        this.criterion = criterion;
    }

    /** 발전 과제 이름(예: minecraft:story/mine_stone). */
    public String advancement() { return advancement; }

    /** 채운 조건 이름. */
    public String criterion() { return criterion; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
