package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper Server#selectEntities: 보내는 쪽 자리·권한으로 선택자를 푼다. 기대값은 Paper 1.21.1 jar(javap)의 동작. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SelectEntitiesApiTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftWorld world;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Sel");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 3);
        world = (CraftWorld) Compat.player(tp.player()).getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void selectsByTypeAndRejectsBadInput() {
        server.onRegion(at, () -> {
            Location l = new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5);
            org.bukkit.entity.Entity pig = world.spawnEntity(l, org.bukkit.entity.EntityType.PIG);
            var found = Bukkit.selectEntities(Bukkit.getConsoleSender(), "@e[type=pig]");
            assertTrue(found.stream().anyMatch(e -> e.getUniqueId().equals(pig.getUniqueId())));
            // Paper 는 보내는 쪽 권한을 보지 않는다(overridePermissions) — 권한 없는 플레이어도, 비플레이어 엔티티도 @ 선택자를 쓴다
            org.bukkit.entity.Player player = Compat.player(tp.player());
            var self = Bukkit.selectEntities(player, "@s");
            assertEquals(1, self.size());
            assertEquals(player.getUniqueId(), self.get(0).getUniqueId());
            var pigSelf = Bukkit.selectEntities(pig, "@s");
            assertEquals(1, pigSelf.size());
            assertEquals(pig.getUniqueId(), pigSelf.get(0).getUniqueId());
            assertThrows(IllegalArgumentException.class, () -> Bukkit.selectEntities(Bukkit.getConsoleSender(), "@e[type="));
            assertThrows(IllegalArgumentException.class, () -> Bukkit.selectEntities(Bukkit.getConsoleSender(), "@e junk"));
            assertThrows(IllegalArgumentException.class, () -> Bukkit.selectEntities(Bukkit.getConsoleSender(), null));
            pig.remove();
            return null;
        });
    }
}
