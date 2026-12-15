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
import org.bukkit.generator.structure.GeneratedStructure;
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
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar).start()) {
            World w = Bukkit.createWorld(new WorldCreator("structs").seed(0L));
            StructureSearchResult found = w.locateNearestStructure(new Location(w, 0, 64, 0), Structure.BURIED_TREASURE, 100, false);
            assertNotNull(found);
            int cx = found.getLocation().getBlockX() >> 4, cz = found.getLocation().getBlockZ() >> 4;

            var all = w.getStructures(cx, cz);
            var treasure = w.getStructures(cx, cz, Structure.BURIED_TREASURE);
            assertFalse(treasure.isEmpty());
            assertTrue(all.size() >= treasure.size());
            assertTrue(w.getStructures(cx, cz, Structure.END_CITY).isEmpty());
            assertEquals(all.size(), w.getChunkAt(cx, cz).getStructures().size());
            assertEquals(treasure.size(), w.getChunkAt(cx, cz).getStructures(Structure.BURIED_TREASURE).size());
            assertThrows(IllegalArgumentException.class, () -> w.getStructures(cx, cz, null));

            GeneratedStructure gs = treasure.iterator().next();
            assertSame(Structure.BURIED_TREASURE, gs.getStructure());
            BoundingBox box = gs.getBoundingBox();
            assertFalse(gs.getPieces().isEmpty());
            BoundingBox first = gs.getPieces().iterator().next().getBoundingBox();
            Position inside = Position.block((int) first.getMinX(), (int) first.getMinY(), (int) first.getMinZ());
            assertTrue(w.hasStructureAt(inside, Structure.BURIED_TREASURE));
            assertFalse(w.hasStructureAt(inside, Structure.END_CITY));
            assertFalse(w.hasStructureAt(Position.block((int) first.getMinX() + 5000, 64, (int) first.getMinZ() + 5000), Structure.BURIED_TREASURE));

            // PDC: 시작 청크 소유 스레드에서 읽고 쓴다(다른 스레드는 읽기가 ThreadOwnershipException)
            NamespacedKey key = new NamespacedKey("furn", "mark");
            assertThrows(org.domi.furnace.api.concurrent.ThreadOwnershipException.class, () -> gs.getPersistentDataContainer().has(key));
            BlockPos at = new BlockPos(gs.getBoundingBox().getCenterX() < 0 ? (cx << 4) : (cx << 4), 64, cz << 4);
            server.onRegion(at, () -> {
                assertFalse(gs.getPersistentDataContainer().has(key));
                gs.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, 7);
                assertEquals(7, gs.getPersistentDataContainer().get(key, PersistentDataType.INTEGER));
                return null;
            });
        }
    }
}
