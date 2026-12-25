// M18: 가방(bundle) 클릭 — BundleItem.overrideStackedOnOther / overrideOtherStackedOnMe, BundleContents 무게(분수)·쌓기·꺼내기. 기능 플래그가 켜져 있어야 한다.
package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.data.FeatureFlags;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.recipe.TestRecipes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BundleMenuTest {

    static final class P extends CraftingMenuTest.Player {
        final List<String> sounds = new ArrayList<>();
        P(PlayerInventory inv) throws Exception { super(inv, TestRecipes.manager()); }
        @Override public void playBundleSound(String sound) { sounds.add(sound); }
    }

    P player;
    InventoryMenu menu;

    @BeforeEach
    void setUp() throws Exception {
        assumeTrue(TestRecipes.manager() != null, "로컬 바닐라 데이터 없음");
        FeatureFlags.install(Set.of("minecraft:vanilla", "minecraft:winter_drop"));
        var inv = new PlayerInventory();
        player = new P(inv);
        menu = new InventoryMenu(inv, player);
    }

    @AfterEach
    void tearDown() { FeatureFlags.install(Set.of("minecraft:vanilla")); }

    @Test
    void enabledFlagsAreSentToTheClient() {   // 클라이언트는 꺼진 기능의 아이템은 사용 패킷을 보내지 않는다
        assertEquals(java.util.List.of("minecraft:vanilla", "minecraft:winter_drop"),
                org.domi.furnace.server.net.protocol.configuration.FeatureFlags.enabled().flags());
    }

    static ItemStack it(String n, int c) { return TestRecipes.item(n, c); }

    static final int A = 36, B = 37;

    private static ItemStack saved(ItemStack s) {
        var codec = org.domi.furnace.server.item.ItemStackCodecs.ITEM_STACK;
        return org.domi.furnace.server.item.ItemStackCodecs.fromCanonical(org.domi.furnace.server.item.Val.map(
                codec.normalize(codec.toNbt(org.domi.furnace.server.item.ItemStackCodecs.toCanonical(s)))));
    }

    private void leftClick(int slot) { menu.clicked(slot, 0, ClickType.PICKUP, player); }

    private void rightClick(int slot) { menu.clicked(slot, 1, ClickType.PICKUP, player); }

    private List<ItemStack> contents(ItemStack bundle) { return BundleContents.of(bundle).items(); }

    @Test
    void leftClickingABundleSlotWithItemsCarriedInsertsThem() {
        menu.getSlot(A).set(it("bundle", 1));
        menu.setCarried(it("stone", 10));
        leftClick(A);
        assertTrue(menu.getCarried().isEmpty());
        var c = contents(menu.getSlot(A).getItem());
        assertEquals(1, c.size());
        assertEquals(10, c.get(0).count());
        assertEquals(List.of("minecraft:item.bundle.insert"), player.sounds);
    }

    @Test
    void rightClickingABundleSlotWithEmptyCursorTakesOneStackOut() {
        menu.getSlot(A).set(it("bundle", 1));
        menu.setCarried(it("stone", 10));
        leftClick(A);
        menu.setCarried(it("dirt", 5));
        leftClick(A);
        menu.setCarried(ItemStack.EMPTY);
        rightClick(A);   // 가장 최근 것(흙)이 앞이라 먼저 나온다
        assertEquals("minecraft:dirt", org.domi.furnace.server.item.ItemTools.itemName(menu.getCarried()));
        assertEquals(5, menu.getCarried().count());
        assertEquals(1, contents(menu.getSlot(A).getItem()).size());
        assertEquals("minecraft:item.bundle.remove_one", player.sounds.get(player.sounds.size() - 1));
    }

    @Test
    void carriedBundleLeftClickingAnItemSlotPullsItIn() {
        menu.setCarried(it("bundle", 1));
        menu.getSlot(B).set(it("stone", 30));
        leftClick(B);
        assertTrue(menu.getSlot(B).getItem().isEmpty());
        assertEquals(30, contents(menu.getCarried()).get(0).count());
        assertEquals(List.of("minecraft:item.bundle.insert"), player.sounds);
    }

    @Test
    void carriedBundleRightClickingAnEmptySlotPutsOneStackDown() {
        ItemStack bundle = it("bundle", 1);
        var c = BundleContents.of(bundle);
        c.tryInsert(it("stone", 20));
        menu.setCarried(c.applyTo(bundle));
        rightClick(B);
        assertEquals(20, menu.getSlot(B).getItem().count());
        assertTrue(BundleContents.of(menu.getCarried()).isEmpty());
        assertEquals(List.of("minecraft:item.bundle.remove_one"), player.sounds);
    }

    /** 담을 자리가 없으면 못 담는 소리만 나고, 가방을 든 채 물건 칸을 오른쪽 클릭하면 보통처럼 바뀐다. */
    @Test
    void fullBundleRefusesAndTheOtherButtonIsAnOrdinaryClick() {
        ItemStack bundle = it("bundle", 1);
        var c = BundleContents.of(bundle);
        c.tryInsert(it("stone", 64));
        menu.getSlot(A).set(c.applyTo(bundle));
        menu.setCarried(it("dirt", 3));
        leftClick(A);
        assertEquals(3, menu.getCarried().count());
        assertEquals(List.of("minecraft:item.bundle.insert_fail"), player.sounds);
        rightClick(A);
        assertEquals("minecraft:bundle", org.domi.furnace.server.item.ItemTools.itemName(menu.getCarried()), "그냥 바뀐다");
        assertEquals("minecraft:dirt", org.domi.furnace.server.item.ItemTools.itemName(menu.getSlot(A).getItem()));
        assertEquals(1, player.sounds.size());
    }

    /** bundle_item_selected 로 고른 것이 먼저 나온다. 꺼내거나 왼쪽 클릭으로 집으면 고른 것이 풀리고, 고른 칸은 저장·비교에 들지 않는다. */
    @Test
    void selectedItemComesOutFirst() {
        ItemStack bundle = it("red_bundle", 1);
        var c = BundleContents.of(bundle);
        c.tryInsert(it("stone", 1));
        c.tryInsert(it("dirt", 1));
        c.tryInsert(it("stick", 1));
        bundle = c.applyTo(bundle);
        menu.getSlot(A).set(bundle);
        menu.setSelectedBundleItemIndex(A, 2);
        ItemStack selected = menu.getSlot(A).getItem();
        assertEquals(2, BundleContents.of(selected).selected());
        assertEquals(bundle, selected);
        assertEquals(bundle.hashCode(), selected.hashCode());
        assertEquals(BundleContents.NONE, BundleContents.of(saved(selected)).selected());
        rightClick(A);
        assertEquals("minecraft:stone", org.domi.furnace.server.item.ItemTools.itemName(menu.getCarried()));
        assertEquals(BundleContents.NONE, BundleContents.of(menu.getSlot(A).getItem()).selected());

        menu.setCarried(ItemStack.EMPTY);
        menu.setSelectedBundleItemIndex(A, 1);
        menu.setSelectedBundleItemIndex(A, 1);   // 같은 칸을 다시 고르면 푼다
        assertEquals(BundleContents.NONE, BundleContents.of(menu.getSlot(A).getItem()).selected());
        menu.setSelectedBundleItemIndex(A, 5);   // 없는 칸
        assertEquals(BundleContents.NONE, BundleContents.of(menu.getSlot(A).getItem()).selected());
        menu.setSelectedBundleItemIndex(A, 1);
        leftClick(A);
        assertEquals(BundleContents.NONE, BundleContents.of(menu.getCarried()).selected());
        menu.setSelectedBundleItemIndex(-1, 0);
        menu.setSelectedBundleItemIndex(999, 0);
    }

    /** 묶음 던지기(Ctrl+Q)는 다시 채워지는 결과 칸에서 재료가 떨어질 때까지 계속 던진다. */
    @Test
    void throwingAWholeStackFromTheResultSlotKeepsCrafting() {
        menu.getSlot(1).set(it("oak_log", 3));
        assertEquals(4, menu.getSlot(0).getItem().count());
        menu.clicked(0, 1, ClickType.THROW, player);
        assertTrue(menu.getSlot(1).getItem().isEmpty(), "통나무를 다 썼다");
    }

    @Test
    void overweightContentsAreNotAComponent() {
        assertTrue(BundleContents.weightFits(List.of()));
        // 서로소인 최대 개수를 여러 번 겹치면 분수의 분모가 int 를 넘는다
        List<Object> items = new ArrayList<>();
        for (int max : new int[] {97, 89, 83, 79, 73, 71}) {
            items.add(java.util.Map.of("id", "minecraft:stone", "count", 1, "components", java.util.Map.of("minecraft:max_stack_size", max)));
        }
        assertFalse(BundleContents.weightFits(items));
        assertThrows(org.domi.furnace.server.item.CodecException.class,
                () -> org.domi.furnace.server.item.ItemTools.with(it("bundle", 1), BundleContents.KEY, items));
    }

    /** 바닐라의 가방 아이템은 요구 기능이 없다(플래그는 제작법 데이터팩만 켠다) — 기본 월드에서도 가방은 가방처럼 돈다. */
    @Test
    void bundlesWorkWithoutTheExperimentalFlag() {
        FeatureFlags.install(Set.of("minecraft:vanilla"));
        menu.getSlot(A).set(it("bundle", 1));
        menu.setCarried(it("stone", 10));
        leftClick(A);
        assertEquals(List.of("minecraft:item.bundle.insert"), player.sounds);
        assertTrue(menu.getCarried().isEmpty());
        assertEquals("minecraft:bundle", org.domi.furnace.server.item.ItemTools.itemName(menu.getSlot(A).getItem()));
    }

    @Test
    void weightLimitsInsertionAndStacksMerge() {
        var c = BundleContents.of(it("bundle", 1));
        assertEquals(64, c.tryInsert(it("stone", 64)), "돌 64개 = 무게 1");
        assertEquals(0, c.tryInsert(it("stone", 1)));
        var d = BundleContents.of(it("bundle", 1));
        assertEquals(16, d.tryInsert(it("ender_pearl", 16)), "엔더 진주는 16개가 무게 1");
        var e = BundleContents.of(it("bundle", 1));
        assertEquals(32, e.tryInsert(it("stone", 32)));
        assertEquals(8, e.tryInsert(it("ender_pearl", 8)), "남은 무게 1/2 = 진주 8개");
        assertEquals(0, e.tryInsert(it("stone", 1)));
        assertEquals(2, e.items().size());
        // 같은 것은 합쳐져 맨 앞으로
        var f = BundleContents.of(it("bundle", 1));
        f.tryInsert(it("stone", 5));
        f.tryInsert(it("dirt", 3));
        f.tryInsert(it("stone", 4));
        assertEquals(2, f.items().size());
        assertEquals(9, f.items().get(0).count());
        assertEquals("minecraft:stone", org.domi.furnace.server.item.ItemTools.itemName(f.items().get(0)));
    }

    @Test
    void shulkerBoxesAndNothingCannotBeInserted() {
        var c = BundleContents.of(it("bundle", 1));
        assertEquals(0, c.tryInsert(it("shulker_box", 1)));
        assertEquals(0, c.tryInsert(ItemStack.EMPTY));
        assertTrue(c.isEmpty());
    }

    @Test
    void nestedBundleWeighsOneSixteenthPlusItsContents() {
        ItemStack inner = it("bundle", 1);
        var ic = BundleContents.of(inner);
        ic.tryInsert(it("stone", 32));   // 무게 1/2
        inner = ic.applyTo(inner);
        var outer = BundleContents.of(it("bundle", 1));
        assertEquals(1, outer.tryInsert(inner));
        long[] w = outer.weight();
        assertEquals(9, w[0] * 16 / w[1] , "1/16 + 1/2 = 9/16");
        // 남은 무게 7/16 → 진주 7개
        assertEquals(7, outer.tryInsert(it("ender_pearl", 16)));
    }
}
