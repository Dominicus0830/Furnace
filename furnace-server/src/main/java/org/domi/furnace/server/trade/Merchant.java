// 바닐라 Merchant(주민·떠돌이 상인이 구현): 거래 목록과 거래하는 플레이어, 거래 알림.
package org.domi.furnace.server.trade;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.menu.MenuPlayer;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.item.trading.Merchant")
public interface Merchant {

    void setTradingPlayer(MenuPlayer player);

    MenuPlayer tradingPlayer();

    MerchantOffers offers();

    /** 거래가 이뤄졌다(사용 횟수 증가 등). */
    void notifyTrade(MerchantOffer offer);

    /** Paper AbstractVillager.processTrade: 플러그인 이벤트가 정한 대로 사용 횟수와 경험치를 따로 처리한다. */
    default void processTrade(MerchantOffer offer, boolean rewardExp, boolean increaseUses) { notifyTrade(offer); }

    /** 결과 칸이 바뀌었다(주민이 소리 낸다). */
    void notifyTradeUpdated(ItemStack stack);

    int villagerXp();

    void overrideXp(int xp);

    boolean showProgressBar();

    String notifyTradeSound();

    default boolean canRestock() { return false; }

    /** 호환 계층의 NMS 거래 목록 보기가 서버 목록을 읽기 전에 되쓰는 갈고리(없으면 아무것도 안 한다). */
    default void setOffersPull(Runnable pull) {}
}
