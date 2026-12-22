// 접속은 끝났지만 스폰 청크가 아직 만들어지는 중인 플레이어를 옮긴다(/tp 같은 월드·다른 차원, 플러그인). 바닐라는 접속하자마자 플레이어가 레벨에
// 있고 청크는 그 뒤에 오므로 바로 된다. 예전 Furnace 는 스폰 청크가 다 될 때까지 region 에 넣지 않아, 생성이 2초를 넘기면 /tp 가
// "could not find the region that owns the target" 으로 실패했다. 청크 생성을 붙잡아 둔 채 실제 소켓으로 본다.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.player.PlayerJoinEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.LevelChunkWithLight;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.Dimensions;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.domi.furnace.server.world.gen.WorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TeleportBeforeSpawnChunksTest {

    private static final double SLOW = 4000.5;                 // 조인 이벤트에서 여기로 보낸다 — 이 둘레 청크는 생성이 막혀 있다
    private static final double DX = 600.5, DY = -50.0, DZ = 600.5;
    private static final String NETHER = "minecraft:the_nether";

    /** x 가 100 청크를 넘는 곳은 문이 열릴 때까지 만들지 않는다. */
    private record SlowFarSource(WorldSource inner, CountDownLatch gate) implements WorldSource {
        @Override public ChunkColumn generate(int cx, int cz) {
            if (cx > 100) {
                try {
                    gate.await(60, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return inner.generate(cx, cz);
        }
    }

    @TempDir Path tmp;
    private final CountDownLatch gate = new CountDownLatch(1);
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private World nether;
    private NetworkServer server;
    private int port;
    private final FurnacePlugin plugin = new FurnacePlugin() {};

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched, reg -> new SlowFarSource(new SuperflatWorldSource(reg, 0), gate));
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = TestServers.ioPool();
        nether = new World(JoinWorldTeleportTest.TEST_NETHER, new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, 1, 4, 1, 2, 2,
                reg.directBits(), 7, io, io);
        nether.worldDir(tmp);
        Dimensions dims = new Dimensions();
        dims.register(core.world());
        dims.register(nether);
        core.dimensions(dims);
        core.world().startTicking();
        nether.startTicking();
        org.domi.furnace.server.TestPluginContexts.init(plugin, core.plugins(), "tbs", tmp);
        plugin.setEnabled(true);
        core.plugins().eventsImpl().subscribe(plugin, PlayerJoinEvent.class,
                e -> assertTrue(e.player().teleportNow(new Location("minecraft:overworld", SLOW, -50.0, 0.5, 0f, 0f))));
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "t",
                null, null, core.lists(), null, null).core(core);
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        port = server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        gate.countDown();
        core.plugins().eventsImpl().unregisterAll(plugin);
        if (server != null) server.stop();
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    /** 접속해 막힌 자리에서 스폰 청크를 기다리는 플레이어. */
    private Player joinWaiting(TestClient c) throws Exception {
        until(() -> {
            Player q = core.playerByUuid(c.uuid);
            return q != null && q.x() == SLOW;
        }, "조인 이벤트에서 막힌 자리로");
        Player p = core.playerByUuid(c.uuid);
        Thread.sleep(300);
        assertNull(p.ownerRegion, "스폰 청크가 아직이라 region 에 들어가지 않았다");
        return p;
    }

    private static void until(BooleanSupplier ok, String what) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!ok.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, what);
            Thread.sleep(10);
        }
    }

    private void command(String line) {
        var r = core.commands().performPrefixedCommandAsync(CommandSource.console(core), line).orTimeout(20, TimeUnit.SECONDS).join();
        assertTrue(r.success(), line + " → " + r);
    }

    /** (cx, cz) 청크가 올 때까지 읽는다. */
    private static void awaitChunk(TestClient c, int cx, int cz) throws Exception {
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (System.nanoTime() < deadline) {
            ByteBuf f = c.poll(50);
            if (f == null) continue;
            if (Types.readVarInt(f) == LevelChunkWithLight.ID && f.readInt() == cx && f.readInt() == cz) return;
        }
        fail("청크 (" + cx + ", " + cz + ") 가 오지 않았다");
    }

    @Test
    void tpCommandMovesPlayerStillWaitingForSpawnChunks() throws Exception {
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = joinWaiting(c);
            command("tp Alex " + DX + " " + DY + " " + DZ);
            until(() -> p.x() == DX && p.z() == DZ && p.ownerRegion != null, "목적지로 옮겨졌다: " + p.x() + ", " + p.z());
            gate.countDown();
            awaitChunk(c, 37, 37);
            assertEquals(DX, p.x());
        }
    }

    @Test
    void tpToOtherDimensionWhileWaitingForSpawnChunks() throws Exception {
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = joinWaiting(c);
            command("execute in " + NETHER + " run tp Alex " + DX + " " + DY + " " + DZ);
            until(() -> NETHER.equals(p.dimension()) && p.x() == DX, "네더로 옮겨졌다: " + p.dimension() + " " + p.x());
            gate.countDown();   // 시험 월드는 고정 속도 전송이라 앞 배치(오버월드 청크)가 끝나야 다음 배치를 연다
            awaitChunk(c, 37, 37);
        }
    }

    @Test
    void pluginTeleportWhileWaitingForSpawnChunks() throws Exception {
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = joinWaiting(c);
            assertTrue(core.plugins().player(p).teleportNow(new Location("minecraft:overworld", DX, DY, DZ, 0f, 0f)));
            until(() -> p.x() == DX && p.ownerRegion != null, "떠난 자리의 청크를 기다리지 않고 목적지로");
            assertTrue(core.plugins().player(p).teleportNow(new Location(NETHER, DX, DY, DZ, 0f, 0f)));
            until(() -> NETHER.equals(p.dimension()), "네더로");
        }
    }

    /** 옮기지 않으면 예전대로 스폰 청크가 다 된 뒤에 들어간다. */
    @Test
    void withoutTeleportItStillWaitsForSpawnChunks() throws Exception {
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = joinWaiting(c);
            gate.countDown();
            awaitChunk(c, 250, 0);
            until(() -> p.ownerRegion != null, "청크가 온 뒤 들어간다");
        }
    }
}
