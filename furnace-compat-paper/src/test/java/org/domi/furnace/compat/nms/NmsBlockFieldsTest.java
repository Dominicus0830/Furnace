package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluids;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 블록 필드 리다이렉트 값(12-05, block-core2.spec 의 {@code =>} 줄): 블록 표가 ShimCtor 로 만든 블록 객체의 Paper 생성자 필드를
 * 서버 블록 정의 값으로 준다. 기대값은 바닐라 1.21.1 Blocks·하위 클래스 생성자 그대로.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsBlockFieldsTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void liquidIsWaterLavaAndBubbleColumn() {
        assertTrue(NmsBlockFields.stateLiquid(Blocks.WATER.defaultBlockState()));
        assertTrue(NmsBlockFields.stateLiquid(Blocks.LAVA.defaultBlockState()));
        assertTrue(NmsBlockFields.stateLiquid(Blocks.BUBBLE_COLUMN.defaultBlockState()));
        assertFalse(NmsBlockFields.stateLiquid(Blocks.STONE.defaultBlockState()));
        assertFalse(NmsBlockFields.stateLiquid(Blocks.SEAGRASS.defaultBlockState()));
    }

    @Test
    void dropsAreTheVanillaLootTableKeys() {
        assertEquals("minecraft:blocks/stone", NmsBlockFields.drops(Blocks.STONE).location().toString());
        assertEquals("minecraft:empty", NmsBlockFields.drops(Blocks.AIR).location().toString(), "noLootTable = BuiltInLootTables.EMPTY");
        assertSame(NmsBlockFields.drops(Blocks.AIR), NmsBlockFields.drops(Blocks.WATER), "열쇠는 내부 표로 같은 객체");
    }

    @Test
    void flowerPotsHoldTheirPlant() {
        assertSame(Blocks.DANDELION, NmsBlockFields.potted((FlowerPotBlock) Blocks.POTTED_DANDELION));
        assertSame(Blocks.AZALEA, NmsBlockFields.potted((FlowerPotBlock) Blocks.POTTED_AZALEA_BUSH), "potted_azalea_bush 의 식물은 azalea");
        assertSame(Blocks.AIR, NmsBlockFields.potted((FlowerPotBlock) Blocks.FLOWER_POT));
    }

    @Test
    void liquidBlocksCarryTheirSourceFluid() {
        assertSame(Fluids.WATER, NmsBlockFields.fluid((LiquidBlock) Blocks.WATER));
        assertSame(Fluids.LAVA, NmsBlockFields.fluid((LiquidBlock) Blocks.LAVA));
    }

    @Test
    void growingPlantsGrowTheVanillaWay() {
        assertEquals(Direction.UP, NmsBlockFields.growthDirection((GrowingPlantBlock) Blocks.KELP));
        assertEquals(Direction.UP, NmsBlockFields.growthDirection((GrowingPlantBlock) Blocks.TWISTING_VINES_PLANT));
        assertEquals(Direction.DOWN, NmsBlockFields.growthDirection((GrowingPlantBlock) Blocks.WEEPING_VINES));
        assertEquals(Direction.DOWN, NmsBlockFields.growthDirection((GrowingPlantBlock) Blocks.CAVE_VINES_PLANT));
        // 바닐라 KelpBlock.SHAPE = Block.box(0, 0, 0, 16, 9, 16)
        assertArrayEquals(new double[] {0, 0, 0, 1, 0.5625, 1}, NmsBlockFields.growingShape((GrowingPlantBlock) Blocks.KELP).furnaceBoxes());
    }
}
