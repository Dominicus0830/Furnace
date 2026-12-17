package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper EntitySnapshot·EntityFactory: 엔티티 스냅샷(저장 NBT)에서 새 엔티티 만들기. 기대값은 Paper 1.21.1 jar(javap)의 동작. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EntitySnapshotApiTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftWorld world;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Snap");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 3);
        world = (CraftWorld) Compat.player(tp.player()).getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(at, task); }

    @Test
    void snapshotOfAnEntityMakesACopyThatIsAddedToTheWorld() {
        on(() -> {
            Location l = new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5);
            org.bukkit.entity.Entity pig = world.spawnEntity(l, org.bukkit.entity.EntityType.PIG);
            org.bukkit.entity.EntitySnapshot snap = pig.createSnapshot();
            assertNotNull(snap);
            assertEquals(org.bukkit.entity.EntityType.PIG, snap.getEntityType());
            assertTrue(snap.getAsString().contains("minecraft:pig"));
            org.bukkit.entity.Entity copy = snap.createEntity(l);
            assertEquals(org.bukkit.entity.EntityType.PIG, copy.getType());
            assertNotNull(copy.getWorld());
            pig.remove();
            copy.remove();
            return null;
        });
    }

    @Test
    void factoryParsesSnbtAndRejectsBadInput() {
        var factory = Bukkit.getEntityFactory();
        var snap = factory.createEntitySnapshot("{id:\"minecraft:cow\"}");
        assertEquals(org.bukkit.entity.EntityType.COW, snap.getEntityType());
        assertThrows(IllegalArgumentException.class, () -> factory.createEntitySnapshot("{id:"));
        assertThrows(IllegalArgumentException.class, () -> factory.createEntitySnapshot("{id:\"minecraft:nope\"}"));
        assertThrows(IllegalArgumentException.class, () -> factory.createEntitySnapshot(null));
    }
}
