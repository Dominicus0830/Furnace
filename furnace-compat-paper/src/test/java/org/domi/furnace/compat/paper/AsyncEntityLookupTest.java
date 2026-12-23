package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/**
 * 비동기 스레드의 엔티티 찾기: Paper 는 {@code Chunk#getEntities} 와 NMS {@code ChunkEntitySlices}·{@code Level#getEntities} 를 잡지 않는다
 * (FAWE 의 //copy -e). {@code getNearbyEntities} 는 Paper 도 AsyncCatcher 라 그대로 던진다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AsyncEntityLookupTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    Chunk chunk;
    Set<java.util.UUID> expected;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Mira");
        server.tick(3);
        world = Compat.world(server.overworld());
        server.awaitPlayersTicking();
        var here = tp.player().location();
        var pos = new BlockPos((int) Math.floor(here.x()), (int) Math.floor(here.y()), (int) Math.floor(here.z()));
        server.onRegion(pos, () -> {
            var at = Compat.player(tp.player()).getLocation();
            chunk = at.getChunk();
            world.spawnEntity(at, EntityType.ARMOR_STAND);
            world.spawnEntity(at, EntityType.MINECART);
            return null;
        });
        server.tick(2);
        expected = server.onRegion(pos, () -> ids(List.of(chunk.getEntities())));
        assertTrue(expected.size() >= 3, "갑옷 거치대·광산 수레·플레이어: " + expected);
    }

    @AfterAll
    void stop() { server.close(); }

    static Set<java.util.UUID> ids(List<? extends Entity> list) {
        return list.stream().map(Entity::getUniqueId).collect(Collectors.toSet());
    }

    /** 비동기 스레드에서 돌린다. 틱을 돌리지 않는다 — 찾기가 region 을 기다리면 여기서 시간 초과로 드러난다. */
    static <T> T async(Supplier<T> s) throws Exception {
        var task = new FutureTask<>(s::get);
        Thread t = new Thread(task, "plugin-async");
        t.setDaemon(true);
        t.start();
        return task.get(5, TimeUnit.SECONDS);
    }

    @Test
    void chunkGetEntities() throws Exception {
        assertEquals(expected, ids(async(() -> List.of(chunk.getEntities()))));
    }

    @Test
    void nmsChunkSlicesAndBox() throws Exception {
        var level = ((org.bukkit.craftbukkit.CraftWorld) world).getHandle();
        var slices = async(() -> level.moonrise$getEntityLookup().getChunk(chunk.getX(), chunk.getZ()).getAllEntities());
        assertEquals(expected, slices.stream().map(net.minecraft.world.entity.Entity::getUUID).collect(Collectors.toSet()));

        double x = chunk.getX() * 16, z = chunk.getZ() * 16;
        var box = new net.minecraft.world.phys.AABB(x, -64, z, x + 16, 320, z + 16);
        var found = async(() -> {
            var out = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
            level.moonrise$getEntityLookup().getEntities((net.minecraft.world.entity.Entity) null, box, out, null);
            return out;
        });
        assertTrue(found.stream().map(net.minecraft.world.entity.Entity::getUUID).collect(Collectors.toSet()).containsAll(expected));
    }

    /** 플러그인이 약하게만 쥐어도(FAWE 의 BukkitEntity) 월드에 있는 동안 감싸개는 그대로다 — Paper 는 NMS 엔티티가 쥔다. */
    @Test
    void wrapperLivesWithTheEntity() throws Exception {
        var at = chunk.getBlock(8, 0, 8);
        var pos = new BlockPos(at.getX(), at.getY(), at.getZ());
        var weak = server.onRegion(pos, () -> java.util.Arrays.stream(chunk.getEntities())
                .filter(e -> !(e instanceof org.bukkit.entity.Player)).map(java.lang.ref.WeakReference::new).toList());
        assertFalse(weak.isEmpty());
        server.tick(2);
        for (int i = 0; i < 5; i++) System.gc();
        for (var ref : weak) assertNotNull(ref.get());
    }

    @Test
    void getNearbyEntitiesStillRefusedOffThread() {
        var at = chunk.getBlock(8, 0, 8).getLocation();
        var e = assertThrows(java.util.concurrent.ExecutionException.class, () -> async(() -> world.getNearbyEntities(at, 8, 8, 8)));
        assertInstanceOf(org.domi.furnace.api.concurrent.ThreadOwnershipException.class, e.getCause());
    }
}
