package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import com.destroystokyo.paper.entity.Pathfinder;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Zombie;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper Mob#getPathfinder — 서버 길찾기(PathNavigation)를 그대로 쓴다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitMobPathfinderTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McPath");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @Test
    void findAndFollowAPath() {
        Zombie z = (Zombie) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.ZOMBIE));
        try {
            server.tick(5);   // 바닐라 canUpdatePath: 땅에 닿아야 길을 만든다
            owner(() -> {
                Pathfinder pf = z.getPathfinder();
                assertSame(pf, z.getPathfinder());
                assertSame(z, pf.getEntity());
                pf.stopPathfinding();
                assertFalse(pf.hasPath());
                assertNull(pf.getCurrentPath());
                assertThrows(IllegalArgumentException.class, () -> pf.findPath((Location) null));
                Location to = new Location(world, origin.x() + 6, origin.y(), origin.z());
                Pathfinder.PathResult path = pf.findPath(to);
                assertNotNull(path, "평지 6칸은 길이 있다");
                assertTrue(path.canReachFinalPoint());
                assertFalse(path.getPoints().isEmpty());
                assertEquals(path.getPoints().get(path.getPoints().size() - 1), path.getFinalPoint());
                assertEquals(0, path.getNextPointIndex());
                assertEquals(path.getPoints().get(0), path.getNextPoint());
                assertTrue(pf.moveTo(path, 1.0));
                assertTrue(pf.hasPath());
                assertEquals(path.getPoints(), pf.getCurrentPath().getPoints());
                pf.stopPathfinding();
                assertFalse(pf.hasPath());
                boolean doors = pf.canOpenDoors();
                pf.setCanOpenDoors(!doors);
                assertEquals(!doors, pf.canOpenDoors());
                pf.setCanFloat(false);
                assertFalse(pf.canFloat());
                pf.setCanPassDoors(true);
                assertTrue(pf.canPassDoors());
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }
}
