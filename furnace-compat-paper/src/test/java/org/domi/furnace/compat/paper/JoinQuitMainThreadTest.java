// 접속·퇴장 이벤트의 Bukkit 처리기가 Paper 처럼 주 스레드에서 돌며 블록·엔티티를 곧바로 읽고 쓸 수 있는지 실제 접속으로 본다
// (CrazyCrates onPlayerQuit 의 block.getType() 이 ThreadOwnershipException 을 내던 문제).
package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JoinQuitMainThreadTest {

    @TempDir Path tmp;
    private final List<String> log = new CopyOnWriteArrayList<>();

    @BeforeEach
    @AfterEach
    void reset() { RecorderPlugin.reset(); }

    private Path jar() throws Exception {
        return Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
    }

    /** 처리기가 월드를 만진다: 발밑 블록을 바꿔 읽고, 아이템을 떨어뜨리고, 둘레 엔티티를 센다. 실패하면 예외 이름을 남긴다. */
    private void touch(String when, PlayerEvent e, Material put) {
        try {
            Player p = e.getPlayer();
            Location at = p.getLocation();
            var b = at.getWorld().getBlockAt(at.getBlockX(), at.getBlockY() + 3, at.getBlockZ());
            b.setType(put);
            Item it = at.getWorld().dropItem(at, new ItemStack(Material.STICK));
            boolean near = at.getWorld().getNearbyEntities(at, 4, 4, 4).contains(it);
            log.add(when + " primary=" + Bukkit.isPrimaryThread() + " block=" + b.getType() + " drop=" + near);
        } catch (Throwable t) {
            log.add(when + " " + t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    @Test
    void handlersTouchTheWorldLikeOnPaper() throws Exception {
        RecorderPlugin.ACTIONS.put("PlayerJoinEvent", e -> touch("join", (PlayerEvent) e, Material.STONE));
        RecorderPlugin.ACTIONS.put("PlayerQuitEvent", e -> touch("quit", (PlayerEvent) e, Material.GOLD_BLOCK));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar()).start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(3);
            tp.close();
            for (int i = 0; i < 100 && log.size() < 2; i++) server.tick(1);
        }
        assertEquals(List.of("join primary=true block=STONE drop=true", "quit primary=true block=GOLD_BLOCK drop=true"), log);
        assertTrue(RecorderPlugin.SEEN.size() >= 2);
    }

    /** 퇴장 처리기가 인벤토리를 바꾸고 옮기면 그대로 저장돼 다음 접속에 보인다(Paper: 저장은 PlayerQuitEvent 뒤). */
    @Test
    void quitHandlerChangesAreSaved() throws Exception { quitAndRejoin(3); }

    /** 들어오자마자 나가 플레이어가 아직 어느 region 에도 없을 때도 같다. */
    @Test
    void quitHandlerChangesAreSavedRightAfterJoining() throws Exception { quitAndRejoin(0); }

    private void quitAndRejoin(int ticksOnline) throws Exception {
        List<String> back = new CopyOnWriteArrayList<>();
        RecorderPlugin.ACTIONS.put("PlayerQuitEvent", e -> {
            Player p = ((PlayerEvent) e).getPlayer();
            p.getInventory().setItem(3, new ItemStack(Material.DIAMOND, 5));
            Location to = p.getLocation();
            to.setX(20.5);
            p.teleport(to);
            log.add("quit");
        });
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar()).start()) {
            TestPlayer tp = server.join("Dana");
            if (ticksOnline > 0) server.tick(ticksOnline);
            tp.close();
            for (int i = 0; i < 100 && log.isEmpty(); i++) server.tick(1);
            server.tick(3);
            RecorderPlugin.ACTIONS.put("PlayerJoinEvent", e -> {
                Player p = ((PlayerEvent) e).getPlayer();
                back.add(p.getInventory().getItem(3) + " x=" + p.getLocation().getX());
            });
            server.join("Dana");
            server.tick(3);
        }
        assertEquals(List.of(new ItemStack(Material.DIAMOND, 5) + " x=20.5"), back);
    }

    /** 퇴장 처리기가 다른 월드로 옮기면 그 월드·자리·그 뒤의 변경이 저장된다(Paper: 이벤트 안에서 곧바로 옮겨지고 저장은 뒤). */
    @Test
    void teleportToAnotherWorldInTheQuitHandlerIsSaved() throws Exception {
        List<String> back = new CopyOnWriteArrayList<>();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar()).start()) {
            World other = new WorldCreator("other").type(WorldType.FLAT).createWorld();
            RecorderPlugin.ACTIONS.put("PlayerChangedWorldEvent", e -> log.add("changed from " + ((PlayerChangedWorldEvent) e).getFrom().getName()));
            RecorderPlugin.ACTIONS.put("PlayerQuitEvent", e -> {
                Player p = ((PlayerEvent) e).getPlayer();
                boolean ok = p.teleport(new Location(other, 20.5, -50, 7.5, 90f, 0f));
                p.getInventory().setItem(3, new ItemStack(Material.DIAMOND, 5));
                log.add("quit " + ok + " " + p.getWorld().getName() + " x=" + p.getLocation().getX());
            });
            TestPlayer tp = server.join("Dana");
            server.tick(3);
            String home = Bukkit.getPlayerExact("Dana").getWorld().getName();
            tp.close();
            for (int i = 0; i < 100 && log.size() < 2; i++) server.tick(1);
            server.tick(3);
            assertEquals(List.of("changed from " + home, "quit true other x=20.5"), log);
            assertEquals(null, Bukkit.getPlayerExact("Dana"));
            assertEquals(List.of(), other.getPlayers());
            RecorderPlugin.ACTIONS.remove("PlayerQuitEvent");
            RecorderPlugin.ACTIONS.put("PlayerJoinEvent", e -> {
                Player p = ((PlayerEvent) e).getPlayer();
                back.add(p.getInventory().getItem(3) + " " + p.getWorld().getName() + " x=" + p.getLocation().getX() + " z=" + p.getLocation().getZ());
            });
            server.join("Dana");
            server.tick(3);
        }
        assertEquals(List.of(new ItemStack(Material.DIAMOND, 5) + " other x=20.5 z=7.5"), back);
    }

    /** 리스폰 처리기도 되살아날 자리의 블록·엔티티를 곧바로 다룬다. */
    @Test
    void respawnHandlerTouchesTheWorldLikeOnPaper() throws Exception {
        RecorderPlugin.ACTIONS.put("PlayerRespawnEvent", e -> touch("respawn", (PlayerEvent) e, Material.STONE));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar()).start()) {
            server.join("Dana");
            server.tick(3);
            Player p = Bukkit.getPlayerExact("Dana");
            p.setHealth(0);
            server.tick(3);
            p.spigot().respawn();
            for (int i = 0; i < 100 && log.isEmpty(); i++) server.tick(1);
        }
        assertEquals(1, log.size());
        assertTrue(log.get(0).endsWith(" block=STONE drop=true"), log.toString());
    }
}
