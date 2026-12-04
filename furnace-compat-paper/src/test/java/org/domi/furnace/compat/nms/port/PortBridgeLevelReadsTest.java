package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 영역 5 이식 줄(kind=level, check=pos): Level.isRainingAt·LevelReader.isWaterAt 을 호환 스텁으로 부른 값이 같은 칸에서 서버 region 레벨을 직접 부른 값과 같은가.
 * 바닐라 몸통(Paper 1.21.1 바이트코드): isRainingAt = isRaining → canSeeSky → 높이 비교 → 바이옴 강수 RAIN, isWaterAt = 유체가 #water.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeLevelReadsTest {

    FurnaceTestServer server;
    ServerLevel level;
    int baseX, baseZ;
    static final int Y = 150;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("LevelReader");
        server.tick(3);
        var loc = tp.player().location();
        baseX = Math.floorDiv((int) Math.floor(loc.x()), 16) * 16;
        baseZ = Math.floorDiv((int) Math.floor(loc.z()), 16) * 16;
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        server.execute("forceload add " + baseX + " " + baseZ + " " + (baseX + 15) + " " + (baseZ + 15));
        server.tick(5);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(BlockPos p, Supplier<T> task) { return server.onRegion(new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()), task); }

    org.domi.furnace.server.world.RegionLevel serverLevel(BlockPos p) {
        return server.internals().world().regionizer().ownerOf(p.getX() >> 4, p.getZ() >> 4).level();
    }

    static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }

    @Test
    void isWaterAtSeesWaterAndNothingElse() {
        BlockPos water = new BlockPos(baseX + 2, Y, baseZ + 2);
        BlockPos stone = new BlockPos(baseX + 4, Y, baseZ + 2);
        BlockPos lava = new BlockPos(baseX + 6, Y, baseZ + 2);
        on(water, () -> level.setBlock(water, Blocks.WATER.defaultBlockState(), 2 | 16));
        on(stone, () -> level.setBlock(stone, Blocks.STONE.defaultBlockState(), 2 | 16));
        on(lava, () -> level.setBlock(lava, Blocks.LAVA.defaultBlockState(), 2 | 16));
        for (BlockPos p : new BlockPos[] {water, stone, lava}) {
            boolean[] both = on(p, () -> new boolean[] {LevelChunkStoragePorts.LevelReader$isWaterAt(level, p), serverLevel(p).isWaterAt(pos(p))});
            assertEquals(both[1], both[0], "port vs server at " + p);
        }
        assertTrue(on(water, () -> LevelChunkStoragePorts.LevelReader$isWaterAt(level, water)));
        assertFalse(on(stone, () -> LevelChunkStoragePorts.LevelReader$isWaterAt(level, stone)));
        assertFalse(on(lava, () -> LevelChunkStoragePorts.LevelReader$isWaterAt(level, lava)));
    }

    @Test
    void isRainingAtFollowsTheServerLevelDryAndWet() {
        BlockPos[] ps = new BlockPos[5];
        for (int i = 0; i < ps.length; i++) ps[i] = new BlockPos(baseX + 1 + i * 3, 300, baseZ + 5);
        server.execute("weather clear");
        server.tick(100);   // 비 세기는 틱마다 0.01씩 내려가 0.2 아래로 가려면 80틱 넘게
        for (BlockPos p : ps) {
            assertFalse(on(p, () -> LevelChunkStoragePorts.Level$isRainingAt(level, p)), "no rain at " + p);
        }
        server.execute("weather rain");
        server.tick(40);
        for (BlockPos p : ps) {
            boolean[] both = on(p, () -> new boolean[] {LevelChunkStoragePorts.Level$isRainingAt(level, p), serverLevel(p).isRainingAt(pos(p))});
            assertEquals(both[1], both[0], "port vs server at " + p);
        }
        BlockPos roof = new BlockPos(baseX + 1, 140, baseZ + 9);
        BlockPos below = new BlockPos(baseX + 1, 130, baseZ + 9);   // 지붕 밑(높이 칸보다 아래): 비가 와도 거짓
        on(roof, () -> level.setBlock(roof, Blocks.STONE.defaultBlockState(), 2 | 16));
        assertFalse(on(below, () -> LevelChunkStoragePorts.Level$isRainingAt(level, below)));
        server.execute("weather clear");
        server.tick(30);
    }
}
