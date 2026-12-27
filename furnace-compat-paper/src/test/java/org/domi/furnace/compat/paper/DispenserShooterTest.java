package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Dispenser;
import org.bukkit.entity.Arrow;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.BlockProjectileSource;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 발사기가 쏜 투사체의 쏜 쪽(Paper BlockProjectileSource)과 옛 시간 측정 형식. */
class DispenserShooterTest {

    @Test
    void dispenserIsShooter() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            TestPlayer tp = server.join("Disp");
            server.tick(3);
            var loc = tp.player().location();
            BlockPos at = new BlockPos((int) Math.floor(loc.x()) + 2, -20, (int) Math.floor(loc.z()));
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) server.loadChunk(at.chunkX() + dx, at.chunkZ() + dz);   // 화살이 옆 청크로 날아가도 보이게
            var world = Compat.world(server.overworld());
            Supplier<Void> place = () -> {
                var block = world.getBlockAt(at.x(), at.y(), at.z());
                block.setType(Material.DISPENSER);
                ((Dispenser) block.getState(false)).getInventory().addItem(new ItemStack(Material.ARROW));
                world.getBlockAt(at.x(), at.y() - 1, at.z()).setType(Material.REDSTONE_BLOCK);
                return null;
            };
            server.onRegion(at, place);
            server.tickUntil(() -> server.onRegion(at, () -> !world.getEntitiesByClass(Arrow.class).isEmpty()), "dispenser shot an arrow");
            server.onRegion(at, () -> {
                var block = world.getBlockAt(at.x(), at.y(), at.z());
                Arrow arrow = world.getEntitiesByClass(Arrow.class).iterator().next();
                var shooter = assertInstanceOf(BlockProjectileSource.class, arrow.getShooter());
                assertEquals(block, shooter.getBlock());
                assertEquals(shooter, ((Dispenser) block.getState()).getBlockProjectileSource());
                arrow.setShooter(null);
                assertNull(arrow.getShooter());
                arrow.setShooter(shooter);
                assertEquals(shooter, arrow.getShooter());
                return null;
            });
        }
        var timing = co.aikar.timings.Timings.ofStart(null, "x");
        timing.stopTiming();
        assertFalse(co.aikar.timings.Timings.isTimingsEnabled());
        new org.spigotmc.CustomTimingsHandler("x").startTiming();
    }
}
