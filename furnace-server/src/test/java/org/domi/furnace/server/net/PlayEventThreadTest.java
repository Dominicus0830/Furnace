// 게임 중 이벤트(언어·채널·메시지·리소스 팩·창·리스폰)가 네트워크 스레드가 아니라 플레이어 region 의 틱 스레드에서 돌고, 처리기가 막혀도 다른 접속이 멈추지
// 않으며, 틱 스레드에서 창 열기 결과를 기다려도 서지 않는지. 퇴장 이벤트 안 다른 월드 텔레포트가 저장에 남는지.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.event.inventory.InventoryCloseEvent;
import org.domi.furnace.api.event.inventory.InventoryOpenEvent;
import org.domi.furnace.api.event.player.PlayerChannelEvent;
import org.domi.furnace.api.event.player.PlayerCommandSendEvent;
import org.domi.furnace.api.event.player.PlayerLocaleChangeEvent;
import org.domi.furnace.api.event.player.PlayerQuitEvent;
import org.domi.furnace.api.event.player.PlayerResourcePackStatusEvent;
import org.domi.furnace.api.event.player.PlayerRespawnEvent;
import org.domi.furnace.api.event.player.PluginMessageEvent;
import org.domi.furnace.api.menu.BlockMenu;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.sched.GlobalThread;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(60)
class PlayEventThreadTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;
    private int port;
    private final FurnacePlugin plugin = new FurnacePlugin() {};
    private final List<String> log = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
        org.domi.furnace.server.TestPluginContexts.init(plugin, core.plugins(), "pet", tmp);
        plugin.setEnabled(true);
        TestClient.answerEchoes(core, plugin);
        ServerLoginContext login = new ServerLoginContext(false, false, true, false, false, true, 20, "t",
                null, null, core.lists(), null, null).core(core);
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        port = server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        core.plugins().eventsImpl().unregisterAll(plugin);
        if (server != null) server.stop();
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    private String where() {
        return GlobalThread.isGlobalThread() ? "global" : sched.isTickThread() ? "region" : Thread.currentThread().getName();
    }

    private <E extends Event> void on(Class<E> type, Consumer<E> h) {
        core.plugins().eventsImpl().subscribe(plugin, type, e -> {
            log.add(type.getSimpleName() + " " + where());
            h.accept(e);
        });
    }

    private static void until(BooleanSupplier c, String what) throws InterruptedException {
        for (int i = 0; i < 1000 && !c.getAsBoolean(); i++) Thread.sleep(10);
        assertTrue(c.getAsBoolean(), what);
    }

    private Player online(TestClient c) throws InterruptedException {
        until(() -> core.playerByUuid(c.uuid) != null && core.playerByUuid(c.uuid).ownerRegion != null, "월드에 들어온다");
        return core.playerByUuid(c.uuid);
    }

    private static void payload(TestClient c, String channel, String body) throws Exception {
        c.write(PacketIds.PLAY_SERVERBOUND_CUSTOM_PAYLOAD, b -> {
            Types.writeString(b, channel);
            b.writeBytes(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        });
    }

    /** 채널·메시지는 전역 스레드에서 보낸 순서대로, 리소스 팩·언어는 region 틱 스레드에서 보낸 순서대로. */
    @Test
    void packetEventsRunOnServerThreadsInOrder() throws Exception {
        on(PlayerChannelEvent.class, e -> { });
        List<String> bodies = new CopyOnWriteArrayList<>();
        on(PluginMessageEvent.class, e -> bodies.add(new String(e.data(), java.nio.charset.StandardCharsets.UTF_8)));
        on(PlayerResourcePackStatusEvent.class, e -> { });
        List<String> locales = new CopyOnWriteArrayList<>();
        on(PlayerLocaleChangeEvent.class, e -> locales.add((e.player().locale() + "->" + e.locale()).toLowerCase(java.util.Locale.ROOT)));
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            payload(c, "minecraft:register", "my:chan");
            for (int i = 0; i < 20; i++) payload(c, "my:chan", "m" + i);
            c.write(PacketIds.PLAY_SERVERBOUND_RESOURCE_PACK, b -> { Types.writeUuid(b, new UUID(1, 2)); Types.writeVarInt(b, 3); });
            c.write(PacketIds.PLAY_SERVERBOUND_CLIENT_INFORMATION, b -> {
                Types.writeString(b, "ko_kr");
                b.writeByte(8);
                Types.writeVarInt(b, 0);
                b.writeBoolean(true);
                b.writeByte(0x7F);
                Types.writeVarInt(b, 1);
                b.writeBoolean(false);
                b.writeBoolean(true);
            });
            until(() -> "ko_kr".equals(p.locale()), "언어가 바뀐다");
            until(() -> bodies.size() == 20, "메시지가 모두 온다");
        }
        List<String> sent = new java.util.ArrayList<>();
        for (int i = 0; i < 20; i++) sent.add("m" + i);
        assertEquals(sent, bodies);
        assertEquals("PlayerChannelEvent global", log.stream().filter(s -> s.contains("Channel") || s.contains("Message")).findFirst().orElseThrow());
        assertTrue(log.stream().filter(s -> s.startsWith("PluginMessageEvent")).allMatch("PluginMessageEvent global"::equals), log.toString());
        assertEquals(List.of("PlayerResourcePackStatusEvent region", "PlayerLocaleChangeEvent region"), log.stream().filter(s -> s.endsWith(" region")).toList());
        assertEquals(List.of("en_us->ko_kr"), locales);
    }

    /** 창 이벤트는 여는 길·닫는 까닭과 관계없이 region 틱 스레드에서, 부른 순서대로. */
    @Test
    void windowEventsRunOnThePlayersRegion() throws Exception {
        on(InventoryOpenEvent.class, e -> { });
        on(InventoryCloseEvent.class, e -> { });
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            var api = core.plugins().player(p);
            assertTrue(api.openBlockMenu(BlockMenu.CRAFTING_TABLE, 0, 0, 0, true).get(10, TimeUnit.SECONDS));
            assertTrue(api.openBlockMenu(BlockMenu.ANVIL, 0, 0, 0, true).get(10, TimeUnit.SECONDS));   // OPEN_NEW
            api.closeContainer();
            until(() -> !p.hasOpenContainer(), "창이 닫힌다");
            assertTrue(api.openBlockMenu(BlockMenu.LOOM, 0, 0, 0, true).get(10, TimeUnit.SECONDS));
            core.world().runAt(p.x(), p.z(), r -> p.vitals().kill());   // DEATH
            until(() -> !p.hasOpenContainer(), "죽으면 창이 닫힌다");
        }
        assertEquals(List.of("InventoryOpenEvent region", "InventoryCloseEvent region", "InventoryOpenEvent region", "InventoryCloseEvent region",
                "InventoryOpenEvent region", "InventoryCloseEvent region"), log);
    }

    /** 닫기를 부르고 바로 엔더 상자를 열면(EssentialsX /enderchest) 부른 순서대로 — 늦게 돈 닫기가 새 창을 닫지 않는다. */
    @Test
    void closingThenOpeningTheEnderChestKeepsTheNewWindow() throws Exception {
        on(InventoryOpenEvent.class, e -> { });
        on(InventoryCloseEvent.class, e -> { });
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            var api = core.plugins().player(p);
            sched.global().submit(() -> {
                api.closeContainer();
                api.openEnderChest(api);
                return null;
            }).get(15, TimeUnit.SECONDS);
            until(p::hasOpenContainer, "엔더 상자가 열린다");
            Thread.sleep(300);
            assertTrue(p.hasOpenContainer(), "앞서 부른 닫기가 새 창을 닫지 않는다");
        }
        assertEquals("InventoryOpenEvent region", log.get(0));
    }

    /** 틱 스레드(전역·region)에서 창 열기 결과를 기다려도 서지 않는다 — 앞서 부른 닫기도 뒤로 밀리지 않는다. */
    @Test
    void openingAWindowAndWaitingOnATickThreadDoesNotStall() throws Exception {
        on(InventoryOpenEvent.class, e -> { });
        on(InventoryCloseEvent.class, e -> { });
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            var api = core.plugins().player(p);
            java.util.function.Supplier<String> open = () -> {
                try {
                    api.closeContainer();
                    long t0 = System.nanoTime();
                    boolean ok = api.openBlockMenu(BlockMenu.CRAFTING_TABLE, 0, 0, 0, true).get(5, TimeUnit.SECONDS);
                    return ok + " " + p.hasOpenContainer() + " " + ((System.nanoTime() - t0) / 1_000_000_000L);
                } catch (Exception ex) {
                    return ex.toString();
                }
            };
            assertEquals("true true 0", sched.global().submit(open::get).get(15, TimeUnit.SECONDS));
            assertEquals("true true 0", core.world().submitAtChunk(org.domi.furnace.server.world.ChunkPos.ofBlock(p.x(), p.z()), r -> open.get()).get(15, TimeUnit.SECONDS));
            Thread.sleep(300);
            assertTrue(p.hasOpenContainer(), "늦게 온 닫기가 새 창을 닫지 않는다");
        }
    }

    private static void respawn(TestClient c) throws Exception {
        c.write(PacketIds.PLAY_SERVERBOUND_CLIENT_COMMAND, b -> Types.writeVarInt(b, 0));
    }

    private Player dead(TestClient c) throws Exception {
        Player p = online(c);
        core.world().runAt(p.x(), p.z(), r -> p.vitals().kill());
        until(() -> p.vitals().isDeadOrDying(), "죽는다");
        return p;
    }

    /** ChunkMap.addEntity(플레이어): 접속하거나 되살아나면 움직이지 않아도 둘레의 엔티티가 보인다. 죽고 20틱 뒤에는 보지 않는다. */
    @Test
    void entitiesAreTrackedAgainAfterRespawnWithoutMoving() throws Exception {
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            var pig = new java.util.concurrent.CompletableFuture<org.domi.furnace.server.entity.Entity>();
            var spawn = core.world().defaultSpawn();
            core.world().runAt(p.x(), p.z(), r -> {
                var e = org.domi.furnace.server.entity.Entities.create(r.level(), "minecraft:pig");
                ((org.domi.furnace.server.entity.Mob) e).setNoAi(true);
                e.setPos(spawn.playerX() + 2, spawn.playerY(), spawn.playerZ() + 2);
                r.level().addFreshEntity(e);
                pig.complete(e);
            });
            var e = pig.get(10, TimeUnit.SECONDS);
            until(() -> e.tracker.viewersAnyThread().contains(p), "놓은 엔티티가 보인다");
            core.world().runAt(p.x(), p.z(), r -> p.vitals().kill());
            until(() -> p.chunkUntracked() && e.tracker.viewersAnyThread().isEmpty(), "죽고 20틱 뒤 추적에서 빠진다");
            respawn(c);
            until(() -> p.vitals().health() > 0 && e.tracker.viewersAnyThread().contains(p), "되살아나면 다시 보인다");
        }
    }

    /** 리스폰 처리기는 region 틱 스레드에서 돌아 블록을 바로 읽고, 바꾼 자리로 되살아난다. 막힌 동안에도 다른 접속의 응답은 온다. */
    @Test
    void respawnEventRunsOnARegionAndDoesNotStallOtherConnections() throws Exception {
        CountDownLatch gate = new CountDownLatch(1), entered = new CountDownLatch(1);
        Location to = new Location("minecraft:overworld", 40.5, -50, 44.5, 90f, 0f);
        List<String> block = new CopyOnWriteArrayList<>();
        on(PlayerRespawnEvent.class, e -> {
            try {
                var l = e.respawnLocation();
                block.add(String.valueOf(org.domi.furnace.server.world.RegionBorrow.claimChunk(core.world(), (int) Math.floor(l.x()) >> 4, (int) Math.floor(l.z()) >> 4)));
                entered.countDown();
                gate.await(20, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
            e.respawnLocation(to);
        });
        int n = 2 * Runtime.getRuntime().availableProcessors();
        List<TestClient> others = new java.util.ArrayList<>();
        try (TestClient c = TestClient.join(port, "Alex")) {
            for (int i = 0; i < n; i++) others.add(TestClient.join(port, "Bot" + i));
            Player p = dead(c);
            respawn(c);
            assertTrue(entered.await(15, TimeUnit.SECONDS));
            for (TestClient o : others) o.echo(7);
            for (TestClient o : others) assertEquals(7, o.awaitEcho());
            c.echo(9);   // 맡긴 동안 온 패킷은 리스폰 뒤에
            assertEquals(1, gate.getCount());
            gate.countDown();
            c.await(org.domi.furnace.server.net.protocol.play.Respawn.ID);
            assertEquals(9, c.awaitEcho());
            until(() -> p.vitals().health() > 0 && Math.abs(p.x() - to.x()) < 0.01, "바꾼 자리로 되살아난다");
        } finally {
            gate.countDown();
            for (TestClient o : others) o.close();
        }
        assertEquals(List.of("PlayerRespawnEvent region"), log);
        assertEquals(List.of("true"), block);
    }

    /** 크레딧 화면을 닫고 돌아올 때도 PlayerRespawnEvent(END_PORTAL) — 지닌 것을 그대로 두고 처리기가 바꾼 자리로 간다. */
    @Test
    void closingTheCreditsAsksTheRespawnEvent() throws Exception {
        List<String> seen = new CopyOnWriteArrayList<>();
        on(PlayerRespawnEvent.class, e -> {
            seen.add(e.reason() + " " + e.isWorldSpawn());
            e.respawnLocation(new Location("minecraft:overworld", 40.5, -50, 44.5, 90f, 0f));
        });
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            core.world().submitAtChunk(org.domi.furnace.server.world.ChunkPos.ofBlock(p.x(), p.z()), r -> {
                p.vitals().setHealthValue(7f);
                return p.wonGame = true;
            }).get(15, TimeUnit.SECONDS);
            respawn(c);
            until(() -> !p.wonGame && Math.abs(p.x() - 40.5) < 0.01, "바꾼 자리로 돌아온다");
            assertEquals(7f, p.vitals().health());
        }
        assertEquals(List.of("END_PORTAL true"), seen);
    }

    /** 리스폰 처리기가 도는 중에 끊기면 리스폰이 끝난 뒤 퇴장이 돌고 접속자 목록에 남지 않는다. */
    @Test
    void closingDuringTheRespawnEventQuitsAfterwards() throws Exception {
        CountDownLatch gate = new CountDownLatch(1), entered = new CountDownLatch(1);
        on(PlayerRespawnEvent.class, e -> {
            entered.countDown();
            try {
                gate.await(20, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
        });
        on(PlayerQuitEvent.class, e -> { });
        try (TestClient c = TestClient.join(port, "Alex")) {
            dead(c);
            respawn(c);
            assertTrue(entered.await(15, TimeUnit.SECONDS));
            c.close();
            Thread.sleep(200);
            assertEquals(List.of("PlayerRespawnEvent region"), log);
            gate.countDown();
            until(() -> core.playerByUuid(c.uuid) == null, "접속자 목록에서 빠진다");
        }
        assertEquals(List.of("PlayerRespawnEvent region", "PlayerQuitEvent global"), log);
    }

    /** 명령 트리 이벤트는 전역 스레드. 접속은 그대로 끝까지 간다. */
    @Test
    void commandTreeEventsRunOnTheGlobalThread() throws Exception {
        on(PlayerCommandSendEvent.class, e -> { });
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            until(() -> log.contains("PlayerCommandSendEvent global"), "명령 트리: " + log);
            int before = log.size();
            core.sendPlayerPermissionLevel(p);   // 틱 스레드 밖(차원 이동·비동기 updateCommands 꼴)
            until(() -> log.size() > before, "다시 보낸다");
        }
        assertTrue(log.stream().allMatch(l -> l.endsWith(" global")), log.toString());
    }

    /** 명령 트리를 고치는 처리기가 막혀 있어도 그것을 시킨 region 틱은 기다리지 않는다(부활·차원 이동 때마다 틱이 멈추면 안 된다). */
    @Test
    void regionTicksDoNotWaitForTheCommandTree() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), gate = new CountDownLatch(1);
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            on(org.domi.furnace.api.event.player.AsyncPlayerSendCommandsEvent.class, e -> {
                if (e.hasFiredAsync()) return;
                entered.countDown();
                try {
                    assertTrue(gate.await(15, TimeUnit.SECONDS));
                } catch (InterruptedException x) {
                    throw new AssertionError(x);
                }
            });
            on(PlayerCommandSendEvent.class, e -> { });
            CountDownLatch returned = new CountDownLatch(1);
            p.runOnOwner(() -> {
                core.sendPlayerPermissionLevel(p);
                returned.countDown();
            });
            assertTrue(entered.await(15, TimeUnit.SECONDS));
            assertTrue(returned.await(5, TimeUnit.SECONDS), "region 틱은 이어진다");
            gate.countDown();
            until(() -> log.contains("PlayerCommandSendEvent global"), "두 이벤트가 차례로 불린다: " + log);
        }
        assertEquals(3, log.size(), log.toString());
        assertTrue(log.get(0).startsWith("AsyncPlayerSendCommandsEvent Furnace Async Command Builder"), log.get(0));
        assertEquals(List.of("AsyncPlayerSendCommandsEvent global", "PlayerCommandSendEvent global"), log.subList(1, 3));
    }
}
