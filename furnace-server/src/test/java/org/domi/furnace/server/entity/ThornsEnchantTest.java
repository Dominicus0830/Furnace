// 가시(바닐라 1.20.1 ThornsEnchantment.doPostHurt) 시험. 난수는 맞은 쪽 것을 쓴다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.util.UUID;
import org.domi.furnace.server.block.LegacyRandomSource;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ThornsEnchantTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final PlayerVitals.Surroundings DRY = new PlayerVitals.Surroundings(true, false, false, false, null, false, -64);

    private static ItemStack item(String name) { return new ItemStack(ItemContext.id("minecraft:item", name), 1, null); }

    private static Player player(int id, double x, float yaw, PlayerVitalsTest.TestEnv env) {
        var ch = new ConcurrentEmbeddedChannel();
        var p = new Player(id, UUID.randomUUID(), "P" + id, ch);
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(x, -60, 0.5, yaw, 0, true);
        p.applyMove(x, -60, 0.5, yaw, 0, true);
        for (int i = 0; i < 100; i++) p.vitals().tick(DRY);
        return p;
    }

    /** 가시 흉갑을 입은 v 를 a 가 때린 뒤의 되돌림만 돌린다. v 의 난수는 seed 에서 시작한다. */
    private static Player[] reflect(ItemStack chestplate, long seed) {
        var env = new PlayerVitalsTest.TestEnv();
        var level = new ZombieCombatTest.ArenaLevel();
        var a = player(1, 0.5, -90, env);
        var v = player(2, 1.5, 90, env);
        v.inventory().set(6, chestplate);
        v.random().setSeed(seed);
        EnchantEffects.doPostHurt(level, v, a);
        return new Player[] {a, v};
    }

    private static ItemStack chestplate(int thorns) {
        return EnchantTools.update(item("minecraft:iron_chestplate"), m -> m.put("minecraft:thorns", thorns));
    }

    /** 바닐라 1.20.1 순서: getRandomItemWith 의 nextInt(입은 것 수), 확률 nextFloat < 0.15F × 단계, 피해 1 + nextInt(4). */
    private static int expectedDamage(long seed, int level) {
        var r = new LegacyRandomSource(seed);
        r.nextInt(1);
        return r.nextFloat() < 0.15F * level ? 1 + r.nextInt(4) : 0;
    }

    @Test
    void reflectsOneToFourAndCostsTwoDurability() {
        int hits = 0, misses = 0;
        var amounts = new java.util.TreeSet<Integer>();
        for (long seed = 1; seed <= 60; seed++) {
            int expected = expectedDamage(seed, 3);
            Player[] p = reflect(chestplate(3), seed);
            assertEquals(20.0F - expected, p[0].vitals().health(), 1e-4, "시드 " + seed);
            assertEquals(expected > 0 ? 2 : 0, ItemTools.damage(p[1].inventory().get(6)), "가시가 터지면 입은 것의 내구도 2");
            if (expected > 0) { hits++; amounts.add(expected); } else misses++;
        }
        assertTrue(hits > 0 && misses > 0);
        assertEquals(java.util.Set.of(1, 2, 3, 4), amounts);
    }

    @Test
    void levelOneUsesFifteenPercent() {
        for (long seed = 1; seed <= 60; seed++) {
            assertEquals(20.0F - expectedDamage(seed, 1), reflect(chestplate(1), seed)[0].vitals().health(), 1e-4, "시드 " + seed);
        }
    }

    @Test
    void levelAboveTenDealsLevelMinusTen() {
        assertEquals(20.0F - 3, reflect(chestplate(13), 5)[0].vitals().health(), 1e-4, "단계 13 은 늘 터지고 13 - 10");
    }

    @Test
    void breaksLowDurabilityArmor() {
        long seed = 1;
        while (expectedDamage(seed, 3) == 0) seed++;
        ItemStack worn = ItemTools.withDamage(chestplate(3), ItemTools.maxDamage(item("minecraft:iron_chestplate")) - 1);
        assertTrue(reflect(worn, seed)[1].inventory().get(6).isEmpty(), "남은 내구 1 에서 2 를 깎으면 부서진다");
    }
}
