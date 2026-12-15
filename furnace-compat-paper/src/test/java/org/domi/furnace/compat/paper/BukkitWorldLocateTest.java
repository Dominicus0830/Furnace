package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.generator.structure.Structure;
import org.bukkit.generator.structure.StructureType;
import org.bukkit.util.BiomeSearchResult;
import org.bukkit.util.StructureSearchResult;
import java.nio.file.Path;
import java.util.Map;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** World#locateNearestBiome·locateNearestStructure(Paper CraftWorld)와 Registry.STRUCTURE·STRUCTURE_TYPE. */
class BukkitWorldLocateTest {

    @TempDir
    Path tmp;

    @Test
    void structureRegistriesMatchVanilla() {
        assertEquals(34, Registry.STRUCTURE.stream().count());
        assertEquals(16, Registry.STRUCTURE_TYPE.stream().count());
        assertEquals("org.bukkit.craftbukkit.generator.structure.CraftStructure", Registry.STRUCTURE.iterator().next().getClass().getName());
        assertEquals("org.bukkit.craftbukkit.generator.structure.CraftStructureType", Registry.STRUCTURE_TYPE.iterator().next().getClass().getName());
        assertSame(StructureType.JIGSAW, Structure.VILLAGE_PLAINS.getStructureType());
        assertSame(StructureType.JIGSAW, Structure.PILLAGER_OUTPOST.getStructureType());
        assertSame(StructureType.MINESHAFT, Structure.MINESHAFT_MESA.getStructureType());
        assertSame(StructureType.JUNGLE_TEMPLE, Structure.JUNGLE_PYRAMID.getStructureType());
        assertSame(StructureType.WOODLAND_MANSION, Structure.MANSION.getStructureType());
        assertSame(StructureType.OCEAN_MONUMENT, Structure.MONUMENT.getStructureType());
        assertSame(Structure.IGLOO, Registry.STRUCTURE.get(org.bukkit.NamespacedKey.minecraft("igloo")));
        for (Structure s : Registry.STRUCTURE) assertNotNull(s.getStructureType(), s.getKey().toString());
    }

    private FurnaceTestServer start() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        return FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar).start();
    }

    @Test
    void locatesLikeCraftWorld() throws Exception {
        try (FurnaceTestServer server = start()) {
            World w = Bukkit.createWorld(new WorldCreator("locate").seed(0L));
            Location origin = new Location(w, 0, 64, 0);

            StructureSearchResult treasure = w.locateNearestStructure(origin, Structure.BURIED_TREASURE, 100, false);
            assertNotNull(treasure);
            assertSame(Structure.BURIED_TREASURE, treasure.getStructure());
            assertSame(w, treasure.getLocation().getWorld());
            StructureSearchResult byType = w.locateNearestStructure(origin, StructureType.BURIED_TREASURE, 100, false);
            assertEquals(treasure.getLocation(), byType.getLocation());

            // 옛 StructureType: Paper 는 종류로 넘긴다
            Location legacy = w.locateNearestStructure(origin, org.bukkit.StructureType.MINESHAFT, 100, false);
            StructureSearchResult mine = w.locateNearestStructure(origin, StructureType.MINESHAFT, 100, false);
            assertNotNull(mine);
            assertEquals(mine.getLocation(), legacy);
            assertTrue(mine.getStructure() == Structure.MINESHAFT || mine.getStructure() == Structure.MINESHAFT_MESA);
            StructureSearchResult village = w.locateNearestStructure(origin, StructureType.JIGSAW, 100, false);
            assertNotNull(village);
            assertEquals(StructureType.JIGSAW, village.getStructure().getStructureType());
            // 이 월드에 없는 구조물
            assertNull(w.locateNearestStructure(origin, Structure.END_CITY, 100, false));
            assertNull(w.locateNearestStructure(origin, org.bukkit.StructureType.END_CITY, 100, false));

            // 바이옴
            BiomeSearchResult desert = w.locateNearestBiome(origin, 3000, 32, 64, Biome.DESERT, Biome.BADLANDS);
            assertNotNull(desert);
            assertTrue(desert.getBiome() == Biome.DESERT || desert.getBiome() == Biome.BADLANDS);
            assertSame(w, desert.getLocation().getWorld());
            assertEquals(desert.getLocation(), w.locateNearestBiome(origin, 3000, Biome.DESERT, Biome.BADLANDS).getLocation(), "기본 간격 32·64");
            assertEquals(w.locateNearestBiome(origin, 3000, 8, 8, Biome.DESERT).getLocation(), w.locateNearestBiome(origin, Biome.DESERT, 3000), "옛 3인자는 간격 8");
            assertEquals(w.locateNearestBiome(origin, 3000, 16, 16, Biome.DESERT).getLocation(), w.locateNearestBiome(origin, Biome.DESERT, 3000, 16));
            assertNull(w.locateNearestBiome(origin, 100, Biome.MUSHROOM_FIELDS));
            assertThrows(IllegalArgumentException.class, () -> w.locateNearestBiome(origin, 100, Biome.CUSTOM));
        }
    }
}
