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
import org.domi.furnace.compat.nms.port.gen.LevelgenPorts;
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
    TestPlayer tp;
    int baseX, baseZ;
    static final int Y = 150;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("LevelReader");
        server.tick(3);
        var loc = tp.player().location();
        baseX = Math.floorDiv((int) Math.floor(loc.x()), 16) * 16;
        baseZ = Math.floorDiv((int) Math.floor(loc.z()), 16) * 16;
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        server.execute("forceload add " + baseX + " " + baseZ + " " + (baseX + 15) + " " + (baseZ + 15));
        server.tick(5);
        // 부하 때 청크가 늦게 준비되면 setblock 이 아직 안 된 채 읽혀 값이 어긋난다 — 접속자가 그 청크를 받을 때까지 기다린다
        var joined = server.internals().playerByName("LevelReader");
        var home = new org.domi.furnace.server.world.ChunkPos(baseX >> 4, baseZ >> 4);
        for (int i = 0; i < 400 && !server.internals().world().chunkReady(home, joined); i++) server.tick();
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

    // ───────────── 하늘 어둠: 바닐라는 틱마다 updateSkyBrightness 로 정한 칸을 읽는다 ─────────────

    @Test
    void dayAndNightFollowTheTickedSkyDarkenSlot() {
        server.execute("weather clear");
        server.tick(100);
        server.execute("time set 6000");
        server.tick(2);
        assertEquals(0, LevelChunkStoragePorts.Level$getSkyDarken(level), "한낮 맑음");
        assertTrue(LevelChunkStoragePorts.Level$isDay(level));
        assertFalse(LevelChunkStoragePorts.Level$isNight(level));
        server.execute("time set 18000");
        server.tick(2);
        assertEquals(11, LevelChunkStoragePorts.Level$getSkyDarken(level), "한밤");
        assertFalse(LevelChunkStoragePorts.Level$isDay(level));
        assertTrue(LevelChunkStoragePorts.Level$isNight(level));
        assertEquals(server.internals().world().skyDarkenCached(), LevelChunkStoragePorts.Level$getSkyDarken(level));
        server.execute("time set 6000");
        server.tick(2);
    }

    @Test
    void rainAndThunderFollowTheWeatherClockFromAnyThread() throws Exception {
        var world = server.internals().world();
        server.execute("weather clear");
        server.tick(100);
        assertFalse(LevelChunkStoragePorts.Level$isRaining(level));
        assertFalse(LevelChunkStoragePorts.Level$isThundering(level));
        server.execute("weather thunder");
        server.tick(120);
        assertTrue(LevelChunkStoragePorts.Level$isRaining(level), "비 세기 > 0.2");
        assertTrue(LevelChunkStoragePorts.Level$isThundering(level), "천둥 세기 > 0.9");
        assertEquals(world.isRaining(), LevelChunkStoragePorts.Level$isRaining(level));
        assertEquals(world.isThundering(), LevelChunkStoragePorts.Level$isThundering(level));
        // 테스트 스레드(틱 스레드가 아님)에서도 부른다 = check=any
        boolean[] other = new boolean[2];
        Thread t = new Thread(() -> {
            other[0] = LevelChunkStoragePorts.Level$isRaining(level);
            other[1] = LevelChunkStoragePorts.Level$isThundering(level);
        });
        t.start();
        t.join();
        assertTrue(other[0] && other[1]);
        server.execute("weather clear");
        server.tick(120);
        assertFalse(LevelChunkStoragePorts.Level$isRaining(level));
    }

    @Test
    void blockEventIsQueuedAndBroadcastAtTickEndOnce() {
        var loc = tp.player().location();
        BlockPos p = new BlockPos((int) Math.floor(loc.x()) + 1, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        on(p, () -> level.setBlock(p, Blocks.NOTE_BLOCK.defaultBlockState(), 2 | 16));
        server.tick(2);
        tp.clearReceived();
        on(p, () -> {
            LevelChunkStoragePorts.Level$blockEvent(level, p, Blocks.NOTE_BLOCK, 0, 0);
            LevelChunkStoragePorts.Level$blockEvent(level, p, Blocks.NOTE_BLOCK, 0, 0);   // 같은 이벤트는 집합이라 한 번
            return null;
        });
        server.tick(2);
        long n = tp.received().stream().filter(x -> x.type() == org.domi.furnace.api.packet.PacketTypes.Clientbound.BLOCK_EVENT).count();
        assertEquals(1, n, "block event packet sent once");
    }

    @Test
    void fillVanillaLevelReadsMatchTheServer() {
        var world = server.internals().world();
        // 날씨 보간: 맑음이면 0, 폭풍이면 1 쪽, 스텁 값 = 서버 월드 값
        server.execute("weather clear");
        server.tick(120);
        assertEquals(0.0F, LevelChunkStoragePorts.Level$getRainLevel(level, 1.0F));
        assertEquals(0.0F, LevelChunkStoragePorts.Level$getThunderLevel(level, 1.0F));
        server.execute("weather thunder");
        server.tick(120);
        assertEquals(world.getRainLevel(0.5F), LevelChunkStoragePorts.Level$getRainLevel(level, 0.5F));
        assertEquals(world.getThunderLevel(1.0F), LevelChunkStoragePorts.Level$getThunderLevel(level, 1.0F));
        assertTrue(LevelChunkStoragePorts.Level$getRainLevel(level, 1.0F) > 0.9F);
        server.execute("weather clear");
        server.tick(120);
        // 해의 각도 = 서버 시계로 같은 식
        server.execute("time set 18000");
        server.tick(2);
        assertEquals(world.getSunAngle(1.0F), LevelChunkStoragePorts.Level$getSunAngle(level, 1.0F));
        assertEquals(0.5F * 6.2831855F, LevelChunkStoragePorts.Level$getSunAngle(level, 0.0F), 0.01F, "한밤(18000)의 timeOfDay 는 0.5");
        // 지도 색(바닐라 MapColor 표): 번호 0 은 0, 돌(11)의 NORMAL(220) 밝기는 alpha 255
        assertEquals(0, LevelChunkStoragePorts.MapColor$getColorFromPackedId(0));
        assertEquals(0xFF, LevelChunkStoragePorts.MapColor$getColorFromPackedId((11 << 2) | 1) >>> 24);
        assertEquals(org.domi.furnace.server.map.MapColor.colorFromPackedId((12 << 2) | 2), LevelChunkStoragePorts.MapColor$getColorFromPackedId((12 << 2) | 2));
        // 월드 경계·밝기 값
        BlockPos in = new BlockPos(baseX + 3, Y, baseZ + 3);
        BlockPos high = new BlockPos(baseX + 3, 5000, baseZ + 3);
        BlockPos far = new BlockPos(30000000, Y, baseZ);
        assertTrue(on(in, () -> LevelChunkStoragePorts.Level$isInWorldBounds(level, in)));
        assertFalse(on(in, () -> LevelChunkStoragePorts.Level$isInWorldBounds(level, high)));
        float[] light = on(in, () -> new float[] {LevelChunkStoragePorts.LevelReader$getLightLevelDependentMagicValue(level, in), LevelChunkStoragePorts.LevelReader$getPathfindingCostFromLightLevels(level, in), serverLevel(in).getLightLevelDependentMagicValue(pos(in))});
        assertEquals(light[2], light[0]);
        assertEquals(light[2] - 0.5F, light[1]);
        // 바닐라 Climate.quantizeCoord/unquantizeCoord
        assertEquals((long) (0.3F * 10000.0F), LevelChunkStoragePorts.Climate$quantizeCoord(0.3F));
        assertEquals(1234L / 10000.0F, LevelChunkStoragePorts.Climate$unquantizeCoord(1234L));
    }

    @Test
    void canSeeSkyFromBelowWaterPassesLiquidButNotStone() {
        int x = baseX + 10, z = baseZ + 10;
        BlockPos stone = new BlockPos(x, 62, z), below = new BlockPos(x, 50, z), above = new BlockPos(x, 80, z);
        // 바다 높이 위는 canSeeSky 와 같고, 아래는 사이의 돌(빛을 막음)이 막고 물은 지나간다
        for (int y = 51; y <= 63; y++) {
            BlockPos p = new BlockPos(x, y, z);
            on(p, () -> level.setBlock(p, Blocks.WATER.defaultBlockState(), 2 | 16));
        }
        boolean[] r = on(below, () -> new boolean[] {LevelChunkStoragePorts.LevelReader$canSeeSkyFromBelowWater(level, below), serverLevel(below).canSeeSkyFromBelowWater(pos(below)),
                LevelChunkStoragePorts.LevelReader$canSeeSkyFromBelowWater(level, above), serverLevel(above).canSeeSkyFromBelowWater(pos(above))});
        assertEquals(r[1], r[0]);
        assertEquals(r[3], r[2]);
        on(stone, () -> level.setBlock(stone, Blocks.STONE.defaultBlockState(), 2 | 16));
        assertFalse(on(below, () -> LevelChunkStoragePorts.LevelReader$canSeeSkyFromBelowWater(level, below)), "stone between the sea level and the position blocks the light");
    }

    @Test
    void treeFeatureCellRulesFollowTheVanillaTags() {
        String[][] cases = {{"minecraft:air", "true", "true"}, {"minecraft:oak_leaves", "true", "true"}, {"minecraft:short_grass", "false", "true"},
                {"minecraft:stone", "false", "false"}, {"minecraft:water", "false", "true"}, {"minecraft:vine", "false", "true"}};
        for (int i = 0; i < cases.length; i++) {
            BlockPos p = new BlockPos(baseX + 2 + i, Y, baseZ + 5);
            server.execute("setblock " + p.getX() + " " + p.getY() + " " + p.getZ() + " " + cases[i][0]);
            server.tick(2);
            assertEquals(Boolean.parseBoolean(cases[i][1]), LevelgenPorts.TreeFeature$isAirOrLeaves(level, p), "isAirOrLeaves " + cases[i][0]);
            assertEquals(Boolean.parseBoolean(cases[i][2]), LevelgenPorts.TreeFeature$validTreePos(level, p), "validTreePos " + cases[i][0]);
        }
    }

    @Test
    void dimensionTypeReadsMatchTheServerRecordFromAnyThread() {
        org.domi.furnace.server.world.World w = server.internals().world().regionizer().ownerOf(baseX >> 4, baseZ >> 4).level().world();
        org.domi.furnace.server.world.DimensionType s = w.dimensionType();
        net.minecraft.world.level.dimension.DimensionType d = level.dimensionType();
        for (boolean global : new boolean[] {false, true}) {
            java.util.function.Supplier<Object[]> read = () -> new Object[] {d.ambientLight(), d.bedWorks(), d.coordinateScale(), d.hasRaids(), d.logicalHeight(), d.monsterSpawnBlockLightLimit(),
                    d.natural(), d.piglinSafe(), d.respawnAnchorWorks(), d.hasFixedTime(), d.timeOfDay(6000L), d.timeOfDay(18000L), d.timeOfDay(0L)};
            Object[] got = global ? server.onGlobal(read::get) : read.get();
            Object[] want = {s.ambientLight(), s.bedWorks(), s.coordinateScale(), s.hasRaids(), s.logicalHeight(), s.monsterSpawnBlockLightLimit(),
                    s.natural(), s.piglinSafe(), s.respawnAnchorWorks(), s.hasFixedTime(), s.timeOfDay(6000L), s.timeOfDay(18000L), s.timeOfDay(0L)};
            org.junit.jupiter.api.Assertions.assertArrayEquals(want, got, global ? "global thread" : "test thread");
        }
        // 바닐라 식 기준: 고정 시각이 없으면 정오(6000)는 0, 자정(18000)은 0.5 부근 — 서버 값과 같은 식
        assertEquals(s.hasFixedTime() ? s.timeOfDay(0L) : 0.0F, d.timeOfDay(6000L), 0.001F);
    }

    @Test
    void structurePieceReorientFollowsTheVanillaNeighbourRules() {
        BlockPos c = new BlockPos(baseX + 8, Y, baseZ + 8);
        int[][] around = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};   // north, east, south, west
        String[] names = {"north", "east", "south", "west"};
        net.minecraft.world.level.block.state.BlockState chestNorth = net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState();
        // {주변 칸 네 개(s=돌, c=상자, .=공기), 기대 방향}: 상자가 하나라도 있으면 그대로(north), 돌이 하나면 그 반대쪽, 둘 이상이면 원래 방향(north)에서 막힌 만큼
        String[][] cases = {{"....", "north"}, {".s..", "west"}, {"..s.", "north"}, {"s...", "south"}, {".s.s", "north"}, {"c.s.", "north"}, {"s.s.", "west"}};
        for (String[] k : cases) {
            for (int d = 0; d < 4; d++) {
                String block = switch (k[0].charAt(d)) { case 's' -> "minecraft:stone"; case 'c' -> "minecraft:chest"; default -> "minecraft:air"; };
                server.execute("setblock " + (c.getX() + around[d][0]) + " " + c.getY() + " " + (c.getZ() + around[d][1]) + " " + block);
            }
            server.tick(2);
            var got = LevelgenPorts.StructurePiece$reorient(level, c, chestNorth);
            assertEquals(k[1], org.domi.furnace.server.block.B.prop("facing").valueName(got.furnaceStateId()), "neighbours " + k[0]);
        }
        // 북·남이 모두 돌("s.s."): 돌이 둘이라 이웃 방식을 버리고 원래 north 에서 시작 — 막힘 → 반대 south 도 막힘 → 시계 방향 west(열림) → west
    }

    @Test
    void worldBorderClampToBoundsMatchesTheVanillaFormula() {
        org.domi.furnace.server.world.World w = server.internals().world().regionizer().ownerOf(baseX >> 4, baseZ >> 4).level().world();
        server.execute("worldborder center 100 -50");
        server.execute("worldborder set 200");
        server.tick(3);
        var border = level.getWorldBorder();
        double minX = w.border().getMinX(), maxX = w.border().getMaxX(), minZ = w.border().getMinZ(), maxZ = w.border().getMaxZ();
        double[][] probes = {{0, 64.5, 0}, {1e9, -3.2, -1e9}, {-1e9, 400.9, 1e9}, {100.5, 70.0, -50.5}, {minX - 0.5, 0, maxZ}, {maxX, 5.75, minZ}};
        for (double[] p : probes) {
            int ex = (int) Math.floor(Math.min(Math.max(p[0], minX), maxX - 1.0D)), ez = (int) Math.floor(Math.min(Math.max(p[2], minZ), maxZ - 1.0D));
            BlockPos got = LevelChunkStoragePorts.WorldBorder$clampToBounds(border, p[0], p[1], p[2]);
            assertEquals(new BlockPos(ex, (int) Math.floor(p[1]), ez), got, "clamp " + java.util.Arrays.toString(p));
        }
        // BlockPos 인자 꼴은 같은 식에 (double) 좌표
        BlockPos in = new BlockPos(1000000, 70, -1000000);
        assertEquals(new BlockPos((int) Math.floor(Math.min(Math.max(1000000.0, minX), maxX - 1.0D)), 70, (int) Math.floor(Math.min(Math.max(-1000000.0, minZ), maxZ - 1.0D))),
                LevelChunkStoragePorts.WorldBorder$clampToBounds$2(border, in));
        server.execute("worldborder set 59999968");
        server.execute("worldborder center 0 0");
        server.tick(2);
    }

    @Test
    void hasChunksAtFollowsTheLoadedChunkTableFromAnyThread() {
        // baseX/baseZ 칸의 청크는 forceload 로 로드됨, 아주 먼 곳은 로드되지 않음
        int far = baseX + 16 * 5000;
        for (boolean global : new boolean[] {false, true}) {
            java.util.function.Supplier<boolean[]> read = () -> new boolean[] {
                    LevelChunkStoragePorts.LevelReader$hasChunksAt(level, baseX, baseZ, baseX + 15, baseZ + 15),
                    LevelChunkStoragePorts.LevelReader$hasChunksAt(level, baseX, baseZ, baseX + 16, baseZ + 15),   // 옆 청크가 걸치면(로드 안 됨) 거짓일 수 있다 — 아래서 서버 값과 견준다
                    LevelChunkStoragePorts.LevelReader$hasChunksAt(level, far, baseZ, far + 3, baseZ + 3),
                    LevelChunkStoragePorts.LevelReader$hasChunksAt$2(level, baseX, 0, baseZ, baseX + 15, 10, baseZ + 15),
                    LevelChunkStoragePorts.LevelReader$hasChunksAt$2(level, baseX, 5000, baseZ, baseX + 15, 6000, baseZ + 15),   // 월드 높이 위 → 거짓
                    LevelChunkStoragePorts.LevelReader$hasChunksAt$2(level, baseX, -5000, baseZ, baseX + 15, -4000, baseZ + 15),   // 월드 높이 아래 → 거짓
                    LevelChunkStoragePorts.LevelReader$hasChunksAt$3(level, new BlockPos(baseX, 0, baseZ), new BlockPos(baseX + 15, 10, baseZ + 15))};
            boolean[] got = global ? server.onGlobal(read::get) : read.get();
            org.domi.furnace.server.world.World w = server.internals().world().regionizer().ownerOf(baseX >> 4, baseZ >> 4).level().world();
            assertTrue(got[0], "loaded chunk");
            assertEquals(w.isChunkLoaded((baseX + 16) >> 4, baseZ >> 4) && w.isChunkLoaded(baseX >> 4, baseZ >> 4), got[1], "neighbour chunk follows the table");
            assertFalse(got[2], "far chunk is not loaded");
            assertTrue(got[3], "loaded chunk within the height range");
            assertFalse(got[4], "above the build height");
            assertFalse(got[5], "below the build height");
            assertTrue(got[6], "BlockPos form");
        }
    }

    @Test
    void isDebugFollowsTheWorldKindFromAnyThread() {
        org.domi.furnace.server.world.World w = server.internals().world().regionizer().ownerOf(baseX >> 4, baseZ >> 4).level().world();
        assertEquals(w.isDebugLevel(), LevelChunkStoragePorts.Level$isDebug(level), "test thread");
        assertEquals(w.isDebugLevel(), (boolean) server.onGlobal(() -> LevelChunkStoragePorts.Level$isDebug(level)), "global thread");
    }

    @Test
    void getMaxLocalRawBrightnessMatchesTheRegionLevel() {
        server.execute("time set 6000");
        server.tick(2);
        BlockPos p = new BlockPos(baseX + 3, Y, baseZ + 11);
        int[] both = on(p, () -> new int[] {LevelChunkStoragePorts.LevelReader$getMaxLocalRawBrightness(level, p), serverLevel(p).getMaxLocalRawBrightness(pos(p))});
        assertEquals(both[1], both[0]);
        assertTrue(both[0] >= 0 && both[0] <= 15);
        // 두 인자 꼴(amount): 서버 BlockLevel 과 같고, 월드 밖은 amount 와 상관없이 15
        for (int amount : new int[] {0, 4, 15}) {
            int[] two = on(p, () -> new int[] {LevelChunkStoragePorts.LevelReader$getMaxLocalRawBrightness$2(level, p, amount), serverLevel(p).getMaxLocalRawBrightness(pos(p), amount)});
            assertEquals(two[1], two[0], "amount " + amount);
        }
        assertEquals(15, LevelChunkStoragePorts.LevelReader$getMaxLocalRawBrightness$2(level, new BlockPos(30000000, Y, 0), 15));
        // 월드 밖(가로 ±3천만): 바닐라처럼 지역 검사 없이 바로 15 — 시험 스레드·틱 스레드 어느 쪽에서도
        for (int[] c : new int[][] {{30000000, 0}, {-30000001, 5}, {7, 30000000}, {0, -30000001}}) {
            BlockPos far = new BlockPos(c[0], Y, c[1]);
            assertEquals(15, LevelChunkStoragePorts.LevelReader$getMaxLocalRawBrightness(level, far), "test thread " + far);
            assertEquals(15, (int) server.onGlobal(() -> LevelChunkStoragePorts.LevelReader$getMaxLocalRawBrightness(level, far)), "global thread " + far);
        }
    }

    // ───────────── levelEvent: 64칸 안의 플레이어에게 패킷 ─────────────

    @Test
    void levelEventReachesNearbyPlayers() {
        var loc = tp.player().location();
        BlockPos p = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        tp.clearReceived();
        on(p, () -> {
            LevelChunkStoragePorts.LevelAccessor$levelEvent(level, 1010, p, 0);
            return null;
        });
        server.tick(2);
        long n = tp.received().stream().filter(x -> x.type() == org.domi.furnace.api.packet.PacketTypes.Clientbound.LEVEL_EVENT).count();
        assertEquals(1, n, "level event packet sent once");
    }

    // ───────────── blockEntityChanged: 청크를 저장 목록에 올린다 ─────────────

    @Test
    void blockEntityChangedMarksTheChunkForSaving() {
        BlockPos p = new BlockPos(baseX + 6, Y, baseZ + 6);
        boolean[] dirty = on(p, () -> {
            var region = server.internals().world().regionizer().ownerOf(p.getX() >> 4, p.getZ() >> 4);
            var col = region.loadedOwnedChunk(p.getX() >> 4, p.getZ() >> 4);
            region.saveDirtyChunks();
            boolean before = col.dirty();
            LevelChunkStoragePorts.Level$blockEntityChanged(level, p);
            return new boolean[] {before, col.dirty()};
        });
        assertFalse(dirty[0], "clean after a flush");
        assertTrue(dirty[1], "setUnsaved(true): the chunk itself is dirty after blockEntityChanged");
    }
}
