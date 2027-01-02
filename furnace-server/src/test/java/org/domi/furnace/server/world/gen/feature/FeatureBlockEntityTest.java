// 던전(monster_room)·사막 우물(desert_well)이 블록과 함께 남기는 블록 엔티티 내용: 상자의 전리품 표와 시드, 스포너의 몹, 수상한 모래의 전리품 표.
// 기대값은 바닐라 1.20.1 MonsterRoomFeature.place·DesertWellFeature.placeSusSand 바이트코드(표 이름, MOBS 차례, BlockPos.asLong 시드).
package org.domi.furnace.server.world.gen.feature;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import java.util.TreeSet;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.BlockAttrs;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.junit.jupiter.api.Test;

class FeatureBlockEntityTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");

    /** 3x3 격자(청크 -1..1), y 0..filledTo 는 fill. */
    private static FeatureWorldView view(String fill, int filledTo) {
        ChunkColumn[] grid = new ChunkColumn[9];
        int[][] biomes = new int[9][];
        int st = REG.defaultStateId(fill);
        for (int i = 0; i < 9; i++) {
            grid[i] = new ChunkColumn(0, REG.directBits(), ChunkColumn.DEFAULT_BIOME_DIRECT_BITS, 0, 16);
            biomes[i] = new int[16 * 4 * 4 * 4];
            for (int y = 0; y <= filledTo; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) grid[i].setBlock(x, y, z, st);
        }
        return new FeatureWorldView(grid, biomes, 0, 0, 0, 0, 1, false, 7L);
    }

    @Test
    void dungeonChestsKeepTheirLootTableAndTheSpawnerItsMob() {
        BlockAttrs a = BlockAttrs.get();
        int chest = a.blockIndex(REG.defaultStateId("minecraft:chest"));
        int chests = 0;
        Set<Long> seeds = new TreeSet<>();
        Set<String> mobs = new TreeSet<>();
        for (long seed = 0; seed < 24; seed++) {
            FeatureWorldView v = view("minecraft:stone", 60);
            for (int x = 9; x <= 14; x++) for (int y = 20; y <= 21; y++) v.setBlock(x, y, 8, 0);   // 방 벽에 닿는 굴 하나(열린 곳 1)
            WorldgenRandom r = new WorldgenRandom();
            r.setSeed(seed);
            assertTrue(new MonsterRoomFeature(REG).place(v, r, 8, 20, 8), "시드 " + seed);
            NbtCompound spawner = v.generatedBlockEntity(8, 20, 8);
            assertNotNull(spawner, "스포너 내용");
            assertEquals("minecraft:mob_spawner", spawner.getString("id"));
            assertEquals(20, spawner.getShort("Delay"), "새 스포너의 첫 대기(바닐라 저장 꼴)");
            assertEquals(java.util.Set.of("id", "x", "y", "z", "Delay", "MinSpawnDelay", "MaxSpawnDelay", "SpawnCount", "MaxNearbyEntities", "RequiredPlayerRange", "SpawnRange",
                    "SpawnData", "SpawnPotentials"), spawner.tags().keySet());
            mobs.add(spawner.getCompound("SpawnData").getCompound("entity").getString("id"));
            for (int x = 3; x <= 13; x++) for (int z = 3; z <= 13; z++) {
                if (a.blockIndex(v.getBlock(x, 20, z)) != chest) continue;
                NbtCompound be = v.generatedBlockEntity(x, 20, z);
                assertNotNull(be, "상자 내용 " + x + "," + z + " 시드 " + seed);
                assertEquals("minecraft:chest", be.getString("id"));
                assertEquals("minecraft:chests/simple_dungeon", be.getString("LootTable"));
                seeds.add(be.getLong("LootTableSeed"));
                chests++;
            }
        }
        assertTrue(chests > 0);
        assertEquals(chests, seeds.size(), "상자마다 다른 시드");
        assertEquals(Set.of("minecraft:skeleton", "minecraft:zombie", "minecraft:spider"), mobs);
    }

    @Test
    void desertWellSandKeepsItsArchaeologyTable() {
        FeatureWorldView v = view("minecraft:sand", 60);
        WorldgenRandom r = new WorldgenRandom();
        r.setSeed(3L);
        assertTrue(new DesertWellFeature(REG).place(v, r, 8, 61, 8));
        int sus = REG.defaultStateId("minecraft:suspicious_sand"), found = 0;
        for (int y = 55; y <= 62; y++) for (int x = 5; x <= 11; x++) for (int z = 5; z <= 11; z++) {
            if (v.getBlock(x, y, z) != sus) continue;
            NbtCompound be = v.generatedBlockEntity(x, y, z);
            assertNotNull(be);
            assertEquals("minecraft:brushable_block", be.getString("id"));
            assertEquals("minecraft:archaeology/desert_well", be.getString("LootTable"));
            assertEquals(((long) x << 38) | ((long) z << 12) | y, be.getLong("LootTableSeed"));
            found++;
        }
        assertEquals(2, found);
    }
}
