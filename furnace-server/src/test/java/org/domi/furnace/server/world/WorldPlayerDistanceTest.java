// 월드별·플레이어별 시야·시뮬레이션 거리: 불러오는 시야·틱 범위·티켓이 플레이어마다 다르고, 아무도 정하지 않으면 월드 값 하나와 같다(docs/api/view-distance.md).
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameSettings;
import org.domi.furnace.server.config.game.GameTest;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldPlayerDistanceTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private World world;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        world = core.world();
        world.setRegistries(BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        core.setViewDistance(8);
        core.setSimulationDistance(6);
    }

    @AfterEach
    void tearDown() throws Exception {
        GameSettings.install(null);
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    private Player player(int cx) {
        Player p = new Player(world.entityIds().next(), UUID.randomUUID(), "P" + cx, new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.dimension(world.dimension());
        p.applyMove(cx * 16 + 8.5, -60, 8.5, 0, 0, true);
        return p;
    }

    private <T> T onRegion(Function<Region, T> fn) throws Exception {
        return world.submitAtChunk(new ChunkPos(0, 0), fn::apply).get(120, TimeUnit.SECONDS);
    }

    private static void own(Player p, int tick, int view, int send) {
        synchronized (p.distanceLock) { p.apiDistances(tick, view < 0 ? -1 : view + 1, send); }
    }

    /** (0,0) 에서 +x 로 이어지는 범위의 끝(그 앞은 모두 참). */
    private static int reach(java.util.function.IntPredicate at) {
        int x = 0;
        while (at.test(x)) x++;
        for (int far = x; far < 80; far++) assertFalse(at.test(far), "끊긴 범위 " + far);
        return x - 1;
    }

    /** {엔티티 틱, 블록 틱(청크 단계 안), 섹션 단계, ENTITY_TICKING, TICKING, FULL, 붙잡기} — 플레이어 하나가 (0,0) 에 있을 때. */
    private static int[] ranges(Region r) {
        try {
            Method block = Region.class.getDeclaredMethod("inBlockTickingRange", int.class, int.class, boolean.class);
            Method status = Region.class.getDeclaredMethod("ticketChunkStatus", int.class, int.class);
            Method held = Region.class.getDeclaredMethod("heldByPlayerTicket", ChunkPos.class);
            Method cover = Region.class.getDeclaredMethod("playerTicketCover");
            for (Method m : new Method[] {block, status, held, cover}) m.setAccessible(true);
            TicketCover c = (TicketCover) cover.invoke(r);
            int[] out = {
                    reach(x -> r.entityTicking(Regionizer.chunkKey(x, 0))),
                    reach(x -> call(block, r, x, 0, true)),
                    reach(x -> r.naturalSpawningAllowed(x, 0)),
                    reach(x -> (int) call(status, r, x, 0) >= 3),
                    reach(x -> (int) call(status, r, x, 0) >= 2),
                    reach(x -> (int) call(status, r, x, 0) >= 1),
                    reach(x -> call(held, r, new ChunkPos(x, 0)))};
            assertEquals(out[6], reach(x -> c.covers(x, 0)), "내리기 전에 한 번에 칠한 격자도 같은 답");
            return out;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T call(Method m, Region r, Object... args) {
        try {
            return (T) m.invoke(r, args);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void leave(Region r, Player p) {
        try {
            var f = Region.class.getDeclaredField("players");
            f.setAccessible(true);
            ((java.util.Map<?, ?>) f.get(r)).remove(p.entityId());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private int[] rangesOf(int tick, int view, int send) throws Exception {
        return onRegion(r -> {
            Player p = player(0);
            own(p, tick, view, send);
            r.adopt(p);
            // 스폰 티켓(반경 11)이 시야보다 넓어 단계 재기를 가린다
            world.keepSpawnInMemory(false);
            int[] out = ranges(r);
            leave(r, p);
            return out;
        });
    }

    @Test
    void ticketRangesFollowEachPlayer() throws Exception {
        assertArrayEquals(new int[] {6, 7, 8, 8, 9, 10, 10}, rangesOf(-1, -1, -1), "월드 값: 시뮬레이션 6, 시야 8");
        assertArrayEquals(new int[] {6, 7, 8, 8, 9, 10, 10}, rangesOf(-1, -1, 3), "보내는 거리는 티켓을 바꾸지 않는다");
        assertArrayEquals(new int[] {6, 7, 12, 12, 13, 14, 14}, rangesOf(-1, 12, -1), "올리기: 이 플레이어 둘레만 더");
        assertArrayEquals(new int[] {6, 7, 6, 6, 7, 8, 8}, rangesOf(-1, 4, -1), "낮추기: 시뮬레이션 거리까지는 붙잡는다(Paper 공식)");
        assertArrayEquals(new int[] {3, 4, 3, 3, 4, 10, 10}, rangesOf(3, -1, -1), "틱 거리만 줄이기: 불러오는 시야는 그대로");
        assertArrayEquals(new int[] {3, 4, 3, 3, 4, 6, 6}, rangesOf(3, 4, -1), "둘 다");
        assertArrayEquals(new int[] {11, 12, 11, 11, 12, 13, 13}, rangesOf(11, -1, -1), "틱 거리가 시야보다 크면 불러오는 시야도 늘어난다");
        // 월드 값을 바꾸면 그 값을 가진 서버와 같다
        core.setViewDistance(world, 5);
        core.setSimulationDistance(world, 3);
        assertArrayEquals(new int[] {3, 4, 5, 5, 6, 7, 7}, rangesOf(-1, -1, -1));
        assertArrayEquals(new int[] {3, 4, 4, 4, 5, 6, 6}, rangesOf(-1, 4, -1));
        assertEquals(8, core.viewDistance(), "서버 기본값은 그대로");
        assertEquals(6, core.simulationDistance());
        core.setSimulationDistance(world, -1);
        assertEquals(6, world.simulationDistance(), "음수면 서버 값");
    }

    /** 가까이 있는 두 플레이어 — 겹치는 곳은 넓은 쪽. 낮춘 플레이어 뒤쪽은 그 플레이어 거리에서 끝난다. */
    @Test
    void neighboursKeepTheirOwnRange() throws Exception {
        onRegion(r -> {
            world.keepSpawnInMemory(false);
            Player wide = player(0), narrow = player(20);
            own(wide, -1, 14, -1);
            own(narrow, 2, 2, -1);
            r.adopt(wide);
            r.adopt(narrow);
            assertTrue(r.naturalSpawningAllowed(14, 0));
            assertFalse(r.naturalSpawningAllowed(15, 0));
            assertTrue(r.entityTicking(Regionizer.chunkKey(18, 0)));
            assertFalse(r.entityTicking(Regionizer.chunkKey(17, 0)));
            assertTrue(r.entityTicking(Regionizer.chunkKey(22, 0)));
            assertFalse(r.entityTicking(Regionizer.chunkKey(23, 0)));
            leave(r, wide);
            leave(r, narrow);
            return null;
        });
    }

    /** 보내는 거리: 클라이언트 요청·불러오는 시야·정한 보내는 거리의 최솟값. core 가 상한을 잡지 않아도 region 은 월드 값으로 자른다. */
    @Test
    void sendDistance() {
        Player p = player(0);
        p.clientViewDistance(20);
        p.viewDistance(20);
        core.applyPlayerDistances(p, false, false);
        assertEquals(8, p.viewDistance());
        assertEquals(6, p.sentTickDistance());
        own(p, -1, 32, -1);
        core.applyPlayerDistances(p, false, false);
        assertEquals(32, p.sendCap());
        assertEquals(20, p.viewDistance(), "클라이언트 렌더 거리까지만");
        core.setSendViewDistance(world, 5);
        core.applyPlayerDistances(p, false, false);
        assertEquals(5, p.viewDistance(), "월드의 보내는 거리");
        assertEquals(32, world.ticketView(p));
        own(p, -1, 32, 12);
        core.applyPlayerDistances(p, false, false);
        assertEquals(12, p.viewDistance(), "플레이어 값이 이긴다");
        own(p, 40, 100, 1);
        core.applyPlayerDistances(p, false, false);
        assertEquals(32, world.ticketView(p), "상한 32");
        assertEquals(32, p.sentTickDistance());
        assertEquals(2, p.viewDistance(), "아래로는 2");
        own(p, -1, -1, -1);
        assertNull(p.ownDistances());
    }

    @Test
    void configuredByWorldName() {
        Properties f = new Properties();
        f.setProperty("view-distance.default", "7");
        f.setProperty("view-distance.world", "12");
        f.setProperty("simulation-distance.my world", "99");
        f.setProperty("simulation-distance.world_nether", "abc");
        f.setProperty("simulation-distance.world_the_end", " ");
        var warnings = new java.util.ArrayList<String>();
        GameSettings g = GameTest.settings(tmp.resolve("furnace.yml"), f, warnings::add);
        assertEquals(2, warnings.size(), warnings::toString);   // 32 로 자른 것, 숫자가 아닌 것
        assertEquals(12, g.holder("world").get().i(GameKeys.VIEW_DISTANCE));
        assertEquals(7, g.holder("world_nether").get().i(GameKeys.VIEW_DISTANCE));
        assertEquals(32, g.holder("my world").get().i(GameKeys.SIMULATION_DISTANCE));
        assertEquals(-1, g.holder("world_nether").get().i(GameKeys.SIMULATION_DISTANCE));
        assertEquals(-1, g.holder("world_the_end").get().i(GameKeys.SIMULATION_DISTANCE));

        install(g);
        assertEquals(12, world.viewDistance());
        assertEquals(8, core.viewDistance(), "서버 기본값은 server.properties 그대로");
        assertEquals(6, world.simulationDistance());
        core.setViewDistance(9);
        assertEquals(9, world.viewDistance(), "서버 전체 설정은 월드별 값을 덮는다(Paper PlayerList.setViewDistance)");
    }

    private void install(GameSettings g) {
        GameSettings.install(g);
        world.gameHolder(g.holder(core.worldName(world)));
        core.worldSettings(WorldSettings.DEFAULT);
        core.followGameSettings();
    }

    /** furnace.yml 의 view 를 도는 중에 바꾸면 그 월드와 그 안의 플레이어에게 바로 듣고, 바꾸지 않은 거리는 플러그인이 정한 대로 남는다. */
    @Test
    void changedWhileRunning() throws Exception {
        GameSettings g = GameTest.settings(tmp.resolve("furnace.yml"), new Properties(), w -> {});
        install(g);
        String name = core.worldName(world);
        assertEquals(8, world.viewDistance());
        core.setSimulationDistance(world, 3);   // 플러그인

        g.set("view.view-distance", name, null, "12");
        assertEquals(12, world.viewDistance());
        assertEquals(3, world.simulationDistance(), "안 바꾼 거리는 그대로");
        g.set("view.send-view-distance", null, null, "5");
        assertEquals(5, world.sendViewDistance());
        g.set("view.view-distance", null, null, "4");
        assertEquals(12, world.viewDistance(), "월드별이 전체를 이긴다");
        g.set("view.simulation-distance", name, null, "5");
        assertEquals(5, world.simulationDistance());

        g.set("view.enabled", null, null, "false");
        assertEquals(8, world.viewDistance(), "묶음을 끄면 서버 값");
        assertEquals(6, world.simulationDistance());
        assertEquals(8, world.sendViewDistance());
        g.set("view.enabled", null, null, "true");
        assertEquals(12, world.viewDistance());
        assertThrows(IllegalArgumentException.class, () -> g.set("view.view-distance", name, null, "33"));
        assertEquals(12, world.viewDistance());
    }
}
