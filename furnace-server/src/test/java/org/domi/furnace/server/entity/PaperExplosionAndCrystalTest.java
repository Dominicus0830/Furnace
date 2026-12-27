// Paper 덧붙임 둘: 피해 이벤트가 취소된 대상은 폭발에 밀리지 않는다 · 무적으로 남은 엔드 기둥 수정을 되돌린다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Explosion;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.ServerDamagePreview;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class PaperExplosionAndCrystalTest {

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel;
        final GameEvents ev = new GameEvents() {
            @Override public boolean wantsEntityDamage() { return true; }
            @Override public boolean entityDamage(LivingEntity e, String cause, Rider causing, Rider direct, ServerDamagePreview preview, double[] m) { return !cancel; }
            @Override public boolean playerDamage(Player p, String cause, Rider causing, Rider direct, ServerDamagePreview preview, double[] m) { return !cancel; }
            @Override public float nonLivingDamage(Entity e, String cause, float amount, Rider causing, Rider direct, boolean startCancelled) {
                return cancel || startCancelled ? Float.NaN : amount;
            }
        };

        @Override public GameEvents gameEvents() { return ev; }
    }

    private static void boom(Lvl level) { new Explosion(level, null, 0.5, -60, 0.5, 4.0F, false, Explosion.BlockInteraction.KEEP).explode(); }

    @Test
    void cancelledDamageAlsoCancelsTheKnockback() {
        var level = new Lvl();
        var cow = Entities.create(level, "minecraft:cow");
        cow.moveTo(2.5, -60, 0.5, 0, 0);
        assertTrue(level.addFreshEntity(cow));
        level.cancel = true;
        boom(level);
        assertTrue(cow.lastDamageCancelled);
        assertEquals(0.0, cow.vx(), "취소된 폭발 피해는 밀지도 않는다");
        level.cancel = false;
        boom(level);
        assertFalse(cow.lastDamageCancelled);
        assertTrue(cow.vx() > 0.0);
    }

    /** 바닐라는 밀림 방향을 눈높이(getEyeY)로 잰다. 화살 눈높이는 0.13 이고 높이 × 0.85 가 아니다. */
    @Test
    void knockbackDirectionUsesTheEyeHeight() {
        var level = new Lvl();
        var arrow = new Arrow(level, level.nextEntityId(), 2.5, -60, 0.5);
        assertTrue(level.addFreshEntity(arrow));
        boom(level);
        assertTrue(arrow.vx() > 0.0);
        assertEquals(0.13 / 2.0, arrow.vy() / arrow.vx(), 1e-6);
    }

    /** CraftBukkit: 반경 0.1 아래면 게임 이벤트도 밀림도 없다. */
    @Test
    void tinyExplosionDoesNothing() {
        var level = new Lvl();
        var cow = Entities.create(level, "minecraft:cow");
        cow.moveTo(0.55, -60, 0.5, 0, 0);
        assertTrue(level.addFreshEntity(cow));
        var e = new Explosion(level, null, 0.5, -60, 0.5, 0.09F, false, Explosion.BlockInteraction.DESTROY);
        e.explode();
        assertEquals(0.0, cow.vx());
        assertTrue(e.toBlow().isEmpty());
    }

    /** Paper: 움직이는 피스톤 머리가 터지면 받침도 함께 터진다(머리 없는 피스톤 방지). */
    @Test
    void movingPistonHeadTakesItsBaseAlong() {
        for (boolean source : new boolean[] {true, false}) {
            var level = new Lvl();
            var head = new org.domi.furnace.server.block.Pos(0, -50, 0);
            int east = org.domi.furnace.server.block.Dir.EAST;
            var facing = org.domi.furnace.server.block.B.prop("facing");
            int base = facing.with(org.domi.furnace.server.block.B.defaultState("piston"), "east");
            int moving = facing.with(org.domi.furnace.server.block.B.defaultState("moving_piston"), "east");
            var basePos = head.relative(org.domi.furnace.server.block.Dir.opposite(east));
            // 받침을 흑요석으로 둘러 광선이 직접 닿지 못하게 한다
            level.setBlock(basePos, base, 18);
            for (int d = 0; d < 6; d++) if (d != east) level.setBlock(basePos.relative(d), org.domi.furnace.server.block.B.defaultState("obsidian"), 18);
            level.setBlock(head, moving, 18);
            level.setBlockEntity(new org.domi.furnace.server.block.entity.PistonMovingBlockEntity(head, moving,
                    org.domi.furnace.server.block.B.defaultState("piston_head"), east, true, source));
            var e = new Explosion(level, null, 1.5, -49.5, 0.5, 0.7F, false, Explosion.BlockInteraction.DESTROY);
            e.explode();
            assertTrue(e.toBlow().contains(head), "머리");
            assertEquals(source, e.toBlow().contains(basePos), "받침");
        }
    }

    @Test
    void armorStandsFollowTheSameRule() {
        var level = new Lvl();
        var stand = Entities.create(level, "minecraft:armor_stand");
        stand.moveTo(2.5, -60, 0.5, 0, 0);
        assertTrue(level.addFreshEntity(stand));
        level.cancel = true;
        boom(level);
        assertTrue(stand.lastDamageCancelled);
        assertEquals(0.0, stand.vx());
    }

    @Test
    void invulnerableSpikeCrystalOutsideTheRitualIsReset() {
        var level = new Lvl();
        var crystal = new EndCrystal(level, level.nextEntityId());
        crystal.moveTo(0.5, -50, 0.5, 0, 0);
        crystal.setInvulnerable(true);
        crystal.setBeamTarget(new Pos(0, 128, 0));
        assertTrue(level.addFreshEntity(crystal));
        crystal.tick();
        assertTrue(crystal.isInvulnerable(), "기둥이 만든 것이 아니면 건드리지 않는다");
        crystal.generatedByDragonFight = true;
        var saved = crystal.saveWithoutId(new NbtCompound());
        assertTrue(saved.getBoolean("Paper.GeneratedByDragonFight"));
        crystal.tick();
        assertFalse(crystal.isInvulnerable());
        var copy = new EndCrystal(level, level.nextEntityId());
        copy.load(saved);
        assertTrue(copy.generatedByDragonFight);
    }

    @Test
    void forcedRawPositionRebuildsTheBox() {
        var level = new Lvl();
        var cow = Entities.create(level, "minecraft:cow");
        cow.moveTo(2.5, -60, 0.5, 0, 0);
        cow.setPosRaw(4.5, -60, 0.5, false);
        assertEquals(4.5, (cow.boundingBox().minX() + cow.boundingBox().maxX()) / 2, 1e-6, "Paper 는 자리가 바뀌면 상자도 옮긴다");
    }
}
