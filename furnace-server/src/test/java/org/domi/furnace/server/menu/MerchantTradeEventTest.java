// 거래 결과 가져가기 PlayerTradeEvent·PlayerPurchaseEvent(Paper MerchantResultSlot.onTake): 취소하면 결과가 사라지고 지불 재료는 그대로,
// 경험치·사용 횟수 처리를 끌 수 있다.
package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Optional;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.recipe.TestRecipes;
import org.domi.furnace.server.trade.ItemCost;
import org.domi.furnace.server.trade.MerchantOffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MerchantTradeEventTest {

    private GameEvents.TradeDecision decision;
    private int calls;
    private PlayerInventory inv;
    private CraftingMenuTest.Player player;
    private MerchantMenuTest.Fake merchant;
    private MerchantMenu menu;

    @BeforeEach
    void setUp() throws Exception {
        assumeTrue(TestRecipes.manager() != null, "로컬 바닐라 데이터 없음");
        var entity = org.domi.furnace.server.entity.TestPlayers.survival(new GameEvents() {
            @Override public TradeDecision playerTrade(org.domi.furnace.server.entity.Player p, org.domi.furnace.server.trade.Merchant m, MerchantOffer o) {
                calls++;
                return decision;
            }
        });
        inv = new PlayerInventory();
        player = new CraftingMenuTest.Player(inv, TestRecipes.manager()) {
            @Override public org.domi.furnace.server.entity.Player entityPlayer() { return entity; }
        };
        var invMenu = new InventoryMenu(inv, player);
        merchant = new MerchantMenuTest.Fake();
        merchant.offers.add(new MerchantOffer(new ItemCost("minecraft:emerald", 3), TestRecipes.item("bread", 1), 8, 5, 0.05F));
        merchant.setTradingPlayer(player);
        menu = new MerchantMenu(1, invMenu.inventoryContainer(), player, merchant);
        menu.getSlot(0).set(TestRecipes.item("emerald", 4));
    }

    @Test
    void cancelKeepsPaymentAndDropsResult() {
        decision = new GameEvents.TradeDecision(true, true, true);
        menu.clicked(MerchantMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        assertEquals(1, calls);
        assertTrue(menu.getCarried().isEmpty(), "가져간 결과가 사라진다");
        assertEquals(4, menu.getSlot(0).getItem().count(), "지불 재료는 그대로");
        assertEquals(0, merchant.offers.get(0).uses());
        assertEquals(0, merchant.notified);
    }

    @Test
    void flagsOffSkipUsesAndXp() {
        decision = new GameEvents.TradeDecision(false, false, false);
        menu.clicked(MerchantMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        assertFalse(menu.getCarried().isEmpty());
        assertEquals(1, menu.getSlot(0).getItem().count());
        assertEquals(0, merchant.offers.get(0).uses(), "사용 횟수를 안 올린다");
    }

    @Test
    void setTradeUsesTheReplacementAndLeavesTheListAlone() {
        var replacement = new MerchantOffer(new ItemCost("minecraft:emerald", 3), TestRecipes.item("cake", 1), 8, 5, 0.05F);
        decision = new GameEvents.TradeDecision(false, true, true, replacement, null);
        menu.clicked(MerchantMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        assertEquals(1, replacement.uses(), "새 거래의 사용 횟수가 오른다");
        assertEquals(0, merchant.offers.get(0).uses(), "상인 목록의 거래는 그대로");
        assertEquals(1, menu.getSlot(0).getItem().count());
    }

    @Test
    void editedTradeReplacesTheListEntry() {
        var edited = new MerchantOffer(new ItemCost("minecraft:emerald", 3), TestRecipes.item("bread", 1), 8, 9, 0.05F);
        decision = new GameEvents.TradeDecision(false, true, true, null, edited);
        menu.clicked(MerchantMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        assertSame(edited, merchant.offers.get(0));
        assertEquals(1, edited.uses());
    }
}
