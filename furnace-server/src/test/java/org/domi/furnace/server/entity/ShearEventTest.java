// 가위질 PlayerShearEntityEvent(Paper): 깎을 수 있을 때 소리·깎임 전에 불리고, 취소하면 깎지 않고 가위도 닳지 않는다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShearEventTest {

    @BeforeEach
    void install() throws Exception {
        assumeTrue(org.domi.furnace.server.recipe.TestRecipes.manager() != null);
    }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel;
        final List<String> log = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean playerShearEntity(Player p, Entity target, ItemStack tool, int hand) {
                    log.add(target.getClass().getSimpleName() + ":" + hand);
                    return !cancel;
                }
            };
        }
    }

    @Test
    void cancelKeepsTheWoolAndTheShears() {
        var level = new Lvl();
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        var sheep = new Sheep(level, level.nextEntityId());
        sheep.moveTo(1.5, -60, 0.5, 0, 0);
        level.addFreshEntity(sheep);
        var shears = new ItemStack(ItemContext.id("minecraft:item", "minecraft:shears"), 1);

        level.cancel = true;
        assertFalse(sheep.interact(p, 0, shears, null), "취소하면 처리하지 않는다");
        assertFalse(sheep.isSheared());
        assertEquals(List.of("Sheep:0"), level.log);

        level.cancel = false;
        assertTrue(sheep.interact(p, 0, shears, null));
        assertTrue(sheep.isSheared());
        assertEquals(List.of("Sheep:0", "Sheep:0"), level.log);
    }
}
