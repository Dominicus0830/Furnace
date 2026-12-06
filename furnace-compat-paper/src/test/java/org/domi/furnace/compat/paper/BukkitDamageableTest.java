package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 Damageable·LivingEntity 피해·흡수·최대 체력·휘두르기·흔들림·공격. 몸통은 Paper CraftLivingEntity 와 같다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitDamageableTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Hurt");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()) + 3, -50, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    LivingEntity skeleton(double dx) {
        return owner(() -> (LivingEntity) world.spawnEntity(new Location(world, origin.x() + 0.5 + dx, origin.y(), origin.z() + 0.5), EntityType.SKELETON));
    }

    void remove(LivingEntity e) { owner(() -> { e.remove(); return null; }); }

    @Test
    void damageAndMaxHealth() {
        LivingEntity s = skeleton(0);
        try {
            owner(() -> {
                s.damage(5);
                assertEquals(15.0, s.getHealth(), 1e-6, "generic 5");
                s.setMaxHealth(30);
                assertEquals(30.0, s.getMaxHealth(), 1e-6);
                assertEquals(15.0, s.getHealth(), 1e-6);
                s.setMaxHealth(10);
                assertEquals(10.0, s.getHealth(), 1e-6, "체력이 새 최대보다 크면 깎는다");
                s.resetMaxHealth();
                assertEquals(20.0, s.getMaxHealth(), 1e-6);
                var e = assertThrows(IllegalArgumentException.class, () -> s.setMaxHealth(0));
                assertEquals("Max health amount (0.0) must be greater than 0", e.getMessage());
                return null;
            });
        } finally {
            remove(s);
        }
    }

    @Test
    void absorptionIsCappedByTheAttributeAndTakesDamageFirst() {
        LivingEntity s = skeleton(0);
        try {
            owner(() -> {
                s.setAbsorptionAmount(4);
                assertEquals(0.0, s.getAbsorptionAmount(), 1e-6, "최대 흡수 0 이면 잘린다(바닐라 setAbsorptionAmount)");
                s.getAttribute(Attribute.GENERIC_MAX_ABSORPTION).setBaseValue(10);
                s.setAbsorptionAmount(4);
                assertEquals(4.0, s.getAbsorptionAmount(), 1e-6);
                s.damage(3);
                assertEquals(1.0, s.getAbsorptionAmount(), 1e-6, "흡수가 먼저 깎인다");
                assertEquals(20.0, s.getHealth(), 1e-6);
                var e = assertThrows(IllegalArgumentException.class, () -> s.setAbsorptionAmount(-1));
                assertEquals("amount < 0 or non-finite", e.getMessage());
                return null;
            });
        } finally {
            remove(s);
        }
    }

    @Test
    void mobAbsorptionEffectStays() {
        LivingEntity s = skeleton(0);
        try {
            owner(() -> {
                // 낮이면 해골이 햇빛에 타서 흡수가 깎인다(CI 에서 간헐 실패) — 불 저항으로 막는다
                s.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 200, 0));
                s.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 200, 0));
                assertEquals(4.0, s.getAbsorptionAmount(), 1e-6, "흡수 I = 4");
                return null;
            });
            for (int i = 0; i < 5; i++) server.tick();
            owner(() -> {
                assertTrue(s.hasPotionEffect(PotionEffectType.ABSORPTION), "흡수가 남아 있으면 효과도 남는다(바닐라)");
                assertEquals(4.0, s.getAbsorptionAmount(), 1e-6);
                return null;
            });
        } finally {
            remove(s);
        }
    }

    @Test
    void mobAttacksAndSwings() {
        LivingEntity a = skeleton(0);
        LivingEntity b = skeleton(1);
        try {
            owner(() -> {
                a.attack(b);
                assertTrue(b.getHealth() < 20.0, "doHurtTarget 은 공격력으로 때린다: " + b.getHealth());
                a.swingMainHand();
                a.swingHand(EquipmentSlot.OFF_HAND);
                a.playHurtAnimation(30);
                var e = assertThrows(IllegalArgumentException.class, () -> a.swingHand(EquipmentSlot.HEAD));
                assertEquals("Expected a valid hand, got \"HEAD\" instead!", e.getMessage());
                assertThrows(IllegalArgumentException.class, () -> a.attack(null));
                b.damage(2, a);
                return null;
            });
        } finally {
            remove(a);
            remove(b);
        }
    }

    @Test
    void playerDamageAndAbsorption() {
        Player p = Compat.player(tp.player());
        // 접속 직후 60 틱은 플레이어가 피해를 안 받는다(바닐라 spawnInvulnerableTime) — 플레이어 틱이 61 번 돌 때까지
        long until = System.nanoTime() + 30_000_000_000L;
        while (p.getTicksLived() <= 61 && System.nanoTime() < until) {
            server.tick();
            java.util.concurrent.locks.LockSupport.parkNanos(2_000_000L);
        }
        p.setAbsorptionAmount(4);
        assertEquals(0.0, p.getAbsorptionAmount(), 1e-6);
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 20000, 1));
        until = System.nanoTime() + 15_000_000_000L;
        while (p.getAbsorptionAmount() == 0 && System.nanoTime() < until) {
            server.tick();
            java.util.concurrent.locks.LockSupport.parkNanos(10_000_000L);
        }
        assertEquals(8.0, p.getAbsorptionAmount(), 1e-6, "흡수 II = 8");
        double before = p.getHealth();
        p.damage(10);
        until = System.nanoTime() + 15_000_000_000L;
        while (p.getHealth() == before && System.nanoTime() < until) {
            server.tick();
            java.util.concurrent.locks.LockSupport.parkNanos(10_000_000L);
        }
        assertEquals(0.0, p.getAbsorptionAmount(), 1e-6);
        assertEquals(before - 2.0, p.getHealth(), 1e-6, "흡수 8 을 넘은 2 만 체력에서");
        p.removePotionEffect(PotionEffectType.ABSORPTION);
    }
}
