// 몹이 든 값 묶음의 서버 쪽 동작: 오징어 먹물 입자, 효과만 내는 번개(World#strikeLightningEffect), 폭죽을 쏜 엔티티(Paper SpawningEntity).
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ParticleSoundEventsTest.RecLevel;
import org.domi.furnace.server.entity.ai.behavior.CelebrateVillagersSurvivedRaid;
import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.world.gameevent.GameEvent;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MobValuesTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static void inks(Squid squid, String particle) {
        var level = (RecLevel) squid.level;
        squid.moveTo(0.5, -58, 0.5, 0, 0);
        level.addFreshEntity(squid);
        var zombie = new Zombie(level, level.nextEntityId());
        zombie.moveTo(2.5, -58, 0.5, 0, 0);
        level.addFreshEntity(zombie);
        level.particles.clear();
        assertTrue(squid.hurtBySource(DamageSource.by(DamageType.MOB_ATTACK, zombie), 1.0F));
        var ink = level.particles.stream().filter(p -> p.options().equals(ParticleOptions.simple(particle))).toList();
        assertEquals(30, ink.size(), "먹물 입자 30개");
        for (var p : ink) {
            assertEquals(0, p.count(), "개수 0 = 방향을 준 입자 하나");
            assertEquals(0.1F, p.speed());
            // 몸통이 서 있는 오징어: 몸 아래에서 아래로, 배율 0.3~2.3
            assertEquals(0.5, p.x(), 1.0E-6);
            assertEquals(squid.y() - 0.5, p.y(), 1.0E-6);
            assertTrue(p.dy() <= -0.3 + 1.0E-6 && p.dy() > -2.3, "아래로: " + p.dy());
            assertTrue(Math.abs(p.dx() / p.dy()) <= 0.3 + 1.0E-6 && Math.abs(p.dz() / p.dy()) <= 0.3 + 1.0E-6);
        }
        assertTrue(ink.stream().map(p -> p.dx()).distinct().count() > 1, "입자마다 방향이 다르다");
    }

    @Test
    void hurtSquidSquirtsInk() {
        var level = new RecLevel(3);
        inks(new Squid(level, level.nextEntityId()), "squid_ink");
        var other = new RecLevel(4);
        inks(new GlowSquid(other, other.nextEntityId()), "glow_squid_ink");
    }

    /** 피뢰침 위에 떨어진 번개를 다섯 틱 돌리고, 피뢰침이 켜졌는지 돌려준다. */
    private static boolean strikeRod(RecLevel level, boolean effect, boolean visualOnly, Mob victim) {
        var rod = new Pos(0, -59, 0);
        level.setBlock(rod, B.defaultState("lightning_rod"), 3);
        victim.moveTo(1.5, -59, 0.5, 0, 0);
        level.addFreshEntity(victim);
        var bolt = new LightningBolt(level, level.nextEntityId());
        bolt.moveTo(0.5, -58, 0.5, 0, 0);
        bolt.setEffect(effect);
        bolt.setVisualOnly(visualOnly);
        level.addFreshEntity(bolt);
        for (int i = 0; i < 2; i++) bolt.tick();
        return B.prop("powered").is(level.getBlockState(rod));
    }

    @Test
    void effectLightningTouchesNothing() {
        var level = new RecLevel(5);
        var cow = new Cow(level, level.nextEntityId());
        assertFalse(strikeRod(level, true, false, cow), "효과 번개는 피뢰침을 켜지 않는다");
        assertEquals(cow.maxHealth(), cow.health());
        assertFalse(level.events.contains(GameEvent.LIGHTNING_STRIKE));
    }

    @Test
    void visualOnlyLightningStillPowersTheRod() {
        var level = new RecLevel(5);
        var cow = new Cow(level, level.nextEntityId());
        assertTrue(strikeRod(level, false, true, cow), "바닐라 visualOnly 는 피뢰침을 켠다");
        assertEquals(cow.maxHealth(), cow.health(), "피해는 없다");
        assertTrue(level.events.contains(GameEvent.LIGHTNING_STRIKE));
    }

    @Test
    void rocketRemembersWhoSpawnedIt() {
        var level = new RecLevel(6);
        var v = new Villager(level, level.nextEntityId());
        v.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(v);
        var stack = CelebrateVillagersSurvivedRaid.getFirework(DyeColor.RED, 0);
        var rocket = new FireworkRocketEntity(level, level.nextEntityId(), 0.5, -50, 0.5, stack);
        assertNull(rocket.spawningEntity(), "발사기처럼 쏜 이가 없으면 없음");
        assertFalse(rocket.saveWithoutId(new NbtCompound()).tags().containsKey("SpawningEntity"));
        UUID who = UUID.fromString("0f1e2d3c-ffff-4a5b-8c9d-ffffffff0001");
        rocket.spawnedBy(who);
        var back = new FireworkRocketEntity(level, level.nextEntityId(), 0.5, -50, 0.5, stack);
        back.load(rocket.saveWithoutId(new NbtCompound()));
        assertEquals(who, back.spawningEntity());
    }
}
