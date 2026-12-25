// 플레이어 위에 태우기(바닐라 passenger.startRiding(player, true)): 자리·set_passengers·이동·region 넘기기·텔레포트 거절·죽음·퇴장·이벤트. 실제 연결로 본다.
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.entity.DismountReason;
import org.domi.furnace.api.event.entity.EntityDismountEvent;
import org.domi.furnace.api.event.entity.EntityMountEvent;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.test.sample.CounterPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlayerPassengersTest {

    /** 선 플레이어 키 1.8 − 플레이어의 탈것 부착점 0.6. */
    private static final double PLAYER_ON_PLAYER = 1.8 - 0.6;

    private FurnaceTestServer server;
    private TestPlayer base;
    private final List<String> events = new CopyOnWriteArrayList<>();

    @BeforeEach
    void start() {
        server = FurnaceTestServer.builder().plugin(CounterPlugin.class).gameRule("doMobSpawning", "false").regionThreads(3).start();
        base = join("Base");
        var plugin = server.plugin(CounterPlugin.class);
        server.api().events().subscribe(plugin, EntityMountEvent.class, e -> events.add("mount " + e.entity().type() + " on " + e.mount().type()));
        server.api().events().subscribe(plugin, EntityDismountEvent.class, e -> events.add("dismount " + e.entity().type() + " " + e.reason()));
    }

    @AfterEach
    void stop() { server.close(); }

    private TestPlayer join(String name) {
        TestPlayer tp = server.join(name);
        server.tick(3);
        tp.sync();
        return tp;
    }

    private Player nms(TestPlayer tp) { return server.internals().playerByName(tp.name()); }

    /** tp 를 가진 region 스레드에서 돌린다. */
    private <T> T on(TestPlayer tp, Function<Region, T> task) {
        return server.await(server.internals().world().submitAtChunk(nms(tp).chunkPos(), task));
    }

    private boolean check(TestPlayer tp, java.util.function.Predicate<Region> task) { return on(tp, task::test); }

    private boolean ride(TestPlayer rider, TestPlayer vehicle) {
        return check(vehicle, r -> vehicle.player().addPassenger(rider.player()));
    }

    private Mob pig(TestPlayer near, double dx) {
        Player p = nms(near);
        return on(near, r -> {
            Mob pig = (Mob) Entities.create(r.level(), "minecraft:pig");
            pig.setNoAi(true);
            pig.moveTo(p.x() + dx, p.y(), p.z(), 0, 0);
            r.level().addFreshEntity(pig);
            return pig;
        });
    }

    private void assertOn(TestPlayer vehicle, double dy, double x, double y, double z) {
        Player v = nms(vehicle);
        assertEquals(v.x(), x, 1e-6);
        assertEquals(v.y() + dy, y, 1e-6);
        assertEquals(v.z(), z, 1e-6);
    }

    private static boolean sees(TestPlayer tp, int vehicle, int... riders) {
        tp.flushReceived();
        var all = tp.received(PacketTypes.Clientbound.SET_PASSENGERS).stream().filter(p -> p.vehicle() == vehicle).toList();
        return !all.isEmpty() && java.util.Arrays.equals(riders, all.get(all.size() - 1).passengers());
    }

    @Test
    void entityRidesPlayer_followsAndBothSidesAreTold() {
        TestPlayer viewer = join("Viewer");
        Player b = nms(base);
        Mob pig = pig(base, 2);
        Entity h = on(base, r -> server.overworld().entityByUuidNow(pig.uuid()).orElseThrow());
        assertTrue(check(base, r -> base.player().addPassenger(h)));
        assertEquals(List.of("mount minecraft:pig on minecraft:player"), events);
        assertFalse(check(base, r -> base.player().addPassenger(h)), "이미 타 있다");
        server.tick(2);
        base.sync();
        viewer.sync();
        assertEquals(List.of(pig.uuid()), base.player().passengers().stream().map(Entity::uniqueId).toList());
        assertSame(b, pig.vehicle());
        assertOn(base, 1.8 - pig.vehicleAttachmentPoint(b).y(), pig.x(), pig.y(), pig.z());
        assertTrue(sees(base, b.entityId(), pig.id()), "본인도 받는다");
        assertTrue(sees(viewer, b.entityId(), pig.id()));

        TestPlayer late = join("Late");
        assertTrue(sees(late, b.entityId(), pig.id()), "나중에 온 사람은 보기 시작할 때 받는다");

        int before = pig.tickCount;
        base.moveTo(b.x() + 0.3, b.y(), b.z(), true);
        server.tick(1);
        assertEquals(before + 1, pig.tickCount, "틱마다 한 번만 돈다");
        assertOn(base, 1.8 - pig.vehicleAttachmentPoint(b).y(), pig.x(), pig.y(), pig.z());

        assertTrue(check(base, r -> base.player().removePassenger(h)));
        assertFalse(check(base, r -> base.player().removePassenger(h)));
        assertEquals("dismount minecraft:pig " + DismountReason.PLUGIN, events.get(events.size() - 1));
        server.tick(1);
        base.sync();
        viewer.sync();
        assertTrue(sees(base, b.entityId()), "빈 목록");
        assertTrue(sees(viewer, b.entityId()));
        assertTrue(check(base, r -> r.level().entities().contains(pig)), "내린 돼지는 월드에 남는다");
    }

    @Test
    void playersStack_andSneakingRiderGetsOff() {
        TestPlayer mid = join("Mid"), top = join("Top");
        assertTrue(ride(mid, base));
        assertTrue(ride(top, mid));
        assertFalse(ride(base, top), "자기 승객 위에는 못 탄다");
        assertFalse(ride(base, base));
        server.tick(2);
        Player m = nms(mid), t = nms(top);
        assertOn(base, PLAYER_ON_PLAYER, m.x(), m.y(), m.z());
        assertOn(mid, PLAYER_ON_PLAYER, t.x(), t.y(), t.z());
        assertEquals(base.uuid(), mid.player().vehicle().orElseThrow().uniqueId());

        // 가운데가 웅크리면(player_command, 1.21.2 부터 player_input 은 웅크림을 바꾸지 않는다) 내리고, 그 위 사람은 그대로 탄 채다
        mid.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_COMMAND, b -> {
            org.domi.furnace.server.net.io.Types.writeVarInt(b, m.entityId()); b.writeByte(0); b.writeByte(0);   // press_shift_key
        });
        server.tick(2);
        mid.sync();
        assertNull(m.vehicle());
        assertTrue(nms(base).passengers().isEmpty());
        assertEquals(List.of(t), m.passengers());
        assertEquals(nms(base).y() + 1.8, m.y(), 1e-6, "탈것 꼭대기에 내린다");
        assertEquals(DismountReason.SNEAK, DismountReason.valueOf(events.get(events.size() - 1).split(" ")[2]));
        assertTrue(check(mid, r -> top.player().leaveVehicle()));
        assertFalse(check(mid, r -> top.player().leaveVehicle()));
    }

    @Test
    void teleportingARiderLandsAtTheDestinationNotTheDismountSpot() {
        TestPlayer rider = join("Rider");
        Player p = nms(rider), b = nms(base);
        double x = b.x() + 6, y = b.y(), z = b.z() + 4;
        // 엔티티 탈것: 내리면서 옮긴 사람을 승객 목록 알림 뒤의 보정이 내린 자리로 되돌리지 않는다
        Mob pig = pig(base, 2);
        assertTrue(check(base, r -> p.startRiding(pig, true)));
        server.tick(2);
        server.execute("tp Rider " + x + " " + y + " " + z);
        server.tick(6);
        rider.sync();
        assertNull(p.vehicle());
        assertEquals(x, p.x(), 1e-6);
        assertEquals(z, p.z(), 1e-6);
        // 플레이어 탈것
        assertTrue(ride(rider, base));
        server.tick(2);
        server.execute("tp Rider " + x + " " + y + " " + z);
        server.tick(6);
        rider.sync();
        assertNull(p.vehicle());
        assertEquals(x, p.x(), 1e-6);
        assertEquals(z, p.z(), 1e-6);
    }

    /** 내림 이벤트에서 옮겼을 때: 탈것까지 지웠으면 옮긴 자리, 탈것이 남았으면 내릴 자리에 선다. */
    @Test
    void movingInTheDismountEventKeepsThePlaceOnlyWhenTheVehicleIsGone() {
        TestPlayer rider = join("Rider");
        Player p = nms(rider), b = nms(base);
        double x = b.x() + 6, y = b.y(), z = b.z() + 4;
        var inside = new java.util.concurrent.atomic.AtomicBoolean();   // 옮기기도 내리기라 이벤트가 겹쳐 온다
        var remove = new java.util.concurrent.atomic.AtomicReference<Mob>();
        server.api().events().subscribe(server.plugin(CounterPlugin.class), EntityDismountEvent.class, e -> {
            if (e.entity().entityId() != p.entityId() || !inside.compareAndSet(false, true)) return;
            rider.player().teleportNow(new Location("minecraft:overworld", x, y, z, 0f, 0f));
            Mob m = remove.get();
            if (m != null) m.discard();
            inside.set(false);
        });
        for (boolean gone : new boolean[] {true, false}) {
            Mob pig = pig(base, 2);
            assertTrue(check(base, r -> p.startRiding(pig, true)));
            server.tick(2);
            remove.set(gone ? pig : null);
            assertTrue(check(base, r -> { p.stopRiding(); return p.vehicle() == null; }));
            server.tick(6);
            rider.sync();
            assertEquals(gone, Math.abs(p.x() - x) < 1e-6 && Math.abs(p.z() - z) < 1e-6);
        }
    }

    @Test
    void cancelledMountLeavesBothAlone() {
        server.api().events().subscribe(server.plugin(CounterPlugin.class), EntityMountEvent.class, e -> e.setCancelled(true));
        TestPlayer rider = join("Rider");
        assertFalse(ride(rider, base));
        assertNull(nms(rider).vehicle());
        assertTrue(nms(base).passengers().isEmpty());
    }

    @Test
    void offThreadChangeIsRefused() {
        TestPlayer rider = join("Rider");
        assertThrows(org.domi.furnace.api.concurrent.ThreadOwnershipException.class, () -> base.player().addPassenger(rider.player()));
        assertTrue(base.player().passengers().isEmpty(), "읽기는 어디서나");
    }

    /** 승객을 태운 채 다른 region 으로: 텔레포트는 거절되고, RETAIN_PASSENGERS 면 묶음째 넘어간다. */
    @Test
    void teleportRefusedWithPassengers_retainCarriesTheWholeStackAcrossRegions() {
        TestPlayer rider = join("Rider");
        Mob pig = pig(base, 1);
        assertTrue(ride(rider, base));
        assertTrue(check(base, r -> pig.startRiding(nms(rider), true)));
        server.tick(1);
        Player b = nms(base), p = nms(rider);
        double x0 = b.x();
        List<String> teleports = new CopyOnWriteArrayList<>();
        server.api().events().subscribe(server.plugin(CounterPlugin.class), org.domi.furnace.api.event.player.PlayerTeleportEvent.class, e -> teleports.add(e.player().name()));
        Location far = new Location("minecraft:overworld", x0 + 3000, b.y(), b.z(), 0f, 0f);
        assertFalse(finish(base.player().teleport(far)));
        assertEquals(List.of(), teleports, "이벤트 없이 거절");
        assertEquals(x0, b.x(), 1e-9);

        Region old = on(base, r -> r);
        assertTrue(finish(base.player().teleport(far, "PLUGIN", Entity.TP_RETAIN_PASSENGERS)));
        arrived(b, x0 + 3000);
        server.tick(5);
        assertEquals(x0 + 3000, b.x(), 1e-6);
        assertSame(b, p.vehicle());
        assertSame(p, pig.vehicle());
        boolean together = check(base, r -> r != old && r.players().containsValue(b) && r.players().containsValue(p) && r.level().entities().contains(pig));
        assertTrue(together, "셋 다 새 region 이 가진다");
        assertEquals(false, server.await(server.internals().world().submitAtChunk(ChunkPos.ofBlock(x0, b.z()),
                r -> r.players().containsValue(p) || r.level().entities().contains(pig))), "옛 region 에는 없다");
        assertOn(base, PLAYER_ON_PLAYER, p.x(), p.y(), p.z());
        assertFalse(pig.isRemoved());
        int ticks = pig.tickCount;
        server.tick(3);
        assertEquals(ticks + 3, pig.tickCount, "새 region 에서 계속 한 번씩 돈다");
    }

    /** EntityTeleportBlockedEvent: 거절을 알리고, 처리기가 데려가게 하거나 승객을 내리면 이어 간다. */
    @Test
    void refusedTeleportIsReportedAndTheListenerCanLetItThrough() {
        TestPlayer rider = join("Rider");
        assertTrue(ride(rider, base));
        List<String> log = new CopyOnWriteArrayList<>();
        String[] mode = {"none"};
        var plugin = server.plugin(CounterPlugin.class);
        server.api().events().subscribe(plugin, org.domi.furnace.api.event.entity.EntityTeleportBlockedEvent.class, e -> {
            log.add("blocked " + e.entity().uniqueId().equals(base.uuid()) + " " + e.to().world());
            if (mode[0].equals("retain")) e.setRetainPassengers(true);
            if (mode[0].equals("eject")) base.player().ejectPassengers();
        });
        server.api().events().subscribe(plugin, org.domi.furnace.api.event.player.PlayerTeleportEvent.class, e -> {
            if (e.player().uniqueId().equals(base.uuid())) log.add("teleport");
        });
        Player b = nms(base), p = nms(rider);
        double x = b.x();
        Location near = new Location("minecraft:overworld", x + 2, b.y(), b.z(), 0f, 0f);
        assertFalse(check(base, r -> base.player().teleportNow(near)));
        assertEquals(List.of("blocked true minecraft:overworld"), log);

        log.clear();
        mode[0] = "retain";
        assertTrue(check(base, r -> base.player().teleportNow(near)));
        arrived(b, x + 2);
        server.tick(2);
        assertEquals(List.of("blocked true minecraft:overworld", "teleport"), log);
        assertEquals(x + 2, b.x(), 1e-6);
        assertSame(b, p.vehicle(), "함께 갔다");

        log.clear();
        mode[0] = "eject";
        assertTrue(check(base, r -> base.player().teleportNow(new Location("minecraft:overworld", x, b.y(), b.z(), 0f, 0f))));
        arrived(b, x);
        server.tick(2);
        assertEquals("blocked true minecraft:overworld", log.get(0));
        assertTrue(log.contains("teleport"));
        assertEquals(x, b.x(), 1e-6);
        assertNull(p.vehicle(), "내려놓고 갔다");
    }

    /** 두 묶음이 떨어진 region 사이를 계속 엇갈려 오가도 묶음은 갈라지지 않고 엔티티는 틱마다 한 번만 돈다. */
    @Test
    void stacksKeepTogetherWhileBouncingBetweenRegions() {
        TestPlayer other = join("Other");
        TestPlayer[] vehicles = {base, other};
        Mob[] pigs = {pig(base, 1), pig(other, 1)};
        Player b = nms(base);
        double y = b.y(), z = b.z();
        double[] xs = {b.x(), b.x() + 3000};
        for (int i = 0; i < 2; i++) {
            Player v = nms(vehicles[i]);
            Mob pig = pigs[i];
            assertTrue(check(vehicles[i], r -> pig.startRiding(v, true)));
        }
        for (int round = 0; round < 12; round++) {
            var moves = new java.util.ArrayList<java.util.concurrent.CompletableFuture<Boolean>>();
            for (int i = 0; i < 2; i++) {
                moves.add(vehicles[i].player().teleport(new Location("minecraft:overworld", xs[(i + round) % 2], y, z, 0f, 0f), "PLUGIN", Entity.TP_RETAIN_PASSENGERS));
            }
            for (var m : moves) assertTrue(finish(m));
            for (int i = 0; i < 2; i++) arrived(nms(vehicles[i]), xs[(i + round) % 2]);
            server.tick(2);
            for (int i = 0; i < 2; i++) {
                Player v = nms(vehicles[i]);
                Mob pig = pigs[i];
                assertEquals(xs[(i + round) % 2], v.x(), 1e-6);
                assertTrue(check(vehicles[i], r -> r.players().containsValue(v) && r.level().entities().contains(pig) && pig.vehicle() == v), "묶음이 같은 region 에: " + round);
                assertEquals(v.x(), pig.x(), 1e-6);
            }
            int t0 = pigs[0].tickCount, t1 = pigs[1].tickCount;
            server.tick(1);
            assertEquals(t0 + 1, pigs[0].tickCount);
            assertEquals(t1 + 1, pigs[1].tickCount);
        }
    }

    /** 멀리 떨어진(다른 region 의) 플레이어를 전역 스레드의 빌림 구간에서 태운다. */
    @Test
    void mountingAcrossRegionsBringsTheRiderOver() {
        TestPlayer rider = join("Rider");
        Player b = nms(base), p = nms(rider);
        assertTrue(finish(rider.player().teleport(new Location("minecraft:overworld", b.x() + 3000, b.y(), b.z(), 0f, 0f))));
        arrived(p, b.x() + 3000);
        server.tick(5);
        assertNotSame(on(base, r -> r), on(rider, r -> r));
        var w = server.internals().world();
        assertTrue(server.onGlobal(() -> {
            try (var access = server.api().scheduler().global().openRegionAccess()) {
                ChunkPos a = b.chunkPos(), c = p.chunkPos();
                assertTrue(org.domi.furnace.server.world.RegionBorrow.claimChunk(w, a.x(), a.z()));
                assertTrue(org.domi.furnace.server.world.RegionBorrow.claimChunk(w, c.x(), c.z()));
                return base.player().addPassenger(rider.player());
            }
        }));
        assertTrue(check(base, r -> r.players().containsValue(p)), "태운 그 자리에서 탈것의 region 으로 왔다");
        server.tick(3);
        assertOn(base, PLAYER_ON_PLAYER, p.x(), p.y(), p.z());
        rider.sync();
        assertTrue(rider.isConnected());
        assertTrue(sees(rider, b.entityId(), p.entityId()));
    }

    @Test
    void deadVehicleDropsItsPassengersWhenItsBodyIsRemoved() {
        TestPlayer rider = join("Rider");
        assertTrue(ride(rider, base));
        server.tick(1);
        base.player().setHealth(0f);
        server.tick(5);
        assertSame(nms(base), nms(rider).vehicle(), "쓰러지는 동안은 타 있다");
        server.tick(25);
        assertNull(nms(rider).vehicle());
        assertTrue(nms(base).passengers().isEmpty());
        assertTrue(rider.isConnected());
    }

    @Test
    void quittingOnEitherSideLeavesTheOtherStanding() {
        TestPlayer rider = join("Rider");
        assertTrue(ride(rider, base));
        Mob pig = pig(base, 1);
        assertTrue(check(base, r -> pig.startRiding(nms(rider), true)));
        server.tick(1);
        Player b = nms(base), p = nms(rider);
        rider.close();
        server.tick(3);
        assertTrue(b.passengers().isEmpty());
        assertNull(pig.vehicle(), "나간 사람 위의 돼지는 남는다");
        assertFalse(pig.isRemoved());
        assertTrue(check(base, r -> r.players().containsValue(b) && !r.players().containsValue(p) && r.level().entities().contains(pig)));

        assertTrue(check(base, r -> pig.startRiding(b, true)));
        TestPlayer second = join("Second");
        assertTrue(ride(second, base));
        server.tick(1);
        base.close();
        server.tick(3);
        assertNull(pig.vehicle());
        assertNull(nms(second).vehicle());
        assertFalse(pig.isRemoved());
        second.sync();
        assertTrue(second.isConnected());
    }

    /**
     * 같은 월드 텔레포트의 결과는 받아들였다는 뜻이고, 위치는 연결 스레드가 보정 패킷을 보낸 다음 틱에 바뀐다. 틱을 직접 돌리는 시험에서는
     * 연결 스레드가 늦으면 정해진 틱 수가 먼저 지나가므로 도착을 기다린다.
     */
    private void arrived(Player p, double x) {
        server.tickUntil(() -> Math.abs(p.x() - x) < 1e-6, p.name() + " at x=" + x);
    }

    private <T> T finish(java.util.concurrent.CompletableFuture<T> f) {
        server.tickUntil(f::isDone, "teleport");
        return server.await(f);
    }
}
