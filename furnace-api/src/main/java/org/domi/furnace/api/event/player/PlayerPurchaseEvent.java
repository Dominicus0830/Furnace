// 플레이어가 플러그인이 만든 상인(CustomMerchant)에서 거래 결과를 가져가기 직전에 불린다(Paper PlayerPurchaseEvent). 취소하면 결과가 사라지고 지불 재료는 그대로다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.MerchantRecipe;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerPurchaseEvent extends PlayerEvent implements Cancellable {

    private final MerchantRecipe trade;
    private boolean rewardExp;
    private boolean increaseUses;
    private boolean cancelled;

    public PlayerPurchaseEvent(Player player, MerchantRecipe trade, boolean rewardExp, boolean increaseUses) {
        super(player);
        this.trade = trade;
        this.rewardExp = rewardExp;
        this.increaseUses = increaseUses;
    }

    /** 거래 내용(서버 거래의 사본이다 — 바꿔도 서버 거래는 그대로다). */
    public MerchantRecipe trade() { return trade; }

    /** 거래 경험치(주민 경험치·구슬)를 줄지. */
    public boolean rewardExp() { return rewardExp; }

    public void setRewardExp(boolean rewardExp) { this.rewardExp = rewardExp; }

    /** 거래 사용 횟수를 올릴지. */
    public boolean increaseUses() { return increaseUses; }

    public void setIncreaseUses(boolean increaseUses) { this.increaseUses = increaseUses; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
