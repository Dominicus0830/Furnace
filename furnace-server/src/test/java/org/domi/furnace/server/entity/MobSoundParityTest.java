package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.item.ItemContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 몹 소리의 크기·갈래·때리는 소리(바닐라 getSoundVolume·getSoundSource·playAttackSound 재정의, 1.21.1 바이트코드). */
class MobSoundParityTest {

    private static final class Level extends BlockPlacementTest.TestLevel {
        final List<String> sounds = new ArrayList<>();

        @Override
        public void playSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch) {
            sounds.add(sound + " " + source + " " + volume);
        }
    }

    @BeforeAll
    static void items() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static <T extends Entity> T put(Level level, T e, double x) {
        e.moveTo(x, -60, 0.5, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    @Test
    void volumesAndCategoriesFollowVanilla() {
        var level = new Level();
        LivingEntity[] mobs = {new Cow(level, level.nextEntityId()), new Wolf(level, level.nextEntityId()), new Squid(level, level.nextEntityId()),
                new Ghast(level, level.nextEntityId()), new Phantom(level, level.nextEntityId())};
        for (LivingEntity m : mobs) put(level, m, 0.5).makeSound(m.getClass().getSimpleName());
        assertEquals(List.of("Cow neutral 0.4", "Wolf neutral 0.4", "Squid neutral 0.4", "Ghast hostile 5.0", "Phantom hostile 1.0"), level.sounds);
    }

    /** 판다·아홀로틀·살인 토끼만 때릴 때 소리가 난다. 보통 토끼는 안 난다. 브리즈의 주변 소리는 클라이언트가 스스로 낸다. */
    @Test
    void attackSoundsFollowVanilla() {
        var level = new Level();
        var victim = put(level, new Zombie(level, level.nextEntityId()), 1.5);
        victim.setSilent(true);
        var rabbit = put(level, new Rabbit(level, level.nextEntityId()), 0.5);
        for (Mob m : new Mob[] {put(level, new Panda(level, level.nextEntityId()), 0.5), put(level, new Axolotl(level, level.nextEntityId()), 0.5), rabbit}) hit(m, victim);
        rabbit.setVariant(Rabbit.TYPE_EVIL);
        hit(rabbit, victim);
        assertEquals(List.of("entity.panda.bite neutral 1.0", "entity.axolotl.attack neutral 1.0", "entity.rabbit.attack hostile 1.0"), level.sounds);
        level.sounds.clear();
        put(level, new Breeze(level, level.nextEntityId()), 0.5).playAmbientSound();
        assertEquals(List.of(), level.sounds);
    }

    private static void hit(Mob m, Zombie victim) {
        victim.setHealth(20.0F);
        victim.invulnerableTime = 0;
        m.doHurtTarget(victim);
    }
}
