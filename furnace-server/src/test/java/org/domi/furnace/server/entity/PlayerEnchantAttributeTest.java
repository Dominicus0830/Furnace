// 플레이어의 위치에 따라 켜지는 인챈트(영혼 가속·차가운 걸음)와 호흡의 공기 소모.
// 기대값은 바닐라 1.20.1 LivingEntity.decreaseAirSupply·tryAddSoulSpeed·FrostWalkerEnchantment.onEntityMoved 를 손으로 계산한 것이다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.LegacyRandomSource;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerEnchantAttributeTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static ItemStack enchanted(String item, String enchant, int level) {
        ItemStack s = new ItemStack(ItemContext.id("minecraft:item", item), 1);
        return EnchantTools.update(s, m -> m.put(enchant, level));
    }

    private static Player player() {
        var p = new Player(5, UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        return p;
    }

    /** 레벨 난수를 고정한 시험용 레벨. */
    private static BlockPlacementTest.TestLevel seededLevel(long seed) {
        var rnd = new LegacyRandomSource(seed);
        return new BlockPlacementTest.TestLevel() {
            @Override public org.domi.furnace.server.block.RandomSource random() { return rnd; }
        };
    }

    private static final PlayerLocationEffects.Ground SOUL_SAND = new PlayerLocationEffects.Ground(() -> true, () -> false);
    private static final PlayerLocationEffects.Ground STONE = new PlayerLocationEffects.Ground(() -> false, () -> false);
    private static final PlayerLocationEffects.Ground AIR = new PlayerLocationEffects.Ground(() -> false, () -> true);

    private static boolean soulSpeedOn(Player p) {
        p.syncAttributes();
        return p.attributes().get(Attribute.MOVEMENT_SPEED).hasModifier(LocationEffects.SOUL_SPEED_ID);
    }

    private static double attr(Player p, Attribute a) {
        p.syncAttributes();
        return p.attributes().value(a);
    }

    @Test
    void respirationSkipsAirLossWhenTheDrawIsPositive() {
        var surround = new PlayerVitals.Surroundings(true, true, true, false, null, false, -64);
        var p = player();
        p.inventory().set(5, enchanted("minecraft:iron_helmet", "minecraft:respiration", 3));
        p.random().setSeed(12345L);
        var ref = new LegacyRandomSource(12345L);
        int expected = 300;
        for (int i = 0; i < 100; i++) {
            if (!(ref.nextInt(3 + 1) > 0)) expected--;   // 0 이 나올 때만 깎는다
            p.vitals().tick(surround);
        }
        assertEquals(expected, p.vitals().air());
        assertTrue(expected > 300 - 100 && expected < 300 - 10, "4틱에 약 1 — 100틱에 대략 25");
    }

    @Test
    void noBonusLosesOneAirPerTickWithoutConsumingRandom() {
        var surround = new PlayerVitals.Surroundings(true, true, true, false, null, false, -64);
        var p = player();
        p.random().setSeed(777L);
        long before = p.random().rawState();
        for (int i = 0; i < 10; i++) p.vitals().tick(surround);
        assertEquals(290, p.vitals().air());
        assertEquals(before, p.random().rawState(), "호흡이 없으면 난수를 쓰지 않는다(단락 평가)");
    }

    @Test
    void soulSpeedAddsAModifierOnSoulBlockAndKeepsItWhileAirborne() {
        var level = new BlockPlacementTest.TestLevel();
        var p = player();
        p.inventory().set(8, enchanted("minecraft:diamond_boots", "minecraft:soul_speed", 2));
        PlayerLocationEffects.tick(p, level, SOUL_SAND);
        assertTrue(soulSpeedOn(p));
        assertEquals(0.1F + (double) (0.03F * (1.0F + 2 * 0.35F)), attr(p, Attribute.MOVEMENT_SPEED), 1e-9);
        assertEquals(attr(p, Attribute.MOVEMENT_SPEED), PlayerAttributes.value(p, Attribute.MOVEMENT_SPEED), 1e-9);

        // 점프로 다른 칸의 공중: 0.2 아래 칸이 공기면 떼지 않는다
        p.applyMove(1.5, -58, 0.5, 0, 0, false);
        PlayerLocationEffects.tick(p, level, AIR);
        assertTrue(soulSpeedOn(p));

        // 영혼 블록이 아닌 칸으로 가면 꺼진다
        p.applyMove(2.5, -60, 0.5, 0, 0, true);
        PlayerLocationEffects.tick(p, level, STONE);
        assertFalse(soulSpeedOn(p));
        assertEquals(0.1F, attr(p, Attribute.MOVEMENT_SPEED), 1e-9);
    }

    @Test
    void soulSpeedNeedsTheEnchantAndNoCreativeFlight() {
        var level = new BlockPlacementTest.TestLevel();
        var p = player();
        PlayerLocationEffects.tick(p, level, SOUL_SAND);
        assertFalse(soulSpeedOn(p), "인챈트 없음");
        p.inventory().set(8, enchanted("minecraft:diamond_boots", "minecraft:soul_speed", 1));
        PlayerLocationEffects.tick(p, level, SOUL_SAND);
        assertFalse(soulSpeedOn(p), "신발만 바꿔서는 칸이 바뀔 때까지 켜지지 않는다");
        p.applyMove(1.5, -60, 0.5, 0, 0, true);
        PlayerLocationEffects.tick(p, level, SOUL_SAND);
        assertTrue(soulSpeedOn(p));
    }

    @Test
    void soulSpeedDamagesBootsAboutFourPercentOfBlockChanges() {
        var level = new BlockPlacementTest.TestLevel();
        var p = player();
        p.inventory().set(8, enchanted("minecraft:netherite_boots", "minecraft:soul_speed", 1));
        p.random().setSeed(4242L);
        int moves = 1500;
        for (int i = 0; i < moves; i++) {
            p.applyMove(0.5 + (i % 2 == 0 ? 1 : 0), -60, 0.5, 0, 0, true);   // 칸을 오가며 매번 위치 변화
            PlayerLocationEffects.tick(p, level, SOUL_SAND);
        }
        var ref = new LegacyRandomSource(4242L);
        int expected = 0;
        for (int i = 0; i < moves; i++) if (ref.nextFloat() < 0.04F) expected++;   // 엔티티 난수, 칸이 바뀔 때마다 한 번
        assertTrue(expected > 0);
        assertEquals(expected, ItemTools.damage(p.inventory().get(8)));
        for (int i = 0; i < 300; i++) {
            p.applyMove(0.5 + (i % 2 == 0 ? 1 : 0), -60, 0.5, 0, 0, true);
            PlayerLocationEffects.tick(p, level, STONE);
        }
        assertEquals(expected, ItemTools.damage(p.inventory().get(8)), "영혼 블록이 아니면 난수도 쓰지 않는다");
    }

    @Test
    void frostWalkerFreezesFiveByFiveDiskOfWaterSourcesUnderFeetOnly() {
        var level = new BlockPlacementTest.TestLevel();
        int water = B.defaultState("minecraft:water"), air = B.defaultState("minecraft:air");
        // 발 아래 y=-61 에 물 원천 9×9, 위(y=-60)는 공기. 플레이어는 (0.5, -60, 0.5) = 칸 (0,-60,0).
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.setBlock(new Pos(x, -61, z), water, 2, 0);
            level.setBlock(new Pos(x, -60, z), air, 2, 0);
        }
        var p = player();
        p.inventory().set(8, enchanted("minecraft:diamond_boots", "minecraft:frost_walker", 1));
        PlayerLocationEffects.tick(p, level, STONE);
        int frosted = 0;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            boolean ice = B.is(level.getBlockState(new Pos(x, -61, z)), "minecraft:frosted_ice");
            // 반경 3(레벨 1): (x+0.5-0.5)² + (z+0.5-0.5)² < 9 → |x|,|z| ≤ 2 인 25칸(3² + 0 = 9 는 포함 안 됨)
            assertEquals(Math.abs(x) <= 2 && Math.abs(z) <= 2, ice, "(" + x + "," + z + ")");
            if (ice) frosted++;
        }
        assertEquals(25, frosted);
        assertEquals(0, B.prop("age").intValue(level.getBlockState(new Pos(0, -61, 0))), "age 0");
    }

    @Test
    void frostWalkerNeedsGroundAndWaterSourceWithAirAbove() {
        var level = new BlockPlacementTest.TestLevel();
        int water = B.defaultState("minecraft:water");
        level.setBlock(new Pos(0, -61, 0), water, 2, 0);
        level.setBlock(new Pos(0, -60, 0), B.defaultState("minecraft:air"), 2, 0);
        var p = player();
        p.inventory().set(8, enchanted("minecraft:diamond_boots", "minecraft:frost_walker", 2));
        p.applyMove(0.5, -60, 0.5, 0, 0, false);   // 공중: 지면 조건 실패
        PlayerLocationEffects.tick(p, level, STONE);
        assertTrue(B.is(level.getBlockState(new Pos(0, -61, 0)), "minecraft:water"));
    }

    @Test
    void frostedIceMeltsStepwiseToWaterUnderSeededRandom() {
        var level = seededLevel(99L);
        Pos pos = new Pos(0, -61, 0);
        level.setBlock(pos, B.defaultState("minecraft:frosted_ice"), 2, 0);
        int maxAge = 0, ticks = 0;
        while (B.is(level.getBlockState(pos), "minecraft:frosted_ice") && ticks < 2000) {
            int st = level.getBlockState(pos);
            maxAge = Math.max(maxAge, B.prop("age").intValue(st));
            B.behavior(st).tick(st, level, pos, level.random());
            ticks++;
        }
        assertEquals(3, maxAge, "age 0→3 을 거쳐");
        assertTrue(B.is(level.getBlockState(pos), "minecraft:water"), "age 3 에서 한 번 더 녹으면 물");
        assertTrue(ticks < 2000);
    }
}
