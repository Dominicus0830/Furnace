package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.packet.PacketTypes.Clientbound;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper HumanEntity 의 dropItem 과 어깨 몹(get·set·release). */
class BukkitPlayerHandsApiTest {

    private FurnaceTestServer server;

    private <T> T on(java.util.function.Supplier<T> task) {
        var f = java.util.concurrent.CompletableFuture.supplyAsync(task);
        for (int i = 0; i < 200 && !f.isDone(); i++) {
            server.tick(1);
            try { Thread.sleep(5); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        return f.join();
    }

    @Test
    void dropItemThrowsOneOrAllFromTheHand() throws Exception {
        try (FurnaceTestServer s = FurnaceTestServer.builder().failFast(false).start()) {
            this.server = s;
            TestPlayer tp = server.join("Rhea");
            server.awaitPlayersTicking();
            server.tick(2);
            Player p = Compat.player(tp.player());
            assertFalse(on(() -> p.dropItem(false)), "빈 손은 던질 것이 없다");
            on(() -> { p.getInventory().setItemInMainHand(new ItemStack(Material.STONE, 5)); return null; });
            assertEquals(5, on(() -> p.getInventory().getItemInMainHand().getAmount()), "손에 든 것");
            assertTrue(on(() -> p.dropItem(false)), () -> "DIAG dead=" + p.isDead() + " health=" + p.getHealth() + " loc=" + p.getLocation() + " amount=" + p.getInventory().getItemInMainHand() + " online=" + p.isOnline() + " tick=" + p.getWorld().getFullTime());
            assertEquals(4, on(() -> p.getInventory().getItemInMainHand().getAmount()));
            assertTrue(on(() -> p.dropItem(true)));
            assertEquals(Material.AIR, on(() -> p.getInventory().getItemInMainHand().getType()));
            server.tick(2);
            int total = p.getWorld().getEntitiesByClass(org.bukkit.entity.Item.class).stream().mapToInt(i -> i.getItemStack().getAmount()).sum();
            assertEquals(5, total);
        }
    }

    @Test
    void shoulderEntitiesRoundTripAndRelease() throws Exception {
        try (FurnaceTestServer s = FurnaceTestServer.builder().failFast(false).start()) {
            this.server = s;
            TestPlayer tp = server.join("Rhea");
            server.awaitPlayersTicking();
            server.tick(2);
            Player p = Compat.player(tp.player());
            assertNull(p.getShoulderEntityLeft());
            assertNull(p.releaseRightShoulderEntity());
            tp.player().setShoulderEntity(true, new NbtCompound().putString("id", "minecraft:parrot"));
            Entity left = p.getShoulderEntityLeft();
            assertInstanceOf(Parrot.class, left);
            assertNull(p.getShoulderEntityRight());
            Entity released = on(() -> p.releaseLeftShoulderEntity());
            assertInstanceOf(Parrot.class, released);
            assertNull(p.getShoulderEntityLeft(), "내려놓으면 어깨는 빈다");
            server.tick(1);
            assertTrue(p.getWorld().getEntities().stream().anyMatch(e -> e.getUniqueId().equals(released.getUniqueId())));
            // set: 월드의 엔티티를 어깨로 옮기고 원래 엔티티는 지운다
            on(() -> { p.setShoulderEntityRight(released); return null; });
            server.tick(1);
            assertInstanceOf(Parrot.class, p.getShoulderEntityRight());
            assertFalse(p.getWorld().getEntities().stream().anyMatch(e -> e.getUniqueId().equals(released.getUniqueId())));
            p.setShoulderEntityRight(null);
            assertNull(p.getShoulderEntityRight());
        }
    }

    @Test
    void affectsSpawningRoundTripsAndLookAtTurnsTheServerRotation() throws Exception {
        try (FurnaceTestServer s = FurnaceTestServer.builder().failFast(false).start()) {
            this.server = s;
            TestPlayer tp = server.join("Rhea");
            server.awaitPlayersTicking();
            server.tick(2);
            Player p = Compat.player(tp.player());
            assertTrue(p.getAffectsSpawning());
            p.setAffectsSpawning(false);
            assertFalse(p.getAffectsSpawning());
            p.setAffectsSpawning(true);
            assertTrue(p.getAffectsSpawning());

            var at = p.getLocation();
            // 발 기준으로 +x 쪽 같은 높이를 보면 yaw -90, pitch 0
            p.lookAt(at.getX() + 5, at.getY(), at.getZ(), io.papermc.paper.entity.LookAnchor.FEET);
            server.tick(2);
            tp.sync();
            tp.awaitPacket(Clientbound.PLAYER_LOOK_AT, x -> true);
            assertEquals(-90.0F, p.getLocation().getYaw(), 0.01F);
            assertEquals(0.0F, p.getLocation().getPitch(), 0.01F);
        }
    }
}
