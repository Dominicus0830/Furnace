// 액자 걸기 HangingPlaceEvent(Paper): 붙을 수 있는지 확인한 뒤 월드에 넣기 전에 불리고, 취소하면 놓지 않고 아이템도 줄지 않는다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ItemFrame;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HangingPlaceEventTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static ItemStack item(String n, int c) { return new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", n), c); }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel;
        final List<String> log = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean hangingPlace(Entity hanging, Player player, String dimension, Pos clicked, int face, int hand, ItemStack item) {
                    log.add(hanging.getClass().getSimpleName() + ":" + clicked + ":" + face);
                    return !cancel;
                }
            };
        }
    }

    private static long frames(Lvl level) {
        long n = 0;
        for (var e : level.entities().all()) if (e instanceof ItemFrame) n++;
        return n;
    }

    @Test
    void cancelKeepsTheFrameOutOfTheWorldAndTheItem() {
        var level = new Lvl();
        level.setBlock(new Pos(0, -60, 0), B.defaultState("minecraft:stone"), 3);
        var a = new BlockPlacementTest.Actor();
        a.hands[0] = item("item_frame", 2);
        var hit = new Hit(new Pos(0, -60, 0), Dir.EAST, 1.0, -59.5, 0.5, false);

        level.cancel = true;
        var r = ItemUse.useOn(level, a, 0, hit);
        assertFalse(r.consumesAction(), "취소하면 실패: " + r);
        assertEquals(2, a.hands[0].count());
        assertEquals(0, frames(level));
        assertEquals(1, level.log.size());

        level.cancel = false;
        r = ItemUse.useOn(level, a, 0, hit);
        assertTrue(r.consumesAction(), "놓았다: " + r);
        assertEquals(1, a.hands[0].count());
        assertEquals(1, frames(level));
        assertEquals(2, level.log.size());
    }
}
