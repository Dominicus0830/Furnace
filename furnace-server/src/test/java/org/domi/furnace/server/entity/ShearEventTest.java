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
    void dispenserShearAsksWithTheDropsAndCancelSkipsTheSheep() {
        var answers = new ArrayList<List<ItemStack>>();
        var seen = new ArrayList<Integer>();
        var level = new BlockPlacementTest.TestLevel() {
            @Override protected org.domi.furnace.server.block.LevelServices services() {
                return new org.domi.furnace.server.block.LevelServices.Delegating(org.domi.furnace.server.block.LevelServices.DEFAULT) {
                    @Override
                    public java.util.List<ItemStack> shearingLoot(String table, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z, ItemStack tool) {
                        return java.util.List.of(org.domi.furnace.server.block.B.stack("minecraft:white_wool", 2));
                    }
                };
            }
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean wantsBlockShear() { return true; }
                    @Override public List<ItemStack> blockShearEntity(String d, org.domi.furnace.server.block.Pos at, Entity target, ItemStack tool, List<ItemStack> drops) {
                        seen.add(drops.size());
                        return answers.isEmpty() ? null : answers.remove(0);
                    }
                };
            }
        };
        var sheep = new Sheep(level, level.nextEntityId());
        sheep.moveTo(1.5, -60, 0.5, 0, 0);
        level.addFreshEntity(sheep);
        var front = new org.domi.furnace.server.block.Pos(1, -60, 0);
        var shears = new ItemStack(ItemContext.id("minecraft:item", "minecraft:shears"), 1);

        assertFalse(DispenserEquip.shear(level, front, front, shears));
        assertFalse(sheep.isSheared());
        answers.add(List.of());
        assertTrue(DispenserEquip.shear(level, front, front, shears));
        assertTrue(sheep.isSheared());
        assertEquals(2, seen.size());
        assertTrue(seen.get(0) >= 1 && seen.get(0) <= 3);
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
