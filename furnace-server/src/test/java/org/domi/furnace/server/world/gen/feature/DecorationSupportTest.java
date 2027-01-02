package org.domi.furnace.server.world.gen.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.StateIds;
import org.domi.furnace.server.world.block.BlockShapes;
import org.domi.furnace.server.world.block.ShapeUpdater;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.decorator.BeehiveDecorator;
import org.domi.furnace.server.world.gen.feature.decorator.TreeDecorator;
import org.junit.jupiter.api.Test;

/** 장식이 서로 겹칠 때의 규칙 — 순서를 똑같이 맞춘 바닐라 월드와 칸 단위로 견줘 찾은 차이들(context-notes/2026-12-24-worldgen-order-compare.md). */
class DecorationSupportTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final BlockShapes SHAPES = BlockShapes.of(REG);

    private final ChunkColumn col = new ChunkColumn(0);
    private final FeatureWorldView view = new FeatureWorldView(col, 0, 0, new int[ChunkColumn.SECTION_COUNT * 64]);

    private static int id(String name) { return REG.defaultStateId("minecraft:" + name); }

    private static int id(String name, Map<String, String> props) { return REG.stateIdOrAir("minecraft:" + name, props); }

    private static WorldgenRandom random(long seed) {
        WorldgenRandom r = new WorldgenRandom();
        r.setSeed(seed);
        return r;
    }

    @Test
    void aFlowerWhoseTopHalfBecameLeavesDisappearsAtTheTreeEdge() {
        col.setBlock(8, 63, 8, id("grass_block"));
        col.setBlock(8, 64, 8, id("lilac", Map.of("half", "lower")));
        col.setBlock(8, 65, 8, id("oak_leaves"));

        ShapeUpdater.updateEdge(view, SHAPES, 8, 65, 8, BlockShapes.DOWN);

        assertEquals(StateIds.AIR, view.getBlock(8, 64, 8));
    }

    @Test
    void plantsNextToAnEdgeStayOnlyOnTheGroundTheyNeed() {
        for (String plant : new String[] {"azalea", "seagrass", "crimson_roots", "warped_fungus", "bamboo_sapling"}) {
            col.setBlock(8, 63, 8, StateIds.AIR);
            col.setBlock(8, 64, 8, id(plant));
            ShapeUpdater.updateEdge(view, SHAPES, 9, 64, 8, BlockShapes.WEST);
            assertEquals(StateIds.AIR, view.getBlock(8, 64, 8), plant + " over air");

            col.setBlock(8, 63, 8, id("dirt"));
            col.setBlock(8, 64, 8, id(plant));
            ShapeUpdater.updateEdge(view, SHAPES, 9, 64, 8, BlockShapes.WEST);
            assertEquals(id(plant), view.getBlock(8, 64, 8), plant + " over dirt");
        }
    }

    @Test
    void vinesAndGlowLichenNeedAFullFace() {
        assertTrue(SHAPES.canAttachTo(id("stone"), BlockShapes.NORTH));
        assertTrue(SHAPES.canAttachTo(id("oak_leaves"), BlockShapes.NORTH));
        for (String b : new String[] {"wall_torch", "lava", "oak_fence", "iron_chain", "water", "air"}) {
            assertFalse(SHAPES.canAttachTo(id(b), BlockShapes.NORTH), b);
        }
        MultifaceSpreader.Env env = new MultifaceSpreader.Env(REG);
        boolean[] stoneOnly = new boolean[REG.totalStateCount()];
        stoneOnly[id("stone")] = true;
        MultifaceGrowthFeature lichen = new MultifaceGrowthFeature(
            new MultifaceSpreader(env, env.glowLichenBase, false, MultifaceSpreader.ALL_SPREAD_TYPES), 20, false, true, true, 1.0F, stoneOnly);
        col.setBlock(8, 64, 7, id("stone"));
        col.setBlock(9, 64, 8, id("oak_fence"));
        for (int seed = 0; seed < 20; seed++) {
            col.setBlock(8, 64, 8, StateIds.AIR);
            assertTrue(lichen.place(view, random(seed), 8, 64, 8));
            assertTrue(REG.canonicalKeyOf(view.getBlock(8, 64, 8)).contains("east=false"), "seed " + seed);
        }
    }

    @Test
    void kelpGrowsOnlyOnASturdyTop() {
        KelpFeature kelp = new KelpFeature(id("kelp_plant"), new int[] {id("kelp", Map.of("age", "20")), id("kelp", Map.of("age", "21")),
            id("kelp", Map.of("age", "22")), id("kelp", Map.of("age", "23"))}, id("magma_block"));
        for (int y = 51; y < 63; y++) col.setBlock(8, y, 8, StateIds.WATER_SOURCE);
        col.setBlock(8, 50, 8, id("oak_fence"));
        assertFalse(kelp.place(view, random(1), 8, 0, 8));
        assertEquals(StateIds.WATER_SOURCE, view.getBlock(8, 51, 8));
        col.setBlock(8, 50, 8, id("sand"));
        assertTrue(kelp.place(view, random(1), 8, 0, 8));
    }

    /** 1.21.3 은 자리 후보를 월드젠 난수로 섞는다(Util.shuffle) — 확률 1번, 섞기(후보 수 − 1번), 벌(마리 수 1번 + 마리마다 1번). */
    @Test
    void beeNestPlacementLeavesTheWorldgenRandomAlone() {
        List<BlockPos> logs = new ArrayList<>(), leaves = new ArrayList<>();
        for (int y = 64; y < 69; y++) logs.add(new BlockPos(8, y, 8));
        leaves.add(new BlockPos(8, 67, 9));
        TreeConfig config = new TreeConfig(null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null, null,
            id("bee_nest", Map.of("facing", "south", "honey_level", "0")));
        WorldgenRandom used = random(42), expected = random(42);
        new BeehiveDecorator(1.0F).place(new TreeDecorator.Context(view, used, new ArrayList<>(), logs, leaves, new ArrayList<>(), config));

        expected.nextFloat();
        for (int n = 3; n > 1; n--) expected.nextInt(n);   // 잎 아래 첫 높이(y=66)의 통나무 둘레 남·동·서 3칸
        int bees = 2 + expected.nextInt(2);
        for (int i = 0; i < bees; i++) expected.nextInt(599);
        assertEquals(expected.nextLong(), used.nextLong());
    }

    @Test
    void motionBlockingHeightIgnoresGrass() {
        col.setBlock(8, 63, 8, id("grass_block"));
        col.setBlock(8, 64, 8, id("short_grass"));
        List<BlockPos> at = new PlacementModifier.HeightmapPlacement(PlacementModifier.HeightmapPlacement.Type.MOTION_BLOCKING)
            .filter(view, random(0), new BlockPos(8, 0, 8)).toList();
        assertEquals(List.of(new BlockPos(8, 64, 8)), at);
    }

    @Test
    void aDiskUnderGrassMarksTheGrassForPostProcessing() {
        col.setBlock(8, 63, 8, id("dirt"));
        col.setBlock(8, 64, 8, id("short_grass"));
        new DiskFeature(new SimpleStateProvider(id("sand")), List.of(), new TreeIntProvider.Constant(1), 0,
            new BlockPredicate.MatchingStates(Set.of(id("dirt")), 0, 0, 0)).place(view, random(0), 8, 63, 8);

        List<int[]> marks = col.postProcessMarks();
        assertEquals(1, marks.size());
        assertEquals(64, marks.get(0)[1]);
        assertEquals(StateIds.AIR, ShapeUpdater.updateFromNeighbourShapes(view, SHAPES, id("short_grass"), 8, 64, 8));
    }

    @Test
    void mushroomsGrowOnTheNetherRoofAndLeaveBrightSpots() {
        col.setBlock(8, 63, 8, id("bedrock"));
        BlockSurvival survival = new BlockSurvival(REG, new FluidKinds(REG));
        assertFalse(survival.canSurvive(view, StateIds.BROWN_MUSHROOM, 8, 64, 8));
        view.skyLight(false);
        assertTrue(survival.canSurvive(view, StateIds.BROWN_MUSHROOM, 8, 64, 8));

        assertFalse(WorldgenLight.brightnessAtLeast(view, 8, 64, 8, 13));   // 하늘빛 없는 차원은 블록 빛만
        col.setBlock(10, 64, 8, id("glowstone"));
        assertTrue(WorldgenLight.brightnessAtLeast(view, 8, 64, 8, 13));
        col.setBlock(9, 64, 8, id("stone"));
        assertFalse(WorldgenLight.brightnessAtLeast(view, 8, 64, 8, 13));
    }

    /** 둘레에 장식된 청크가 있으면 열린 하늘 아래도 0 이라 버섯이 놓이고, 없으면 땅속도 15 라 놓이지 않는다. 후처리는 진짜 하늘빛으로 거른다. */
    @Test
    void mushroomsAskTheUnlitChunkWhileGeneratingAndTheRealSkyAfterwards() {
        col.setBlock(8, 63, 8, id("stone"));
        BlockSurvival survival = new BlockSurvival(REG, new FluidKinds(REG));
        boolean[] known = new boolean[9];
        view.lightKnown(known);
        assertFalse(survival.canSurvive(view, StateIds.BROWN_MUSHROOM, 8, 64, 8));
        known[4] = true;
        assertTrue(survival.canSurvive(view, StateIds.BROWN_MUSHROOM, 8, 64, 8));

        assertTrue(WorldgenLight.brightnessAtLeast(view, 8, 64, 8, 13));
        for (int x = 5; x <= 11; x++) for (int z = 5; z <= 11; z++) col.setBlock(x, 70, z, id("oak_leaves"));
        assertFalse(WorldgenLight.brightnessAtLeast(view, 8, 64, 8, 13));
        assertTrue(WorldgenLight.brightnessAtLeast(view, 10, 64, 8, 13));   // 하늘이 열린 열에서 두 칸
        assertFalse(WorldgenLight.brightnessAtLeast(view, 9, 64, 8, 13));
    }

    /** LeavesBlock·FallingBlock·LiquidBlock.updateShape 가 거는 예약 — 바닐라 새 청크의 block_ticks·fluid_ticks(지연 0)와 견줬다. */
    @Test
    void treeEdgesScheduleLeavesFallingBlocksAndWater() {
        int far = id("oak_leaves", Map.of("distance", "4", "persistent", "false", "waterlogged", "false"));
        int log = id("oak_log");
        assertTrue(SHAPES.ticksOnShape(far, log));
        assertTrue(SHAPES.ticksOnShape(far, id("air")));
        assertFalse(SHAPES.ticksOnShape(id("oak_leaves", Map.of("distance", "1", "persistent", "false", "waterlogged", "false")), log));
        assertTrue(SHAPES.ticksOnShape(id("gravel"), log));
        assertFalse(SHAPES.ticksOnShape(id("stone"), log));

        assertTrue(SHAPES.shapeTickMatters(far, log, StateIds.AIR));
        assertTrue(SHAPES.shapeTickMatters(far, StateIds.AIR, StateIds.AIR));
        assertFalse(SHAPES.shapeTickMatters(far, StateIds.AIR, id("oak_leaves", Map.of("distance", "3", "persistent", "false", "waterlogged", "false"))));

        assertTrue(SHAPES.ticksFluidOnShape(StateIds.WATER_SOURCE, id("oak_planks")));
        assertFalse(SHAPES.ticksFluidOnShape(id("water", Map.of("level", "3")), id("oak_planks")));
        assertTrue(SHAPES.ticksFluidOnShape(id("seagrass"), id("stone")));
        assertFalse(SHAPES.ticksFluidOnShape(id("tall_seagrass"), id("stone")));
    }
}
