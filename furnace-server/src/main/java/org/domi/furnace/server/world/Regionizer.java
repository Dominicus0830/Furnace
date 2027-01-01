// 동적 region(Folia ThreadedRegionizer 방식): 청크를 구역(2^shift 청크 정사각형)으로 묶고, 반경 안의 구역을 가진 region 은 합친다.
// 멀어지면(죽은 구역이 늘면) 연결 성분으로 나눈다. region 마다 다음 틱 시각을 갖고 작업 스레드 풀(SharedScheduler)이 가장 이른 region 부터 돈다.
// 풀은 잠금 없이 headDue(큐 머리 마감)만 읽고, 꺼내기(tryTake)·끝내기(finishTick)는 이 차원 잠금 안에서 한다.
// 구조 변경(구역 추가·제거, 합치기·나누기, 틱 시작·끝)은 한 잠금 아래에서만. 합치기·나누기는 region 이 쉬는 동안(틱 사이)만 한다.
// 설계: docs/superpowers/specs/2026-10-17-dynamic-regionizer.md
package org.domi.furnace.server.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.SafeLog;

public final class Regionizer {

    private static final Logger log = LoggerFactory.getLogger(Regionizer.class);

    static {   // catch 의 예외 종류를 미리 찾아 둔다(SafeLog.probe)
        try { throw SafeLog.probe(); } catch (Throwable ignored) { }
    }

    /** 죽은 구역이 있으면 이 틱마다 한 번 나누기를 다시 계산한다. */
    private static final int RECALC_INTERVAL_TICKS = 20;
    /**
     * 구역은 이만큼 계속 비어 있어야 지운다. 막 생긴 구역(다리 구역에 보낸 작업이 아직 안 돈 상태 등)을 바로 지우면
     * 합치기 → 나누기 → 다시 합치기가 끝없이 돈다.
     */
    private static final long SECTION_DEAD_GRACE_NANOS = 1_000_000_000L;

    private final World world;
    private final int shift;
    private final int radius;
    /** region 틱 주기. /tick rate 가 바꾼다. */
    private volatile long tickNanos;

    final ReentrantLock lock = new ReentrantLock();
    /**
     * 작업 길 잠금(A03-02): 작업 보내기(주인 읽기 + 그 큐에 넣기)는 읽기, 구역 주인 바꾸기(흡수·나누기·없애기)와 옛 큐 옮기기는 쓰기로 쥔다.
     * 그래서 주인이 바뀐 것을 본 생산자의 새 작업은 언제나 옮겨진 옛 작업 뒤에 선다(같은 스레드가 같은 청크에 보낸 작업의 순서가 지켜진다).
     * 순서: 쓰기는 늘 {@link #lock} 안에서만 잡는다. 읽기를 쥔 채로는 다른 잠금을 잡지 않는다(교착 없음).
     */
    private final java.util.concurrent.locks.ReentrantReadWriteLock route = new java.util.concurrent.locks.ReentrantReadWriteLock();
    /** 빌림(RegionBorrow): region 이 틱을 마치거나 흡수될 때 기다리는 빌리는 스레드를 깨운다. borrowWaiters 는 잠금 안. */
    private final java.util.concurrent.locks.Condition borrowable = lock.newCondition();
    private int borrowWaiters;
    /** 구역 키 → 구역. 쓰기는 잠금 안, 읽기(주인 조회)는 어디서나. */
    private final LongTable<Section> sections = new LongTable<>();
    /** 살아 있는 region(잠금 안). */
    private final Set<Region> regions = new LinkedHashSet<>();
    /** 틱 대기열(잠금 안, 지연 삭제 — 꺼낼 때 상태를 다시 본다). */
    private final PriorityQueue<Region> queue = new PriorityQueue<>((a, b) -> compareDue(a.nextTickNanos, b.nextTickNanos));   // nanoTime 오버플로에 안전한 차이 비교
    /** 작업 스레드 풀. 서버 전체 공유(S4, 기본) 또는 차원마다 하나(ownsPool, shared-region-pool=false). */
    private final SharedScheduler pool;
    private final boolean ownsPool;
    /** 큐 머리의 마감(비면 Long.MAX_VALUE). 쓰기는 잠금 안(publishHead), 읽기는 어디서나 — 힌트일 뿐 결정은 tryTake 가 다시 한다. */
    private volatile long headDue = Long.MAX_VALUE;
    /** 큐 머리를 마지막에 돌린 워커(힌트, publishHead 가 함께 쓴다) — 깨울 때 이 워커를 먼저 고른다. */
    private volatile Thread headHome;
    /**
     * 틱을 끝내는 워커가 잠금을 쥐고 정리하는 중(잠금 안에서만). 이 워커는 잠금을 놓자마자 스스로 다시 고르므로 그동안 새 머리를 다른 워커에게
     * 알리지 않는다 — 알리면 깨어난 워커와 다투다 region 이 틱마다 다른 코어로 옮겨 다닌다. 다른 region 을 꺼내면 tryTake 가 남은 머리를 알린다.
     */
    private boolean finishing;
    /** 머리보다 이만큼(ns)까지 늦은 마감이면 자기가 돌리던 region 을 먼저 꺼낸다 — 같은 때 마감인 region 들을 저마다 돌리던 워커가 맡게. */
    static final long HOME_SLACK = 1_000_000L;
    /** 자기 region 을 찾아볼 큐 항목 수 상한(잠금 안에서 훑는다). */
    private static final int HOME_SCAN = 64;
    /** close 뒤 참: tryTake 는 null, schedule 은 넣지 않는다. */
    private volatile boolean closed;

    /** 닫혔는가 — 넣은 작업이 더는 돌지 않는다. */
    public boolean isClosed() { return closed; }
    /** 거짓이면 region 틱은 작업만 처리하고 게임 틱은 건너뛴다(서버가 다 준비되기 전·테스트). */
    private volatile boolean gameTicks;
    private int nextId;

    // ------------------------------------------------------------------ 관측(워치독·/furnace 명령 — 동작에 영향 없음)
    /** 지금 틱 중인 region → 틱 시작 시각(nanoTime). tryTake 가 넣고 finishTick 이 뺀다. 읽기는 잠금 없이. */
    private final ConcurrentHashMap<Region, Long> running = new ConcurrentHashMap<>();
    /** 최근 region 틱 소요 시간(ns) 분포(잠금 없이 기록). */
    private final org.domi.furnace.server.sched.TickTimeRing tickRing = new org.domi.furnace.server.sched.TickTimeRing(512);
    /** 이 차원 region 틱 전부의 시간 창별 소요 시간(/mspt). */
    private final org.domi.furnace.server.sched.TickWindows tickWindows = new org.domi.furnace.server.sched.TickWindows();

    // ------------------------------------------------------------------ 스케줄 계측(동작에 영향 없음)
    /** 지금 틱 중인 region 수(= 바쁜 워커 수)와 그 최대. */
    private final java.util.concurrent.atomic.AtomicInteger activeTicks = new java.util.concurrent.atomic.AtomicInteger();
    private volatile int peakActiveTicks;
    /** 꺼낸 틱 수, 큐 지연 합·최대(ns), 지연 분포(2의 거듭제곱 µs 칸: 0=<1µs, i=[2^(i-1),2^i)µs). 잠금 안에서만. */
    private long schedTicks, schedDelaySum, schedDelayMax;
    private final long[] schedDelayHist = new long[DELAY_BUCKETS];
    static final int DELAY_BUCKETS = 32;

    /** 구역: 그 안의 "있는 청크" 수와 주인 region. */
    static final class Section {
        final long key;
        volatile Region owner;
        int present;
        /** 비게 된 시각(nanoTime). 있는 청크가 있으면 의미 없다. */
        long deadSince;

        Section(long key, Region owner) {
            this.key = key;
            this.owner = owner;
            this.deadSince = System.nanoTime();
        }

        boolean removable(long now) { return present == 0 && now - deadSince >= SECTION_DEAD_GRACE_NANOS; }
    }

    Regionizer(World world, int threads, int shift, int radius, long tickNanos) {
        this.world = world;
        this.shift = shift;
        this.radius = radius;
        this.tickNanos = tickNanos;
        if (STATS) log.info(Lang.t("world.tickstats-on"));
        // 차원마다 작업 스레드가 따로다(오버월드 furnace-region-N, 네더 furnace-region-the_nether-N …)
        String dim = world.dimensionType().sameLevel(DimensionType.OVERWORLD) ? "" : world.dimension().substring(world.dimension().indexOf(':') + 1) + "-";
        this.pool = new SharedScheduler(threads, "furnace-region-" + dim);
        this.ownsPool = true;
        pool.register(this);
        pool.start();
        LIVE.add(this);
    }

    /** 이미 있는 풀에 건다(ownsPool=false — close 는 이 차원만 떼고 풀은 멈추지 않는다). */
    Regionizer(World world, SharedScheduler pool, int shift, int radius, long tickNanos) {
        this.world = world;
        this.shift = shift;
        this.radius = radius;
        this.tickNanos = tickNanos;
        if (STATS) log.info(Lang.t("world.tickstats-on"));
        this.pool = pool;
        this.ownsPool = false;
        pool.register(this);
        LIVE.add(this);
    }

    public int shift() { return shift; }

    public int radius() { return radius; }

    public int threadCount() { return pool.threadCount(); }

    /** 큐 머리 마감(잠금 없음, 힌트). */
    long headDue() { return headDue; }

    Thread headHome() { return headHome; }

    /** 지금 이 차원에서 틱 중인 region 수(잠금 없음). */
    int activeTicks() { return activeTicks.get(); }

    /** 이 차원 region 틱 시간의 지수 이동 평균(ns, 힌트). 공유 풀 선택기가 가벼운 차원 몫의 워커를 남길 때 본다. */
    private volatile long avgTickNanos;

    long avgTickNanos() { return avgTickNanos; }

    /** 시험 전용: 머리 마감을 직접 발행한다(깨우기 경합 재현). 프로덕션은 부르지 않는다. */
    void setHeadDueForTest(long due) { headDue = due; }

    SharedScheduler pool() { return pool; }

    void setTickNanos(long nanos) { this.tickNanos = Math.max(1L, nanos); }

    long tickNanos() { return tickNanos; }

    void gameTicks(boolean on) { this.gameTicks = on; }

    boolean gameTicks() { return gameTicks; }

    // ------------------------------------------------------------------ 수동 시계(헤드리스 시험 서버, furnace-test)
    // 켜면 region 은 벽시계로 게임 틱을 하지 않는다. 시험이 manualAdvance 로 낸 틱 수(manualTarget)까지만 한 틱씩 돌고, 그 사이에는
    // 작업 큐만 비운다(지연 작업 시계도 멈춘다). 마친 틱 수가 다른 region 끼리는 합치지 않는다(sprint lockstep 과 같은 까닭).
    // 나뉜 조각은 부모의 수를, 새로 생긴 region 은 지금 목표를 이어받는다(생긴 뒤의 틱부터 돈다). 프로덕션 서버는 켜지 않는다.

    /** 수동 시계일 때 틱 사이 작업 큐를 비우러 도는 간격. */
    static final long MANUAL_POLL_NANOS = 1_000_000L;
    private volatile boolean manualClock;
    private volatile long manualTarget;

    /** 수동 시계를 켠다(게임 틱 시작 전에 한 번). 되돌리지 않는다. */
    void enableManualClock() { this.manualClock = true; }

    boolean isManualClock() { return manualClock; }

    /** 시험 틱 하나를 낸다: 목표를 1 올리고 쉬는 region 을 곧바로 깨운다. 새 목표를 돌려준다. */
    long manualAdvance() {
        lock.lock();
        try {
            long target = ++manualTarget;
            long now = System.nanoTime();
            List<Region> wake = new ArrayList<>();
            for (Region r : regions) if (r.queued && !r.ticking && r.alive && !r.yielded) wake.add(r);
            for (Region r : wake) {
                queue.remove(r);
                r.nextTickNanos = now;
                queue.add(r);
            }
            publishHead();
            pool.wake(headDue, headHome);
            return target;
        } finally {
            lock.unlock();
        }
    }

    /** 살아 있는 모든 region 이 target 번째 시험 틱까지 마쳤는가(합쳐지기를 기다리는 region 은 흡수하는 쪽이 센다). */
    boolean manualCaughtUp(long target) {
        lock.lock();
        try {
            for (Region r : regions) if (r.alive && !r.yielded && r.manualDone < target) return false;
            return true;
        } finally {
            lock.unlock();
        }
    }

    long manualTarget() { return manualTarget; }

    // ------------------------------------------------------------------ 키

    public static long chunkKey(int cx, int cz) { return (long) cx << 32 | (cz & 0xFFFFFFFFL); }

    public static int chunkX(long key) { return (int) (key >> 32); }

    public static int chunkZ(long key) { return (int) key; }

    long sectionKeyOfChunk(int cx, int cz) { return chunkKey(cx >> shift, cz >> shift); }

    long sectionKeyOfChunk(long chunkKey) { return sectionKeyOfChunk(chunkX(chunkKey), chunkZ(chunkKey)); }

    // ------------------------------------------------------------------ 주인 찾기

    /** 합쳐져 죽은 region 이면 흡수한 쪽을 따라간다. */
    private static Region resolve(Region r) {
        while (r != null && !r.alive && r.mergedInto != null) r = r.mergedInto;
        return r;
    }

    /** 그 청크 구역의 지금 주인(없으면 null). 잠금 없이 — 결과는 곧 낡을 수 있다(작업 보내기가 다시 확인한다). */
    public Region ownerOf(int cx, int cz) {
        Section s = sections.get(sectionKeyOfChunk(cx, cz));
        return s == null ? null : resolve(s.owner);
    }

    /** 청크 범위(양끝 포함)와 겹치는 구역을 가진 살아 있는 region 들(중복 없음, 사본). 청크를 새로 만들지 않는다. */
    public List<Region> ownersOverlapping(int minCx, int maxCx, int minCz, int maxCz) {
        java.util.LinkedHashSet<Region> out = new java.util.LinkedHashSet<>();
        long span = ((long) (maxCx >> shift) - (minCx >> shift) + 1) * ((long) (maxCz >> shift) - (minCz >> shift) + 1);
        if (span > 4096) {   // 아주 큰 상자는 있는 구역만 훑는다
            sections.forEach(s -> {
                int sx = chunkX(s.key), sz = chunkZ(s.key);
                if (sx < minCx >> shift || sx > maxCx >> shift || sz < minCz >> shift || sz > maxCz >> shift) return;
                Region r = resolve(s.owner);
                if (r != null && r.alive) out.add(r);
            });
            return new ArrayList<>(out);
        }
        for (int sx = minCx >> shift; sx <= maxCx >> shift; sx++) {
            for (int sz = minCz >> shift; sz <= maxCz >> shift; sz++) {
                Section s = sections.get(chunkKey(sx, sz));
                Region r = s == null ? null : resolve(s.owner);
                if (r != null && r.alive) out.add(r);
            }
        }
        return new ArrayList<>(out);
    }

    /** 지금 스레드가 돌리는(소유한) region — 없으면 null. 빌림 구간에서 이미 빌린 region 도 포함한다. */
    public Region ownedByCurrentThread() {
        for (Region r : running.keySet()) if (r.isOwnerThread()) return r;   // 잠금 없이 — 틱·drain 중인 region 만 이 스레드가 돌릴 수 있다
        return null;
    }

    /** 합쳐져 죽은 region 이면 흡수한 살아 있는 주인(기다리는 사이 합쳐질 수 있어 빌릴 때 다시 찾는다). */
    public static Region live(Region r) { return resolve(r); }

    /** 그 청크가 이 region 것인가(틱 중인 region 이 자기 청크만 만지게). */
    boolean owns(Region r, int cx, int cz) {
        Section s = sections.get(sectionKeyOfChunk(cx, cz));
        return s != null && resolve(s.owner) == r;
    }

    /** 작업 보내기용 주인: 구역이 없으면 빈(죽은) 구역을 만들어 맡긴다 — 나중에 나누기가 지운다. */
    Region ownerForTask(int cx, int cz) {
        Region r = ownerOf(cx, cz);
        if (r != null && r.alive) return r;
        lock.lock();
        try {
            return sectionFor(sectionKeyOfChunk(cx, cz), null).owner;
        } finally {
            lock.unlock();
        }
    }

    /**
     * 청크를 "있음"으로 표시한다(로드·로드 중·플레이어 시야). requester 는 그것을 원하는 region(틱 중인 자기 자신, 없으면 null).
     * 구역이 다른 region 것이면 두 region 을 합칠 대상으로 잇는다. 돌려주는 값은 그 청크의 주인.
     */
    Region want(int cx, int cz, Region requester) {
        lock.lock();
        try {
            Section s = sectionFor(sectionKeyOfChunk(cx, cz), requester);
            Region owner = resolve(s.owner);
            if (owner.present.add(chunkKey(cx, cz))) {
                if (s.present++ == 0) owner.deadSections--;
            }
            if (requester != null && requester.alive && owner != requester) link(owner, requester);
            return owner;
        } finally {
            lock.unlock();
        }
    }

    /** a 와 b 가 합쳐지기를 기다리는 중인가. */
    boolean merging(Region a, Region b) {
        lock.lock();
        try {
            return a.pendingMerges.contains(b) || b.pendingMerges.contains(a);
        } finally {
            lock.unlock();
        }
    }

    /** "있음" 표시를 뗀다(청크 퇴출). 주인 스레드에서. */
    void release(Region owner, int cx, int cz) {
        lock.lock();
        try {
            if (!owner.present.remove(chunkKey(cx, cz))) return;
            Section s = sections.get(sectionKeyOfChunk(cx, cz));
            if (s != null && --s.present == 0) {
                s.deadSince = System.nanoTime();
                resolve(s.owner).deadSections++;
            }
        } finally {
            lock.unlock();
        }
    }

    /** 구역을 찾거나 만든다(잠금 안). 새 구역의 주인: requester → 반경 안 이웃 → 새 region. 반경 안 다른 region 은 합칠 대상. */
    private Section sectionFor(long key, Region requester) {
        Section s = sections.get(key);
        if (s != null) {
            Region o = resolve(s.owner);
            if (o != null && o.alive) {
                s.owner = o;
                return s;
            }
            sections.remove(key);   // 주인이 사라진 구역(없앤 region) — 새로 만든다
        }
        int sx = chunkX(key), sz = chunkZ(key);
        Set<Region> near = new LinkedHashSet<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                Section n = sections.get(chunkKey(sx + dx, sz + dz));
                if (n != null) {
                    Region r = resolve(n.owner);
                    if (r != null && r.alive) near.add(r);
                }
            }
        }
        Region owner;
        if (requester != null && requester.alive) owner = requester;
        else if (!near.isEmpty()) owner = pickIdle(near);
        else owner = newRegion(System.nanoTime());
        s = new Section(key, owner);
        sections.put(key, s);
        owner.sections.add(key);
        owner.deadSections++;   // 아직 있는 청크가 없다
        for (Region r : near) if (r != owner) link(owner, r);
        return s;
    }

    private static Region pickIdle(Set<Region> near) {
        Region best = null;
        for (Region r : near) {
            if (!r.ticking && (best == null || r.sections.size() > best.sections.size())) best = r;
        }
        return best != null ? best : near.iterator().next();
    }

    private static void link(Region a, Region b) {
        a.pendingMerges.add(b);
        b.pendingMerges.add(a);
    }

    private Region newRegion(long firstTick) {
        Region r = new Region(++nextId, world);
        r.manualDone = manualTarget;   // 수동 시계: 생긴 뒤의 시험 틱부터 돈다
        r.inheritSteps(world.tickState().generation(), 0);   // 진행 중인 step 은 새 region 에 다시 주지 않는다
        r.inheritSprint(world.tickState().sprintGeneration(), 0, false);   // sprint 도 같다(참여하지 않는다)
        regions.add(r);
        r.nextTickNanos = firstTick;
        schedule(r);
        return r;
    }

    // ------------------------------------------------------------------ 작업 보내기

    /**
     * 결과를 기다리는 쪽이 있는 작업(World#submitAtChunk 등). region 이 닫혀 돌지 못한 채 버려지면 {@link #reject} 로 그 쪽에 알린다 —
     * 닫힌 월드(임시 월드 등)의 작업을 기다리다 영영 멈추지 않게.
     */
    public interface Rejectable {
        void reject(Throwable why);
    }

    /** 닫는 중(route 쓰기 잠금 안에서 선다): 이 뒤로 큐에 넣으려는 작업은 넣지 않고 거절한다. */
    private volatile boolean closing;

    /**
     * 돌 곳이 없는 작업의 거절을 알린다. 이 차원 잠금을 쥔 채면(닫힌 뒤 합치기·나누기의 작업 옮기기, 틱 끝 정리) 다른 스레드에서 알린다 —
     * 미래에 걸린 후속 작업(플러그인 thenRun 등)이 잠금을 쥔 채 돌지 않게.
     */
    private void rejectDropped(java.util.function.Consumer<Region> task) {
        if (!(task instanceof Rejectable r)) return;
        var why = new java.util.concurrent.RejectedExecutionException("the world was closed");
        if (lock.isHeldByCurrentThread() || route.isWriteLockedByCurrentThread() || route.getReadHoldCount() > 0) {
            java.util.concurrent.ForkJoinPool.commonPool().execute(() -> r.reject(why));
        } else {
            r.reject(why);
        }
    }

    /** 닫힌 뒤 틱(차례)을 마친 region 의 지연 작업을 거절한다(잠금 안 — 알림은 다른 스레드에서). */
    private void dropDelayedIfClosing(Region r) {
        if (!closing) return;
        for (var t : r.takeDelayedAfterClose()) rejectDropped(t);
    }

    /** 그 청크의 주인 region 큐에 작업을 넣는다. 구역이 없으면 만든다. */
    void enqueue(long chunkKey, java.util.function.Consumer<Region> task) {
        boolean command = CommandDrainGate.inScope();
        if (command && CommandHold.take(this, chunkKey, task)) return;
        enqueue(chunkKey, task, org.domi.furnace.server.sched.GlobalThread.isGlobalThread() || command, command);
    }

    /** urgent: 전역(명령) 스레드가 보낸 작업 — 명령 블록이 결과를 기다리는 동안 골라 돌린다(Region.awaitUrgent). */
    void enqueue(long chunkKey, java.util.function.Consumer<Region> task, boolean urgent, boolean command) {
        Region.Task t = new Region.Task(chunkKey, task, urgent, command);
        int cx = chunkX(chunkKey), cz = chunkZ(chunkKey);
        Region r;
        while ((r = offer(cx, cz, t)) == null) {
            if (closing) {   // 닫힌 뒤 — 넣지 않는다(구역도 만들지 않는다)
                rejectDropped(task);
                return;
            }
            // 구역이 없거나 주인이 없어졌다 — 잠금 안에서 구역을 만들고(읽기 잠금은 놓은 채) 다시 넣는다
            lock.lock();
            try {
                sectionFor(sectionKeyOfChunk(cx, cz), null);
            } finally {
                lock.unlock();
            }
        }
        if (urgent) urgentArrived(r, command);
    }

    /** 주인 region 이 이미 있을 때만 작업을 넣는다(조회성 — region 을 만들지 않는다). 주인이 없으면(그 사이 없어졌어도) false. */
    boolean enqueueIfOwned(long chunkKey, java.util.function.Consumer<Region> task) {
        boolean command = CommandDrainGate.inScope();
        if (command && ownerOf(chunkX(chunkKey), chunkZ(chunkKey)) != null && CommandHold.take(this, chunkKey, task)) return true;
        boolean urgent = org.domi.furnace.server.sched.GlobalThread.isGlobalThread() || command;
        Region r = offer(chunkX(chunkKey), chunkZ(chunkKey), new Region.Task(chunkKey, task, urgent, command));
        if (r == null) {
            if (closing) rejectDropped(task);
            return false;
        }
        if (urgent) urgentArrived(r, command);
        return true;
    }

    /**
     * 읽기 잠금 안에서 지금 주인을 읽고 그 큐에 넣는다. 주인 바꾸기(쓰기 잠금)와 겹치지 않으므로, 넣은 큐는 넣는 순간의 주인 것이고
     * 이후 주인이 바뀌면 바꾸는 쪽이 이 작업을 순서대로 옮긴다. 주인이 없으면 null(넣지 않았다).
     */
    private Region offer(int cx, int cz, Region.Task t) {
        var rl = route.readLock();
        rl.lock();
        try {
            if (closing) return null;
            Region r = ownerOf(cx, cz);
            if (r == null || !r.alive) return null;
            r.inbox.add(t);
            return r;
        } finally {
            rl.unlock();
        }
    }

    /**
     * 죽은 region 의 남은 작업을 넣은 순서대로 지금 주인에게(쓰기 잠금 안 — 그 사이 생산자는 기다린다). region 단위 작업은 into(흡수한 쪽)가
     * 있으면 그쪽에서 돈다 — 청크 키로 보내면 그 키 구역이 나뉘어 간 다른 region 에서 두 번 돌고 흡수한 쪽 몫은 빠진다.
     * 쓰기 잠금 안에서는 같은 차원에만 보낸다(다른 차원 Regionizer 로 enqueue 하면 잠금 순서가 깨진다).
     */
    private void reroute(Region dead, Region into) {
        Region.Task t;
        while ((t = dead.inbox.poll()) != null) {
            if (into != null && t.run() instanceof RegionWide) into.inbox.add(t);
            else enqueue(t.chunkKey(), t.run(), t.urgent(), t.command());
        }
    }

    // ------------------------------------------------------------------ 명령 블록 기다림(전역 스레드가 보낸 작업을 빨리 돌리기)

    /**
     * 급한 작업이 r 에 들어왔다: r 이 명령 결과를 기다리는 중이면 깨우고, 어딘가에서 명령 블록이 기다리는 중이고 r 이 쉬고 있으면
     * 다음 틱을 기다리지 않고 급한 작업만 돌리는 차례(drain)를 곧바로 준다 — 그래야 @e 처럼 모든 region 을 도는 명령이 한 틱 안에 끝난다.
     */
    private void urgentArrived(Region r, boolean command) {
        Thread w = r.urgentWaiter;
        if (w != null) {
            java.util.concurrent.locks.LockSupport.unpark(w);
            return;
        }
        if (Region.URGENT_WAITERS.get() == 0 && !(command && CommandDrainGate.open())) return;   // 명령 블록이 기다리지 않으면 명령 큐 문이 열린 명령 작업만
        lock.lock();
        try {
            if (closed || !r.queued || r.ticking || !r.alive || r.yielded || r.drainPass) return;
            long now = System.nanoTime();
            // 틱 시각이 이미 됐어도 drain 차례로 표시한다: 워커가 모두 기다리는 스레드에 잡혀 있으면 이 틱은 돌 수 없고,
            // 기다리는 스레드가 helpDrainAny 로 대신 돌릴 수 있는 것은 drain 차례뿐이다(부하가 걸린 서버에서 틱이 밀릴 때).
            queue.remove(r);
            r.savedNextTickNanos = r.nextTickNanos;
            r.drainPass = true;
            PENDING_DRAINS.incrementAndGet();
            if (now - r.nextTickNanos < 0) r.nextTickNanos = now;
            queue.add(r);
            long prev = headDue;
            publishHead();
            if (!finishing && SharedScheduler.earlier(headDue, prev)) pool.wake(headDue, headHome);
        } finally {
            lock.unlock();
        }
    }

    /** 살아 있는 Regionizer(서버 전체) — 기다리는 region 스레드가 남의 drain 차례를 대신 돌릴 때 찾는다. */
    private static final java.util.concurrent.CopyOnWriteArrayList<Regionizer> LIVE = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** 아직 돌지 않은 drain 차례 수(서버 전체, 힌트). */
    private static final java.util.concurrent.atomic.AtomicInteger PENDING_DRAINS = new java.util.concurrent.atomic.AtomicInteger();

    /**
     * 명령 결과를 기다리는 region 스레드가 부른다: 워커가 모자라(기다리는 스레드가 워커를 쥐고 있다) 아직 못 돈 남의 drain 차례가 있으면
     * 하나를 이 스레드에서 대신 돌린다. 돌렸으면 참. 그 동안 이 스레드는 두 region 을 함께 쥔다(남의 급한 작업만 돈다).
     */
    static boolean helpDrainAny() {
        if (PENDING_DRAINS.get() <= 0) return false;
        for (Regionizer rz : LIVE) {
            Region r = rz.takeDrain();
            if (r != null) {
                rz.runDrainPass(r, false);
                return true;
            }
        }
        return false;
    }

    /** 대기열에서 drain 차례인 쉬는 region 하나를 꺼내 이 스레드가 쥔다(없으면 null). */
    private Region takeDrain() {
        lock.lock();
        try {
            if (closed) return null;
            for (Region r : queue) {
                if (!r.drainPass || !r.queued || r.ticking || !r.alive || r.yielded || r.borrowWanted > 0) continue;
                queue.remove(r);
                r.queued = false;
                r.ticking = true;
                r.tickThread = Thread.currentThread();
                running.put(r, System.nanoTime());
                activeTicks.incrementAndGet();
                pool.busy.incrementAndGet();
                publishHead();
                return r;
            }
            return null;
        } finally {
            lock.unlock();
        }
    }

    /** drain 차례(워커, 잠금 밖): 급한 작업만 돌리고 원래 다음 틱 시각으로 돌려 놓는다. 틱 수·계측·나누기는 건드리지 않는다. */
    private void runDrainPass(Region r, boolean picksNext) {
        boolean hadScope = RegionBorrow.active();   // helpDrainAny 로 남의 틱 안에서 돌면 그 틱의 구간이 있다 — 그때는 바깥 틱 끝에 닫는다
        try {
            r.runUrgentDrain();
        } catch (Throwable t) {
            SafeLog.error(log, "world.urgent-failed", r.id, t);
        }
        if (!hadScope) RegionBorrow.endTick();
        lock.lock();
        finishing = picksNext && pool.finisherPicksNext();
        try {
            r.ticking = false;
            r.tickThread = null;
            running.remove(r);
            r.drainPass = false;
            PENDING_DRAINS.decrementAndGet();
            dropDelayedIfClosing(r);
            r.nextTickNanos = r.savedNextTickNanos;
            resolveMerges(r);   // 이 차례 동안 양보하고 기다리는 상대가 있으면 흡수(틱 뒤와 같다)
            if (r.alive && !r.yielded) schedule(r);
            // drain 중에 들어온 급한 작업(이 region 의 작업이 자기에게 넣은 다음 홉 — 큐 반복자가 마지막 칸 뒤에 붙은 것을 못 볼 수 있다 —
            // 과 drain 중이라 urgentArrived 가 건너뛴 다른 스레드의 작업)은 다음 틱까지 미루지 않는다(틱 뒤와 같다, T-150)
            if (r.alive && !r.yielded && r.drainWanted()) urgentArrived(r, true);
        } catch (Throwable t) {
            schedule(r);
            SafeLog.error(log, "world.drain-cleanup-failed", r.id, t);
        } finally {
            finishing = false;
            releaseSlot();   // helpDrainAny 로 남의 스레드가 돌렸으면 다시 고를 워커가 없다 — 상한 때문에 자던 워커를 깨운다
            if (borrowWaiters > 0) borrowable.signalAll();
            lock.unlock();
        }
    }

    /**
     * 살아 있는 region 마다 한 번씩 작업(저장·종료 정리). 그 region 큐에 바로 넣는다 — 합쳐지면 흡수한 쪽에서 돌고,
     * 돌기 전에 나뉘면 나뉜 조각마다 한 번씩 돈다(future 는 모든 조각이 끝나야 완료).
     */
    List<java.util.concurrent.CompletableFuture<Void>> forEachRegion(java.util.function.Consumer<Region> task) {
        List<Region> held = CommandDrainGate.inScope() ? CommandHold.claimAll(this) : null;
        if (held == null) return forEachRegion(r -> true, task);
        List<java.util.concurrent.CompletableFuture<Void>> out = new ArrayList<>(held.size());
        for (Region r : held) {
            RegionWide w = new RegionWide(task);
            r.runHeldTask(w);
            out.add(w.done);
        }
        return out;
    }

    /** 이 region 들을 곧 빌린다(on) — 쉬는 것은 새 틱을 시작하지 않고 기다린다. 다 빌렸거나 그만두면 off. */
    void wantAll(List<Region> rs, boolean on) {
        lock.lock();
        try {
            for (Region r : rs) {
                if (on) r.borrowWanted++;
                else unwant(r);
            }
        } finally {
            lock.unlock();
        }
    }

    private List<java.util.concurrent.CompletableFuture<Void>> forEachRegion(java.util.function.Predicate<Region> which, java.util.function.Consumer<Region> task) {
        List<java.util.concurrent.CompletableFuture<Void>> out = new ArrayList<>();
        lock.lock();
        try {
            for (Region r : regions) {
                if (!which.test(r)) continue;
                long sk = r.sections.isEmpty() ? 0 : r.sections.iterator().next();
                RegionWide w = new RegionWide(task);
                boolean command = CommandDrainGate.inScope();
                boolean urgent = org.domi.furnace.server.sched.GlobalThread.isGlobalThread() || command;
                r.inbox.add(new Region.Task(chunkKey(chunkX(sk) << shift, chunkZ(sk) << shift), w, urgent, command));
                if (urgent) urgentArrived(r, command);
                out.add(w.done);
            }
        } finally {
            lock.unlock();
        }
        return out;
    }

    /** {@link #forEachRegion} 과 같되 이 스레드가 이미 가진 region 은 그 자리에서 돌린다 — 부른 쪽이 결과를 기다려야 하는 읽기용(남은 region 이 없으면 모두 끝난 채 돌려준다). */
    List<java.util.concurrent.CompletableFuture<Void>> forEachRegionOwnedNow(java.util.function.Consumer<Region> task) {
        List<Region> mine = new ArrayList<>();
        List<java.util.concurrent.CompletableFuture<Void>> out;
        lock.lock();
        try {
            for (Region r : regions) if (r.isOwnerThread()) mine.add(r);
            out = forEachRegion(r -> !mine.contains(r), task);
        } finally {
            lock.unlock();
        }
        for (Region r : mine) {   // 이 스레드가 가진 동안은 합쳐지거나 나뉘지 않는다
            RegionWide w = new RegionWide(task);
            w.accept(r);
            out.add(w.done);
        }
        return out;
    }

    /** region 마다 그 안의 청크 하나({@link RegionBorrow#claimAll} 이 하나씩 빌린다). */
    long[] oneChunkPerRegion() {
        lock.lock();
        try {
            return regions.stream().filter(r -> !r.sections.isEmpty()).mapToLong(r -> {
                long sk = r.sections.iterator().next();
                return chunkKey(chunkX(sk) << shift, chunkZ(sk) << shift);
            }).toArray();
        } finally {
            lock.unlock();
        }
    }

    /** region 단위 작업: 청크 주인을 따지지 않고 받은 region 에서 돈다. 나누기 때 조각마다 복제된다. */
    static final class RegionWide implements java.util.function.Consumer<Region> {
        static {   // catch 의 예외 종류를 미리 찾아 둔다(SafeLog.probe)
            try { throw SafeLog.probe(); } catch (Throwable ignored) { }
        }

        final java.util.function.Consumer<Region> task;
        final java.util.concurrent.CompletableFuture<Void> done = new java.util.concurrent.CompletableFuture<>();
        private final java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(1);
        private volatile Throwable error;

        RegionWide(java.util.function.Consumer<Region> task) { this.task = task; }

        void fork() { left.incrementAndGet(); }

        @Override
        public void accept(Region r) {
            try {
                task.accept(r);
            } catch (Throwable t) {
                error = t;
            }
            if (left.decrementAndGet() == 0) {
                Throwable e = error;
                if (e == null) done.complete(null);
                else done.completeExceptionally(e);
            }
        }
    }

    // ------------------------------------------------------------------ 틱 스케줄

    /** -Dfurnace.tickstats=true: region 틱 간격·소요 시간을 100틱마다 p50/p95/최대로 기록한다(끊김 진단용). */
    static final boolean STATS = Boolean.getBoolean("furnace.tickstats") || System.getenv("FURNACE_TICKSTATS") != null;

    /** 틱 뒤·끝내기 앞(region 이 아직 RUNNING — 다른 워커가 못 꺼낸다)에 부른다. 표는 region 인스턴스 필드다. */
    private void recordTick(Region r, long start, long end) {
        long[] st = r.tickStat;   // [0]=직전 시작, [1]=개수, 이후 (간격, 소요) 쌍
        int n = (int) st[1];
        if (st[0] != 0L) {
            st[2 + n * 2] = start - st[0];
            st[3 + n * 2] = end - start;
            st[1] = ++n;
        }
        st[0] = start;
        if (n >= 100) {
            long[] gap = new long[n], dur = new long[n];
            for (int i = 0; i < n; i++) {
                gap[i] = st[2 + i * 2];
                dur[i] = st[3 + i * 2];
            }
            java.util.Arrays.sort(gap);
            java.util.Arrays.sort(dur);
            log.info(Lang.t("world.tickstats-region", world.dimension(), r.id, gap[n / 2] / 1_000_000, gap[n * 95 / 100] / 1_000_000, gap[n - 1] / 1_000_000, dur[n / 2] / 1_000_000, dur[n * 95 / 100] / 1_000_000, dur[n - 1] / 1_000_000));
            log.info(Lang.t("world.tickstats-moves", r.homeMoves));
            r.homeMoves = 0;   // 틱 중(이 region 이 RUNNING)이라 꺼내는 쪽과 겹치지 않는다
            st[1] = 0;
            String[] names = {Lang.t("world.phase.block-tick"), Lang.t("world.phase.light"), Lang.t("world.phase.players"), Lang.t("world.phase.visible"), Lang.t("world.phase.cleanup-save")};
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < names.length; i++) {
                b.append(Lang.t("world.phase-line", names[i], String.format(java.util.Locale.ROOT, "%.1f", r.phaseSum[i] / 1e8), String.format(java.util.Locale.ROOT, "%.0f", r.phaseMax[i] / 1e6)));
                r.phaseSum[i] = 0;
                r.phaseMax[i] = 0;
            }
            log.info(Lang.t("world.tickstats-phases", b));
            long[] d = new long[4];
            for (int i = 0; i < 4; i++) {   // 누적값과 지난 출력 사본의 차이 — installStats 는 리셋하지 않는다
                d[i] = r.installStats[i] - r.installStatsLogged[i];
                r.installStatsLogged[i] = r.installStats[i];
            }
            if (d[0] > 0) {
                log.info(Lang.t("world.tickstats-install", d[0], d[1] / 1_000_000, d[2] / 1_000_000, d[3] / 1_000_000, (d[1] + d[2] + d[3]) / d[0] / 1000));
            }
        }
    }

    /** 마감 비교(nanoTime 은 넘칠 수 있어 값이 아니라 차이로 본다). 두 값이 2^63 ns(약 292년) 안일 때만 유효. */
    static int compareDue(long a, long b) {
        long d = a - b;
        return d < 0 ? -1 : d > 0 ? 1 : 0;
    }

    /** 지금 스레드가 (어느 차원이든) region 틱 워커인가. */
    private static final ThreadLocal<Boolean> WORKER = ThreadLocal.withInitial(() -> false);

    public static boolean isRegionWorkerThread() { return WORKER.get(); }

    /** 풀 워커가 시작할 때 부른다. */
    static void markWorkerThread() { WORKER.set(true); }

    /**
     * 꺼내기(워커, 잠금 안): 머리의 낡은 항목(죽음·양보·틱 중·큐 밖)을 지우고, 때가 된 머리를 RUNNING 으로 꺼낸다.
     * 머리가 없거나 아직 때가 아니거나 닫혔으면 null(워커가 다시 고른다).
     */
    Region tryTake(long now) { return tryTake(now, Integer.MAX_VALUE, Integer.MAX_VALUE); }

    /**
     * maxRunning: 이 차원에서 동시에 도는 region 수 상한(§4.1 N3 — 선택기가 정하고 여기서 잠금 안에서 다시 확인한다).
     * globalMax: 풀 전체 도는 틱 수 상한(A03-04 — 쉬는 차원 몫의 워커를 남긴다). 풀 카운터를 원자적으로 잡는다.
     */
    Region tryTake(long now, int maxRunning, int globalMax) {
        Region taken;
        lock.lock();
        try {
            taken = takeLocked(now, maxRunning, globalMax);
        } finally {
            lock.unlock();
        }
        // 이 워커는 이제 틱 동안 고르지 못한다 — 남은 머리(다른 차원 것도)를 맡을 워커가 없으면 하나 깨운다. 잠금을 놓은 뒤라 깨어난 워커가 막히지 않는다
        if (taken != null) {
            try {
                pool.wakeForNext();
            } catch (OutOfMemoryError e) {
                // 여기서 던지면 꺼낸 region 이 "도는 중"인 채 남는다. 못 알린 머리는 자는 워커가 상한(PARK_MAX) 뒤에 본다
            }
        }
        return taken;
    }

    /** 이 워커가 돌리던 region 이 머리와 거의 같은 때 마감이면 그것을, 아니면 머리를(잠금 안). 머리가 1ms 넘게 급하면 늘 머리다(공정성 그대로). */
    private Region preferOwn(Region head, long now) {
        Thread me = Thread.currentThread();
        if (head.home == me || queue.size() == 1) return head;
        int left = HOME_SCAN;
        for (Region r : queue) {
            if (r.home == me && r.alive && r.queued && !r.ticking && !r.yielded && r.borrowWanted == 0
                    && now - r.nextTickNanos >= 0 && r.nextTickNanos - head.nextTickNanos <= HOME_SLACK) return r;
            if (--left == 0) break;
        }
        return head;
    }

    private Region takeLocked(long now, int maxRunning, int globalMax) {
        if (closed) return null;
        while (true) {
            Region head = queue.peek();
            if (head == null) {
                publishHead();
                return null;
            }
            // 빌리려고 기다리는 region 도 꺼내지 않는다(빌린 스레드가 쥐거나, 그만두면 unwant 가 다시 넣는다)
            if (!head.alive || head.yielded || head.ticking || !head.queued || head.borrowWanted > 0) {
                queue.poll();
                head.queued = false;
                continue;
            }
            long late = now - head.nextTickNanos;
            if (late < 0) {
                publishHead();
                return null;
            }
            if (activeTicks.get() >= maxRunning || !pool.reserveSlot(globalMax)) {   // 상한: 다른 차원 몫으로 남긴다
                publishHead();
                return null;
            }
            Region first = head;
            try {
                head = preferOwn(first, now);
                running.put(head, now);
            } catch (Throwable t) {   // 메모리 부족 — 꺼내기 전이라 region 은 큐에 그대로 있다. 잡은 자리만 돌려준다
                pool.busy.decrementAndGet();
                throw t;
            }
            if (head == first) {
                queue.poll();
            } else {
                queue.remove(head);
                late = now - head.nextTickNanos;
            }
            head.queued = false;
            head.ticking = true;
            // 수동 시계: 이번 차례가 시험 틱인지 잠금 안에서 정한다 — 병합 판정(resolveMerges)이 틱 중인 상대의 수를 +1 로 본다
            head.manualPass = manualClock && head.manualDone < manualTarget;
            head.tickThread = Thread.currentThread();
            if (head.home != head.tickThread) {
                head.home = head.tickThread;
                head.homeMoves++;
            }
            noteTaken(head, late);
            publishHead();
            return head;
        }
    }

    /** 틱 하나(워커, 잠금 밖): 본문 → /tick 표본 → 계측 → 끝내기. 순서는 예전 workerLoop 와 같다. */
    void runOne(Region r) {
        org.domi.furnace.server.net.LoopWakes.begin();
        try {
            runTurn(r);
        } finally {
            org.domi.furnace.server.net.LoopWakes.end();
        }
    }

    private void runTurn(Region r) {
        if (r.drainPass) {
            runDrainPass(r, true);
            return;
        }
        long t0 = STATS ? System.nanoTime() : 0L;
        boolean hadScope = RegionBorrow.active();   // 워커 틱이면 늘 거짓 — 이 틱에서 연 빌림 구간은 아래에서 닫는다
        try {
            // 수동 시계: 목표에 닿은 region 은 작업 큐만 비운다(manualPass 는 tryTake 가 잠금 안에서 정했다)
            boolean hold = manualClock && !r.manualPass;
            boolean game = gameTicks && !hold;
            long tickStart = System.nanoTime();
            r.runTick(gameTicks, hold);
            long ran = System.nanoTime() - tickStart;
            long avg = avgTickNanos;
            avgTickNanos = avg + (ran - avg) / 8;   // 공유 풀 선택기 힌트(A03-04, 작업 큐 포함 차례 전체) — 경합으로 표본 하나쯤 빠져도 된다
            if (game && r.lastRunTicked) {
                long took = System.nanoTime() - tickStart;
                world.tickState().record(took);   // /tick query 의 틱 시간 표본
                noteTickTime(r, tickStart, took);
            }
        } catch (Throwable t) {
            World.outOfMemory(t);
            SafeLog.error(log, "world.region-tick-failed", r.id, t);
        }
        try {
            if (STATS) recordTick(r, t0, System.nanoTime());
            if (!hadScope) RegionBorrow.endTick();   // 이 틱에서 빌리거나 빌려 받은 region 을 돌려준다(없으면 volatile 읽기 하나)
        } finally {
            finishTick(r);   // 앞에서 무엇이 던져도 부른다 — 안 부르면 이 region 은 "도는 중"인 채 다시 돌지 않는다
        }
    }

    /** 이 스레드가 틱 도중 밖으로 던져져 쥔 채 남은 region 을 끝낸다({@link SharedScheduler} 워커의 바깥 프레임에서). */
    void releaseAbandoned() {
        Thread me = Thread.currentThread();
        for (Region r : running.keySet()) if (r.tickThread == me && r.ticking) finishTick(r);
        while (lock.isHeldByCurrentThread()) lock.unlock();
    }

    /** 틱 소요 시간을 관측용으로 남긴다(잠금 없음). */
    private void noteTickTime(Region r, long start, long took) {
        tickRing.record(took);
        tickWindows.record(start, took);
        r.tickStarts.record(start);
        r.observedPlayers = r.players().size();
        r.noteScheduledTicks();
        r.lastTickNanos = took;
        if (took > r.maxTickNanos) r.maxTickNanos = took;
    }

    /** 끝내기(워커, 잠금 안): RUNNING → IDLE/QUEUED. */
    void finishTick(Region r) {
        lock.lock();
        finishing = WORKER.get() && pool.finisherPicksNext();
        try {
            r.ticking = false;
            r.tickThread = null;
            running.remove(r);
            dropDelayedIfClosing(r);
            afterTick(r);
            // 틱 중에 들어온 급한 작업(다른 region 의 명령 블록이 기다린다)은 다음 틱까지 미루지 않는다
            if (r.alive && r.drainWanted()) urgentArrived(r, true);
        } catch (Throwable t) {
            r.nextTickNanos = System.nanoTime() + tickNanos;
            schedule(r);   // 정리하다 실패해도 다음 틱은 돈다
            SafeLog.error(log, "world.post-tick-cleanup-failed", r.id, t);
        } finally {
            finishing = false;
            // 끝낸 워커는 곧바로 다시 고르지만 자리가 둘 열릴 수도 있다(차원별 상한 + 서버 전체 몫) — 상한 때문에 자던 워커 하나를 깨운다
            releaseSlot();
            if (borrowWaiters > 0) borrowable.signalAll();
            lock.unlock();
        }
    }

    /**
     * 워커 자리를 돌려준다(잠금 안, 틱·drain 차례 끝의 맨 마지막). 반드시 다시 큐에 넣은(schedule) <b>뒤에</b> 내린다 — 먼저 내리면 그 사이
     * 이 차원은 "도는 틱 0·큐 머리 없음"으로 보여, 깨어난(또는 막 고르는) 다른 워커의 잠금 없는 선택기가 이 차원을 쉬는 차원으로 여기고
     * 무거운 차원에 마지막 워커(T번째)까지 내준다. 그러면 이 차원의 다음 틱이 그 긴 틱만큼 늦는다
     * (T-161: SharedPoolS4Test.longTicksInOneDimensionLeaveAWorkerForOthers 가 상한 3 대신 4 를 본 흔들림).
     * 순서(데커)는 그대로: 카운터를 내린 뒤 cappedSleepers 를 본다(slotFreed).
     */
    private void releaseSlot() {
        activeTicks.decrementAndGet();
        pool.busy.decrementAndGet();
        pool.slotFreed();
    }

    /** 큐 머리 마감을 발행한다(잠금 안, 큐가 바뀐 자리 끝). 낡은 머리를 발행해도 앞당길 뿐 늦추지 않는다. */
    private void publishHead() {
        Region h = queue.peek();
        headHome = h == null ? null : h.home;   // 마감보다 먼저 — 새 마감을 본 쪽은 이 값도 본다
        headDue = h == null ? Long.MAX_VALUE : h.nextTickNanos;
    }

    /** 꺼낸 region 의 큐 지연을 남긴다(잠금 안). */
    private void noteTaken(Region r, long delay) {
        if (delay < 0) delay = 0;
        schedTicks++;
        schedDelaySum += delay;
        if (delay > schedDelayMax) schedDelayMax = delay;
        long us = delay / 1000;
        schedDelayHist[Math.min(DELAY_BUCKETS - 1, 64 - Long.numberOfLeadingZeros(us))]++;
        r.schedTicks++;
        r.schedDelaySum += delay;
        if (delay > r.schedDelayMax) r.schedDelayMax = delay;
        int a = activeTicks.incrementAndGet();
        if (a > peakActiveTicks) peakActiveTicks = a;
    }

    /** region 별 스케줄 계측. */
    public record RegionSchedStats(int id, long ticks, long queueDelaySumNanos, long queueDelayMaxNanos) {}

    /**
     * 차원(이 Regionizer) 스케줄 계측 사본. queueDelay = 꺼낸 시각 - 예정 마감. waitNanos/wakeups = 이 차원 풀의 워커가 기다린 시간·횟수
     * (풀을 공유하면 풀 전체 값).
     * activeWorkers = 지금 틱 중인 워커 수, peakActiveWorkers = 그 최대.
     */
    public record SchedStats(String dimension, int threads, long ticks, long queueDelaySumNanos, long queueDelayMaxNanos,
                             long queueDelayP50Nanos, long queueDelayP95Nanos, long queueDelayP99Nanos,
                             long waitNanos, long wakeups, int activeWorkers, int peakActiveWorkers,
                             List<RegionSchedStats> regions) {
        public double queueDelayAvgNanos() { return ticks == 0 ? 0 : (double) queueDelaySumNanos / ticks; }
    }

    public SchedStats schedStats() {
        lock.lock();
        try {
            List<RegionSchedStats> rs = new ArrayList<>();
            for (Region r : regions) rs.add(new RegionSchedStats(r.id, r.schedTicks, r.schedDelaySum, r.schedDelayMax));
            return new SchedStats(world.dimension(), threadCount(), schedTicks, schedDelaySum, schedDelayMax,
                    delayQuantile(0.50), delayQuantile(0.95), delayQuantile(0.99),
                    pool.waitNanos(), pool.wakeups(), activeTicks.get(), peakActiveTicks, rs);
        } finally {
            lock.unlock();
        }
    }

    /** 지연 분포 칸의 위 경계(ns)로 본 분위수(잠금 안). */
    private long delayQuantile(double q) {
        if (schedTicks == 0) return 0;
        long need = (long) Math.ceil(schedTicks * q), acc = 0;
        for (int i = 0; i < DELAY_BUCKETS; i++) {
            acc += schedDelayHist[i];
            if (acc >= need) return i == 0 ? 1_000L : (1L << i) * 1_000L;
        }
        return schedDelayMax;
    }

    /** 틱 끝(잠금 안): 합치기 → 나누기 → 빈 region 정리 → 다음 틱 예약. */
    private void afterTick(Region r) {
        boolean counted = !manualClock;
        if (r.manualPass) {
            r.manualPass = false;
            if (!r.sprintHeld()) {   // sprint lockstep 으로 기다린 차례는 틱을 돌지 않았다 — 세지 않고 곧 다시 돈다
                r.manualDone++;
                counted = true;
            }
        }
        updateSprintSummary(r);
        r.updateStepSummary();
        resolveMerges(r);
        if (!r.alive || r.yielded) return;
        if (counted) r.ticksSinceRecalc++;   // 수동 시계: 나누기 재계산 주기는 쉬는 차례가 아니라 시험 틱으로 센다
        if ((r.deadSections > 0 || r.sections.isEmpty()) && r.ticksSinceRecalc >= RECALC_INTERVAL_TICKS) {
            r.ticksSinceRecalc = 0;
            split(r);
        }
        if (!r.alive) return;
        long now = System.nanoTime();
        updateSprintSummary(r);   // 병합으로 이어받은 상태까지
        r.updateStepSummary();
        if (manualClock) {
            // 수동 시계: 낸 틱이 남았으면 곧바로, 아니면 작업 큐를 비우러 잠깐 뒤에(manualAdvance 가 앞당긴다)
            r.nextTickNanos = r.manualDone < manualTarget ? now : now + MANUAL_POLL_NANOS;
        } else if (r.sprintPending) {
            // /tick sprint: 기다리지 않고 곧바로 다음 틱(같은 풀의 다른 region 과는 마감 순서로 번갈아). 전역을 기다린 틱이면 잠깐 뒤에.
            r.nextTickNanos = r.sprintHeld() ? now + SPRINT_HOLD_NANOS : now;
        } else {
            r.nextTickNanos = nextDueAfterTick(r.nextTickNanos, tickNanos, now);   // sprint 끝도 여기로 돌아온다
        }
        schedule(r);
    }

    /**
     * 평상시 틱 뒤의 다음 마감(T-171). 마감을 한 주기 앞으로 옮기되, 이미 지났으면(틱이 주기보다 길었거나 큐에서 오래 기다렸다)
     * 지금으로 잡는다 — 바로 다음 틱을 돈다. 예전에는 {@code now + tickNanos} 라 50ms 를 조금만 넘겨도(53ms 틱) 한 주기를 통째로 쉬어
     * TPS 가 절반(10)이 됐다. 따라잡기 몰아치기는 여전히 없다(밀린 만큼 틱을 연달아 돌지 않고 마감은 항상 지금 이후로 한 번만 앞당겨진다).
     * 같은 풀의 다른 region 과는 마감 순(가장 오래 기다린 것 먼저)으로 번갈아 돌아 공정성은 그대로다.
     * 틱 수(게임 시간)는 틱을 돈 횟수라 마감이 바뀌어도 순서·내용은 변하지 않는다.
     */
    static long nextDueAfterTick(long due, long tickNanos, long now) {
        long next = due + tickNanos;
        return next - now < 0 ? now : next;   // nanoTime 오버플로에 안전한 차이 비교
    }

    private void schedule(Region r) {
        if (closed || r.queued || !r.alive || r.yielded) return;
        queue.add(r);   // 표시보다 먼저 — 던지면 큐에 없는데 있다고 남아 다시 넣지 않는다
        r.queued = true;
        long prev = headDue;
        publishHead();
        if (!finishing && SharedScheduler.earlier(headDue, prev)) pool.wake(headDue, headHome);   // 머리가 앞당겨졌다 — 늦게 깰 워커 하나를 깨운다(잠금 없음)
    }

    /** 합칠 대상이 쉬면 흡수, 틱 중이면 양보(다음 틱을 잡지 않고 상대가 끝날 때 흡수된다). */
    /** 틱 뒤 요약(잠금 안): 본 세대, 남은 sprint 틱 여부, 참여 여부, 마친 틱 수 — 다른 스레드는 이 요약만 읽는다. */
    private void updateSprintSummary(Region r) {
        r.sprintSeen = r.sprintGeneration();
        r.sprintPending = r.sprintLeft() > 0;
        r.sprintJoinedSummary = r.sprintJoined();
        r.sprintDoneSummary = r.sprintJoined() ? world.tickState().sprintTicks() - r.sprintLeft() : 0;
    }

    /**
     * sprint 중 병합 조건(잠금 안 요약으로): 둘 다 참여 중인데 마친 틱 수가 다르면 잠깐 미룬다. lockstep 이라 차이는 1 이하이고
     * 뒤진 쪽은 전역에 막히지 않으므로 다음 한 틱 안에 같아진다(소유권이 겹치는 구간은 평소 병합 대기와 같은 한 틱).
     * 한쪽만 참여하면 미루지 않고 곧바로 합치며, 합친 region 은 참여 쪽 상태를 따른다(absorb).
     */
    private boolean sprintCompatible(Region r, Region o) {
        var ts = world.tickState();
        if (!ts.sprinting()) return true;
        int gen = ts.sprintGeneration();
        boolean jr = r.sprintSeen == gen && r.sprintJoinedSummary, jo = o.sprintSeen == gen && o.sprintJoinedSummary;
        if (!jr || !jo) return true;
        return r.sprintDoneSummary == o.sprintDoneSummary;
    }

    /**
     * /tick step 중 병합 조건(A03-03, 잠금 안 요약으로). 둘 다 참여 중이고 남은 걸음이 다르면 어느 값을 쓰든 한쪽 엔티티가 걸음을 잃거나 더 받는다.
     * 같은 박자로 도는 region 끼리는 "방금 돈 쪽이 하나 적고 상대는 이번 주기 틱을 아직 안 돈" 차이 1 뿐이고, 상대가 틱을 돌면 같아진다 —
     * 그때만 한 번 미룬다(검사하는 쪽 r 이 하나 적을 때). 그 밖의 차이(박자가 밀려 한 주기 넘게 뒤진 region)는 미뤄도 step 이 끝날 때까지
     * 같아지지 않으므로 곧바로 합치고 많이 남은 쪽을 쓴다(Region.mergeStepsFrom — 잃는 것보다 낫다). 오래 미루면 병합 대기 중인 이웃 region 이
     * 따로 틱을 돌게 되므로 미룸은 한 주기로 묶는다.
     * 한쪽이 양보(yielded)했으면 미루지 않는다 — 양보한 region 은 다시 돌지 않아 영영 같아지지 않는다(정지가 풀릴 때까지 멈춤, 검토 B1).
     */
    private boolean stepCompatible(Region r, Region o) {
        var ts = world.tickState();
        return stepCompatible(ts.frozen(), ts.generation(), ts.requestedSteps(),
                r.stepSeen, r.stepJoinedSummary, r.stepLeftSummary, r.yielded,
                o.stepSeen, o.stepJoinedSummary, o.stepLeftSummary, o.yielded);
    }

    /** 위 판정의 순수 함수(시험용). 아직 이번 세대를 못 본 region 은 요청 걸음을 다 남긴 참여자로 본다. */
    static boolean stepCompatible(boolean frozen, int g, int req, int rSeen, boolean rJoined, int rLeft, boolean rYielded,
                                  int oSeen, boolean oJoined, int oLeft, boolean oYielded) {
        if (!frozen) return true;   // 정지가 아니면 걸음을 쓰지 않는다
        if (rYielded || oYielded) return true;
        boolean jr = rSeen != g || rJoined, jo = oSeen != g || oJoined;
        if (!jr || !jo) return true;
        int lr = rSeen != g ? req : rLeft, lo = oSeen != g ? req : oLeft;
        return lo - lr != 1;
    }

    /** sprint 가 끝난 뒤 남은 region 이 미룬 병합을 다시 보게 깨우는 주기(나노초) — 전역을 기다린 region 의 재시도 간격도 같다. */
    static final long SPRINT_HOLD_NANOS = 100_000L;

    private void resolveMerges(Region r) {
        if (r.pendingMerges.isEmpty()) return;
        List<Region> deferred = null;
        try {
            deferred = resolveMerges(r, null);
        } finally {
            if (deferred != null) r.pendingMerges.addAll(deferred);
        }
    }

    /**
     * 수동 시계 병합 조건(잠금 안): 마친 시험 틱 수가 같아야 한다. 틱 중인 상대는 지금 도는 시험 틱까지 센다 — 그렇지 않으면
     * 쉬던 쪽이 양보한 뒤 상대가 틱을 마쳐 수가 달라지고, 양보한 region 은 다시 돌지 않아 영영 흡수되지 않는다.
     */
    private boolean manualCompatible(Region r, Region o) {
        if (!manualClock) return true;
        long ro = r.manualDone + (r.ticking && r.manualPass ? 1 : 0);
        long oo = o.manualDone + (o.ticking && o.manualPass ? 1 : 0);
        return ro == oo;
    }

    /** 미룬 병합 상대 목록(없으면 null)을 돌려준다. */
    private List<Region> resolveMerges(Region r, List<Region> deferred) {
        while (!r.pendingMerges.isEmpty()) {
            var it = r.pendingMerges.iterator();
            Region o = resolve(it.next());
            it.remove();
            if (o == null || o == r || !o.alive) continue;
            if (!sprintCompatible(r, o) || !stepCompatible(r, o) || !manualCompatible(r, o)) {   // 참여 region 끼리(수동 시계면 모두) 마친 틱이 다르면 한 틱 미룬다
                if (deferred == null) deferred = new ArrayList<>();
                deferred.add(o);
                continue;
            }
            if (o.ticking) {
                r.yielded = true;
                o.pendingMerges.addAll(r.pendingMerges);
                o.pendingMerges.remove(o);
                o.pendingMerges.add(r);
                r.pendingMerges.clear();
                return deferred;
            }
            absorb(r, o);
        }
        return deferred;
    }

    /** o 를 r 로 흡수(둘 다 쉬는 중, 잠금 안). */
    private void absorb(Region r, Region o) {
        // 주인 바꾸기와 o 큐 옮기기를 생산자에게 한 번에 보이게(쓰기 잠금): 바뀐 주인을 본 새 작업은 옮겨진 옛 작업 뒤에 선다.
        // r 큐에는 r 구역 작업만 있으므로(같은 불변식) o 작업을 그 뒤에 붙여도 청크마다 순서는 그대로다.
        // 데이터 옮기기는 쓰기 잠금 밖에서(생산자는 o 큐에만 넣는다 — 아래에서 함께 옮긴다). 그동안 넷티 스레드 작업 넣기가 멈추지 않게.
        r.absorbData(o);
        r.adoptSprintFrom(o);   // 참여하지 않던 쪽이 흡수하면 참여 쪽 sprint 상태를 이어받는다
        var wl = route.writeLock();
        wl.lock();
        try {
            o.alive = false;
            o.mergedInto = r;
            regions.remove(o);
            for (long sk : o.sections) {
                Section s = sections.get(sk);
                if (s != null) s.owner = r;
                r.sections.add(sk);
            }
            r.deadSections += o.deadSections;
            o.sections.clear();
            for (Region p : o.pendingMerges) if (resolve(p) != r) r.pendingMerges.add(p);
            o.pendingMerges.clear();
            reroute(o, r);
        } finally {
            wl.unlock();
        }
        if (o.yielded) o.yielded = false;
    }

    /** 죽은 구역을 지우고 남은 구역을 반경 인접으로 묶어, 둘 이상이면 나눈다(잠금 안, r 은 쉬는 중). */
    private void split(Region r) {
        // 구역 지우기·주인 바꾸기와 큐 옮기기를 생산자에게 한 번에 보이게(쓰기 잠금 — absorb 와 같은 까닭)
        var wl = route.writeLock();
        wl.lock();
        try {
            splitLocked(r);
        } finally {
            wl.unlock();
        }
    }

    /** r 큐에서 이제 r 것이 아닌 칸의 작업을 넣은 순서대로 지금 주인에게 보낸다(쓰기 잠금 안). r 에 남는 작업 순서도 그대로다. */
    private void rerouteForeign(Region r) {
        List<Region.Task> pending = new ArrayList<>();
        Region.Task t;
        while ((t = r.inbox.poll()) != null) pending.add(t);
        for (Region.Task task : pending) {
            if (task.run() instanceof RegionWide || owns(r, chunkX(task.chunkKey()), chunkZ(task.chunkKey()))) r.inbox.add(task);
            else enqueue(task.chunkKey(), task.run(), task.urgent(), task.command());
        }
    }

    private void splitLocked(Region r) {
        long now = System.nanoTime();
        boolean removed = false;
        int stillDead = 0;
        List<Long> live = new ArrayList<>();
        Set<Long> anchored = new HashSet<>();   // 플레이어가 선 구역은 청크가 없어도 남긴다(텔레포트 직후 등)
        for (var p : r.players().values()) {
            ChunkPos c = p.chunkPos();
            anchored.add(sectionKeyOfChunk(c.x(), c.z()));
        }
        for (long sk : r.sections) {
            Section s = sections.get(sk);
            if (s == null) continue;
            if (s.removable(now) && !anchored.contains(sk)) {
                sections.remove(sk);
                removed = true;
            } else {
                live.add(sk);
                if (s.present == 0) stillDead++;
            }
        }
        r.sections.retainAll(new HashSet<>(live));
        r.deadSections = stillDead;   // 아직 유예 중인 빈 구역은 다음 계산 때 다시 본다
        if (live.isEmpty()) {
            if (r.isIdleEmpty()) kill(r);   // 아니면(지연 작업·ack 가 남음) 다음 계산 때 다시 본다
            else if (removed) rerouteForeign(r);   // 지운 구역 칸의 작업은 새 주인에게(남겨 두면 나중에 그 칸의 새 작업 뒤로 밀린다)
            return;
        }
        // 연결 성분(반경 안 = 인접)
        Set<Long> left = new HashSet<>(live);
        List<Set<Long>> parts = new ArrayList<>();
        while (!left.isEmpty()) {
            long start = left.iterator().next();
            Set<Long> part = new HashSet<>();
            ArrayDeque<Long> q = new ArrayDeque<>();
            q.add(start);
            left.remove(start);
            while (!q.isEmpty()) {
                long k = q.poll();
                part.add(k);
                int sx = chunkX(k), sz = chunkZ(k);
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        long n = chunkKey(sx + dx, sz + dz);
                        if (left.remove(n)) q.add(n);
                    }
                }
            }
            parts.add(part);
        }
        if (parts.size() == 1) {
            if (removed) rerouteForeign(r);
            return;
        }
        parts.sort((a, b) -> Integer.compare(b.size(), a.size()));   // 가장 큰 성분은 원래 region 이 갖는다
        r.settleLightBeforeSplit();   // 빛 작업 모드: 주인을 바꾸기 전에 밀린 빛을 끝낸다(끄면 아무것도 안 함)
        Map<Long, Region> target = new HashMap<>();
        List<Region> created = new ArrayList<>();
        long splitNow = System.nanoTime();
        for (int i = 1; i < parts.size(); i++) {
            Region n = new Region(++nextId, world);
            n.manualDone = r.manualDone;   // 수동 시계: 부모가 마친 시험 틱 수
            n.inheritSteps(r.stepGeneration(), r.stepsLeft(), r.stepJoined());   // 나뉜 조각은 부모의 남은 걸음·참여 여부를 물려받는다
            n.inheritSprint(r.sprintGeneration(), r.sprintLeft(), r.sprintJoined());   // sprint 틱도
            // 방금 돈 틱의 다음 — 나뉜 조각이 곧바로 한 번 더 돌지 않게(부모가 밀렸으면 부모처럼 지금). sprint 중이면 부모처럼 곧바로
            n.nextTickNanos = r.sprintLeft() > 0 || manualClock ? r.nextTickNanos : nextDueAfterTick(r.nextTickNanos, tickNanos, splitNow);
            regions.add(n);
            created.add(n);
            for (long sk : parts.get(i)) {
                target.put(sk, n);
                r.sections.remove(sk);
                n.sections.add(sk);
                sections.get(sk).owner = n;
            }
        }
        r.deadSections = countDead(r);
        for (Region n : created) n.deadSections = countDead(n);
        r.splitData(created, chunkKey -> target.get(sectionKeyOfChunk(chunkKey)));
        // 큐에 남은 작업도 구역을 따라 보낸다(먼저 모두 꺼낸 뒤 — r 에 남을 작업이 다시 들어와도 무한히 돌지 않게).
        // region 단위 작업은 조각마다 한 번씩.
        List<Region.Task> pending = new ArrayList<>();
        Region.Task t;
        while ((t = r.inbox.poll()) != null) pending.add(t);
        for (Region.Task task : pending) {
            if (task.run() instanceof RegionWide w) {
                r.inbox.add(task);
                for (Region n : created) {
                    w.fork();
                    n.inbox.add(task);
                }
            } else {
                enqueue(task.chunkKey(), task.run(), task.urgent(), task.command());
            }
        }
        for (Region n : created) schedule(n);
        log.debug("[REGION] #{} 를 {} 개로 나눔", r.id, parts.size());
    }

    private int countDead(Region r) {
        int n = 0;
        for (long sk : r.sections) {
            Section s = sections.get(sk);
            if (s != null && s.present == 0) n++;
        }
        return n;
    }

    private void kill(Region r) {
        if (r.drainPass) {
            r.drainPass = false;
            PENDING_DRAINS.decrementAndGet();
        }
        var wl = route.writeLock();
        wl.lock();
        try {
            r.alive = false;
            regions.remove(r);
            reroute(r, null);
        } finally {
            wl.unlock();
        }
    }

    // ------------------------------------------------------------------ 빌림(RegionBorrow — 전역 스레드의 옛 "주 스레드" 코드)

    /**
     * 빌리기(빌림 구간을 가진 스레드 — 전역 스레드, 또는 틱 중인 region 스레드 — 가 잠금 밖에서 부른다): r(합쳐졌으면 흡수한 쪽)이 틱 사이가 되기를
     * 기다려 이 스레드가 쥔다 — 워커가 틱을 꺼낼 때처럼 ticking·tickThread 를 세우고 대기열에서 뺀다. 기다리는 동안 워커는 그 region 의 새 틱을
     * 꺼내지 않는다(틱을 마친 그 자리에서 넘겨받는다).
     * 그 region 의 주인이 이 장치 안에서 다른 region 을 기다리며 서 있으면(빌려 줄 수 있음) 기다리지 않고 잠깐 넘겨받는다(빌려 주기, {@link RegionBorrow}).
     * 쥔 region 을, 못 쥐면(죽음·닫힘·한도 초과·인터럽트·풀 수 없는 서로 기다림) null — 까닭이 있으면 why[0] 에 적는다.
     * 이 스레드가 남에게 빌려 준 region 이 있으면 그것이 다 돌아올 때까지는 (성공이든 실패든) 돌아가지 않는다.
     */
    Region borrow(Region r, long waitNanos, String[] why, RegionBorrow.Party me) {
        if (lock.isHeldByCurrentThread()) return null;   // 잠금을 쥔 채 기다리면 틱을 마치는 워커가 잠금을 못 잡는다
        Thread meT = me.thread();
        boolean onGlobal = org.domi.furnace.server.sched.GlobalThread.isGlobalThread();
        long start = System.nanoTime();
        long deadline = start + waitNanos;
        long nextLockCheck = start + LOCK_CHECK_NANOS;
        Region wanted = null, got = null;
        long cycleSince = 0L;   // 풀 수 없는 서로 기다림을 처음 본 시각(0 = 안 봄)
        int lockSeen = 0;
        boolean interrupted = false;
        lock.lock();
        borrowWaiters++;
        try {
            while (true) {
                Region cur = resolve(r);
                if (closed || cur == null || !cur.alive) break;
                if (cur.tickThread == meT) {   // 이미 쥐었다(빌려 준 것이 돌아오면 그대로 돌아간다)
                    if (me.tryResume()) {
                        got = cur;
                        break;
                    }
                } else {
                    if (cur != wanted) {
                        if (wanted != null) unwant(wanted);
                        wanted = cur;
                        cur.borrowWanted++;
                    }
                    if (!cur.ticking && !cur.yielded) {
                        if (me.tryResume()) {   // 빌려 준 것이 아직 안 돌아왔으면 쥐지 않고 더 기다린다
                            cur.borrowWanted--;
                            wanted = null;
                            if (cur.queued) {
                                queue.remove(cur);
                                cur.queued = false;
                                publishHead();
                            }
                            cur.ticking = true;
                            cur.borrowed = true;
                            cur.tickThread = meT;
                            if (cur.level() != null) cur.level().chunkUnloaded();   // 지난 틱 뒤 합치기·나누기가 있었을 수 있다(drain 차례와 같다)
                            got = cur;
                            break;
                        }
                    } else {
                        // 이 스레드가 쥔 region 에 양보하고 기다리는 중이면 쥔 쪽이 지금 흡수한다(쥔 region 은 틱 사이다) — 아니면 돌려줄 때까지 서로 기다린다
                        if (cur.yielded && absorbIntoBorrowed(meT)) continue;
                        Thread other = cur.tickThread;
                        // 주인이 이 장치 안에서 기다리며 서 있다 — 그 사이 잠깐 넘겨받는다(주인은 돌려받을 때까지 서 있다).
                        // 주인이 모니터를 쥔 채 서 있는지는 처음 넘겨받으려 할 때 한 번 잰다(비싸다 — 이 Regionizer 잠금을 놓고 잰 뒤 다시 본다)
                        if (other != null && cur.ticking && me.needsHolderCheck(other)) {
                            lock.unlock();
                            try {
                                me.measureHolder(other);
                            } finally {
                                lock.lock();
                            }
                            continue;
                        }
                        if (other != null && cur.ticking && me.tryLoan(cur, other)) {
                            cur.borrowWanted--;
                            wanted = null;
                            got = cur;
                            break;
                        }
                        if (onGlobal && other != null && org.domi.furnace.api.concurrent.GlobalWait.isWaiting(other)) {
                            why[0] = Lang.t("watchdog.wait-global", other.getName());
                            break;
                        }
                        long now = System.nanoTime();
                        if (other != null && now - nextLockCheck >= 0) {   // 잠금 주인 확인은 비싸서 가끔만
                            nextLockCheck = now + LOCK_CHECK_NANOS;
                            // 이 Regionizer 잠금을 놓고 본다(그 잠금을 잠깐 기다리는 것은 서로 기다림이 아니다). 엇갈린 관측을 거르려 두 번 연달아(10ms 간격) 맞을 때만
                            boolean onMyLock;
                            lock.unlock();
                            try {
                                onMyLock = waitsOnLockOf(other, meT);
                            } finally {
                                lock.lock();
                            }
                            if (onMyLock) {
                                if (++lockSeen >= 2) {
                                    why[0] = Lang.t("watchdog.wait-lock", other.getName());
                                    break;
                                }
                            } else {
                                lockSeen = 0;
                            }
                        }
                        me.park(cur);
                        // 빌려 주기로 풀 수 없는 서로 기다림(누군가 잠금을 쥔 채 기다린다 등) — 엇갈린 관측이 아니게 CYCLE_CONFIRM 동안 줄곧 볼 때만
                        if (other != null && me.deadlocked(other)) {
                            long now2 = System.nanoTime();
                            if (cycleSince == 0L) cycleSince = now2;
                            else if (now2 - cycleSince >= CYCLE_CONFIRM_NANOS) {
                                why[0] = Lang.t("borrow.cycle", other.getName());
                                break;
                            }
                        } else {
                            cycleSince = 0L;
                        }
                    }
                }
                long left = deadline - System.nanoTime();
                if (left <= 0) {
                    Thread other = cur.tickThread;
                    why[0] = Lang.t(other == null ? "watchdog.tick-timeout" : "watchdog.tick-timeout-at", waitNanos / 1_000_000L, other == null ? "" : other.getName(), other == null ? "" : topFrame(other));
                    break;
                }
                org.domi.furnace.server.net.LoopWakes.beforeWait();
                me.park(cur);
                try {
                    borrowable.awaitNanos(Math.min(left, 1_000_000L));
                } catch (InterruptedException e) {
                    interrupted = true;
                    break;
                }
            }
            // 빌려 준 것이 다 돌아올 때까지는 돌아가지 않는다 — 그 사이 다른 스레드가 이 스레드의 region 을 쓰고 있다(돌려주는 쪽은 자기 차례 끝에 돌려준다)
            long since = System.nanoTime();
            while (!me.tryResume()) {
                me.park(null);
                try {
                    borrowable.awaitNanos(1_000_000L);
                } catch (InterruptedException e) {
                    interrupted = true;
                }
                if (System.nanoTime() - since > LOAN_WARN_NANOS) {
                    since = System.nanoTime();
                    log.warn(Lang.t("borrow.loan-slow", meT.getName(), LOAN_WARN_NANOS / 1_000_000L));
                }
            }
            return got;
        } finally {
            if (wanted != null) unwant(wanted);
            borrowWaiters--;
            lock.unlock();
            if (interrupted) Thread.currentThread().interrupt();
        }
    }

    /** 풀 수 없는 서로 기다림을 이만큼 줄곧 보면 포기한다(남이 빌려 줄 수 있는지 재는 사이의 엇갈린 관측을 거른다). */
    private static final long CYCLE_CONFIRM_NANOS = 20_000_000L;

    /** 빌려 준 region 이 이만큼 넘게 안 돌아오면 경고한다(돌려받을 때까지 기다리는 것은 그대로). */
    private static final long LOAN_WARN_NANOS = 5_000_000_000L;

    /** 지금 스레드가 (어느 차원이든) 틱·drain 중인 region 을 쥐고 있는가 — 느린 길(빌림 구간을 처음 열 때)에서만 부른다. */
    public static boolean ownsRunningRegion() {
        for (Regionizer rz : LIVE) if (rz.ownedByCurrentThread() != null) return true;
        return false;
    }

    /** 빌려 받은 region 을 빌려 준 스레드에게 돌려준다(빌려 받은 스레드, 잠금 밖에서). */
    void returnLoan(Region r, Thread lender, Runnable lenderRelease) {
        lock.lock();
        try {
            if (r.tickThread == Thread.currentThread()) r.tickThread = lender;
            if (r.loanDepth > 0) r.loanDepth--;
            lenderRelease.run();
        } finally {
            if (borrowWaiters > 0) borrowable.signalAll();
            lock.unlock();
        }
    }

    /** 빌리러 기다리는 동안 잠금 주인을 확인하는 간격. */
    private static final long LOCK_CHECK_NANOS = 10_000_000L;

    /** t 가 owner 가 쥔 모니터·잠금(AQS)을 기다리는 중인가. */
    private static boolean waitsOnLockOf(Thread t, Thread owner) {
        try {
            var info = java.lang.management.ManagementFactory.getThreadMXBean().getThreadInfo(t.threadId());
            return info != null && info.getLockOwnerId() == owner.threadId();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** 경고용: t 가 지금 서 있는 첫 프레임. */
    private static String topFrame(Thread t) {
        StackTraceElement[] st = t.getStackTrace();
        return st.length == 0 ? "?" : st[0].toString();
    }

    /** 빌리기를 그만둔다(잠금 안): 기다리는 동안 워커가 지운 대기열 자리를 되살린다. */
    private void unwant(Region r) {
        if (--r.borrowWanted == 0 && !r.ticking) schedule(r);
    }

    /**
     * me 가 빌려 쥔 region 들이, 그쪽에 양보하고 기다리는 쉬는 병합 상대를 흡수한다(잠금 안). 쥔 region 은 틱 사이라 흡수해도 된다.
     * 그래서 구간 도중에 쥔 region 이 커질 수 있다(엔티티·플레이어 목록이 늘어난다 — Region.mine 의 "틱 중에도 더해질 수는 있다"와 같다).
     * resolveMerges 와 달리 틱 중인 상대에게 쥔 region 이 양보하지는 않는다(쥔 채로 양보하면 돌려줄 때 대기열에 못 돌아온다). 하나라도 흡수했으면 참.
     */
    private boolean absorbIntoBorrowed(Thread me) {
        boolean any = false;
        for (Region h : new ArrayList<>(regions)) {
            if (!h.borrowed || h.tickThread != me || !h.alive || h.loanDepth > 0 || h.pendingMerges.isEmpty()) continue;   // 빌려 받은 region 은 주인 것이라 키우지 않는다
            for (Region p : new ArrayList<>(h.pendingMerges)) {
                Region o = resolve(p);
                if (o == null || o == h || !o.alive) {
                    h.pendingMerges.remove(p);
                    continue;
                }
                if (o.ticking || !sprintCompatible(h, o) || !stepCompatible(h, o) || !manualCompatible(h, o)) continue;
                h.pendingMerges.remove(p);
                absorb(h, o);
                any = true;
            }
        }
        return any;
    }

    /**
     * 명령 큐(전역 스레드)의 짧은 작업을 보내지 않고 이 자리에서 돌린다 — 함수 파일의 setblock 처럼 한 줄마다 두 번씩 스레드를 오가는 비용(한 줄 약 29µs)이
     * 일 자체보다 컸다. 기다리지 않는다: 주인 region 이 지금 쉬고 있고, 틱 때가 안 됐고, 이 스레드가 먼저 보낸 급한 작업이 남아 있지 않고(순서),
     * 명령 큐 예산(CommandDrainGate)이나 다음 전역 틱까지 여유가 남았을 때만 돌리고 참. 아니면 거짓 — 부른 쪽이 예전처럼 보낸다. 도는 자리는 drain 차례와 같다(틱 사이).
     */
    boolean runIdleNow(long chunkKey, java.util.function.Consumer<Region> task) {
        if (!CommandDrainGate.inScope() || !CommandDrainGate.open() && !CommandDrainGate.spare() || !org.domi.furnace.server.sched.GlobalThread.isGlobalThread()
                || RegionBorrow.active() || lock.isHeldByCurrentThread()) return false;
        int cx = chunkX(chunkKey), cz = chunkZ(chunkKey);
        Region r = ownerOf(cx, cz);
        if (r == null || r.ticking || r.hasUrgentTask()) return false;
        long start = System.nanoTime();
        lock.lock();
        try {
            if (closed || closing || ownerOf(cx, cz) != r || !r.alive || r.ticking || !r.queued || r.yielded || r.drainPass || r.borrowWanted > 0
                    || start - r.nextTickNanos >= 0) return false;
            queue.remove(r);
            r.queued = false;
            publishHead();
            r.ticking = true;
            r.borrowed = true;
            r.tickThread = Thread.currentThread();
        } finally {
            lock.unlock();
        }
        try {
            RegionBorrow.runHeld(r, () -> r.runIdleTask(task));   // 끝나면 giveBack
        } finally {
            CommandDrainGate.charge(System.nanoTime() - start);
        }
        return true;
    }

    /**
     * 빌린 region 을 돌려준다(빌린 스레드, 잠금 밖에서): 쉬는 상태로 되돌리고, 그 사이 양보하고 기다린 병합 상대를 흡수하고, 대기열에 다시 넣는다.
     * 틱을 돌지 않았으므로 다음 틱 시각은 그대로다(늦었으면 곧바로 돈다).
     */
    void giveBack(Region r) {
        lock.lock();
        try {
            if (!r.borrowed || r.tickThread != Thread.currentThread()) return;
            r.borrowed = false;
            r.ticking = false;
            r.tickThread = null;
            dropDelayedIfClosing(r);
            resolveMerges(r);
            if (r.alive && !r.yielded) schedule(r);
            if (r.alive && r.drainWanted()) urgentArrived(r, true);
        } catch (Throwable t) {
            SafeLog.error(log, "world.borrow-return-failed", r.id, t);
        } finally {
            if (borrowWaiters > 0) borrowable.signalAll();
            lock.unlock();
        }
    }

    // ------------------------------------------------------------------ 상태

    /**
     * /tick sprint 끝 판정(전역 스레드): 살아 있는 모든 region 이 그 sprint 세대를 보고 sprint 틱을 다 돌았으면 참.
     * 게임 틱을 돌지 않는 월드(시작 전)는 참. 세대 요약은 틱 뒤 잠금 안에서 남긴 것을 읽는다.
     */
    /**
     * lockstep(전역 스레드): 이 sprint 에 참여하는 region 들이 마친 sprint 틱 수의 최솟값. 아직 세대를 못 본 region 은 0,
     * 참여하지 않는 region·흡수 대기 region 은 빼고, 없으면 Long.MAX_VALUE. 게임 틱을 돌지 않는 월드도 MAX.
     */
    public long sprintMinDone(int generation) {
        if (!gameTicks) return Long.MAX_VALUE;
        lock.lock();
        try {
            long min = Long.MAX_VALUE;
            for (Region r : regions) {
                if (!r.alive || r.yielded) continue;
                if (r.sprintSeen != generation) min = 0;
                else if (r.sprintJoinedSummary) min = Math.min(min, r.sprintDoneSummary);
            }
            return min;
        } finally {
            lock.unlock();
        }
    }

    public boolean sprintDone(int generation) {
        if (!gameTicks) return true;
        lock.lock();
        try {
            for (Region r : regions) {
                if (r.alive && !r.yielded && (r.sprintSeen != generation || r.sprintPending)) return false;
            }
            return true;
        } finally {
            lock.unlock();
        }
    }

    // ------------------------------------------------------------------ 관측 조회(/furnace, 워치독)

    /** 틱 소요 시간 분포(최근 표본 최대 512개 + 가동 이후 최대). */
    public org.domi.furnace.server.sched.TickTimeRing.Stats tickTimes() { return tickRing.stats(); }

    /** 벤치용: 틱 소요 시간 고리(틱 번호로 구간을 잘라 본다). */
    org.domi.furnace.server.sched.TickTimeRing tickRing() { return tickRing; }

    /** region 한 개의 관측 사본. thread 는 지금 틱 중인 워커 이름(쉬면 null), runningNanos 는 그 틱이 돈 시간. */
    public record RegionInfo(int id, int sections, int chunks, int inbox, String thread, long runningNanos,
                             long lastTickNanos, long maxTickNanos, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ,
                             int players) {}

    /** 살아 있는 region 들의 관측 사본(잠금 안에서 값만 복사한다 — region 상태는 만지지 않는다). */
    public List<RegionInfo> regionInfos() {
        long now = System.nanoTime();
        List<RegionInfo> out = new ArrayList<>();
        lock.lock();
        try {
            for (Region r : regions) out.add(info(r, now));
        } finally {
            lock.unlock();
        }
        return out;
    }

    /** 이 차원의 예약 틱 수(바닐라 LevelTicks#count) — region 마다 마지막 게임 틱 끝에 잰 값의 합. 아무 스레드. */
    public int observedScheduledTicks(boolean fluid) {
        int n = 0;
        lock.lock();
        try {
            for (Region r : regions) n += fluid ? r.observedFluidTicks : r.observedBlockTicks;
        } finally {
            lock.unlock();
        }
        return n;
    }

    /** region 하나의 관측 사본(잠금 안). */
    private RegionInfo info(Region r, long now) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (long key : r.sections) {
            Section sec = sections.get(key);
            if (sec == null) continue;
            int sx = (int) (key >> 32) << shift, sz = (int) key << shift;
            minX = Math.min(minX, sx);
            minZ = Math.min(minZ, sz);
            maxX = Math.max(maxX, sx + (1 << shift) - 1);
            maxZ = Math.max(maxZ, sz + (1 << shift) - 1);
        }
        Thread t = r.tickThread;
        Long started = running.get(r);
        return new RegionInfo(r.id, r.sections.size(), r.present.size(), r.inbox.size(), t == null ? null : t.getName(),
                started == null ? 0 : now - started, r.lastTickNanos, r.maxTickNanos, minX, minZ, maxX, maxZ, r.observedPlayers);
    }

    /** region 틱 시간 창별 소요 시간(/mspt). */
    public org.domi.furnace.server.sched.TickWindows tickWindows() { return tickWindows; }

    /** /tps 용: region 하나의 최근 틱 속도. tps 는 TickStartRing.rate 값. */
    public record RegionRate(RegionInfo region, double tps) {}

    /**
     * 최근 windowNanos 동안 틱 속도가 가장 낮은 region(같으면 id 가 작은 쪽). 기록이 minHistoryNanos 보다 짧은 region(막 생긴 region)은
     * 빼고, 잴 수 있는 region 이 없으면 null. 잠금 안에서 각 region 의 시작 시각 고리만 읽는다.
     */
    public RegionRate slowestRegion(long now, long windowNanos, long minHistoryNanos) {
        lock.lock();
        try {
            Region worst = null;
            double worstTps = Double.NaN;
            for (Region r : regions) {
                if (!r.alive || r.yielded) continue;
                double tps = r.tickStarts.rate(now, windowNanos, minHistoryNanos);
                if (Double.isNaN(tps)) continue;
                if (worst == null || tps < worstTps || (tps == worstTps && r.id < worst.id)) {
                    worst = r;
                    worstTps = tps;
                }
            }
            return worst == null ? null : new RegionRate(info(worst, now), worstTps);
        } finally {
            lock.unlock();
        }
    }

    /**
     * 활성 region(플레이어가 있는 region) 요약 — /tps·getTPS 용. 잴 수 있는(기록 minHistory 이상) region 만 센다.
     * weightedSum = Σ(플레이어 수 × TPS), 평균은 weightedSum / activePlayers. slowestAny 는 플레이어 없는 region 까지 포함한 최저.
     */
    public record ActiveSummary(int activeRegions, int activePlayers, double weightedSum, double slowestActive, double slowestAny) {
        public static final ActiveSummary NONE = new ActiveSummary(0, 0, 0, Double.NaN, Double.NaN);

        /** 여러 차원의 요약을 합친다. */
        public ActiveSummary plus(ActiveSummary o) {
            return new ActiveSummary(activeRegions + o.activeRegions, activePlayers + o.activePlayers, weightedSum + o.weightedSum,
                    minNaN(slowestActive, o.slowestActive), minNaN(slowestAny, o.slowestAny));
        }

        /** 플레이어 가중 평균(활성 region 이 없으면 NaN). */
        public double weightedAverage() { return activePlayers == 0 ? Double.NaN : weightedSum / activePlayers; }

        private static double minNaN(double a, double b) { return Double.isNaN(a) ? b : Double.isNaN(b) ? a : Math.min(a, b); }
    }

    /** 활성 region 요약(잠금 안에서 각 region 의 시작 시각 고리·플레이어 수만 읽는다). */
    public ActiveSummary activeSummary(long now, long windowNanos, long minHistoryNanos) {
        lock.lock();
        try {
            int regionsN = 0, playersN = 0;
            double sum = 0, slowActive = Double.NaN, slowAny = Double.NaN;
            for (Region r : regions) {
                if (!r.alive || r.yielded) continue;
                double tps = r.tickStarts.rate(now, windowNanos, minHistoryNanos);
                if (Double.isNaN(tps)) continue;
                slowAny = Double.isNaN(slowAny) ? tps : Math.min(slowAny, tps);
                int p = r.observedPlayers;
                if (p <= 0) continue;
                regionsN++;
                playersN += p;
                sum += p * tps;
                slowActive = Double.isNaN(slowActive) ? tps : Math.min(slowActive, tps);
            }
            return new ActiveSummary(regionsN, playersN, sum, slowActive, slowAny);
        } finally {
            lock.unlock();
        }
    }

    /** 플러그인 API 용: 관측 사본에 최근 틱 속도(window 동안)를 더한 값. */
    public record RegionView(RegionInfo info, double tps) {}

    /** 모든 살아 있는 region 의 보기(id 순, 잠금 안에서 값만 복사). */
    public List<RegionView> regionViews(long windowNanos, long minHistoryNanos) {
        long now = System.nanoTime();
        List<RegionView> out = new ArrayList<>();
        lock.lock();
        try {
            for (Region r : regions) out.add(new RegionView(info(r, now), r.tickStarts.rate(now, windowNanos, minHistoryNanos)));
        } finally {
            lock.unlock();
        }
        out.sort(java.util.Comparator.comparingInt(v -> v.info().id()));
        return out;
    }

    /** 그 청크 구역의 주인 region 보기(없으면 null). */
    public RegionView regionViewAt(int cx, int cz, long windowNanos, long minHistoryNanos) {
        long now = System.nanoTime();
        lock.lock();
        try {
            Section s = sections.get(sectionKeyOfChunk(cx, cz));
            Region r = s == null ? null : resolve(s.owner);
            if (r == null || !r.alive) return null;
            return new RegionView(info(r, now), r.tickStarts.rate(now, windowNanos, minHistoryNanos));
        } finally {
            lock.unlock();
        }
    }

    /** 대기열에 든 region 수(틱 차례를 기다리는 것 — 잠금 안). */
    public int queuedRegions() {
        lock.lock();
        try {
            return queue.size();
        } finally {
            lock.unlock();
        }
    }

    /** 이 차원 풀의 워커 스레드 이름·상태. */
    public List<String[]> workerStates() { return pool.workerStates(); }

    /**
     * 워치독용(잠금 없음): 지금 틱 중인 region 중 가장 오래 돈 시간과, 큐 머리가 마감을 넘긴 시간 중 큰 값. 아무 문제 없으면 0 이하.
     * 큐 머리 지연은 워커가 모두 막혔을 때 드러난다.
     */
    public long stalledNanos(long now) {
        long worst = 0;
        for (Long started : running.values()) worst = Math.max(worst, now - started);
        long hd = headDue;
        if (hd != Long.MAX_VALUE) worst = Math.max(worst, now - hd);
        return worst;
    }

    /** 워치독용: 가장 오래 틱 중인 region 의 워커 스레드(없으면 null). */
    public Thread longestRunningThread(long now) {
        long worst = -1;
        Thread t = null;
        for (var e : running.entrySet()) {
            long d = now - e.getValue();
            if (d > worst) {
                worst = d;
                t = e.getKey().tickThread;
            }
        }
        return t;
    }

    public String dimension() { return world.dimension(); }

    /** 살아 있는 region 수(잠금 안 — 테스트·모니터링). */
    public int regionCount() {
        lock.lock();
        try {
            return regions.size();
        } finally {
            lock.unlock();
        }
    }

    /** 살아 있는 region 목록 사본(테스트·모니터링, 빌림 구간에서 모든 region 을 동기로 훑을 때). */
    public List<Region> regionsSnapshot() {
        lock.lock();
        try {
            return new ArrayList<>(regions);
        } finally {
            lock.unlock();
        }
    }

    /** 진단용 상태 문자열. */
    String debugState() {
        lock.lock();
        try {
            StringBuilder b = new StringBuilder();
            for (Region r : regions) {
                b.append("#").append(r.id).append(" alive=").append(r.alive).append(" ticking=").append(r.ticking)
                        .append(" yielded=").append(r.yielded).append(" queued=").append(r.queued).append(" inbox=").append(r.inbox.size())
                        .append(" sections=").append(r.sections).append(" pending=");
                for (Region p : r.pendingMerges) b.append(p.id).append(p.alive ? "" : "(dead)").append(',');
                b.append('\n');
            }
            b.append("queue=").append(queue.size()).append(" sections=");
            sections.forEach(s -> b.append(s.key).append(','));
            return b.toString();
        } finally {
            lock.unlock();
        }
    }

    /** 이 차원을 풀에서 뗀다. 돌던 틱은 끝까지 돌고(다음 예약은 거절) 풀이 이 차원 것이면 워커도 멈춘다(join 1초 상한). */
    void close() {
        lock.lock();
        try {
            closed = true;
            headDue = Long.MAX_VALUE;
        } finally {
            lock.unlock();
        }
        LIVE.remove(this);
        pool.unregister(this);   // 잠금을 놓은 뒤(R1)
        if (ownsPool) pool.close();
        // 큐에 남은 작업은 이제 돌 곳이 없다 — 기다리는 쪽에 거절을 알린다(쓰기 잠금: 이 뒤로 넣는 작업은 offer 가 막는다).
        // 틱 중이 아닌 region 의 지연 작업도 같다(틱 중인 region 은 그 틱을 마칠 때 dropDelayedIfClosing 이 한다).
        List<java.util.function.Consumer<Region>> dropped = new ArrayList<>();
        var wl = route.writeLock();
        lock.lock();   // regions 는 lock 이 지킨다(순서: lock → route, 합치기와 같다)
        wl.lock();
        try {
            closing = true;
            for (Region r : regions) {
                Region.Task t;
                while ((t = r.inbox.poll()) != null) dropped.add(t.run());
                if (!r.ticking) {
                    dropped.addAll(r.takeDelayedAfterClose());
                    // 돌지 못할 drain 차례는 전역 수에서 되돌린다(kill 과 같다 — 남기면 helpDrainAny 가 헛걸음한다)
                    if (r.drainPass) {
                        r.drainPass = false;
                        PENDING_DRAINS.decrementAndGet();
                    }
                }
            }
        } finally {
            wl.unlock();
            lock.unlock();
        }
        for (var t : dropped) rejectDropped(t);
    }
}
