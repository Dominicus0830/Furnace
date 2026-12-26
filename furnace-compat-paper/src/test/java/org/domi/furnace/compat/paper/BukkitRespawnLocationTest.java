package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import com.destroystokyo.paper.event.player.PlayerSetSpawnEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerSpawnChangeEvent;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paper 리스폰 지점 API: getBedSpawnLocation(지금 되살아날 자리)·getPotentialBedLocation(칸 그대로)·setBedSpawnLocation(까닭 PLUGIN),
 * PlayerSpawnChangeEvent 가 다 돈 뒤 그 결과(취소 포함)로 PlayerSetSpawnEvent, /spawnpoint 는 COMMAND, 오프라인은 저장 파일.
 */
class BukkitRespawnLocationTest {

    @TempDir
    Path tmp;

    static final List<String> LOG = new CopyOnWriteArrayList<>();
    static volatile String mode = "";

    static String at(Location l) { return l == null ? "null" : l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ(); }

    public static final class Spy implements Listener {
        @EventHandler public void change(PlayerSpawnChangeEvent e) {
            LOG.add("change " + e.getCause() + " " + at(e.getNewSpawn()) + " " + e.isForced());
            switch (mode) {
                case "cancel" -> e.setCancelled(true);
                case "move" -> e.setNewSpawn(e.getNewSpawn().clone().add(1, 0, 0));
                default -> { }
            }
        }

        @EventHandler public void set(PlayerSetSpawnEvent e) {
            LOG.add("set " + e.getCause() + " " + at(e.getLocation()) + " " + e.isForced() + " cancelled=" + e.isCancelled() + " notify=" + e.willNotifyPlayer());
            if (mode.equals("uncancel")) e.setCancelled(false);
        }
    }

    @Test
    void respawnLocationEventsAndOffline() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("s.jar"), "name: SpawnSpy\nversion: '1'\nmain: ss.P\napi-version: '1.20'\n",
                Map.of("ss.P", "package ss;\npublic final class P extends org.bukkit.plugin.java.JavaPlugin {}\n"));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            Bukkit.getPluginManager().registerEvents(new Spy(), Bukkit.getPluginManager().getPlugin("SpawnSpy"));
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            World w = p.getWorld();
            UUID id = p.getUniqueId();
            assertNull(p.getBedSpawnLocation());
            assertNull(p.getPotentialBedLocation());

            // 평지(풀 -61)의 강제 지점: 그 칸과 위 칸이 비어 있으면 그 칸 가운데 +0.1
            server.onGlobal(() -> { p.setBedSpawnLocation(new Location(w, 5.7, -60, 5.2, 90, 10), true); return null; });
            assertEquals(List.of("change PLUGIN 5,-60,5 true", "set PLUGIN 5,-60,5 true cancelled=false notify=false"), LOG);
            assertEquals(new Location(w, 5, -60, 5), p.getPotentialBedLocation());
            Location r = p.getBedSpawnLocation();   // 서버 틱 밖 스레드: 주인 region 에서 보고 기다린다
            assertEquals(new Location(w, 5.5, -59.9, 5.5, 90, 0), r);
            assertEquals(r, server.onGlobal(p::getBedSpawnLocation), "전역 스레드는 region 을 빌려 본다");
            assertEquals(r, p.getBedSpawnLocation());

            LOG.clear();
            mode = "cancel";
            server.onGlobal(() -> { p.setBedSpawnLocation(new Location(w, 8, -60, 8)); return null; });
            assertEquals(List.of("change PLUGIN 8,-60,8 false", "set PLUGIN 8,-60,8 false cancelled=true notify=false"), LOG);
            assertEquals(new Location(w, 5, -60, 5), p.getPotentialBedLocation(), "취소면 그대로");

            mode = "uncancel";   // 2단계가 취소를 풀면 적용된다(Paper: 최종 결정은 PlayerSetSpawnEvent)
            server.onGlobal(() -> { p.setBedSpawnLocation(new Location(w, 8, -60, 8)); return null; });
            assertEquals(new Location(w, 8, -60, 8), p.getPotentialBedLocation());
            assertNull(p.getBedSpawnLocation(), "강제가 아니고 침대·정박기가 없으면 되살아날 자리가 없다");

            mode = "move";
            server.onGlobal(() -> { p.setBedSpawnLocation(new Location(w, 3, -60, 3), true); return null; });
            assertEquals(new Location(w, 4, -60, 3), p.getPotentialBedLocation(), "1단계가 바꾼 자리가 2단계로 이어진다");

            mode = "";
            LOG.clear();
            server.onGlobal(() -> { p.setBedSpawnLocation(null); return null; });
            assertEquals(List.of("change PLUGIN null false", "set PLUGIN null false cancelled=false notify=false"), LOG);
            assertNull(p.getPotentialBedLocation(), "null 이면 지운다");

            LOG.clear();
            assertTrue(server.execute("spawnpoint Rhea 2 -60 2").success());
            assertEquals(List.of("change COMMAND 2,-60,2 true", "set COMMAND 2,-60,2 true cancelled=false notify=false"), LOG);
            mode = "cancel";
            assertEquals(0, server.execute("spawnpoint Rhea 9 -60 9").result(), "모두 취소되면 0");
            mode = "";
            assertEquals(new Location(w, 2, -60, 2), p.getPotentialBedLocation());

            tp.close();
            PlayerPlayHistoryTest.awaitFirstSave(server.directory().resolve("world"), id);
            OfflinePlayer off = Bukkit.getOfflinePlayer(id);
            assertNotSame(p, off);
            assertEquals(new Location(w, 2, -60, 2, 0, 0), off.getBedSpawnLocation(), "저장 파일의 지점(블록은 보지 않는다)");
            assertEquals(off.getBedSpawnLocation(), off.getBedSpawnLocation());
            assertNull(Bukkit.getOfflinePlayer(UUID.randomUUID()).getBedSpawnLocation());
        } finally {
            mode = "";
            LOG.clear();
        }
    }
}
