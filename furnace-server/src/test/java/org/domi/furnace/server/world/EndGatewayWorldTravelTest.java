// 엔드 관문 서버 경로(EndGatewayBlock.findArrival): 출구 청크를 비동기로 차례로 올려 walk 하고, 섬·출구 관문을 만든 뒤 원천 관문에
// 기록하고, 도착 칸을 출구 region 스레드에서 정한다. 같은 관문을 동시에 두 번 써도 출구는 하나만 생긴다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.EndGatewayBlockEntity;
import org.domi.furnace.server.block.types.EndGatewayBlock;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EndGatewayWorldTravelTest {

    /** 시험용 엔드: 슈퍼플랫 높이를 쓰되 레벨 키는 엔드(출구 만들기는 엔드에서만). */
    static final DimensionType TEST_END = new DimensionType("minecraft:the_end", "minecraft:the_end", -64, 384, 384,
            false, false, false, false, 1.0, 6000L, false, false, false, NoiseWorldSource.Dimension.END);

    @BeforeAll
    static void items() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private java.util.concurrent.ExecutorService io;
    private World end;

    @AfterEach
    void close() throws InterruptedException {
        if (sched != null) sched.close();
        if (io != null) {
            io.shutdown();
            io.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    private void start() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        io = org.domi.furnace.server.TestServers.ioPool();
        var src = new AnvilWorldSource(tmp, new RegionFileStore(TEST_END.storageDir(tmp)), new AnvilChunkCodec(reg, 0), new SuperflatWorldSource(reg, 0));
        end = new World(TEST_END, src, new org.domi.furnace.server.net.ChunkWorkerPool(1), sched, 1, 4, 1, 2, 2, reg.directBits(), 7, io, io);
        end.configurePersistence(Integer.MAX_VALUE, 100);
        end.worldDir(tmp);
    }

    @Test
    void firstUseBuildsExitAsyncAndBothTravelersShareIt() throws Exception {
        start();
        Pos gw = new Pos(96, 75, 0);
        ChunkPos cp = new ChunkPos(6, 0);
        end.submitAtChunk(cp, r -> r.loadChunk(cp)).get(10, TimeUnit.SECONDS).get(10, TimeUnit.SECONDS);
        var a = new CompletableFuture<Pos>();
        var b = new CompletableFuture<Pos>();
        end.submitAtChunk(cp, r -> {
            var lvl = r.level();
            EndGatewayBlockEntity.placeGatewayPortal(lvl, gw, null, false);
            EndGatewayBlock.findArrival(lvl, gw, (l, t) -> a.complete(t));
            EndGatewayBlock.findArrival(lvl, gw, (l, t) -> b.complete(t));   // 만드는 중 — 기다린다
            return null;
        }).get(10, TimeUnit.SECONDS);
        Pos ta = a.get(60, TimeUnit.SECONDS), tb = b.get(60, TimeUnit.SECONDS);
        assertNotNull(ta);
        assertEquals(ta, tb, "같은 출구");
        // 슈퍼플랫은 모든 청크가 차 있어 1024 에서 안쪽으로 16번(768) 간 청크에 섬(가운데 (768, 75, 0))을 만든다
        Pos exit = end.submitAtChunk(cp, r -> ((EndGatewayBlockEntity) r.level().getBlockEntity(gw)).exitPortal()).get(10, TimeUnit.SECONDS);
        assertNotNull(exit, "원천 관문에 출구가 기록됐다");
        assertEquals(768.0, exit.x(), 7.0);
        assertEquals(85, exit.y());
        ChunkPos ecp = ChunkPos.ofBlock(exit.x(), exit.z());
        var built = end.submitAtChunk(ecp, r -> new Object[] {
                r.level().getBlockState(exit), r.level().getBlockEntity(exit), r.level().getBlockState(new Pos(768, 75, 0))}).get(10, TimeUnit.SECONDS);
        assertTrue(B.is((Integer) built[0], "minecraft:end_gateway"), "출구 관문");
        assertEquals(gw, ((EndGatewayBlockEntity) built[1]).exitPortal(), "출구 관문은 처음 관문으로");
        assertTrue(B.is((Integer) built[2], "minecraft:end_stone"), "섬");
        // 도착: 출구 둘레 5 의 가장 높은 블록(섬 꼭대기 75) 위 칸
        assertEquals(76, ta.y());
        assertTrue(Math.abs(ta.x() - exit.x()) <= 5 && Math.abs(ta.z() - exit.z()) <= 5);

        // 두 번째 사용: 새 관문을 만들지 않고 기록된 출구로
        var c = new CompletableFuture<Pos>();
        end.submitAtChunk(cp, r -> {
            var lvl = r.level();
            EndGatewayBlock.findArrival(lvl, gw, (l, t) -> c.complete(t));
            return null;
        }).get(10, TimeUnit.SECONDS);
        assertEquals(ta, c.get(30, TimeUnit.SECONDS));
    }

    @Test
    void exitGatewayLeadsBack() throws Exception {
        start();
        Pos gw = new Pos(800, 85, 0);
        Pos home = new Pos(96, 75, 0);
        ChunkPos cp = ChunkPos.ofBlock(gw.x(), gw.z());
        end.submitAtChunk(cp, r -> r.loadChunk(cp)).get(10, TimeUnit.SECONDS).get(10, TimeUnit.SECONDS);
        var a = new CompletableFuture<Pos>();
        end.submitAtChunk(cp, r -> {
            var lvl = r.level();
            EndGatewayBlockEntity.placeGatewayPortal(lvl, gw, home, false);
            EndGatewayBlock.findArrival(lvl, gw, (l, t) -> a.complete(t));
            return null;
        }).get(10, TimeUnit.SECONDS);
        Pos t = a.get(30, TimeUnit.SECONDS);
        assertNotNull(t);
        // 슈퍼플랫 꼭대기(풀, -61) 위 — 기반암이 아닌 가장 높은 블록
        assertEquals(-60, t.y());
        assertTrue(Math.abs(t.x() - 96) <= 5 && Math.abs(t.z()) <= 5);
    }

    /** 플레이어가 엔드 관문으로 건널 때 PlayerTeleportEndGatewayEvent(Paper): 처리기가 도착 좌표를 바꾸거나 취소할 수 있다(0 그대로, 1 바꿈, 2 취소). */
    @Test
    void playerGatewayEventCanRedirectOrCancelTheArrival() throws Exception {
        start();
        Pos gw = new Pos(800, 85, 0), home = new Pos(96, 75, 0);
        ChunkPos cp = ChunkPos.ofBlock(gw.x(), gw.z());
        end.submitAtChunk(cp, r -> r.loadChunk(cp)).get(10, TimeUnit.SECONDS).get(10, TimeUnit.SECONDS);
        int[] mode = {0};
        Pos[] seenGateway = {null};
        org.domi.furnace.server.entity.Player[] here = {null};
        end.levelServices(new org.domi.furnace.server.block.LevelServices.Delegating(end.levelServices()) {
            @Override public PlayerRoster.Level playerIndex() { return null; }
            @Override public void forEachPlayer(java.util.function.Consumer<org.domi.furnace.server.entity.Player> c) { if (here[0] != null) c.accept(here[0]); }
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public TeleportTarget playerTeleportEndGateway(org.domi.furnace.server.entity.Player p, TeleportTarget to, Pos gateway) {
                        seenGateway[0] = gateway;
                        return mode[0] == 2 ? null : mode[0] == 1 ? new TeleportTarget(to.dimension(), 5.5, to.y(), 6.5, 33.0F, 4.0F) : to;
                    }
                };
            }
        });
        for (int m = 0; m < 3; m++) {
            mode[0] = m;
            var p = new org.domi.furnace.server.entity.Player(end.entityIds().next(), java.util.UUID.randomUUID(), "P" + m, new org.domi.furnace.server.ConcurrentEmbeddedChannel());
            p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
            p.applyMove(gw.x() + 0.5, gw.y(), gw.z() + 0.5, 0, 0, true);
            p.publishPosition(gw.x() + 0.5, gw.y(), gw.z() + 0.5, 0, 0, true);
            p.teleporter(t -> p.applyMove(t[0], t[1], t[2], (float) t[3], (float) t[4], true));
            end.submitAtChunk(cp, r -> {
                r.level().setBlock(gw, B.id("minecraft:air"), 3);   // 앞 차례의 쿨다운을 지운다
                EndGatewayBlockEntity.placeGatewayPortal(r.level(), gw, home, false);
                r.adopt(p);
                here[0] = p;
                var g = (EndGatewayBlockEntity) r.level().getBlockEntity(gw);
                g.tick(r.level());
                assertTrue(g.isCoolingDown(), "보내면 쿨다운");
                return null;
            }).get(10, TimeUnit.SECONDS);
            long end0 = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            while (System.nanoTime() < end0 && seenGateway[0] == null) Thread.sleep(20);
            long end1 = System.nanoTime() + TimeUnit.SECONDS.toNanos(m == 2 ? 1 : 30);   // 도착(teleportTo)이 끝날 때까지(취소는 안 움직이므로 잠깐만)
            while (System.nanoTime() < end1 && (m == 2 || p.x() == gw.x() + 0.5)) Thread.sleep(20);
            assertEquals(gw, seenGateway[0], "관문 칸을 싣는다");
            if (m == 1) {
                assertEquals(5.5, p.x(), 1e-9, "처리기가 바꾼 도착 좌표");
                assertEquals(6.5, p.z(), 1e-9);
            } else if (m == 2) {
                assertEquals(gw.x() + 0.5, p.x(), 1e-9, "취소하면 옮기지 않는다");
                assertEquals(0, p.portalCooldown, "취소하면 재사용 대기도 없다");
                int left = end.submitAtChunk(cp, r -> ((EndGatewayBlockEntity) r.level().getBlockEntity(gw)).teleportCooldown()).get(10, TimeUnit.SECONDS);
                assertTrue(left > EndGatewayBlockEntity.COOLDOWN_TIME, "취소하면 쿨다운 100 이 남는다: " + left);
            } else {
                assertTrue(Math.abs(p.x() - 96.5) <= 5.0, "그대로면 출구 근처: " + p.x());
                assertEquals(org.domi.furnace.server.entity.Player.DIMENSION_CHANGING_DELAY, p.portalCooldown);
            }
            seenGateway[0] = null;
        }
    }

    /** 엔티티: 듣는 처리기가 없으면 곧바로 떠나고, 있으면 출구를 정한 뒤 물어 바꾼 좌표로 가거나(1) 그대로 남는다(2 — 관문 쿨다운 100). */
    @Test
    void entityGatewayEventCanRedirectOrCancel() throws Exception {
        start();
        Pos gw = new Pos(800, 85, 0), home = new Pos(96, 75, 0);
        ChunkPos cp = ChunkPos.ofBlock(gw.x(), gw.z());
        end.submitAtChunk(cp, r -> r.loadChunk(cp)).get(10, TimeUnit.SECONDS).get(10, TimeUnit.SECONDS);
        int[] mode = {0};
        end.levelServices(new org.domi.furnace.server.block.LevelServices.Delegating(end.levelServices()) {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public boolean listensEntityTeleportEndGateway() { return mode[0] != 0; }
                    @Override public TeleportTarget entityTeleportEndGateway(org.domi.furnace.server.entity.Entity e, TeleportTarget to, Pos gateway) {
                        assertEquals(gw, gateway);
                        return mode[0] == 2 ? null : new TeleportTarget(to.dimension(), 5.5, to.y(), 6.5, 33.0F, 4.0F);
                    }
                };
            }
        });
        end.startTicking();
        for (int m = 0; m < 3; m++) {
            mode[0] = m;
            var pig = end.submitAtChunk(cp, r -> {
                r.level().setBlock(gw, B.id("minecraft:air"), 3);   // 앞 차례의 쿨다운을 지운다
                EndGatewayBlockEntity.placeGatewayPortal(r.level(), gw, home, false);
                var g = (EndGatewayBlockEntity) r.level().getBlockEntity(gw);
                var e = new org.domi.furnace.server.entity.Pig(r.level(), r.level().nextEntityId());
                e.goalSelector().removeAllGoals(x -> true);
                e.moveTo(gw.x() + 0.5, gw.y(), gw.z() + 0.5, 30.0F, 0.0F);
                e.setNoGravity(true);
                r.level().addFreshEntity(e);
                g.tick(r.level());
                return e;
            }).get(10, TimeUnit.SECONDS);
            if (m == 2) {
                long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
                int left = 0;
                while (left <= EndGatewayBlockEntity.COOLDOWN_TIME && System.nanoTime() < until) {
                    Thread.sleep(20);
                    left = end.submitAtChunk(cp, r -> ((EndGatewayBlockEntity) r.level().getBlockEntity(gw)).teleportCooldown()).get(10, TimeUnit.SECONDS);
                }
                assertTrue(left > EndGatewayBlockEntity.COOLDOWN_TIME, "취소하면 쿨다운 100 이 남는다: " + left);
                assertFalse(pig.isRemoved());
                assertFalse(pig.isOnPortalCooldown());
                continue;
            }
            ChunkPos to = m == 1 ? new ChunkPos(0, 0) : new ChunkPos(6, 0);
            org.domi.furnace.server.entity.Entity made = null;
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            while (made == null && System.nanoTime() < until) {
                Thread.sleep(20);
                made = end.submitAtChunk(to, r -> r.level().entities().get(pig.uuid())).get(10, TimeUnit.SECONDS);
            }
            assertNotNull(made, "출구 region 에 도착: " + m);
            assertTrue(pig.isRemoved());
            assertEquals(30.0F, made.yRot(), 1e-6, "회전은 그대로(이벤트의 회전도 쓰지 않는다)");
            assertTrue(made.isOnPortalCooldown());
            if (m == 1) {
                assertEquals(5.5, made.x(), 1e-9);
                assertEquals(6.5, made.z(), 1e-9);
            } else {
                assertTrue(Math.abs(made.x() - 96.5) <= 5.0);
            }
        }
    }
}
