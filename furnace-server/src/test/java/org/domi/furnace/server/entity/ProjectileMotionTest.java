// 1.21.3 투사체 움직임: 맞은 자리에서 멈추는 화살, 한 틱에 여럿을 꿰뚫기, 보더에서 튕기기, 스폰 뒤에 붙는 화염, 플레이어가 아닌 주인에게 돌아온 삼지창.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemTools;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProjectileMotionTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 동쪽 보더가 x = 8 인 레벨. */
    private static final class BorderLevel extends BlockPlacementTest.TestLevel {
        @Override public double[] borderBounds() { return new double[] {-30.0, -30.0, 8.0, 30.0}; }
    }

    private static ItemStack item(String name) { return new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", name), 1); }

    private static Arrow arrow(BlockPlacementTest.TestLevel level, double x, double y, double z, double vx, double vy, double vz) {
        Arrow a = new Arrow(level, level.nextEntityId(), x, y, z);
        a.setDeltaMovement(vx, vy, vz);
        level.addFreshEntity(a);
        return a;
    }

    private static Cow cow(BlockPlacementTest.TestLevel level, double x, double z) {
        Cow c = new Cow(level, level.nextEntityId());
        c.moveTo(x, -60, z, 0, 0);
        level.addFreshEntity(c);
        return c;
    }

    @Test
    void arrowStopsJustInFrontOfTheWallItHits() {
        var level = new BlockPlacementTest.TestLevel();
        level.setBlock(new Pos(3, -58, 0), B.defaultState(B.id("minecraft:stone")), 2);
        Arrow a = arrow(level, 0.5, -57.5, 0.5, 5.0, 0.0, 0.0);
        a.tick();
        assertEquals(3.0 - 0.05, a.x(), 1.0E-6, "맞은 면에서 0.05 물러난 자리");
        assertEquals(0.0, a.vx());
        assertFalse(a.isRemoved());
    }

    @Test
    void piercingArrowHitsEveryoneOnItsWayInOneTick() {
        var level = new BlockPlacementTest.TestLevel();
        Cow near = cow(level, 2.5, 0.5), far = cow(level, 5.5, 0.5);
        Arrow a = arrow(level, 0.5, -59.3, 0.5, 8.0, 0.0, 0.0);
        a.setPierceLevel((byte) 2);
        a.tick();
        assertTrue(near.health() < near.maxHealth(), "앞의 소");
        assertTrue(far.health() < far.maxHealth(), "같은 틱에 뒤의 소도");
        assertFalse(a.isRemoved());
    }

    @Test
    void borderSendsBouncingProjectilesBackAndStopsTheRest() {
        var level = new BorderLevel();
        ThrownTrident t = new ThrownTrident(level, level.nextEntityId());
        t.setPos(6.5, -55, 0.5);
        t.setDeltaMovement(4.0, 0.0, 0.0);
        level.addFreshEntity(t);
        t.tick();
        assertTrue(t.vx() < 0.0, "보더에서 튕겨 나온다: " + t.vx());
        assertTrue(t.x() <= 8.0);
        assertFalse(t.isRemoved());

        Snowball s = new Snowball(level, level.nextEntityId());
        s.setPos(6.5, -55, 0.5);
        s.setDeltaMovement(4.0, 0.0, 0.0);
        level.addFreshEntity(s);
        s.tick();
        assertTrue(s.isRemoved(), "눈덩이는 보더에 부딪혀 사라진다");
    }

    @Test
    void flameLightsTheArrowOnlyOnceItIsInTheWorld() {
        var level = new BlockPlacementTest.TestLevel();
        ItemStack bow = ItemTools.with(item("bow"), "minecraft:enchantments", Map.of("levels", Map.of("minecraft:flame", 1)));
        Arrow a = new Arrow(level, level.nextEntityId(), 0.5, -55, 0.5);
        a.setFiredFromWeapon(bow);
        assertTrue(a.remainingFireTicks() <= 0, "아직 타지 않는다");
        assertTrue(a.spawnInto(level, item("arrow")));
        assertEquals(2000, a.remainingFireTicks(), "100초");
    }

    @Test
    void loyalTridentVanishesAtAnOwnerWhoCannotPickItUp() {
        var level = new BlockPlacementTest.TestLevel();
        Cow owner = cow(level, 2.5, 0.5);
        ThrownTrident t = new ThrownTrident(level, level.nextEntityId());
        t.setPos(2.5, -58.5, 0.5);
        t.setOwner(owner);
        t.setLoyalty((byte) 3);
        t.setDealtDamage(true);
        level.addFreshEntity(t);
        t.tick();
        assertTrue(t.isRemoved(), "플레이어가 아닌 주인에게 닿으면 사라진다");
    }
}
