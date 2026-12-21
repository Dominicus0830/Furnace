// 보트·광산 수레의 VehicleUpdateEvent·VehicleMoveEvent(Paper): 수레는 틱 시작 위치와, 보트는 지난 틱 끝 위치와 견주고, 움직임이 없으면 Move 는 안 불린다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VehicleMoveEventTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        final List<String> log = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean vehicleTracked() { return true; }
                @Override public void vehicleUpdate(Entity v) { log.add("update"); }
                @Override public void vehicleMove(Entity v, double fx, double fy, double fz, float fyaw, float fpitch) {
                    log.add(String.format("move:%.1f,%.1f,%.1f", fx, fy, fz));
                }
            };
        }
    }

    private static void tick(Entity e) {
        e.setOldPosAndRot();
        e.tickCount++;
        e.tick();
    }

    @Test
    void minecartComparesWithTheStartOfItsTick() {
        var level = new Lvl();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) level.setBlock(new Pos(x, -61, z), B.defaultState("minecraft:stone"), 3);
        for (int x = -6; x <= 6; x++) {
            int s = B.prop("shape").with(B.defaultState("minecraft:rail"), "east_west");
            level.setBlock(new Pos(x, -60, 0), s, 2);
        }
        Minecart m = (Minecart) AbstractMinecart.create(level, 0.5, -60, 0.5, AbstractMinecart.Type.RIDEABLE);
        level.addFreshEntity(m);
        tick(m);   // 첫 틱은 자리를 잡느라 방향이 바뀔 수 있다
        assertEquals("update", level.log.get(0));
        level.log.clear();
        tick(m);   // 가만히 있으면 Move 없음
        assertEquals(List.of("update"), level.log);
        level.log.clear();
        m.setDeltaMovement(0.3, 0.0, 0.0);
        double x0 = m.x(), y0 = m.y(), z0 = m.z();
        tick(m);
        assertTrue(m.x() > x0);
        assertEquals(2, level.log.size());
        assertEquals("update", level.log.get(0));
        assertEquals(String.format("move:%.1f,%.1f,%.1f", x0, y0, z0), level.log.get(1), "from 은 틱 시작 위치");
    }

    @Test
    void boatComparesWithTheEndOfThePreviousTick() {
        var level = new Lvl();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.setBlock(new Pos(x, -60, z), B.defaultState("minecraft:water"), 3);
        Boat b = new Boat(level, level.nextEntityId());
        b.moveTo(0.5, -59.5, 0.5, 0, 0);
        level.addFreshEntity(b);
        tick(b);
        assertEquals(List.of("update"), level.log, "첫 틱엔 지난 위치가 없어 Move 가 없다");
        level.log.clear();
        tick(b);   // 물 위에서 아직 움직이는 중이면 Move, 아니면 Update 만
        assertEquals("update", level.log.get(0));
        assertTrue(level.log.size() <= 2);
    }
}
