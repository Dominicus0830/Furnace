package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Frictional(아이템·생물)·바람 충전 explode·앵무새 춤·옛 종류 가르개. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityFrictionWindMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("FricWind");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @SuppressWarnings("unchecked")
    <T extends Entity> T spawn(EntityType type) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
    }

    @Test
    void frictionOnItemAndLiving() {
        var tri = net.kyori.adventure.util.TriState.class;
        Item item = (Item) owner(() -> world.dropItem(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE)));
        Cow cow = spawn(EntityType.COW);
        try {
            owner(() -> {
                assertEquals(net.kyori.adventure.util.TriState.NOT_SET, item.getFrictionState());
                item.setFrictionState(net.kyori.adventure.util.TriState.FALSE);
                assertEquals(net.kyori.adventure.util.TriState.FALSE, item.getFrictionState());
                assertThrows(NullPointerException.class, () -> item.setFrictionState(null));
                assertEquals(net.kyori.adventure.util.TriState.NOT_SET, cow.getFrictionState());
                cow.setFrictionState(net.kyori.adventure.util.TriState.TRUE);
                assertEquals(net.kyori.adventure.util.TriState.TRUE, cow.getFrictionState());
                assertTrue(cow instanceof io.papermc.paper.entity.Frictional && item instanceof io.papermc.paper.entity.Frictional);
                return null;
            });
            assertNotNull(tri);
        } finally {
            owner(() -> { item.remove(); cow.remove(); return null; });
        }
    }

    @Test
    void windChargeExplodeRemovesIt() {
        WindCharge charge = spawn(EntityType.WIND_CHARGE);
        owner(() -> { charge.explode(); return null; });
        server.tick(2);
        assertFalse(owner(charge::isValid));
    }

    @Test
    void parrotIsNotDancingOnServer() {
        Parrot parrot = spawn(EntityType.PARROT);
        try {
            assertFalse(owner(parrot::isDancing));
        } finally {
            owner(() -> { parrot.remove(); return null; });
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    void legacyKindInterfaces() {
        assertTrue(ThrownPotion.class.isAssignableFrom(SplashPotion.class));
        assertTrue(ThrownPotion.class.isAssignableFrom(LingeringPotion.class));
        assertTrue(Arrow.class.isAssignableFrom(TippedArrow.class));
    }
}
