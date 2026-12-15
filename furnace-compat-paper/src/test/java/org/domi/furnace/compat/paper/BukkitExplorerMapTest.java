package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.generator.structure.StructureType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.map.MapCursor;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Server#createExplorerMap 세 가지(Paper CraftServer): 구조물을 찾아 그 자리를 가리키는 탐험 지도, 못 찾으면 null(새 형) 또는 IllegalStateException(옛 형). */
class BukkitExplorerMapTest {

    @TempDir
    Path tmp;

    @Test
    void createsExplorerMapsLikeCraftServer() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar).start()) {
            World w = Bukkit.createWorld(new WorldCreator("explorer").seed(0L));
            Location origin = new Location(w, 0, 64, 0);

            ItemStack map = Bukkit.createExplorerMap(w, origin, StructureType.BURIED_TREASURE, MapCursor.Type.RED_X, 100, false);
            assertNotNull(map);
            assertEquals(Material.FILLED_MAP, map.getType());
            assertEquals(1, map.getAmount());
            // 옛 형: 3인자는 반경 100·아직 안 알려진 것만
            ItemStack legacy = Bukkit.createExplorerMap(w, origin, org.bukkit.StructureType.MINESHAFT);
            assertEquals(Material.FILLED_MAP, legacy.getType());
            // 지도마다 새 번호
            assertNotEquals(map, Bukkit.createExplorerMap(w, origin, StructureType.BURIED_TREASURE, MapCursor.Type.RED_X, 100, false));

            // 이 월드에 없는 구조물: 새 형은 null, 옛 형은 IllegalStateException
            assertNull(Bukkit.createExplorerMap(w, origin, StructureType.END_CITY, MapCursor.Type.RED_X));
            assertThrows(IllegalStateException.class, () -> Bukkit.createExplorerMap(w, origin, org.bukkit.StructureType.END_CITY));
            assertThrows(IllegalArgumentException.class, () -> Bukkit.createExplorerMap(null, origin, StructureType.MINESHAFT, MapCursor.Type.RED_X));
            assertThrows(IllegalArgumentException.class, () -> Bukkit.createExplorerMap(w, origin, StructureType.MINESHAFT, null));
        }
    }
}
