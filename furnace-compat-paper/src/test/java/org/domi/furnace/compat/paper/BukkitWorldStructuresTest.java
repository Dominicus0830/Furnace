package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.math.Position;
import java.nio.file.Path;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.generator.structure.Structure;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.StructureSearchResult;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** World#getStructures·hasStructureAt·Chunk#getStructures 와 GeneratedStructure(상자·조각·PDC) — Paper CraftWorld·CraftGeneratedStructure 와 같은 값. */
class BukkitWorldStructuresTest {

    @TempDir
    Path tmp;

    @Test
    void readsGeneratedStructuresLikeCraftWorld() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.20'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar).start()) {
            World w = Bukkit.createWorld(new WorldCreator("structs").seed(0L));
            StructureSearchResult found = w.locateNearestStructure(new Location(w, 0, 64, 0), Structure.BURIED_TREASURE, 100, false);
            assertNotNull(found);
            int cx = found.getLocation().getBlockX() >> 4, cz = found.getLocation().getBlockZ() >> 4;



            // PDC: 시작 청크 소유 스레드에서 읽고 쓴다(다른 스레드는 읽기가 ThreadOwnershipException)
            NamespacedKey key = new NamespacedKey("furn", "mark");
        }
    }
}
