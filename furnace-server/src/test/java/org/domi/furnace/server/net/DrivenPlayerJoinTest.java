// 플러그인이 만든 플레이어를 소켓 없이 접속시키면 접속자가 되고(이벤트·목록·region 편입), 내보내면 보통 퇴장처럼 빠진다.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.event.inventory.InventoryCloseEvent;
import org.domi.furnace.api.event.player.PlayerConnectionCloseEvent;
import org.domi.furnace.api.event.player.PlayerCreateEvent;
import org.domi.furnace.api.event.player.PlayerJoinEvent;
import org.domi.furnace.api.event.player.PlayerQuitEvent;
import org.domi.furnace.api.event.player.PlayerSpawnLocationEvent;
import org.domi.furnace.api.menu.BlockMenu;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.SyncPlayerPosition;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.sched.GlobalThread;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(60)
class DrivenPlayerJoinTest {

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
        org.domi.furnace.server.TestPluginContexts.init(plugin, core.plugins(), "jqm", tmp);
        plugin.setEnabled(true);
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "t",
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

    private <E extends Event> void on(Class<E> type, Consumer<E> h) {
        core.plugins().eventsImpl().subscribe(plugin, type, e -> {
            log.add(type.getSimpleName() + (GlobalThread.isGlobalThread() ? "" : " on " + Thread.currentThread().getName()));
            h.accept(e);
        });
    }

    private static void until(BooleanSupplier c, String what) throws InterruptedException {
        for (int i = 0; i < 1000 && !c.getAsBoolean(); i++) Thread.sleep(10);
        assertTrue(c.getAsBoolean(), what);
    }

    private org.domi.furnace.server.entity.DrivenPlayer bot(java.util.UUID uuid, String name) {
        Player p = Player.detached(core.world().entityIds().next(), uuid, name, List.of(), "minecraft:overworld");
        var spawn = core.world().defaultSpawn();
        p.moveDetached(spawn.x() + 0.5, spawn.y() + 1, spawn.z() + 0.5, spawn.yaw(), 0f);
        return (org.domi.furnace.server.entity.DrivenPlayer) p;
    }

    @Test
    void placedPlayerIsOnlineUntilKickedAndSaved() throws Exception {
        on(PlayerCreateEvent.class, e -> { });
        on(PlayerJoinEvent.class, e -> { });
        on(PlayerQuitEvent.class, e -> { });
        var p = bot(new java.util.UUID(7, 7), "Bot");
        server.placeDriven(p).get(30, TimeUnit.SECONDS);
        assertSame(p, core.playerByUuid(p.uuid()));
        assertFalse(p.isDetached());
        assertFalse(p.isDisconnected());
        until(() -> p.ownerRegion != null, "월드에 들어온다");
        assertEquals(List.of("PlayerCreateEvent", "PlayerJoinEvent"), log);

        assertTrue(p.kick(new org.domi.furnace.server.net.protocol.play.Disconnect(Text.text("bye")),
                org.domi.furnace.api.event.player.PlayerKickEvent.Cause.PLUGIN));
        until(() -> core.playerByUuid(p.uuid()) == null, "목록에서 빠진다");
        until(() -> log.contains("PlayerQuitEvent"), "퇴장 이벤트");
        until(() -> PlayerData.load(core.world().worldDir(), p.uuid()) != null, "저장한다");
    }

    @Test
    void secondBotWithTheSameUuidReplacesTheFirst() throws Exception {
        var first = bot(new java.util.UUID(8, 8), "Bot");
        server.placeDriven(first).get(30, TimeUnit.SECONDS);
        until(() -> first.ownerRegion != null, "월드에 들어온다");
        var second = bot(first.uuid(), "Bot");
        server.placeDriven(second).get(30, TimeUnit.SECONDS);
        assertSame(second, core.playerByUuid(second.uuid()));
        assertTrue(first.isDisconnected());
    }

    @Test
    void aPlacedPlayerCannotBePlacedTwiceAndServerStopRemovesIt() throws Exception {
        var p = bot(new java.util.UUID(9, 9), "Bot");
        server.placeDriven(p).get(30, TimeUnit.SECONDS);
        assertThrows(IllegalStateException.class, () -> server.placeDriven(p));
        server.stop();
        server = null;
        until(() -> core.playerByUuid(p.uuid()) == null, "종료 때 내보낸다");
    }
}
