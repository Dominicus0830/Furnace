// 걷기 애니메이션(바닐라 WalkAnimationState·LivingEntity.calculateEntityAnimation): 식, 종류별 재정의, travel 이 끝에 갱신하는지.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.BlockPlacementTest;
import org.junit.jupiter.api.Test;

class WalkAnimationTest {

    private static <T extends LivingEntity> T at(T e) {
        e.moveTo(0.5, -60, 0.5, 0, 0);
        e.setOnGround(true);
        return e;
    }

    @Test
    void stateFollowsVanillaFormulas() {
        var w = new WalkAnimationState();
        assertFalse(w.isMoving());
        w.setSpeed(0.25F);
        w.update(1.0F, 0.5F, 1.0F);                       // 이전 속도 0.25, 지금 0.25 + 0.75×0.5
        assertEquals(0.625F, w.speed());
        assertEquals(0.625F, w.position());
        assertEquals(0.25F + 0.3F * (0.625F - 0.25F), w.speed(0.3F), 1e-6F);   // 이전·지금 사이 보간
        assertEquals(0.625F - 0.625F * (1.0F - 0.3F), w.position(0.3F), 1e-6F);
        assertTrue(w.isMoving());
        w.setSpeed(0.0F);
        assertFalse(w.isMoving());
    }

    @Test
    void calculateUsesYOnlyWhenFlying() {
        var level = new BlockPlacementTest.TestLevel();
        Pig pig = at(new Pig(level, level.nextEntityId()));
        pig.xo = pig.x() - 0.1;
        pig.yo = pig.y() - 5.0;
        pig.zo = pig.z();
        pig.calculateEntityAnimation(false);
        float ground = (float) (pig.x() - pig.xo);
        assertEquals(Math.min(ground * 4.0F, 1.0F) * 0.4F, pig.walkAnimation.speed(), 1e-6F, "땅: y 는 안 센다, 목표는 min(거리×4, 1), 비율 0.4");
        pig.walkAnimation.setSpeed(0.0F);
        pig.calculateEntityAnimation(true);
        assertEquals(1.0F * 0.4F, pig.walkAnimation.speed(), 1e-6F, "날기: y 5 가 거리에 들어 목표가 1 로 잘린다");
    }

    @Test
    void frogAndCamelHaveTheirOwnFormulas() {
        var level = new BlockPlacementTest.TestLevel();
        Frog frog = at(new Frog(level, level.nextEntityId()));
        frog.updateWalkAnimation(0.01F);
        assertEquals(Math.min(0.01F * 25.0F, 1.0F) * 0.4F, frog.walkAnimation.speed(), 1e-6F);
        Camel camel = at(new Camel(level, level.nextEntityId()));
        camel.updateWalkAnimation(0.05F);
        assertEquals(Math.min(0.05F * 6.0F, 1.0F) * 0.2F, camel.walkAnimation.speed(), 1e-6F);
    }

    @Test
    void flyingAnimalsAreBeeAndParrot() {
        var level = new BlockPlacementTest.TestLevel();
        assertTrue(new Bee(level, level.nextEntityId()) instanceof FlyingAnimal);
        assertTrue(new Parrot(level, level.nextEntityId()) instanceof FlyingAnimal);
        assertFalse((Object) new Pig(level, level.nextEntityId()) instanceof FlyingAnimal);
    }
}
