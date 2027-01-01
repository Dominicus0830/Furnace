package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.domi.furnace.api.event.player.PlayerQuitEvent;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.ConnectionHandler;
import org.domi.furnace.server.net.ServerLoginContextAccess;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 죽음과 접속 끊김·되살리기가 겹칠 때 아이템이 늘지도 줄지도 않는다.
 * 바닐라는 한 스레드라 죽음(떨구고 비우기)·퇴장 저장·되살리기가 겹치지 않는다. region 은 스스로 틱하지 않고, 이벤트 루프는 시험 스레드다.
 */
class DeathQuitItemTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final int HOT0 = 36;

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();
    private EmbeddedChannel ch;
    private ConnectionHandler handler;
    private Player p;
    private double[] home;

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
        plugin.setEnabled(true);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
        join();
        p.vitals().setGameMode(GameMode.SURVIVAL);
        home = new double[] {p.x(), p.y(), p.z()};
        drain();
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        if (ch != null) ch.close();
        org.domi.furnace.server.entity.PlayerData.awaitPendingSaves(10, TimeUnit.SECONDS);   // region 이 닫히기 전에 — 닫힌 뒤에는 5초 한도를 기다린다
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    // ------------------------------------------------------------------ 도우미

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
        ch.writeInbound(frame(PacketIds.PLAY_SERVERBOUND_ACCEPT_TELEPORTATION, b -> Types.writeVarInt(b, 1)));
        ch.runPendingTasks();
        p = (Player) field("player");
        assertNotNull(p);
        double sx = (double) field("ix"), sz = (double) field("iz");
        var rp = new org.domi.furnace.api.sched.RegionPos(Math.floorDiv((int) Math.floor(sx), 16), Math.floorDiv((int) Math.floor(sz), 16));
        sched.region(rp).execute(() -> { }).get();
        p.drainPending();
    }

    private void tick(int n) throws Exception {
        for (int i = 0; i < n; i++) core.world().submitAtChunk(p.chunkPos(), r -> { r.tick(); return null; }).get(30, TimeUnit.SECONDS);
    }

    private void drain() {
        ch.runPendingTasks();
        Object o;
        while ((o = ch.readOutbound()) != null) ((ByteBuf) o).release();
    }

    private void send(ByteBuf f) { ch.writeInbound(f); }

    private <T> T at(java.util.function.Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    /** 플레이어 region 스레드를 잡아 둔다 — 그 사이 보낸 패킷의 region 작업은 큐에서 기다리고, 이벤트 루프 일은 바로 돈다. */
    private CountDownLatch holdRegion() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        core.world().submitAtChunk(p.chunkPos(), r -> {
            entered.countDown();
            try { release.await(30, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return null;
        });
        assertTrue(entered.await(10, TimeUnit.SECONDS));
        return release;
    }

    private PlayerData.Snapshot savedSnapshot() throws Exception {
        long dl = System.nanoTime() + 5_000_000_000L;
        PlayerData.Snapshot s = null;
        while (System.nanoTime() < dl && (s = PlayerData.load(core.world().worldDir(), p.uuid())) == null) Thread.sleep(20);
        assertNotNull(s, "퇴장 저장이 없다");
        return s;
    }

    /** 처음 선 자리(되살아나면 다른 데 선다) 근처 바닥의 아이템 엔티티 개수 합. */
    private int floorCount(String item) throws Exception {
        int id = B.stack(item, 1).itemId();
        return at(r -> {
            int n = 0;
            var box = new AABB(home[0] - 16, home[1] - 16, home[2] - 16, home[0] + 16, home[1] + 16, home[2] + 16);
            for (var e : r.level().getEntities(null, box, x -> x instanceof ItemEntity)) {
                var s = ((ItemEntity) e).getItem();
                if (s.itemId() == id && !e.isRemoved()) n += s.count();
            }
            return n;
        });
    }

    private int invCount(String item) {
        int id = B.stack(item, 1).itemId(), n = 0;
        for (ItemStack s : p.inventory().snapshot()) if (!s.isEmpty() && s.itemId() == id) n += s.count();
        return n;
    }

    private int saved(String item) throws Exception {
        int id = B.stack(item, 1).itemId(), n = 0;
        for (ItemStack s : savedSnapshot().slots()) if (s != null && !s.isEmpty() && s.itemId() == id) n += s.count();
        return n;
    }

    /** region 작업과 이벤트 루프 일을 번갈아 다 돌린다. */
    private void settle() throws Exception {
        for (int i = 0; i < 6; i++) {
            at(r -> null);
            ch.runPendingTasks();
            tick(1);
        }
    }

    // ------------------------------------------------------------------ 죽음 + 끊김

    /** 바닥에 있거나 저장에 있거나 — 둘 가운데 하나다. */
    @Test
    void killedInQuitEventDropsOnceAndSavesEmpty() throws Exception {
        host.eventsImpl().subscribe(plugin, PlayerQuitEvent.class, e -> p.vitals().setHealth(0));
        p.inventory().set(HOT0, B.stack("minecraft:diamond", 64));
        CountDownLatch release = holdRegion();
        ch.close();
        release.countDown();
        settle();
        assertEquals(0, saved("minecraft:diamond"), "저장");
        assertEquals(64, floorCount("minecraft:diamond"), "바닥");
    }

    /** region 에서 죽는 것이 먼저, 퇴장 저장이 그 바로 뒤: 저장은 떨구고 비운 뒤의 인벤토리다. */
    @Test
    void deathRightBeforeQuitSaveDropsOnce() throws Exception {
        p.inventory().set(HOT0, B.stack("minecraft:diamond", 64));
        CountDownLatch release = holdRegion();
        core.world().runAtChunk(p.chunkPos(), r -> p.vitals().setHealth(0));
        ch.close();
        release.countDown();
        settle();
        assertEquals(0, saved("minecraft:diamond"), "저장");
        assertEquals(64, floorCount("minecraft:diamond"), "바닥");
    }

    /** 퇴장 저장 뒤, region 이 플레이어를 빼기 전: 맞지 않고, 플러그인이 죽여도 떨어뜨리지 않는다(저장에 이미 있다). */
    @Test
    void deathAfterQuitSaveDropsNothing() throws Exception {
        p.inventory().set(HOT0, B.stack("minecraft:diamond", 64));
        CountDownLatch release = holdRegion();
        ch.close();
        boolean[] hurt = {true};
        core.world().runAtChunk(p.chunkPos(), r -> {
            hurt[0] = p.vitals().hurt(DamageType.byKey("generic_kill"), 1000.0F);
            p.vitals().setHealth(0);
        });
        release.countDown();
        settle();
        assertFalse(hurt[0], "끊긴 플레이어는 맞지 않는다");
        assertEquals(64, saved("minecraft:diamond"), "저장");
        assertEquals(0, floorCount("minecraft:diamond"), "바닥");
    }

    // ------------------------------------------------------------------ 죽는 순간의 다른 쓰기

    /** 때리다 가시에 죽는 것처럼, 죽은 뒤에도 그 일이 손의 스택을 마저 고쳐 쓴다 — 고친 것 하나만 떨어진다. */
    @Test
    void writeAfterDeathInSameTaskDoesNotReviveTheStack() throws Exception {
        p.inventory().set(HOT0, B.stack("minecraft:diamond_sword", 1));
        at(r -> {
            ItemStack held = p.inventory().get(HOT0);
            p.vitals().setHealth(0);
            p.inventory().set(HOT0, org.domi.furnace.server.item.ItemTools.withDamage(held, 5));
            return null;
        });
        settle();
        assertEquals(0, invCount("minecraft:diamond_sword"), "인벤토리");
        assertEquals(1, floorCount("minecraft:diamond_sword"), "바닥");
    }

    /** 처리기가 닳는 아이템을 다른 칸으로 옮기면(Paper 에서는 옮긴 것이 사본이고 옛 객체만 닳는다) 원래 칸에 되살아나지 않는다. */
    @Test
    void itemMovedByDamageEventIsNotWrittenBack() throws Exception {
        host.eventsImpl().subscribe(plugin, org.domi.furnace.api.event.player.PlayerItemDamageEvent.class, e -> {
            p.inventory().set(9, p.inventory().get(6));
            p.inventory().set(6, ItemStack.EMPTY);
        });
        tick(61);   // 접속 직후의 무적
        p.inventory().set(6, B.stack("minecraft:diamond_chestplate", 1));
        assertEquals(true, at(r -> (Boolean) p.vitals().hurt(DamageType.byKey("mob_attack"), 8.0F)));
        assertEquals(1, invCount("minecraft:diamond_chestplate"));
        assertTrue(p.inventory().get(6).isEmpty(), "옮긴 칸은 비어 있다");
    }

    /** 다른 스레드의 플러그인이 칸을 옮긴 직후(쓰기가 region 을 기다리는 사이) 죽는다: 옮긴 뒤의 목록이 떨어지고, 뒤늦게 되살아나지 않는다. */
    @Test
    void queuedPluginWritesApplyBeforeDeath() throws Exception {
        tick(1);
        p.inventory().set(HOT0, B.stack("minecraft:diamond", 64));
        var inv = host.player(p).inventory();
        CountDownLatch release = holdRegion();
        core.world().runAtChunk(p.chunkPos(), r -> p.vitals().setHealth(0));
        var item = inv.get(0).join();
        var worn = inv.set(39, item);
        var emptied = inv.set(0, org.domi.furnace.api.item.ItemStack.EMPTY);
        release.countDown();
        settle();
        worn.get(5, TimeUnit.SECONDS);
        emptied.get(5, TimeUnit.SECONDS);
        assertEquals(0, invCount("minecraft:diamond"), "인벤토리");
        assertEquals(64, floorCount("minecraft:diamond"), "바닥");
    }

    /** 명령(전역 스레드)이 바꾼 칸은 Paper 처럼 돌아오기 전에 적용된다. */
    @Test
    void commandWritesApplyBeforeReturning() throws Exception {
        tick(1);
        p.inventory().set(HOT0, B.stack("minecraft:diamond", 64));
        var inv = host.player(p).inventory();
        var done = new java.util.concurrent.CompletableFuture<Boolean>();
        sched.global().execute(() -> {
            try (var borrow = org.domi.furnace.server.world.RegionBorrow.open()) {
                boolean now = inv.set(39, inv.get(0).join()).isDone();
                now &= inv.set(0, org.domi.furnace.api.item.ItemStack.EMPTY).isDone();
                done.complete(now && p.inventory().get(HOT0).isEmpty());
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        assertTrue(done.get(10, TimeUnit.SECONDS), "바로 적용");
        assertEquals(64, invCount("minecraft:diamond"));
    }

    /** 명령이 칸을 읽고 나서 쓸 때까지 그 플레이어의 창 클릭은 기다린다. */
    @Test
    void clickWaitsWhileCommandHoldsWhatItRead() throws Exception {
        tick(1);
        p.inventory().set(HOT0, B.stack("minecraft:diamond", 64));
        var inv = host.player(p).inventory();
        var done = new java.util.concurrent.CompletableFuture<Void>();
        sched.global().execute(() -> {
            try (var borrow = org.domi.furnace.server.world.RegionBorrow.open()) {
                var hand = inv.get(0).join();
                // 읽은 뒤에 클릭이 온다: 그 칸을 통째로 커서로
                var clicked = core.world().submitAtChunk(new org.domi.furnace.server.world.ChunkPos((int) Math.floor(p.x()) >> 4, (int) Math.floor(p.z()) >> 4), r -> {
                    try (var held = p.menuLock().hold()) { p.inventoryMenu().setCarried(p.inventory().get(HOT0)); }
                    p.inventory().set(HOT0, org.domi.furnace.server.entity.ItemStack.EMPTY);
                    return null;
                });
                try { clicked.get(300, TimeUnit.MILLISECONDS); } catch (java.util.concurrent.TimeoutException wait) { }
                inv.set(39, hand).join();
                inv.set(0, org.domi.furnace.api.item.ItemStack.EMPTY).join();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        done.get(10, TimeUnit.SECONDS);
        settle();
        assertEquals(64, invCount("minecraft:diamond") + p.inventoryMenu().getCarried().count(), "늘었다");
    }

    // ------------------------------------------------------------------ 되살리기

    /** 바닐라 Player.remove: 커서와 인벤토리 창의 제작 격자는 되살아날 때 떨어진다 — 죽음을 넘겨 지니지 못한다. */
    @Test
    void cursorAndGridDropOnRespawn() throws Exception {
        p.inventory().set(1, B.stack("minecraft:diamond", 3));
        p.inventoryMenu().setCarried(B.stack("minecraft:diamond", 4));
        p.inventory().set(HOT0, B.stack("minecraft:diamond", 5));
        at(r -> { p.vitals().setHealth(0); return null; });
        settle();
        assertEquals(5, floorCount("minecraft:diamond"), "죽을 때는 인벤토리만");
        send(frame(PacketIds.PLAY_SERVERBOUND_CLIENT_COMMAND, b -> Types.writeVarInt(b, 0)));
        settle();
        assertFalse(p.vitals().isDeadOrDying(), "되살아났다");
        assertEquals(0, invCount("minecraft:diamond"), "인벤토리");
        assertTrue(p.inventoryMenu().getCarried().isEmpty(), "커서");
        assertEquals(12, floorCount("minecraft:diamond"), "바닥");
    }

    /** 죽자마자(떨구기가 아직 region 큐에 있을 때) 온 되살리기 요청: 떨군 뒤에 되살아나고 인벤토리는 빈다. */
    @Test
    void respawnWaitsForDrops() throws Exception {
        p.inventory().set(HOT0, B.stack("minecraft:diamond", 64));
        p.vitals().setHealth(0);
        CountDownLatch release = holdRegion();
        send(frame(PacketIds.PLAY_SERVERBOUND_CLIENT_COMMAND, b -> Types.writeVarInt(b, 0)));
        release.countDown();
        settle();
        assertFalse(p.vitals().isDeadOrDying(), "되살아났다");
        assertEquals(0, invCount("minecraft:diamond"), "인벤토리");
        assertEquals(64, floorCount("minecraft:diamond"), "바닥");
    }
}
