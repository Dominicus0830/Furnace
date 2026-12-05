// 이식 줄 작업(영역 2)에서 찾은 서버 몸통 차이 세 건의 회귀 시험: 포털 대기 틱(첫 승객이 플레이어면 10)·좀비 낮에 타기(Paper shouldBurnInDay)·화살 noPhysics 필드.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

class VanillaDivergenceFixesTest {

    /** 바닐라 Entity.getDimensionChangingDelay: 첫 승객이 ServerPlayer 면 그 값(10), 아니면 300. */
    @Test
    void dimensionChangingDelay_isPlayerValueWhenFirstPassengerIsPlayer() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var cart = AbstractMinecart.create(level, 0.5, -60.0, 0.5, AbstractMinecart.Type.RIDEABLE);
        level.addFreshEntity(cart);
        assertEquals(300, cart.getDimensionChangingDelay());
        var zb = new Zombie(level, level.nextEntityId());
        level.addFreshEntity(zb);
        assertTrue(zb.startRiding(cart, true));
        assertEquals(300, cart.getDimensionChangingDelay(), "첫 승객이 플레이어가 아니면 300");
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
}
