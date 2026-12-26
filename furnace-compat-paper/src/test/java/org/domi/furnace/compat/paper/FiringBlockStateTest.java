package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Dispenser;
import org.bukkit.block.Dropper;
import org.bukkit.block.SculkCatalyst;
import org.bukkit.block.SculkShrieker;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Dispenser#dispense·Dropper#drop·SculkShrieker#tryShriek·SculkCatalyst#bloom 이 서버의 블록 동작을 부른다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FiringBlockStateTest {

    FurnaceTestServer server;
    final BlockPos pos = new BlockPos(40, -20, 40);
    final String dim = "minecraft:overworld";

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @BeforeEach
    void load() { server.loadChunk(pos.chunkX(), pos.chunkZ()); }

    private void with(String block, Map<String, String> props, Runnable body) {
        server.onRegion(pos, () -> {
            var w = server.api().world(dim);
            w.block(pos).set(new BlockData(block, props));
            try {
                body.run();
            } finally {
                w.block(pos).set(BlockData.AIR);
            }
            return null;
        });
    }

    private static final Map<String, String> UP = Map.of("facing", "up", "triggered", "false");

    @Test
    void dispenserAndDropperFire() {
        with("minecraft:dispenser", UP, () -> {
            Dispenser d = (Dispenser) Compat.block(dim, pos).getState(false);
            d.getInventory().addItem(new ItemStack(Material.STICK, 2));
            assertTrue(d.dispense());
            assertEquals(1, d.getInventory().getItem(firstSlot(d.getInventory())).getAmount());
        });
        with("minecraft:dropper", UP, () -> {
            Dropper d = (Dropper) Compat.block(dim, pos).getState(false);
            d.getInventory().addItem(new ItemStack(Material.STICK, 2));
            d.drop();
            assertEquals(1, d.getInventory().getItem(firstSlot(d.getInventory())).getAmount());
        });
    }

    private static int firstSlot(org.bukkit.inventory.Inventory inv) {
        for (int i = 0; i < inv.getSize(); i++) if (inv.getItem(i) != null) return i;
        throw new AssertionError("비었다");
    }

    @Test
    void shriekerAndCatalyst() {
        with("minecraft:sculk_shrieker", Map.of(), () -> {
            SculkShrieker s = (SculkShrieker) Compat.block(dim, pos).getState();
            s.tryShriek(null);   // 원인 플레이어가 없으면 아무 일도 없다(바닐라)
            assertEquals("false", server.api().world(dim).block(pos).data().properties().get("shrieking"));
        });
        with("minecraft:sculk_catalyst", Map.of(), () -> {
            SculkCatalyst c = (SculkCatalyst) Compat.block(dim, pos).getState();
            c.bloom(Compat.block(dim, pos.offset(0, 1, 0)), 3);
            assertEquals("true", server.api().world(dim).block(pos).data().properties().get("bloom"));
        });
    }

    @Test
    void arrowNoPhysicsAndFishSchool() {
        server.onRegion(pos, () -> {
            var w = Compat.block(dim, pos).getWorld();
            var at = new org.bukkit.Location(w, pos.x() + 0.5, pos.y(), pos.z() + 0.5);
            var arrow = w.spawn(at, org.bukkit.entity.Arrow.class);
            assertFalse(arrow.hasNoPhysics());
            arrow.setNoPhysics(true);
            assertTrue(arrow.hasNoPhysics());
            var leader = (io.papermc.paper.entity.SchoolableFish) w.spawn(at, org.bukkit.entity.Cod.class);
            var follower = (io.papermc.paper.entity.SchoolableFish) w.spawn(at, org.bukkit.entity.Cod.class);
            follower.startFollowing(leader);
            assertEquals(leader, follower.getSchoolLeader());
            assertEquals(2, leader.getSchoolSize());
            follower.stopFollowing();
            assertNull(follower.getSchoolLeader());
            arrow.remove();
            leader.remove();
            follower.remove();
            return null;
        });
    }
}
