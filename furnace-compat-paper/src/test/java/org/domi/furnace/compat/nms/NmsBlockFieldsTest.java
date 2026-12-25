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
        assertSame(Blocks.AZALEA, NmsBlockFields.potted((FlowerPotBlock) Blocks.POTTED_AZALEA), "potted_azalea_bush 의 식물은 azalea");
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

    @Test
    void blockEntityTypeConstantsAreTheRegistryValues() throws Exception {
        int n = 0;
        for (var f : net.minecraft.world.level.block.entity.BlockEntityType.class.getFields()) {
            if (f.getType() != net.minecraft.world.level.block.entity.BlockEntityType.class) continue;
            var id = net.minecraft.resources.ResourceLocation.withDefaultNamespace(f.getName().toLowerCase(java.util.Locale.ROOT));
            assertSame(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(id), f.get(null), f.getName());
            n++;
        }
        assertEquals(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.size(), n, "상수는 레지스트리의 모든 종류");
    }

    @Test
    void bannerAndCandleCakeByColorAndCandle() {
        assertSame(b("red_banner"), net.minecraft.world.level.block.BannerBlock.byColor(net.minecraft.world.item.DyeColor.RED));
        assertSame(b("candle_cake"), net.minecraft.world.level.block.CandleCakeBlock.byCandle((net.minecraft.world.level.block.CandleBlock) Blocks.CANDLE).getBlock());
        assertSame(b("blue_candle_cake"),
                net.minecraft.world.level.block.CandleCakeBlock.byCandle((net.minecraft.world.level.block.CandleBlock) b("blue_candle")).getBlock());
    }

    private static net.minecraft.world.level.block.Block b(String id) { return NmsBlocks.get("minecraft:" + id); }

    @Test
    void definitionParametersFillSubclassFields() {
        assertEquals(net.minecraft.world.item.DyeColor.RED, NmsBlockFields.color(b("red_bed")));
        assertEquals(net.minecraft.world.item.DyeColor.WHITE, NmsBlockFields.color(b("white_wall_banner")));
        assertEquals(null, NmsBlockFields.color(b("shulker_box")), "색 없는 셜커 상자는 null");
        assertSame(b("stone"), NmsBlockFields.hostBlock(b("infested_stone")));
        assertSame(b("white_concrete"), NmsBlockFields.concrete(b("white_concrete_powder")));
        assertSame(b("dead_tube_coral_wall_fan"), NmsBlockFields.deadBlock(b("tube_coral_wall_fan")));
        assertSame(b("tripwire_hook"), NmsBlockFields.hook(b("tripwire")));
        assertSame(b("oak_planks"), NmsBlockFields.stairBase(b("oak_stairs")));
        assertEquals(30, NmsBlockFields.ticksToStayPressed(b("oak_button")));
        assertEquals(20, NmsBlockFields.ticksToStayPressed(b("stone_button")));
        assertEquals(150, NmsBlockFields.maxWeight(b("heavy_weighted_pressure_plate")));
        assertTrue(NmsBlockFields.automatic(b("chain_command_block")));
        assertFalse(NmsBlockFields.automatic(b("command_block")));
        assertEquals(2, NmsBlockFields.campfireDamage(b("soul_campfire")));
        assertSame(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, NmsBlockFields.flameParticle(b("soul_wall_torch")));
        assertEquals("minecraft:crimson_fungus_planted", NmsBlockFields.feature(b("crimson_fungus")).location().toString());
        assertEquals("minecraft:pumpkin_seeds", NmsBlockFields.seed(b("attached_pumpkin_stem")).location().toString());
    }

    @Test
    void constructorConstantsMatchPaperBytecode() {
        assertFalse(NmsBlockFields.railStraight(b("rail")));
        assertTrue(NmsBlockFields.railStraight(b("activator_rail")));
        assertEquals(2.0F, NmsBlockFields.fireDamage(b("soul_fire")));
        assertEquals(0.14, NmsBlockFields.growPerTickProbability(b("kelp")));
        assertTrue(NmsBlockFields.scheduleFluidTicks(b("kelp_plant")));
        assertFalse(NmsBlockFields.scheduleFluidTicks(b("weeping_vines")));
        assertEquals("minecraft:trapped_chest",
                net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(NmsBlockFields.chestEntityType(b("trapped_chest")).get()).toString());
    }

    @Test
    void fireOddsAreTheBootstrapTable() {
        var ignite = NmsBlockFields.igniteOdds(b("fire"));
        // 바닐라 FireBlock.bootStrap: setFlammable(OAK_PLANKS, 5, 20), setFlammable(HAY_BLOCK, 60, 20)
        assertEquals(5, ignite.getInt(b("oak_planks")));
        assertEquals(20, NmsBlockFields.burnOdds(b("fire")).getInt(b("oak_planks")));
        assertEquals(60, ignite.getInt(b("hay_block")));
        assertEquals(0, ignite.getInt(b("stone")));
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class, () -> ignite.put(b("stone"), 1), "읽기 전용");
    }

    private static net.minecraft.world.item.Item item(String id) { return NmsItems.get("minecraft:" + id); }

    @Test
    void itemFieldsFollowVanillaItemsRegistration() {
        assertSame(b("wall_torch"), NmsItemFields.wallBlock(item("torch")));
        assertSame(b("dead_tube_coral_wall_fan"), NmsItemFields.wallBlock(item("dead_tube_coral_fan")));
        assertSame(b("oak_wall_hanging_sign"), NmsItemFields.wallBlock(item("oak_hanging_sign")));
        assertSame(b("redstone_wire"), NmsItemFields.block(item("redstone")));
        assertEquals(net.minecraft.world.item.DyeColor.LIGHT_BLUE, NmsItemFields.dyeColor(item("light_blue_dye")));
        assertEquals("minecraft:mooshroom", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(NmsItemFields.spawnEggType(item("mooshroom_spawn_egg"))).toString());
        assertEquals("minecraft:tropical_fish", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(NmsItemFields.mobBucketType(item("tropical_fish_bucket"))).toString());
        assertEquals("minecraft:glow_item_frame", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(NmsItemFields.hangingType(item("glow_item_frame"))).toString());
        assertSame(net.minecraft.world.level.material.Fluids.EMPTY, NmsItemFields.bucketContent(item("bucket")));
        assertSame(net.minecraft.world.level.material.Fluids.WATER, NmsItemFields.bucketContent(item("axolotl_bucket")));
        assertSame(net.minecraft.world.level.material.Fluids.LAVA, NmsItemFields.bucketContent(item("lava_bucket")));
    }

    @org.junit.jupiter.api.Test
    void itemDisplayFields() {
        assertEquals("minecraft:textures/entity/horse/armor/horse_armor_gold.png", NmsItemFields.armorTexture(item("golden_horse_armor")).toString());
        assertEquals("minecraft:textures/entity/wolf/wolf_armor_overlay.png", NmsItemFields.armorOverlayTexture(item("wolf_armor")).toString());
        org.junit.jupiter.api.Assertions.assertNull(NmsItemFields.armorOverlayTexture(item("leather_horse_armor")));
        org.junit.jupiter.api.Assertions.assertTrue(NmsItemFields.boatHasChest(item("bamboo_chest_raft")));
        org.junit.jupiter.api.Assertions.assertFalse(NmsItemFields.boatHasChest(item("oak_boat")));
        assertEquals(net.minecraft.core.Direction.UP, NmsItemFields.attachmentDirection(item("oak_hanging_sign")));
        assertEquals(net.minecraft.core.Direction.DOWN, NmsItemFields.attachmentDirection(item("oak_sign")));
        assertSame(net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_FISH, NmsItemFields.mobBucketSound(item("cod_bucket")));
        assertEquals(9, NmsSmithingTemplates.baseSlotIcons(item("netherite_upgrade_smithing_template")).size());
        assertEquals(7, NmsSmithingTemplates.additionalSlotIcons(item("coast_armor_trim_smithing_template")).size());
        assertEquals("trim_pattern.minecraft.coast",
            ((net.minecraft.network.chat.contents.TranslatableContents) NmsSmithingTemplates.upgradeDescription(item("coast_armor_trim_smithing_template")).getContents()).getKey());
    }

    @org.junit.jupiter.api.Test
    void definitionParameterFields() {
        assertEquals(7f, NmsBlockFields.amethystHeight(b("amethyst_cluster")));
        assertEquals(3f, NmsBlockFields.amethystAabbOffset(b("amethyst_cluster")));
        assertEquals(new net.minecraft.util.ColorRGBA(0x00DBD3A0), NmsBlockFields.dustColor(b("sand")));
        assertSame(b("candle"), NmsBlockFields.candleBlock(b("candle_cake")));
    }

    @org.junit.jupiter.api.Test
    void beaconBeamColors() {
        assertEquals(net.minecraft.world.item.DyeColor.WHITE, NmsBeaconBeams.beamColor("beacon"));
        assertEquals(net.minecraft.world.item.DyeColor.LIGHT_BLUE, NmsBeaconBeams.beamColor("light_blue_stained_glass_pane"));
        org.junit.jupiter.api.Assertions.assertNull(NmsBeaconBeams.beamColor("glass"));
        assertEquals(0xFF7F3F00, NmsBeaconBeams.average(0xFFFF0000, 0xFF007F00));
    }

    @org.junit.jupiter.api.Test
    void menuValueNames() {
        org.junit.jupiter.api.Assertions.assertNull(NmsMenuValues.effect(""));
        var speed = NmsMenuValues.effect("minecraft:speed");
        assertEquals("minecraft:speed", NmsMenuValues.effectName(java.util.Optional.of(speed)));
        assertEquals("", NmsMenuValues.effectName(java.util.Optional.empty()));
    }
}
