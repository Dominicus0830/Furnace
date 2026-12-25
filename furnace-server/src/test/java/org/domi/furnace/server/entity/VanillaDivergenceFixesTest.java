// 이식 줄 작업(영역 2)에서 찾은 서버 몸통 차이 세 건의 회귀 시험: 포털 대기 틱(첫 승객이 플레이어면 10)·좀비 낮에 타기(Paper shouldBurnInDay)·화살 noPhysics 필드.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

class VanillaDivergenceFixesTest {

    /** 바닐라 Entity.getDimensionChangingDelay: 첫 승객이 ServerPlayer 면 그 값(10), 아니면 300. 탈것은 늘 10. */
    @Test
    void dimensionChangingDelay_isPlayerValueWhenFirstPassengerIsPlayer() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var cart = AbstractMinecart.create(level, 0.5, -60.0, 0.5, AbstractMinecart.Type.RIDEABLE);
        level.addFreshEntity(cart);
        assertEquals(10, cart.getDimensionChangingDelay(), "탈것은 비어 있어도 10");
        var zb = new Zombie(level, level.nextEntityId());
        level.addFreshEntity(zb);
        assertEquals(300, zb.getDimensionChangingDelay());
        assertTrue(zb.startRiding(cart, true));
        assertEquals(10, cart.getDimensionChangingDelay());
        zb.removeVehicle();
        var p = new Player(9, UUID.randomUUID(), "Rider", new ConcurrentEmbeddedChannel());
        assertTrue(p.startRiding(cart, true));
        assertEquals(10, cart.getDimensionChangingDelay(), "첫 승객이 플레이어면 플레이어 값");
        cart.setPortalCooldown();
        assertEquals(10, cart.portalCooldown);
    }

    /** Paper Zombie.isSunSensitive = shouldBurnInDay 필드(기본 참, 허스크 거짓), 저장은 기본이 아닐 때만 Paper.ShouldBurnInDay. */
    @Test
    void zombieSunSensitive_followsShouldBurnInDay() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var zb = new Zombie(level, level.nextEntityId());
        assertTrue(zb.isSunSensitive());
        assertFalse(zb.saveWithoutId(new NbtCompound()).contains("Paper.ShouldBurnInDay"), "기본값은 바닐라 저장 데이터와 같게 쓰지 않는다");
        zb.setShouldBurnInDay(false);
        assertFalse(zb.isSunSensitive());
        NbtCompound tag = zb.saveWithoutId(new NbtCompound());
        assertFalse(tag.getBoolean("Paper.ShouldBurnInDay"));
        var other = new Zombie(level, level.nextEntityId());
        other.load(tag);
        assertFalse(other.isSunSensitive(), "Paper 와 같이 읽는다");
        assertFalse(new Husk(level, level.nextEntityId()).isSunSensitive(), "허스크는 늘 거짓");
    }

    /** 바닐라 AbstractArrow.setNoPhysics: 필드 noPhysics 와 깃발 비트를 함께, isNoPhysics 는 서버에서 필드. */
    @Test
    void arrowNoPhysics_setsFieldAndFlag() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var arrow = new Arrow(level, level.nextEntityId());
        assertFalse(arrow.isNoPhysics());
        arrow.setNoPhysics(true);
        assertTrue(arrow.noPhysics, "Entity.noPhysics 필드(밀침·충돌이 보는 값)");
        assertTrue(arrow.isNoPhysics());
        assertEquals(2, (Byte) arrow.entityData().get(AbstractArrow.DATA_ID_FLAGS) & 2);
        arrow.setNoPhysics(false);
        assertFalse(arrow.noPhysics);
        assertFalse(arrow.isNoPhysics());
    }

    /** 바닐라 Mob.isSunBurnTick: isInPowderSnow 뿐 아니라 wasInPowderSnow(방금 가루눈에서 나옴)도 젖은 것으로 본다. */
    @Test
    void sunBurnTick_notWhileOrJustAfterPowderSnow() {
        var level = new SkeletonCombatTest.ArenaLevel();
        level.dayTime = 6000;
        var zb = new Zombie(level, level.nextEntityId());
        zb.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(zb);
        boolean burnsDry = false;
        for (int i = 0; i < 400 && !burnsDry; i++) burnsDry = zb.isSunBurnTick();
        assertTrue(burnsDry, "하늘이 뚫린 낮에 마른 몹은 언젠가 탄다(시험 전제)");
        zb.setIsInPowderSnow(true);
        zb.baseTick();   // wasInPowderSnow 로 넘어가고 isInPowderSnow 는 꺼진다
        assertTrue(zb.wasInPowderSnow());
        assertFalse(zb.isInPowderSnow());
        for (int i = 0; i < 400; i++) assertFalse(zb.isSunBurnTick(), "방금 가루눈에서 나온 틱은 타지 않는다");
    }

    /** 바닐라 Entity.getEyePosition·getPosition(partial)·getViewVector: 눈 위치, 이전 틱과 섞기, 피치·요에서 나온 방향. */
    @Test
    void viewVectorAndInterpolatedPositions() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var zb = new Zombie(level, level.nextEntityId());
        zb.setPos(1.0, 2.0, 3.0);
        zb.xo = 0.0; zb.yo = 0.0; zb.zo = 0.0;
        assertEquals(1.0, zb.getPosition(1.0F).x(), 1e-9);
        assertEquals(0.5, zb.getPosition(0.5F).x(), 1e-9);
        assertEquals(zb.eyeY(), zb.getEyePosition().y(), 1e-9);
        assertEquals(zb.getPosition(1.0F).y() + zb.eyeY() - 2.0, zb.getEyePosition(1.0F).y(), 1e-9);
        var v = zb.calculateViewVector(0.0F, 0.0F);
        assertEquals(0.0, v.x(), 1e-6);
        assertEquals(0.0, v.y(), 1e-6);
        assertEquals(1.0, v.z(), 1e-6);
        var down = zb.calculateViewVector(90.0F, 0.0F);
        assertEquals(-1.0, down.y(), 1e-4);
    }

    /** 바닐라 Entity 접근자: 거리 제곱·중력·눈높이 문턱·위치 배율(getX(scale)). */
    @Test
    void entityAccessors_matchVanillaFormulas() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var zb = new Zombie(level, level.nextEntityId());
        zb.setPos(1.0, 2.0, 3.0);
        assertEquals(9.0 + 4.0 + 1.0, zb.distanceToSqr(4.0, 4.0, 4.0), 1e-9);
        assertEquals(0.08, zb.getGravity(), 1e-12);
        assertEquals(0.4, zb.getFluidJumpThreshold(), 1e-12, "눈높이가 0.4 이상이면 0.4");
        assertEquals(1.0 + zb.bbWidth() * 0.5, zb.getX(0.5), 1e-6);
        assertTrue(zb.canBeHitByProjectile());
        assertTrue(zb.showVehicleHealth());
        assertFalse(zb.isUnderWater());
        assertFalse(zb.isInLiquid());
    }
}
