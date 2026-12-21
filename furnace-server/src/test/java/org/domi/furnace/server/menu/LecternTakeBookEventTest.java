// 독서대 책 꺼내기 PlayerTakeLecternBookEvent(Paper LecternMenu.clickMenuButton 3): 건축 권한을 본 뒤 불리고, 취소하면 책이 독서대에 남는다.
package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.LecternBlockEntity;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.recipe.TestRecipes;
import org.domi.furnace.server.world.LecternContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LecternTakeBookEventTest {

    @BeforeEach
    void setUp() throws Exception {
        assumeTrue(TestRecipes.manager() != null, "로컬 바닐라 데이터 없음");
    }

    @Test
    void cancelKeepsTheBookOnTheLectern() throws Exception {
        var log = new ArrayList<String>();
        boolean[] cancel = {true};
        var entity = org.domi.furnace.server.entity.TestPlayers.survival(new GameEvents() {
            @Override public boolean playerTakeLecternBook(org.domi.furnace.server.entity.Player p, String dimension, Pos pos) {
                log.add(dimension + "@" + pos.x() + "," + pos.y() + "," + pos.z());
                return !cancel[0];
            }
        });
        var player = new CraftingMenuTest.Player(new PlayerInventory(), TestRecipes.manager()) {
            @Override public org.domi.furnace.server.entity.Player entityPlayer() { return entity; }
        };
        Pos pos = new Pos(1, -60, 1);
        LecternBlockEntity be = new LecternBlockEntity(pos, B.defaultState("minecraft:lectern"));
        be.setBook(TestRecipes.item("writable_book", 1), null);
        var menu = new LecternMenu(1, new LecternContainer(be), new int[]{1, -60, 1});

        assertFalse(menu.clickMenuButton(player, 3), "취소하면 처리하지 않는다");
        assertTrue(be.hasBook());
        assertEquals(1, log.size());
        assertTrue(log.get(0).endsWith("@1,-60,1"));

        cancel[0] = false;
        assertTrue(menu.clickMenuButton(player, 3));
        assertFalse(be.hasBook());
        assertEquals(2, log.size());
    }
}
