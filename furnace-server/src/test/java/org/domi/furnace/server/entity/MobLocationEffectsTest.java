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
    private static final String MODIFIER = "minecraft:enchantment.soul_speed/feet";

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
        assertEquals(base + 0.0405F + 0.0105F, z.attributeValue(Attribute.MOVEMENT_SPEED), 1e-6);
        assertEquals(1.0, z.attributeValue(Attribute.MOVEMENT_EFFICIENCY));
        assertEquals(1, z.activeLocationEffects(SOUL) & 1);

        // 켜진 채 공중이면 속도와 이동 효율이 함께 남는다(1.21.3 부터 한 효과). 다른 땅을 밟으면 모두 꺼진다.
        z.moveTo(0.5, -57, 0.5, 0, 0);
        z.setOnGround(false);
        z.onChangedBlock();
        assertTrue(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER));
        assertEquals(1.0, z.attributeValue(Attribute.MOVEMENT_EFFICIENCY));
        z.setOnGround(true);
        z.onChangedBlock();
        assertEquals(base, z.attributeValue(Attribute.MOVEMENT_SPEED), 1e-9);
        assertEquals(0.0, z.attributeValue(Attribute.MOVEMENT_EFFICIENCY));
        assertEquals(0, z.activeLocationEffects(SOUL) & 1);
    }

    @Test
    void takingTheBootsOffTurnsSoulSpeedOff() {
        var level = new BlockPlacementTest.TestLevel();
        var z = zombie(level, "minecraft:soul_sand", ItemStack.EMPTY);
        z.detectEquipmentUpdates();
        z.setItemSlot(EquipmentSlot.FEET, boots(SOUL, 1));
        z.detectEquipmentUpdates();
        assertTrue(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER), "신으면 칸이 그대로여도 바로 켜진다");
        z.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        z.detectEquipmentUpdates();
        assertFalse(z.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(MODIFIER));
        assertEquals(0, z.activeLocationEffects(SOUL));
    }

    @Test
    void frostWalkerFreezesWaterUnderAMobWhenItMovesOrLands() {
        var level = new BlockPlacementTest.TestLevel();
        var z = zombie(level, "minecraft:water", boots(FROST, 1));
        z.setOnGround(false);
        z.onChangedBlock();
        assertEquals(0, ice(level), "공중에서는 얼리지 않는다");
        // 떨어진 뒤 땅에 닿으면 칸이 그대로여도 얼린다(checkFallDamage)
        z.setOnGround(true);
        z.fallDistance = 0.5F;
        z.checkFallDamage(0.0, true, B.defaultState("minecraft:stone"), new Pos(0, -61, 0));
        assertEquals(25, ice(level));
        assertEquals(1, z.activeLocationEffects(FROST));
    }

    @Test
    void frostWalkerBootsStopDamageFromStepping() throws Exception {
        var level = new BlockPlacementTest.TestLevel();
        var z = zombie(level, "minecraft:stone", boots(FROST, 1));
        assertTrue(z.isInvulnerableTo(Entity.Damage.HOT_FLOOR));
        assertTrue(z.isInvulnerableTo(new Entity.Damage("campfire", true, false, false)));
        assertFalse(z.isInvulnerableTo(new Entity.Damage("in_fire", true, false, false)));
        z.setItemSlot(EquipmentSlot.FEET, boots(SOUL, 1));
        assertFalse(z.isInvulnerableTo(Entity.Damage.HOT_FLOOR));
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, org.domi.furnace.server.world.GameMode.SURVIVAL, false);
        var spawn = PlayerVitals.class.getDeclaredField("spawnInvulnerableTime");   // 스폰 무적 해제(바닐라는 60틱 뒤)
        spawn.setAccessible(true);
        spawn.setInt(p.vitals(), 0);
        p.inventory().set(8, boots(FROST, 1));
        assertFalse(p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.byKey("minecraft:campfire"), 1.0F));
        p.inventory().set(8, ItemStack.EMPTY);
        assertTrue(p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.byKey("minecraft:campfire"), 1.0F));
    }

    private static int ice(BlockPlacementTest.TestLevel level) {
        int n = 0;
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) if (B.is(level.getBlockState(new Pos(x, -61, z)), "minecraft:frosted_ice")) n++;
        return n;
    }
}
