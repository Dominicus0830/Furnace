// 압력판 위 엔티티의 EntityInteractEvent(Paper): 꺼진 판이 눌리려는 순간 엔티티마다 불리고, 취소하면 누르지 않은 것으로 센다. 무게 판은 모두 세고 일반 판은 첫 한 명에서 멈춘다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PressurePlateInteractEventTest {

    private static final Blocks BL = Blocks.get();

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel;
        final List<String> log = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean entityInteract(String dimension, Entity e, Pos pos) {
                    log.add(e.getClass().getSimpleName() + "@" + pos);
                    return !cancel;
                }
            };
        }
    }

    private static void tick(Lvl level, int n) {
        for (int i = 0; i < n; i++) {
            level.runScheduledTicks();
            level.tickEntities(k -> true);
        }
    }

    private static Entity spawn(Lvl level, String type, double x, double y, double z) {
        var e = (Entity) Entities.create(level, "minecraft:" + type);
        e.moveTo(x, y, z, 0, 0);
        assertTrue(level.addFreshEntity(e));
        return e;
    }

    @Test
    void cancelledEntityDoesNotPressThePlate() {
        var level = new Lvl();
        Pos plate = new Pos(0, -60, 0);
        level.setBlock(plate, BL.defaultState("minecraft:stone_pressure_plate"), 3);
        level.cancel = true;
        spawn(level, "zombie", 0.5, -60, 0.5);
        tick(level, 1);
        assertEquals("minecraft:stone_pressure_plate[powered=false]", BL.describe(level.getBlockState(plate)), "취소하면 안 눌린다");
        assertFalse(level.log.isEmpty());

        level.cancel = false;
        level.log.clear();
        tick(level, 1);
        assertEquals("minecraft:stone_pressure_plate[powered=true]", BL.describe(level.getBlockState(plate)));
        assertEquals(1, level.log.size(), "일반 판은 첫 한 명에서 멈춘다: " + level.log);

        level.log.clear();
        tick(level, 2);
        assertTrue(level.log.isEmpty(), "이미 눌린 판 위에서는 부르지 않는다");
    }
}
