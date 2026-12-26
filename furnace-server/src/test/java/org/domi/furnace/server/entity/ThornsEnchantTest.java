// 가시 시험. 기대값은 바닐라 1.21.1 디컴파일을 손으로 계산한 것이다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.util.List;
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

    private static PlayerMelee.World world(ZombieCombatTest.ArenaLevel level, Player... ps) {
        return new PlayerMelee.World() {
            public org.domi.furnace.server.block.ChunkLevel level() { return level; }
            public Iterable<Player> players() { return List.of(ps); }
        };
    }

    private static void ready(Player a, ItemStack weapon) {
        a.inventory().set(a.inventory().heldWindowSlot(), weapon);
        a.tickAttackStrength();
        a.attackStrengthTicker = 200;
    }

    // ------------------------------------------------------------------ 가시

    private static long seedWithFirstFloor(boolean below, float bound) {
        for (long s = 1; ; s++) {
            if ((new LegacyRandomSource(s).nextFloat() < bound) == below) return s;
        }
    }

    @Test
    void thornsReflectsRandomBetweenOneAndFiveAndCostsTwoDurability() {
        var env = new PlayerVitalsTest.TestEnv();
        var level = new ZombieCombatTest.ArenaLevel();
        var a = player(1, 0.5, -90, env);
        var v = player(2, 1.5, 90, env);
        v.inventory().set(6, EnchantTools.update(item("minecraft:iron_chestplate"), m -> m.put("minecraft:thorns", 3)));
        long levelSeed = seedWithFirstFloor(true, 0.45F), attackerSeed = 12345L;
        ((LegacyRandomSource) level.random()).setSeed(levelSeed);
        ((LegacyRandomSource) a.random()).setSeed(attackerSeed);
        ready(a, item("minecraft:diamond_sword"));
        PlayerMelee.attack(world(level, a, v), a, v);
        var refLevel = new LegacyRandomSource(levelSeed);
        refLevel.nextFloat();
        float amount = new LegacyRandomSource(attackerSeed).nextFloat() * 4.0F + 1.0F;
        assertEquals(20.0F - amount, a.vitals().health(), 1e-4, "때린 쪽이 randomBetween(1, 5) 피해");
        assertEquals(1 + 2, ItemTools.damage(v.inventory().get(6)), "맞아서 방어구 내구 1(hurtArmor) + 가시 2");
        assertEquals(refLevel.nextFloat(), level.random().nextFloat(), "레벨 난수는 확률 굴림에 한 번만 쓴다");
    }

    @Test
    void thornsMissLeavesRandomAndDurabilityUntouched() {
        var env = new PlayerVitalsTest.TestEnv();
        var level = new ZombieCombatTest.ArenaLevel();
        var a = player(1, 0.5, -90, env);
        var v = player(2, 1.5, 90, env);
        v.inventory().set(6, EnchantTools.update(item("minecraft:iron_chestplate"), m -> m.put("minecraft:thorns", 3)));
        long levelSeed = seedWithFirstFloor(false, 0.45F);
        ((LegacyRandomSource) level.random()).setSeed(levelSeed);
        ((LegacyRandomSource) a.random()).setSeed(777L);
        ready(a, item("minecraft:diamond_sword"));
        PlayerMelee.attack(world(level, a, v), a, v);
        assertEquals(20.0F, a.vitals().health());
        assertEquals(1, ItemTools.damage(v.inventory().get(6)), "hurtArmor 1 만");
        assertEquals(new LegacyRandomSource(777L).nextFloat(), a.random().nextFloat(), "때린 쪽 난수는 건드리지 않는다");
    }

    @Test
    void thornsChanceUsesPerLevelFloatSum() {
        // 레벨 1: 0.15F. 첫 난수가 0.15F 보다 작으면 반사
        var env = new PlayerVitalsTest.TestEnv();
        var level = new ZombieCombatTest.ArenaLevel();
        var a = player(1, 0.5, -90, env);
        var v = player(2, 1.5, 90, env);
        v.inventory().set(6, EnchantTools.update(item("minecraft:iron_chestplate"), m -> m.put("minecraft:thorns", 1)));
        long s = seedWithFirstFloor(true, 0.15F);
        ((LegacyRandomSource) level.random()).setSeed(s);
        ready(a, item("minecraft:diamond_sword"));
        PlayerMelee.attack(world(level, a, v), a, v);
        assertTrue(a.vitals().health() < 20.0F);
        assertEquals(3, ItemTools.damage(v.inventory().get(6)));
    }

    @Test
    void thornsBreaksLowDurabilityArmor() {
        var env = new PlayerVitalsTest.TestEnv();
        var level = new ZombieCombatTest.ArenaLevel();
        var a = player(1, 0.5, -90, env);
        var v = player(2, 1.5, 90, env);
        var worn = ItemTools.withDamage(EnchantTools.update(item("minecraft:iron_chestplate"), m -> m.put("minecraft:thorns", 3)), ItemTools.maxDamage(item("minecraft:iron_chestplate")) - 1);
        v.inventory().set(6, worn);
        ((LegacyRandomSource) level.random()).setSeed(seedWithFirstFloor(true, 0.45F));
        ready(a, item("minecraft:diamond_sword"));
        PlayerMelee.attack(world(level, a, v), a, v);
        assertTrue(v.inventory().get(6).isEmpty(), "남은 내구 1 에서 2 를 깎으면 부서진다");
    }
}
