// region 빌림 구간 — 옛 "주 스레드 하나가 모든 월드를 만진다" 코드(Bukkit 동기 작업·명령, Paper 플러그인)가 남의 region 상태를 동기로 만지게 한다.
// 구간 안에서 소유 스레드 전용 API 가 남의 region 을 만지면 그 region 이 틱 사이가 되기를 기다렸다가 구간이 닫힐 때까지 빌린다(Regionizer.borrow).
// 빌린 region 은 틱을 쉬고 이 스레드가 그 소유 스레드가 된다(Region.tickThread) — 그래서 그 뒤의 소유 검사·assertOwns 가 그대로 통과한다.
// 만지지 않은 region 은 계속 병렬로 돈다.
// 구간을 가진 스레드: 전역 스레드(openRegionAccess), 그리고 틱(drain) 중인 region 스레드(남의 region 을 처음 만질 때 저절로 열리고 그 틱 끝에 닫힌다).
// 교착 없음(설계 docs/roadmap/cross-region-borrow-2026-12-05.md): 구간을 가진 스레드가 남을 기다리며 서 있으면 자기가 쥔 region 을 "빌려 줄 수 있다" —
// 그 region 을 원하는 스레드는 기다리지 않고 잠깐 넘겨받아 쓰고 자기 차례 끝에 돌려준다. 빌려 준 스레드는 다 돌려받을 때까지 서 있다.
// 그래서 기다림은 늘 "돌고 있는" 스레드를 향하고, 돌고 있는 스레드는 언젠가 놓는다. 빌려 줄 수 없는 경우(잠금을 쥔 채 기다림, 전역 결과를 막고 기다림)만
// 서로 기다림을 찾아 한쪽이 포기한다(예전처럼 소유 스레드가 아니라고 답한다).
// 한 구간에서 못 빌린 region 은 다시 기다리지 않고, 구간 전체의 기다림도 한도 하나를 넘지 않는다. 닫지 않은 전역 구간은 전역 작업이 끝날 때 서버가 닫는다.
package org.domi.furnace.server.world;

import org.domi.furnace.server.i18n.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.domi.furnace.api.sched.GlobalScheduler.RegionAccess;
import org.domi.furnace.server.sched.GlobalThread;

public final class RegionBorrow {

    /** 빌리러 기다리는 한도(틱이 멈춘 region 을 끝없이 기다리지 않게). 넘으면 예전처럼 소유 스레드가 아니라고 답한다. */
    static final long WAIT_NANOS = Long.getLong("furnace.regionBorrowWaitMillis", 1_000L) * 1_000_000L;

    /**
     * 전역 구간(옛 "주 스레드" 코드 — Bukkit 동기 작업·명령·이벤트)이 바쁜 region 의 틱이 끝나기를 기다리는 한도. Paper 의 주 스레드는 남의 틱을
     * 기다리지 않고 그 일을 몸소 하므로 그 코드는 늘 성공한다 — 여기서도 서로 기다림(빌려 주기·GlobalWait·잠금·고리 판정)이 아니면 틱이 끝날 때까지
     * 기다린다. 이 한도는 알아챌 수 없는 고리에 대한 안전망일 뿐이다(Paper 감시견과 같은 60초). region 스레드의 저절로 열린 구간은 {@link #WAIT_NANOS}.
     * 시험이 바꾼다(O15 이음매).
     */
    static volatile long primaryWaitNanos = Long.getLong("furnace.primaryBorrowWaitMillis", 60_000L) * 1_000_000L;

    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();
    /** 열린 구간 수(서버 전체) — 0 이면 소유 검사가 ThreadLocal 을 보지 않는다. */
    private static final AtomicInteger OPEN = new AtomicInteger();
    /** 구간을 가진 스레드 → 그 구간. 빌려 주기·서로 기다림 판정이 남의 구간을 찾는다(느린 길에서만). */
    private static final java.util.concurrent.ConcurrentHashMap<Thread, Scope> PARTIES = new java.util.concurrent.ConcurrentHashMap<>();
    /** 열린 전역 구간(없으면 null) — 전역 결과를 막고 기다리는 스레드(GlobalWait)가 기다리는 상대. */
    private static volatile Scope globalScope;

    // 관측(/furnace·시험): 빌린 횟수, 기다린 시간 합(ns), 못 빌린 횟수(한도 초과·서로 기다림)
    private static final AtomicLong BORROWS = new AtomicLong();
    private static final AtomicLong WAIT_SUM = new AtomicLong();
    private static final AtomicLong TIMEOUTS = new AtomicLong();
    private static final AtomicLong LOANS = new AtomicLong();

    private RegionBorrow() {}

    /** 빌림 구간을 연다. 전역 스레드가 아니면 빈 손잡이. 겹쳐 열면 가장 바깥 손잡이가 닫힐 때 빌린 region 을 모두 돌려준다. */
    public static RegionAccess open() {
        if (!GlobalThread.isGlobalThread()) return RegionAccess.NONE;
        Scope s = CURRENT.get();
        if (s == null) {
            s = enter(false);
            globalScope = s;
        }
        s.depth++;
        return new Handle(s);
    }

    /** {@link #open()} 과 같되 새로 여는 구간이 빌리러 기다리는 합의 한도를 줄인다(이미 열린 구간이면 그대로). */
    public static RegionAccess open(long maxWaitMillis) {
        boolean fresh = CURRENT.get() == null;
        RegionAccess a = open();
        if (fresh && a != RegionAccess.NONE) CURRENT.get().maxWaitNanos = Math.max(0L, maxWaitMillis) * 1_000_000L;
        return a;
    }

    /**
     * 전역 스레드가 이미 쥔(ticking·borrowed) region 하나로 작업을 돌리고 돌려준다. 그동안의 구간은 region 틱에서 저절로 열리는 것과 같은 한도로 남의 region 을 기다린다.
     * 구간이 열려 있지 않을 때만 부른다.
     */
    static void runHeld(Region held, Runnable body) {
        Scope s = enter(false);
        globalScope = s;
        s.maxWaitNanos = WAIT_NANOS;
        s.depth = 1;
        s.held.add(new Hold(held, null));
        try {
            body.run();
        } finally {
            s.depth = 0;
            s.close();
        }
    }

    private static Scope enter(boolean tick) {
        Scope s = new Scope(Thread.currentThread(), tick);
        CURRENT.set(s);
        PARTIES.put(s.owner, s);
        OPEN.incrementAndGet();
        return s;
    }

    /**
     * region 스레드가 전역(명령) 결과를 기다리며 잠깐 선다. 서 있는 동안 전역 스레드가 이 스레드의 region 을 빌려 쓸 수 있고(명령 블록이 부른 함수 — 바닐라는 그 틱 안에서
     * 함수를 끝낸다), 빌려 갔으면 돌려받을 때까지 선다. clean 은 이 스레드가 모니터를 쥐지 않았음을 이미 안다는 뜻이다(전역 스레드가 재지 않는다).
     * 서 있는 동안 모니터를 쥐지 않은 것으로 재였으면(또는 clean 이면) 참.
     */
    static boolean parkLending(Object blocker, long nanos, boolean clean) {
        org.domi.furnace.server.net.LoopWakes.beforeWait();
        Scope s = scope();
        if (s == null) {
            java.util.concurrent.locks.LockSupport.parkNanos(blocker, nanos);
            return clean;
        }
        synchronized (s) {
            s.park(null);
            if (clean) s.lendState = 1;
        }
        java.util.concurrent.locks.LockSupport.parkNanos(blocker, nanos);
        boolean lendable;
        synchronized (s) {
            lendable = s.lendState == 1;
        }
        while (!s.tryResume()) java.util.concurrent.locks.LockSupport.parkNanos(blocker, 100_000L);
        return lendable;
    }

    /** 모니터를 쥐지 않은 것으로 재인 호출 줄기들({@link #stackSignature}). */
    private static final java.util.Set<Long> CLEAN_STACKS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final int CLEAN_STACKS_MAX = 4096;
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /**
     * 지금 스레드의 호출 줄기를 나타내는 값(클래스·메서드·바이트코드 자리). 자바의 synchronized 는 메서드와 바이트코드 자리로 정해지므로, 줄기가 같으면 쥔 모니터도 같다 —
     * 명령 블록마다 남의 스레드를 세워 모니터를 재는 일(getThreadInfo, 명령 블록 값의 60%)을 같은 줄기에서는 한 번만 하게 한다.
     */
    static long stackSignature() {
        return WALKER.walk(frames -> {
            long[] h = {1125899906842597L};
            frames.forEach(f -> {
                h[0] = h[0] * 31 + System.identityHashCode(f.getDeclaringClass());
                h[0] = h[0] * 31 + f.getMethodName().hashCode();
                h[0] = h[0] * 31 + f.getByteCodeIndex();
                h[0] ^= h[0] >>> 29;
            });
            return h[0];
        });
    }

    static boolean knownClean(long signature) { return CLEAN_STACKS.contains(signature); }

    static void rememberClean(long signature) { if (CLEAN_STACKS.size() < CLEAN_STACKS_MAX) CLEAN_STACKS.add(signature); }

    /** 지금 스레드에 열린 빌림 구간이 있는가. */
    public static boolean active() { return OPEN.get() > 0 && CURRENT.get() != null; }

    /**
     * region 작업 하나·틱(drain) 하나가 끝날 때(Region.runTask, Regionizer.runOne·runDrainPass): 그 안에서 저절로 열린 구간을 닫는다 — 빌려 받은 region 을 주인에게,
     * 빌린 region 을 대기열에 돌려준다. 열린 구간이 없으면 volatile 읽기 하나.
     */
    static void endTick() {
        if (OPEN.get() == 0) return;
        Scope s = CURRENT.get();
        if (s == null || !s.tick) return;
        s.depth = 0;
        s.close();
    }

    /**
     * 전역 작업 하나가 끝날 때(GlobalThread.afterExecute): 닫지 않은 구간이 남았으면 경고하고 닫는다(빌린 region 을 돌려준다).
     * 그 구간의 손잡이는 이제 닫힌 것으로 본다(isOpen false, close 는 아무것도 안 한다).
     */
    public static void closeLeaked() {
        if (OPEN.get() == 0) return;
        Scope s = CURRENT.get();
        if (s == null) return;
        org.slf4j.LoggerFactory.getLogger(RegionBorrow.class).warn(Lang.t("borrow.unclosed", s.held.size()));
        s.depth = 0;
        s.close();
    }

    /**
     * 지금 스레드가 그 청크를 가진 region 의 소유 스레드인가 — 빌림 구간 안이면 빌려서라도 그렇게 만든다.
     * 주인 region 이 없으면(로드 안 된 곳) false.
     */
    public static boolean claimChunk(World w, int cx, int cz) {
        if (w == null) return false;
        Regionizer rz = w.regionizer();
        Region r = rz.ownerOf(cx, cz);
        if (r == null) return false;
        if (r.isOwnerThread()) return true;
        Scope s = scope();
        if (s == null) return false;
        for (int i = 0; i < 4; i++) {   // 기다리는 사이 나뉘어 그 청크가 다른 region 으로 갔으면 새 주인을 다시 빌린다
            if (s.borrow(rz, r) == null) return false;
            Region now = rz.ownerOf(cx, cz);
            if (now == null) return false;
            if (now.isOwnerThread()) return true;
            r = now;
        }
        return false;
    }

    /**
     * 그 월드의 region 을 모두 이 스레드가 갖게 한다 — 월드 전체를 더해 바로 돌려주는 Bukkit 읽기(엔티티 수·습격 목록)용. Paper 는 주 스레드 하나가 월드를 다 갖고 있다.
     * 빌림 구간을 가질 수 없는 스레드(비동기)나 못 빌린 region 이 있으면 거짓.
     */
    public static boolean claimAll(World w) {
        Regionizer rz = w.regionizer();
        boolean all = true;
        for (long key : rz.oneChunkPerRegion()) {
            int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
            if (rz.ownerOf(cx, cz) != null && !claimChunk(w, cx, cz)) all = false;
        }
        return all;
    }

    /** 전역 스레드가 청크를 동기로 올릴 때 기다리는 한도. Paper 는 끝까지 기다리지만 멈춘 생성이 전역 스레드를 영영 세우지 않게 둔다. */
    static final long SYNC_LOAD_NANOS = Long.getLong("furnace.syncChunkLoadMillis", 60_000L) * 1_000_000L;
    /** 동기로 올린 청크에 거는 시간 티켓(바닐라 getChunk 의 TicketType.UNKNOWN — 1틱, 그 뒤 쓰지 않으면 유예 뒤 내린다). */
    static final long SYNC_LOAD_TICKET_TICKS = 1L;

    /**
     * 전역 빌림 구간(옛 주 스레드 코드 — Bukkit onEnable·동기 작업·명령) 안에서 안 올라온 청크를 만지면 Paper 처럼 그 자리에서 올린다
     * (Paper CraftBlock#getType → ServerChunkCache#getChunk(x, z, FULL, true) 가 주 스레드를 세우고 디스크에서 읽거나 생성한다).
     * 올라와 있으면 곧바로 참. 전역 구간이 아니면(틱 중인 region·비동기 스레드) 올리지 않고 거짓 — 그 스레드는 예전처럼 비동기 판을 쓴다.
     * 기다리는 동안 이 스레드가 쥔 region 에 들어갈 그 청크의 요청·설치 작업은 여기서 돌린다(쥔 region 은 돌려줄 때까지 틱을 쉬므로).
     * 올린 뒤 1틱 티켓을 건다. 실패(생성 실패·새 판 청크·닫힌 월드·한도 초과)는 거짓.
     */
    public static boolean loadChunkForPrimary(World w, int cx, int cz) {
        if (w == null) return false;
        if (w.isChunkLoaded(cx, cz)) return true;
        if (OPEN.get() == 0) return false;
        Scope s = CURRENT.get();
        if (s == null || s.tick || s.closed || !GlobalThread.isGlobalThread()) return false;
        long key = Regionizer.chunkKey(cx, cz);
        ChunkPos cp = new ChunkPos(cx, cz);
        java.util.concurrent.CompletableFuture<Boolean> done = new java.util.concurrent.CompletableFuture<>();
        try {
            w.runAtChunk(cp, new SyncLoad(w, cp, done));
        } catch (java.util.concurrent.RejectedExecutionException e) {
            return false;   // 내린 월드
        }
        long deadline = System.nanoTime() + SYNC_LOAD_NANOS;
        java.util.function.Predicate<Region.Task> mine = t -> t.chunkKey() == key && (t.run() instanceof SyncLoad || t.run() instanceof Region.ChunkInstall);
        while (!done.isDone()) {
            boolean ran = false;
            for (Hold h : new ArrayList<>(s.held)) ran |= h.region().runPicked(mine);
            if (ran) continue;
            if (Thread.currentThread().isInterrupted()) return false;
            if (System.nanoTime() - deadline >= 0) {
                org.slf4j.LoggerFactory.getLogger(RegionBorrow.class).warn(Lang.t("borrow.sync-load-timeout", cx, cz, w.dimension(), SYNC_LOAD_NANOS / 1_000_000L));
                return false;
            }
            org.domi.furnace.server.net.LoopWakes.beforeWait();
            java.util.concurrent.locks.LockSupport.parkNanos(RegionBorrow.class, 200_000L);
        }
        return done.getNow(false) && w.isChunkLoaded(cx, cz);
    }

    /**
     * 임시 월드(T-203)의 청크를 전역 구간에서 기다리는 코드용: 이 구간이 쥔 그 월드 region 들의 밀린 작업을 돌린다. 쥔 region 은 구간이 닫힐 때까지 스스로
     * 돌지 못하므로, 돌려 주지 않으면 청크 설치가 밀려 기다림이 끝나지 않는다. 틱과 플러그인 이벤트가 없는 임시 월드에만 쓴다. 돌린 것이 있으면 참.
     */
    public static boolean runScratchTasks(World w) {
        if (OPEN.get() == 0 || !w.isScratch()) return false;
        Scope s = CURRENT.get();
        if (s == null || s.closed) return false;
        boolean ran = false;
        for (Hold h : new ArrayList<>(s.held)) if (h.region().world() == w) ran |= h.region().runPicked(t -> true);
        return ran;
    }

    /** 동기 로드 요청(그 청크 주인 region 에서): 올리고 1틱 티켓을 건다. 닫힌 월드면 거절로 끝난다. */
    private record SyncLoad(World w, ChunkPos cp, java.util.concurrent.CompletableFuture<Boolean> done)
            implements java.util.function.Consumer<Region>, Regionizer.Rejectable {
        @Override
        public void accept(Region r) {
            try {
                r.loadChunk(cp).whenComplete((col, ex) -> {
                    if (col != null) w.addTicket(cp.x(), cp.z(), 0, SYNC_LOAD_TICKET_TICKS);
                    done.complete(ex == null && col != null);
                });
            } catch (RuntimeException e) {
                done.complete(false);
                throw e;   // 작업 실패 로그는 region 이 남긴다
            }
        }

        @Override
        public void reject(Throwable why) { done.complete(false); }
    }

    /** 지금 스레드가 current 가 알려 주는 region 의 소유 스레드인가 — 빌림 구간 안이면 빌려서라도. current 는 기다린 뒤 다시 부른다. */
    public static boolean claim(Supplier<Region> current) {
        Region r = current.get();
        if (r == null) return false;
        if (r.isOwnerThread()) return true;
        Scope s = scope();
        if (s == null) return false;
        for (int i = 0; i < 4; i++) {
            if (s.borrow(r.world().regionizer(), r) == null) return false;
            Region now = current.get();
            if (now == null) return false;
            if (now.isOwnerThread()) return true;
            r = now;
        }
        return false;
    }

    /** 엔티티를 가진 region(엔티티의 레벨)을 빌려서라도 소유한다. region 레벨에 있지 않은 엔티티는 false. */
    public static boolean claimEntity(org.domi.furnace.server.entity.Entity e) {
        return claim(() -> e.level() instanceof RegionLevel rl ? rl.region() : null);
    }

    /** 그 region 을 도는 스레드가 전역 스레드의 결과를 막고 기다리는가(GlobalWait) — 전역 스레드가 그 region 을 기다리면 둘 다 선다. */
    public static boolean waitsOnGlobal(Region r) {
        return r != null && org.domi.furnace.api.concurrent.GlobalWait.isWaiting(r.tickThread);
    }

    /** 관측: (빌린 횟수, 기다린 시간 합 ns, 못 빌린 횟수 — 한도 초과·서로 기다림, 빌려 받은 횟수). */
    public static long[] stats() { return new long[] {BORROWS.get(), WAIT_SUM.get(), TIMEOUTS.get(), LOANS.get()}; }

    /** 같은 원인 경고는 WARN_EVERY 에 한 번만 — 한도를 다 쓴 구간이 박동마다 region 마다 경고를 쏟지 않게. 건너뛴 수는 다음 경고에 붙인다. */
    static final long WARN_EVERY_NANOS = 5_000_000_000L;
    private static final java.util.concurrent.ConcurrentHashMap<String, long[]> LAST_WARN = new java.util.concurrent.ConcurrentHashMap<>();

    private static void warnThrottled(Region r, String why) { warnThrottled(r, why, "borrow.failed", "borrow.failed-skipped"); }

    private static void warnThrottled(Region r, String why, String key, String skippedKey) {
        // 원인 문구에서 바뀌는 숫자(region 번호·시간)는 빼고 묶는다
        String group = key + why.replaceAll("[0-9]+", "#");
        long now = System.nanoTime();
        long[] st = LAST_WARN.computeIfAbsent(group, k -> new long[] {now - WARN_EVERY_NANOS, 0});
        long skipped;
        synchronized (st) {
            if (now - st[0] < WARN_EVERY_NANOS) {
                st[1]++;
                return;
            }
            st[0] = now;
            skipped = st[1];
            st[1] = 0;
        }
        if (LAST_WARN.size() > 64) LAST_WARN.clear();   // 원인 문구가 끝없이 늘지 않게(스택 맨 위 프레임 등)
        var log = org.slf4j.LoggerFactory.getLogger(RegionBorrow.class);
        if (skipped == 0) log.warn(Lang.t(key, r.id(), why));
        else log.warn(Lang.t(skippedKey, r.id(), why, skipped));
    }

    /**
     * 지금 스레드의 빌림 구간. 전역 스레드는 열린 것만. 틱(drain) 중인 region 스레드는 처음 남의 region 을 만질 때 저절로 연다 — 그 틱 끝에
     * Regionizer 가 닫는다(endTick). 그 밖의 스레드(비동기·네트워크)는 null(예전처럼 주인 region 에 넘긴다). 여기는 이미 "주인이 아니다"인 느린 길이다.
     */
    private static Scope scope() {
        if (OPEN.get() > 0) {
            Scope s = CURRENT.get();
            if (s != null) return s;
        }
        if (GlobalThread.isGlobalThread() || !Regionizer.ownsRunningRegion()) return null;
        return enter(true);
    }

    /**
     * 기다리는 스레드가 이 장치에 내보이는 쪽(Regionizer.borrow 가 부른다). 남의 구간과 함께 바꾸는 칸(parked·parkSeq·lendState·loansOut·waitingFor)은 그 구간의 모니터 안에서,
     * 두 구간을 함께 바꿀 때는 스레드 번호 순서로 잡는다.
     */
    interface Party {
        Thread thread();

        /** holder 가 서 있는데 빌려 줄 수 있는지(잠금을 쥐었는지) 아직 아무도 안 쟀는가. */
        boolean needsHolderCheck(Thread holder);

        /** 서 있는 holder 가 모니터를 쥐었는지 잰다(Regionizer 잠금 밖에서 — 그 스레드 스택 하나). 서로 만질 때만 불린다. */
        void measureHolder(Thread holder);

        /** 기다리기 직전(Regionizer 잠금 안): 기다리는 region 을 적고, 쥔 region 을 빌려 줄 수 있음을 알린다. target null = 빌려 준 것이 돌아오기를 기다림. */
        void park(Region target);

        /** 다시 돌아도 되는가 — 빌려 준 것이 다 돌아왔으면 빌려 주기를 끄고 참. */
        boolean tryResume();

        /** cur 의 주인 holder 가 이 장치 안에서 서 있고 빌려 줄 수 있으면 cur 를 이 스레드가 넘겨받는다(cur 의 Regionizer 잠금 안). */
        boolean tryLoan(Region cur, Thread holder);

        /** holder 를 기다리면 끝나지 않는가 — 기다림의 고리가 이 스레드로 돌아오고 고리 안에서 빌려 주기로 풀 길이 없다. */
        boolean deadlocked(Thread holder);
    }

    /** 빌린(lender null) 또는 빌려 받은(lender = 빌려 준 구간) region 하나. */
    private record Hold(Region region, Scope lender) {}

    /** 한 스레드의 빌림 구간. held·failed·waited·depth 는 그 스레드만, parked·parkSeq·lendState·loansOut 은 모니터 안에서 바꾸고, 누구나 읽는다. */
    private static final class Scope implements Party {
        final Thread owner;
        /** region 틱에서 저절로 열린 구간인가(틱 끝에 닫힌다). 아니면 전역 구간. */
        final boolean tick;
        /** {@link RegionBorrow#open(long)} 이 줄인 한도(안 줄였으면 최댓값). */
        long maxWaitNanos = Long.MAX_VALUE;
        int depth;
        boolean closed;
        final List<Hold> held = new ArrayList<>();
        /** 이번 구간에서 못 빌린 region — 다시 만져도 기다리지 않는다(멈춘 region 의 칸을 여럿 읽을 때 한도를 거듭 기다리지 않게). */
        final java.util.Set<Region> failed = new java.util.HashSet<>();
        /** 이번 구간에서 빌리러 기다린 시간 합 — 한도 하나를 넘으면 그 뒤로는 쉬는 region 만 곧바로 쥔다. */
        long waited;

        /** 지금 기다리는 region(서 있지 않으면 null). 서로 기다림 판정이 따라간다. */
        volatile Region waitingFor;
        /** 이 장치 안에서 서서 기다리는가 — 그동안 쥔 region 을 남이 넘겨받을 수 있다(lendState 가 허락하면). */
        volatile boolean parked;
        /** 다시 돌 때마다 하나 는다 — 잰 값(lendState)이 같은 기다림의 것인지 가린다. */
        volatile int parkSeq;
        /** 이번 기다림에서 빌려 줄 수 있는지: 0 아직 안 잼, 1 예, -1 아니오(모니터를 쥔 채 기다린다). 넘겨받으려는 쪽이 처음 잰다. */
        volatile int lendState;
        /** 남이 빌려 가서 아직 안 돌려준 수(모니터 안). */
        int loansOut;

        Scope(Thread owner, boolean tick) {
            this.owner = owner;
            this.tick = tick;
        }

        @Override
        public Thread thread() { return owner; }

        @Override
        public boolean needsHolderCheck(Thread holder) {
            Scope o = PARTIES.get(holder);
            return o != null && o != this && o.parked && o.lendState == 0;
        }

        @Override
        public void measureHolder(Thread holder) {
            Scope o = PARTIES.get(holder);
            if (o == null || o == this) return;
            int seq = o.parkSeq;
            if (!o.parked) return;
            boolean ok = holdsNoMonitor(holder);
            synchronized (o) {
                if (o.parked && o.parkSeq == seq && o.lendState == 0) o.lendState = ok ? 1 : -1;
            }
        }

        @Override
        public void park(Region target) {
            synchronized (this) {
                if (target != null) waitingFor = target;
                parked = true;
            }
        }

        /** 다시 돈다(모니터 안). */
        private void unparkLocked() {
            parked = false;
            waitingFor = null;
            lendState = 0;
            parkSeq++;
        }

        @Override
        public boolean tryResume() {
            synchronized (this) {
                if (loansOut != 0) return false;
                unparkLocked();
            }
            return true;
        }

        @Override
        public boolean tryLoan(Region cur, Thread holder) {
            Scope o = PARTIES.get(holder);
            if (o == null || o == this || !o.parked || o.lendState != 1) return false;
            Scope first = owner.threadId() < o.owner.threadId() ? this : o, second = first == this ? o : this;
            synchronized (first) {
                synchronized (second) {
                    if (!o.parked || o.lendState != 1 || cur.tickThread != holder || loansOut != 0) return false;
                    unparkLocked();   // 이 스레드는 이제 돈다
                    o.loansOut++;
                }
            }
            cur.tickThread = owner;
            cur.loanDepth++;
            held.add(new Hold(cur, o));
            LOANS.incrementAndGet();
            return true;
        }

        @Override
        public boolean deadlocked(Thread holder) {
            boolean resolvable = false;
            Thread t = holder;
            for (int i = 0; i < 64; i++) {
                Scope s = PARTIES.get(t);
                Region w = s == null ? null : s.waitingFor;
                Thread next;
                boolean viaBorrow;
                if (w != null) {
                    Region lw = Regionizer.live(w);
                    next = lw == null ? null : lw.tickThread;
                    viaBorrow = true;
                } else if (org.domi.furnace.api.concurrent.GlobalWait.isWaiting(t)) {
                    Scope g = globalScope;
                    next = g == null ? null : g.owner;
                    viaBorrow = false;
                } else {
                    return false;   // t 는 돌고 있다(또는 이 장치 밖에서 한도 있는 기다림) — 언젠가 놓는다
                }
                if (next == null || next == t) return false;
                // t 가 이 장치로 next 를 기다리고 next 가 빌려 줄 수 있으면 t 가 곧 넘겨받는다 — 고리가 풀린다
                if (viaBorrow && isLendable(next)) resolvable = true;
                if (next == owner) return !resolvable;
                t = next;
            }
            return false;
        }

        /** 빌려 받은 region 이 돌아왔다(돌려주는 쪽이 그 Regionizer 잠금 안에서 부른다). */
        void loanReturned() {
            synchronized (this) {
                if (loansOut > 0) loansOut--;
            }
        }

        Region borrow(Regionizer rz, Region r) {
            if (failed.contains(r)) return null;
            long limit = Math.min(maxWaitNanos, tick ? WAIT_NANOS : primaryWaitNanos);
            long budget = Math.max(0L, limit - waited);
            long t0 = System.nanoTime();
            String[] why = new String[1];
            Region got = rz.borrow(r, budget, why, this);
            long took = System.nanoTime() - t0;
            waited += took;
            WAIT_SUM.addAndGet(took);
            // 주 스레드 코드가 느린 틱을 오래 기다렸다 — 성공은 하지만 운영자가 느린 region 을 알 수 있게(같은 원인 5초에 한 번)
            if (got != null && !tick && took > WAIT_NANOS) warnThrottled(r, Lang.t("borrow.slow-tick", took / 1_000_000L), "borrow.slow-primary", "borrow.slow-primary-skipped");
            if (got == null) {
                failed.add(r);
                if (budget == 0 && why[0] != null) why[0] = Lang.t("borrow.wait-budget-spent", limit / 1_000_000L);
                if (why[0] != null) {
                    TIMEOUTS.incrementAndGet();
                    warnThrottled(r, why[0]);
                }
                return null;
            }
            if (got.borrowed && got.tickThread == owner && got.loanDepth == 0 && !holds(got)) {
                held.add(new Hold(got, null));
                BORROWS.incrementAndGet();
            }
            return got;
        }

        private boolean holds(Region r) {
            for (Hold h : held) if (h.region() == r) return true;
            return false;
        }

        void close() {
            if (closed) return;
            closed = true;
            if (CURRENT.get() == this) CURRENT.set(null);   // remove 는 다음 set 이 칸을 다시 만들며 표를 쓸어 본다(명령 한 줄마다 열고 닫힌다)
            PARTIES.remove(owner, this);
            if (globalScope == this) globalScope = null;
            OPEN.decrementAndGet();
            // 늦게 쥔 것부터 돌려준다: 빌려 받은 것은 주인에게, 빌린 것은 대기열에. 빌린 사이 다른 region 을 흡수했을 수 있으나 돌려주는 단위는 쥔 region 그대로다
            for (int i = held.size() - 1; i >= 0; i--) {
                Hold h = held.get(i);
                Region r = h.region();
                try {
                    if (h.lender() != null) r.world().regionizer().returnLoan(r, h.lender().owner, h.lender()::loanReturned);
                    else r.world().regionizer().giveBack(r);
                } catch (Throwable t) {
                    org.slf4j.LoggerFactory.getLogger(RegionBorrow.class).error(Lang.t("world.borrow-return-failed", r.id()), t);
                    if (h.lender() != null) h.lender().loanReturned();   // 주인이 영영 서 있지 않게
                }
            }
            held.clear();
            failed.clear();
        }
    }

    /** t 가 지금 이 장치 안에서 서서 쥔 region 을 빌려 줄 수 있는가(아직 안 쟀으면 기다리는 쪽이 곧 잰다 — 풀릴 수 있는 것으로 본다). */
    private static boolean isLendable(Thread t) {
        Scope s = PARTIES.get(t);
        return s != null && s.parked && s.lendState != -1;
    }

    /**
     * 서 있는 스레드 t 가 모니터(synchronized)를 쥐었는가의 반대 — 빌려 줄 수 있는 조건: 넘겨받은 쪽이 t 의 region 을 쓰다 t 가 쥔 모니터에 걸리면 둘 다 영영 선다.
     * 이 장치 자신의 구간 모니터는 뺀다. ReentrantLock 같은 잠금은 재지 않는다(재려면 힙 전체를 훑는다 — 가정·한계, 설계 3.3). 재기 어려우면 아니오.
     */
    private static boolean holdsNoMonitor(Thread t) {
        try {
            var mx = java.lang.management.ManagementFactory.getThreadMXBean();
            if (!mx.isObjectMonitorUsageSupported()) return false;
            var info = mx.getThreadInfo(new long[] {t.threadId()}, true, false);
            if (info.length == 0 || info[0] == null) return false;
            for (var m : info[0].getLockedMonitors()) {
                if (!Scope.class.getName().equals(m.getClassName())) return false;
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** 열 때마다 하나 — 두 번 닫아도 한 번만 센다. */
    private static final class Handle implements RegionAccess {
        private Scope scope;

        Handle(Scope scope) { this.scope = scope; }

        @Override
        public void close() {
            Scope s = scope;
            if (s == null || Thread.currentThread() != s.owner) return;
            scope = null;
            if (s.closed) return;   // 서버가 이미 닫았다(closeLeaked)
            if (--s.depth == 0) s.close();
        }

        @Override
        public boolean isOpen() {
            Scope s = scope;
            return s != null && !s.closed;
        }
    }
}
