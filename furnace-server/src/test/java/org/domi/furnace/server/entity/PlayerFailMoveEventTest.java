// 이동 검사에 걸릴 때 PlayerFailMoveEvent(Paper fireFailMove): 사유가 맞고, 허용하면 검사를 건너뛰어 이동을 받아들인다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerFailMoveEventTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static final Blocks B = Blocks.get();

    private final ArrayList<Integer> reasons = new ArrayList<>();
    private int result;

    private BlockPlacementTest.TestLevel level() {
        return new BlockPlacementTest.TestLevel() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public int playerFailMove(Player p, int reason, double fx, double fy, double fz, float fyaw, float fpitch,
                                                        double tx, double ty, double tz, float tyaw, float tpitch, boolean log) {
                        reasons.add(reason);
                        return result;
                    }
                };
            }
        };
    }

    private static Player player(double x, double y, double z) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(x, y, z, 0, 0, true);
        p.applyMove(x, y, z, 0, 0, true);
        return p;
    }

    private static PlayerMoveValidator.Check pos(double x, double y, double z) { return new PlayerMoveValidator.Check(true, false, x, y, z, 0, 0); }

    @Test
    void tooQuicklyReportsReasonAndAllowedSkipsTheCheck() {
        var l = level();
        var p = player(0.5, -60, 0.5);
        PlayerMoveValidator.tick(p);
        result = 0;
        assertFalse(PlayerMoveValidator.handle(l, p, pos(11.0, -60, 0.5), true));
        assertEquals(java.util.List.of(GameEvents.FAIL_MOVED_TOO_QUICKLY), reasons);
        reasons.clear();
        var q = player(0.5, -60, 0.5);
        PlayerMoveValidator.tick(q);
        result = GameEvents.FAIL_ALLOWED;
        assertTrue(PlayerMoveValidator.handle(l, q, pos(11.0, -60, 0.5), true), "허용하면 받아들인다");
        assertEquals(11.0, q.x(), 1e-9);
    }

    @Test
    void clippedIntoBlockCanBeAllowed() {
        var l = level();
        l.setBlock(new Pos(2, -60, 0), B.defaultState("minecraft:stone"), 3);
        l.setBlock(new Pos(2, -59, 0), B.defaultState("minecraft:stone"), 3);
        var p = player(1.6, -60, 0.5);
        PlayerMoveValidator.tick(p);
        result = 0;
        assertFalse(PlayerMoveValidator.handle(l, p, pos(1.8, -60, 0.5), true));
        assertEquals(java.util.List.of(GameEvents.FAIL_CLIPPED_INTO_BLOCK), reasons);
        result = GameEvents.FAIL_ALLOWED;
        PlayerMoveValidator.tick(p);
        assertTrue(PlayerMoveValidator.handle(l, p, pos(1.8, -60, 0.5), true));
        assertEquals(1.8, p.x(), 1e-9);
    }
}
