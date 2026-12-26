// M18: 가방(bundle) 클릭 — BundleItem.overrideStackedOnOther / overrideOtherStackedOnMe, BundleContents 무게(분수)·쌓기·꺼내기. 기능 플래그가 켜져 있어야 한다.
package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.item.BundleItems;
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
        FeatureFlags.install(Set.of("minecraft:vanilla", "minecraft:bundle"));
        var inv = new PlayerInventory();
        player = new P(inv);
        menu = new InventoryMenu(inv, player);
    }

    @AfterEach
    void tearDown() { FeatureFlags.install(Set.of("minecraft:vanilla")); }

    @Test
    void enabledFlagsAreSentToTheClient() {   // 클라이언트는 꺼진 기능의 아이템은 사용 패킷을 보내지 않는다
        assertEquals(java.util.List.of("minecraft:vanilla", "minecraft:bundle"),
                org.domi.furnace.server.net.protocol.play.UpdateEnabledFeatures.enabled().flags());
    }

    static ItemStack it(String n, int c) { return TestRecipes.item(n, c); }

    static final int A = 36, B = 37;

    private void rightClick(int slot) { menu.clicked(slot, 1, ClickType.PICKUP, player); }

    private List<ItemStack> contents(ItemStack bundle) { return BundleItems.contents(bundle); }

    @Test
    void rightClickingABundleSlotWithItemsCarriedInsertsThem() {
        menu.getSlot(A).set(it("bundle", 1));
        menu.setCarried(it("stone", 10));
        rightClick(A);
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
        rightClick(A);
        menu.setCarried(it("dirt", 5));
        rightClick(A);
        menu.setCarried(ItemStack.EMPTY);
        rightClick(A);   // 가장 최근 것(흙)이 앞이라 먼저 나온다
        assertEquals("minecraft:dirt", org.domi.furnace.server.item.ItemTools.itemName(menu.getCarried()));
        assertEquals(5, menu.getCarried().count());
        assertEquals(1, contents(menu.getSlot(A).getItem()).size());
        assertEquals("minecraft:item.bundle.remove_one", player.sounds.get(player.sounds.size() - 1));
    }

    @Test
    void carriedBundleRightClickingAnItemSlotPullsItIn() {
        menu.setCarried(it("bundle", 1));
        menu.getSlot(B).set(it("stone", 30));
        rightClick(B);
        assertTrue(menu.getSlot(B).getItem().isEmpty());
        assertEquals(30, contents(menu.getCarried()).get(0).count());
        assertEquals(List.of("minecraft:item.bundle.insert"), player.sounds);
    }

    @Test
    void carriedBundleRightClickingAnEmptySlotPutsOneStackDown() {
        menu.setCarried(BundleItems.add(it("bundle", 1), it("stone", 20)).bundle());
        rightClick(B);
        assertEquals(20, menu.getSlot(B).getItem().count());
        assertTrue(contents(menu.getCarried()).isEmpty());
        assertEquals(List.of("minecraft:item.bundle.remove_one"), player.sounds);
    }

    @Test
    void leftClickIsAnOrdinarySwap() {
        menu.getSlot(A).set(it("bundle", 1));
        menu.setCarried(it("stone", 10));
        menu.clicked(A, 0, ClickType.PICKUP, player);
        assertTrue(player.sounds.isEmpty());
        assertEquals("minecraft:bundle", org.domi.furnace.server.item.ItemTools.itemName(menu.getCarried()), "그냥 바뀐다");
    }

    /** 가방 제작법은 실험 데이터팩에만 있지만 아이템은 기본 월드에서도 가방처럼 돈다. */
    @Test
    void bundlesWorkWithoutTheExperimentalFlag() {
        FeatureFlags.install(Set.of("minecraft:vanilla"));
        menu.getSlot(A).set(it("bundle", 1));
        menu.setCarried(it("stone", 10));
        rightClick(A);
        assertEquals(List.of("minecraft:item.bundle.insert"), player.sounds);
        assertTrue(menu.getCarried().isEmpty());
        assertEquals("minecraft:bundle", org.domi.furnace.server.item.ItemTools.itemName(menu.getSlot(A).getItem()));
    }

    /** 가방에 차례로 넣고 마지막 상태와 넣은 개수를 돌려준다. */
    private static ItemStack fill(ItemStack bundle, int[] added, ItemStack... in) {
        for (int i = 0; i < in.length; i++) {
            var a = BundleItems.add(bundle, in[i]);
            added[i] = a.count();
            bundle = a.bundle();
        }
        return bundle;
    }

    @Test
    void weightLimitsInsertionAndStacksMerge() {
        int[] n = new int[3];
        fill(it("bundle", 1), n, it("stone", 64), it("stone", 1));
        assertArrayEquals(new int[] {64, 0, 0}, n, "돌 64개면 가득");
        fill(it("bundle", 1), n, it("ender_pearl", 16));
        assertEquals(16, n[0], "엔더 진주는 16개면 가득");
        ItemStack e = fill(it("bundle", 1), n, it("stone", 32), it("ender_pearl", 8), it("stone", 1));
        assertArrayEquals(new int[] {32, 8, 0}, n, "남은 절반 = 진주 8개");
        assertEquals(2, contents(e).size());
        // 같은 것은 합쳐져 맨 앞으로
        ItemStack f = fill(it("bundle", 1), n, it("stone", 5), it("dirt", 3), it("stone", 4));
        assertEquals(2, contents(f).size());
        assertEquals(9, contents(f).get(0).count());
        assertEquals("minecraft:stone", org.domi.furnace.server.item.ItemTools.itemName(contents(f).get(0)));
    }

    @Test
    void shulkerBoxesAndNothingCannotBeInserted() {
        int[] n = new int[2];
        ItemStack c = fill(it("bundle", 1), n, it("shulker_box", 1), ItemStack.EMPTY);
        assertArrayEquals(new int[2], n);
        assertTrue(contents(c).isEmpty());
    }

    @Test
    void nestedBundleWeighsFourPlusItsContents() {
        int[] n = new int[2];
        ItemStack inner = fill(it("bundle", 1), n, it("stone", 32));
        ItemStack outer = fill(it("bundle", 1), n, inner, it("ender_pearl", 16));
        // 안쪽 가방 4 + 32 = 36, 남은 28 → 진주(4) 7개
        assertArrayEquals(new int[] {1, 7}, n);
        assertEquals(64, BundleItems.contentWeight(outer));
    }
}
