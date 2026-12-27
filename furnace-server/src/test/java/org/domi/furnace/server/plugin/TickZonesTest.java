// region 틱 걸개 2묶음: 틱 구역(TickZones). 얼린 구역은 /tick freeze 처럼 엔티티·예약 틱·청크 틱(inhabitedTime)을 멈추고,
// 풀면 남아 있던 예약이 돈다. 바깥 청크는 그대로. 무작위 틱 속도는 나중에 만든 구역이 이긴다. 주인이 꺼지면 모두 지운다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.world.TickZone;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.server.world.TickZoneSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TickZonesTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        core.gameRules().set("doMobSpawning", 0);
        core.setSimulationDistance(10);
        core.world().viewDistance(10);
        plugin.setEnabled(true);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.tickZonesImpl().removeAll(plugin);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private org.domi.furnace.api.world.World api() { return host.world("minecraft:overworld"); }

    private <T> T onRegion(java.util.function.Function<Region, T> fn) throws Exception {
        return core.world().submitAtChunk(C00, fn::apply).get(60, TimeUnit.SECONDS);
    }

    @Test
    void snapshotKeepsOnlyEffectiveZonesAndNewestSpeedWins() {
        assertSame(TickZoneSet.EMPTY, TickZoneSet.of(List.of(new TickZoneSet.Zone(0, 0, 3, 3, false, -1, -1, null))), "효과 없는 구역은 사본에 들지 않는다");
        TickZoneSet s = TickZoneSet.of(List.of(new TickZoneSet.Zone(0, 0, 3, 3, false, 10, -1, null), new TickZoneSet.Zone(2, 2, 5, 5, true, 0, -1, null)));
        assertEquals(10, s.randomTickSpeedAt(1, 1, 3));
        assertEquals(0, s.randomTickSpeedAt(2, 3, 3), "겹치면 나중 구역");
        assertEquals(3, s.randomTickSpeedAt(9, 9, 3), "밖은 게임 규칙");
        assertTrue(s.frozenAt(5, 2));
        assertFalse(s.frozenAt(1, 1));
        assertTrue(s.frozenAt((long) 4 << 32 | 4));
    }

    @Test
    void apiPublishesToTheWorldAndValidates() {
        TickZone z = host.tickZones().create(plugin, api(), 2, 0, 3, 1);
        assertSame(TickZoneSet.EMPTY, core.world().tickZones(), "만든 것만으로는 아무것도 바꾸지 않는다");
        z.setRandomTickSpeed(0);
        assertEquals(0, core.world().tickZones().randomTickSpeedAt(3, 1, 3));
        assertEquals(List.of(z), host.tickZones().zonesAt(api(), 2, 1));
        assertTrue(host.tickZones().zonesAt(api(), 4, 1).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> z.setRandomTickSpeed(-2));
        assertThrows(IllegalArgumentException.class, () -> host.tickZones().create(plugin, api(), 3, 0, 2, 0));
        z.setRandomTickSpeed(TickZone.FOLLOW_GAME_RULE);
        assertSame(TickZoneSet.EMPTY, core.world().tickZones());
        z.setFrozen(true);
        assertTrue(host.tickZones().frozenAt(api(), 3, 0));
        // 주인이 꺼지면 모두 지운다 — 꺼진 뒤의 create 는 거절
        assertEquals(1, host.tickZonesImpl().removeAll(plugin));
        assertTrue(z.removed());
        assertSame(TickZoneSet.EMPTY, core.world().tickZones());
        assertThrows(IllegalStateException.class, () -> z.setFrozen(false));
        assertFalse(host.tickZones().create(plugin, api(), 0, 0, 0, 0).removed(), "켜진 주인은 정리 뒤에도 받는다");
        assertEquals(1, host.tickZones().zones(plugin).size());
    }

    /** 얼린 청크(2,0)의 좀비·예약 틱·inhabitedTime 은 멈추고 바깥 청크(4,0)는 돈다. 풀면 남은 예약이 돈다. */
    @Test
    void frozenZoneStopsWorldProgressOnlyInside() throws Exception {
        int stone = B.id("minecraft:stone");
        Pos in = new Pos(40, -60, 8), out = new Pos(72, -60, 8);
        Mob[] keep = new Mob[1];
        TickZone zone = host.tickZones().create(plugin, api(), 2, 0, 2, 0);
        zone.setFrozen(true);
        long[] r1 = onRegion(r -> {
            Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
            p.inventory(new PlayerInventory());
            p.applyMove(8.5, -60, 8.5, 0, 0, true);
            r.adopt(p);
            // 바닐라 ENTITY_TICKING 은 둘레 2칸이 다 올라온 청크만 — 줄 (0..5, 0) 과 그 둘레 2 를 올린다(Region.readyLevel)
            for (int x = -2; x <= 7; x++) {
                for (int z = -2; z <= 2; z++) {
                    ChunkPos cp = new ChunkPos(x, z);
                    r.chunkAtBlocking(cp);
                    core.world().subscribeChunk(cp, p);
                }
            }
            Mob inside = zombie(r, 40.5), outside = zombie(r, 72.5);
            keep[0] = inside;
            r.level().scheduleTick(in, stone, 1);
            r.level().scheduleTick(out, stone, 1);
            long inhabitedIn = r.loadedOwnedChunk(2, 0).inhabitedTime(), inhabitedOut = r.loadedOwnedChunk(4, 0).inhabitedTime();
            r.tick();
            r.tick();
            return new long[] {inside.tickCount, outside.tickCount, r.level().hasScheduledTick(in, stone) ? 1 : 0, r.level().hasScheduledTick(out, stone) ? 1 : 0,
                    r.loadedOwnedChunk(2, 0).inhabitedTime() - inhabitedIn, r.loadedOwnedChunk(4, 0).inhabitedTime() - inhabitedOut};
        });
        assertEquals(0, r1[0], "얼린 구역의 좀비는 틱하지 않는다");
        assertTrue(r1[1] >= 2, "바깥 좀비는 돈다");
        assertEquals(1, r1[2], "얼린 구역의 예약은 남는다");
        assertEquals(0, r1[3], "바깥 예약은 돌았다");
        assertEquals(0, r1[4], "얼린 청크는 inhabitedTime 도 그대로");
        assertTrue(r1[5] >= 2);
        zone.setFrozen(false);
        long[] r2 = onRegion(r -> {
            r.tick();
            return new long[] {keep[0].tickCount, r.level().hasScheduledTick(in, stone) ? 1 : 0};
        });
        assertTrue(r2[0] >= 1, "풀면 좀비가 다시 돈다");
        assertEquals(0, r2[1], "풀면 남은 예약이 돈다");
    }

    /** step(N): 얼린 구역이 N 틱만 돌고 다시 언다. 얼리지 않은 구역은 거절. */
    @Test
    void stepRunsTheFrozenZoneForExactlyThatManyTicks() throws Exception {
        TickZone zone = host.tickZones().create(plugin, api(), 2, 0, 2, 0);
        assertFalse(zone.step(3), "얼리지 않은 구역");
        zone.setFrozen(true);
        assertThrows(IllegalArgumentException.class, () -> zone.step(0));
        Mob[] mob = new Mob[1];
        onRegion(r -> {
            Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
            p.inventory(new PlayerInventory());
            p.applyMove(8.5, -60, 8.5, 0, 0, true);
            r.adopt(p);
            // 바닐라 ENTITY_TICKING 은 둘레 2칸이 다 올라온 청크만 — 줄 (0..2, 0) 과 그 둘레 2 를 올린다(Region.readyLevel)
            for (int x = -2; x <= 4; x++) {
                for (int z = -2; z <= 2; z++) {
                    ChunkPos cp = new ChunkPos(x, z);
                    r.chunkAtBlocking(cp);
                    core.world().subscribeChunk(cp, p);
                }
            }
            mob[0] = zombie(r, 40.5);
            r.tick();
            return null;
        });
        assertEquals(0, mob[0].tickCount);
        assertTrue(zone.step(3));
        onRegion(r -> {
            for (int i = 0; i < 6; i++) r.tick();
            return null;
        });
        assertEquals(3, mob[0].tickCount, "3 틱만 진행");
        assertTrue(zone.step(5));
        onRegion(r -> {
            r.tick();
            return null;
        });
        zone.stopStepping();
        onRegion(r -> {
            r.tick();
            return null;
        });
        assertEquals(4, mob[0].tickCount, "그만두면 곧바로 다시 언다");
        assertTrue(zone.frozen());
    }

    /** 구역 활성 범위: 0 이면 멀어도 활성, 작으면 설정 범위 안이어도 비활성. 구역 밖 몹은 설정 그대로. */
    @Test
    void zoneActivationRangeReplacesTheConfiguredRange() throws Exception {
        org.domi.furnace.server.config.EntityActivationSettings.install(org.domi.furnace.server.config.EntityActivationSettings.DEFAULT);
        try {
            TickZone far = host.tickZones().create(plugin, api(), 3, 0, 3, 0);
            far.setEntityActivationRange(0);
            TickZone near = host.tickZones().create(plugin, api(), 1, 0, 1, 0);
            near.setEntityActivationRange(4);
            assertEquals(0, far.entityActivationRange());
            boolean[] out = onRegion(r -> {
                Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
                p.inventory(new PlayerInventory());
                p.applyMove(8.5, -60, 8.5, 0, 0, true);
                r.adopt(p);
                for (int x = 0; x <= 5; x++) {
                    ChunkPos cp = new ChunkPos(x, 0);
                    r.chunkAtBlocking(cp);
                    core.world().subscribeChunk(cp, p);
                }
                Mob always = zombie(r, 52.5), restricted = zombie(r, 24.5), plain = zombie(r, 34.5);
                r.tick();
                return new boolean[] {org.domi.furnace.server.entity.EntityActivation.isMarkedActive(always),
                        org.domi.furnace.server.entity.EntityActivation.isMarkedActive(restricted),
                        org.domi.furnace.server.entity.EntityActivation.isMarkedActive(plain)};
            });
            assertTrue(out[0], "범위 0 구역의 44칸 몹(설정 범위 32 밖)");
            assertFalse(out[1], "범위 4 구역의 16칸 몹");
            assertTrue(out[2], "구역 밖 26칸 몹(설정 범위 32 안)");
        } finally {
            org.domi.furnace.server.config.EntityActivationSettings.install(org.domi.furnace.server.config.EntityActivationSettings.OFF);
        }
    }

    private static Mob zombie(Region r, double x) {
        Mob m = (Mob) Entities.create(r.level(), "minecraft:zombie");
        m.moveTo(x, -60, 8.5, 0, 0);
        r.level().addFreshEntity(m);
        return m;
    }
}
