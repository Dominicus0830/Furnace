// 플러그인이 플레이어가 아닌 엔티티를 다른 월드로 teleport 한다(Paper 1.20.1 CraftEntity#teleport): 탈것에서 내린 뒤 목적 월드에 같은 종류를 새로 만든다
// (UUID·저장 데이터 유지, 속도 0, 회전은 지금 것, 승객 있는 탈것은 거절). 이벤트는 다른 월드로 갈 때의 EntityPortalExitEvent 하나.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.entity.EntityPortalExitEvent;
import org.domi.furnace.api.event.entity.EntityTeleportEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Boat;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.world.DimensionType;
import org.domi.furnace.server.world.Dimensions;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EntityTeleportApiTest {

    static final DimensionType TEST_NETHER = new DimensionType("minecraft:the_nether", "minecraft:the_nether", -64, 384, 384,
            false, true, true, false, 8.0, 18000L, false, true, true, NoiseWorldSource.Dimension.NETHER);
    static final String NETHER = "minecraft:the_nether";
    static final String OVERWORLD = "minecraft:overworld";
    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private World nether;
    private PluginHost host;
    private final FurnacePlugin plugin = new FurnacePlugin() {};
    private final List<Location[]> events = new CopyOnWriteArrayList<>();   // {from, to}

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        core.world().setRegistries(reg, org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        var io = TestServers.ioPool();
        nether = new World(TEST_NETHER, new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, 1, 4, 1, 2, 2, reg.directBits(), 7, io, io);
        nether.worldDir(tmp);
        Dimensions dims = new Dimensions();
        dims.register(core.world());
        dims.register(nether);
        core.dimensions(dims);
        core.world().startTicking();
        nether.startTicking();
        org.domi.furnace.server.TestPluginContexts.init(plugin, host, "etp", tmp);
        plugin.setEnabled(true);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    /** 오버월드 (8,-50,8) 에 소를 만든다. */
    private Object[] spawnCow() throws Exception {
        return core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(8, -50, 8, 10, 20);
            cow.persistentData(true).putString("marker", "kept");
            level.addFreshEntity(cow);
            return new Object[] {cow.uuid(), EntityHandle.of(host, cow), cow};
        }).get(30, TimeUnit.SECONDS);
    }

    private Entity find(World w, UUID id, double x, double z) throws Exception {
        return w.submitAtChunk(ChunkPos.ofBlock(x, z), r -> {
            Entity e = r.level().entities().get(id);
            return e == null || e.isRemoved() ? null : e;
        }).get(30, TimeUnit.SECONDS);
    }

    @Test
    void crossWorldMovesTheEntityKeepingIdentityAndFiresOnlyTheExitEvent() throws Exception {
        host.eventsImpl().subscribe(plugin, EntityTeleportEvent.class, e -> events.add(null));
        host.eventsImpl().subscribe(plugin, EntityPortalExitEvent.class, e -> events.add(new Location[] {e.from(), e.to()}));
        Object[] spawned = spawnCow();
        UUID id = (UUID) spawned[0];
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        boolean ok = h.teleport(new Location(NETHER, 40.5, -50, 40.5, 90f, 30f)).get(30, TimeUnit.SECONDS);
        assertTrue(ok);
        assertNull(find(core.world(), id, 8, 8), "원래 월드에서는 빠졌다");
        Entity moved = find(nether, id, 40.5, 40.5);
        assertNotNull(moved, "같은 UUID 로 네더에");
        assertEquals("kept", moved.persistentData(false).getString("marker"), "저장 데이터 유지");
        assertEquals(40.5, moved.x(), 1e-9);
        assertEquals(-50.0, moved.y(), 1e-9);
        assertEquals(0.0, moved.vx() + moved.vy() + moved.vz(), 1e-9, "속도 0");
        assertEquals(10f, moved.yRot(), "Paper 1.20.1 은 다른 월드로 갈 때 요청한 회전을 버린다");
        assertEquals(20f, moved.xRot());
        assertEquals(1, events.size(), "EntityTeleportEvent 는 없고 EntityPortalExitEvent 하나");
        assertEquals(new Location(OVERWORLD, 8, -50, 8, 10f, 20f), events.get(0)[0]);
        assertEquals(new Location(NETHER, 40.5, -50, 40.5, 10f, 20f), events.get(0)[1]);
    }

    /** Paper restoreFrom 의 setHandle: 플러그인 쪽 객체는 차원을 건너도 그 객체다 — 새 엔티티가 붙들지 않으면 마지막 피해 같은 것이 GC 에 사라진다. */
    @Test
    void crossWorldKeepsThePluginSideObject() throws Exception {
        Object[] spawned = spawnCow();
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        Object view = new Object();
        h.retainPluginView(view);
        assertTrue(h.teleport(new Location(NETHER, 40.5, -50, 40.5)).get(30, TimeUnit.SECONDS));
        assertSame(view, find(nether, (UUID) spawned[0], 40.5, 40.5).pluginView());
    }

    @Test
    void passengerLeavesItsVehicleFirst() throws Exception {
        Object[] out = core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            Boat boat = new Boat(level, level.nextEntityId());
            boat.moveTo(6, -50, 6, 0, 0);
            level.addFreshEntity(boat);
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(6, -50, 6, 0, 0);
            level.addFreshEntity(cow);
            assertTrue(cow.startRiding(boat, true));
            return new Object[] {cow.uuid(), EntityHandle.of(host, cow), boat};
        }).get(30, TimeUnit.SECONDS);
        assertTrue(((org.domi.furnace.api.entity.Entity) out[1]).teleport(new Location(NETHER, 40.5, -50, 40.5)).get(30, TimeUnit.SECONDS));
        assertNotNull(find(nether, (UUID) out[0], 40.5, 40.5));
        assertFalse(core.world().submitAtChunk(C00, r -> ((Entity) out[2]).isVehicle()).get(30, TimeUnit.SECONDS));
    }

    @Test
    void vehicleWithPassengerIsRefused() throws Exception {
        Object[] out = core.world().submitAtChunk(C00, r -> {
            var level = r.level();
            Boat boat = new Boat(level, level.nextEntityId());
            boat.moveTo(6, -50, 6, 0, 0);
            level.addFreshEntity(boat);
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(6, -50, 6, 0, 0);
            level.addFreshEntity(cow);
            assertTrue(cow.startRiding(boat, true));
            return new Object[] {EntityHandle.of(host, boat), boat.uuid()};
        }).get(30, TimeUnit.SECONDS);
        assertFalse(((org.domi.furnace.api.entity.Entity) out[0]).teleport(new Location(NETHER, 40.5, -50, 40.5)).get(30, TimeUnit.SECONDS));
        assertNotNull(find(core.world(), (UUID) out[1], 6, 6));
    }

    @Test
    void handlerThatTurnsBackMovesInPlaceToTheRequestedCoordinates() throws Exception {
        host.eventsImpl().subscribe(plugin, EntityPortalExitEvent.class, e -> e.to(new Location(OVERWORLD, 4, -50, 4, 0f, 0f)));
        Object[] spawned = spawnCow();
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        assertTrue(h.teleport(new Location(NETHER, 5.5, -50, 5.5)).get(30, TimeUnit.SECONDS));
        Entity cow = find(core.world(), (UUID) spawned[0], 5.5, 5.5);
        assertSame(spawned[2], cow);
        assertEquals(5.5, cow.x(), 1e-9, "Paper(SPIGOT-6782): 바꾼 좌표가 아니라 요청한 좌표");
        assertNull(find(nether, (UUID) spawned[0], 5.5, 5.5));
    }

    @Test
    void sameWorldTeleportSyncsHeadRotation() throws Exception {
        host.eventsImpl().subscribe(plugin, EntityTeleportEvent.class, e -> events.add(null));
        Object[] spawned = spawnCow();
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        assertTrue(h.teleport(new Location(OVERWORLD, 5.5, -50, 5.5, 77f, 5f)).get(30, TimeUnit.SECONDS));
        assertTrue(events.isEmpty(), "플러그인 텔레포트는 EntityTeleportEvent 를 부르지 않는다");
        Entity cow = find(core.world(), (UUID) spawned[0], 5.5, 5.5);
        assertEquals(77f, cow.yRot());
        assertEquals(77f, ((org.domi.furnace.server.entity.LivingEntity) cow).yHeadRot(), "SPIGOT-619: 머리 방향도 맞춘다");
    }

    @Test
    void dyingEntityIsNotMovedButStillReportsTrue() throws Exception {
        host.eventsImpl().subscribe(plugin, EntityPortalExitEvent.class, e -> events.add(null));
        Object[] spawned = spawnCow();
        core.world().submitAtChunk(C00, r -> {   // 체력 0 = 죽는 중(아직 레벨에서 빠지지 않았다)
            ((org.domi.furnace.server.entity.LivingEntity) spawned[2]).setHealth(0f);
            return null;
        }).get(30, TimeUnit.SECONDS);
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        assertTrue(h.teleport(new Location(NETHER, 40.5, -50, 40.5)).get(30, TimeUnit.SECONDS), "Paper teleportTo 는 죽는 중이면 null 이어도 teleport 는 true");
        assertTrue(events.isEmpty());
        assertNull(find(nether, (UUID) spawned[0], 40.5, 40.5));
    }

    @Test
    void entityRemovedByTheHandlerIsNotMovedAndTheFutureStillCompletes() throws Exception {
        Object[] spawned = spawnCow();
        host.eventsImpl().subscribe(plugin, EntityPortalExitEvent.class, e -> ((Entity) spawned[2]).discard());
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        assertTrue(h.teleport(new Location(NETHER, 40.5, -50, 40.5)).get(30, TimeUnit.SECONDS));
        assertNull(find(nether, (UUID) spawned[0], 40.5, 40.5), "지워진 엔티티는 목적 월드에 만들지 않는다");
        assertNull(find(core.world(), (UUID) spawned[0], 8, 8));
    }

    /** 그 칸 주인 region 에서 그 UUID 엔티티를 기다린다(같은 월드 다른 region 이동은 원천 region 틱 끝에 넘어간다). */
    private Entity await(World w, UUID id, double x, double z) throws Exception {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (System.nanoTime() < until) {
            Entity e = find(w, id, x, z);
            if (e != null) return e;
            Thread.sleep(20);
        }
        return null;
    }

    @Test
    void sameWorldOtherRegionHandsOffTheSameEntityObject() throws Exception {
        Object[] spawned = spawnCow();
        UUID id = (UUID) spawned[0];
        Entity cow = (Entity) spawned[2];
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        int idBefore = cow.id();
        // Paper teleportAsync 처럼 목적지 청크를 먼저 올린다 — 멀리 떨어진, 다른 region 의 칸
        assertTrue(h.teleport(new Location(OVERWORLD, 2000.5, -50, 2000.5, 45f, 10f)).get(30, TimeUnit.SECONDS));
        Entity there = await(core.world(), id, 2000.5, 2000.5);
        assertSame(cow, there, "다른 region 으로 같은 객체째 넘어간다(Paper 는 같은 엔티티를 moveTo)");
        assertEquals(idBefore, there.id(), "엔티티 번호 그대로");
        assertNotSame(core.world().regionizer().ownerOf(0, 0), core.world().regionizer().ownerOf(125, 125), "시험 전제: 서로 다른 region");
        assertNull(find(core.world(), id, 8, 8));
        assertEquals(45f, there.yRot());
        assertEquals("kept", core.world().submitAtChunk(new ChunkPos(125, 125), r -> there.persistentData(false).getString("marker")).get(30, TimeUnit.SECONDS));
        // 옛 핸들(위치는 떠나온 곳)로도 찾아간다 — 핸들 시점 region 에 없으면 엔티티를 따라가는 대기열로
        var fresh = h.refresh().get(30, TimeUnit.SECONDS);
        assertNotNull(fresh);
        assertEquals(2000.5, fresh.location().x(), 1e-9);
        assertTrue(h.teleport(new Location(OVERWORLD, 2001.5, -50, 2000.5)).get(30, TimeUnit.SECONDS), "옛 핸들로 한 번 더 옮길 수 있다");
        assertEquals(2001.5, await(core.world(), id, 2001.5, 2000.5).x(), 1e-9);
    }

    @Test
    void sameWorldTeleportNowToAnotherRegionReturnsTrueAndHandsOff() throws Exception {
        Object[] spawned = spawnCow();
        UUID id = (UUID) spawned[0];
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        core.world().submitAtChunk(new ChunkPos(125, 125), r -> r.chunkAtBlocking(new ChunkPos(125, 125))).get(30, TimeUnit.SECONDS);
        boolean ok = core.world().submitAtChunk(C00, r -> h.teleportNow(new Location(OVERWORLD, 2000.5, -50, 2000.5))).get(30, TimeUnit.SECONDS);
        assertTrue(ok, "Paper teleport 는 같은 월드면 어느 칸이든 true");
        assertSame(spawned[2], await(core.world(), id, 2000.5, 2000.5));
    }

    @Test
    void crossWorldKeepsThePluginHandleAndItsScheduledTasks() throws Exception {
        Object[] spawned = spawnCow();
        UUID id = (UUID) spawned[0];
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        java.util.concurrent.CompletableFuture<String> ran = new java.util.concurrent.CompletableFuture<>();
        // 옮기기 전에 걸어 둔 작업이 도착한 새 엔티티에서 돈다(Paper: CHANGED_DIMENSION 은 EntityScheduler 를 retire 하지 않고 restoreFrom 이 핸들을 넘긴다)
        assertNotNull(h.entityScheduler().runDelayed(() -> ran.complete(h.stateNow().map(st -> st.location().world()).orElse("gone")),
                () -> ran.complete("retired"), 40));
        assertTrue(h.teleport(new Location(NETHER, 40.5, -50, 40.5)).get(30, TimeUnit.SECONDS));
        Entity moved = find(nether, id, 40.5, 40.5);
        assertNotNull(moved);
        assertEquals(NETHER, ran.get(30, TimeUnit.SECONDS), "작업이 retire 되지 않고 새 엔티티(네더)에서 돈다");
        assertFalse(h.entityScheduler().isRetired());
        assertEquals(moved.id(), h.entityId(), "엔티티 번호는 새 엔티티의 것(Paper getEntityId 도 새 번호)");
        assertEquals(NETHER, h.editState(st -> st.location().world()).get(30, TimeUnit.SECONDS), "쓰기·읽기 작업이 새 엔티티로 간다");
        assertEquals(NETHER, h.refresh().get(30, TimeUnit.SECONDS).location().world(), "옛 핸들의 refresh 가 새 월드에서 찾는다");
        assertTrue(h.remove().get(30, TimeUnit.SECONDS), "옛 핸들로 지울 수 있다");
        assertNull(find(nether, id, 40.5, 40.5));
        assertTrue(h.entityScheduler().isRetired(), "지우면 그때 retire");
    }

    @Test
    void entityThatCannotArriveRetiresItsTasks() throws Exception {
        Object[] spawned = spawnCow();
        UUID id = (UUID) spawned[0];
        var h = (org.domi.furnace.api.entity.Entity) spawned[1];
        java.util.concurrent.CompletableFuture<String> ran = new java.util.concurrent.CompletableFuture<>();
        h.entityScheduler().runDelayed(() -> ran.complete("ran"), () -> ran.complete("retired"), 40);
        // 목적 월드에 같은 UUID 가 이미 있으면 새 엔티티를 넣지 못한다 — 이어 받은 대기열도 끝난다
        nether.submitAtChunk(new ChunkPos(2, 2), r -> {
            r.chunkAtBlocking(new ChunkPos(2, 2));
            Cow twin = new Cow(r.level(), r.level().nextEntityId());
            twin.setUuid(id);
            twin.moveTo(40.5, -50, 40.5, 0, 0);
            return r.level().addFreshEntity(twin);
        }).get(30, TimeUnit.SECONDS);
        assertTrue(h.teleport(new Location(NETHER, 40.5, -50, 40.5)).get(30, TimeUnit.SECONDS));
        assertEquals("retired", ran.get(30, TimeUnit.SECONDS));
    }

    /** 소유 region 스레드에서 서버 이벤트 다리(PluginGameEvents)를 직접 부른다. */
    private <T> T onCow(Object[] spawned, java.util.function.Function<Entity, T> f) throws Exception {
        return core.world().submitAtChunk(C00, r -> f.apply((Entity) spawned[2])).get(30, TimeUnit.SECONDS);
    }

    private static GameEvents.Arrival arrival() { return new GameEvents.Arrival(NETHER, 40.5, -50, 40.5, 90f, 0f, 0.0, 0.25, 0.0); }

    @Test
    void portalExitEventChangesTheArrivalAndVelocity() throws Exception {
        Object[] spawned = spawnCow();
        host.eventsImpl().subscribe(plugin, EntityPortalExitEvent.class, e -> {
            assertEquals(0.25, e.after().y(), 1e-9, "after = 전이 속도");
            assertEquals(40.5, e.to().x(), 1e-9);
            e.to(new Location(NETHER, 12.5, -50, 12.5, 5f, 0f));
            e.after(new org.domi.furnace.api.math.Vector3d(0, 1, 0));
        });
        var a = onCow(spawned, c -> c.level().gameEvents().entityChangeDimension(c, arrival()));
        assertEquals(12.5, a.x(), 1e-9);
        assertEquals(5f, a.yaw());
        assertEquals(1.0, a.vy(), 1e-9);
    }

    @Test
    void cancelledPortalExitKeepsTheDestinationAndStillMoves() throws Exception {
        Object[] spawned = spawnCow();
        host.eventsImpl().subscribe(plugin, EntityPortalExitEvent.class, e -> {
            e.to(new Location(NETHER, 12.5, -50, 12.5));
            e.after(new org.domi.furnace.api.math.Vector3d(0, 1, 0));
            e.setCancelled(true);
        });
        assertEquals(arrival(), onCow(spawned, c -> c.level().gameEvents().entityChangeDimension(c, arrival())),
                "취소해도 이동은 막지 않고(Paper) 바꾼 위치·속도만 버린다");
    }

    /** 엔드 관문(Paper EntityTeleportEndGatewayEvent): 관문 칸을 싣고, 바꾼 좌표를 쓰고, 취소하면 null. */
    @Test
    void gatewayEventCarriesTheGatewayAndCanCancel() throws Exception {
        Object[] spawned = spawnCow();
        boolean[] cancel = {false};
        List<String> seen = new CopyOnWriteArrayList<>();
        host.eventsImpl().subscribe(plugin, EntityTeleportEvent.class, e -> {
            seen.add(String.valueOf(e.gateway()));
            e.to(new Location(OVERWORLD, 12.5, -50, 12.5));
            e.setCancelled(cancel[0]);
        });
        java.util.function.Function<Entity, GameEvents.TeleportTarget> ask = c -> c.level().gameEvents().entityTeleportEndGateway(c,
                new GameEvents.TeleportTarget(OVERWORLD, 40.5, -50, 40.5, 0f, 0f), new org.domi.furnace.server.block.Pos(8, -50, 8));
        assertEquals(12.5, onCow(spawned, ask).x(), 1e-9);
        cancel[0] = true;
        assertNull(onCow(spawned, ask));
        assertEquals(List.of("BlockPos[x=8, y=-50, z=8]", "BlockPos[x=8, y=-50, z=8]"), seen);
    }
}
