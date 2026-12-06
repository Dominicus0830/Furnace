package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Difficulty;
import org.bukkit.World;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Paper World#isChunkGenerated·getLoadedChunks·getSeaLevel·난이도·save·자동 저장. 디스크 경로는 서버 시험(ChunkGeneratedApiTest). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldChunksApiTest {

    FurnaceTestServer server;
    World world;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.join("Mira");
        server.tick(3);
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void generatedAndLoadedChunks() {
        assertTrue(world.isChunkLoaded(0, 0), "접속자 발밑");
        assertTrue(world.isChunkGenerated(0, 0));
        assertTrue(world.isChunkGenerated(0L), "청크 키 x 아래·z 위");
        assertFalse(world.isChunkGenerated(500, -500), "디스크 없는 시험 서버의 안 만든 청크");
        assertFalse(world.isChunkLoaded(500, -500), "확인이 청크를 만들지 않는다");

        Chunk[] loaded = world.getLoadedChunks();
        assertTrue(loaded.length > 0);
        assertTrue(Arrays.stream(loaded).anyMatch(c -> c.getX() == 0 && c.getZ() == 0));
        assertTrue(Arrays.stream(loaded).allMatch(c -> c.getWorld() == world && world.isChunkLoaded(c)));
    }

    @Test
    void seaLevelOfFlatWorld() {
        assertEquals(-63, world.getSeaLevel(), "바닐라 평지 생성기 해수면");
    }

    @Test
    void difficultyIsServerDifficulty() {
        Difficulty before = world.getDifficulty();
        try {
            world.setDifficulty(Difficulty.HARD);
            assertEquals(Difficulty.HARD, world.getDifficulty());
            assertEquals(org.domi.furnace.api.world.Difficulty.HARD, server.api().difficulty().difficulty());
            world.setDifficulty(Difficulty.PEACEFUL);
            assertEquals(Difficulty.PEACEFUL, world.getDifficulty());
        } finally {
            world.setDifficulty(before);
        }
        assertEquals(Difficulty.EASY, Difficulty.getByValue(1));
        assertEquals("options.difficulty.normal", Difficulty.NORMAL.translationKey());
    }

    @Test
    void saveNeedsTickThreadAndAutoSaveToggles() {
        assertThrows(IllegalStateException.class, world::save, "Paper AsyncCatcher: 틱 스레드가 아니면");
        server.onGlobal(() -> { world.save(); return null; });
        assertTrue(world.isAutoSave());
        try {
            world.setAutoSave(false);
            assertFalse(world.isAutoSave());
        } finally {
            world.setAutoSave(true);
        }
    }
}
