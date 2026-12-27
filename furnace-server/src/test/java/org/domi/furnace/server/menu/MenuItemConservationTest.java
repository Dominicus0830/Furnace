// 창 클릭으로 아이템이 늘지 않는지: 과적 스택 위에서 숫자 키, 막힌 거래의 모든 꺼내기, 겹칠 수 없는 아이템 넣기.
// 창마다 바닐라와 한 칸씩 견주는 것은 tools/menu-diff.
package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.recipe.TestRecipes;
import org.domi.furnace.server.trade.ItemCost;
import org.domi.furnace.server.trade.MerchantOffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MenuItemConservationTest {

    private PlayerInventory inv;
    private CraftingMenuTest.Player player;
    private InventoryMenu menu;
    private boolean cancel;
    private int events;

    @BeforeEach
    void setUp() throws Exception {
        assumeTrue(TestRecipes.manager() != null, "로컬 바닐라 데이터 없음");
        var entity = org.domi.furnace.server.entity.TestPlayers.survival(new GameEvents() {
            @Override public TradeDecision playerTrade(org.domi.furnace.server.entity.Player p, org.domi.furnace.server.trade.Merchant m, MerchantOffer o) {
                events++;
                return new TradeDecision(cancel, true, true);
            }
        });
        inv = new PlayerInventory();
        player = new CraftingMenuTest.Player(inv, TestRecipes.manager()) {
            @Override public org.domi.furnace.server.entity.Player entityPlayer() { return entity; }
        };
        menu = new InventoryMenu(inv, player);
    }

    private static ItemStack it(String n, int c) { return TestRecipes.item(n, c); }

    /** 칸·커서·던진 것에 있는 그 아이템의 수. */
    private int total(AbstractContainerMenu m, String item) {
        int id = it(item, 1).itemId(), n = 0;
        for (ItemStack s : inv.snapshot()) if (s != null && s.itemId() == id) n += s.count();
        for (ItemStack s : player.dropped) if (s.itemId() == id) n += s.count();
        return n + (m.getCarried().itemId() == id ? m.getCarried().count() : 0);
    }

    @ParameterizedTest
    @CsvSource({"potion,5", "totem_of_undying,64", "ender_pearl,40", "dirt,100"})
    void numberKeyOnItsOwnSlotKeepsOverstackedCount(String item, int count) {
        for (int slot = 36; slot < 45; slot++) {
            setUpInventory(slot, it(item, count));
            menu.clicked(slot, slot - 36, ClickType.SWAP, player);
            assertEquals(count, total(menu, item), "칸 " + slot);
        }
        setUpInventory(45, it(item, count));
        menu.clicked(45, 40, ClickType.SWAP, player);
        assertEquals(count, total(menu, item), "왼손");
    }

    private void setUpInventory(int slot, ItemStack s) {
        for (int i = 0; i < 46; i++) inv.set(i, ItemStack.EMPTY);
        player.dropped.clear();
        inv.set(slot, s);
    }

    /** 막힌 거래는 어떻게 꺼내도 결과가 손에 남지 않고 지불 재료도 그대로다. */
    @ParameterizedTest
    @CsvSource({"PICKUP,0", "PICKUP,1", "QUICK_MOVE,0", "SWAP,3", "SWAP,40", "THROW,0", "THROW,1"})
    void cancelledTradeGivesNothing(ClickType type, int button) {
        var trade = merchant();
        cancel = true;
        trade.clicked(MerchantMenu.RESULT_SLOT, button, type, player);
        assertEquals(1, events);
        assertEquals(0, total(trade, "bread"));
        assertEquals(10, trade.getSlot(0).getItem().count());

        cancel = false;   // 막힌 흔적이 다음 거래에 남지 않는다
        trade.clicked(MerchantMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        assertEquals(2, total(trade, "bread"));
        assertEquals(7, trade.getSlot(0).getItem().count());
    }

    /** 같은 아이템을 들고 있을 때 막히면 들고 있던 만큼만 남는다. */
    @Test
    void cancelledTradeOntoTheSameCarriedItemGivesNothing() {
        var trade = merchant();
        trade.setCarried(it("bread", 5));
        cancel = true;
        trade.clicked(MerchantMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        assertEquals(1, events);
        assertEquals(5, total(trade, "bread"));
        assertEquals(10, trade.getSlot(0).getItem().count());
    }

    /** 자리가 없으면 shift 클릭은 거래 이벤트도 부르지 않는다. 있으면 거래마다 한 번씩 부른다. */
    @Test
    void shiftClickAsksOncePerTradeAndOnlyWithRoom() {
        var trade = merchant();
        for (int i = 0; i < 36; i++) inv.set(PlayerInventory.windowSlot(i), it("dirt", 64));
        trade.clicked(MerchantMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, player);
        assertEquals(0, events);
        inv.set(PlayerInventory.windowSlot(4), ItemStack.EMPTY);
        trade.clicked(MerchantMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, player);
        assertEquals(3, events, "에메랄드 10개로 세 번");
        assertEquals(6, total(trade, "bread"));
        assertEquals(1, trade.getSlot(0).getItem().count());
    }

    private MerchantMenu merchant() {
        var merchant = new MerchantMenuTest.Fake();
        merchant.offers.add(new MerchantOffer(new ItemCost("minecraft:emerald", 3), it("bread", 2), 8, 5, 0.05F));
        merchant.setTradingPlayer(player);
        var m = new MerchantMenu(1, menu.inventoryContainer(), player, merchant);
        m.getSlot(0).set(it("emerald", 10));
        return m;
    }

    /** 부르는 쪽이 한도를 64 로 넘겨도 아이템마다의 최대 개수를 넘겨 겹치지 않는다. */
    @Test
    void addNeverStacksPastTheItemLimit() {
        inv.set(36, it("milk_bucket", 1));
        assertTrue(inv.add(it("milk_bucket", 1), false, 64, false).isEmpty());
        assertEquals(1, inv.get(36).count());
        assertEquals(1, inv.get(37).count());
        inv.set(38, it("bucket", 16));
        assertTrue(inv.add(it("bucket", 1), false, 64, false).isEmpty());
        assertEquals(16, inv.get(38).count());
        assertEquals(1, inv.get(39).count());
    }

    /** 플러그인이 겹친 스택: 주우면 빈 칸 하나에 통째로(바닐라 addResource), 창을 닫아 돌려줄 때는 최대 개수씩 나눠 넣는다. */
    @Test
    void overstackedItemsKeepTheirCount() {
        assertTrue(inv.add(it("potion", 5), false, 1, false).isEmpty());
        assertEquals(5, inv.get(36).count());
        var filled = new java.util.ArrayList<Integer>();
        assertTrue(inv.placeBack(it("potion", 3), filled).isEmpty());
        assertEquals(List.of(1, 2, 3), filled);
        assertEquals(8, total(menu, "potion"));
        assertEquals(2, inv.placeBack(it("potion", 34), null).count());
    }
}
