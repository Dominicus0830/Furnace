// 차원별 월드 보더(바닐라 1.21.10): 보더는 차원마다 따로 저장(data/world_border.dat)·따로 바뀌고 좌표 비로 나누지 않는다.
// 옛 level.dat 의 보더만 차원마다 중심을 좌표 비로 나눠 한 번 옮긴다. /worldborder 는 실행한 차원의 보더를 바꾼다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.domi.furnace.server.world.storage.BorderData;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DimensionBorderTest {

    static final DimensionType TEST_NETHER = new DimensionType("minecraft:the_nether", "minecraft:the_nether", -64, 384, 384,
            false, true, true, false, 8.0, 18000L, false, true, true, NoiseWorldSource.Dimension.NETHER);

    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;

    @AfterEach
    void tearDown() { if (sched != null) sched.close(); }

    private World nether(ServerCore core) {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = TestServers.ioPool();
        World nether = new World(TEST_NETHER, new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, 1, 4, 1, 2, 2, reg.directBits(), 7, io, io);
        nether.worldDir(tmp);
        Dimensions dims = new Dimensions();
        dims.register(core.world());
        dims.register(nether);
        core.dimensions(dims);
        return nether;
    }

    @Test
    void commandsActOnTheSourceDimensionOnly() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ServerCore core = TestServers.core(tmp, sched);
        World nether = nether(core);
        assertNotSame(core.border(), nether.border(), "차원마다 보더가 따로");
        assertSame(core.border(), core.borderOf("minecraft:overworld"));
        assertSame(nether.border(), core.borderOf("minecraft:the_nether"));
        var console = CommandSource.console(core);
        assertTrue(core.commands().performPrefixedCommandAsync(console, "worldborder center 800.0 0.0").join().success());   // 바닐라 center 는 결과 0
        assertTrue(core.commands().performPrefixedCommandAsync(console, "worldborder set 200").join().success());
        var over = core.world().levelServices();
        var nl = nether.levelServices();
        assertTrue(over.withinBorder(850, 0));
        assertFalse(over.withinBorder(150, 0));
        assertEquals(0.0, nether.border().getCenterX(), "네더는 그대로");
        assertEquals(WorldBorder.MAX_SIZE, nether.border().getSize());
        assertTrue(core.commands().performPrefixedCommandAsync(console, "execute in minecraft:the_nether run worldborder center 1600.0 0.0").join().success());
        assertTrue(core.commands().performPrefixedCommandAsync(console, "execute in minecraft:the_nether run worldborder set 100").join().success());
        assertEquals(800.0, core.border().getCenterX());
        assertEquals(200.0, core.border().getSize());
        assertEquals(1600.0, nether.border().getCenterX(), "좌표 비로 나누지 않는다");
        assertTrue(nl.withinBorder(1600, 0));
        assertFalse(nl.withinBorder(200, 0));
        assertArrayEquals(new double[] {1550, -50, 1650, 50}, nl.borderBounds());
        assertArrayEquals(new double[] {1550, -50, 1650, 50}, over.borderBoundsOf("minecraft:the_nether"), "지옥문 출구는 목적 레벨 보더로 자른다");
    }

    @Test
    void legacyLevelDatBorderMovesToEachDimensionWithScaledCenter() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        LevelData ld = LevelData.create("world", 1234L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of());
        ld.legacyWorldBorder = new WorldBorder.Settings(-4000, 4000, 0.2, 5.0, 5, 15, 1000.0, 0L, 0.0);
        ServerCore core = TestServers.core(tmp, sched, reg -> new SuperflatWorldSource(reg, 0), ld);
        assertEquals(-4000.0, core.border().getCenterX());
        World nether = nether(core);
        assertEquals(-500.0, nether.border().getCenterX(), "옛 보더는 중심을 좌표 비로 나눠 옮긴다");
        assertEquals(500.0, nether.border().getCenterZ());
        assertEquals(1000.0, nether.border().getSize());
        assertEquals(core.border().getAbsoluteMaxSize(), nether.border().getAbsoluteMaxSize(), "ServerLevel 생성자 setAbsoluteMaxSize(max-world-size)");
        assertNull(ld.legacyWorldBorder, "모든 차원이 받은 뒤에는 level.dat 에서 지운다");
        core.border().setSize(10);
        assertEquals(1000.0, nether.border().getSize(), "뒤로는 따라가지 않는다");
    }

    @Test
    void savedBorderFileRoundTrips() throws Exception {
        var s = new WorldBorder.Settings(12.5, -7.0, 0.75, 3.0, 8, 20, 300.0, 45_000L, 500.0);
        assertNull(BorderData.read(tmp));
        BorderData.write(tmp, s);
        assertTrue(BorderData.exists(tmp));
        assertEquals(s, BorderData.read(tmp));
    }
}
