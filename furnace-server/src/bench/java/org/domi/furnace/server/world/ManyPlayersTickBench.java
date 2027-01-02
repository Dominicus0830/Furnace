// 접속자 수백 명의 region 틱 비용(:furnace-server:bench 작업에서만 돈다). 플레이어 틱 길을 고치는 PR 이 진짜 접속자를 느리게 하는지 전후로 견준다
// (docs/compat/plugin-made-player-2026-12-23.md 7장). 청크를 다 부른 뒤 정해진 원을 걷게 해, 재는 구간에는 플레이어 처리·보임·전송만 남긴다.
// region 스레드는 1개라 그 스레드의 ThreadMXBean 차분이 모든 region 틱의 합이다. 소켓 쓰기(이벤트 루프)는 벤치 스레드에서 비우므로 들지 않는다.
package org.domi.furnace.server.world;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.bench.BenchReport;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** 500명 한 판이 몇 분 걸린다(받는 쪽 패킷 비우기) — JUnit 기본 제한 5분을 넘긴다. */
@Timeout(value = 60, unit = TimeUnit.MINUTES)
class ManyPlayersTickBench {

    private static final double Y = -60;
    /** 걷기 속도(블록/틱). */
    private static final double SPEED = 0.2158;
    /** 흩어진 장면에서 한 무리의 사람 수와 무리 사이 거리(블록). */
    private static final int GROUP = 10, GROUP_GAP = 1024;

    /** 틱 사이에 받는 쪽을 비우는 스레드 수. 틱이 도는 동안에는 쉰다. */
    private static final int DRAINERS = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);

    @Test
    void manyPlayers() throws Exception {
        int ticks = Integer.getInteger("furnace.bench.ticks", 400);
        int warm = Integer.getInteger("furnace.bench.warm", 300);
        int view = Integer.getInteger("furnace.bench.view", 5);
        for (String layout : System.getProperty("furnace.bench.layout", "crowd,spread").split(",")) {
            for (String n : System.getProperty("furnace.bench.players", "300,500").split(",")) {
                run(layout.trim(), Integer.parseInt(n.trim()), view, warm, ticks);
            }
        }
    }

    private static void run(String layout, int n, int view, int warm, int ticks) throws Exception {
        boolean crowd = switch (layout) {
            case "crowd" -> true;
            case "spread" -> false;
            default -> throw new IllegalArgumentException("furnace.bench.layout: crowd | spread, not " + layout);
        };
        RegistrySet registries = RegistrySet.load("registries/1.21.10.txt");
        ItemContext.install(new TagRegistries(registries));
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry blocks = BlockRegistry.load("blocks/1.21.10.txt");
        var io = Executors.newSingleThreadExecutor();
        var gen = Executors.newFixedThreadPool(2);
        World w = new World(new SuperflatWorldSource(blocks, 0), new ChunkWorkerPool(2), sched, sched.regionThreadCount(), 16, view, view,
                blocks.directBits(), 7, io, gen);
        w.configurePersistence(Integer.MAX_VALUE, Integer.MAX_VALUE);
        w.setRegistries(blocks, ItemRegistry.load("items/1.21.10.txt"));
        // 플러그인이 만든 플레이어가 있는 상태(하위 클래스가 실림) — 설계 7장 C
        for (int i = 0; i < Integer.getInteger("furnace.bench.driven", 0); i++) {
            Player.detached(w.entityIds().next(), new UUID(1L, i + 1L), "D" + i, java.util.List.of(), "minecraft:overworld");
        }
        var drainers = Executors.newFixedThreadPool(DRAINERS);
        Player[] ps = new Player[n];
        EmbeddedChannel[] chs = new EmbeddedChannel[n];
        double[][] centre = new double[n][2];
        double[] radius = new double[n];
        long[] tid = new long[1];
        for (int i = 0; i < n; i++) {
            // 사람마다 제 원을 돈다: 모인 장면은 반지름 4~40 의 동심원, 흩어진 장면은 무리마다 반지름 4~13
            centre[i][0] = crowd ? 8.5 : (i / GROUP % 8) * GROUP_GAP + 8.5;
            centre[i][1] = crowd ? 8.5 : (i / GROUP / 8) * GROUP_GAP + 8.5;
            radius[i] = 4 + (crowd ? i % 37 : i % GROUP);
            chs[i] = new ConcurrentEmbeddedChannel();
            Player p = ps[i] = new Player(w.entityIds().next(), new UUID(0L, i + 1L), "P" + i, chs[i]);
            p.inventory(new PlayerInventory());
            p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
            double[] at = at(centre[i], radius[i], i, 0);
            p.applyMove(at[0], Y, at[1], 0, 0, true);
            p.publishPosition(at[0], Y, at[1], 0, 0, true);
            w.playerOnline(p);
            w.submitAtChunk(ChunkPos.ofBlock((int) Math.floor(at[0]), (int) Math.floor(at[1])), r -> {
                tid[0] = Thread.currentThread().threadId();
                r.adopt(p);
                return null;
            }).get(30, TimeUnit.SECONDS);
        }
        var mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long[] cpu = new long[ticks], alloc = new long[ticks], player = new long[ticks], visibility = new long[ticks];
        long packets = 0;
        for (int t = 1; t <= warm + ticks; t++) {
            for (int i = 0; i < n; i++) {
                double[] at = at(centre[i], radius[i], i, t);
                float yaw = (t * 3 + i * 17) % 360;
                ps[i].publishPosition(at[0], Y, at[1], yaw, 0, true);
                ps[i].pushMove(at[0], Y, at[1], true);
            }
            long p0 = phase(w, 2), v0 = phase(w, 3);
            long a0 = mx.getThreadAllocatedBytes(tid[0]), c0 = mx.getThreadCpuTime(tid[0]);
            w.tickOnce().get(60, TimeUnit.SECONDS);
            if (t > warm) {
                cpu[t - warm - 1] = mx.getThreadCpuTime(tid[0]) - c0;
                alloc[t - warm - 1] = mx.getThreadAllocatedBytes(tid[0]) - a0;
                player[t - warm - 1] = phase(w, 2) - p0;
                visibility[t - warm - 1] = phase(w, 3) - v0;
            }
            long sent = drainAll(drainers, chs);
            if (t > warm) packets += sent;
        }
        int regions = w.regionizer().regionsSnapshot().size();
        for (Player p : ps) if (p.isDisconnected() || p.kickReason() != null) throw new IllegalStateException(p.name() + " left during the bench: " + p.kickReason());
        Arrays.sort(alloc);
        BenchReport.of("ManyPlayersTickBench").variant(layout + n).scene(layout).put("players", n).put("view", view).put("warm", warm).put("ticks", ticks)
                .put("regions", regions).put("loadedChunks", w.loadedChunkCount()).put("packetsPerTick", packets / (double) ticks)
                .timesNs("cpuTick_", cpu, 0, ticks)
                .timesNs("phasePlayer_", player, 0, ticks).timesNs("phaseVisibility_", visibility, 0, ticks).put("allocBytesPerTick_p50", alloc[ticks / 2]).write();
        Arrays.sort(cpu);
        Arrays.sort(player);
        Arrays.sort(visibility);
        System.out.printf("MANYBENCH %s players=%d regions=%d chunks=%d | CPU/틱 p50=%.3fms p95=%.3fms p99=%.3fms | 플레이어 처리 p50=%.3fms 보임 p50=%.3fms | 할당/틱 p50=%.1fKB | 패킷/틱=%.0f%n", layout, n, regions,
                w.loadedChunkCount(), cpu[ticks / 2] / 1e6, cpu[ticks * 95 / 100] / 1e6, cpu[ticks * 99 / 100] / 1e6, player[ticks / 2] / 1e6,
                visibility[ticks / 2] / 1e6, alloc[ticks / 2] / 1024.0, packets / (double) ticks);
        for (EmbeddedChannel ch : chs) ch.finishAndReleaseAll();
        sched.close();
        w.regionizer().close();
        io.shutdownNow();
        gen.shutdownNow();
        drainers.shutdownNow();
    }

    /** 모든 region 의 그 단계 누적 시간(ns, {@link Region#phaseSum}). 틱 사이에 부른다 — region 이 쉬고 있다. */
    private static long phase(World w, int i) {
        long sum = 0;
        for (Region r : w.regionizer().regionsSnapshot()) sum += r.phaseSum[i];
        return sum;
    }

    /** t 틱째의 자리: 원 둘레를 걷기 속도로. 사람마다 시작 각도가 다르다. */
    private static double[] at(double[] centre, double radius, int i, int t) {
        double a = i * 2.399963 + t * SPEED / radius;
        return new double[] {centre[0] + Math.cos(a) * radius, centre[1] + Math.sin(a) * radius};
    }

    /** 모든 통로를 나눠 비우고 나간 패킷 수를 돌려준다. */
    private static long drainAll(ExecutorService pool, EmbeddedChannel[] chs) throws Exception {
        var parts = new ArrayList<Future<Long>>();
        for (int k = 0; k < DRAINERS; k++) {
            int from = k;
            parts.add(pool.submit(() -> {
                long sent = 0;
                for (int i = from; i < chs.length; i += DRAINERS) sent += drain(chs[i]);
                return sent;
            }));
        }
        long sent = 0;
        for (var f : parts) sent += f.get();
        return sent;
    }

    private static long drain(EmbeddedChannel ch) {
        ch.runPendingTasks();
        long k = 0;
        Object o;
        while ((o = ch.readOutbound()) != null) {
            ReferenceCountUtil.release(o);
            k++;
        }
        return k;
    }
}
