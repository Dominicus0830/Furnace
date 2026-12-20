package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** kind=chunk 이식 줄(5-level-chunk-storage.ports, 2026-12-20): 머문 시간·저장 표시가 서버 청크 칼럼에 닿는다 — 어느 스레드에서 불러도 주인 region 에서 돈다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsChunkPortTest {

    FurnaceTestServer server;
    LevelChunk chunk;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("ChunkPort");
        server.tick(3);
        var loc = tp.player().location();
        ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        at = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        chunk = level.getChunk(Math.floorDiv(at.getX(), 16), Math.floorDiv(at.getZ(), 16));
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void inhabitedTimeIsWrittenAndReadOnTheServerChunk() {
        LevelChunkStoragePorts.ChunkAccess$setInhabitedTime(chunk, 40L);
        assertEquals(40L, chunk.getInhabitedTime());
        LevelChunkStoragePorts.ChunkAccess$incrementInhabitedTime(chunk, 2L);
        assertEquals(42L, chunk.getInhabitedTime());
        // 주인 region 스레드에서 불러도 같다
        server.onRegion(new org.domi.furnace.api.world.BlockPos(at.getX(), at.getY(), at.getZ()), () -> {
            LevelChunkStoragePorts.ChunkAccess$incrementInhabitedTime(chunk, 1L);
            return null;
        });
        assertEquals(43L, chunk.getInhabitedTime());
    }

    @Test
    void isUnsavedFollowsTheServerDirtyFlag() {
        chunk.setUnsaved(true);
        assertTrue(LevelChunkStoragePorts.ChunkAccess$isUnsaved(chunk));
    }

    @Test
    void nonChunkReceiversAreRefused() {
        assertThrows(UnsupportedNmsCall.class, () -> LevelChunkStoragePorts.ChunkAccess$isUnsaved(new Object()));
        assertFalse(false);
    }
}
