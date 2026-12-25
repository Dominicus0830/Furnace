// 1.21.3 엔더 진주: 주인이 다른 차원에 있어도 진주가 닿은 자리로 데려오고, 나는 진주는 플레이어와 함께 저장돼 다시 접속하면 제 차원에서 이어 난다.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.server.entity.ThrownEnderpearl;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.DimensionType;
import org.domi.furnace.server.world.Dimensions;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnderPearlTravelTest {

    /** 시험용 네더: 슈퍼플랫 높이를 쓰되 레벨 키는 네더. */
    static final DimensionType TEST_NETHER = new DimensionType("minecraft:the_nether", "minecraft:the_nether", -64, 384, 384,
            false, true, true, false, 8.0, 18000L, false, true, true, NoiseWorldSource.Dimension.NETHER);
    static final String NETHER = "minecraft:the_nether";
    static final String OVERWORLD = "minecraft:overworld";

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private World nether;
    private NetworkServer server;
    private int port;

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = TestServers.ioPool();
        nether = new World(TEST_NETHER, new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, 1, 4, 1, 2, 2, reg.directBits(), 7, io, io);
        nether.worldDir(tmp);
        Dimensions dims = new Dimensions();
        dims.register(core.world());
        dims.register(nether);
        core.dimensions(dims);
        core.world().startTicking();
        nether.startTicking();
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "t",
                null, null, core.lists(), null, null).core(core);
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        port = server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) server.stop();
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    /** 접속한 클라이언트를 대신해 받은 것을 버리고 순간이동을 확인해 주는 스레드. */
    private static void drain(TestClient c) {
        Thread t = new Thread(() -> {
            try {
                while (true) {
                    var f = c.poll(50);
                    if (f == null) continue;
                    if (org.domi.furnace.server.net.io.Types.readVarInt(f) == org.domi.furnace.server.net.protocol.play.SyncPlayerPosition.ID) {
                        int id = org.domi.furnace.server.net.io.Types.readVarInt(f);
                        c.write(0x00, b -> org.domi.furnace.server.net.io.Types.writeVarInt(b, id));
                    }
                }
            } catch (Exception closed) {
                // 연결이 닫혔다
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static void await(String what, BooleanSupplier ok) throws InterruptedException {
        for (int i = 0; i < 1500; i++) {
            if (ok.getAsBoolean()) return;
            Thread.sleep(10);
        }
        fail(what);
    }

    private Player joined(TestClient c) throws InterruptedException {
        drain(c);
        await("접속해서 region 에 들어간다", () -> core.playerByUuid(c.uuid) != null && core.playerByUuid(c.uuid).ownerRegion != null);
        return core.playerByUuid(c.uuid);
    }

    /** 그 월드의 (x, y, z)에 vy 로 떨어지는 진주를 던진 것으로 둔다. */
    private static ThrownEnderpearl pearl(World w, Player owner, double x, double y, double z, double vy) throws Exception {
        CompletableFuture<ThrownEnderpearl> made = new CompletableFuture<>();
        w.runAt(x, z, r -> {
            var level = r.level();
            ThrownEnderpearl e = new ThrownEnderpearl(level, level.nextEntityId());
            e.setPos(x, y, z);
            e.setOwner(owner);
            e.setDeltaMovement(0.0, vy, 0.0);
            level.addFreshEntity(e);
            made.complete(e);
        });
        return made.get(10, TimeUnit.SECONDS);
    }

    @Test
    void pearlBringsItsOwnerBackFromAnotherDimension() throws Exception {
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = joined(c);
            double px = p.x() + 5.0, pz = p.z();
            ThrownEnderpearl e = pearl(core.world(), p, px, 60.0, pz, 0.0);
            assertTrue(p.enderPearls().contains(e));
            await("진주가 날기 시작한다(둘레 청크를 붙든다)", () -> e.y() < 60.0);   // 막 접속해 옆 청크가 아직 틱을 돌지 않을 수 있다
            assertTrue(core.plugins().player(p).teleportNow(new Location(NETHER, 600.5, -60.0, -300.5, 0f, 0f)));
            await("네더로 갔다", () -> NETHER.equals(p.dimension()) && p.ownerRegion != null);
            await("진주가 주인을 오버월드로 데려온다", () -> OVERWORLD.equals(p.dimension()) && p.ownerRegion != null && p.x() == px && p.z() == pz);
            assertTrue(e.isRemoved());
            assertTrue(p.enderPearls().isEmpty());
        }
    }

    @Test
    void flyingPearlIsSavedWithItsOwnerAndFliesOnAfterRejoining() throws Exception {
        java.util.UUID id;
        ThrownEnderpearl e;
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = joined(c);
            id = c.uuid;
            nether.addTicket(37, -19, 2, 400);
            e = pearl(nether, p, 600.5, 300.0, -300.5, 1.0);
            assertTrue(p.enderPearls().contains(e));
        }
        await("나가면 진주를 월드에서 뺀다", e::isRemoved);
        await("진주를 플레이어 파일에 쓴다", () -> core.playerByUuid(id) == null && savedPearls(id) == 1);
        NbtCompound tag = (NbtCompound) PlayerData.load(tmp, id).root().getList("ender_pearls").get(0);
        assertEquals("minecraft:ender_pearl", tag.getString("id"));
        assertEquals(NETHER, tag.getString("ender_pearl_dimension"));

        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = joined(c);
            await("다시 접속하면 진주가 이어 난다", () -> p.enderPearls().size() == 1);
            ThrownEnderpearl back = p.enderPearls().iterator().next();
            assertEquals(e.uuid(), back.uuid());
            assertEquals(NETHER, back.level().dimension());
        }
    }

    private int savedPearls(java.util.UUID id) {
        var data = PlayerData.load(tmp, id);
        if (data == null) return 0;
        NbtList l = data.root().getList("ender_pearls");
        return l == null ? 0 : l.size();
    }
}
