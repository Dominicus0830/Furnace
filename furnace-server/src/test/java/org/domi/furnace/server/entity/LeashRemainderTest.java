// 가죽끈 잔여 규칙: 말의 onLeashDistance, 죽은 몹의 끈, 차원 이동 시 끈 해제.
// 기대값은 바닐라 1.20.1 디컴파일(AbstractHorse.onLeashDistance, Mob.tickLeash·removeAfterChangingDimensions)을 손으로 계산했다.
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






    @Test
    void horseStopsEatingWhenPulledPastSixButKeepsWhenClose() {
        var level = new BlockPlacementTest.TestLevel();
        var horse = new Horse(level, level.nextEntityId());
        level.addFreshEntity(horse);
        horse.setEating(true);
        horse.onLeashDistance(6.0F);
        assertTrue(horse.isEating());
        horse.onLeashDistance(7.0F);
        assertFalse(horse.isEating());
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
        c.leashTick();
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
