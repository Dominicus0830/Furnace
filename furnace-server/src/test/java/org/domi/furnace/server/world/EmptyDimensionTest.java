// O08 정확성: 빈 차원 300 틱 규칙(ServerLevel.emptyTime)과 차원을 깨워 두는 티켓이 바닐라 1.21.10 과 같은가(1.21.9 부터 스폰 청크는 없다).
// 플레이어·강제 로드·포털·엔더 진주 티켓 없이 300 틱이 지나면 블록 엔티티·엔티티가 쉰다: 피스톤은 moving_piston 에 머물고(중계기는 켜진다),
// 다른 곳에 /forceload 를 걸면 바로 다시 돈다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EmptyDimensionTest {

    private static final int Y = -60;
    private static final String EXTENDED = "piston[extended=true,facing=east] | piston_head[facing=east,short=false,type=normal] | repeater[delay=1,facing=north,locked=false,powered=true]";
    private static final String IDLE = "piston[extended=false,facing=east] | air | repeater[delay=1,facing=north,locked=false,powered=false]";
    /** 블록 이벤트·예약 틱은 돌고 움직이는 피스톤 블록 엔티티만 쉰다(바닐라 빈 차원에서 본 그대로). */
    private static final String MOVING = "piston[extended=true,facing=east] | moving_piston[facing=east,type=normal] | repeater[delay=1,facing=north,locked=false,powered=true]";

    private FurnaceSchedulerImpl sched;
    private ExecutorService io;
    private World w;

    @TempDir java.nio.file.Path tmp;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @AfterEach
    void close() {
        if (io != null) io.shutdown();
        if (sched != null) sched.close();
    }

    private void world() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        io = Executors.newSingleThreadExecutor();
        // 시야·시뮬레이션 거리 4 — 플레이어가 없으니 상관없다
        w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, sched.regionThreadCount(), 16, 4, 4, reg.directBits(), 7, io);
        w.setRegistries(reg, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        w.configurePersistence(1_000_000, 1_000_000);   // 장치 청크가 내려가지 않게
        w.defaultSpawn(new SpawnPoint(8, Y, 8, 0f));
    }

    /** 운영 서버의 한 틱: 전역 틱이 emptyTime 을 정하고 region 들이 돈다. */
    private void ticks(int n) throws Exception {
        for (int i = 0; i < n; i++) {
            w.tickEmptyTime();
            w.tickOnce().get(30, TimeUnit.SECONDS);
        }
    }

    private void placeDevice(int cx) throws Exception {
        w.awaitChunk(new ChunkPos(cx, 0));
        int x = cx * 16 + 4, z = 4;
        int piston = B.prop("facing").with(B.defaultState(B.id("piston")), "east");
        int repeater = B.prop("facing").with(B.defaultState(B.id("repeater")), "north");
        int rb = B.defaultState(B.id("redstone_block"));
        w.submitAtChunk(new ChunkPos(cx, 0), r -> {
            var l = r.level();
            l.setBlock(new Pos(x, Y, z), piston, 3);
            l.setBlock(new Pos(x - 1, Y, z), rb, 3);
            l.setBlock(new Pos(x, Y, z + 4), repeater, 3);
            l.setBlock(new Pos(x, Y, z + 3), rb, 3);
            return null;
        }).get(30, TimeUnit.SECONDS);
    }

    private String device(int cx) throws Exception {
        int x = cx * 16 + 4, z = 4;
        Blocks bl = Blocks.get();
        return w.submitAtChunk(new ChunkPos(cx, 0), r -> {
            var l = r.level();
            return bl.describe(l.getBlockState(new Pos(x, Y, z))).replace("minecraft:", "") + " | "
                    + bl.describe(l.getBlockState(new Pos(x + 1, Y, z))).replace("minecraft:", "") + " | "
                    + bl.describe(l.getBlockState(new Pos(x, Y, z + 4))).replace("minecraft:", "");
        }).get(30, TimeUnit.SECONDS);
    }

    private Map<Integer, String> devices(int... cxs) throws Exception {
        Map<Integer, String> m = new LinkedHashMap<>();
        for (int cx : cxs) m.put(cx, device(cx));
        return m;
    }

    /** 서버가 켜지는 동안: 모든 월드(그 사이 올린 월드도)의 게임 틱은 멈추고 청크 올리기는 돈다. 놓으면 틱이 돈다. */
    @Test
    void startupHoldsGameTicksButLoadsChunks() throws Exception {
        world();
        var dims = new Dimensions();
        dims.holdForStartup(true);
        dims.register(w);
        assertTrue(w.ticksHeld());
        w.startTicking();
        w.awaitChunk(new ChunkPos(0, 0));
        w.setChunkForced(0, 0, true);
        placeDevice(0);
        Thread.sleep(500);   // 틱이 돈다면 중계기(2틱)와 피스톤이 움직이고도 남는 시간
        assertEquals(IDLE, device(0));
        dims.holdForStartup(false);
        assertFalse(w.ticksHeld());
        for (int i = 0; i < 400 && !device(0).equals(EXTENDED); i++) Thread.sleep(25);
        assertEquals(EXTENDED, device(0));
    }

    /**
     * 바닐라 {@code if (hasActiveTickets) emptyTime = 0; if (runsNormally) emptyTime++; if (emptyTime < 300)}: 빈 뒤 299 틱은 돌고
     * 300 번째부터 쉰다. /forceload 청크나 포털 티켓이 있으면 비어도 돈다. /tick freeze 중에는 늘지 않는다. 차원을 넘으면 다시 센다.
     */
    @Test
    void emptyTimeCountsThreeHundredTicks() {
        world();
        for (int i = 0; i < 299; i++) w.tickEmptyTime();
        assertFalse(w.emptyIdle(), "299 틱째까지는 돈다");
        for (int i = 0; i < 100; i++) w.tickEmptyTime(false, false);
        assertFalse(w.emptyIdle(), "멈춘 동안에는 늘지 않는다");
        w.tickEmptyTime();
        assertTrue(w.emptyIdle(), "300 틱째부터 쉰다");
        w.resetEmptyTime();
        assertFalse(w.emptyIdle());
        for (int i = 0; i < 300; i++) w.tickEmptyTime();
        assertTrue(w.emptyIdle());
        w.setChunkForced(50, 50, true);
        w.tickEmptyTime();
        assertFalse(w.emptyIdle(), "/forceload 청크가 있으면 비어도 돈다");
        for (int i = 0; i < 400; i++) w.tickEmptyTime();
        assertFalse(w.emptyIdle());
        w.setChunkForced(50, 50, false);
        for (int i = 0; i < 298; i++) w.tickEmptyTime();
        assertFalse(w.emptyIdle(), "놓은 뒤부터 다시 센다");
        w.tickEmptyTime();
        assertTrue(w.emptyIdle());
        // Paper 기본(world.tick-when-empty): 늘 도는 쪽은 비어도 쉬지 않고, 다시 바닐라로 돌아가면 처음부터 센다
        w.tickEmptyTime(true, true);
        assertFalse(w.emptyIdle());
        for (int i = 0; i < 1000; i++) w.tickEmptyTime(true, true);
        assertFalse(w.emptyIdle());
        for (int i = 0; i < 298; i++) w.tickEmptyTime();
        assertFalse(w.emptyIdle());
        w.tickEmptyTime();
        assertTrue(w.emptyIdle());
        w.placePortalTicket(100 * 16, 100 * 16);   // 게임 시간이 가지 않으니 티켓은 살아 있다
        w.tickEmptyTime();
        assertFalse(w.emptyIdle(), "포털 티켓은 차원을 깨워 둔다");
    }

    /**
     * 빈 지 300 틱이 지난 차원: 예약 틱·블록 이벤트는 돌아 중계기가 켜지고 피스톤이 밀지만, 움직이는 피스톤(블록 엔티티)은 쉬어
     * moving_piston 에 머문다. 다른 곳을 /forceload 하면 다시 돌아 끝까지 밀린다.
     */
    @Test
    void emptyDimensionPausesBlockEntitiesButNotScheduledTicks() throws Exception {
        world();
        for (int i = 0; i < 300; i++) w.tickEmptyTime();
        w.addTicket(0, 0, 2, 1_000_000);   // 차원을 깨우지 않는 티켓: 예약 틱은 돈다
        placeDevice(0);
        ticks(20);
        assertEquals(MOVING, device(0));

        w.setChunkForced(60, 60, true);
        ticks(5);
        assertEquals(EXTENDED, device(0));
    }

    /** 서버 배선: 전역 틱이 차원마다 emptyTime 을 센다. */
    @Test
    void serverWiresEmptyTime() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        var core = org.domi.furnace.server.TestServers.core(tmp, sched);
        World world = core.world();
        for (int i = 0; i < 299; i++) core.tick();
        assertFalse(world.emptyIdle());
        core.tick();
        assertTrue(world.emptyIdle(), "world.tick-when-empty=auto, Bukkit 플러그인 없음: 바닐라대로 300 번째 전역 틱부터 쉰다");

        var d = org.domi.furnace.server.config.OperatorOptions.DEFAULT;
        try {
            org.domi.furnace.server.config.OperatorOptions.install(new org.domi.furnace.server.config.OperatorOptions(d.strictChatOrder(),
                    d.unsignedChatAsSystem(), d.serverBrand(), d.announceSleepStatus(), d.confirmInterrupt(), d.interruptConfirmSeconds(),
                    d.motdFormat(), d.gravityBlockPortalDupe(), d.sendNamespacedCommands(), d.commandRegionDrain(), "always"));
            core.tick();
            assertFalse(world.emptyIdle(), "always(Paper 기본): 비어도 돈다");
            for (int i = 0; i < 400; i++) core.tick();
            assertFalse(world.emptyIdle());
        } finally {
            org.domi.furnace.server.config.OperatorOptions.install(null);
        }
    }

    /** 설정 키 world.tick-when-empty: auto(기본)·vanilla·always, 그 밖은 기동 오류. */
    @Test
    void tickWhenEmptyOption() throws Exception {
        java.nio.file.Path f = tmp.resolve("furnace.properties");
        java.nio.file.Files.writeString(f, "world.tick-when-empty=Vanilla\n");
        assertEquals("vanilla", org.domi.furnace.server.config.OperatorOptions.load(f).tickWhenEmpty());
        java.nio.file.Files.writeString(f, "server-brand=X\n");
        assertEquals("auto", org.domi.furnace.server.config.OperatorOptions.load(f).tickWhenEmpty());
        java.nio.file.Files.writeString(f, "world.tick-when-empty=sometimes\n");
        assertThrows(IllegalArgumentException.class, () -> org.domi.furnace.server.config.OperatorOptions.load(f));
    }
}
