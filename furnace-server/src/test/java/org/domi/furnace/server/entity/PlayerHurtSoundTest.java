// 바닐라/Paper 1.21.1: 플레이어가 맞거나 죽을 때 곁의 다른 플레이어에게 들리는 소리(LivingEntity.hurt → Player.playSound, 본인 제외).
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerHurtSoundTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final PlayerVitals.Surroundings DRY = new PlayerVitals.Surroundings(true, false, false, false, null, false, -64);

    private record Heard(Object except, String sound, String source, float volume, float pitch) {}

    private static final class Lvl extends BlockPlacementTest.TestLevel {
        final List<Heard> heard = new ArrayList<>();
        @Override public void playSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch) {
            heard.add(new Heard(except == null ? null : except.handle(), sound, source, volume, pitch));
        }
    }

    private static Player player(Lvl level) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        for (int i = 0; i < 100; i++) p.vitals().tick(DRY);
        p.currentLevel = level;
        level.heard.clear();
        return p;
    }

    private static void assertOne(Lvl level, Player self, String sound) {
        assertEquals(1, level.heard.size(), level.heard.toString());
        Heard h = level.heard.getFirst();
        assertSame(self, h.except(), "본인은 뺀다");
        assertEquals(sound, h.sound());
        assertEquals("players", h.source());
        assertEquals(1.0F, h.volume());
        assertTrue(h.pitch() >= 0.8F && h.pitch() <= 1.2F);
        level.heard.clear();
    }

    @Test
    void hurtSoundDependsOnDamageTypeAndSkipsInvulnerableWindow() {
        var level = new Lvl();
        var p = player(level);
        assertTrue(p.vitals().hurt(DamageType.GENERIC, 1.0F));
        assertOne(level, p, "minecraft:entity.player.hurt");
        p.vitals().hurt(DamageType.GENERIC, 3.0F);   // 무적 창 안의 더 센 피해: 체력만 깎이고 소리 없음
        assertTrue(level.heard.isEmpty(), level.heard.toString());
        for (var e : List.of("on_fire:hurt_on_fire", "drown:hurt_drown", "freeze:hurt_freeze", "sweet_berry_bush:hurt_sweet_berry_bush")) {
            var split = e.split(":");
            var q = player(level);
            q.vitals().hurt(DamageType.byKey(split[0]), 1.0F);
            assertOne(level, q, "minecraft:entity.player." + split[1]);
        }
        var t = player(level);
        t.vitals().hurt(DamageType.byKey("thorns"), 1.0F);
        assertOne(level, t, "minecraft:enchant.thorns.hit");
    }

    @Test
    void deathPlaysDeathSoundOnlyAndIsSilentInsideInvulnerableWindow() {
        var level = new Lvl();
        var p = player(level);
        p.vitals().hurt(DamageType.GENERIC, 1000.0F);
        assertOne(level, p, "minecraft:entity.player.death");
        var q = player(level);
        q.vitals().hurt(DamageType.GENERIC, 1.0F);
        level.heard.clear();
        q.vitals().hurt(DamageType.GENERIC, 1000.0F);
        assertTrue(q.vitals().isDeadOrDying());
        assertTrue(level.heard.isEmpty(), level.heard.toString());
    }
}
