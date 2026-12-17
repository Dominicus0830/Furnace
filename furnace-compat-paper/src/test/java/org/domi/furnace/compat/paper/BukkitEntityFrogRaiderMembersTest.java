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

/** 개구리·약탈자 계열 Paper 멤버 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityFrogRaiderMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("FrogRaid");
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
    void frog() {
        Frog frog = spawn(EntityType.FROG);
        Cow cow = spawn(EntityType.COW);
        try {
            owner(() -> {
                assertEquals(Frog.Variant.TEMPERATE, frog.getVariant());
                frog.setVariant(Frog.Variant.COLD);
                assertEquals(Frog.Variant.COLD, frog.getVariant());
                assertEquals(Frog.Variant.COLD, Registry.FROG_VARIANT.get(frog.getVariant().getKey()));
                assertThrows(IllegalArgumentException.class, () -> frog.setVariant(null));
                assertNull(frog.getTongueTarget());
                frog.setTongueTarget(cow);
                assertEquals(cow.getUniqueId(), frog.getTongueTarget().getUniqueId());
                frog.setTongueTarget(null);
                assertNull(frog.getTongueTarget());
                return null;
            });
        } finally {
            owner(() -> { frog.remove(); cow.remove(); return null; });
        }
    }

    @Test
    void raider() {
        Pillager p = spawn(EntityType.PILLAGER);
        try {
            owner(() -> {
                assertNull(p.getRaid());
                assertEquals(0, p.getWave());
                p.setWave(3);
                assertEquals(3, p.getWave());
                assertThrows(IllegalArgumentException.class, () -> p.setWave(-1));
                p.setCanJoinRaid(true);
                assertTrue(p.isCanJoinRaid());
                p.setPatrolLeader(true);
                assertTrue(p.isPatrolLeader());
                assertTrue(p.getTicksOutsideRaid() >= 0);
                p.setTicksOutsideRaid(40);
                assertEquals(40, p.getTicksOutsideRaid());
                assertThrows(IllegalArgumentException.class, () -> p.setTicksOutsideRaid(-1));
                p.setCelebrating(true);
                assertTrue(p.isCelebrating());
                assertEquals(Sound.ENTITY_PILLAGER_CELEBRATE, p.getCelebrationSound());
                assertNull(p.getPatrolTarget());
                var b = world.getBlockAt(origin.x() + 3, origin.y(), origin.z() + 3);
                p.setPatrolTarget(b);
                assertEquals(b, p.getPatrolTarget());
                p.setPatrolTarget(null);
                assertNull(p.getPatrolTarget());
                p.setRaid(null);
                assertNull(p.getRaid());
                return null;
            });
        } finally {
            owner(() -> { p.remove(); return null; });
        }
    }
}
