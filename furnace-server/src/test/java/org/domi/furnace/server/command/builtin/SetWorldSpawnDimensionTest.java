// /setworldspawn: 1.20.1 은 어느 차원에서든 된다. 네더·엔드에서 부르면 Paper 처럼 그 월드의 스폰만 바뀌고, 오버월드에서 부르면 네더가 공유 스폰을 따른다.
package org.domi.furnace.server.command.builtin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.DimensionType;
import org.domi.furnace.server.world.Dimensions;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SetWorldSpawnDimensionTest {

    static final DimensionType TEST_NETHER = new DimensionType("minecraft:the_nether", "minecraft:the_nether", -64, 384, 384,
            false, true, true, false, 8.0, 18000L, false, true, true, NoiseWorldSource.Dimension.NETHER);

    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;
    ServerCore core;
    World nether;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = TestServers.ioPool();
        nether = new World(TEST_NETHER, new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, 1, 4, 1, 2, 2, reg.directBits(), 7, io, io);
        nether.worldDir(tmp);
        nether.defaultSpawn(core.world().defaultSpawn());   // FurnaceMain 과 같이 공유 스폰으로 시작
        Dimensions dims = new Dimensions();
        dims.register(core.world());
        dims.register(nether);
        core.dimensions(dims);
    }

    @AfterEach
    void tearDown() { sched.close(); }

    @Test
    void overworldSetsSpawnAndNetherFollows() {
        var console = CommandSource.console(core);
        assertEquals(1, core.commands().performPrefixedCommandAsync(console, "setworldspawn 40 70 -30").join().result());
        var sp = core.world().defaultSpawn();
        assertEquals(40, sp.x());
        assertEquals(70, sp.y());
        assertEquals(-30, sp.z());
        assertEquals(sp, nether.defaultSpawn(), "네더는 공유 스폰(DerivedLevelData)이라 오버월드 것을 따른다");
    }

    @Test
    void otherDimensionSetsOnlyItsOwnSpawn() {
        var before = core.world().defaultSpawn();
        var console = CommandSource.console(core);
        assertEquals(1, core.commands().performPrefixedCommandAsync(console, "execute in minecraft:the_nether run setworldspawn 40 70 -30").join().result());
        assertEquals(before, core.world().defaultSpawn());
        assertEquals(40, nether.defaultSpawn().x());
        assertEquals(-30, nether.defaultSpawn().z());
    }
}
