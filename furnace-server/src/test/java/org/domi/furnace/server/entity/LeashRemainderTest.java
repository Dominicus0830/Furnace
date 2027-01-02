// 가죽끈 잔여 규칙: 배의 끈(cov 가 btk 구현), 말·낙타의 checkLeashDistance, 죽은 몹의 끈, 차원 이동 시 끈 해제.
// 기대값은 바닐라 1.21.1 디컴파일(btk.b_, cov.b 탄성, chi.a 말, cgv.a 낙타, btn/btp 죽음)을 손으로 계산했다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LeashRemainderTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static LeashFenceKnotEntity knot(BlockPlacementTest.TestLevel level, int kx) {
        var k = new LeashFenceKnotEntity(level, level.nextEntityId(), new Pos(kx, -60, 0));
        level.addFreshEntity(k);
        return k;
    }

    private static Boat boat(BlockPlacementTest.TestLevel level) {
        var b = new Boat(level, level.nextEntityId());
        b.moveTo(0.5, -59.625, 0.5, 0, 0);
        level.addFreshEntity(b);
        return b;
    }

    /** 배(0.5)와 매듭(8.5) 사이 용수철의 x 힘: 배의 붙는 점 (0, 높이/2, 너비/2), 매듭의 붙는 점 (0, 높이/2, 0), 6 칸을 넘은 만큼의 0.3 배 × 0.8. */
    private static double pullX(Boat b) {
        double dx = 8.0, dy = (-59.625 + 0.25) - (-59.625 + b.bbHeight() * 0.5), dz = -(b.bbWidth() * 0.5);
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return dx / d * (d - 6.0) * 0.3F * 0.8;
    }

    @Test
    void boatIsLeashableAndPulledByDampenedSpring() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 8);
        var b = boat(level);
        assertTrue(b.canHaveALeashAttachedTo(k));
        b.setLeashedTo(k, false);
        assertTrue(b.isLeashed());
        double want = pullX(b);
        b.tickLeash();
        assertEquals(want, b.vx(), 1e-6);
        assertTrue(b.isLeashed());
    }

    @Test
    void boatPullCountsItsOwnMovement() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 8);
        var b = boat(level);
        b.setDeltaMovement(0.1, 0.0, 0.0);
        b.setLeashedTo(k, false);
        double want = 0.1 + pullX(b) - 0.1 * 0.11;
        b.tickLeash();
        assertEquals(want, b.vx(), 1e-6);
    }

    @Test
    void boatLeashBreaksBeyondTwelveAndDropsLead() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 14);
        var b = boat(level);
        b.setLeashedTo(k, false);
        b.tickLeash();
        assertFalse(b.isLeashed());
        assertEquals(1, level.getEntitiesOfClass(ItemEntity.class, b.boundingBox().inflate(2, 2, 2), e -> true).size());
    }

    @Test
    void boatLeashDroppedWhenBoatIsDestroyed() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 3);
        var b = boat(level);
        b.setLeashedTo(k, false);
        b.discard();
        assertFalse(b.isLeashed());
        assertEquals(1, level.getEntitiesOfClass(ItemEntity.class, b.boundingBox().inflate(2, 2, 2), e -> true).size());
    }

    @Test
    void boatLeashNbtRoundTrip() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 3);
        var b = boat(level);
        b.setLeashedTo(k, false);
        var tag = b.saveWithoutId(new org.domi.furnace.server.net.io.nbt.NbtCompound());
        assertTrue(tag.tags().get("leash") instanceof int[] p && p.length == 3 && p[0] == 3 && p[1] == -60 && p[2] == 0);
        var b2 = new Boat(level, level.nextEntityId());
        b2.load(tag);
        assertTrue(b2.mayBeLeashed());
        assertFalse(b2.isLeashed(), "붙잡은 쪽은 틱에서 이어진다");
    }

    @Test
    void horseStopsEatingWhenPulledPastSixButKeepsWhenClose() {
        var level = new BlockPlacementTest.TestLevel();
        var horse = new Horse(level, level.nextEntityId());
        horse.moveTo(0.5, -59.625, 0.5, 0, 0);
        level.addFreshEntity(horse);
        horse.setEating(true);
        horse.setLeashedTo(knot(level, 3), false);
        horse.tickLeash();
        assertTrue(horse.isEating());
        horse.setLeashedTo(knot(level, 8), false);
        horse.tickLeash();
        assertFalse(horse.isEating());
        assertTrue(horse.hasRestriction(), "말도 PathfinderMob 처럼 활동 구역을 둔다");
    }

    @Test
    void deadLeashedMobDropsLeadOnNextTick() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 3);
        var c = new Cow(level, level.nextEntityId());
        c.moveTo(0.5, -59.625, 0.5, 0, 0);
        level.addFreshEntity(c);
        c.setLeashedTo(k, false);
        c.hurtBy(new Entity.Damage("generic", false, false, false), 1000.0F, null);
        assertFalse(c.isAlive());
        c.baseTick();
        assertFalse(c.isLeashed());
        assertEquals(1, level.getEntitiesOfClass(ItemEntity.class, c.boundingBox().inflate(2, 2, 2), e -> true).size());
    }

    @Test
    void changingDimensionDropsLeashWithoutItem() {
        var level = new BlockPlacementTest.TestLevel();
        var k = knot(level, 3);
        var c = new Cow(level, level.nextEntityId());
        c.moveTo(0.5, -59.625, 0.5, 0, 0);
        level.addFreshEntity(c);
        c.setLeashedTo(k, false);
        c.setRemoved(Entity.RemovalReason.CHANGED_DIMENSION);
        assertFalse(c.isLeashed());
        assertTrue(level.getEntitiesOfClass(ItemEntity.class, c.boundingBox().inflate(2, 2, 2), e -> true).isEmpty(), "dropLeash(true, false): 끈 아이템 없음");
    }
}
