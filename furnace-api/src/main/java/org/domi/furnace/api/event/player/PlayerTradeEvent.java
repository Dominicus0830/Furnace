// 플레이어가 주민·떠돌이 상인에게서 거래 결과를 가져가기 직전에 불린다(Paper PlayerTradeEvent). 취소하면 결과가 사라지고 지불 재료는 그대로다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.MerchantRecipe;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.entity.Entity;

public final class PlayerTradeEvent extends PlayerEvent implements Cancellable {

    private final Entity villager;
    private final MerchantRecipe trade;
    private MerchantRecipe replaced, edited;
    private boolean rewardExp;
    private boolean increaseUses;
    private boolean cancelled;

    public PlayerTradeEvent(Player player, Entity villager, MerchantRecipe trade, boolean rewardExp, boolean increaseUses) {
        super(player);
        this.villager = villager;
        this.trade = trade;
        this.rewardExp = rewardExp;
        this.increaseUses = increaseUses;
    }

    /** 거래 상대(주민 또는 떠돌이 상인). */
    public Entity villager() { return villager; }

    /** 거래 내용(서버 거래의 사본이다). */
    public MerchantRecipe trade() { return trade; }

    /** Paper setTrade: 이 거래로 바꿔 처리한다(상인의 거래 목록은 그대로, 새 거래의 사용 횟수만 오른다). */
    public void setTrade(MerchantRecipe replacement) { this.replaced = replacement; }

    public MerchantRecipe replacedTrade() { return replaced; }

    /** Paper 처럼 이벤트가 준 거래 객체를 고쳤을 때(상인의 그 거래가 곧바로 바뀐다). 호환 계층이 부른다. */
    public void editTrade(MerchantRecipe edited) { this.edited = edited; }

    public MerchantRecipe editedTrade() { return edited; }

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
