// 독서대 쪽 넘기기 PlayerLecternPageChangeEvent(Paper LecternMenu.clickMenuButton 1·2): 취소하면 쪽이 그대로, newPage 를 바꾸면 그 쪽으로 간다.
package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.LecternBlockEntity;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.recipe.TestRecipes;
import org.domi.furnace.server.world.LecternContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LecternPageEventTest {

    @BeforeEach
    void setUp() throws Exception {
        assumeTrue(TestRecipes.manager() != null, "로컬 바닐라 데이터 없음");
    }

    private final ArrayList<String> log = new ArrayList<>();
    private int mode;   // 0 통과, 1 취소, 2 newPage 를 5 로

    private LecternMenu menu(LecternBlockEntity be) {
        return new LecternMenu(1, new LecternContainer(be), new int[]{1, -60, 1});
    }

    private CraftingMenuTest.Player player() throws Exception {
        var entity = org.domi.furnace.server.entity.TestPlayers.survival(new GameEvents() {
            @Override public int playerLecternPageChange(org.domi.furnace.server.entity.Player p, String dimension, Pos pos, org.domi.furnace.server.entity.ItemStack book, boolean right, int oldPage, int newPage) {
                log.add((right ? "R" : "L") + oldPage + ">" + newPage);
                return mode == 1 ? PAGE_CHANGE_CANCELLED : mode == 2 ? 5 : newPage;
            }
        });
        return new CraftingMenuTest.Player(new PlayerInventory(), TestRecipes.manager()) {
            @Override public org.domi.furnace.server.entity.Player entityPlayer() { return entity; }
        };
    }

    @Test
    void cancelKeepsThePage() throws Exception {
        var be = new LecternBlockEntity(new Pos(1, -60, 1), B.defaultState("minecraft:lectern"));
        be.setBook(org.domi.furnace.server.item.ItemTools.with(TestRecipes.item("writable_book", 1), "minecraft:writable_book_content",
                java.util.Map.of("pages", java.util.List.of("a", "b", "c", "d", "e", "f", "g", "h"))), null);
        var menu = menu(be);
        var player = player();
        mode = 1;
        assertFalse(menu.clickMenuButton(player, 2));
        assertEquals(0, be.page());
        mode = 0;
        assertTrue(menu.clickMenuButton(player, 2));
        assertEquals(1, be.page());
        mode = 2;
        assertTrue(menu.clickMenuButton(player, 1));
        assertEquals(5, be.page(), "newPage 로 간다");
        assertEquals(3, log.size());
        assertEquals("R0>1", log.get(1));
        assertEquals("L1>0", log.get(2));
    }
}
