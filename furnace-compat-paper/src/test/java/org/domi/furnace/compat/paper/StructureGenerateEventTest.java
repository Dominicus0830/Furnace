package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Chest;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.AsyncStructureSpawnEvent;
import org.bukkit.generator.structure.Structure;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 취소한 AsyncStructureSpawnEvent 의 구조물은 월드에 없다(1.20.1 에는 생성 변형기가 없다). */
class StructureGenerateEventTest {

    @TempDir
    Path tmp;

    public static final class Refuser implements Listener {
        volatile String refuse = "";

        @EventHandler
        public void on(AsyncStructureSpawnEvent e) {
            if ((e.getStructure().getKey().getKey() + "@" + e.getChunkX() + "," + e.getChunkZ()).equals(refuse)) e.setCancelled(true);
        }
    }

    @Test
    void cancelledStructureIsNotPlaced() throws Exception {
        // 아무 일도 안 하는 플러그인(리스너 주인). 모든 이벤트를 적는 RecorderPlugin 은 지형 생성 이벤트를 쌓느라 청크가 제때 안 올라온다
        Path jar = JarCompiler.jar(tmp.resolve("idle.jar"), "name: Recorder\nversion: '1'\nmain: sg.P\napi-version: '1.20'\n",
                java.util.Map.of("sg.P", "package sg;\npublic final class P extends org.bukkit.plugin.java.JavaPlugin {}\n"));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar).start()) {
            Refuser refuser = new Refuser();
            Bukkit.getPluginManager().registerEvents(refuser, Bukkit.getPluginManager().getPlugin("Recorder"));
            World w = Bukkit.createWorld(new WorldCreator("changed").seed(0L));
            Location chest = w.locateNearestStructure(new Location(w, 0, 64, 0), Structure.BURIED_TREASURE, 100, false).getLocation();
            int cx = chest.getBlockX() >> 4, cz = chest.getBlockZ() >> 4;
            assertTrue(hasChest(server, w, cx, cz), "취소하지 않으면 상자가 있다");

            World other = Bukkit.createWorld(new WorldCreator("refused").seed(0L));
            refuser.refuse = "buried_treasure@" + cx + "," + cz;
            assertFalse(hasChest(server, other, cx, cz), "취소하면 상자가 없다");
        }
    }

    private static boolean hasChest(FurnaceTestServer server, World w, int cx, int cz) {
        w.getChunkAt(cx, cz).load();
        return server.onRegion(new BlockPos(cx << 4, 64, cz << 4), () -> {
            for (var s : w.getChunkAt(cx, cz).getTileEntities()) if (s instanceof Chest) return true;
            return false;
        });
    }
}
