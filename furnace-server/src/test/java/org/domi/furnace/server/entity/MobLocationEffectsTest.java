// 몹의 위치에 따라 켜지는 마법 부여(LocationEffects): 바닐라는 플레이어만이 아니라 모든 LivingEntity 가 돌린다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MobLocationEffectsTest {

    private static final String SOUL = "minecraft:soul_speed", FROST = "minecraft:frost_walker";
    private static final java.util.UUID MODIFIER = java.util.UUID.fromString("87f46a96-686f-4796-b035-22e16ee9e038");

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static ItemStack boots(String enchant, int level) {
        return EnchantTools.update(new ItemStack(ItemContext.id("minecraft:item", "minecraft:diamond_boots"), 1), m -> m.put(enchant, level));
    }

    /** 바닥(y=-61)에 block 을 깐 레벨의 좀비. */
    private static Zombie zombie(BlockPlacementTest.TestLevel level, String block, ItemStack boots) {
        int floor = B.defaultState(block), air = B.defaultState("minecraft:air");
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            level.setBlock(new Pos(x, -61, z), floor, 2, 0);
            level.setBlock(new Pos(x, -60, z), air, 2, 0);
        }
        var z = new Zombie(level, level.nextEntityId());
        z.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(z);
        z.setItemSlot(EquipmentSlot.FEET, boots);
        z.setOnGround(true);
        return z;
    }

    @Test
    void soulSpeedSpeedsUpAMobOnSoulSand() {
        var level = new BlockPlacementTest.TestLevel();
        var z = zombie(level, "minecraft:soul_sand", boots(SOUL, 2));
        double base = z.attributeValue(Attribute.MOVEMENT_SPEED);
        z.onChangedBlock();
        assertEquals(base + 0.03F * (1.0F + 2 * 0.35F), z.attributeValue(Attribute.MOVEMENT_SPEED), 1e-9);
        assertTrue(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER));

        // 켜진 채 공중(0.2 아래 칸이 공기)이면 속도가 남는다. 다른 땅을 밟으면 꺼진다.
        z.moveTo(0.5, -57, 0.5, 0, 0);
        z.setOnGround(false);
        z.onChangedBlock();
        assertTrue(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER));
        level.setBlock(new Pos(3, -61, 3), B.defaultState("minecraft:stone"), 2, 0);
        z.moveTo(3.5, -60, 3.5, 0, 0);
        z.setOnGround(true);
        z.onChangedBlock();
        assertEquals(base, z.attributeValue(Attribute.MOVEMENT_SPEED), 1e-9);
    }

    /** 바닐라 1.20.1: 신발을 갈아 신어도 블록 칸이 바뀔 때까지는 그대로다. */
    @Test
    void changingBootsWaitsForTheNextBlock() {
        var level = new BlockPlacementTest.TestLevel();
        var z = zombie(level, "minecraft:soul_sand", ItemStack.EMPTY);
        z.onChangedBlock();
        z.setItemSlot(EquipmentSlot.FEET, boots(SOUL, 1));
        z.detectEquipmentUpdates();
        assertFalse(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER));
        z.onChangedBlock();
        assertTrue(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER));
        z.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        z.detectEquipmentUpdates();
        assertTrue(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER));
        z.onChangedBlock();
        assertFalse(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER));
    }

    @Test
    void frostWalkerFreezesWaterUnderAMobWhenItMoves() {
        var level = new BlockPlacementTest.TestLevel();
        var z = zombie(level, "minecraft:water", boots(FROST, 1));
        z.setOnGround(false);
        z.onChangedBlock();
        assertEquals(0, ice(level), "공중에서는 얼리지 않는다");
        // 땅에 닿기만 해서는 얼리지 않는다(checkFallDamage 는 영혼 가속만 다시 본다)
        z.setOnGround(true);
        z.fallDistance = 0.5F;
        z.checkFallDamage(0.0, true, B.defaultState("minecraft:stone"), new Pos(0, -61, 0));
        assertEquals(0, ice(level));
        z.onChangedBlock();
        assertEquals(25, ice(level), "반지름 3 안(가운데 사이 거리 3 미만)");
    }

    /** 바닐라 1.20.1: 차가운 걸음은 그 피해에 면역이 되는 것이 아니라 마그마 블록·모닥불이 피해를 주지 않는다. */
    @Test
    void frostWalkerBootsStopMagmaAndCampfireOnly() {
        var level = new BlockPlacementTest.TestLevel();
        var z = zombie(level, "minecraft:stone", boots(FROST, 1));
        assertFalse(z.isInvulnerableTo(Entity.Damage.HOT_FLOOR));
        int magma = B.defaultState("minecraft:magma_block"), fire = B.defaultState("minecraft:campfire");
        Pos below = new Pos(0, -61, 0), at = new Pos(0, -60, 0);
        float full = z.health();
        B.behavior(magma).stepOn(level, below, magma, z);
        B.behavior(fire).entityInside(fire, level, at, z);
        assertEquals(full, z.health());
        z.setItemSlot(EquipmentSlot.FEET, boots(SOUL, 1));
        B.behavior(magma).stepOn(level, below, magma, z);
        assertTrue(z.health() < full);
        float burnt = z.health();
        z.invulnerableTime = 0;
        B.behavior(fire).entityInside(fire, level, at, z);
        assertTrue(z.health() < burnt);
    }

    private static int ice(BlockPlacementTest.TestLevel level) {
        int n = 0;
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) if (B.is(level.getBlockState(new Pos(x, -61, z)), "minecraft:frosted_ice")) n++;
        return n;
    }
}
