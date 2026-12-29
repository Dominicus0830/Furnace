// region 파일(32x32 청크) 단위 직렬 IO 레인. 같은 .mca 의 save/load 는 제출 순서(FIFO)대로, 다른 파일끼리는 병렬로.
// 단 청크를 불러오는 읽기(readLane)는 그 청크에 밀린 저장이 없으면 다른 청크의 밀린 저장을 앞지른다 — 저장 수백 개가 밀려도 플레이어 앞 청크가 늦지 않게.
// 스레드를 새로 만들지 않고 바탕 풀(ioPool) 위에 레인마다 한 번에 하나의 drain 작업만 올린다 — 풀을 닫고 기다리는 종료 경로가 그대로 레인도 비운다.
package org.domi.furnace.server.world.anvil;

import org.domi.furnace.server.i18n.Lang;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

public final class IoLanes {

    private final Lane[] lanes;
    private final Executor backing;

    public IoLanes(Executor backing, int laneCount) {
        if (laneCount <= 0) throw new IllegalArgumentException("laneCount " + laneCount);
        this.backing = backing;
        this.lanes = new Lane[laneCount];
        for (int i = 0; i < laneCount; i++) lanes[i] = new Lane();
    }

    /** 그 청크가 든 region 파일의 레인. 같은 파일 → 같은 레인. */
    public Executor lane(int chunkX, int chunkZ) {
        return lanes[index(chunkX >> 5, chunkZ >> 5)];
    }

    /** 그 청크 하나만 쓰는 작업의 레인. 순서는 {@link #lane} 과 같고, 어느 청크를 쓰는지 적어 두어 다른 청크 읽기가 앞지를 수 있다. */
    public Executor writeLane(int chunkX, int chunkZ) {
        Lane l = lanes[index(chunkX >> 5, chunkZ >> 5)];
        Long key = key(chunkX, chunkZ);
        return task -> l.submit(task, key, false);
    }

    /**
     * 그 청크만 읽는 작업의 레인. 그 청크를 쓰는 작업({@link #writeLane})이나 무엇을 하는지 모르는 작업({@link #lane}, 기준점)이 앞에 밀려 있으면
     * 그 뒤에 서고, 아니면 밀린 작업들 앞(먼저 온 읽기 뒤)에 선다.
     */
    public Executor readLane(int chunkX, int chunkZ) {
        Lane l = lanes[index(chunkX >> 5, chunkZ >> 5)];
        Long key = key(chunkX, chunkZ);
        return task -> l.submit(task, key, true);
    }

    private static Long key(int chunkX, int chunkZ) { return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL; }

    /** 지금까지 넣은 모든 작업이 끝나면 완료(레인마다 FIFO 라 끝에 넣은 빈 작업이 돌면 앞 작업은 다 끝났다). 월드 내리기용. */
    public java.util.concurrent.CompletableFuture<Void> barrier() {
        java.util.concurrent.CompletableFuture<?>[] fs = new java.util.concurrent.CompletableFuture<?>[lanes.length];
        for (int i = 0; i < lanes.length; i++) fs[i] = java.util.concurrent.CompletableFuture.runAsync(() -> { }, lanes[i]);
        return java.util.concurrent.CompletableFuture.allOf(fs);
    }

    /** 레인 수. */
    public int laneCount() { return lanes.length; }

    /** 그 region 파일(r.rx.rz.mca)이 쓰는 레인 번호(0..laneCount-1). 같은 좌표의 region·entities·poi 파일은 같은 레인이다. */
    public int laneOfRegion(int regionX, int regionZ) { return index(regionX, regionZ); }

    /**
     * 레인마다 marker.apply(레인 번호) 를 맨 뒤에 넣는다. 레인이 FIFO 라 marker 는 지금까지 넣은 그 레인의 작업 뒤, 이후 넣는 작업 앞에 돈다
     * (백업 기준점 — 그 레인 파일들의 "이 시점" 을 정한다). 모든 marker 가 끝나면 완료.
     */
    public java.util.concurrent.CompletableFuture<Void> markers(java.util.function.IntFunction<Runnable> marker) {
        java.util.concurrent.CompletableFuture<?>[] fs = new java.util.concurrent.CompletableFuture<?>[lanes.length];
        for (int i = 0; i < lanes.length; i++) fs[i] = java.util.concurrent.CompletableFuture.runAsync(marker.apply(i), lanes[i]);
        return java.util.concurrent.CompletableFuture.allOf(fs);
    }

    /** 레인 대기열(아직 시작 안 한 작업) 길이 중 가장 긴 것 — region 쪽 저장 역압 기준. */
    public int maxBacklog() {
        int m = 0;
        for (Lane l : lanes) m = Math.max(m, l.pending);
        return m;
    }

    /** 그 청크 파일 레인의 대기열 길이. */
    public int backlog(int chunkX, int chunkZ) { return lanes[index(chunkX >> 5, chunkZ >> 5)].pending; }

    /** 모든 레인의 대기열 길이 합. */
    public int totalBacklog() {
        int n = 0;
        for (Lane l : lanes) n += l.pending;
        return n;
    }

    /** 모든 레인에서 순서를 기다리는 저장 등의 수(앞지르는 읽기는 뺀다) — 저장본이 그만큼 메모리에 살아 있다. */
    public int queuedWrites() {
        int n = 0;
        for (Lane l : lanes) n += l.queued;
        return n;
    }

    /** 지금까지 끝낸 작업 수 — 저장을 기다리는 쪽이 레인이 나아가고 있는지 본다. */
    public long finished() {
        long n = 0;
        for (Lane l : lanes) n += l.finished;
        return n;
    }

    /** 지금까지 본 레인 대기열 최대 길이·작업 최대 대기 시간(ns). 읽으면 0 으로 되돌린다(주기 로그용). */
    public long[] drainStats() {
        long q = 0, w = 0;
        for (Lane l : lanes) {
            synchronized (l) {
                q = Math.max(q, l.peakPending);
                w = Math.max(w, l.peakWaitNanos);
                l.peakPending = 0;
                l.peakWaitNanos = 0;
            }
        }
        return new long[]{q, w};
    }

    int index(int regionX, int regionZ) {
        long k = ((long) regionX << 32) | (regionZ & 0xFFFFFFFFL);
        k ^= k >>> 33;
        k *= 0xff51afd7ed558ccdL;
        k ^= k >>> 33;
        return (int) Math.floorMod(k, (long) lanes.length);
    }

    /** key: 다루는 청크(모르면 null). write: 끝나면 그 청크의 밀린 저장 수를 줄인다. */
    private record Task(Runnable run, Long key, boolean write, long enqueuedAt) {}

    private final class Lane implements Executor, Runnable {
        static {   // catch 의 예외 종류를 미리 찾아 둔다(SafeLog.probe)
            try { throw org.domi.furnace.server.SafeLog.probe(); } catch (RejectedExecutionException | OutOfMemoryError ignored) { }
            try { throw org.domi.furnace.server.SafeLog.probe(); } catch (Throwable ignored) { }
        }

        private final ArrayDeque<Task> queue = new ArrayDeque<>();
        /** 앞지르는 읽기(먼저 돈다). */
        private final ArrayDeque<Task> reads = new ArrayDeque<>();
        /** 청크마다 아직 안 끝난 저장 수, 무엇을 하는지 모르는 안 끝난 작업 수. */
        private final HashMap<Long, Integer> writing = new HashMap<>();
        private int unknown;
        private volatile int pending;          // 대기열 길이(다른 스레드가 잠금 없이 읽는다)
        private volatile int queued;           // 그중 앞지르는 읽기를 뺀 길이
        private volatile long finished;       // 끝낸 작업 수(쓰는 것은 도는 drain 하나)
        private int peakPending;
        private long peakWaitNanos;
        private boolean active;   // drain 이 바탕 풀에 올라가 있거나 도는 중
        private boolean draining; // drain 이 도는 중(풀에 올린 뒤 메모리 부족으로 던졌으면 같은 레인이 두 번 불릴 수 있다)

        @Override
        public void execute(Runnable task) { submit(task, null, false); }

        void submit(Runnable task, Long key, boolean read) {
            synchronized (this) {
                Task t = new Task(task, key, !read, System.nanoTime());
                if (read && unknown == 0 && !writing.containsKey(key)) {
                    reads.add(t);
                } else {
                    // 표시를 먼저 — 메모리가 모자라 도중에 던지면 표시만 남는다(그 청크 읽기가 앞지르지 않을 뿐). 거꾸로면 표시 없는 저장을 읽기가 앞지른다
                    if (key == null) unknown++;
                    else if (!read) writing.merge(key, 1, Integer::sum);
                    queue.add(t);
                }
                queued = queue.size();
                pending = queue.size() + reads.size();
                if (pending > peakPending) peakPending = pending;
                if (active) return;
                active = true;
            }
            try {
                backing.execute(this);
            } catch (RejectedExecutionException | OutOfMemoryError e) {
                // 바탕 풀이 닫힌 뒤(종료 중)이거나 풀에 올릴 메모리도 없다 — 호출 스레드에서 그대로 비운다(active 인 채 두면 레인이 영영 멈춘다).
                // 순서는 여전히 FIFO.
                run();
            }
        }

        @Override
        public void run() {
            synchronized (this) {
                if (draining) return;
                draining = true;
            }
            while (true) {
                try {
                    drain();
                    return;
                } catch (Throwable e) {
                    // 메모리가 모자라 drain 이 밖으로 던졌다 — 그냥 나가면 레인이 도는 중으로 남아 다시는 돌지 않는다
                }
            }
        }

        private void drain() {
            Task done = null;
            while (true) {
                Task t;
                synchronized (this) {
                    if (done != null) {
                        finished++;
                        if (done.key == null) unknown--;
                        else if (done.write) writing.compute(done.key, (k, n) -> n == null || n == 1 ? null : n - 1);
                    }
                    t = reads.poll();
                    if (t == null) t = queue.poll();
                    if (t == null) { active = draining = false; return; }
                    long wait = System.nanoTime() - t.enqueuedAt;
                    if (wait > peakWaitNanos) peakWaitNanos = wait;
                    queued = queue.size();
                    pending = queue.size() + reads.size();
                }
                done = t;
                try {
                    t.run.run();
                } catch (Throwable e) {
                    try {
                        org.slf4j.LoggerFactory.getLogger(IoLanes.class).error(Lang.t("io.lane-task-failed"), e);
                    } catch (Throwable ignored) {
                        // 기록할 메모리도 없다 — 여기서 나가면 레인이 멈춘다
                    }
                }
            }
        }
    }
}
