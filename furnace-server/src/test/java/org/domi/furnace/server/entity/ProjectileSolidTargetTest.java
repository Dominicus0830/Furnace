// 생물이 아닌 엔티티(엔드 수정·배·수레·액자 …)도 투사체에 맞는다(바닐라 canBeHitByProjectile).
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.domi.furnace.api.GameVersion;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProjectileSolidTargetTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static <E extends Entity> E at(SkeletonCombatTest.ArenaLevel level, E e, double x) {
        e.moveTo(x, -60, 0.5, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    private static <P extends Projectile> P fire(SkeletonCombatTest.ArenaLevel level, P p) {
        p.moveTo(0.5, -59.5, 0.5, 0, 0);
        p.setDeltaMovement(4.0, 0, 0);
        level.addFreshEntity(p);
        p.tick();
        return p;
    }

    @Test
    void arrowAndSnowballBreakEndCrystals() {
        for (boolean arrow : new boolean[] {true, false}) {
            var level = new SkeletonCombatTest.ArenaLevel();
            var crystal = at(level, new EndCrystal(level, level.nextEntityId()), 2.5);
            var shot = fire(level, arrow ? new Arrow(level, level.nextEntityId()) : new Snowball(level, level.nextEntityId()));
            assertTrue(crystal.isRemoved(), arrow ? "화살" : "눈덩이");
            assertTrue(shot.isRemoved(), "맞고 사라진다");
        }
    }

    @Test
    void boatsMinecartsAndFramesStopProjectiles() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var targets = new Entity[] {
                new Boat(level, level.nextEntityId()),
                (Entity) Entities.create(level, "minecraft:minecart"),
                (Entity) Entities.create(level, "minecraft:item_frame")};
        for (Entity t : targets) {
            at(level, t, 2.5);
            var box = t.boundingBox();   // 액자는 상자가 벽 쪽에 얇게 붙어 있어 상자 가운데를 겨눈다
            var hit = new Snowball(level, level.nextEntityId());
            hit.moveTo(0.5, (box.minY() + box.maxY()) / 2, (box.minZ() + box.maxZ()) / 2, 0, 0);
            hit.setDeltaMovement(4.0, 0, 0);
            level.addFreshEntity(hit);
            hit.tick();
            assertTrue(hit.isRemoved(), t.type().name() + " 를 눈덩이가 지나가지 않는다");
            t.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DISCARD);
        }
    }

    @Test
    void interactionAndItemsAreFlownThrough() {
        var level = new SkeletonCombatTest.ArenaLevel();
        at(level, (Entity) Entities.create(level, "minecraft:interaction"), 2.5);
        at(level, new ItemEntity(level, level.nextEntityId(), 0, 0, 0, new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "stone"), 1)), 3.5);
        assertFalse(fire(level, new Snowball(level, level.nextEntityId())).isRemoved());
    }

    @Test
    void arrowDeflectsAFireball() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var zombie = at(level, new Zombie(level, level.nextEntityId()), -3.0);
        zombie.setYRot(90.0F);
        var fireball = at(level, new LargeFireball(level, level.nextEntityId()), 2.5);
        var a = new Arrow(level, level.nextEntityId());
        a.setOwner(zombie);
        fire(level, a);
        assertTrue(fireball.vx() < 0, "쏜 쪽의 시선(서쪽)으로 튕긴다: " + fireball.vx());
        assertFalse(a.isRemoved(), "불덩이는 피해를 받지 않아 화살은 튕겨 남는다(바닐라 Fireball.hurt)");
        assertTrue(a.vx() < 0, "튕긴 화살: " + a.vx());
    }
}
