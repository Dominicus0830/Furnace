// region 틱 작업 스레드 풀. 등록된 Regionizer(차원)마다 잠금 없이 발행된 "큐 머리 마감"(headDue)을 보고 가장 이른 차원을 고르고,
// 꺼내기·끝내기만 그 차원 잠금 안에서 한다(tryTake/finishTick). 깨우기는 LockSupport.unpark — 풀에는 잠금이 없다.
// 서버 전체 하나(S4, 기본)이거나 shared-region-pool=false 면 차원마다 풀 하나(이전 방식).
// 공정성(§4.1): EDF + 머리가 2틱 넘게 밀린 차원 먼저 + 다른 차원에 할 일이 있으면 한 차원은 T-1 워커까지.
// 설계: docs/feature-parity/shared-scheduler-design-2026-10-28.md §2.1·§3·§4
package org.domi.furnace.server.world;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.domi.furnace.server.sched.PreciseWait;
import java.util.concurrent.locks.LockSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SharedScheduler implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(SharedScheduler.class);

    /** 자는 상한(안전망). 깨우기를 놓쳐도 이만큼 뒤에는 다시 고른다 — 지금 코드의 await(50ms) 와 같다. */
    static final long PARK_MAX = 50_000_000L;

    private final CopyOnWriteArrayList<Regionizer> dims = new CopyOnWriteArrayList<>();
    /** 등록·해제(표 + 선택기 배열)를 한 덩어리로 묶는 잠금. */
    private final Object dimsLock = new Object();
    static {   // catch 의 예외 종류를 미리 찾아 둔다(SafeLog.probe)
        try { throw org.domi.furnace.server.SafeLog.probe(); } catch (Throwable ignored) { }
        try { throw org.domi.furnace.server.SafeLog.probe(); } catch (OutOfMemoryError ignored) { }
    }

    private final Thread[] workers;
    private volatile boolean running = true;
    /** 자는 워커. until 은 갱신될 수 있다(N2). */
    private final ConcurrentLinkedQueue<Parked> parked = new ConcurrentLinkedQueue<>();
    private final AtomicLong wakeups = new AtomicLong();
    /** 계측: PARK 만료로 깼는데 깰 시각(until)보다 1ms 넘게 이른, 이미 지난 머리가 있었던 횟수(깨우기 유실 의심) / 만료 복귀 수 / tryTake 실패 수. */
    private final java.util.concurrent.atomic.LongAdder missedWakeups = new java.util.concurrent.atomic.LongAdder(),
            timeouts = new java.util.concurrent.atomic.LongAdder(), takeMisses = new java.util.concurrent.atomic.LongAdder(),
            loops = new java.util.concurrent.atomic.LongAdder();
    static final long MISSED_NANOS = 1_000_000L;
    private final AtomicLong waitNanos = new AtomicLong();
    /** 거친 타이머 플랫폼에서 마지막 구간을 돌며 기다릴 길이(ns). 0(리눅스 기본)이면 스핀 경로가 없다. */
    private final long spinMargin;
    /** 스핀 자리(서버 전체 1개, §5). 쓰기는 항상 min(earlier), 끝날 때만 MAX. */
    private final AtomicBoolean spinning = new AtomicBoolean();
    private volatile Thread spinner;
    private final AtomicLong spinDeadline = new AtomicLong(Long.MAX_VALUE);
    /** 스핀 자리를 잡을 남은 거친 구간 상한: 기다림 - spinMargin 이 이 이하이면 돈다. */
    static final long SPIN_HANDOFF = 1_000_000L;

    /** 시험 전용 훅(프로덕션은 null — 동작 불변). sleep ① 등록 직후 / park 복귀 직후·자기 제거 직전에 불린다. */
    volatile java.util.function.Consumer<Parked> afterRegisterHook;
    volatile java.util.function.Consumer<Parked> afterParkHook;

    /** 시험 전용: 깨우는 쪽이 p 를 뽑은 것처럼 목록에서 빼고 깨운다. */
    boolean pickForTest(Parked p) {
        boolean r = parked.remove(p);
        if (r) LockSupport.unpark(p.t);
        return r;
    }

    /** 시험 전용: p 가 아직 자는 목록에 있나(없으면 누가 뽑아 깨웠다). */
    boolean isParkedForTest(Parked p) { return parked.contains(p); }

    /** 시험 전용: 지금 자는(등록된) 워커 수. */
    int parkedCount() { return parked.size(); }

    /** 한 차원의 동시 실행 상한(다른 차원 큐에 할 일이 있을 때만). 워커 1개면 상한 없음. */
    private final int perDimCap;
    /** 굶음 판정: 머리 지연 >= 이 배수 × 그 차원 틱 주기. */
    private final int starveTicks;
    /** 같은 클래스에서 마감 차가 이 이하면 동률 — rr 로 번갈아 고른다. */
    static final long TIE_NANOS = 1_000L;
    private final java.util.concurrent.atomic.AtomicInteger rr = new java.util.concurrent.atomic.AtomicInteger();

    /** 서버 전체 공유 풀을 만들고 시작한다(시험·벤치 — 상한·굶음 값은 -Dfurnace.sched.* 또는 기본값). */
    public static SharedScheduler startShared(int threads, String name) {
        SharedScheduler p = new SharedScheduler(threads, name);
        p.start();
        return p;
    }

    /**
     * 서버 전체 공유 풀(FurnaceMain, shared-region-pool=true). dimCap 0 이면 워커 수−1, starveTicks 는 굶음 판정 틱 배수
     * (furnace.properties 의 region-pool-dim-cap·region-pool-starve-ticks).
     */
    public static SharedScheduler startShared(int threads, String name, int dimCap, int starveTicks) {
        SharedScheduler p = new SharedScheduler(threads, name, PreciseWait.spinMargin(), dimCap, starveTicks);
        p.start();
        return p;
    }

    /**
     * 시험 전용(-Dfurnace.test.sharedRegionPool=true): int 생성자로 만든 월드도 워커 수별 프로세스 공용 풀에 건다 — 기존 시험을
     * 공유 풀 모드로 다시 돌리기 위한 것. 운영 경로(FurnaceMain)는 이 값을 보지 않는다.
     */
    static final boolean TEST_SHARED = Boolean.getBoolean("furnace.test.sharedRegionPool");
    private static final java.util.concurrent.ConcurrentHashMap<Integer, SharedScheduler> TEST_POOLS = new java.util.concurrent.ConcurrentHashMap<>();

    static SharedScheduler testShared(int threads) {
        return TEST_POOLS.computeIfAbsent(Math.max(1, threads), t -> startShared(t, "furnace-region-"));
    }

    static final class Parked {
        final Thread t;
        volatile long until;

        Parked(Thread t, long until) {
            this.t = t;
            this.until = until;
        }
    }

    /** threads 개 워커를 만들고 시작한다. 이름은 name + 번호. */
    SharedScheduler(int threads, String name) { this(threads, name, PreciseWait.spinMargin()); }

    /** spinMargin 을 직접 준다(시험 — 리눅스에서도 스핀 경로를 돈다). */
    SharedScheduler(int threads, String name, long spinMargin) {
        this(threads, name, spinMargin, Integer.getInteger("furnace.sched.dimCap", 0), Integer.getInteger("furnace.sched.starveTicks", 2));
    }

    /** dimCap 0(이하) 이면 워커 수−1. */
    private SharedScheduler(int threads, String name, long spinMargin, int dimCap, int starveTicks) {
        this.spinMargin = Math.max(0L, spinMargin);
        this.workers = new Thread[Math.max(1, threads)];
        int cap = dimCap > 0 ? dimCap : workers.length - 1;
        this.perDimCap = workers.length <= 1 || cap <= 0 ? Integer.MAX_VALUE : cap;
        this.starveTicks = Math.max(1, starveTicks);
        for (int i = 0; i < workers.length; i++) {
            Thread t = new Thread(this::work, name + i);
            t.setDaemon(true);
            t.setPriority(Thread.MAX_PRIORITY - 1);   // 틱 스레드는 백그라운드 생성·저장보다 먼저 CPU 를 받는다
            workers[i] = t;
        }
    }

    /** 워커 시작(필드 할당이 끝난 뒤 — Thread.start 의 happens-before). */
    void start() {
        for (Thread t : workers) t.start();
    }

    /**
     * 표 바꾸기와 선택기 배열 갱신을 한 덩어리로 한다(임시 월드는 아무 스레드에서 동시에 올리고 내린다 — 덩어리가 아니면 늦게 쓴 옛 배열이
     * 새 차원을 지운다). 깨우기는 잠금 밖. 부르는 쪽은 차원 잠금을 쥐지 않는다.
     */
    void register(Regionizer rz) {
        synchronized (dimsLock) {
            dims.addIfAbsent(rz);
            snapshot = dims.toArray(new Regionizer[0]);
        }
        wake(rz.headDue(), rz.headHome());
    }

    void unregister(Regionizer rz) {
        synchronized (dimsLock) {
            dims.remove(rz);
            snapshot = dims.toArray(new Regionizer[0]);
        }
    }

    /** 선택기가 읽는 차원 배열(등록/해제 때만 바뀐다 — select 마다 할당하지 않는다). */
    private volatile Regionizer[] snapshot = new Regionizer[0];

    public int threadCount() { return workers.length; }

    /** 관측: 워커마다 {이름, 스레드 상태}. */
    public java.util.List<String[]> workerStates() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (Thread t : workers) out.add(new String[] {t.getName(), t.getState().name()});
        return out;
    }

    /** 등록된 차원 수. */
    public int dimensionCount() { return dims.size(); }

    /** 시험: 선택기가 보는 차원 수(등록 표와 같아야 한다). */
    int selectableCount() { return snapshot.length; }

    int perDimCap() { return perDimCap; }

    public long missedWakeups() { return missedWakeups.sum(); }

    public long timeouts() { return timeouts.sum(); }

    public long takeMisses() { return takeMisses.sum(); }

    /** 계측: 워커가 고르기(select)를 돈 횟수 — 자지 않고 헛돌면 틱 수보다 훨씬 많아진다. */
    public long loops() { return loops.sum(); }

    /** 계측: 워커가 park 에서 돌아온 횟수. */
    public long wakeups() { return wakeups.get(); }

    /** 계측: 워커들이 park 로 기다린 시간 합(ns). */
    public long waitNanos() { return waitNanos.get(); }

    // ------------------------------------------------------------------ 시간 비교(N4: MAX 먼저 거르고 차이로만)

    /** 마감 due 가 now 기준 때가 됐나. MAX(후보 없음)는 언제나 거짓. */
    static boolean isDue(long due, long now) { return due != Long.MAX_VALUE && now - due >= 0; }

    /** a 가 b 보다 이른가(MAX 는 가장 늦다). 둘 다 MAX 면 거짓. */
    static boolean earlier(long a, long b) {
        if (a == Long.MAX_VALUE) return false;
        if (b == Long.MAX_VALUE) return true;
        return a - b < 0;
    }

    /** select 의 결과를 워커가 받는 자리(워커 스레드마다 하나 — 할당 없음). */
    private static final class Pick {
        Regionizer best;
        long due;
        int maxRunning;
        /** 서버 전체 도는 틱 수 상한(쉬는 차원 몫을 남길 때 T−1, 아니면 없음) — tryTake 가 {@link #busy} 로 원자적으로 잡는다. */
        int globalMax;
        /** 고른 차원이 상한에 걸렸나(class 2 — 모든 후보가 상한). 이때는 꺼내지 않고 자리가 날 때까지 잔다. */
        boolean capped;
        /** 상한에 걸린 차원이 있었나 — 있으면 자는 동안 그 차원의 밀린 머리는 깨울 이유가 아니다(자리가 나면 {@link #slotFreed} 가 깨운다). */
        boolean anyCapped;
        /** 상한에 걸리지 않은 차원 가운데 가장 이른 머리 마감(없으면 MAX) — 잘 수 있는 마감. */
        long wakeDue;
    }

    /** 모든 차원에서 지금 도는 틱(drain 차례 포함) 수. Regionizer 가 꺼낼 때 올리고 끝낼 때 내린다. */
    final java.util.concurrent.atomic.AtomicInteger busy = new java.util.concurrent.atomic.AtomicInteger();

    /** 도는 틱 수가 globalMax 보다 적으면 하나 올리고 참(원자적 — 선택기의 잠금 없는 판단이 두 워커에서 겹쳐도 넘지 않게). */
    boolean reserveSlot(int globalMax) {
        while (true) {
            int b = busy.get();
            if (b >= globalMax) return false;
            if (busy.compareAndSet(b, b + 1)) return true;
        }
    }

    private static final ThreadLocal<Pick> PICK = ThreadLocal.withInitial(Pick::new);

    /**
     * 선택기(§4.1, 잠금 없음): 차원마다 키 = (capped ? 2 : starved ? 0 : 1, headDue), 사전식 최소. 같은 클래스에서 마감 차 ≤ TIE 면
     * 시작 위치를 rr 로 돌려 번갈아 고른다. maxRunning = 다른 차원에 할 일(큐 머리)이 있으면 perDimCap, 없으면 상한 없음(N3) —
     * 상한은 tryTake 가 잠금 안에서 다시 확인한다. 차원이 하나면 순수 EDF(호환 경로와 같은 동작).
     */
    private Pick select(long now, Pick out) { return select(now, out, true); }

    /** rotate: 동률 번갈이 시작 위치(rr)를 올린다 — 자기 전 재확인은 올리지 않는다(번갈이가 흐트러지지 않게). */
    private Pick select(long now, Pick out, boolean rotate) {
        out.best = null;
        out.due = Long.MAX_VALUE;
        out.maxRunning = Integer.MAX_VALUE;
        out.globalMax = Integer.MAX_VALUE;
        out.capped = false;
        out.anyCapped = false;
        out.wakeDue = Long.MAX_VALUE;
        Regionizer[] ds = snapshot;
        int n = ds.length;
        if (n == 0) return out;
        if (n == 1) {
            Regionizer rz = ds[0];
            long d = rz.headDue();
            if (d != Long.MAX_VALUE) { out.best = rz; out.due = d; out.wakeDue = d; }
            return out;
        }
        // 상한은 다른 차원에 "할 일이 있으면"(큐가 비지 않았으면) 건다 — "지금 때가 됐을 때만" 걸면, 무거운 차원이 가벼운 차원의
        // 틱 사이에 마지막 워커까지 긴 틱(40~80ms)으로 채워 가벼운 차원이 그만큼 늦는다(2026-11-07 과부하 벤치 asym).
        // 서버 전체 몫(A03-04): 틱을 돌리는 차원끼리 함께 쓰는 워커를 합쳐 T−1 개로 묶는다(아래 reserve).
        // 차원마다 T−1 상한만 두면 무거운 차원 둘이 워커 T 개를 다 채워 셋째(가벼운) 차원이 매 틱 늦었다(60ms 틱 → 약 16.7 TPS).
        int pendingCount = 0, totalActive = 0;
        long min1 = Long.MAX_VALUE, min2 = Long.MAX_VALUE;   // 할 일이 있는 차원의 평균 틱 시간 가장 작은 둘
        for (Regionizer o : ds) {
            int oActive = o.activeTicks();
            long oHead = o.headDue();
            totalActive += oActive;
            // 지금 틱을 도는 차원도 "할 일이 있다"로 센다. 틱 중인 region 은 큐에서 빠져 있어(headDue = MAX) 큐만 보면 그 틱 동안 이 차원이
            // 쉬는 차원으로 보이고, 그때 고른 다른 워커가 상한 없는(MAX) 판단을 들고 늦게 tryTake 하면 무거운 차원이 마지막 워커까지 쓴다
            // (T-161: SharedPoolS4Test 가 상한 3 대신 4 를 본 흔들림). Regionizer 는 큐에 다시 넣은 뒤에 activeTicks 를 내리므로
            // region 이 있는 차원은 언제나 둘 중 하나로 보인다.
            if (oHead != Long.MAX_VALUE || oActive > 0) {
                pendingCount++;
                // 스스로 차원 상한(T−1)을 채운 차원은 남겨 둔 워커를 쓸 수 없다 — "가벼운 차원"으로 치면 무거운 차원만 T−1 로 묶이고
                // 마지막 워커가 논다(작은 region 이 많은 오버월드 옆 무거운 네더 20→15 TPS, PR #206 검토 R1)
                if (oActive >= perDimCap) continue;
                // 틱 중일 뿐 큐에 기다리는 region 이 없는 차원은 "가벼운 차원 몫"(min1·min2 → reserve)에 넣지 않는다 — 그 차원은 지금 워커 하나를
                // 쥐고 있고 끝나면 그 워커가 곧 다시 고른다. 넣으면 그 틱 동안 무거운 차원이 T−2 로 묶여 워커 하나가 논다(PR #401 검토 R1, −6~10%).
                // pendingCount(→ othersPending → 차원 상한 T−1)에는 그대로 센다 — 낡은 판단 경합은 그것으로 막힌다.
                if (oHead == Long.MAX_VALUE) continue;
                long a = o.avgTickNanos();
                if (a < min1) { min2 = min1; min1 = a; }
                else if (a < min2) min2 = a;
            }
        }
        int start = Math.floorMod(rotate ? rr.getAndIncrement() : rr.get(), n);
        int bestClass = 3;
        int bestMax = Integer.MAX_VALUE, bestGlobal = Integer.MAX_VALUE;
        for (int k = 0; k < n; k++) {
            Regionizer rz = ds[(start + k) % n];
            long d = rz.headDue();
            if (d == Long.MAX_VALUE) continue;                       // N4: MAX 먼저 거른다
            boolean due = now - d >= 0;
            boolean othersPending = pendingCount > 1;   // 자기 자신(d != MAX)을 빼고도 할 일이 있는 차원이 있다
            int active = rz.activeTicks();
            // 나보다 틱이 훨씬 가벼운(평균 절반 미만) 차원에 할 일이 있으면, 무거운 쪽은 워커를 서버 전체 합 T−1 개까지만 쓴다 — 마지막 하나는
            // 가벼운 차원의 다음 틱 몫이다. 무거운 차원이 둘이면 둘이 합쳐 T−1, 가벼운 차원은 언제나 남은 하나를 받는다. 비슷한 차원끼리는 걸지 않는다.
            long avg = rz.avgTickNanos(), lightest = avg == min1 ? min2 : min1;
            // 워커 2개면 걸지 않는다: 무거운 차원 둘이 워커 하나를 나눠 쓰게 돼 처리량이 절반이 된다(차원별 상한 T−1=1 이 이미 있다)
            boolean reserve = othersPending && workers.length >= 3 && lightest != Long.MAX_VALUE && lightest < avg / 2;
            int max = othersPending ? perDimCap : Integer.MAX_VALUE;
            if (reserve) max = Math.min(max, active + Math.max(0, workers.length - 1 - totalActive));
            int cls;
            if (othersPending && active >= max) cls = 2;
            else if (due && now - d >= starveTicks * rz.tickNanos()) cls = 0;
            else cls = 1;
            if (cls == 2) out.anyCapped = true;
            else if (earlier(d, out.wakeDue)) out.wakeDue = d;
            if (cls < bestClass || (cls == bestClass && d - out.due < -TIE_NANOS)) {
                bestClass = cls;
                out.best = rz;
                out.due = d;
                bestMax = max;
                bestGlobal = reserve ? workers.length - 1 : Integer.MAX_VALUE;
            }
        }
        out.maxRunning = bestMax;
        out.globalMax = bestGlobal;
        out.capped = bestClass == 2;
        return out;
    }

    private long earliestHeadDue() {
        Regionizer rz = earliestHead();
        return rz == null ? Long.MAX_VALUE : rz.headDue();
    }

    /** 머리 마감이 가장 이른 차원(할 일이 있는 차원이 없으면 null). */
    private Regionizer earliestHead() {
        Regionizer best = null;
        long m = Long.MAX_VALUE;
        for (Regionizer rz : snapshot) {
            long d = rz.headDue();
            if (earlier(d, m)) {
                m = d;
                best = rz;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ 깨우기(§3.3)

    // 같은 워커에 붙이기(2026-12-28 many-core): region 이 틱마다 다른 워커로 가면 그 region 의 자료를 새 코어의 캐시로 다시 읽어 온다.
    // 규칙은 "마감마다 그때까지 깨는 워커가 하나는 있다"만 지키고, 그 하나를 되도록 그 region 을 돌리던 워커로 한다:
    //  - 틱을 끝낸 워커는 스스로 다음을 고른다(새 머리를 남에게 알리지 않는다 — finisherPicksNext).
    //  - 자는 워커 가운데 마감까지 깰 워커가 이미 있으면 더 깨우지도, 더 맞춰 자지도 않는다(covered).
    //  - 깨울 때는 그 region 을 돌리던 워커를 먼저 고른다.
    // 대기가 거친 플랫폼(spinMargin > 0)은 자는 워커가 제때 깬다고 믿을 수 없어 앞의 두 가지를 하지 않는다.

    /** 틱을 끝낸 워커가 다음 머리를 스스로 고르므로 그 머리를 다른 워커에게 알리지 않아도 되나. */
    boolean finisherPicksNext() { return spinMargin == 0L; }

    /** me 말고 due 까지 스스로 깨는 자는 워커가 있나. 그 워커는 깨면 반드시 다시 고르고, 틱을 꺼내면 {@link #wakeForNext} 로 다음 머리를 넘긴다. */
    private boolean covered(long due, Parked me) {
        if (spinMargin > 0L) return false;
        for (Parked p : parked) if (p != me && p.until - due <= 0) return true;
        return false;
    }

    /** 워커가 region 을 꺼냈다: 남은 머리 가운데 가장 이른 것을 맡을 워커가 없으면 하나 깨운다. */
    void wakeForNext() {
        Regionizer rz = earliestHead();
        if (rz != null) wake(rz.headDue(), rz.headHome());
    }

    void wake(long due) { wake(due, null); }

    /** 어떤 차원이 머리를 due 로 앞당겼다. due 보다 늦게 깰 자는 워커 하나만 깨운다(prefer 가 자고 있으면 그 워커). 잠금 없음. */
    void wake(long due, Thread prefer) {
        if (due == Long.MAX_VALUE) return;
        long prev = spinDeadline.getAndAccumulate(due, PreciseWait::earlier);   // 스피너 목표 앞당김(원자적 min)
        if (earlier(due, prev)) {
            Thread s = spinner;
            if (s != null) LockSupport.unpark(s);
        }
        if (covered(due, null)) return;
        if (prefer != null) {
            for (Parked p : parked) {
                if (p.t == prefer && p.until - due > 0 && parked.remove(p)) {
                    LockSupport.unpark(p.t);
                    return;
                }
            }
        }
        for (Parked p : parked) {
            if (p.until - due > 0 && parked.remove(p)) {
                LockSupport.unpark(p.t);
                return;
            }
        }
    }

    private void passBaton() {
        Parked p = parked.poll();
        if (p != null) LockSupport.unpark(p.t);
    }

    /** until 까지(또는 깨우기까지) 잔다. N1·N2 규칙. margin: 머리보다 이만큼 일찍 깬다(스핀 구간). */
    private void sleep(long until, long margin) { sleep(until, margin, false); }

    /** 상한에 걸려 자는 워커 수 — 0 이 아니면 틱이 끝날 때 하나를 깨운다({@link #slotFreed}). */
    private final java.util.concurrent.atomic.AtomicInteger cappedSleepers = new java.util.concurrent.atomic.AtomicInteger();
    private static final ThreadLocal<Pick> RECHECK = ThreadLocal.withInitial(Pick::new);

    /**
     * 다시 볼 머리 마감. skipCapped 면 상한에 걸린 차원의 머리는 뺀다 — 무거운 차원의 밀린 머리를 보고 곧바로 깨면, 쉬는 차원 몫으로 남긴
     * 워커가 가벼운 차원 마감까지 select→sleep 을 되풀이하며 코어 하나를 태운다(A03-04 검토 F3). 상한이 풀리면 slotFreed 가 깨운다.
     */
    private long recheckDue(boolean skipCapped) {
        return skipCapped ? select(System.nanoTime(), RECHECK.get(), false).wakeDue : earliestHeadDue();
    }

    /**
     * 어떤 차원의 틱(drain 차례 포함)이 끝나 풀 자리가 났다(Regionizer, 카운터를 내린 뒤). 상한 때문에 자는 워커가 있으면 하나 깨운다.
     * 순서(데커): 자는 쪽은 cappedSleepers 를 올리고 등록한 뒤 상한을 다시 보고, 끝내는 쪽은 카운터를 내린 뒤 cappedSleepers 를 본다 —
     * 둘 중 하나는 반드시 상대를 본다.
     */
    void slotFreed() {
        if (cappedSleepers.get() == 0) return;
        Parked p = parked.poll();
        if (p != null) LockSupport.unpark(p.t);
    }

    private void sleep(long until, long margin, boolean skipCapped) {
        if (skipCapped) cappedSleepers.incrementAndGet();
        try {
            sleep0(until, margin, skipCapped);
        } finally {
            if (skipCapped) cappedSleepers.decrementAndGet();
        }
    }

    private void sleep0(long until, long margin, boolean skipCapped) {
        Thread self = Thread.currentThread();
        Parked me = new Parked(self, until);
        parked.add(me);                                    // ① 먼저 "잔다"고 등록
        var h1 = afterRegisterHook;
        if (h1 != null) h1.accept(me);
        long d = recheckDue(skipCapped);                   // ② 그 다음 머리를 다시 본다
        if (d != Long.MAX_VALUE) {
            long target = d - margin;
            long now = System.nanoTime();
            if (target - now <= 0) {                       // 이미 때가 됨 → 안 잔다
                if (!parked.remove(me)) passBaton();       // (N1-②) 누가 나를 뽑았으면 그 깨우기를 넘긴다
                return;
            }
            if (target - me.until < 0 && !covered(d, me)) me.until = target;   // (N2) 더 이른 머리를 알았고 맡을 워커가 없으면 until 갱신
        }
        long t0 = System.nanoTime();
        long left = me.until - t0;
        if (left > 0 && running) LockSupport.parkNanos(this, left);
        long t1 = System.nanoTime();
        waitNanos.addAndGet(t1 - t0);
        wakeups.incrementAndGet();
        var h2 = afterParkHook;
        if (h2 != null) h2.accept(me);
        boolean picked = !parked.remove(me);
        if (picked && t1 - me.until >= 0) passBaton();     // (N1-③) 뽑혔는데 타임아웃과 겹친 경우만 넘긴다
        if (!picked && t1 - me.until >= 0) {
            timeouts.increment();
            long hd = recheckDue(skipCapped);
            if (hd != Long.MAX_VALUE && me.until - hd > MISSED_NANOS && t1 - hd > MISSED_NANOS) {   // 깰 시각보다 이른 머리를 아무도 알려 주지 않았다
                missedWakeups.increment();
                if (log.isDebugEnabled()) log.debug("[SCHED] 만료 복귀 때 머리가 {}µs 밀려 있었다(until 보다 {}µs 늦음)", (t1 - hd) / 1000, (t1 - me.until) / 1000);
            }
        }
    }

    // ------------------------------------------------------------------ 워커

    /** 할 일이 due 에 있을 때 이 워커가 깰 시각: 맡을 워커가 없으면 due, 있으면 자기가 돌리던 region 의 마감(없으면 상한까지). */
    private long sleepUntil(long now, long due, Region mine) {
        long until = now + PARK_MAX;
        if (!covered(due, null)) return due - until < 0 ? due : until;
        if (mine != null && mine.queued && mine.home == Thread.currentThread()) {
            long own = mine.nextTickNanos;   // 잠금 없는 힌트 — 낡았으면 헛깨거나(다시 고른다) 상한까지 잘 뿐이다
            if (own - until < 0 && own - now > 0) until = own;
        }
        return until;
    }

    /**
     * 워커 스레드의 몸통. 메모리가 모자라면 JIT 이 컴파일한 workerLoop 의 catch·finally 를 건너뛰고 던져질 수 있다(역최적화 때 없앤 객체를 다시
     * 만들지 못한 경우 — 실제로 봄). 그러면 스레드가 죽어 region 이 돌지 않으므로, 바깥 프레임에서 잡아 쥐고 있던 region 을 놓고 다시 돈다.
     */
    private void work() {
        Regionizer.markWorkerThread();
        Throwable failed = null;
        while (running) {
            try {
                if (failed != null) {
                    World.outOfMemory(failed);
                    org.domi.furnace.server.SafeLog.error(log, "tick.worker-loop-error", failed);
                    for (Regionizer z : snapshot) z.releaseAbandoned();
                    failed = null;
                }
                workerLoop();
            } catch (Throwable t) {
                failed = t;   // 여기서는 아무것도 부르지 않는다 — 글자 상수를 처음 읽는 것도 메모리를 잡아 던질 수 있다
            }
        }
    }

    private void workerLoop() {
        Region mine = null;   // 마지막에 돌린 region
        while (running) {
            try {
                loops.increment();
                if (mine != null && (!mine.alive || mine.world().regionizer().isClosed())) mine = null;   // 죽은 region·닫힌 월드를 붙잡지 않는다
                long now = System.nanoTime();
                Pick pick = select(now, PICK.get());
                Regionizer best = pick.best;
                if (best == null) {
                    sleep(now + PARK_MAX, spinMargin);
                    continue;
                }
                if (pick.capped) {                          // 할 일이 있는 차원이 모두 상한 — 꺼내 봐야 실패한다. 자리가 날 때까지 잔다(F4)
                    sleep(now + PARK_MAX, 0L, true);
                    continue;
                }
                boolean skipCapped = pick.anyCapped;
                long due = pick.due;
                if (!isDue(due, now)) {
                    if (due == Long.MAX_VALUE) continue;   // 그 사이 비었다 — 다시 고른다
                    long wait = due - now;
                    if (spinMargin > 0L && wait - spinMargin <= SPIN_HANDOFF) {
                        // 대기 해상도가 거친 플랫폼: 마지막 구간은 돌며 기다려 틱 시작이 흔들리지 않게 한다. 도는 워커는 서버 전체 1개,
                        // 자리를 못 잡은 워커는 반드시 잔다(바쁜 재시도 금지 — D7)
                        if (spinning.compareAndSet(false, true)) spinUntil(due, skipCapped);
                        else sleep(now + Math.min(wait, PARK_MAX), 0L, skipCapped);
                        continue;
                    }
                    if (spinMargin == 0L) sleep(sleepUntil(now, due, mine), 0L, skipCapped);
                    else sleep(now + Math.min(wait, PARK_MAX), spinMargin, skipCapped);   // 머리보다 spinMargin 일찍 깬다
                    continue;
                }
                Region r = best.tryTake(now, pick.maxRunning, pick.globalMax);
                if (r == null) {                            // 낡은 머리/닫힘/상한 → 다시 고른다
                    takeMisses.increment();
                    continue;
                }
                mine = r;
                best.runOne(r);
            } catch (Throwable t) {
                World.outOfMemory(t);
                org.domi.furnace.server.SafeLog.error(log, "tick.worker-loop-error", t);
            }
        }
    }

    /** 스핀 자리를 쥔 워커: due(또는 그 사이 앞당겨진 머리)까지 거친 구간은 자고 마지막만 돈다. */
    private void spinUntil(long due, boolean skipCapped) {
        long t0 = System.nanoTime();
        try {
            spinner = Thread.currentThread();
            spinDeadline.accumulateAndGet(due, PreciseWait::earlier);
            long target = PreciseWait.earlier(skipCapped ? due : spinDeadline.get(), recheckDue(skipCapped));
            PreciseWait.parkUntilInterruptible(target, spinDeadline::get, spinMargin);
        } finally {
            spinner = null;
            spinDeadline.set(Long.MAX_VALUE);
            spinning.set(false);
            waitNanos.addAndGet(System.nanoTime() - t0);
            wakeups.incrementAndGet();
        }
    }

    /** 계측·시험: 지금 스핀 자리를 쥔 워커가 있나. */
    boolean spinningNow() { return spinning.get(); }

    @Override
    public void close() {
        running = false;
        for (Thread t : workers) LockSupport.unpark(t);
        for (Thread t : workers) {
            if (t == Thread.currentThread()) continue;
            try {
                t.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
