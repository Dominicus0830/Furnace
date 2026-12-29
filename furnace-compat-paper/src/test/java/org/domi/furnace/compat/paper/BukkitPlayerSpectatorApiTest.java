package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper Player#getSpectatorTarget·setSpectatorTarget: 바닐라 setCamera + Start/StopSpectatingEntityEvent(취소하면 그대로). */
class BukkitPlayerSpectatorApiTest {

    @Test
    void spectatorTargetFollowsSetCameraAndFiresEvents() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            TestPlayer a = server.join("Rhea");
            TestPlayer b = server.join("Sol");
            server.awaitPlayersTicking();
            server.tick(3);
            Player pa = Compat.player(a.player());
            Player pb = Compat.player(b.player());
            var log = new CopyOnWriteArrayList<String>();
            var cancel = new boolean[1];
            var plugin = server.plugin(CompatTestPlugin.class);
            server.api().events().subscribe(plugin, org.domi.furnace.api.event.player.PlayerStartSpectatingEntityEvent.class, EventPriority.NORMAL, false, e -> {
                log.add("start " + e.player().name() + " " + n(e.current()) + "->" + n(e.target()));
                if (cancel[0]) e.setCancelled(true);
            });
            server.api().events().subscribe(plugin, org.domi.furnace.api.event.player.PlayerStopSpectatingEntityEvent.class, EventPriority.NORMAL, false, e -> {
                log.add("stop " + e.player().name() + " " + n(e.target()));
                if (cancel[0]) e.setCancelled(true);
            });

            server.api().events().subscribe(plugin, org.domi.furnace.api.event.player.PlayerTeleportEvent.class, EventPriority.NORMAL, false, e -> log.add("tp " + e.cause()));
            assertEquals("Player must be in spectator mode", assertThrows(IllegalArgumentException.class, () -> pa.setSpectatorTarget(pb)).getMessage());
            pa.setGameMode(GameMode.SPECTATOR);
            server.tick(3);
            assertNull(pa.getSpectatorTarget());

            cancel[0] = true;
            pa.setSpectatorTarget(pb);
            server.tick(5);
            assertNull(pa.getSpectatorTarget(), "취소하면 시점 그대로");
            assertEquals(java.util.List.of("start Rhea Rhea->Sol"), log, "취소하면 보정 텔레포트도 없다");

            cancel[0] = false;
            log.clear();
            pa.setSpectatorTarget(pb);
            server.tick(5);
            server.tickUntil(() -> log.contains("tp SPECTATE"), "보정 텔레포트 이벤트");   // 연결 쪽에서 불려 정해진 틱 수로는 모자랄 때가 있다
            assertEquals(pb.getUniqueId(), pa.getSpectatorTarget().getUniqueId());
            assertEquals(java.util.List.of("start Rhea Rhea->Sol", "tp SPECTATE"), log);

            log.clear();
            pa.setSpectatorTarget(null);
            server.tick(5);
            assertNull(pa.getSpectatorTarget());
            assertEquals(java.util.List.of("stop Rhea Sol"), log, "Paper 는 제자리 보정이면 텔레포트 이벤트를 부르지 않는다(SPIGOT-5171)");
        }
    }

    private static String n(org.domi.furnace.api.entity.Entity e) {
        return e instanceof org.domi.furnace.api.entity.Player pl ? pl.name() : String.valueOf(e);
    }
}
