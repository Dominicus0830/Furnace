// 독서대에 책 놓기 PlayerInsertLecternBookEvent(Paper LecternBlock.placeBook): 취소하면 독서대가 비고 손도 그대로, 책을 바꾸면 그 책이 놓인다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import org.domi.furnace.server.block.entity.LecternBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.TestPlayers;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class LecternInsertBookEventTest {

    private static ItemStack book(String id) { return new ItemStack(ItemContext.id("minecraft:item", id), 1); }

    private static BlockActor playerActor(ItemUseTest.User u, Object handle) {
        return (BlockActor) Proxy.newProxyInstance(BlockActor.class.getClassLoader(), new Class<?>[]{BlockActor.class}, (proxy, m, args) -> {
            if (m.getName().equals("handle") && m.getParameterCount() == 0) return handle;
            try { return m.invoke(u, args); } catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
        });
    }

    private static BlockPlacementTest.TestLevel level(GameEvents events) {
        return new BlockPlacementTest.TestLevel() {
            @Override public GameEvents gameEvents() { return events; }
        };
    }

    private static LecternBlockEntity lectern(BlockPlacementTest.TestLevel level, Pos pos) {
        level.setBlock(pos, B.prop("facing").with(B.defaultState(B.id("minecraft:lectern")), "east"), 3);
        return (LecternBlockEntity) level.getBlockEntity(pos);
    }

    @Test
    void cancelLeavesLecternEmptyAndHandUntouched() {
        var events = new GameEvents() {
            int calls;
            @Override public ItemStack playerInsertLecternBook(org.domi.furnace.server.entity.Player p, String dimension, Pos pos, ItemStack b) { calls++; return null; }
        };
        var level = level(events);
        Pos pos = new Pos(0, -60, 0);
        var be = lectern(level, pos);
        var u = new ItemUseTest.User();
        u.hands[0] = book("writable_book");
        var actor = playerActor(u, TestPlayers.survival(events));
        assertTrue(org.domi.furnace.server.block.types.LecternBlock.tryPlaceBook(actor, level, pos, level.getBlockState(pos), 0, u.hands[0]));
        assertEquals(1, events.calls);
        assertFalse(be.hasBook());
        assertEquals(1, u.hands[0].count());
    }

    @Test
    void replacedBookIsPlaced() {
        var events = new GameEvents() {
            @Override public ItemStack playerInsertLecternBook(org.domi.furnace.server.entity.Player p, String dimension, Pos pos, ItemStack b) { return book("written_book"); }
        };
        var level = level(events);
        Pos pos = new Pos(0, -60, 0);
        var be = lectern(level, pos);
        var u = new ItemUseTest.User();
        u.hands[0] = book("writable_book");
        var actor = playerActor(u, TestPlayers.survival(events));
        assertTrue(org.domi.furnace.server.block.types.LecternBlock.tryPlaceBook(actor, level, pos, level.getBlockState(pos), 0, u.hands[0]));
        assertFalse(be.hasBook(), "내용 컴포넌트가 없는 written_book 은 놓여도 책으로 치지 않는다");
        assertEquals(book("written_book").itemId(), be.book().itemId());
    }
}
