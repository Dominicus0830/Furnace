// Paper Player#saveData·loadData(PlayerDataReload): 저장은 플레이어 파일만 쓰고 돌아오며, 다시 읽기는 그 파일을 살아 있는 플레이어에 입힌다.
// 인벤토리·경험치·위치는 파일 값으로 갈아 끼우고, 영속 데이터(BukkitValues)는 Paper readBukkitValues 처럼 덧쓴다(없는 키는 남긴다).
// 연결 이벤트 루프는 시험 스레드다(ConcurrentEmbeddedChannel). region 은 스스로 틱하지 않는다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.ConnectionHandler;
import org.domi.furnace.server.net.ServerLoginContextAccess;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerSaveLoadDataTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final int HOT0 = 36;

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private EmbeddedChannel ch;
    private ConnectionHandler handler;
    private Player p;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
        join();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (ch != null) ch.close();
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private static ByteBuf frame(int id, Consumer<ByteBuf> body) {
        ByteBuf b = Unpooled.buffer();
        Types.writeVarInt(b, id);
        if (body != null) body.accept(b);
        return b;
    }

    private Object field(String name) throws Exception {
        Field f = ConnectionHandler.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(handler);
    }

    private void join() throws Exception {
        var login = ServerLoginContextAccess.offline("t").core(core);
        handler = new ConnectionHandler(login, -1, sched, core.world(), core.world().entityIds());
        ch = new ConcurrentEmbeddedChannel(handler);
        ch.writeInbound(frame(0x00, b -> { Types.writeVarInt(b, org.domi.furnace.api.GameVersion.PROTOCOL); Types.writeString(b, "localhost"); b.writeShort(25565); Types.writeVarInt(b, 2); }));
        ch.writeInbound(frame(0x00, b -> { Types.writeString(b, "Tester"); Types.writeUuid(b, new UUID(0, 0)); }));
        ch.writeInbound(frame(0x03, null));
        ch.writeInbound(frame(0x07, b -> Types.writeVarInt(b, 0)));
        ch.writeInbound(frame(0x03, null));
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!(boolean) field("spawnChunksDelivered")) {
            ch.runPendingTasks();
            assertTrue(System.nanoTime() < deadline, "스폰 청크 전달이 끝나지 않음");
            Thread.sleep(20);
        }
        ch.writeInbound(frame(0x00, b -> Types.writeVarInt(b, 1)));
        ch.writeInbound(frame(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_LOADED, b -> { }));
        ch.runPendingTasks();
        p = (Player) field("player");
        assertNotNull(p);
        double sx = (double) field("ix"), sz = (double) field("iz");
        var rp = new org.domi.furnace.api.sched.RegionPos(Math.floorDiv((int) Math.floor(sx), 16), Math.floorDiv((int) Math.floor(sz), 16));
        sched.region(rp).execute(() -> { }).get();
        p.drainPending();
    }

    /** 연결(시험 스레드)·플레이어 region 을 돌리며 끝나기를 기다린다. */
    private <T> T await(CompletableFuture<T> f) throws Exception {
        long dl = System.nanoTime() + 10_000_000_000L;
        while (!f.isDone()) {
            assertTrue(System.nanoTime() < dl, "끝나지 않음");
            ch.runPendingTasks();
            core.world().submitAtChunk(p.chunkPos(), r -> { r.tick(); return null; }).get(30, TimeUnit.SECONDS);
            Thread.sleep(10);
        }
        return f.get();
    }

    private <T> T onRegion(java.util.function.Supplier<T> s) throws Exception {
        return core.world().submitAtChunk(p.chunkPos(), r -> s.get()).get(30, TimeUnit.SECONDS);
    }

    @Test
    void saveThenLoadRestoresFileStateAndMergesPersistentData() throws Exception {
        var ph = host.player(p);
        var stone = B.stack("minecraft:stone", 5);
        double x0 = p.x(), z0 = p.z();
        onRegion(() -> {
            p.inventory().set(HOT0, stone);
            p.vitals().giveExperienceLevels(7);
            p.withPersistentData(c -> { c.putString("test:a", "1"); return null; });
            return null;
        });
        assertNull(await(ph.saveData()));
        var root = PlayerData.readRoot(core.world().worldDir(), p.uuid());
        assertEquals(7, root.getIntOr0("XpLevel"), "저장이 돌아온 뒤 파일은 지금 상태다");
        assertTrue(root.contains("BukkitValues"));
        double sx = (Double) root.getList("Pos").get(0), sz = (Double) root.getList("Pos").get(2);

        onRegion(() -> {
            p.inventory().set(HOT0, B.stack("minecraft:dirt", 2));
            p.vitals().giveExperienceLevels(3);
            p.withPersistentData(c -> { c.putString("test:b", "2"); return null; });
            return null;
        });
        p.teleportTo(x0 + 3, p.y(), z0 + 3, 0, 0);
        ch.runPendingTasks();
        assertTrue(await(ph.loadData()), "파일이 있으면 true");
        assertEquals(onRegion(() -> p.inventory().get(HOT0).itemId()), stone.itemId(), "인벤토리는 파일 값으로");
        assertEquals(5, onRegion(() -> p.inventory().get(HOT0).count()));
        assertEquals(7, (int) onRegion(() -> p.vitals().xpLevel()), "경험치는 파일 값으로");
        assertEquals("1", p.withPersistentData(c -> c.tags().get("test:a")));
        assertEquals("2", p.withPersistentData(c -> c.tags().get("test:b")), "파일에 없는 영속 데이터 키는 남는다(Paper readBukkitValues)");
        ch.runPendingTasks();   // 보정 텔레포트는 연결 스레드에서
        assertEquals(sx, (double) field("ix"), 1e-6, "위치는 파일의 자리로 보정 텔레포트");
        assertEquals(sz, (double) field("iz"), 1e-6);
    }

    @Test
    void loadWithoutFileChangesNothing() throws Exception {
        var ph = host.player(p);
        Path dir = core.world().worldDir().resolve("playerdata");
        assertTrue(PlayerData.awaitIo(10, TimeUnit.SECONDS));
        Files.deleteIfExists(dir.resolve(p.uuid() + ".dat"));
        Files.deleteIfExists(dir.resolve(p.uuid() + ".dat_old"));
        onRegion(() -> { p.vitals().giveExperienceLevels(4); return null; });
        assertFalse(await(ph.loadData()), "파일이 없으면 false — Paper 처럼 아무것도 하지 않는다");
        assertEquals(4, (int) onRegion(() -> p.vitals().xpLevel()));
    }
}
