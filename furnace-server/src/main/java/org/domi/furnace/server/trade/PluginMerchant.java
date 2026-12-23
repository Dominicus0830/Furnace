// 플러그인이 만든 상인(Bukkit Bukkit.createMerchant, Paper CraftMerchantCustom$MinecraftMerchant): 엔티티 없이 제목과 거래 목록만 있다.
// 거래가 이뤄지면 사용 횟수를 올리고(거래 경험치 구슬은 거래한 사람 자리에) 그 밖의 알림·경험치·진행 막대는 없다.
package org.domi.furnace.server.trade;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.menu.MenuPlayer;

public final class PluginMerchant implements Merchant {

    private final Text title;
    /** 통째로 바꿔 끼운다(메뉴는 부를 때마다 읽으므로 돌고 있는 반복 중에 바뀌지 않는다). */
    private volatile MerchantOffers offers = new MerchantOffers();
    private volatile MenuPlayer tradingPlayer;
    /** 플러그인 쪽 손잡이(같은 상인에 늘 같은 객체). */
    public volatile Object apiHandle;
    /** 거래 목록을 읽기 직전에 부른다(플러그인이 고친 값 되쓰기). 없으면 null. */
    public volatile Runnable beforeRead;

    public PluginMerchant(Text title) {
        this.title = java.util.Objects.requireNonNull(title, "Title cannot be null");
    }

    public Text title() { return title; }

    @Override public void setTradingPlayer(MenuPlayer player) { this.tradingPlayer = player; }

    @Override public MenuPlayer tradingPlayer() { return tradingPlayer; }

    /** 지금 거래 목록(메뉴가 이 객체의 거래를 읽고 사용 횟수를 올린다). */
    @Override
    public MerchantOffers offers() {
        Runnable pull = beforeRead;
        if (pull != null) pull.run();
        return offers;
    }

    public void setOffers(MerchantOffers next) { this.offers = java.util.Objects.requireNonNull(next); }

    /** Paper processTrade: 사용 횟수 + 1, 거래한 플레이어 자리에 경험치 구슬(값은 거래 경험치). */
    @Override
    public void notifyTrade(MerchantOffer offer) { processTrade(offer, true, true); }

    @Override
    public void processTrade(MerchantOffer offer, boolean rewardExp, boolean increaseUses) {
        if (increaseUses) offer.increaseUses();
        MenuPlayer p = tradingPlayer;
        var ep = p == null ? null : p.entityPlayer();
        if (rewardExp && ep != null && ep.currentLevel != null && offer.shouldRewardExp()) {
            var level = ep.currentLevel;
            level.addFreshEntity(new org.domi.furnace.server.entity.ExperienceOrb(level, level.nextEntityId(), ep.x(), ep.y(), ep.z(), offer.xp(),
                    org.domi.furnace.server.entity.ExperienceOrb.VILLAGER_TRADE, org.domi.furnace.server.entity.ExperienceOrb.uuidOf(ep), null));
        }
    }

    @Override public void notifyTradeUpdated(ItemStack stack) {}

    @Override public int villagerXp() { return 0; }

    @Override public void overrideXp(int xp) {}

    @Override public boolean showProgressBar() { return false; }

    @Override public String notifyTradeSound() { return "entity.villager.yes"; }
}
