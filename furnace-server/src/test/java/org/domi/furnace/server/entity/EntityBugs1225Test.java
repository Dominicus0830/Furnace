// 1.21.3 장면 견주기와 카드 읽기에서 찾은 1.21.1 엔티티 버그들. 기대값은 바닐라 1.21.1 본문을 손으로 계산했다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;

import org.domi.furnace.server.net.protocol.play.SetEquipment;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntityBugs1225Test {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static ItemStack item(String name) { return new ItemStack(ItemContext.id("minecraft:item", name), 1); }

    private static Player player(double x, double y, double z, GameMode mode) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, mode, false);
        p.applyMove(x, y, z, 0, 0, false);
        p.motion().packetOnGround(false);
        return p;
    }

    @Test
    void windChargeBurstsAQuarterBlockOffTheHitFace() {
        var level = new BlockPlacementTest.TestLevel();
        level.setBlock(new Pos(5, -50, 5), B.defaultState("stone"), 3);
        double[] at = new double[3];
        var charge = new WindCharge(level, level.nextEntityId()) {
            @Override protected void explode(double x, double y, double z) { at[0] = x; at[1] = y; at[2] = z; }
        };
        charge.moveTo(5.5, -48.3, 5.5, 0, 0);
        level.addFreshEntity(charge);
        charge.setDeltaMovement(0.0, -1.0, 0.0);
        for (int i = 0; i < 10 && !charge.isRemoved(); i++) charge.tick();
        assertTrue(charge.isRemoved());
        assertEquals(-49.0 + 0.25, at[1], 1e-6, "윗면에서 0.25 위");
        assertEquals(5.5, at[0], 1e-9);
    }

    @Test
    void aDyingShooterStillOwnsTheFireballAndItKeepsFlying() {
        var level = new BlockPlacementTest.TestLevel();
        var ghast = new Ghast(level, level.nextEntityId());
        ghast.moveTo(5.5, -40.0, 5.5, 0, 0);
        level.addFreshEntity(ghast);
        var ball = new LargeFireball(level, level.nextEntityId());
        ball.moveTo(5.5, -30.0, 5.5, 0, 0);
        ball.setOwner(ghast);
        level.addFreshEntity(ball);
        ghast.setHealth(0.0F);
        ball.tick();
        assertFalse(ball.isRemoved(), "죽는 중인 주인은 아직 월드에 있다");
        assertSame(ghast, ball.getOwner());
        ghast.discard();
        ball.tick();
        assertFalse(ball.isRemoved(), "빠진 주인은 찾아지지 않아 주인 없는 불덩이로 계속 난다");
        assertNull(ball.getOwner());
    }

    @Test
    void aStuckTridentSwitchesToTheArrowSound() {
        var level = new BlockPlacementTest.TestLevel();
        level.setBlock(new Pos(5, -50, 5), B.defaultState("stone"), 3);
        var t = new ThrownTrident(level, level.nextEntityId());
        t.moveTo(5.5, -48.5, 5.5, 0, 0);
        level.addFreshEntity(t);
        t.setDeltaMovement(0.0, -1.0, 0.0);
        for (int i = 0; i < 5; i++) t.tick();
        var tag = t.saveWithoutId(new org.domi.furnace.server.net.io.nbt.NbtCompound());
        assertEquals("minecraft:entity.arrow.hit", tag.tags().get("SoundEvent"));
    }

    @Test
    void swappingHandsLeavesTheEquipmentPacket() {
        ItemStack bow = item("bow"), sword = item("iron_sword"), helmet = item("iron_helmet");
        List<SetEquipment.Entry> changes = new ArrayList<>(List.of(new SetEquipment.Entry(EquipmentSlot.MAINHAND, bow),
                new SetEquipment.Entry(EquipmentSlot.OFFHAND, sword), new SetEquipment.Entry(EquipmentSlot.HEAD, helmet)));
        assertTrue(LivingEntity.takeHandSwap(changes, List.of(sword, bow, ItemStack.EMPTY)));
        assertEquals(1, changes.size());
        assertEquals(EquipmentSlot.HEAD, changes.get(0).slot());
        changes = new ArrayList<>(List.of(new SetEquipment.Entry(EquipmentSlot.MAINHAND, bow), new SetEquipment.Entry(EquipmentSlot.OFFHAND, sword)));
        assertFalse(LivingEntity.takeHandSwap(changes, List.of(sword, helmet)), "왼손의 옛 아이템이 활이 아니다");
        assertEquals(2, changes.size());
    }

    @Test
    void aFastFallThroughWaterResetsTheFallDistance() {
        var level = new BlockPlacementTest.TestLevel();
        level.setBlock(new Pos(5, -50, 5), B.defaultState("water"), 2);
        var cow = new Cow(level, level.nextEntityId());
        cow.moveTo(5.5, -48.5, 5.5, 0, 0);
        level.addFreshEntity(cow);
        cow.fallDistance = 30.0F;
        cow.setDeltaMovement(0.0, -3.0, 0.0);
        cow.move(0, 0.0, -3.0, 0.0);
        assertTrue(cow.fallDistance <= 3.0F, "지나친 물이 낙하 거리를 끊었다: " + cow.fallDistance);
    }

    @Test
    void theScaleAttributeChangesThePlayersBody() {
        var p = player(0.5, -50, 0.5, GameMode.SURVIVAL);
        p.syncAttributes();
        assertEquals(1.8F, p.bbHeight(), 0.0F);
        p.attributes().get(Attribute.SCALE).setBaseValue(2.0);
        p.syncAttributes();
        assertEquals(1.8F * 2.0F, p.bbHeight(), 0.0F);
        assertEquals(0.6F * 2.0F, p.bbWidth(), 0.0F);
        assertEquals(-50.0 + (double) (1.62F * 2.0F), p.eyeY(), 0.0);
        assertEquals(p.y() + (double) (1.8F * 2.0F), p.boundingBox().maxY(), 0.0);
    }

    @Test
    void standingStillInPowderSnowMarksTheTickAndFlyingIsNotStuck() {
        var l = new PlayerMoveValidatorTest.Level();
        l.setBlock(new Pos(0, -51, 0), B.defaultState("powder_snow"), 2);
        var p = player(0.5, -50.9, 0.5, GameMode.SURVIVAL);
        p.resetInPowderSnowTick();
        p.motion().tick(l);
        assertTrue(p.inPowderSnowThisTick());
        assertArrayEquals(new double[] {0.9F, 1.5, 0.9F}, p.motion().stuckMultiplier(), 0.0);

        var f = player(0.5, -50.9, 0.5, GameMode.SPECTATOR);
        assertTrue(f.vitals().isFlying());
        f.motion().tick(l);
        assertArrayEquals(new double[] {0, 0, 0}, f.motion().stuckMultiplier(), 0.0);
    }

    @Test
    void aNamedMinecartDropsANamedItem() {
        var level = new BlockPlacementTest.TestLevel();
        var cart = Entities.create(level, "minecraft:minecart");
        cart.setCustomName(org.domi.furnace.api.text.Text.text("내 수레"));
        ItemStack s = cart.namedItem("minecraft:minecart");
        assertNotNull(org.domi.furnace.server.item.ItemTools.component(s, "minecraft:custom_name"));
        var bare = Entities.create(level, "minecraft:minecart");
        assertNull(org.domi.furnace.server.item.ItemTools.component(bare.namedItem("minecraft:minecart"), "minecraft:custom_name"));
    }
}
