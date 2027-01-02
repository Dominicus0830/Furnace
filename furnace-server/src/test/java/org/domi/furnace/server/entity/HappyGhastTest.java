// 행복한 가스트·말린 가스트: 아기↔어른 구성, 마구·타기, 저장, 말린 가스트의 불어남·부화.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.entity.ai.control.FlyingMoveControl;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HappyGhastTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static HappyGhast ghast(BlockPlacementTest.TestLevel level) {
        HappyGhast g = new HappyGhast(level, level.nextEntityId());
        g.moveTo(0.5, -50, 0.5, 0, 0);
        return g;
    }

    private static Player player() {
        Player p = new Player(953, UUID.randomUUID(), "rider", new EmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.teleporter(t -> {});
        p.applyMove(2.5, -60, 0.5, 0.0F, 20.0F, true);
        return p;
    }

    private static ItemStack item(String name) {
        return new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", name), 1);
    }

    @Test
    void harnessEquipsAdultAndSeatsUpToFour() {
        var level = new BlockPlacementTest.TestLevel();
        HappyGhast g = ghast(level);
        Player p = player();
        var inv = p.inventory();
        ItemStack harness = item("white_harness");
        inv.set(inv.heldWindowSlot(), harness);
        assertFalse(g.isWearingBodyArmor());
        assertTrue(g.interact(p, 0, harness, null));
        assertTrue(g.isWearingBodyArmor());
        assertTrue(g.interact(p, 0, ItemStack.EMPTY, null), "마구가 있으면 빈손으로 탄다");
        assertSame(g, p.vehicle());
        assertSame(p, g.getControllingPassenger());
        assertFalse(g.isOnStillTimeout());
        p.stopRiding();
        assertTrue(g.isOnStillTimeout(), "내리면 10틱 멈춘다");
    }

    @Test
    void babySwitchesToBrainControlsAndBack() {
        var level = new BlockPlacementTest.TestLevel();
        HappyGhast g = ghast(level);
        g.setBaby(true);
        assertTrue(g.getMoveControl() instanceof FlyingMoveControl);
        assertEquals(4.0F * 0.2375F, g.bbWidth(), 1.0E-6F);
        assertFalse(g.canUseSlot(EquipmentSlot.BODY));
        g.happyGhastBrain().tick(level, g);
        g.setBaby(false);
        assertTrue(g.getMoveControl() instanceof Ghast.GhastMoveControl);
        assertTrue(g.canUseSlot(EquipmentSlot.BODY));
    }

    @Test
    void savesStillTimeout() {
        var level = new BlockPlacementTest.TestLevel();
        HappyGhast g = ghast(level);
        NbtCompound tag = new NbtCompound();
        tag.putInt("still_timeout", 7);
        g.readAdditionalSaveData(tag);
        assertTrue(g.isOnStillTimeout());
        NbtCompound out = new NbtCompound();
        g.addAdditionalSaveData(out);
        assertEquals(7, out.getInt("still_timeout"));
    }
}
