package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper Leashable(몹 목줄) 멤버. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityLeashMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McLeash");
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
    <T extends Entity> T spawn(EntityType type, int dx) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5 + dx, origin.y(), origin.z() + 0.5), type));
    }

    int count(Class<? extends Entity> c) {
        return owner(() -> world.getNearbyEntities(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), 20, 20, 20, c::isInstance).size());
    }

    @Test
    void leashAndUnleash() {
        Cow cow = spawn(EntityType.COW, 0);
        Chicken holder = spawn(EntityType.CHICKEN, 3);
        try {
            assertFalse(owner(cow::isLeashed));
            assertThrows(IllegalStateException.class, () -> owner(cow::getLeashHolder));
            assertFalse(owner(() -> cow.setLeashHolder(null)));
            assertTrue(owner(() -> cow.setLeashHolder(holder)));
            assertTrue(owner(cow::isLeashed));
            assertEquals(holder.getUniqueId(), owner(() -> cow.getLeashHolder().getUniqueId()));
            int drops = owner(() -> world.getEntitiesByClass(Item.class).size());
            assertTrue(owner(() -> cow.setLeashHolder(null)));
            assertFalse(owner(cow::isLeashed));
            assertEquals(drops, owner(() -> world.getEntitiesByClass(Item.class).size()), "unleash 는 끈 아이템을 떨구지 않는다");
        } finally { owner(() -> { cow.remove(); holder.remove(); return null; }); }
    }

    @Test
    void deadHolderIsRefused() {
        Cow cow = spawn(EntityType.COW, 0);
        Chicken holder = spawn(EntityType.CHICKEN, 3);
        try {
            owner(() -> { holder.remove(); return null; });
            assertFalse(owner(() -> cow.setLeashHolder(holder)));
            assertFalse(owner(cow::isLeashed));
        } finally { owner(() -> { cow.remove(); return null; }); }
    }

    @Test
    void releashSwitchesHolder() {
        Cow cow = spawn(EntityType.COW, 0);
        Chicken a = spawn(EntityType.CHICKEN, 3);
        Chicken b = spawn(EntityType.CHICKEN, -3);
        try {
            assertTrue(owner(() -> cow.setLeashHolder(a)));
            assertTrue(owner(() -> cow.setLeashHolder(b)));
            assertEquals(b.getUniqueId(), owner(() -> cow.getLeashHolder().getUniqueId()));
        } finally { owner(() -> { cow.remove(); a.remove(); b.remove(); return null; }); }
    }

    @Test
    void plainLivingEntityIsNeverLeashed() {
        ArmorStand stand = spawn(EntityType.ARMOR_STAND, 0);
        Chicken holder = spawn(EntityType.CHICKEN, 3);
        try {
            assertFalse(owner(() -> stand.setLeashHolder(holder)));
            assertFalse(owner(stand::isLeashed));
            assertThrows(IllegalStateException.class, () -> owner(stand::getLeashHolder));
        } finally { owner(() -> { stand.remove(); holder.remove(); return null; }); }
    }

    /** 1.21 보트도 바닐라 Leashable — Paper Boat 가 io.papermc.paper.entity.Leashable 을 잇는다. */
    @Test
    void boatIsLeashable() {
        Boat boat = spawn(EntityType.OAK_BOAT, 0);
        Chicken holder = spawn(EntityType.CHICKEN, 3);
        try {
            assertTrue(boat instanceof io.papermc.paper.entity.Leashable);
            assertFalse(owner(boat::isLeashed));
            assertThrows(IllegalStateException.class, () -> owner(boat::getLeashHolder));
            assertTrue(owner(() -> boat.setLeashHolder(holder)));
            assertTrue(owner(boat::isLeashed));
            assertEquals(holder.getUniqueId(), owner(() -> boat.getLeashHolder().getUniqueId()));
            assertTrue(owner(() -> boat.setLeashHolder(null)));
            assertFalse(owner(boat::isLeashed));
        } finally { owner(() -> { boat.remove(); holder.remove(); return null; }); }
    }
}
