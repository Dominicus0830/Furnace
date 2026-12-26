package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.behavior.CelebrateVillagersSurvivedRaid;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 이식 장부를 1.20.1 바닐라와 견주며 찾은 차이: 폭죽·머무는 물약·낚시찌·셜커 탄환·비·잠자리. */
class EntityReview1201Test {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final class Level extends BlockPlacementTest.TestLevel {
        Player player;
        boolean raining;
        final List<String> particles = new ArrayList<>();

        @Override
        protected LevelServices services() {
            return new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public void forEachPlayer(Consumer<Player> c) { if (player != null) c.accept(player); }
                @Override public boolean isRaining() { return raining; }
                @Override public String biomeAt(int x, int y, int z) { return "minecraft:plains"; }
            };
        }

        @Override
        public int sendParticles(ParticleOptions p, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
            particles.add(((ParticleOptions.Simple) p).type() + " " + count);
            return super.sendParticles(p, x, y, z, count, dx, dy, dz, speed);
        }
    }

    private static Player player(Level level, double x, GameMode mode) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, mode, false);
        p.applyMove(x, -60, 0.5, 90, 0, true);
        for (int i = 0; i < 100; i++) p.vitals().tick(new PlayerVitals.Surroundings(true, false, false, false, null, false, -64));
        level.player = p;
        return p;
    }

    /** dealExplosionDamage: 5 칸 안 플레이어도 맞는다 — (5 + 폭발 수 × 2) × √((5 − 거리) / 5). */
    @Test
    void fireworkBlastHurtsNearbyPlayers() {
        var level = new Level();
        var p = player(level, 3.5, GameMode.SURVIVAL);
        var rocket = new FireworkRocketEntity(level, level.nextEntityId(), 0.5, -60, 0.5, CelebrateVillagersSurvivedRaid.getFirework(DyeColor.RED, 0));
        rocket.setLifetime(0);
        rocket.setShotAtAngle(true);
        rocket.setDeltaMovement(0, 0, 0);
        level.addFreshEntity(rocket);
        rocket.tick();
        assertTrue(rocket.isRemoved());
        p.drainOwnerTasks();
        assertEquals(20.0F - 7.0F * (float) Math.sqrt((5.0 - 3.0F) / 5.0), p.vitals().health(), 1.0E-5F);
    }

    /** 폭죽은 맞지 않아도 틱마다 hasImpulse 를 켜 매 틱 자리를 보낸다. */
    @Test
    void fireworkSyncsEveryTick() {
        var level = new Level();
        var rocket = new FireworkRocketEntity(level, level.nextEntityId(), 0.5, -50, 0.5, CelebrateVillagersSurvivedRaid.getFirework(DyeColor.RED, 3));
        level.addFreshEntity(rocket);
        rocket.hasImpulse = false;
        rocket.tick();
        assertTrue(rocket.hasImpulse);
    }

    @Test
    void playersLingeringPotionCloudHasAnOwner() {
        var level = new Level();
        var p = player(level, 3.5, GameMode.SURVIVAL);
        var tag = new NbtCompound();
        tag.putString("id", "minecraft:lingering_potion");
        tag.putByte("Count", (byte) 1);
        var extra = new NbtCompound();
        extra.putString("Potion", "minecraft:poison");
        tag.putCompound("tag", extra);
        var potion = new ThrownPotion(level, level.nextEntityId());
        potion.setItem(ItemStackNbt.read(tag));
        potion.setOwner(p);
        potion.setPos(0.5, -59, 0.5);
        potion.setDeltaMovement(0, -2, 0);
        level.addFreshEntity(potion);
        potion.tick();
        var clouds = level.getEntitiesOfType(AreaEffectCloud.class, potion.boundingBox().inflate(4.0), null);
        assertEquals(1, clouds.size());
        assertSame(p, ((AreaEffectCloud) clouds.get(0)).getOwner());
    }

    @Test
    void shulkerBulletShowsItsParticles() {
        var level = new Level();
        var bullet = new ShulkerBullet(level, level.nextEntityId());
        bullet.setPos(0.5, -58, 0.5);
        level.addFreshEntity(bullet);
        assertTrue(bullet.hurt(new Entity.Damage("generic", false, false, false), 1.0F));
        assertEquals(List.of("minecraft:crit 15"), level.particles);
        assertTrue(bullet.isRemoved());
    }

    /** LivingEntity.baseTick: 움직이지 않는(NoAI) 몹도 비를 맞으면 불이 꺼진다. */
    @Test
    void rainPutsOutStillMobs() {
        for (boolean raining : new boolean[] {false, true}) {
            var level = new Level();
            level.raining = raining;
            var cow = new Cow(level, level.nextEntityId());
            cow.setNoAi(true);
            cow.moveTo(0.5, -50, 0.5, 0, 0);
            level.addFreshEntity(cow);
            cow.setRemainingFireTicks(100);
            cow.tick();
            assertEquals(!raining, cow.remainingFireTicks() > 0);
        }
    }

    /** 자는 채로 저장된 주민은 첫 틱에 침대 자리로 맞춰진다(setPosToBed). */
    @Test
    void sleepersStartOnTheirBed() {
        var level = new Level();
        var v = new Villager(level, level.nextEntityId());
        v.moveTo(2.3, -59.2, 2.9, 0, 0);
        v.setSleepingPos(new Pos(2, -60, 2));
        v.setNoAi(true);
        v.tick();
        assertEquals(2.5, v.x(), 0.0);
        assertEquals(2.5, v.z(), 0.0);
    }
}
