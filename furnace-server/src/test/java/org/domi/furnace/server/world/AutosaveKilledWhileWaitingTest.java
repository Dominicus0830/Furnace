// 저장 줄이 밀려 자동 저장이 기다리는(AutosavePace.QUEUE) 동안 서버가 강제로 꺼져도: 디스크에는 청크마다 앞 저장본이나 이번 저장본이 통째로 있고,
// 못 쓴 청크를 저장했다고 치지 않으며, 꺼지지 않으면 기다린 청크까지 마지막 내용으로 저장된다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AutosaveKilledWhileWaitingTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final int Y = -50;
    private static final int OLD = B.defaultState("stone"), NEW = B.defaultState("dirt"), LAST = B.defaultState("glass");

    /** 붙잡으면 새 일을 시작하지 않고 모아 둔다 — 디스크가 멈춘 것처럼. 일 하나 = 레인 하나를 비우는 일. */
    private static final class HeldIo extends AbstractExecutorService {
        final ExecutorService real = Executors.newFixedThreadPool(2);
        final ArrayDeque<Runnable> held = new ArrayDeque<>();
        private boolean hold;

        @Override public synchronized void execute(Runnable r) { if (hold) held.add(r); else real.execute(r); }
        synchronized void hold() { hold = true; }
        synchronized void release() { hold = false; while (!held.isEmpty()) real.execute(held.poll()); }
        @Override public void shutdown() { real.shutdown(); }
        @Override public List<Runnable> shutdownNow() { return real.shutdownNow(); }
        @Override public boolean isShutdown() { return real.isShutdown(); }
        @Override public boolean isTerminated() { return real.isTerminated(); }
        @Override public boolean awaitTermination(long t, TimeUnit u) throws InterruptedException { return real.awaitTermination(t, u); }
    }

    private World w;

    private <T> T onRegion(java.util.function.Function<Region, T> f) throws Exception {
        return w.submitAtChunk(new ChunkPos(0, 0), f::apply).get(60, TimeUnit.SECONDS);
    }

    private static void put(Region r, ChunkPos cp, int state) {
        r.level().setBlock(new Pos(cp.x() * 16 + 1, Y, cp.z() * 16 + 1), state, 3);
    }

    /** 강제로 꺼진 순간의 디스크를 베껴 새로 켠 것처럼 읽는다. */
    private static Map<ChunkPos, Integer> afterKill(Path world, Path copy, List<ChunkPos> all) throws Exception {
        Files.createDirectories(copy.resolve("region"));
        try (var s = Files.list(world.resolve("region"))) {
            for (Path p : s.toList()) Files.copy(p, copy.resolve("region").resolve(p.getFileName().toString()));
        }
        RegionFileStore store = new RegionFileStore(copy);
        var src = new AnvilWorldSource(copy, store, new AnvilChunkCodec(REG, 0), new SuperflatWorldSource(REG, 0));
        Map<ChunkPos, Integer> out = new HashMap<>();
        for (ChunkPos cp : all) {
            assertNotNull(store.readChunk(cp.x(), cp.z()), cp + " 이 사라졌다");
            out.put(cp, src.generate(cp.x(), cp.z()).getBlock(1, Y, 1));
        }
        store.closeAll();
        return out;
    }

    @Test
    void killedWhileAutosaveWaits_losesNothingItClaimedAndMixesNothing(@TempDir Path tmp) throws Exception {
        Path dir = tmp.resolve("world");
        Files.createDirectories(dir);
        RegionFileStore store = new RegionFileStore(dir);
        var io = new HeldIo();
        var sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        w = new World(new AnvilWorldSource(dir, store, new AnvilChunkCodec(REG, 0), new SuperflatWorldSource(REG, 0)),
                new ChunkWorkerPool(1), sched, 1, 16, 2, 2, REG.directBits(), 7, io);
        w.configurePersistence(1_000_000, 1_000_000);
        List<ChunkPos> all = new ArrayList<>();
        for (int x = -8; x < 8; x++) for (int z = -8; z < 8; z++) all.add(new ChunkPos(x, z));   // 네 파일에 걸친 256개
        for (ChunkPos cp : all) w.awaitChunk(cp);
        onRegion(r -> { for (ChunkPos cp : all) put(r, cp, OLD); return null; });
        assertEquals(0, w.flushAllDrained(TimeUnit.SECONDS.toNanos(60)));
        w.ioBarrier().get(60, TimeUnit.SECONDS);

        // 디스크가 멈춘 채 자동 저장이 시작된다
        io.hold();
        w.configurePersistence(3, 1_000_000);
        onRegion(r -> {
            for (ChunkPos cp : all) put(r, cp, NEW);
            for (int i = 0; i < 2000 && w.queuedWrites() < AutosavePace.QUEUE; i++) r.tick();
            r.tick();
            return null;
        });
        List<ChunkPos> waiting = onRegion(r -> all.stream().filter(cp -> w.loadedChunk(cp.x(), cp.z()).dirty()).toList());
        assertTrue(w.queuedWrites() >= AutosavePace.QUEUE, "저장 줄이 찼다");
        assertTrue(waiting.size() > 50, "기다리는 청크가 남아 있다: " + waiting.size());
        assertTrue(onRegion(Region::dirtyChunkCount) >= waiting.size(), "기다리는 청크는 저장할 것으로 남아 있다");

        // 지금 꺼지면: 모두 앞 저장본 그대로
        afterKill(dir, tmp.resolve("kill1"), all).forEach((cp, s) -> assertEquals(OLD, s, cp + " 은 아직 안 썼다"));

        // 레인 일부만 쓰고 꺼지면: 앞 것 아니면 이번 것, 기다리던 청크는 앞 것
        // 맨 앞의 일은 지도·습격 파일이거나 청크가 아직 안 든 레인일 수 있다 — 청크가 하나라도 써질 때까지 하나씩 돌린다
        Map<ChunkPos, Integer> partly = Map.of();
        int ran = 0;
        for (; !partly.containsValue(NEW); ran++) {
            Runnable lane = io.held.poll();
            assertNotNull(lane, "쓴 청크가 없다");
            lane.run();
            partly = afterKill(dir, tmp.resolve("killed" + ran), all);
        }
        Map<ChunkPos, Integer> written = partly;
        assertTrue(written.containsValue(OLD), "아직 안 쓴 청크가 있다");
        partly.forEach((cp, s) -> assertTrue(s == OLD || s == NEW, cp + " 에 다른 내용"));
        for (ChunkPos cp : waiting) assertEquals(OLD, partly.get(cp), cp + " 은 기다리는 중이었다");

        // 꺼지지 않으면: 줄에 선 청크와 기다리던 청크를 또 고쳐도 마지막 내용으로 끝난다(앞 저장본이 나중 것을 덮지 않는다)
        ChunkPos queued = all.stream().filter(cp -> !waiting.contains(cp) && written.get(cp) == OLD).findFirst().orElse(all.get(0));
        ChunkPos late = waiting.get(waiting.size() - 1);
        onRegion(r -> { put(r, queued, LAST); put(r, late, LAST); return null; });
        io.release();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (onRegion(r -> { r.tick(); return r.dirtyChunkCount(); }) > 0) {
            assertTrue(System.nanoTime() < end, "자동 저장이 끝나지 않는다");
            Thread.sleep(5);
        }
        w.ioBarrier().get(60, TimeUnit.SECONDS);
        afterKill(dir, tmp.resolve("done"), all).forEach((cp, s) ->
                assertEquals(cp.equals(queued) || cp.equals(late) ? LAST : NEW, s, cp.toString()));

        io.shutdown();
        assertTrue(io.awaitTermination(30, TimeUnit.SECONDS));
        store.closeAll();
        sched.close();
    }

    /** 힙이 많이 차 자동 저장을 천천히 할 때도 상자가 있는 청크는 먼저, 제 속도로 저장된다. */
    @Test
    void chunksWithContainersAreSavedFirst(@TempDir Path dir) throws Exception {
        RegionFileStore store = new RegionFileStore(dir);
        var io = new HeldIo();
        var sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        w = new World(new AnvilWorldSource(dir, store, new AnvilChunkCodec(REG, 0), new SuperflatWorldSource(REG, 0)),
                new ChunkWorkerPool(1), sched, 1, 16, 2, 2, REG.directBits(), 7, io);
        w.configurePersistence(1_000_000, 1_000_000);
        List<ChunkPos> all = new ArrayList<>(), chests = new ArrayList<>();
        for (int x = -6; x < 6; x++) for (int z = -6; z < 6; z++) all.add(new ChunkPos(x, z));
        for (ChunkPos cp : all) w.awaitChunk(cp);
        for (int i = 0; i < all.size(); i += 12) chests.add(all.get(i));
        onRegion(r -> {
            for (ChunkPos cp : all) put(r, cp, NEW);
            for (ChunkPos cp : chests) {
                r.level().setBlock(new Pos(cp.x() * 16 + 3, Y + 1, cp.z() * 16 + 3), B.defaultState("chest"), 2);
            }
            return null;
        });
        org.domi.furnace.server.maintenance.MemoryWatch.filling(true);
        try {
            w.configurePersistence(3, 1_000_000);
            boolean done = false;
            for (int i = 0; i < 2000 && !done; i++) {
                done = onRegion(r -> {
                    r.tick();
                    boolean chestLeft = chests.stream().anyMatch(cp -> w.loadedChunk(cp.x(), cp.z()).dirty());
                    long other = all.stream().filter(cp -> !chests.contains(cp) && !w.loadedChunk(cp.x(), cp.z()).dirty()).count();
                    if (chestLeft) assertEquals(0, other, "상자 청크가 남았는데 다른 청크를 저장했다");
                    return !chestLeft;
                });
            }
            assertTrue(done, "상자 청크가 저장되지 않는다");
        } finally {
            org.domi.furnace.server.maintenance.MemoryWatch.filling(false);
        }
        w.ioBarrier().get(60, TimeUnit.SECONDS);
        io.shutdown();
        assertTrue(io.awaitTermination(30, TimeUnit.SECONDS));
        store.closeAll();
        sched.close();
    }
}
