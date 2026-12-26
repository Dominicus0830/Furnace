// 레시피 북으로 격자 채우기 시험: 2×2 모양 레시피를 3×3 격자 가운데(왼쪽 위)에 놓기, 재료 종류가 섞여도 배정, shift 로 최대, 이미 놓인 것 한 벌 더,
// 재료 부족이면 격자를 비우고 고스트, 기존 격자 내용은 인벤토리로 돌아감.
package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.recipe.RecipeManager;
import org.domi.furnace.server.recipe.TestRecipes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlaceRecipeTest {

    @org.junit.jupiter.api.io.TempDir
    java.nio.file.Path tmp;

    PlayerInventory inv;
    CraftingMenuTest.Player player;
    CraftingMenu table;
    InventoryMenu invMenu;
    final List<String> ghosts = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        RecipeManager rm = TestRecipes.manager();
        assumeTrue(rm != null, "로컬 바닐라 데이터 없음");
        inv = new PlayerInventory();
        player = new CraftingMenuTest.Player(inv, rm);
        invMenu = new InventoryMenu(inv, player);
        table = new CraftingMenu(1, invMenu.inventoryContainer(), player, new int[]{0, 0, 0}, () -> true);
        player.known.add(ResourceId.parse("minecraft:crafting_table"));
        player.known.add(ResourceId.parse("minecraft:stick"));
    }

    static ItemStack it(String n, int c) { return TestRecipes.item(n, c); }

    void place(RecipeBookMenu menu, String recipe, boolean shift) {
        var rm = player.recipes();
        var entry = rm.craftingEntry(ResourceId.parse(recipe));
        menu.beginPlacingRecipe();
        try {
            if (new ServerPlaceRecipe(menu, player, inv).recipeClicked(entry, shift)) ghosts.add(entry.id().toString());
        } finally {
            menu.finishPlacingRecipe(entry);
        }
    }

    String name(ItemStack s) { return s.isEmpty() ? "empty" : ItemTools.itemName(s) + "x" + s.count(); }

    @Test
    void stacksWithDifferentComponentsAreNotMixedIntoOneSlot() {
        ItemStack tagged = ItemTools.with(it("oak_planks", 1), "minecraft:custom_name", "{\"text\":\"x\"}");
        inv.set(PlayerInventory.windowSlot(9), tagged);
        inv.set(PlayerInventory.windowSlot(10), it("oak_planks", 64));
        place(table, "minecraft:crafting_table", true);
        int total = 0;
        for (int s : new int[]{1, 2, 4, 5}) {
            ItemStack in = table.getSlot(s).getItem();
            total += in.count();
            if (ItemTools.component(in, "minecraft:custom_name") != null) assertEquals(1, in.count(), "다른 컴포넌트를 섞지 않는다");
        }
        assertTrue(total > 4);
    }

    @Test
    void placesTwoByTwoRecipeAtTopLeftOfThreeByThreeGrid() {
        inv.set(PlayerInventory.windowSlot(9), it("oak_planks", 2));
        inv.set(PlayerInventory.windowSlot(10), it("birch_planks", 8));
        place(table, "minecraft:crafting_table", false);
        for (int s : new int[]{1, 2, 4, 5}) assertEquals(1, table.getSlot(s).getItem().count(), "슬롯 " + s);
        assertTrue(table.getSlot(3).getItem().isEmpty());
        assertTrue(table.getSlot(7).getItem().isEmpty());
        assertEquals("minecraft:crafting_table", ItemTools.itemName(table.getSlot(0).getItem()), "결과 칸도 갱신");
        assertTrue(ghosts.isEmpty());
    }

    @Test
    void shiftPlacesBiggestPossibleAndTinyShortageSendsGhost() {
        inv.set(PlayerInventory.windowSlot(9), it("oak_planks", 12));
        place(table, "minecraft:crafting_table", true);
        assertEquals(3, table.getSlot(1).getItem().count(), "12 개 / 4 = 3 벌");
        // 격자의 재료도 센다 — 다시 눌러도 같은 벌 수로 다시 채운다
        place(table, "minecraft:crafting_table", true);
        assertEquals(3, table.getSlot(1).getItem().count());
        // 재료가 없으면 격자를 비우고(있던 건 인벤토리로) 고스트
        for (int s2 : new int[]{1, 2, 4, 5}) table.getSlot(s2).set(ItemStack.EMPTY);
        place(table, "minecraft:crafting_table", true);
        assertEquals(List.of("minecraft:crafting_table"), ghosts);
        assertTrue(table.getSlot(1).getItem().isEmpty());
    }

    @Test
    void clickingAgainAddsOneMoreSet() {
        inv.set(PlayerInventory.windowSlot(9), it("oak_planks", 12));
        place(table, "minecraft:crafting_table", false);
        place(table, "minecraft:crafting_table", false);
        assertEquals(2, table.getSlot(1).getItem().count());
    }

    @Test
    void unknownRecipeDoesNothingAndInventoryMenuUsesTwoByTwoGrid() {
        inv.set(PlayerInventory.windowSlot(9), it("oak_planks", 4));
        place(table, "minecraft:oak_door", false);   // 모르는 레시피
        assertTrue(table.getSlot(1).getItem().isEmpty());
        place(invMenu, "minecraft:crafting_table", false);
        for (int s : new int[]{1, 2, 3, 4}) assertEquals(1, invMenu.getSlot(s).getItem().count());
    }

    /** 화로 창의 칸 쓰기는 region 문맥에서만 된다 — 작은 서버를 띄워 그 region 스레드에서 돌린다. */
    private void inRegion(java.util.function.Consumer<FurnaceMenu> body) throws Exception {
        var sched = new org.domi.furnace.server.sched.FurnaceSchedulerImpl(50_000_000L, 1);
        try {
            var core = org.domi.furnace.server.TestServers.core(tmp, sched);
            var chunk = new org.domi.furnace.server.world.ChunkPos(0, 0);
            core.world().submitAtChunk(chunk, r -> {
                org.domi.furnace.server.world.MenuBlockContext.runIn(r, () -> {
                    var be = org.domi.furnace.server.block.entity.FurnaceBlockEntity.furnace(new org.domi.furnace.server.block.Pos(0, 0, 0), 0);
                    body.accept(new FurnaceMenu("minecraft:furnace", 2, invMenu.inventoryContainer(),
                            new org.domi.furnace.server.world.BlockEntityContainer(be), new int[]{0, 0, 0}, player));
                });
                return null;
            }).get(30, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            sched.close();
            org.domi.furnace.server.TestServers.drainIoPools();
        }
    }

    static final String SMELT = "minecraft:iron_ingot_from_smelting_raw_iron";

    @Test
    void furnaceRecipeFillsIngredientSlotAndEmptiesResultSlot() throws Exception {
        player.known.add(ResourceId.parse(SMELT));
        inv.set(PlayerInventory.windowSlot(9), it("raw_iron", 5));
        inRegion(furnace -> {
            furnace.getSlot(2).set(it("charcoal", 3));
            placeCooking(furnace, SMELT, false);
            assertEquals("minecraft:raw_ironx1", name(furnace.getSlot(0).getItem()));
            assertEquals("empty", name(furnace.getSlot(2).getItem()));
            placeCooking(furnace, SMELT, false);
            assertEquals("minecraft:raw_ironx2", name(furnace.getSlot(0).getItem()));
            placeCooking(furnace, SMELT, true);
            assertEquals("minecraft:raw_ironx5", name(furnace.getSlot(0).getItem()));
        });
        assertTrue(ghosts.isEmpty());
    }

    /** 1.21.3: 재료 칸만 센다 — 연료가 얼마나 쌓여 있든 재료를 한 개 더 놓는다(1.21.1 은 연료 칸도 함께 셌다). */
    @Test
    void furnaceFuelSlotIsNotCountedWhenTopUp() throws Exception {
        player.known.add(ResourceId.parse(SMELT));
        inv.set(PlayerInventory.windowSlot(9), it("raw_iron", 4));
        inRegion(furnace -> {
            furnace.getSlot(0).set(it("raw_iron", 1));
            furnace.getSlot(1).set(it("coal", 64));
            placeCooking(furnace, SMELT, false);
            assertEquals("minecraft:raw_ironx2", name(furnace.getSlot(0).getItem()));
            assertEquals("minecraft:coalx64", name(furnace.getSlot(1).getItem()));
        });
    }

    @Test
    void furnaceWithoutIngredientSendsGhostAndKeepsFuel() throws Exception {
        player.known.add(ResourceId.parse(SMELT));
        inRegion(furnace -> {
            furnace.getSlot(0).set(it("cobblestone", 2));
            furnace.getSlot(1).set(it("coal", 1));
            placeCooking(furnace, SMELT, false);
            assertEquals("empty", name(furnace.getSlot(0).getItem()));
            assertEquals("minecraft:coalx1", name(furnace.getSlot(1).getItem()));
        });
        assertEquals(List.of(SMELT), ghosts);
    }

    @Test
    void menusAcceptOnlyTheirOwnRecipeKind() throws Exception {
        var rm = player.recipes();
        var smelting = rm.recipe(ResourceId.parse(SMELT));
        var blasting = rm.recipe(ResourceId.parse("minecraft:iron_ingot_from_blasting_raw_iron"));
        var stick = rm.recipe(ResourceId.parse("minecraft:stick"));
        assertTrue(table.accepts(stick));
        assertFalse(table.accepts(smelting));
        inRegion(furnace -> {
            assertTrue(furnace.accepts(smelting));
            assertFalse(furnace.accepts(blasting));
            assertFalse(furnace.accepts(stick));
        });
    }

    private void placeCooking(FurnaceMenu menu, String recipe, boolean shift) {
        var id = ResourceId.parse(recipe);
        var entry = new RecipeManager.CraftingEntry(id, player.recipes().recipe(id));
        if (new ServerPlaceRecipe(menu, player, inv).recipeClicked(entry, shift)) ghosts.add(id.toString());
    }
}
