// 몹이 죽을 때 바닐라가 내는 것: 위더 장미(LivingEntity.createWitherRose), DYING 자세, 사라질 때의 엔티티 이벤트 60, 눈 골렘의 블록 이벤트.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MobDeathEffectsTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 엔티티가 만든 블록을 묻는 이벤트를 적고 allow 로 답하는 레벨. */
    private static final class Level extends BlockPlacementTest.TestLevel {
        final List<Rider> formedBy = new ArrayList<>();
        boolean allow = true;
        boolean griefing = true;
        private final GameEvents events = new GameEvents() {
            @Override public boolean blockFormBy(String dimension, Pos pos, int oldState, int newState, Rider by) {
                formedBy.add(by);
                return allow;
            }
        };

        @Override public GameEvents gameEvents() { return events; }

        @Override public boolean gameRule(String name) { return name.equals("mobGriefing") ? griefing : super.gameRule(name); }
    }

    private static final Pos FEET = new Pos(0, -60, 0);

    private static Cow killed(Level level, Mob killer) {
        level.setBlock(FEET.below(), B.defaultState("minecraft:grass_block"), 3);
        var cow = new Cow(level, level.nextEntityId());
        cow.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(cow);
        killer.moveTo(6.5, -60, 0.5, 0, 0);
        level.addFreshEntity(killer);
        assertTrue(cow.hurtBySource(DamageSource.by(DamageType.MOB_ATTACK, killer), 1000.0F));
        assertTrue(cow.isDeadOrDying());
        return cow;
    }

    private static long roseItems(Level level) {
        int rose = ItemContext.id("minecraft:item", "wither_rose");
        return level.getEntities(null, new AABB(-3, -64, -3, 4, -50, 4), e -> e instanceof ItemEntity i && i.getItem().itemId() == rose).size();
    }

    @Test
    void witherKillPlantsARose() {
        var level = new Level();
        var cow = killed(level, new WitherBoss(level, level.nextEntityId()));
        assertTrue(B.is(level.getBlockState(FEET), "minecraft:wither_rose"));
        assertEquals(List.of(cow), level.formedBy, "이벤트는 죽은 몹을 싣는다");
        assertEquals(0, roseItems(level));
        assertEquals(Entity.POSE_DYING, cow.getPose());
    }

    @Test
    void roseDropsAsAnItemWhenItCannotBePlanted() {
        var noGriefing = new Level();
        noGriefing.griefing = false;
        killed(noGriefing, new WitherBoss(noGriefing, noGriefing.nextEntityId()));
        assertEquals(1, roseItems(noGriefing), "mobGriefing 끔");
        assertTrue(noGriefing.formedBy.isEmpty());
        var cancelled = new Level();
        cancelled.allow = false;
        killed(cancelled, new WitherBoss(cancelled, cancelled.nextEntityId()));
        assertEquals(1, roseItems(cancelled), "이벤트 취소");
        assertTrue(B.isAir(cancelled.getBlockState(FEET)));
    }

    @Test
    void otherKillersLeaveNoRose() {
        var level = new Level();
        killed(level, new Zombie(level, level.nextEntityId()));
        assertTrue(B.isAir(level.getBlockState(FEET)));
        assertEquals(0, roseItems(level));
    }

    @Test
    void deadMobPuffsWhenItDisappears() {
        var level = new Level();
        var events = new ArrayList<Byte>();
        var cow = new Cow(level, level.nextEntityId()) {
            @Override public void broadcastEntityEvent(byte event) { events.add(event); }
        };
        cow.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(cow);
        cow.kill();
        assertEquals(List.of((byte) 3), events);
        for (int i = 0; i < 19; i++) cow.tickDeath();
        assertFalse(cow.isRemoved());
        cow.tickDeath();
        assertTrue(cow.isRemoved());
        assertEquals(List.of((byte) 3, (byte) 60), events, "20틱째에 흰 연기");
    }

    @Test
    void snowGolemAsksBeforeSnowing() {
        var level = new Level();
        level.allow = false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setBlock(new Pos(x, -61, z), B.defaultState("minecraft:stone"), 3);
        var golem = new SnowGolem(level, level.nextEntityId());
        golem.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(golem);
        golem.aiStep();
        assertFalse(level.formedBy.isEmpty());
        assertTrue(B.isAir(level.getBlockState(FEET)), "취소하면 눈이 없다");
        level.allow = true;
        golem.aiStep();
        assertTrue(B.is(level.getBlockState(FEET), "minecraft:snow"));
    }

    /** NMS 의 die(원인) 직접 호출: 체력은 그대로, 사망 이벤트가 그 원인을 싣고, 취소되면 살아 있다. 사망 소리는 이벤트가 취소되지 않았을 때 난다. */
    @Test
    @SuppressWarnings("unchecked")
    void dieFromCarriesItsSourceAndCanBeCancelled() {
        var killings = new ArrayList<org.domi.furnace.server.entity.damage.DeathSource>();
        boolean[] cancel = {true};
        var sounds = new ArrayList<String>();
        java.util.function.UnaryOperator<org.domi.furnace.api.event.entity.DeathSound>[] edit = new java.util.function.UnaryOperator[] {java.util.function.UnaryOperator.identity()};
        var level = new BlockPlacementTest.TestLevel() {
            private final GameEvents events = new GameEvents() {
                @Override public boolean wantsEntityDeath() { return true; }

                @Override
                public EntityDeathOutcome entityDeath(LivingEntity e, List<ItemStack> drops, int exp, org.domi.furnace.server.entity.damage.DeathSource killing,
                                                      org.domi.furnace.api.event.entity.DeathSound sound) {
                    killings.add(killing);
                    return new EntityDeathOutcome(cancel[0], 4.0F, drops, exp, edit[0].apply(sound));
                }
            };

            @Override public GameEvents gameEvents() { return events; }

            @Override
            public void playSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch) {
                sounds.add(sound + " " + source + " " + volume);
            }
        };
        var cow = new Cow(level, level.nextEntityId());
        cow.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(cow);
        var zombie = new Zombie(level, level.nextEntityId());
        zombie.moveTo(3.5, -60, 0.5, 0, 0);
        level.addFreshEntity(zombie);
        cow.dieFrom(DamageSource.by(DamageType.MOB_ATTACK, zombie));
        assertEquals(1, killings.size());
        assertEquals("mob_attack", killings.get(0).type());
        assertSame(zombie, killings.get(0).causing());
        assertFalse(cow.isDeadOrDying());
        assertEquals(List.of(), sounds, "취소하면 소리도 없다");
        cancel[0] = false;
        cow.dieFrom(new DamageSource(DamageType.byKey("minecraft:lava"), null, null, null));
        assertEquals("lava", killings.get(1).type());
        assertNull(killings.get(1).causing());
        assertEquals(List.of("minecraft:entity.cow.death neutral 0.4"), sounds);
        assertEquals(Entity.POSE_DYING, cow.getPose());
        assertEquals(4.0F, cow.health(), "die 는 체력을 건드리지 않는다(취소 때 되살린 값 그대로)");
        cow.dieFrom(new DamageSource(DamageType.byKey("minecraft:lava"), null, null, null));
        assertEquals(2, killings.size(), "이미 죽었으면 아무 일도 없다");

        // Paper setShouldPlayDeathSound·setDeathSound: 끄거나 다른 소리로 바꾼다. 조용한 몹은 꺼진 채로 온다
        sounds.clear();
        edit[0] = s -> s.withPlay(false);
        var off = spawnCow(level);
        off.dieFrom(new DamageSource(DamageType.byKey("minecraft:lava"), null, null, null));
        assertEquals(List.of(), sounds);
        edit[0] = s -> s.withSound("minecraft:entity.pig.death").withCategory("master").withVolume(2.0F);
        var other = spawnCow(level);
        other.dieFrom(new DamageSource(DamageType.byKey("minecraft:lava"), null, null, null));
        assertEquals(List.of("minecraft:entity.pig.death master 2.0"), sounds);
        sounds.clear();
        var seen = new ArrayList<org.domi.furnace.api.event.entity.DeathSound>();
        edit[0] = s -> { seen.add(s); return s; };
        var silent = spawnCow(level);
        silent.setSilent(true);
        silent.dieFrom(new DamageSource(DamageType.byKey("minecraft:lava"), null, null, null));
        assertEquals(List.of(), sounds);
        assertFalse(seen.get(0).play());
        assertEquals("minecraft:entity.cow.death", seen.get(0).sound());
    }

    private static Cow spawnCow(BlockPlacementTest.TestLevel level) {
        var cow = new Cow(level, level.nextEntityId());
        cow.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(cow);
        return cow;
    }
}
