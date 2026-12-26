// 큰 불덩이 되치기: 플레이어가 쳐서 시선 방향(단위 벡터)으로 돌리고 주인을 바꾼다. 되튄 불덩이에 맞은 가스트는 피해 1000.
// 기대값은 바닐라 1.20.1 AbstractHurtingProjectile.hurt(때린 쪽 시선이 속도, 그 0.1 배가 힘)와 Ghast.hurt 를 손으로 계산했다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.util.UUID;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FireballDeflectTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static Player player(float yaw, float pitch) {
        Player p = new Player(1, UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.applyRotation(yaw, pitch, true);
        return p;
    }

    @Test
    void hittingSetsLookMotionOwnerAndPower() {
        var level = new BlockPlacementTest.TestLevel();
        Ghast ghast = new Ghast(level, level.nextEntityId());
        LargeFireball fb = new LargeFireball(level, level.nextEntityId());
        fb.setOwner(ghast);
        fb.setDeltaMovement(3.0, 0.0, 0.0);
        Player p = player(0.0F, 0.0F);   // 남쪽(+z) 수평
        assertTrue(fb.isPickable());
        assertTrue(fb.hurtBy(Entity.Damage.playerAttack(p), 1.0F, p));
        assertArrayEquals(new double[] {0.0, 0.0, 1.0}, new double[] {fb.vx(), fb.vy(), fb.vz()}, 1e-9);
        assertArrayEquals(new double[] {0.0, 0.0, 0.1}, new double[] {fb.xPower, fb.yPower, fb.zPower}, 1e-9);
        assertSame(p, fb.getOwner());
    }

    @Test
    void hittingYaw90FacesWestAndPitchTilts() {
        var level = new BlockPlacementTest.TestLevel();
        LargeFireball fb = new LargeFireball(level, level.nextEntityId());
        Player p = player(90.0F, -90.0F);   // 위로 보면 +y
        fb.hurtBy(Entity.Damage.playerAttack(p), 1.0F, p);
        assertEquals(1.0, fb.vy(), 1e-6);
        fb = new LargeFireball(level, level.nextEntityId());
        p = player(90.0F, 0.0F);
        fb.hurtBy(Entity.Damage.playerAttack(p), 1.0F, p);
        assertEquals(-1.0, fb.vx(), 1e-6);   // yaw 90 = 서쪽(-x)
    }

    @Test
    void damageWithoutAnAttackerDoesNotTurnIt() {
        var level = new BlockPlacementTest.TestLevel();
        LargeFireball fb = new LargeFireball(level, level.nextEntityId());
        fb.setDeltaMovement(1.0, 0.0, 0.0);
        assertFalse(fb.hurt(new Entity.Damage("generic", false, false, false), 1.0F));
        assertEquals(1.0, fb.vx(), 0.0);
    }

    @Test
    void ghastDiesFromDeflectedFireball() {
        var level = new BlockPlacementTest.TestLevel();
        Ghast ghast = new Ghast(level, level.nextEntityId());
        level.addFreshEntity(ghast);
        LargeFireball fb = new LargeFireball(level, level.nextEntityId());
        Player p = player(0.0F, 0.0F);
        fb.setOwner(p);
        assertEquals(10.0F, ghast.health(), 0.0F);
        ghast.hurtByVia(new Entity.Damage("fireball", true, false, false), 6.0F, p, fb);
        assertTrue(ghast.isDeadOrDying());   // 피해 1000
    }

    @Test
    void ghastTakesNormalDamageFromOtherFireballOwners() {
        var level = new BlockPlacementTest.TestLevel();
        Ghast ghast = new Ghast(level, level.nextEntityId());
        level.addFreshEntity(ghast);
        Ghast other = new Ghast(level, level.nextEntityId());
        LargeFireball fb = new LargeFireball(level, level.nextEntityId());
        fb.setOwner(other);
        ghast.hurtByVia(new Entity.Damage("fireball", true, false, false), 6.0F, other, fb);
        assertFalse(ghast.isDeadOrDying());
    }
}
