// 동적 region(Folia 방식): 구역(section) 묶음을 가진 틱 단위. 자기 구역의 청크·플레이어만 만지고, 한 번에 한 작업 스레드가 돈다.
// 합치기·나누기는 Regionizer 가 틱 사이에 하며, 그때 이 region 의 자료를 위치(청크)에 따라 옮긴다(absorbData·splitData).
package org.domi.furnace.server.world;

import org.domi.furnace.server.i18n.Lang;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import org.domi.furnace.server.entity.EntityView;
import org.domi.furnace.server.entity.PlayerTrack;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerVitals;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.net.protocol.play.ChunkBatchFinished;
import org.domi.furnace.server.net.protocol.play.ChunkBatchStart;
import org.domi.furnace.server.net.protocol.play.LevelChunkWithLight;
import org.domi.furnace.server.net.protocol.play.MoveEntityPosRot;
import org.domi.furnace.server.net.protocol.play.MoveEntityRot;
import java.util.UUID;
import org.domi.furnace.server.net.protocol.play.PlayerInfoLatency;
import org.domi.furnace.server.net.protocol.play.PlayerInfoRemove;
import org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate;
import org.domi.furnace.server.net.protocol.play.RemoveEntities;
import org.domi.furnace.server.net.protocol.play.SetCenterChunk;
import org.domi.furnace.server.net.protocol.play.SetHeadRotation;
import org.domi.furnace.server.net.protocol.play.SpawnEntity;
import org.domi.furnace.server.net.protocol.play.EntityPositionSync;
import org.domi.furnace.server.net.protocol.play.UnloadChunk;

public final class Region {

    // 추적 엔티티가 후보에서 사라진 뒤 despawn까지 견디는 틱 수(합치기·나누기 갭 흡수).
    private static final int ENTITY_DESPAWN_GRACE = 3;
    private static final int LATENCY_BROADCAST_TICKS = 600;   // 바닐라 PlayerList.tick의 핑 갱신 주기
    /** 한 틱에 작업 큐를 비우는 시간 예산(틱의 절반) — 폭주하는 작업이 게임 틱을 굶기지 못하게. */
    private static final long DRAIN_BUDGET_NANOS = 25_000_000L;

    /** 청크 키가 붙은 작업. urgent: 전역(명령) 스레드가 보냈다 — 명령 블록이 결과를 기다리는 동안 이것만 골라 돌린다. */
    /** urgent: 전역(명령) 스레드가 보낸 작업. command: 명령 범위(CommandDrainGate)에서 넣은 작업 — 명령 큐 즉시 처리 문의 대상. */
    record Task(long chunkKey, Consumer<Region> run, boolean urgent, boolean command) {
        Task(long chunkKey, Consumer<Region> run, boolean urgent) { this(chunkKey, run, urgent, false); }
    }

    private record Delayed(long dueTick, long seq, long chunkKey, Consumer<Region> run) {
        Delayed(long dueTick, long chunkKey, Consumer<Region> run) { this(dueTick, DELAYED_SEQ.getAndIncrement(), chunkKey, run); }
    }

    /** 같은 틱에 때가 된 지연 작업은 건 차례대로(Bukkit·Folia 처럼) — region 끼리 옮겨도 차례가 남게 서버 전체 번호. */
    private static final java.util.concurrent.atomic.AtomicLong DELAYED_SEQ = new java.util.concurrent.atomic.AtomicLong();

    final int id;
    private final World world;

    // ---- Regionizer 가 잠금 아래에서 다루는 상태
    volatile boolean alive = true;
    volatile Region mergedInto;
    volatile boolean ticking;
    volatile Thread tickThread;
    /** 마지막으로 이 region 을 꺼낸 워커. 다음 틱도 그 워커(= 자료가 아직 캐시에 있는 코어)가 맡게 한다 — 힌트일 뿐 바쁘면 아무나 맡는다. 쓰기는 잠금 안. */
    volatile Thread home;
    /** 계측(-Dfurnace.tickstats): 앞 차례와 다른 워커가 꺼낸 횟수(잠금 안에서 쓴다). */
    int homeMoves;
    boolean yielded;
    boolean queued;
    long nextTickNanos;
    /** 스케줄 계측(잠금 안에서만 쓰고 읽는다): 꺼낸 틱 수, 큐 지연(꺼낸 시각 - 마감) 합·최대(ns). */
    long schedTicks, schedDelaySum, schedDelayMax;
    /** 관측용: 직전 틱·가장 긴 틱의 소요 시간(ns). 이 region 을 돌린 워커만 쓴다(한 번에 한 워커). */
    volatile long lastTickNanos, maxTickNanos;
    /** 관측용(/tps): 이 region 의 플레이어 수 — 틱이 끝날 때와 합치기·나누기·편입 때 갱신한다(아무 스레드가 읽는다). */
    volatile int observedPlayers;
    /** 관측용(NMS LevelTicks#count): 이 region 의 블록·유체 예약 틱 수 — 게임 틱이 끝날 때 갱신한다(아무 스레드가 읽는다). */
    volatile int observedBlockTicks, observedFluidTicks;
    /** 관측용(/tps): 최근 게임 틱 시작 시각. 이 region 을 돌린 워커만 쓴다(한 번에 한 워커). 20 TPS 로 6.4초를 덮는다. */
    final org.domi.furnace.server.sched.TickStartRing tickStarts = new org.domi.furnace.server.sched.TickStartRing(128);
    /** -Dfurnace.tickstats: [0]=직전 시작, [1]=개수, 이후 (간격, 소요) 쌍. 틱 중(이 region 이 RUNNING)에만 만진다. */
    final long[] tickStat = new long[2 + 200];
    int ticksSinceRecalc;
    int deadSections;
    final Set<Long> sections = new HashSet<>();
    final Set<Region> pendingMerges = new HashSet<>();
    /** 이 region 구역의 "있는" 청크 키(로드·로드 중·시야). 쓰기는 Regionizer 잠금 안. */
    final ChunkKeySet present = new ChunkKeySet();
    /** 공개 스냅샷(N2b-3)을 내는 청크 키 — 틱 끝마다 새로 낸다. 이 region 스레드(또는 쉬는 동안 Regionizer 잠금 안의 합치기·나누기)만 만진다. */
    final ChunkKeySet viewWatch = new ChunkKeySet();
    final ConcurrentLinkedQueue<Task> inbox = new ConcurrentLinkedQueue<>();

    // ---- 명령 블록 기다림(awaitUrgent)
    /** 명령 블록이 명령 결과를 기다리는 region 수(서버 전체). 0 보다 크면 쉬는 region 도 급한 작업을 곧바로 돌린다(Regionizer.urgentArrived). */
    static final java.util.concurrent.atomic.AtomicInteger URGENT_WAITERS = new java.util.concurrent.atomic.AtomicInteger();
    /** 한 틱에 명령 블록이 명령 결과를 기다리는 데 쓸 수 있는 시간 합(ns). 넘으면 예전처럼 결과를 다음 틱 이후에 반영한다. */
    static final long URGENT_WAIT_BUDGET_NANOS = Long.getLong("furnace.commandBlockWaitMicros", 20_000L) * 1_000L;
    /** 지금 명령 결과를 기다리는 이 region 의 스레드(급한 작업이 오면 깨운다). */
    volatile Thread urgentWaiter;
    /** Regionizer 잠금 안: 이번 차례는 급한 작업만(drain) — 끝나면 savedNextTickNanos 로 돌아간다. */
    boolean drainPass;
    /** 빌림(RegionBorrow): 이 region 을 빌리려고 기다리는 스레드 수(있으면 워커가 새 틱을 꺼내지 않는다), 지금 빌려 간 상태인가. Regionizer 잠금 안. */
    int borrowWanted;
    boolean borrowed;
    /** 빌려 주기(RegionBorrow): 기다리는 주인이 이 region 을 잠깐 넘겨준 깊이(0 이면 주인이 쥐고 있다). Regionizer 잠금 안. */
    int loanDepth;
    long savedNextTickNanos;
    /** 이번 틱에 기다린 시간(ns, 이 region 스레드만). */
    private long urgentWaitUsed;

    // ---- 이 region 스레드만 다루는 상태
    private final PriorityQueue<Delayed> delayed = new PriorityQueue<>((a, b) -> a.dueTick != b.dueTick ? Long.compare(a.dueTick, b.dueTick) : Long.compare(a.seq, b.seq));
    private long tickCount;
    /** 빛 다시 계산(T-197): relightSpent 를 센 틱과 그 틱에 준비·설치에 쓴 시간(ns). */
    long relightTick = -1, relightSpent;
    /** 이번 차례가 틱을 세지 않는 차례(수동 시계·sprint 붙잡기)인가 — 그러면 틱 단위로 미룬 일이 돌지 않으므로 relight 는 미루지 않는다. */
    boolean relightHeldRun;
    private int latencyCounter;
    private final Map<Integer, Player> players = new HashMap<>();
    /** 유예 중인 청크 → 아무도 안 붙잡은 연속 틱 수(한 칸짜리 배열 — 매 틱 그 자리에서 올린다). */
    private final LongTable<int[]> evictGrace = new LongTable<>();
    private final TicketCover ticketCover = new TicketCover();
    private final Set<ChunkPos> dirtyChunks = new HashSet<>();
    /** 플레이어가 만져 곧 저장할 청크({@link #saveTouchedChunks}). */
    private final Set<ChunkPos> touchedChunks = new java.util.LinkedHashSet<>();
    /** 만진 청크를 다시 저장하기까지의 간격(바닐라 ChunkMap.saveChunkIfNeeded 와 같은 10초). */
    static final long TOUCH_SAVE_COOLDOWN_NANOS = 10_000_000_000L;
    private int autosaveCounter;
    private RegionLevel level;

    Region(int id, World world) {
        this.id = id;
        this.world = world;
    }

    public int id() { return id; }

    World world() { return world; }

    public Map<Integer, Player> players() { return players; }

    public long tickCount() { return tickCount; }

    /** 지금 스레드가 이 region 을 돌리고 있는가. */
    public boolean isOwnerThread() { return tickThread == Thread.currentThread(); }

    // ---- 플러그인 region 틱 걸개(API RegionTick)가 읽는 값 — 이 region 스레드에서

    /** 이 region 의 차원 키. */
    public String dimension() { return world.dimension(); }

    /** 그 차원의 게임 시간. */
    public long gameTime() { return world.gameTime(); }

    /** 그 청크가 이 region 구역인가. */
    public boolean ownsChunk(int cx, int cz) { return rz().owns(this, cx, cz); }

    /** 이 region 이 가진 불러온 청크 수. */
    public int presentChunkCount() { return present.size(); }

    /**
     * 틱 사이(작업 큐·지연 작업·drain 차례를 도는 중)인가 — 게임 틱 한가운데(플레이어·엔티티 반복 중)가 아니다. 이 region 스레드만 읽고 쓴다.
     * drain 차례 안의 작업이 다시 awaitUrgent 로 기다려도 참이다 — 그 기다림도 플레이어 반복 밖이라 편입해도 된다.
     */
    private boolean betweenTicks;

    /** 이 region 스레드에서: 지금 틱 사이인가(차원 이동 도착을 그 자리에서 편입해도 되는가). */
    public boolean betweenTicks() { return isOwnerThread() && betweenTicks; }

    /** 이 region 스레드에서만: 그 플레이어가 지금 이 region 소속인가. */
    public boolean ownsPlayer(Player p) { return isOwnerThread() && players.get(p.entityId()) == p; }

    private Regionizer rz() { return world.regionizer(); }

    // ------------------------------------------------------------------ 틱(Regionizer 작업 스레드)

    /** 작업 큐 → 지연 작업 → (켜져 있으면) 게임 틱. */
    /** 마지막 runTick 이 게임 틱(tick)까지 돌았는가 — 붙잡힌(백업·일시정지) 차례는 틱 시간 표본에 넣지 않는다. */
    boolean lastRunTicked;

    void runTick(boolean gameTick) { runTick(gameTick, false); }

    /**
     * manualHold: 수동 시계(헤드리스 시험 서버)에서 이번 차례가 시험이 낸 틱이 아니다 — 작업 큐만 비우고 지연 작업 시계·월드·플레이어 처리는
     * 하지 않는다(sprint lockstep 의 기다림과 같은 길).
     */
    void runTick(boolean gameTick, boolean manualHold) {
        lastRunTicked = false;
        dropBodiesUnderPressure();
        // /tick sprint lockstep: 전역을 앞서면 이번 차례는 작업 큐만 비우고 틱(지연 작업 시계·월드·플레이어 처리)은 하지 않는다
        sprintHeld = !manualHold && gameTick && sprintHoldsNow();
        boolean hold = sprintHeld || manualHold;
        if (!hold) tickCount++;
        relightHeldRun = hold;
        urgentWaitUsed = 0L;
        long deadline = System.nanoTime() + DRAIN_BUDGET_NANOS;
        Task t;
        int n = 0;
        betweenTicks = true;
        try {
            while ((t = inbox.poll()) != null) {
                if (t.run() instanceof Regionizer.RegionWide || mine(t.chunkKey())) runTask(t);
                else rz().enqueue(t.chunkKey(), t.run(), t.urgent(), t.command());
                if ((++n & 15) == 0 && System.nanoTime() > deadline) break;
            }
            if (hold) return;
            while (!delayed.isEmpty() && delayed.peek().dueTick <= tickCount) {
                Delayed d = delayed.poll();
                if (mine(d.chunkKey)) runTask(d.run);
                else rz().enqueue(d.chunkKey, d.run);
            }
        } finally {
            betweenTicks = false;
        }
        // 틱 붙잡기(백업 기준점·빈 서버 일시정지)는 작업 큐를 비운 뒤에 본다 — 붙잡은 뒤 넣은 작업(quiesce)이 돈 차례는 틱을 하지 않는다
        try {
            if (gameTick && !world.ticksHeld()) {
                tick();
                lastRunTicked = true;
            }
        } finally {
            publishReadViews();   // 틱 끝: 공개 스냅샷(N2b-3) — 작업 큐에서 바뀐 것까지
        }
    }

    // ------------------------------------------------------------------ 공개 스냅샷(N2b-3, 설계 3.6)

    /** 붙은 shim 도 없고 아무도 읽지 않으면 이만큼의 틱 끝(5초) 뒤 공개를 멈춘다. */
    static final int VIEW_KEEP_TICKS = 100;

    /**
     * 이 region 스레드에서: 지켜보는 청크마다 공개 스냅샷을 새로 낸다(바뀐 것이 없으면 같은 판). 내려간 청크·그만둔 청크는 뺀다.
     * 거울이 붙은 청크(N2b-4)는 내기 전에 훑어 맞추고(정식 경로 — 장벽이 못 본 배열·필드 대입을 1틱 안에 잡는다, 설계 3.3-1), 낸 뒤 거울에 알린다.
     */
    void publishReadViews() {
        if (viewWatch.isEmpty()) return;
        for (var it = viewWatch.iterator(); it.hasNext(); ) {
            long k = it.next();
            int cx = Regionizer.chunkX(k), cz = Regionizer.chunkZ(k);
            ChunkColumn col = ownedChunk(cx, cz);
            if (col == null) {
                it.remove();
                continue;
            }
            boolean mirrored = col.mirror() != null;
            if (mirrored) syncMirror(col, true);
            if (!col.refreshReadView(cx, cz, VIEW_KEEP_TICKS)) {
                it.remove();
                continue;
            }
            if (mirrored) {
                try {
                    col.mirrorPublished();
                } catch (RuntimeException | LinkageError e) {
                    mirrorFailed(cx, cz, e);
                }
            }
        }
    }

    // ------------------------------------------------------------------ 거울 맞추기(N2b-4, 설계 3.4)

    /**
     * 다른 스레드의 거울 맞추기 부탁(작업): 부탁한 컬럼이 아직 로드돼 있으면 맞추고, 그 사이 내려갔거나 바뀌었으면(재생성 — 새 컬럼이 대기를 이어받아
     * 틱 끝 훑기가 맞춘다) 옛 컬럼의 표시를 거둔다. keep 은 작업이 도는 동안 거울을 쥐는 자리다.
     */
    public void syncMirrorTask(ChunkColumn col, int cx, int cz, Object keep) {
        ChunkColumn now = ownedChunk(cx, cz);
        if (now == col) {
            syncMirror(col, false);
        } else {
            if (col.dropMirrorPending()) world.mirrorPendingChunks.decrementAndGet();
            if (now != null && now.mirrorPending()) syncMirror(now, false);
        }
        java.lang.ref.Reference.reachabilityFence(keep);
    }

    /** 이 region 스레드에서: 그 청크의 거울을 맞춘다(대기 표시가 있을 때만). 다른 스레드의 부탁 작업과 맞춤 지점이 부른다. */
    public void syncMirror(ChunkColumn col) { syncMirror(col, false); }

    /** force 면 대기 표시가 없어도 훑는다(틱 끝·저장·언로드). 호환 계층의 예외는 틱을 깨지 않게 경고로 남긴다. */
    void syncMirror(ChunkColumn col, boolean force) {
        try {
            col.syncMirror(force, world.mirrorPendingChunks);
        } catch (RuntimeException | LinkageError e) {
            mirrorFailed(Integer.MIN_VALUE, Integer.MIN_VALUE, e);
        }
    }

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(Region.class);

    static {   // catch 의 예외 종류를 미리 찾아 둔다(SafeLog.probe)
        try { throw org.domi.furnace.server.SafeLog.probe(); } catch (Throwable ignored) { }
    }
    private static final java.util.concurrent.atomic.AtomicInteger MIRROR_FAILURES = new java.util.concurrent.atomic.AtomicInteger();

    /** 거울 맞추기가 예외를 냈다 — 처음 몇 번만 쌓임까지 남긴다(그 뒤로는 100번마다 한 줄). */
    private void mirrorFailed(int cx, int cz, Throwable e) {
        int n = MIRROR_FAILURES.incrementAndGet();
        String where = cx == Integer.MIN_VALUE ? "" : " " + Lang.t("nms.where-chunk", cx, cz);
        if (n <= 5) {
            LOG.warn(Lang.t("nms.mirror-failed", where), e);
        } else if (n % 100 == 0) {
            LOG.warn(Lang.t("nms.mirror-failed-again", n, where, e.toString()));
        }
    }

    /** 이 region 의 거울이 붙은 청크를 모두 훑어 맞춘다(전체 저장·종료 직전). */
    void syncAllMirrors() {
        if (viewWatch.isEmpty()) return;
        for (var it = viewWatch.iterator(); it.hasNext(); ) {
            long k = it.next();
            ChunkColumn col = ownedChunk(Regionizer.chunkX(k), Regionizer.chunkZ(k));
            if (col != null && col.mirror() != null) syncMirror(col, true);
        }
    }

    /** 저장 표시 없이 들여온 내용이 남은 채 내려간 청크 수(D3 경고, 서버 전체). */
    private static final java.util.concurrent.atomic.AtomicInteger UNSAVED_IMPORT_WARNINGS = new java.util.concurrent.atomic.AtomicInteger();

    /**
     * 내리기 직전(D3): 거울을 맞추고, 저장 표시 없이 들여온 내용이 있으면 경고 한 줄(같은 청크·같은 원인은 이 내림에서 한 번 — 서버 전체로는 처음 20건,
     * 그 뒤 1000건마다), 거울을 떼어 낸다. 바닐라처럼 그 내용은 저장하지 않는다(결정 D3-A).
     */
    private void unloadMirror(int cx, int cz, ChunkColumn col) {
        if (col.mirror() != null || col.mirrorPending()) syncMirror(col, true);
        if (col.importedUnsaved() && !col.dirty()) {
            int n = UNSAVED_IMPORT_WARNINGS.incrementAndGet();
            if (n <= 20 || n % 1000 == 0) {
                String nth = n > 20 ? " " + Lang.t("nms.nth-warning", n) : "";
                if (level != null && level.hasUnsavedTicks(cx, cz)) {
                    // 예약 틱이 남은 청크는 저장 표시가 없어도 저장한다(아래 writeChunkTicks) — 그 변경도 함께 저장된다(PR #396 검토 R5, Paper 와 다를 수 있다)
                    LOG.warn(Lang.t("nms.unsaved-section-kept", cx, cz, world.dimension(), nth));
                } else {
                    LOG.warn(Lang.t("nms.unsaved-section-dropped", cx, cz, world.dimension(), nth));
                }
            }
        }
        try {
            col.mirrorUnloaded(world.mirrorPendingChunks);
        } catch (RuntimeException | LinkageError e) {
            mirrorFailed(cx, cz, e);
        }
    }

    /**
     * 이 region 스레드에서: 그 청크의 공개 스냅샷을 지금 내고(바뀐 것이 없으면 같은 판) 틱 끝마다 이어 내게 지켜본다. 로드돼 있지 않으면 null.
     * 다른 스레드의 부탁(작업)과 주인 스레드의 shim 붙이기·기다리는 조회가 부른다.
     */
    public ChunkReadView publishReadViewNow(int cx, int cz) {
        world.assertOwns(this);
        ChunkColumn col = ownedChunk(cx, cz);
        if (col == null) return null;
        viewWatch.add(Regionizer.chunkKey(cx, cz));
        return col.publishReadView(cx, cz);
    }

    /** 이 region 스레드에서: 그 청크의 지금 내용 사본(공개하지 않는다). 로드돼 있지 않으면 null. */
    public ChunkReadView captureNow(int cx, int cz) {
        world.assertOwns(this);
        ChunkColumn col = ownedChunk(cx, cz);
        return col == null ? null : col.buildReadView(cx, cz);
    }

    /**
     * 이 region 스레드에서(틱 중): done 이 참이 될 때까지, 작업 큐에서 전역(명령) 스레드가 보낸 작업만 골라 돌리며 기다린다.
     * 명령 블록이 바닐라처럼 명령을 그 자리에서 끝내게 하는 길 — 명령이 이 region 의 칸·엔티티를 만지는 왕복이 기다리는 동안 처리된다.
     * 기다리는 동안 쉬는 다른 region 도 급한 작업만 곧바로 돌린다(Regionizer.urgentArrived). 이번 틱 예산을 다 쓰면 거짓(호출자는 예전처럼 비동기로).
     */
    public boolean awaitUrgent(java.util.function.BooleanSupplier done) {
        if (done.getAsBoolean()) return true;
        if (!isOwnerThread()) return false;
        long start = System.nanoTime();
        long deadline = start + (URGENT_WAIT_BUDGET_NANOS - urgentWaitUsed);
        if (deadline - start <= 0) return false;
        Thread prev = urgentWaiter;
        urgentWaiter = Thread.currentThread();
        URGENT_WAITERS.incrementAndGet();
        long stack = RegionBorrow.stackSignature();
        boolean clean = RegionBorrow.knownClean(stack);
        try {
            while (true) {
                runUrgentTasks(0L);
                if (done.getAsBoolean()) return true;
                if (Regionizer.helpDrainAny()) continue;   // 워커가 모자라 못 돈 남의 급한 작업(예: @e 가 도는 다른 region)
                long now = System.nanoTime();
                if (now - deadline >= 0) return false;
                // 함수가 이 region 을 끝까지 쥐겠다고 하면 빌려 준다(CommandHold)
                if (RegionBorrow.parkLending(this, Math.min(deadline - now, 1_000_000L), clean) && !clean) {
                    clean = true;
                    RegionBorrow.rememberClean(stack);
                }
            }
        } finally {
            URGENT_WAITERS.decrementAndGet();
            urgentWaiter = prev;
            urgentWaitUsed += System.nanoTime() - start;
        }
    }

    /** 작업 큐에서 급한 작업만 꺼내 돌린다(넣은 순서대로, 나머지는 그대로 둔다). 이 region 이 아닌 칸이면 지금 주인에게. */
    private void runUrgentTasks(long deadlineNanos) {
        long start = System.nanoTime();
        urgentDepth++;
        try {
            for (var it = inbox.iterator(); it.hasNext(); ) {
                Task t = it.next();
                if (!t.urgent()) continue;
                it.remove();
                if (t.run() instanceof Regionizer.RegionWide || mine(t.chunkKey())) runTask(t);
                else rz().enqueue(t.chunkKey(), t.run(), true, t.command());
                if (deadlineNanos != 0L && System.nanoTime() - deadlineNanos >= 0L) break;   // 남은 것은 다음 틱 머리에서
            }
        } finally {
            // 바깥 호출만 센다(기다리는 중 돈 안쪽 호출은 바깥 시간에 들어 있다) — 명령 큐 문과 명령 블록이 한 예산을 나눠 쓴다
            if (--urgentDepth == 0) CommandDrainGate.charge(System.nanoTime() - start);
        }
    }
    private int urgentDepth;

    /** 청크 로드의 마지막 홉(올라온 컬럼을 주인 region 에 넣기) — 전역 스레드의 동기 로드가 빌린 region 에서 골라 돌린다(RegionBorrow.loadChunkForPrimary). */
    interface ChunkInstall {}

    /**
     * 빌린 이 region 의 작업 큐에서 pick 이 고른 작업만 돌린다(빌린 스레드에서, 틱 사이 — 나머지는 그대로 둔다). 이 region 이 아닌 칸이면 지금 주인에게.
     * 전역 스레드가 쥔 region 에 들어갈 청크를 동기로 올릴 때 그 설치 작업이 돌려줄 때까지 밀려 서로 기다리지 않게 한다. 돌린 것이 있으면 참.
     */
    boolean runPicked(java.util.function.Predicate<Task> pick) {
        if (!isOwnerThread()) return false;
        boolean any = false;
        boolean was = betweenTicks;
        betweenTicks = true;
        try {
            for (var it = inbox.iterator(); it.hasNext(); ) {
                Task t = it.next();
                if (!pick.test(t)) continue;
                it.remove();
                if (t.run() instanceof Regionizer.RegionWide || mine(t.chunkKey())) runTask(t);
                else rz().enqueue(t.chunkKey(), t.run(), t.urgent(), t.command());
                any = true;
            }
        } finally {
            betweenTicks = was;
        }
        return any;
    }

    /** 작업 큐에 급한 작업이 있는가(아무 스레드, 힌트). */
    boolean hasUrgentTask() {
        for (Task t : inbox) if (t.urgent()) return true;
        return false;
    }

    /** 작업 큐에 명령 범위에서 넣은 작업이 있는가(아무 스레드, 힌트). */
    private boolean hasCommandTask() {
        for (Task t : inbox) if (t.command()) return true;
        return false;
    }

    /** 틱 사이에 drain 차례를 줄 일이 있는가: 명령 블록이 기다리는 중이고 급한 작업이 있거나, 명령 큐 문이 열려 있고 명령 작업이 있다. */
    boolean drainWanted() {
        return (URGENT_WAITERS.get() > 0 && hasUrgentTask()) || (CommandDrainGate.open() && hasCommandTask());
    }

    /** drain 차례(틱 사이, 이 region 스레드): 급한 작업만 돌린다. 틱 사이 합치기·나누기가 있었을 수 있어 칸 조회 캐시를 먼저 비운다. */
    void runUrgentDrain() {
        if (level != null) level.chunkUnloaded();
        betweenTicks = true;
        try {
            // 명령 블록이 기다리지 않는 drain(= 명령 큐 문)은 남은 문 예산을 마감으로 받는다 — 넘으면 멈추고 나머지는 다음 틱 머리로
            runUrgentTasks(URGENT_WAITERS.get() > 0 ? 0L : System.nanoTime() + CommandDrainGate.remainingNanos());
        } finally {
            betweenTicks = false;
        }
    }

    /** 명령 큐가 이 자리에서 돌리는 작업 하나(전역 스레드가 쥔 채, 틱 사이 — Regionizer.runIdleNow). 부른 쪽은 이미 명령 범위 안이다. */
    void runIdleTask(Consumer<Region> task) {
        if (level != null) level.chunkUnloaded();
        betweenTicks = true;
        try {
            runTask(task);
        } finally {
            betweenTicks = false;
        }
    }

    /** 명령 큐가 쥔 region 에서 작업 하나(CommandHold). 쥔 동안 합치기·나누기가 없으므로 칸 조회 캐시는 그대로 쓴다(빌릴 때 비웠다). */
    void runHeldTask(Consumer<Region> task) {
        boolean was = betweenTicks;
        betweenTicks = true;
        try {
            runTask(task);
        } finally {
            betweenTicks = was;
        }
    }

    /** 쥐자마자: 먼저 와 있던 급한 작업(전역 스레드·명령이 앞서 보낸 것)을 순서대로 돌린다. */
    void runEarlierUrgent() {
        if (inbox.isEmpty()) return;
        boolean was = betweenTicks;
        betweenTicks = true;
        try {
            runUrgentTasks(0L);
        } finally {
            betweenTicks = was;
        }
    }

    /**
     * 그 청크가 지금 이 region 것인가. 큐에 넣은 뒤 돌기 전에 그 구역이 다른 region 으로 나뉘어 갔거나(나누기는 큐를 옮기지만
     * 넣는 쪽과 경합할 수 있다) 지워졌으면 아니다 — 그런 작업은 지금 주인에게 다시 보낸다. 틱 중에는 이 region 의 구역이 빠지지 않는다(더해질 수는 있다).
     */
    private boolean mine(long chunkKey) {
        return rz().owns(this, Regionizer.chunkX(chunkKey), Regionizer.chunkZ(chunkKey));
    }

    /** 명령 범위에서 넣은 작업은 명령 범위 안에서 돈다 — 이어서 넣는 두 번째 홉도 문 대상이 되게. */
    private void runTask(Task t) {
        boolean command = t.command();
        if (command) CommandDrainGate.enterScope();
        try {
            runTask(t.run());
        } finally {
            if (command) CommandDrainGate.exitScope();
        }
    }

    private void runTask(Consumer<Region> task) {
        boolean hadScope = RegionBorrow.active();   // 작업 하나에서 연 빌림 구간은 그 작업 끝에 닫는다 — 빌린 region 을 틱 끝까지 붙잡지 않게
        try {
            task.accept(this);
        } catch (Throwable e) {
            org.slf4j.LoggerFactory.getLogger(Region.class).error(Lang.t("world.task-failed", id), e);
        } finally {
            if (!hadScope) RegionBorrow.endTick();
        }
    }

    /**
     * 닫힌 차원(Regionizer#close): 다시 돌 일이 없는 지연 작업을 꺼내 비운다. 이 region 이 틱 중이 아닐 때 Regionizer 잠금 안에서만 부른다
     * (그때는 이 region 스레드가 지연 목록을 만지지 않는다).
     */
    List<Consumer<Region>> takeDelayedAfterClose() {
        List<Consumer<Region>> out = new ArrayList<>(delayed.size());
        for (Delayed d : delayed) out.add(d.run());
        delayed.clear();
        return out;
    }

    /** 이 region 스레드에서: delay 틱 뒤 그 청크 주인에게서 실행(합치기·나누기 때 남은 틱을 지키며 따라간다). */
    void schedule(long chunkKey, Consumer<Region> task, long delay) {
        delayed.add(new Delayed(tickCount + Math.max(0, delay), chunkKey, task));
    }

    // ------------------------------------------------------------------ 합치기·나누기(Regionizer 잠금 안, 둘 다 쉬는 중)

    void absorbData(Region o) {
        loadedVersion++;   // 이웃 region 의 청크가 이제 내 것이다
        present.addAll(o.present);
        o.present.clear();
        viewWatch.addAll(o.viewWatch);
        o.viewWatch.clear();
        for (Delayed d : o.delayed) delayed.add(new Delayed(tickCount + Math.max(0, d.dueTick - o.tickCount), d.seq, d.chunkKey, d.run));
        o.delayed.clear();
        for (Player p : o.players.values()) players.put(p.entityId(), p);
        o.players.clear();
        observedPlayers = players.size();
        o.observedPlayers = 0;
        dirtyChunks.addAll(o.dirtyChunks);
        o.dirtyChunks.clear();
        touchedChunks.addAll(o.touchedChunks);
        o.touchedChunks.clear();
        autosaveEntityQueue = joinQueues(autosaveEntityQueue, o.autosaveEntityQueue);
        autosaveChunkQueue = joinQueues(autosaveChunkQueue, o.autosaveChunkQueue);
        o.autosaveEntityQueue = null;
        o.autosaveChunkQueue = null;
        for (long k : o.evictGrace.keys()) evictGrace.put(k, o.evictGrace.get(k));
        o.evictGrace.clear();
        if (o.level != null) level().absorbFrom(o.level);
        mergeStepsFrom(o);
    }

    /**
     * /tick step 남은 걸음 합치기(A03-03): 바닐라는 서버 틱 하나로 세어 step 동안 올라와 있는 모든 엔티티가 남은 걸음을 다 받는다. 예전엔
     * 흡수하는 쪽 값만 남아, step 도중 생긴 새 region(걸음 0, 참여 안 함)이 원래 region 을 흡수하면 원래 엔티티가 남은 걸음을 잃고 멈췄다.
     * 참여하는 쪽(이번 세대를 아직 안 봤거나 처음부터 받은 region)의 값을 쓴다. 둘 다 참여하면 Regionizer.stepCompatible 이 같은 박자의
     * 한 걸음 차이는 한 번 미뤄 같게 만든다 — 그래도 다르면(박자가 밀린 region, 양보한 region) 많이 남은 쪽(잃는 것보다 낫다).
     */
    private void mergeStepsFrom(Region o) {
        TickState ts = world.tickState();
        int g = ts.generation();
        boolean jm = stepParticipates(g), jo = o.stepParticipates(g);
        int left;
        if (jm && jo) left = Math.max(stepLeftAt(g, ts), o.stepLeftAt(g, ts));
        else if (jm) left = stepLeftAt(g, ts);
        else if (jo) left = o.stepLeftAt(g, ts);
        else left = Math.max(stepsLeft, o.stepsLeft);   // 둘 다 step 도중 생긴 region(보통 0)
        inheritSteps(g, left, jm || jo);
    }

    /** 세대 g 의 step 에 참여하나: 아직 이 세대를 못 봤으면(다음 틱에 요청 걸음을 다 채운다) 또는 처음부터 받았으면. */
    private boolean stepParticipates(int g) { return stepGeneration != g || stepJoined; }

    private int stepLeftAt(int g, TickState ts) { return stepGeneration != g ? ts.requestedSteps() : stepsLeft; }

    /** targetOf(청크 키) 가 null 이면 이 region 에 남는다. */
    void splitData(List<Region> created, LongFunction<Region> targetOf) {
        loadedVersion++;
        for (var it = present.iterator(); it.hasNext(); ) {
            long k = it.next();
            Region t = targetOf.apply(k);
            if (t != null) {
                t.present.add(k);
                it.remove();
            }
        }
        for (var it = viewWatch.iterator(); it.hasNext(); ) {
            long k = it.next();
            Region t = targetOf.apply(k);
            if (t != null) {
                t.viewWatch.add(k);
                it.remove();
            }
        }
        List<Delayed> keep = new ArrayList<>();
        for (Delayed d : delayed) {
            Region t = targetOf.apply(d.chunkKey);
            if (t == null) keep.add(d);
            else t.delayed.add(new Delayed(t.tickCount + Math.max(0, d.dueTick - tickCount), d.seq, d.chunkKey, d.run));
        }
        delayed.clear();
        delayed.addAll(keep);
        for (var it = players.values().iterator(); it.hasNext(); ) {
            Player p = it.next();
            ChunkPos c = p.chunkPos();
            Region t = targetOf.apply(Regionizer.chunkKey(c.x(), c.z()));
            if (t != null) {
                t.players.put(p.entityId(), p);
                t.observedPlayers = t.players.size();
                it.remove();
            }
        }
        observedPlayers = players.size();
        for (var it = touchedChunks.iterator(); it.hasNext(); ) {
            ChunkPos c = it.next();
            Region t = targetOf.apply(Regionizer.chunkKey(c.x(), c.z()));
            if (t != null) {
                t.touchedChunks.add(c);
                it.remove();
            }
        }
        for (var it = dirtyChunks.iterator(); it.hasNext(); ) {
            ChunkPos c = it.next();
            Region t = targetOf.apply(Regionizer.chunkKey(c.x(), c.z()));
            if (t != null) {
                t.dirtyChunks.add(c);
                it.remove();
            }
        }
        // 하던 자동 저장도 청크를 따라간다 — 두고 가면 그 청크들은 다음 자동 저장(5분 뒤)까지 밀린다
        if (autosaveEntityQueue != null) {
            for (var it = autosaveEntityQueue.iterator(); it.hasNext(); ) {
                Long k = it.next();
                Region t = targetOf.apply(k);
                if (t == null) continue;
                if (t.autosaveEntityQueue == null) t.autosaveEntityQueue = new java.util.ArrayDeque<>();
                t.autosaveEntityQueue.add(k);
                it.remove();
            }
        }
        if (autosaveChunkQueue != null) {
            for (var it = autosaveChunkQueue.iterator(); it.hasNext(); ) {
                ChunkPos c = it.next();
                Region t = targetOf.apply(Regionizer.chunkKey(c.x(), c.z()));
                if (t == null) continue;
                if (t.autosaveChunkQueue == null) t.autosaveChunkQueue = new java.util.ArrayDeque<>();
                t.autosaveChunkQueue.add(c);
                it.remove();
            }
        }
        for (long k : evictGrace.keys()) {
            Region t = targetOf.apply(k);
            if (t != null) t.evictGrace.put(k, evictGrace.remove(k));
        }
        for (Region t : created) {
            t.tickCount = tickCount;
            t.autosaveCounter = autosaveCounter;
            t.latencyCounter = latencyCounter;
            if (level != null) level.splitInto(t.level(), (cx, cz) -> targetOf.apply(Regionizer.chunkKey(cx, cz)) == t);
        }
    }

    /** 나누기 직전(구역 주인을 바꾸기 전, 잠금 안, 쉬는 중): 빛 작업 모드면 밀린 빛을 끝까지 계산한다 — 나눈 뒤엔 남의 청크를 못 본다. */
    void settleLightBeforeSplit() {
        if (level != null && level.asyncLight()) level.drainLight();
    }

    /** 나누기 뒤 아무것도 없는 region 인가(없애도 되는가). */
    boolean isIdleEmpty() {
        return players.isEmpty() && present.isEmpty() && inbox.isEmpty() && delayed.isEmpty()
                && (level == null || !level.hasPendingAcks() && level.entities().isEmpty());
    }

    // ------------------------------------------------------------------ 청크

    /** 이 region 구역의 로드된 청크(아니면 null). */
    ChunkColumn ownedChunk(int cx, int cz) {
        if (!rz().owns(this, cx, cz)) return null;
        return world.loadedChunk(cx, cz);
    }

    /** 이 region 스레드에서: 이 region 구역의 로드된 청크(아니면 null). 호환 계층 청크 shim(ChunkInternals)이 읽기에 쓴다. */
    public ChunkColumn loadedOwnedChunk(int cx, int cz) {
        world.assertOwns(this);
        return ownedChunk(cx, cz);
    }


    /**
     * 로드된 청크를 돌려준다. 로드 안 됐으면 region 스레드를 막지 않고 null 을 돌려주며 비동기 로드({@link #loadChunk})를 건다.
     * 다른 region 구역이라 이 region 이 로드를 걸 수 없으면 로드 요청 없이 null.
     */
    public ChunkColumn chunkAt(ChunkPos cp) {
        world.assertOwns(this);
        ChunkColumn c = world.loadedChunk(cp.x(), cp.z());
        if (c != null) return c;
        requestLoad(cp);
        return null;
    }

    /** 비동기 로드 요청(결과는 버린다 — 실패는 loadChunk 가 로그로 남기고 다음 요청에서 재시도). 다른 region 구역이면 무시. */
    private void requestLoad(ChunkPos cp) {
        try {
            loadChunk(cp);
        } catch (IllegalStateException otherRegion) {
            // 다른 region 의 청크 — 이 region 이 로드할 수 없다(옛 동기 경로도 여기서 예외였다)
        }
    }

    /**
     * 시험·도구 전용: 청크를 얻거나 없으면 이 스레드에서 동기 생성·디스크 읽기. region 스레드를 막으므로 운영 경로에서 부르지 않는다
     * (외부 스레드는 {@link World#awaitChunk} 로 기다린다).
     */
    public ChunkColumn chunkAtBlocking(ChunkPos cp) {
        world.assertOwns(this);
        ChunkColumn c = world.loadedChunk(cp.x(), cp.z());
        if (c != null) return c;
        claim(cp);
        world.countBlockingLoad();
        // 디스크 읽기는 비동기 로드·저장과 같은 IO 레인을 거친다(대기 중인 저장보다 먼저 읽어 옛 내용을 되살리지 않게)
        c = world.worldSource() instanceof org.domi.furnace.server.world.gen.AnvilWorldSource anvil
                ? anvil.generate(cp.x(), cp.z(), world.ioLane(cp.x(), cp.z()))
                : world.worldSource().generate(cp.x(), cp.z());
        c.promotePendingBlockEntities(cp.x(), cp.z(), true);
        installed(cp.x(), cp.z(), c);
        level().antiXrayChunkArrived(cp.x(), cp.z(), false);
        level().lightNewChunk(cp.x(), cp.z());
        level().runLightUpdates();
        level().raids().claim(cp.x(), cp.z());   // raids.dat 에서 이 청크가 중심인 습격
        loadEntities(cp, c);
        level().addWorldGenChunkEntities(c);
        // 동기 경로도 비동기 finishLoad 와 같게 블록 엔티티를 틱 목록에
        if (!c.blockEntities().isEmpty()) level().registerBlockEntities(c);
        if (c.hasCustomBlocks()) level().syncCustomBlockEntities(c, cp.x(), cp.z(), org.domi.furnace.server.block.CustomBlockHooks.get());
        // 새로 생성된 청크는 바닐라처럼 저장 대상(dirty)으로 남긴다. 디스크에서 읽은 청크는 깨끗하다.
        if (c.dirty()) dirtyChunks.add(cp);
        if (c.hasCustomBlocks()) level().notifyGeneratedCustomBlocks(c, cp.x(), cp.z());
        return c;
    }

    /** 청크를 이 region 의 "있는 청크"로(구역이 다른 region 것이면 합칠 대상으로 잇는다). */
    private void claim(ChunkPos cp) {
        Region owner = rz().want(cp.x(), cp.z(), this);
        if (owner != this) {
            throw new IllegalStateException("chunk " + cp + " belongs to region #" + owner.id + " but was accessed from region #" + id + " (wrong region)");
        }
    }

    /** 이 region 스레드에서 비동기 청크 로드(IO 풀 read+decode). 진행 중이면 같은 future. */
    public CompletableFuture<ChunkColumn> loadChunk(ChunkPos cp) {
        return loadChunk(cp, false);
    }

    /**
     * prefetch = 플레이어 시야 미리 불러오기(그 플레이어만 기다린다). 이런 요청의 생성은 시작 전에 아무 플레이어 시야에도 없게 되면
     * 생성 대기열이 취소한다(실패로 끝남, T-170). 그 밖의 요청자는 진행 중 요청을 고정해 취소되지 않게 한다 — 이미 취소된 뒤라면
     * 그 실패가 끝난 다음 새로 건다(취소가 다른 요청자에게 새지 않는다).
     */
    CompletableFuture<ChunkColumn> loadChunk(ChunkPos cp, boolean prefetch) {
        return loadChunk(cp, prefetch, null, -1);
    }

    /** 플레이어 미리 불러오기(owner = 그 플레이어 entityId — 생성 대기열 차례 계산용). */
    CompletableFuture<ChunkColumn> loadChunkForPlayer(ChunkPos cp, int owner) {
        return loadChunk(cp, true, null, owner);
    }

    /** 시간 티켓(World.addTicket)의 로드: 티켓이 살아 있는 동안은 취소되지 않고, 끝난 뒤 시야 밖이면 시작 전에 취소될 수 있다. */
    CompletableFuture<ChunkColumn> loadChunkForTicket(ChunkPos cp, java.util.function.BooleanSupplier ticketAlive) {
        return loadChunk(cp, true, ticketAlive, -1, false);
    }

    /**
     * 미리 생성(T-175): 생성 대기열 맨 뒤에 건다. 진행 중 로드가 있으면 그것을 기다릴 뿐 고정하지 않는다. 다른 요청자가 이 요청에 붙으면
     * 맨 뒤에서 내려온다(GenQueue.Ticket.promote). 올린 청크에는 티켓이 없어 구독자가 없으면 유예 뒤 저장하고 내린다(evictIdleChunks).
     */
    CompletableFuture<ChunkColumn> loadChunkBackground(ChunkPos cp) {
        return loadChunk(cp, true, null, -1, true);
    }

    private CompletableFuture<ChunkColumn> loadChunk(ChunkPos cp, boolean prefetch, java.util.function.BooleanSupplier keepAlive, int owner) {
        return loadChunk(cp, prefetch, keepAlive, owner, false);
    }

    private CompletableFuture<ChunkColumn> loadChunk(ChunkPos cp, boolean prefetch, java.util.function.BooleanSupplier keepAlive, int owner,
                                                     boolean background) {
        world.assertOwns(this);
        ChunkColumn present0 = world.loadedChunk(cp.x(), cp.z());
        if (present0 != null) return CompletableFuture.completedFuture(present0);
        long key = Regionizer.chunkKey(cp.x(), cp.z());
        CompletableFuture<ChunkColumn> inflight = world.loadingChunk(key);
        if (inflight != null) {
            if (!background) {
                boolean pinning = !prefetch || keepAlive != null;   // 미리 불러오기 말고는 진행 중 요청을 고정한다(티켓 로드도 — 드묾)
                GenQueue.Ticket t = world.genTicket(key);
                // 미리 생성이 걸어 둔 요청이면 누가 붙든 맨 뒤에서 꺼낸다(플레이어가 미리 생성 차례를 기다리지 않게, T-175)
                boolean ok = t == null || (t.isBackground() ? t.promote() : !pinning || t.pin());
                if (!ok && pinning) {
                    return inflight.handle((c, e) -> null)
                            .thenCompose(v -> world.submitAtChunk(cp, r -> r.loadChunk(cp)).thenCompose(x -> x));
                }
            }
            return inflight;
        }
        // 닫힌 월드(닫는 순간 돌던 작업이 부른 경우): 생성하지 않고 곧바로 끝낸다
        if (world.isUnloaded()) return CompletableFuture.failedFuture(new java.util.concurrent.CancellationException("the world was closed"));
        claim(cp);
        final GenQueue.Ticket ticket = background ? GenQueue.Ticket.forBackground() : new GenQueue.Ticket(prefetch, keepAlive, owner);
        world.putGenTicket(key, ticket);
        java.util.concurrent.Executor genExec = world.genExecutor(cp.x(), cp.z(), ticket);
        // 내린 월드의 남은 요청은 만들지 않는다 — 스폰 청크를 준비하다 내리면 그 수십 개를 다 만드는 동안 월드를 통째로 붙들었다
        java.util.function.BooleanSupplier start = () -> !world.isUnloaded() && ticket.tryStart();
        CompletableFuture<ChunkColumn> sourceFuture =
                world.worldSource() instanceof org.domi.furnace.server.world.gen.AnvilWorldSource anvil
                        ? anvil.loadChunkAsync(cp.x(), cp.z(), world.ioReadLane(cp.x(), cp.z()), world.ioDecodeExecutor(), genExec, start)
                        : CompletableFuture.supplyAsync(() -> {
                            if (!start.getAsBoolean()) throw new java.util.concurrent.CancellationException("generation request cancelled: out of view");
                            ChunkColumn made = world.worldSource().generate(cp.x(), cp.z());
                            if (made != null) made.newlyCreated(true);   // 저장소가 없는 월드 소스는 늘 새로 만든다
                            return made;
                        }, genExec);
        // 청크 안쪽 조명은 생성 스레드에서 미리 계산한다(region 틱 스레드가 청크당 ~2ms 를 쓰던 것) — 이웃과의 가장자리는 올릴 때 맞춘다.
        final boolean sky = level().hasSkyLight();
        final int bedrock = level().lightBedrockState();
        final long traceReq = ChunkTrace.ON ? System.nanoTime() : 0L;
        final long[] traceSrc = ChunkTrace.ON ? new long[2] : null;
        if (ChunkTrace.ON) sourceFuture = sourceFuture.whenComplete((col, ex) -> {
            traceSrc[0] = System.nanoTime();
            if (col != null) ChunkTrace.nanos(col.dirty() ? "src.gen" : "src.disk", traceSrc[0] - traceReq);
        });
        sourceFuture = sourceFuture.thenApplyAsync(col -> {   // 디스크에서 읽은 청크는 IO 스레드가 아니라 빛 전용 풀에서 계산한다
            long tl = ChunkTrace.ON ? System.nanoTime() : 0L;
            if (ChunkTrace.ON) ChunkTrace.nanos("hop.lightpool", tl - traceSrc[0]);
            if (col != null) {
                if (col.poi() == null) col.poi(org.domi.furnace.server.world.poi.PoiManager.restore(col, cp.x(), cp.z(), col.poiNbt()));
                // registerAllBlockEntitiesAfterLevelLoad: 남은 NBT·월드젠 칸을 블록 엔티티로(침대·종·상자는 없으면 클라이언트가 안 그린다).
                // 빈 칸 채우기(DUMMY)는 디스크 청크에도 한다 — 수정 전에 저장된 월드의 침대·종을 되살리고, Anvil+평지처럼 freshlyGenerated 가 안 서는 새 청크도 덮는다.
                // 비용은 빛 전용 풀에서 구역당 블록 배열 한 번 훑기(POI mayHavePoi 와 같은 꼴).
                col.promotePendingBlockEntities(cp.x(), cp.z(), true);
                // 내려가 있는 동안 이웃에서 빛이 줄었던 청크는 저장 빛을 버리고 고립 계산부터(표시는 고친 빛이 디스크에 써진 뒤 지운다)
                if (col.lightStored() && world.lightStale().contains(cp.x(), cp.z())) {
                    col.light(null);
                    col.lightStored(false);
                }
                try {
                    org.domi.furnace.server.block.ChunkLevel.precomputeLight(col, cp.x(), cp.z(), bedrock, sky);
                } catch (RuntimeException e) {
                    org.slf4j.LoggerFactory.getLogger(Region.class).warn(Lang.t("world.light-precompute-failed", cp), e);
                    col.light(null);
                    col.lightPrecomputed(false);
                    col.lightStored(false);
                }
            }
            if (ChunkTrace.ON) { traceSrc[1] = System.nanoTime(); ChunkTrace.nanos("light", traceSrc[1] - tl); }
            return col;
        }, world.lightPreExecutor());   // 생성 대기열 뒤에 다시 줄서지 않는다(T-170a)
        CompletableFuture<ChunkColumn> f = new CompletableFuture<>();
        world.putLoading(key, f);
        // 완료는 그때의 주인 region 에서(그 사이 합쳐지거나 나뉘었을 수 있다). 실패해도 진행 중 표시는 반드시 지운다.
        // 설치 작업은 월드가 닫혀 돌 수 없으면 거절로 끝난다(Regionizer.Rejectable) — 진행 중 표시를 지우고 기다리는 쪽을 놓아 준다
        final class Install implements java.util.function.Consumer<Region>, Regionizer.Rejectable, ChunkInstall {
            private final ChunkColumn col;
            private final Throwable err;

            Install(ChunkColumn col, Throwable err) { this.col = col; this.err = err; }

            @Override
            public void accept(Region r) {
                world.removeGenTicket(key, ticket);   // loading 과 같은 region 스레드에서(고정·취소 판단이 엇갈리지 않게)
                long ti = ChunkTrace.ON ? System.nanoTime() : 0L;
                if (ChunkTrace.ON && traceSrc[1] != 0L) ChunkTrace.nanos("hop.load", ti - traceSrc[1]);
                r.finishLoad(cp, key, col, err, f);
                if (ChunkTrace.ON) ChunkTrace.nanos("install", System.nanoTime() - ti);
            }

            @Override
            public void reject(Throwable why) {
                world.removeGenTicket(key, ticket);
                world.removeLoading(key, f);
                f.completeExceptionally(why);
            }
        }
        sourceFuture.whenComplete((col, err) -> world.runAtChunk(cp, new Install(col, err)));
        return f;
    }

    /** -Dfurnace.tickstats: 이 region 의 청크 설치 비용 {개수, 넣기, 빛, 엔티티·블록엔티티·예약틱} ns 합계. 틱 중에만 만진다. 누적값. */
    final long[] installStats = new long[4];
    /** 마지막 [TICKSTATS] 출력 때의 installStats 사본. 출력은 차이만 쓰고 installStats 는 누적으로 둔다(벤치가 총합을 읽는다). */
    final long[] installStatsLogged = new long[4];

    private void finishLoad(ChunkPos cp, long key, ChunkColumn col, Throwable err, CompletableFuture<ChunkColumn> f) {
        world.removeLoading(key, f);
        if (err != null) {
            Throwable root = err;
            while (root instanceof java.util.concurrent.CompletionException && root.getCause() != null) root = root.getCause();
            if (root instanceof org.domi.furnace.server.world.anvil.UnsupportedDataVersionException newer) {
                // 새 판·옛 판 청크는 올리지도 덮지도 않는다(A05-03·04). 시야 미리 불러오기가 틱마다 다시 걸므로 청크마다 한 번만 크게 남긴다.
                if (world.warnNewerChunkOnce(key)) {
                    org.slf4j.LoggerFactory.getLogger(Region.class).error(Lang.t("world.chunk-not-loaded-newer", cp, newer.getMessage()));
                }
            } else if (!(root instanceof java.util.concurrent.CancellationException)   // 시야 밖이 돼 취소된 미리 불러오기는 실패가 아니다
                    // 끄는 중에 빛 계산 풀이 먼저 닫혀 거절된 미리 불러오기도 실패가 아니다(올리지 않은 청크라 잃는 것이 없다)
                    && !(root instanceof java.util.concurrent.RejectedExecutionException && world.lightPreExecutor() instanceof java.util.concurrent.ExecutorService pre && pre.isShutdown())) {
                org.slf4j.LoggerFactory.getLogger(Region.class).warn(Lang.t("world.chunk-load-failed", cp), err);
            }
            rz().release(this, cp.x(), cp.z());
            f.completeExceptionally(err);
            return;
        }
        ChunkColumn existing = world.loadedChunk(cp.x(), cp.z());
        if (existing != null) {   // 그 사이 동기 생성 경로가 먼저 넣었다
            f.complete(existing);
            return;
        }
        long t0 = Regionizer.STATS ? System.nanoTime() : 0L;
        if (col.dirty()) dirtyChunks.add(cp);
        installed(cp.x(), cp.z(), col);
        level().antiXrayChunkArrived(cp.x(), cp.z(), false);
        // 저장돼 있던 예약 틱을 다시 건다(남은 틱 기준). 바닐라는 청크 컨테이너가 생길 때부터 저장 예약(pendingTicks)이 (칸, 종류) 집합에
        // 들어 있어 그 뒤 같은 (칸, 종류) 새 예약을 버린다 — 그래서 블록 엔티티·엔티티를 올리기 전, 청크를 넣자마자 건다.
        if (org.domi.furnace.server.block.ChunkLevel.hasStoredTicks(col.extraNbt())) {
            level().loadChunkTicks(col.extraNbt(), cp.x(), cp.z());
        }
        long t1 = Regionizer.STATS ? System.nanoTime() : 0L;
        level().lightNewChunk(cp.x(), cp.z());   // 빛 작업 모드여도 새 청크 빛은 그 자리에서(바닐라: 빛이 끝나야 FULL — 틱·전송 전에 빛이 맞다)
        level().runLightUpdates();
        long t2 = Regionizer.STATS ? System.nanoTime() : 0L;
        level().raids().claim(cp.x(), cp.z());   // raids.dat 에서 이 청크가 중심인 습격
        loadEntities(cp, col);
        if (level().addWorldGenChunkEntities(col)) dirtyChunks.add(cp);
        if (!col.blockEntities().isEmpty()) level().registerBlockEntities(col);
        if (col.hasCustomBlocks()) level().syncCustomBlockEntities(col, cp.x(), cp.z(), org.domi.furnace.server.block.CustomBlockHooks.get());
        if (col.freshlyGenerated()) {
            col.freshlyGenerated(false);
            try {
                org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnMobsForChunkGeneration(level(), cp.x(), cp.z(), level().worldSeed(), col.takeSpawnRandom());
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger(Region.class).warn(Lang.t("world.spawn-generated-failed", cp), e);
            }
        }
        if (Regionizer.STATS) {
            long t3 = System.nanoTime();
            installStats[0]++;
            installStats[1] += t1 - t0;
            installStats[2] += t2 - t1;
            installStats[3] += t3 - t2;
        }
        boolean created = col.newlyCreated();
        col.newlyCreated(false);
        world.levelServices().gameEvents().chunkLoad(world.dimension(), cp.x(), cp.z(), created);   // 플러그인 ChunkLoadEvent
        if (col.hasCustomBlocks()) level().notifyGeneratedCustomBlocks(col, cp.x(), cp.z());
        col.populateEventPending(created);
        if (col.entitiesLoaded()) entitiesReady(cp, col);   // 디스크 엔티티를 기다리는 청크는 다 읽은 뒤(loadEntities)
        f.complete(col);
    }

    /**
     * 청크 재생성(W3, 불만 표 41번)의 교체 — 이 region 스레드에서 로드된 청크를 새로 생성한 fresh 로 바꾼다. 그 청크가 지금 이 region 에
     * 로드돼 있지 않으면 null(부르는 쪽이 다시 불러와 재시도). 바꾸는 것은 그 청크 하나다: 블록·바이옴·블록 엔티티·예약 틱·구조물·POI·
     * 높이 지도. 빛은 옛 빛에서 바뀐 칸만 다시 계산해(블록을 하나씩 바꾼 것과 같다) 이웃으로 번진 옛 빛도 지운다. 엔티티·영속 데이터·
     * 머문 시간(InhabitedTime)은 이어 간다. 보는 플레이어에게는 새 청크를 다시 보낸다.
     */
    Boolean replaceRegenerated(ChunkPos cp, ChunkColumn fresh, boolean removeEntities, boolean generationEntities) {
        world.assertOwns(this);
        int cx = cp.x(), cz = cp.z();
        ChunkColumn old = world.loadedChunk(cx, cz);
        if (old == null || !rz().owns(this, cx, cz)) return null;
        // 디스크 엔티티를 아직 읽는 중이면 기다렸다 다시(바꾼 뒤 도착하면 버려져 엔티티가 사라지거나, FRESH 가 지우지 못한다)
        if (!old.entitiesLoaded() && old.pendingEntityLoad() != null) return null;
        RegionLevel lv = level();
        // 엔티티: 기본은 그대로 둔다. 지울 때도 플레이어와 플레이어를 태운 탈것은 남긴다
        if (removeEntities) {
            for (org.domi.furnace.server.entity.Entity e : new ArrayList<>(lv.entities().inChunk(cx, cz))) {
                if (!e.isRemoved() && !carriesPlayer(e)) e.remove(org.domi.furnace.server.entity.Entity.RemovalReason.DISCARDED);
            }
        } else {
            fresh.foreignEntities().addAll(old.foreignEntities());
        }
        fresh.entitiesLoaded(old.entitiesLoaded());
        fresh.entitiesOnDisk(old.entitiesOnDisk() || removeEntities);   // 지웠으면 디스크 묶음도 다음 저장에서 비운다
        if (!generationEntities) {
            fresh.clearGeneratedEntities();
            fresh.freshlyGenerated(false);
        }
        // 옛 블록 엔티티는 틱 목록에서 빠지고, 옛 예약 틱은 버린다
        for (var be : old.blockEntities().values()) be.setRemoved();
        if (lv.hasChunkTicks(cx, cz)) lv.saveChunkTicks(cx, cz, new org.domi.furnace.server.net.io.nbt.NbtCompound(), true);
        // 플러그인 영속 데이터(ChunkBukkitValues)·모르는 최상위 키·머문 시간은 지형이 아니라 이어 간다
        if (old.extraNbt() != null) {
            var keep = old.extraNbt().copy();
            org.domi.furnace.server.block.ChunkLevel.dropStoredTicks(keep);
            keep.tags().remove("blending_data");         // 옛 청크 표시 — 바닐라가 이웃 새 청크의 지형 섞기를 바꾼다
            keep.tags().remove("below_zero_retrogen");
            if (fresh.extraNbt() != null) keep.tags().putAll(fresh.extraNbt().tags());
            fresh.extraNbt(keep);
        }
        fresh.inhabitedTime(old.inhabitedTime());
        // 빛: 옛 빛 배열을 이어받아 바뀐 칸만 다시 계산한다
        var light = old.light();
        fresh.light(light);
        fresh.lightPrecomputed(false);
        fresh.inheritLoadToken(old);   // NMS shim 정체성 유지(Paper 는 재생성해도 같은 LevelChunk)
        if (old.readView() != null) fresh.publishReadView(cx, cz);   // 설치 전에 — 바꿔 넣는 사이 다른 스레드가 판 없음을 보지 않게(검토 N2)
        installed(cx, cz, fresh);
        if (old.readView() != null) publishReadViewNow(cx, cz);   // 지켜보기 대상에 넣는다(판은 위에서 낸 것 그대로)
        lv.chunkUnloaded(cx, cz);   // 청크 조회 캐시가 옛 객체를 들고 있지 않게
        if (org.domi.furnace.server.block.ChunkLevel.hasStoredTicks(fresh.extraNbt())) {
            lv.loadChunkTicks(fresh.extraNbt(), cx, cz);   // 청크를 넣자마자(위 설치 경로와 같은 이유)
        }
        // 남긴 엔티티의 진동 리스너(워든·알레이)는 옛 청크의 구역에 걸려 있다 — 새 청크에 다시 건다
        for (org.domi.furnace.server.entity.Entity e : new ArrayList<>(lv.entities().inChunk(cx, cz))) {
            if (e.isRemoved()) continue;
            for (var l : e.dynamicGameEventListeners()) {
                l.remove(lv);
                l.add(lv);
            }
        }
        if (light == null) {
            lv.lightNewChunk(cx, cz);
        } else {
            var engine = lv.lightEngine();
            int minY = fresh.minY();
            for (int sec = 0; sec < fresh.sectionCount(); sec++) {
                ChunkSection a = old.sections()[sec], b = fresh.sections()[sec];
                int ua = a.uniformBlock(), ub = b.uniformBlock();
                if (ua >= 0 && ua == ub) continue;
                int baseY = minY + sec * 16;
                for (int ly = 0; ly < 16; ly++)
                    for (int lz = 0; lz < 16; lz++)
                        for (int lx = 0; lx < 16; lx++) {
                            int y = baseY + ly;
                            if (old.getBlock(lx, y, lz) != fresh.getBlock(lx, y, lz)) engine.blockChanged(cx * 16 + lx, y, cz * 16 + lz);
                        }
            }
        }
        lv.runLightUpdates();
        if (!fresh.blockEntities().isEmpty()) lv.registerBlockEntities(fresh);
        if (fresh.hasCustomBlocks()) lv.syncCustomBlockEntities(fresh, cx, cz, org.domi.furnace.server.block.CustomBlockHooks.get());
        if (generationEntities) {
            lv.addWorldGenChunkEntities(fresh);
            if (fresh.freshlyGenerated()) {
                fresh.freshlyGenerated(false);
                try {
                    org.domi.furnace.server.entity.spawn.NaturalSpawner.spawnMobsForChunkGeneration(lv, cx, cz, lv.worldSeed(), fresh.takeSpawnRandom());
                } catch (RuntimeException e) {
                    org.slf4j.LoggerFactory.getLogger(Region.class).warn(Lang.t("world.spawn-regenerated-failed", cp), e);
                }
            }
        }
        fresh.markDirty();
        dirtyChunks.add(cp);
        if (fresh.hasCustomBlocks()) lv.notifyGeneratedCustomBlocks(fresh, cx, cz);
        resendChunk(cp);
        return Boolean.TRUE;
    }

    /**
     * 그 청크를 보는 플레이어에게 지금 청크를 통째로 다시 보낸다(재생성 교체·빠른 블록 쓰기 CHUNKS). 이 region 스레드에서.
     * 새 구독(ready=false)으로 바꿔 그 사이 변경은 청크 뒤로 미루고, 아직 옛 청크를 직렬화하던 전송은 구독이 바뀌어 버려진다
     * (그래서 아직 받지 못한 플레이어에게도 지금 보낸다). 그 사이 구독을 푼 플레이어는 다시 넣지 않는다. 스냅샷은 이 자리에서 뜬다
     * (inlineOnOwner) — 지금 상태가 실리고, 미뤄 두는 변경이 한 틱 짧아진다.
     */
    public void resendChunk(ChunkPos cp) {
        world.assertOwns(this);
        level().antiXrayChunkArrived(cp.x(), cp.z(), true);   // 통째로 바뀌었을 수 있다 — 이웃 청크의 맞닿은 칸도
        for (Player p : new ArrayList<>(world.subscribers(cp))) {
            World.Subscription sub = world.resubscribeIfPresent(cp, p);
            if (sub == null) continue;
            world.serializedChunkBodyFor(cp, true, world.seesThroughAntiXray(p)).thenAccept(body -> {
                if (!world.isSubscribed(cp, p, sub)) return;
                p.send(LevelChunkWithLight.ofShared(body));
                world.chunkDelivered(cp, p, sub);
            }).exceptionally(ex -> {
                org.slf4j.LoggerFactory.getLogger(Region.class).warn(Lang.t("world.chunk-resend-failed", cp), ex);
                return null;
            });
        }
    }

    private static boolean carriesPlayer(org.domi.furnace.server.entity.Entity e) {
        return e.carriesPlayer();
    }

    /** 그 청크의 엔티티 묶음(entities/)을 IO 풀에서 읽어 와 넣는다 — 그 사이 청크가 내려갔으면 버린다. 디스크가 없으면 바로 끝. */
    /** 청크의 엔티티가 다 불러와진 직후: EntitiesLoadEvent, 이어서 새 청크면 ChunkPopulateEvent(Paper LevelChunk.loadCallback 의 차례). */
    void entitiesReady(ChunkPos cp, ChunkColumn col) {
        loadedVersion++;   // 블록 틱은 엔티티까지 올라온 청크만 받는다
        fireEntitiesLoad(cp);
        if (col.populateEventPending()) {
            col.populateEventPending(false);
            world.levelServices().gameEvents().chunkPopulate(world.dimension(), cp.x(), cp.z());
        }
    }

    /** Paper EntitiesLoadEvent: 그 청크의 엔티티가 다 불러와진 직후 한 번. 구독자가 없으면 목록도 만들지 않는다. */
    void fireEntitiesLoad(ChunkPos cp) {
        var ge = world.levelServices().gameEvents();
        if (!ge.wantsEntitiesLoad()) return;
        ge.entitiesLoad(world.dimension(), cp.x(), cp.z(), new java.util.ArrayList<>(level().entities().inChunk(cp.x(), cp.z())));
    }

    private void loadEntities(ChunkPos cp, ChunkColumn col) {
        if (!(world.worldSource() instanceof org.domi.furnace.server.world.gen.AnvilWorldSource)) {
            col.entitiesLoaded(true);
            loadedVersion++;   // 블록 틱은 엔티티까지 올라온 청크만 받는다
            return;
        }
        var done = new java.util.concurrent.CompletableFuture<Void>();
        col.pendingEntityLoad(done);
        world.loadEntitiesAsync(cp.x(), cp.z()).whenComplete((root, err) -> {
            if (err != null) {
                // 플러그인 저장 백엔드가 읽지 못했다 — 엔티티를 안 올린 채로 둔다(entitiesLoaded 거짓이라 저장이 백엔드의 묶음을 덮지 않는다).
                // 청크를 다시 올릴 때 다시 읽는다
                org.slf4j.LoggerFactory.getLogger(Region.class).error(Lang.t("storage.entities-not-loaded", cp), err);
                col.pendingEntityLoad(null);
                done.complete(null);
                return;
            }
            try {
                world.runAtChunk(cp, r -> {
                    try {
                        if (world.loadedChunk(cp.x(), cp.z()) == col) {
                            r.level().loadChunkEntities(col, root);
                            r.entitiesReady(cp, col);
                        }
                    } finally {
                        col.pendingEntityLoad(null);
                        done.complete(null);
                    }
                });
            } catch (RuntimeException e) {   // 월드를 내리는 중(스케줄러가 받지 않는다) — 기다리는 재생성이 걸리지 않게
                col.pendingEntityLoad(null);
                done.complete(null);
            }
        });
    }

    /** 이 region 이 가진 로드된 청크의 바이옴 항목(섹션별 4×4×4 번호). 없으면 null — 플레이어별 바이옴 층이 한 사람에게 다시 보낼 때 쓴다. */
    public org.domi.furnace.server.net.protocol.play.ChunksBiomes.Entry biomeEntry(ChunkPos cp) {
        world.assertOwns(this);
        ChunkColumn col = ownedChunk(cp.x(), cp.z());
        if (col == null) return null;
        var secs = col.sections();
        int[][] out = new int[secs.length][];
        for (int i = 0; i < secs.length; i++) out[i] = secs[i].biomes().clone();   // 다른 스레드(연결 이벤트 루프)가 인코딩하므로 소유 스레드에서 복사한다
        return new org.domi.furnace.server.net.protocol.play.ChunksBiomes.Entry(cp.x(), cp.z(), out);
    }

    /** 이 region 이 가진 로드된 청크(없으면 null, 로드를 걸지 않는다). 플러그인 API 용. */
    public ChunkColumn ownedColumn(ChunkPos cp) {
        world.assertOwns(this);
        return ownedChunk(cp.x(), cp.z());
    }

    /** 청크를 저장 대상으로 표시한다(플러그인이 청크 영속 데이터를 고쳤을 때). 이 region 이 가진 로드된 청크여야 한다. */
    public void markChunkChanged(ChunkPos cp) {
        world.assertOwns(this);
        ChunkColumn col = ownedChunk(cp.x(), cp.z());
        if (col == null) return;
        col.markDirty();
        dirtyChunks.add(cp);
    }

    /** 이 region 스레드에서 그 청크가 이미 로드돼 있는가. 클라 요청이 임의 좌표의 청크를 새로 생성시키지 못하게 하는 게이트용. */
    public boolean chunkLoaded(ChunkPos cp) {
        world.assertOwns(this);
        return ownedChunk(cp.x(), cp.z()) != null;
    }

    /**
     * Level.getHeight(type, x, z): 그 칸 위로 처음 비는 y(= 가장 높은 블록 y + 1). 이 region 구역의 로드된 청크가 아니면 {@link Integer#MIN_VALUE}.
     * 청크를 새로 올리지 않는다(/execute positioned over).
     */
    public int heightAt(HeightmapType type, int bx, int bz) {
        world.assertOwns(this);
        ChunkColumn col = ownedChunk(bx >> 4, bz >> 4);
        if (col == null) return Integer.MIN_VALUE;
        int x = bx & 15, z = bz & 15;
        return 1 + switch (type) {
            case WORLD_SURFACE -> col.surfaceBlockY(x, z);
            case OCEAN_FLOOR -> col.oceanFloorBlockY(x, z);
            case MOTION_BLOCKING -> col.motionBlockingBlockY(x, z);
            case MOTION_BLOCKING_NO_LEAVES -> col.motionBlockingNoLeavesBlockY(x, z);
        };
    }

    /** 거부된 요청의 클라 예측을 되돌린다 — 로드된 청크면 서버의 실제 블록 상태를 actor에게 다시 보낸다(미로드면 보낼 게 없음). */
    public void resendBlock(Player actor, int bx, int by, int bz) {
        world.assertOwns(this);
        ChunkColumn col = ownedChunk(bx >> 4, bz >> 4);
        if (col == null) return;
        org.domi.furnace.server.plugin.ClientResync.block(actor, level(), new org.domi.furnace.server.block.Pos(bx, by, bz));
    }

    /** {@link #resendBlock} 중 블록 상태만(바닐라 ClientboundBlockUpdatePacket). */
    public void resendBlockState(Player actor, int bx, int by, int bz) {
        world.assertOwns(this);
        if (ownedChunk(bx >> 4, bz >> 4) == null) return;
        var pos = new org.domi.furnace.server.block.Pos(bx, by, bz);
        actor.send(new org.domi.furnace.server.net.protocol.play.BlockUpdate(bx, by, bz, level().clientBlockState(pos)));
    }

    /** 틱 끝(이 region 을 돌린 워커): 관측용 예약 틱 수를 맞춘다. 블록 레벨을 아직 만들지 않았으면 예약도 없다. */
    void noteScheduledTicks() {
        RegionLevel l = level;
        observedBlockTicks = l == null ? 0 : l.scheduledTickCount(false);
        observedFluidTicks = l == null ? 0 : l.scheduledTickCount(true);
    }

    /** 이 region 의 블록 레벨(처음 쓸 때 만든다 — 블록 자료 적재가 무겁다). */
    public RegionLevel level() {
        RegionLevel l = level;
        if (l == null) level = l = new RegionLevel(this, world);
        return l;
    }

    void markChunkDirty(ChunkPos cp) { dirtyChunks.add(cp); }

    /**
     * 이 region 스레드에서 플레이어 파괴(바닐라 ServerPlayerGameMode.destroyBlock 의 월드 부분): 다른 플레이어에게 파괴 효과(2001),
     * removeBlock(이웃 갱신 포함). 변경 방송은 틱 끝. breaker 가 null 이면 효과를 모두에게.
     */
    public boolean breakBlock(Player breaker, int bx, int by, int bz) {
        world.assertOwns(this);
        if (world.loadedChunk(bx >> 4, bz >> 4) == null) return false;   // 미로드 — 동기 생성하지 않는다
        RegionLevel l = level();
        org.domi.furnace.server.block.Pos p = new org.domi.furnace.server.block.Pos(bx, by, bz);
        int state = l.getBlockState(p);
        org.domi.furnace.server.block.BlockActor except = breaker == null ? null : new org.domi.furnace.server.block.PlayerActor(breaker);
        l.levelEvent(except, 2001, p, state);
        return l.removeBlock(p, false);
    }

    /** 테스트·도구용: 파괴하고 바로 방송한다. */
    public void breakBlock(int bx, int by, int bz) {
        chunkAtBlocking(ChunkPos.ofBlock(bx, bz));
        breakBlock(null, bx, by, bz);
        level().broadcastChanges();
    }

    /** 이 region 소속 플레이어(읽기 전용 — region 스레드에서만). */
    java.util.Collection<Player> playersView() { return java.util.Collections.unmodifiableCollection(players.values()); }

    /** 이 region 소속 플레이어 중 그 상자를 열어 둔 사람의 화면을 닫는다(§3.5). 다른 region 의 플레이어는 틱의 stillValid 검사가 닫는다. */
    void closeChestScreens(int bx, int by, int bz) {
        for (Player pl : players.values()) {
            var menu = pl.containerMenu();
            int[] open = menu == null ? null : menu.containerBlockPos();
            if (open != null && open[0] == bx && open[1] == by && open[2] == bz) {
                var host = pl.inventoryHost();
                if (host != null) host.closeContainer(menu, org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.CANT_USE);
            }
        }
    }

    /** 이 region 스레드에서 블록 조회(0x38 체스트 판별용). 미로드 청크는 공기 — 로드 요청도 걸지 않는다(매 틱 stillValid 가 region 을 넓히지 않게). */
    public int getBlock(int x, int y, int z) {
        world.assertOwns(this);
        ChunkColumn c = world.loadedChunk(x >> 4, z >> 4);
        return c == null ? ChunkSection.AIR : c.getBlock(x & 15, y, z & 15);
    }

    /** 클라이언트에 보낼 칸 상태(다른 모양으로 보이는 사용자 블록이면 그 모양). 이 region 스레드에서만. */
    public int clientBlock(int x, int y, int z) {
        world.assertOwns(this);
        ChunkColumn c = world.loadedChunk(x >> 4, z >> 4);
        return c == null ? ChunkSection.AIR : org.domi.furnace.server.block.CustomBlockHooks.clientState(c, x & 15, y, z & 15, c.getBlock(x & 15, y, z & 15));
    }

    /** 바이옴 quart 의 레지스트리 id(청크가 없거나 이 region 것이 아니면 -1). 이 region 스레드에서만. */
    /** ownedChunk 와 같은 답을 레벨의 조회 캐시로(레벨이 아직 없으면 바로 찾는다). */
    private ChunkColumn cachedChunk(int cx, int cz) {
        RegionLevel l = level;
        return l != null ? l.chunkCached(cx, cz) : ownedChunk(cx, cz);
    }

    /** ChunkAccess.getNoiseBiome(블록 좌표 >> 2): quart y 를 [최저, 최고] 로 잘라 그 청크의 바이옴 id(청크가 없으면 -1). */
    public int noiseBiomeIdAtBlock(int x, int y, int z) {
        world.assertOwns(this);
        ChunkColumn col = cachedChunk(x >> 4, z >> 4);
        if (col == null) return -1;
        int minQ = col.minY() >> 2, maxQ = minQ + col.sections().length * 4 - 1;
        int qy = Math.max(minQ, Math.min(maxQ, y >> 2));
        return col.sections()[((qy << 2) - col.minY()) >> 4].getBiome(x >> 2 & 3, qy & 3, z >> 2 & 3);
    }

    /**
     * 그 칸이 든 바이옴 칸 하나를 바꾼다(ChunkAccess.setBiome — 높이는 끝 칸으로 죈다). 클라이언트에 다시 보내지 않는다
     * (Paper CraftWorld.setBiome 과 같다 — 보이려면 청크를 다시 보내야 한다). 청크가 로드돼 있지 않으면 false.
     */
    public boolean setNoiseBiomeAtBlock(int x, int y, int z, int biomeId) {
        world.assertOwns(this);
        ChunkColumn col = ownedChunk(x >> 4, z >> 4);
        if (col == null) return false;
        int minQ = col.minY() >> 2, maxQ = minQ + col.sections().length * 4 - 1;
        int qy = Math.max(minQ, Math.min(maxQ, y >> 2));
        col.sections()[((qy << 2) - col.minY()) >> 4].setBiome(x >> 2 & 3, qy & 3, z >> 2 & 3, biomeId);
        col.markDirty();
        dirtyChunks.add(new ChunkPos(x >> 4, z >> 4));
        return true;
    }

    /** ChunkAccess.getNoiseBiome: quart 높이는 청크 높이 범위로 죈다(지터가 맨 위·맨 아래 밖 quart 를 골라도 끝 칸). 청크가 없으면 -1. */
    public int biomeIdAtQuart(int qx, int qy, int qz) {
        world.assertOwns(this);
        ChunkColumn col = cachedChunk(qx >> 2, qz >> 2);   // 스폰 시도마다 불린다 — 해시 맵 두 번 대신 레벨 조회 캐시
        if (col == null) return -1;
        int minQ = col.minY() >> 2, maxQ = minQ + col.sections().length * 4 - 1;
        int y = Math.max(minQ, Math.min(maxQ, qy));
        return col.sections()[((y << 2) - col.minY()) >> 4].getBiome(qx & 3, y & 3, qz & 3);
    }

    /**
     * 바닐라 FillBiomeCommand 의 청크 쪽: 상자(블록 좌표, 포함) 안 바이옴 칸(quart)을 biomeId 로 바꾼다(filter 가 현재 바이옴 id 를 받아 참이면).
     * 청크는 z 바깥·x 안쪽 순서. 상자가 걸친 청크 중 이 region 이 로드해 가진 게 아닌 것이 있으면 아무것도 바꾸지 않고 -1.
     * 바뀐 청크는 저장 대상으로 표시하고 바이옴만 다시 보낸다(chunks_biomes). 반환: filter 를 통과한 칸 수(이미 같은 바이옴이어도 센다).
     */
    public int fillBiomes(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int biomeId, java.util.function.IntPredicate filter) {
        world.assertOwns(this);
        java.util.List<ChunkPos> cps = new java.util.ArrayList<>();
        java.util.List<ChunkColumn> cols = new java.util.ArrayList<>();
        for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
            for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
                ChunkColumn col = ownedChunk(cx, cz);
                if (col == null) return -1;
                cps.add(new ChunkPos(cx, cz));
                cols.add(col);
            }
        }
        int count = 0;
        for (int k = 0; k < cols.size(); k++) {
            ChunkColumn col = cols.get(k);
            ChunkPos cp = cps.get(k);
            var secs = col.sections();
            java.util.List<int[]> after = new java.util.ArrayList<>();
            for (int i = 0; i < secs.length; i++) {
                int qyBase = (col.minY() >> 2) + i * 4;
                for (int lx = 0; lx < 4; lx++) for (int ly = 0; ly < 4; ly++) for (int lz = 0; lz < 4; lz++) {
                    int bx = ((cp.x() << 2) + lx) << 2, by = (qyBase + ly) << 2, bz = ((cp.z() << 2) + lz) << 2;
                    int cur = secs[i].getBiome(lx, ly, lz);
                    if (bx >= minX && bx <= maxX && by >= minY && by <= maxY && bz >= minZ && bz <= maxZ && filter.test(cur)) {
                        count++;
                        secs[i].setBiome(lx, ly, lz, biomeId);
                    }
                }
                after.add(secs[i].biomes());
            }
            col.markDirty();
            dirtyChunks.add(cp);
            world.broadcastBlockUpdate(cp, new org.domi.furnace.server.net.protocol.play.ChunksBiomes(
                    java.util.List.of(new org.domi.furnace.server.net.protocol.play.ChunksBiomes.Entry(cp.x(), cp.z(), after.toArray(new int[0][]))),
                    world.biomeDirectBits()));
        }
        return count;
    }

    /** 이 region 스레드에서 체스트 블록엔티티 조회(없거나 미로드면 null). */
    public ChestBlockEntity chestAt(int x, int y, int z) {
        world.assertOwns(this);
        ChunkColumn c = world.loadedChunk(x >> 4, z >> 4);
        return c == null ? null : c.chestAt(x, y, z);
    }

    /** 체스트 슬롯 갱신(Container Click). 존재하지 않으면 무시. 청크 dirty 마크(영속, §3.6). */
    public void setChestItem(int cx, int cy, int cz, int slot, ItemStack item) {
        world.assertOwns(this);
        ChunkPos cp = ChunkPos.ofBlock(cx, cz);
        ChunkColumn col = world.loadedChunk(cp.x(), cp.z());
        ChestBlockEntity chest = col == null ? null : col.chestAt(cx, cy, cz);
        if (chest == null || slot < 0 || slot >= chest.items.length) return;
        chest.items[slot] = item;
        col.markDirty();
        dirtyChunks.add(cp);
        chest.setChanged(level());   // 비교기에 알린다
    }

    /** 용기 블록 엔티티 내용이 바뀌었음 — 청크를 저장 대상으로, 비교기에 알린다. 이 region 이 가진 블록이어야 한다. */
    public void markBlockEntityChanged(org.domi.furnace.server.block.entity.BlockEntity be) {
        world.assertOwns(this);
        var p = be.pos();
        ChunkPos cp = ChunkPos.ofBlock(p.x(), p.z());
        ChunkColumn col = world.loadedChunk(cp.x(), cp.z());
        if (col == null) return;   // 내린 청크의 블록 엔티티 — 저장은 이미 끝났다
        col.markDirty();
        dirtyChunks.add(cp);
        be.setChanged(level());
    }

    /** 상자 내용이 바뀌었음(전리품 채우기 등) — 청크를 저장 대상으로. */
    public void markChestChanged(int cx, int cy, int cz) {
        world.assertOwns(this);
        ChunkPos cp = ChunkPos.ofBlock(cx, cz);
        ChunkColumn col = world.loadedChunk(cp.x(), cp.z());
        if (col == null) return;
        col.markDirty();
        dirtyChunks.add(cp);
        ChestBlockEntity chest = col.chestAt(cx, cy, cz);
        if (chest != null) chest.setChanged(level());
    }

    /** 면 인덱스(0~5) → 설치 위치 오프셋 {dx,dy,dz}. 0down 1up 2north 3south 4west 5east. */
    public static int[] placeOffset(int face) {
        return switch (face) {
            case 0 -> new int[]{0, -1, 0};
            case 1 -> new int[]{0, 1, 0};
            case 2 -> new int[]{0, 0, -1};
            case 3 -> new int[]{0, 0, 1};
            case 4 -> new int[]{-1, 0, 0};
            case 5 -> new int[]{1, 0, 0};
            default -> new int[]{0, 0, 0};
        };
    }

    /**
     * 도구·테스트용 고정 상태 설치(BlockItem.place 의 상태 고르기 없이): 대상이 바뀔 수 있는 칸이고 엔티티에 막히지 않으면
     * 플래그 11 로 놓고 바로 방송한다. 플레이어 설치는 BlockPlacement 경로를 탄다.
     */
    public boolean placeBlock(int bx, int by, int bz, int stateId) {
        world.assertOwns(this);
        if (org.domi.furnace.server.block.BlockInfo.get().isAir(stateId)) return false;
        chunkAtBlocking(ChunkPos.ofBlock(bx, bz));   // 도구·시험 경로 — 운영 설치는 BlockPlacement
        RegionLevel l = level();
        var p = new org.domi.furnace.server.block.Pos(bx, by, bz);
        if (!org.domi.furnace.server.block.BlockInfo.get().replaceable(l.getBlockState(p))) return false;
        if (!l.isUnobstructed(stateId, p, null)) return false;
        boolean ok = l.setBlock(p, stateId, 11);
        l.broadcastChanges();
        return ok;
    }

    /** 이 region 레벨의 습격 스냅샷을 월드 습격 저장소에 올린다(이 region 스레드에서). */
    void publishRaids() {
        if (level != null) level.raids().publishSnapshots();
    }

    /** 저장·종료(flushAll): 청크를 쓰기 전에 끊긴 플레이어의 탈것을 그 플레이어 데이터로 옮긴다(틱을 기다리지 않는다). */
    public void releaseDisconnectedMounts() {
        for (Player p : players.values().toArray(new Player[0])) {   // 내림 이벤트가 플레이어를 이 region 으로·밖으로 옮길 수 있다
            if (p.isDisconnected()) org.domi.furnace.server.entity.PlayerVehicleSave.onDisconnect(p, world.playerIo(), world.worldDir());
        }
        if (level != null) org.domi.furnace.server.entity.PlayerPearlSave.releaseHere(level, world.playerIo(), world.worldDir());
    }

    /** save-all·백업: 접속 중 플레이어의 탈것(RootVehicle)을 그 플레이어 데이터에 덧쓴다(이 region 스레드에서 — 자동 저장과 같은 길). */
    public void saveOnlinePlayerVehicles() {
        for (Player p : players.values()) {
            if (!p.isDisconnected()) {
                org.domi.furnace.server.entity.PlayerVehicleSave.autosave(p, world.playerIo(), world.worldDir());
                org.domi.furnace.server.entity.PlayerPearlSave.autosave(p, world.playerIo(), world.worldDir());
            }
        }
    }

    /**
     * 로드된 dirty 청크 전부 저장(스냅샷→IO write), dirty clear. 레인이 밀려 다 넣지 못하면 남은 수를 돌려준다(그 청크들은 자동 저장
     * 큐로 넘어간다 — 틱이 계속 돌 때만 저장된다. 종료·save-all 은 {@link World#flushAllDrained(long, long)}).
     */
    public int saveDirtyChunks() {
        autosaveEntityQueue = null;
        autosaveChunkQueue = null;
        saveEntities();
        settleForSave();
        for (ChunkPos cp : new ArrayList<>(dirtyChunks)) {
            // 레인이 밀렸다 — 남은 dirty 청크(cp 포함, 아직 지우지 않았다)를 자동 저장 큐로 넘겨 다음 틱부터 나눠 저장
            if (world.ioBackedUp()) { autosaveChunkQueue = autosaveOrder(); return dirtyChunks.size(); }
            saveDirtyChunk(cp);
        }
        return 0;
    }

    private void settleForSave() {
        syncAllMirrors();   // 플러그인이 고친 거울을 먼저 들여온다(N2b-4 — 그 사이 setUnsaved 일지가 저장 대상에 넣는다)
        // 마지막 틱의 편집으로 남은 빛 검사를 마저 돈다 — 안 그러면 새 블록 + 옛 빛이 저장되고, 다시 올릴 때 그 저장 빛을 믿는다(PR #304 검토 R2).
        // 빛이 바뀐 청크는 dirty 가 돼 아래에서 같이 저장된다. 방송은 다음 틱 그대로.
        if (level != null) level.runLightUpdates();
    }

    private void saveDirtyChunk(ChunkPos cp) {
        ChunkColumn col = ownedChunk(cp.x(), cp.z());
        if (col != null && col.dirty()) saveLoadedChunk(cp.x(), cp.z(), col);
        if (col != null) col.idleUndo(null);   // 미리 저장한 것도 이 저장에 든 셈이다
        dirtyChunks.remove(cp);
    }

    /**
     * save-all·종료 저장의 한 회차(이 region 몫). 첫 회차는 엔티티·POI 를 역압 없이 한 번에 저장하고(회차로 나누면 청크를 건너간 엔티티가 두 번
     * 저장되거나 빠진다) 지금 dirty 인 청크를 sweep 에 적은 뒤 넣는다. 다음 회차는 sweep 에 남은 것만 — 적어도 하나는 넣어 회차마다 나아간다.
     * 청크 하나가 실패해도 나머지를 하고, 메모리가 모자라면 그 회차를 접는다. 실패한 청크는 dirty 인 채 sweep 에 남는다.
     */
    void sweepSave(SaveSweep s, boolean first) {
        dropBodiesUnderPressure();
        if (first) {
            autosaveEntityQueue = null;
            autosaveChunkQueue = null;
            for (long key : present.snapshot()) sweepEntities(s, key);
        } else {
            for (long key : s.entityKeys()) if (present.contains(key)) sweepEntities(s, key);
        }
        try {
            settleForSave();
        } catch (Throwable t) {
            if (first || !World.outOfMemory(t)) s.stepFailed(t);
        }
        boolean one = !first;
        List<ChunkPos> todo = sweepChunks(s, first);
        long deadline = System.nanoTime() + (first ? FIRST_SWEEP_NANOS : SWEEP_BUDGET_NANOS);
        for (ChunkPos cp : todo) {
            if (!one && (world.sweepFull() || System.nanoTime() - deadline >= 0)) break;   // 틱이 돌 틈을 준다 — 나머지는 다음 회차에
            if (!one && world.sweepLaneFull(cp.x(), cp.z())) continue;
            one = false;
            long key = Regionizer.chunkKey(cp.x(), cp.z());
            try {
                saveDirtyChunk(cp);
                s.chunkSaved(key);
            } catch (Throwable t) {
                s.chunkFailed(key, t);
                if (World.outOfMemory(t)) break;
            }
        }
        // 못 넣은 것은 자동 저장도 함께 나눠 저장한다(이 저장이 마감에 걸려도 남지 않게)
        if (autosaveChunkQueue == null && !dirtyChunks.isEmpty()) {
            for (ChunkPos cp : todo) {
                if (!s.hasChunk(Regionizer.chunkKey(cp.x(), cp.z()))) continue;
                autosaveChunkQueue = autosaveOrder();
                break;
            }
        }
    }

    /** 첫 회차가 청크에 쓰는 시간 — 블록 엔티티가 있는 청크가 되도록 많이 플레이어·엔티티와 같은 때에 들어가게 길게 둔다. */
    private static final long FIRST_SWEEP_NANOS = 50_000_000L;
    /** 그다음 회차마다 region 을 붙잡는 시간. */
    private static final long SWEEP_BUDGET_NANOS = 20_000_000L;

    /** 이번 회차에 넣을 청크. 첫 회차는 sweep 에 적고, 블록 엔티티(상자 등)가 있는 청크를 앞에 둔다 — 플레이어·엔티티와 같은 때의 아이템이 저장되게. */
    private List<ChunkPos> sweepChunks(SaveSweep s, boolean first) {
        List<ChunkPos> todo = new ArrayList<>(), rest = new ArrayList<>();
        for (ChunkPos cp : new ArrayList<>(dirtyChunks)) {
            long key = Regionizer.chunkKey(cp.x(), cp.z());
            if (!first) {
                if (s.hasChunk(key)) todo.add(cp);
                continue;
            }
            ChunkColumn col = ownedChunk(cp.x(), cp.z());
            if (col == null || !col.dirty()) {
                saveDirtyChunk(cp);   // 저장할 것은 없고 목록에서만 뺀다
                continue;
            }
            s.addChunk(key);
            (col.blockEntities().isEmpty() ? rest : todo).add(cp);
        }
        todo.addAll(rest);
        return todo;
    }

    private void sweepEntities(SaveSweep s, long key) {
        try {
            saveEntities(key);
            s.entitiesSaved(key);
        } catch (Throwable t) {
            s.entitiesFailed(key, t);
        }
    }

    /** 이만큼의 틱에 한 번씩 올라온 청크를 모두 훑어, 그 사이 아무도 받아 가지 않은 패킷 본문을 놓는다. */
    static final int BODY_SCAN_TICKS = 200;
    private long[] bodyScan = {};
    private int bodyScanAt;

    /**
     * 패킷 본문(압축 전 약 30KB)을 청크마다 끝없이 들고 있지 않는다 — 다 받은 청크의 본문은 쓸 일이 없는데 청크 메모리의 3분의 1이 넘었다.
     * 틱마다 200분의 1씩 보고, 두 번 볼 동안(10~20초) 아무도 읽지 않은 것을 놓는다. 다시 필요하면 지금 내용으로 또 만든다(바이트까지 같다).
     */
    private void dropIdleBodies() {
        if (bodyScanAt >= bodyScan.length) {
            bodyScan = present.snapshot();
            bodyScanAt = 0;
        }
        int end = Math.min(bodyScan.length, bodyScanAt + bodyScan.length / BODY_SCAN_TICKS + 1);
        for (; bodyScanAt < end; bodyScanAt++) {
            long key = bodyScan[bodyScanAt];
            ChunkColumn col = ownedChunk(Regionizer.chunkX(key), Regionizer.chunkZ(key));
            if (col != null) col.ageBody();
        }
    }

    /** 힙이 많이 찬 동안 이만큼의 틱에 한 번씩 올라온 청크를 모두 훑는다. */
    static final int FREEZE_SCAN_TICKS = 40;
    /** 한 틱에 압축에 쓰는 시간 — 힙이 거의 찼으면 더 쓴다(그때는 GC 가 멈추는 시간이 훨씬 길다). */
    private static final long FREEZE_NANOS = 500_000L, FREEZE_TIGHT_NANOS = 5_000_000L;
    private long[] freezeScan = {};
    private int freezeScanAt;

    /**
     * 힙이 많이 차면 틱하지 않는 청크(시야 안이지만 시뮬레이션 거리 밖)의 블록·빛 배열을 압축해 둔다. 시야 16·시뮬레이션 8 이면 청크의 3분의 2 가
     * 여기 든다. 두 번 볼 동안 바뀌지 않은 청크만 — 읽거나 쓰면 그 섹션만 다시 풀리므로 게임·저장·패킷은 그대로다.
     */
    private void freezeColdChunks() {
        if (!org.domi.furnace.server.maintenance.MemoryWatch.filling()) return;
        if (freezeScanAt >= freezeScan.length) {
            freezeScan = present.snapshot();
            freezeScanAt = 0;
        }
        long deadline = System.nanoTime() + (org.domi.furnace.server.maintenance.MemoryWatch.tight() ? FREEZE_TIGHT_NANOS : FREEZE_NANOS);
        int end = Math.min(freezeScan.length, freezeScanAt + freezeScan.length / FREEZE_SCAN_TICKS + 1);
        while (freezeScanAt < end) {
            long key = freezeScan[freezeScanAt++];
            int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
            ChunkColumn col = ownedChunk(cx, cz);
            if (col == null) continue;
            if (blockInRange(cx, cz, false)) col.dropPacked();
            else if (col.freezeIfIdle() && System.nanoTime() > deadline) return;
        }
    }

    /** 이 region 이 마지막으로 본 메모리 부족 신호. */
    private int pressureSeen = World.memoryPressure();

    /** 메모리가 모자라다는 신호가 새로 왔으면 다시 만들 수 있는 패킷 본문을 모두 놓는다. */
    private void dropBodiesUnderPressure() {
        int now = World.memoryPressure();
        if (now == pressureSeen) return;
        pressureSeen = now;
        for (long key : present) {
            ChunkColumn col = ownedChunk(Regionizer.chunkX(key), Regionizer.chunkZ(key));
            if (col != null) col.dropBody();
        }
    }

    // 자동 저장은 한 틱에 몰아 하지 않고 틱마다 시간 예산(AUTOSAVE_BUDGET_NANOS) 안에서 나눠 한다 — 청크가 많이 바뀐 서버에서 5분마다 틱이 튀던 것.
    private static final long AUTOSAVE_BUDGET_NANOS = 4_000_000L;
    private java.util.ArrayDeque<Long> autosaveEntityQueue;
    private java.util.ArrayDeque<ChunkPos> autosaveChunkQueue;

    /** 이번 자동 저장에서 아직 훑지 않은 청크 수(엔티티 쪽·블록 쪽 중 많은 것, 시험용). */
    int autosavePending() {
        return Math.max(autosaveEntityQueue == null ? 0 : autosaveEntityQueue.size(), autosaveChunkQueue == null ? 0 : autosaveChunkQueue.size());
    }

    void beginAutosave() {
        var io = world.ioPool();
        if (io != null) io.execute(org.domi.furnace.server.map.MapStore::saveDirty);   // 지도 데이터는 IO 풀에서(바뀐 것만)
        publishRaids();
        world.autosaveDragonFight(this);
        var store = world.raidStore();
        if (io != null) io.execute(store::saveIfDirty);   // raids.dat(다른 region 은 마지막으로 올린 스냅샷)
        var stale = world.lightStale();
        if (io != null) io.execute(stale::saveIfDirty);   // 저장 빛을 믿지 않을 청크 표시(충돌해도 남게 — PR #304 검토 R3)
        world.logStorageOnce();
        autosaveEntityQueue = new java.util.ArrayDeque<>(present);
        autosaveChunkQueue = autosaveOrder();
    }

    /** 저장할 청크들. 상자·깔때기가 있는 것부터 — 서로 아이템을 주고받는 청크들의 저장 시각이 벌어지지 않게. */
    private java.util.ArrayDeque<ChunkPos> autosaveOrder() {
        var q = new java.util.ArrayDeque<ChunkPos>(dirtyChunks.size());
        for (ChunkPos cp : dirtyChunks) {
            if (hasBlockEntities(ownedChunk(cp.x(), cp.z()))) q.addFirst(cp);
            else q.addLast(cp);
        }
        return q;
    }

    private static boolean hasBlockEntities(ChunkColumn col) { return col != null && !col.blockEntities().isEmpty(); }

    private static <T> java.util.ArrayDeque<T> joinQueues(java.util.ArrayDeque<T> a, java.util.ArrayDeque<T> b) {
        if (a == null) return b;
        if (b != null) a.addAll(b);
        return a;
    }

    /** 이 틱의 저장 마감 시각 — 퇴출이 먼저 쓰고 남은 시간을 자동 저장이 쓴다(예산 하나를 공유). */
    private long saveDeadline;

    private void stepAutosave() {
        // 퇴출이 예산을 다 써도 틱마다 적어도 하나는 저장한다(아니면 자동 저장이 영영 진행되지 않을 수 있다). 마감은 처리 뒤에 본다.
        long deadline = saveDeadline;
        if (world.ioBackedUp()) return;
        Long key;
        while (autosaveEntityQueue != null && (key = autosaveEntityQueue.poll()) != null) {
            if (world.ioBackedUp()) { autosaveEntityQueue.addFirst(key); return; }
            saveEntities(key.longValue());
            if (System.nanoTime() > deadline) return;
        }
        ChunkPos cp;
        while (autosaveChunkQueue != null && (cp = autosaveChunkQueue.poll()) != null) {
            ChunkColumn col = ownedChunk(cp.x(), cp.z());
            boolean save = col != null && (col.dirty() || col.mirror() != null);
            // 레인이 밀렸거나 월드 전체의 저장 속도(AutosavePace)를 채웠다 — 다음 틱에
            if (world.ioBackedUp() || save && !world.autosaveTurn(hasBlockEntities(col))) { autosaveChunkQueue.addFirst(cp); return; }
            if (col != null && col.mirror() != null) syncMirror(col, true);   // 저장 직전 맞춤 지점(N2b-4 — 플러그인이 섹션 배열에 넣은 것도 이 저장에)
            if (col != null && col.dirty()) {
                saveLoadedChunk(cp.x(), cp.z(), col);
            }
            if (col != null) col.idleUndo(null);   // 미리 저장한 것도 이 저장에 든 셈이다
            dirtyChunks.remove(cp);
            if (System.nanoTime() > deadline) return;
        }
        autosaveEntityQueue = null;
        autosaveChunkQueue = null;
    }

    /** 로드된 청크의 엔티티를 저장한다(엔티티가 있거나 디스크에 있던 청크 — 바닐라 자동 저장의 storeChunkSections). */
    private void saveEntities() {
        if (level != null) for (long key : present) saveEntities(key);
    }

    private void saveEntities(long key) {
        int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
        ChunkColumn col = level == null ? null : ownedChunk(cx, cz);
        if (col == null) return;
        var root = level.chunkEntitiesForSave(col, cx, cz, false);
        if (root != null) world.saveEntitiesAsync(cx, cz, root);
        savePoi(cx, cz, col);
    }

    /** POI 가 바뀌었으면 poi/ 에 쓴다(바닐라 SectionStorage.saveDirty — 자동 저장과 내릴 때). */
    private void savePoi(int cx, int cz, ChunkColumn col) {
        var poi = col.poi();
        if (poi == null || !poi.dirty() || !world.chunkSaving(cx, cz)) return;   // 저장 안 함이면 dirty 를 남겨 둔다
        var root = poi.save(org.domi.furnace.server.world.anvil.AnvilChunkCodec.DATA_VERSION);
        if (root != null) world.savePoiAsync(cx, cz, root);
        poi.clearDirty();   // 넣은 뒤에 — 도중에 실패하면 다음에 다시 저장한다
    }

    /**
     * 레벨 31 티켓이 FULL(레벨 ≤ 33)로 붙잡은 청크인가: 플레이어 티켓(바닐라 PlayerTicketTracker — 서버 시야 안 체비셰프 정사각에 레벨 31, 둘레로 +1 씩
     * 번져 시야 + 2 까지 FULL)과 /forceload·플러그인 ticking 티켓(그 청크와 둘레 2). 구독은 둥근 모양만이라 정사각 모서리·시야 + 1·+ 2 고리는 이
     * 판정으로 안 내린다. 티켓을 다는 플레이어(관전자 규칙 포함)만 센다.
     */
    private boolean heldByPlayerTicket(ChunkPos cp) {
        return playerViewWithin(cp.x(), cp.z(), 2) || ticking31Within(cp.x(), cp.z(), 2);
    }

    /** heldByPlayerTicket 의 플레이어 몫({@link #playerViewWithin} 둘레 2)을 이번 틱 치 격자로 그린다. 너무 흩어져 있으면 null. */
    private TicketCover playerTicketCover() {
        TicketCover c = ticketCover;
        c.reset();
        boolean spectators = players.isEmpty() || world.levelServices().gameRule("spectatorsGenerateChunks");
        for (Player p : players.values()) {
            if (p.chunkUntracked() || !spectators && p.gameMode() == GameMode.SPECTATOR) continue;
            c.add((int) Math.floor(p.x()) >> 4, (int) Math.floor(p.z()) >> 4, world.ticketView(p) + 2);
        }
        return c.paint() ? c : null;
    }

    /** 유휴 정리가 이 청크를 두어야 하는가. cover 는 {@link #playerTicketCover}. 대부분의 청크는 격자 비트 하나로 끝난다. */
    private boolean heldFromEviction(long key, TicketCover cover) {
        int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
        if (cover != null && cover.covers(cx, cz)) return true;
        return world.loadingChunk(key) != null || world.ticketed(key) || !world.subscribers(new ChunkPos(cx, cz)).isEmpty()
                || cover == null && playerViewWithin(cx, cz, 2) || ticking31Within(cx, cz, 2);
    }

    /** 있는 청크가 모두 플레이어 시야 안이던 때의 청크 목록과 {@link #paintEpoch} — 그대로면 내릴 것도 유예를 지울 것도 없다. */
    private long[] coveredOf;
    private long coveredEpoch;

    /** 구독자 0인 "있는 청크"를 grace 후 퇴출(dirty면 저장). 로드 중인 청크는 끝날 때까지 둔다. 매 틱 호출. */
    private void evictIdleChunks() {
        refreshTickRanges();   // 플레이어가 이 틱에 움직였다
        long[] all = present.snapshot();
        if (all == coveredOf && coveredEpoch == paintEpoch) return;
        List<Long> drop = null;
        TicketCover cover = playerTicketCover();
        int graceTicks = world.chunkEvictionGraceTicks();
        boolean covered = cover != null;
        for (long key : all) {
            covered = covered && cover.covers(Regionizer.chunkX(key), Regionizer.chunkZ(key));
            if (heldFromEviction(key, cover)) {
                if (!evictGrace.isEmpty()) evictGrace.remove(key);   // 유예 중인 청크가 없으면 지울 것도 없다(X1)
                continue;
            }
            int[] g = evictGrace.get(key);
            if (g == null) evictGrace.put(key, g = new int[2]);   // {안 본 틱, 미리 저장했으면 1}
            if (++g[0] >= graceTicks) {
                if (drop == null) drop = new ArrayList<>();
                drop.add(key);
            } else if (g[0] >= IDLE_SAVE_TICKS && g[1] == 0 && saveIdleChunk(key)) {
                g[1] = 1;
            }
        }
        coveredOf = covered ? all : null;
        coveredEpoch = paintEpoch;
        if (drop == null) return;
        // 내리기 전에 남은 빛 검사를 마저 돈다 — 내린 청크의 검사는 다음 틱에 버려져 새 블록 + 옛 빛이 저장된다(PR #304 검토 R2).
        // 빛 작업 모드는 아래 settleLightForSave 가 그 청크에 닿는 밀린 빛만 끝낸다(틱마다 묶음을 다 기다리지 않게)
        if (level != null && !level.asyncLight()) level.runLightUpdates();
        // 퇴출(저장 포함)도 틱당 시간 예산 안에서 — 생성 청크도 dirty 라(F-14) 한꺼번에 내리면 틱이 수백 ms 튄다. 남은 것은 다음 틱에.
        long deadline = saveDeadline;
        for (long key : drop) {
            if (System.nanoTime() > deadline || world.ioBackedUp()) break;   // 내리지 않고 다음 틱에(레인 역압 포함)
            if (!unloadEventsKeep(key)) evictChunk(key);   // 앞 청크의 처리기가 이 청크를 붙잡았으면 둔다
        }
    }

    /**
     * 플레이어가 이 블록을 만졌다(상자 클릭·부수기·놓기·표지판). 플레이어 파일은 나갈 때 바로 쓰이므로, 만진 청크가 다음 자동 저장까지
     * 메모리에만 있으면 서버가 강제로 꺼졌을 때 둘이 어긋난다. 바닐라는 바뀐 청크를 10초 안에 쓴다. 여기서는 플레이어가 만진 곳만 써서 비용을
     * 줄인다(Paper 는 이것도 하지 않고 자동 저장까지 둔다 — 1.20.1 로 확인). 경계의 큰 상자 때문에 둘레 1칸이 걸친 청크도 함께. 이 region 스레드에서.
     */
    public void touchedByPlayer(int bx, int bz) {
        for (int cx = (bx - 1) >> 4; cx <= (bx + 1) >> 4; cx++) {
            for (int cz = (bz - 1) >> 4; cz <= (bz + 1) >> 4; cz++) touchedChunks.add(new ChunkPos(cx, cz));
        }
    }

    /** 블록 엔티티 내용이 바뀐 청크({@link ChunkLevel#saveSoon}) — 만진 청크와 같은 길로 곧 저장한다. */
    void saveSoon(ChunkPos cp) { touchedChunks.add(cp); }

    private void saveTouchedChunks() {
        if (!world.autosaveEnabled()) {
            touchedChunks.clear();   // save-off — 켠 뒤에는 자동 저장이 쓴다
            return;
        }
        long now = System.nanoTime();
        // 떠 놓고 돈다 — 저장 앞의 거울 맞추기가 옆 청크의 블록 엔티티를 바꿔 목록에 더할 수 있다
        for (ChunkPos cp : touchedChunks.toArray(new ChunkPos[0])) {
            ChunkColumn col = ownedChunk(cp.x(), cp.z());
            if (col == null || !col.dirty()) {
                touchedChunks.remove(cp);
                continue;
            }
            if (col.touchSaveAfter != 0 && now - col.touchSaveAfter < 0) continue;
            if (System.nanoTime() > saveDeadline || world.ioBackedUp()) return;   // 다음 틱에
            if (col.mirror() != null) syncMirror(col, true);
            if (level != null && !level.asyncLight()) level.runLightUpdates();
            saveDirtyChunk(cp);
            col.touchSaveAfter = System.nanoTime() + TOUCH_SAVE_COOLDOWN_NANOS;
            touchedChunks.remove(cp);
        }
    }

    /** 아무도 안 보게 된 청크를 이 틱 뒤에 한 번 저장한다(내리는 것은 유예가 끝난 뒤). */
    static final int IDLE_SAVE_TICKS = 20;

    /**
     * 유예 중인 청크를 미리 저장한다. 바닐라는 아무도 안 보는 청크를 곧바로 저장하고 내린다. 유예는 그대로라 금방 돌아온 플레이어는 다시 읽지 않는다.
     * 이번 틱에 못 하면(예산·레인) false — 다음 틱에 다시 온다.
     */
    private boolean saveIdleChunk(long key) {
        if (!world.autosaveEnabled()) return true;
        if (System.nanoTime() > saveDeadline || world.ioBackedUp()) return false;
        int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
        ChunkColumn col = ownedChunk(cx, cz);
        if (col == null) return true;
        if (level != null) {
            var root = level.chunkEntitiesForSave(col, cx, cz, false);
            if (root != null) world.saveEntitiesAsync(cx, cz, root);
        }
        // 내릴 때 플러그인이 저장을 막을 수 있으면(setSaveChunk(false)) 덮은 저장본을 들고 있다가 되돌린다. POI 는 되돌리지 않으므로 내릴 때만 쓴다
        boolean mayVeto = world.levelServices().gameEvents().wantsChunkUnload();
        if (!mayVeto) savePoi(cx, cz, col);
        if (col.mirror() != null) syncMirror(col, true);
        if (col.dirty()) {
            if (level != null && !level.asyncLight()) level.runLightUpdates();
            if (mayVeto && col.idleUndo() == null) col.idleUndo(new World.IdleSaveUndo());
            saveLoadedChunk(cx, cz, col, col.idleUndo());
            // 되돌릴 것이 있는 동안은 목록에 남긴다 — 자동 저장·save-all 이 지나가면 그것을 버린다
            if (!mayVeto) dirtyChunks.remove(new ChunkPos(cx, cz));
        }
        return true;
    }

    /** 내림 이벤트를 부르는 중인 청크(처리기 안의 unloadChunk 가 다시 들어오지 않게). */
    private final java.util.Set<Long> unloading = new java.util.HashSet<>();

    /**
     * EntitiesUnloadEvent 다음 ChunkUnloadEvent. Paper LevelChunk.unloadCallback 처럼 청크와 엔티티가 아직 올라와 있을 때 부르고 저장은 그 뒤라,
     * 처리기가 바꾼 것도 저장된다. 돌려주는 값은 청크를 저장하는가(setSaveChunk).
     */
    private boolean fireUnloadEvents(long key, int cx, int cz, ChunkColumn col) {
        var events = world.levelServices().gameEvents();
        boolean entities = level != null && col.entitiesLoaded() && events.wantsEntitiesUnload();
        if (!entities && !events.wantsChunkUnload()) return true;
        unloading.add(key);
        try {
            if (entities) events.entitiesUnload(world.dimension(), cx, cz, new java.util.ArrayList<>(level.entities().inChunk(cx, cz)));
            return events.chunkUnload(world.dimension(), cx, cz);
        } finally {
            unloading.remove(key);
            if (level != null && !level.asyncLight()) level.runLightUpdates();   // 처리기가 바꾼 블록의 빛
        }
    }

    /** 내림 이벤트 처리기가 이 청크를 붙잡았는가. */
    private boolean unloadEventsKeep(long key) {
        var events = world.levelServices().gameEvents();
        return (events.wantsChunkUnload() || events.wantsEntitiesUnload()) && heldFromEviction(key, null);
    }

    /** 청크 하나를 저장하고 내린다. 유휴 정리·플러그인 unloadChunk 가 같이 쓴다. */
    private void evictChunk(long key) {
        int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
        ChunkPos cp = new ChunkPos(cx, cz);
        ChunkColumn col = world.loadedChunk(cx, cz);
        if (col != null) {
            boolean save = fireUnloadEvents(key, cx, cz, col);
            if (world.loadedChunk(cx, cz) != col || !present.contains(key)) return;   // 처리기가 그사이 바꿨다
            if (unloadEventsKeep(key)) {   // 처리기가 붙잡았다(티켓). Paper 는 내림을 마치지 않고 다시 올리며 ChunkLoadEvent 를 부른다
                evictGrace.remove(key);
                world.levelServices().gameEvents().chunkLoad(world.dimension(), cx, cz, false);
                if (col.entitiesLoaded()) fireEntitiesLoad(cp);
                return;
            }
            // 저장본을 먼저 다 뜨고 그다음에 떼어 낸다 — 뜨다가 메모리가 모자라면 청크가 온전히 남아 다음 틱에 다시 내린다(예전엔 엔티티를 뺀 채
            // 실패해, 다시 내릴 때 빈 묶음이 저장된 엔티티를 덮었다)
            unloadMirror(cx, cz, col);   // 거울을 맞추고 떼어 낸 뒤 저장 판단(N2b-4, D3 경고)
            // 저장본에 없는 예약 틱이 있으면 바뀐 게 없어도 저장한다(내리면 사라지므로)
            boolean changed = col.dirty() || level != null && level.hasUnsavedTicks(cx, cz);
            if (changed) writeChunkTicks(cx, cz, col);
            ChunkSnapshot snap = save && changed ? snapshotForSave(cx, cz, col) : null;
            if (save) savePoi(cx, cz, col);
            boolean wasDirty = col.dirty();
            col.clearDirty();
            if (level != null) {   // 엔티티는 저장한 뒤 내린다(UNLOADED_TO_CHUNK). 플러그인이 청크 저장을 막아도 저장한다(Paper unloadStage2)
                org.domi.furnace.server.net.io.nbt.NbtCompound root;
                try {
                    root = level.chunkEntitiesForSave(col, cx, cz, true);
                } catch (Throwable t) {
                    if (wasDirty) col.markDirty();
                    throw t;
                }
                if (root != null) world.saveEntitiesAsync(cx, cz, root);
                col.entitiesLoaded(false);   // 이 아래에서 실패해 다시 내리더라도 빈 묶음으로 덮지 않게
            }
            if (save) savePoi(cx, cz, col);   // 빼는 동안 바뀐 것만
            for (var be : col.blockEntities().values()) be.setRemoved();   // 틱 목록에서 빠진다(다시 불러오면 새로 만든다)
            if (save && col.dirty()) {   // 빼는 동안 부른 이벤트의 처리기가 청크를 바꿨다 — 다시 뜬다
                try {
                    writeChunkTicks(cx, cz, col);
                    snap = snapshotForSave(cx, cz, col);
                } catch (OutOfMemoryError e) {
                    if (snap == null) throw e;   // 있으면 앞에 뜬 것이라도 저장한다
                }
            }
            if (snap != null) world.saveChunkAsync(snap, col);
            else if (!save && col.idleUndo() != null) world.undoIdleSave(cx, cz, col.idleUndo());   // 플러그인이 저장을 막았다 — 미리 저장한 것도 되돌린다
            if (level != null) level.dropChunkTicks(cx, cz);
            col.clearDirty();
            uninstalled(cx, cz);
        }
        if (level != null) level.raids().park(cx, cz);   // 중심 청크가 내려간 습격은 저장소로
        if (level != null) level.chunkUnloaded(cx, cz);
        evictGrace.remove(key);
        dirtyChunks.remove(cp);
        rz().release(this, cx, cz);
    }

    /**
     * Paper CraftWorld#unloadChunk(x, z, save): 로드된 청크를 지금 내린다. 다른 곳이 붙잡고 있으면(구독자·티켓·플레이어 시야·로드 중) 내리지 않고 false.
     * 이미 없으면 true. 저장은 항상 한다(Paper 1.21.1 은 save=false 로 내려도 변경을 저장한다 — 러너 실측). 소유 스레드에서만 부른다.
     */
    public boolean unloadChunkNow(int cx, int cz) {
        long key = Regionizer.chunkKey(cx, cz);
        if (!present.contains(key) || unloading.contains(key)) return true;
        ChunkPos cp = new ChunkPos(cx, cz);
        if (!world.subscribers(cp).isEmpty() || world.loadingChunk(key) != null || world.ticketed(key) || heldByPlayerTicket(cp)) return false;
        if (level != null && !level.asyncLight()) level.runLightUpdates();
        evictChunk(key);
        return !present.contains(key);
    }

    /** 올라와 있는 dirty 청크 하나의 저장본을 떠 IO 레인에 넣고 dirty 를 지운다. */
    private void saveLoadedChunk(int cx, int cz, ChunkColumn col) { saveLoadedChunk(cx, cz, col, null); }

    private void saveLoadedChunk(int cx, int cz, ChunkColumn col, World.IdleSaveUndo undo) {
        writeChunkTicks(cx, cz, col);
        world.saveChunkAsync(snapshotForSave(cx, cz, col), col, undo);
        col.clearDirty();
        if (level != null) level.markTicksStored(cx, cz);
        // 저장본에 실은 예약 틱 목록을 청크에 남겨 두지 않는다 — 진짜 예약은 레벨에 있고 저장할 때마다 새로 쓴다. 남겨 두면 예약마다
        // NBT 객체 여남은 개가 다음 저장까지 살아, 새로 만든 청크가 많은 서버는 자동 저장 뒤 메모리가 수백 MB 는다.
        var extra = col.extraNbt();
        if (level != null && extra != null) {
            org.domi.furnace.server.block.ChunkLevel.dropStoredTicks(extra);
            if (extra.tags().isEmpty()) col.extraNbt(null);
        }
    }

    private ChunkSnapshot snapshotForSave(int cx, int cz, ChunkColumn col) {
        if (level != null) level.settleLightForSave(cx, cz);   // 빛 작업 모드: 밀린 빛을 끝낸 뒤 저장(끄면 아무것도 안 함)
        return ChunkSnapshot.forSave(cx, cz, col);
    }

    /** 그 청크의 예약 틱을 청크 NBT(block_ticks·fluid_ticks·PostProcessing)에 쓴다. */
    private void writeChunkTicks(int cx, int cz, ChunkColumn col) {
        if (level == null) return;
        if (col.extraNbt() == null && !level.hasChunkTicks(cx, cz)) return;
        if (col.extraNbt() == null) col.extraNbt(new org.domi.furnace.server.net.io.nbt.NbtCompound());
        level.saveChunkTicks(cx, cz, col.extraNbt(), false);
    }

    /** 저장이 끝내 실패했다 — 그 청크가 아직 이 region 에 그대로 있으면 다시 dirty 로(다음 저장에 다시 싣는다). */
    void restoreDirtyAfterFailedSave(ChunkPos cp, ChunkColumn col) {
        if (world.loadedChunk(cp.x(), cp.z()) != col) {
            org.slf4j.LoggerFactory.getLogger(Region.class).error(Lang.t("world.chunk-save-lost-unloaded", cp));
            return;
        }
        col.markDirty();
        dirtyChunks.add(cp);
    }

    /** 저장을 다시 켠 청크 — 꺼 둔 동안의 변경이 다음 저장에 실리게(World#chunkSaving). */
    void markForSave(ChunkPos cp) {
        ChunkColumn col = world.loadedChunk(cp.x(), cp.z());
        if (col == null) return;
        col.markDirty();
        dirtyChunks.add(cp);
    }

    int dirtyChunkCount() {
        return dirtyChunks.size();
    }

    /** 이 region 스레드에서 플레이어 편입. */
    public void adopt(Player p) {
        world.assertOwns(this);
        players.put(p.entityId(), p);
        // 다음 틱을 기다리지 않고 지금부터 이 region 이 주인이다 — 그 사이의 플러그인 칸 쓰기가 미뤄지면 뒤에 받은 창 클릭이 옛 칸을 옮긴다
        p.currentLevel = level;
        p.ownerRegion = this;
        p.entered();
        observedPlayers = players.size();
        world.playerAdopted(p);   // 멱등 — 접속 등록이 누락돼도 탭/가시성 기준 집합에 항상 포함
        p.takeLeftBehind().forEach(p::send);   // 부활 패킷 없이 같은 레벨로 돌아왔다(엔드 관문·되돌림) — 클라이언트에 남은 떠난 자리의 엔티티
        RiderGroup riders = p.stowedRiders();
        if (riders != null) {   // 이 플레이어 위에 탄 채 함께 넘어온 것
            p.stowedRiders(null);
            adoptRiders(riders);
            org.domi.furnace.server.entity.Entity.reapplyPosition(p);   // 다음 탑승 틱을 기다리면 그동안 자리가 옛 region 의 청크를 가리킨다
        }
    }

    // ------------------------------------------------------------------ 탑승 묶음의 region 넘기기
    // 규칙: 탈것과 그 위의 모든 것은 늘 같은 region 에 있다. 뿌리 탈것이 움직이면 묶음째 넘기고, 다른 region 의 것을 태우면 그 자리에서 데려온다.

    /**
     * 방금 탄 r(과 그 승객)이 뿌리 탈것과 다른 region 에 있으면 뿌리의 region 으로 옮긴다. 플러그인이 멀리 있는 것을 태울 때 두 region 을 모두 가진
     * 스레드(빌림 구간)에서 부른다. 가졌는지 알 수 없으면(접속 처리 중 등) 그대로 두고 틱 끝의 넘기기가 맞춘다.
     */
    public static void gatherRiders(Rider r) {
        Region from = ownedRegionOf(r), to = ownedRegionOf(r.rootVehicle());
        if (from == null || to == null || from == to || from.world != to.world) return;
        RiderGroup g = from.takeRiders(r, true);
        to.adoptRiders(g);
        for (Player p : g.players()) {   // 같은 스레드의 다음 조회(소유 확인)가 새 region 을 보게
            p.currentLevel = to.level();
            p.ownerRegion = to;
        }
        r.vehicle().positionRider(r);
        org.domi.furnace.server.entity.Entity.reapplyPosition(r);
    }

    /** r 을 가진 region — 지금 스레드가 그 주인일 때만, 아니면 null. */
    private static Region ownedRegionOf(Rider r) {
        Region at = r instanceof Player p ? p.ownerRegion : r.levelNow() instanceof RegionLevel rl ? rl.region() : null;
        return at != null && at.isOwnerThread() && at.ownsRider(r) ? at : null;
    }

    /** r 위의 승객 전부(self 면 r 까지) 중 이 region 이 가진 것을 이 region 에서 뺀다. */
    private RiderGroup takeRiders(Rider r, boolean self) {
        List<Rider> all = new ArrayList<>();
        if (self) all.add(r);
        r.collectIndirectPassengers(all);
        List<Player> ps = new ArrayList<>();
        List<org.domi.furnace.server.entity.Entity> es = new ArrayList<>();
        for (Rider m : all) {
            if (!ownsRider(m)) continue;
            if (m instanceof Player p) {
                players.remove(p.entityId());
                ps.add(p);
            } else if (m instanceof org.domi.furnace.server.entity.Entity e) {
                level.entities().remove(e);
                es.add(e);
            }
        }
        return new RiderGroup(ps, es);
    }

    private void adoptRiders(RiderGroup g) {
        for (Player p : g.players()) adopt(p);
        for (var e : g.entities()) level().adoptEntity(e);
    }

    /** 다른 region 으로 넘기기 직전: 위에 탄 것을 이 region 에서 빼 p 에 실어 보낸다({@link #adopt} 가 함께 내려놓는다). */
    private void stowRiders(Player p) {
        if (!p.isVehicle()) return;
        RiderGroup g = takeRiders(p, false);
        if (!g.players().isEmpty() || !g.entities().isEmpty()) p.stowedRiders(g);
    }

    /**
     * r 이 이 region 을 떠나야 하면 갈 곳의 청크, 아니면 null. 승객은 뿌리 탈것을 따라간다 — 자기 자리가 아니라 뿌리의 자리로 정한다
     * (탈것과 따로 옮겨져도 다음 탑승 틱이 탈것 위로 되돌린다).
     */
    private ChunkPos handoffChunk(Rider r) {
        Rider at = r;
        if (r.isPassenger()) {
            Rider root = r.rootVehicle();
            if (!root.isRemoved()) at = root;
        }
        ChunkPos c = ChunkPos.ofBlock(at.x(), at.z());
        Region owner = rz().ownerOf(c.x(), c.z());
        return owner == this || owner != null && rz().merging(this, owner) ? null : c;
    }

    /** 플레이어의 승객 목록이 바뀌었으면 본인과 보는 사람 모두에게 알린다(ServerEntity.sendChanges 의 broadcastAndSend). */
    private void syncPlayerPassengers() {
        for (Player p : players.values()) {
            var now = p.passengers();
            var was = p.sentPassengers;
            if (now == was) continue;
            p.sentPassengers = now;
            var pkt = org.domi.furnace.server.net.protocol.play.SetPassengers.of(p);
            p.send(pkt);
            // 방금 타거나 내린 플레이어는 Player.startRiding·stopRiding 이 이미 바로 보냈다
            for (Player o : players.values()) if (o != p && was.contains(o) == now.contains(o) && o.tracked().containsKey(p.entityId())) o.send(pkt);
        }
    }

    /** 이 region 스레드에서 매 틱(게임 틱) 호출. */
    /** 틱 단계별 시간(-Dfurnace.tickstats): 0 블록틱, 1 조명, 2 플레이어 처리, 3 보임, 4 엔티티 넘김·정리·저장. 합계·최대(ns). */
    final long[] phaseSum = new long[5], phaseMax = new long[5];
    private long lapT;

    private void lap(int i) {
        org.domi.furnace.server.net.LoopWakes.poll();
        if (!Regionizer.STATS) return;
        long n = System.nanoTime();
        long d = n - lapT;
        phaseSum[i] += d;
        if (d > phaseMax[i]) phaseMax[i] = d;
        lapT = n;
    }

    /**
     * 수동 시계(헤드리스 시험 서버, Regionizer.manualClock): 이 region 이 마친 시험 틱 수. 잠금 안에서만 읽고 쓴다.
     * manualPass 는 이번 차례가 시험 틱인지(tryTake 가 잠금 안에서 정하고 afterTick 이 센다).
     */
    long manualDone;
    boolean manualPass;

    /** /tick step: 이 region 이 본 step 세대와 남은 걸음, 이번 세대에 처음부터 참여했는지(region 스레드 전용 — 쉬는 동안 잠금 안에서 이어받기). */
    private int stepGeneration;
    private int stepsLeft;
    private boolean stepJoined;
    /** 틱 뒤(Regionizer 잠금 안)에 남기는 요약: 본 세대, 참여 여부, 남은 걸음 — 병합 판정(stepCompatible)이 잠금 안에서 읽는다. */
    int stepSeen;
    boolean stepJoinedSummary;
    int stepLeftSummary;

    /** 새 region 이 /tick step 상태를 이어받는다: 생성 시점 세대(남은 걸음 0) 또는 나눈 부모의 세대·남은 걸음. */
    void inheritSteps(int generation, int left) {
        inheritSteps(generation, left, left > 0);
    }

    /** joined: 이 세대 step 에 참여 중인지(나눈 부모·합친 상대에게서 이어받는다). 요약도 함께 맞춘다(잠금 안). */
    void inheritSteps(int generation, int left, boolean joined) {
        this.stepGeneration = generation;
        this.stepsLeft = left;
        this.stepJoined = joined;
        updateStepSummary();
    }

    /** 요약 갱신(Regionizer 잠금 안, region 이 쉬는 동안). */
    void updateStepSummary() {
        stepSeen = stepGeneration;
        stepJoinedSummary = stepJoined;
        stepLeftSummary = stepsLeft;
    }

    boolean stepJoined() { return stepJoined; }

    int stepGeneration() { return stepGeneration; }

    int stepsLeft() { return stepsLeft; }

    /** /tick sprint: 이 region 이 본 sprint 세대와 남은 sprint 틱(region 스레드 전용). */
    private int sprintGeneration;
    private int sprintLeft;
    /** 틱 뒤(Regionizer 잠금 안)에 남기는 요약: 본 sprint 세대, 아직 sprint 틱이 남았는지 — 전역이 sprint 끝을 판정할 때 잠금 안에서 읽는다. */
    int sprintSeen;
    boolean sprintPending;
    /** 이 sprint 에 참여하는가(세대를 sprint 중에 처음 봤거나 참여하던 부모에서 나뉨) — 새로 생긴 region 은 참여하지 않는다. */
    private boolean sprintJoined;
    /** 이번 틱을 전역을 기다리느라 진행하지 않았다(Regionizer 가 곧 다시 잡는다). */
    private boolean sprintHeld;
    /** 요약: 참여 여부와 이번 sprint 에서 마친 틱 수(잠금 안). */
    boolean sprintJoinedSummary;
    long sprintDoneSummary;

    /** 새 region 이 sprint 상태를 이어받는다: 생성 시점 세대(남은 틱 0) 또는 나눈 부모의 세대·남은 틱. */
    void inheritSprint(int generation, int left, boolean joined) {
        this.sprintGeneration = generation;
        this.sprintLeft = left;
        this.sprintJoined = joined;
        this.sprintSeen = generation;
        this.sprintPending = left > 0;
        this.sprintJoinedSummary = joined;
        this.sprintDoneSummary = joined ? world.tickState().sprintTicks() - left : 0;
    }

    boolean sprintJoined() { return sprintJoined; }

    /** 세대가 바뀌면 참여 여부(그 순간 sprint 중인가)와 남은 sprint 틱(N 또는 0)을 다시 채운다. */
    private void refreshSprintGeneration(TickState ts) {
        if (sprintGeneration != ts.sprintGeneration()) {
            sprintGeneration = ts.sprintGeneration();
            sprintJoined = ts.sprinting();
            sprintLeft = sprintJoined ? ts.sprintTicks() : 0;
        }
    }

    /** lockstep: 남은 sprint 틱이 있는데 마친 틱 수가 전역이 시작한 틱 수에 닿았으면 참(이번 차례는 기다린다). */
    private boolean sprintHoldsNow() {
        TickState ts = world.tickState();
        refreshSprintGeneration(ts);
        return sprintLeft > 0 && ts.sprintTicks() - sprintLeft >= ts.sprintGlobalDone();
    }

    /** 병합(Regionizer 잠금 안, 둘 다 쉬는 중): 참여하지 않던 이 region 이 참여 region 을 흡수하면 그 sprint 상태를 이어받는다. */
    void adoptSprintFrom(Region o) {
        if (sprintJoined || !o.sprintJoined || o.sprintGeneration != world.tickState().sprintGeneration()) return;
        inheritSprint(o.sprintGeneration, o.sprintLeft, true);
    }

    boolean sprintHeld() { return sprintHeld; }

    int sprintGeneration() { return sprintGeneration; }

    int sprintLeft() { return sprintLeft; }

    /**
     * 틱 머리: 플레이어마다 바뀐 속도·데이터를 보는 사람에게 보낸다. 붐비면 서로 밀려 거의 모두가 매 틱 속도를 내므로 (사람 × 보는 사람) 개가 된다 —
     * 받는 사람마다 모아 이벤트 루프 작업 하나로 넘긴다(받는 순서는 같다).
     */
    private void sendPlayerChanges() {
        Player[] all = players.values().toArray(new Player[0]);
        for (Player p : all) p.beginGather();
        try {
            for (Player sp : all) {
                if (players.get(sp.entityId()) != sp) continue;   // 속도 이벤트가 앞 사람 차례에 다른 region 으로 옮겼다
                sp.sendTrackedVelocity();
                sp.sendPendingKnockback();   // 바닐라 sendChanges: hurtMarked 면 지금 속도를 보낸다 — 몹 틱보다 앞(지난 틱 몹 넉백은 서버 travel 한 번을 거친 값)
            }
        } finally {
            for (Player p : all) p.endGather();
        }
    }

    /** 틱 구역 step 표마다 이 region 에 남은 틱(구역이 없으면 null). 이 region 스레드만. */
    private java.util.Map<TickZoneSet.Step, Integer> zoneStepsLeft;

    public void tick() {
        world.assertOwns(this);
        syncBodiesLeft = MAX_SYNC_BODIES_PER_TICK;
        if (Regionizer.STATS) lapT = System.nanoTime();
        // /tick freeze: 정지 중이면 월드 진행만 건너뛴다(플레이어 처리·변경 방송은 계속). /tick step 은 정지 중에도 N 번 진행한다.
        TickState tickState = world.tickState();
        boolean frozen = tickState.frozen();
        if (stepGeneration != tickState.generation()) {
            stepGeneration = tickState.generation();
            stepsLeft = tickState.requestedSteps();
            stepJoined = true;   // 이 세대가 시작될 때 있던 region — 걸음을 처음부터 받는다
        }
        if (frozen && stepsLeft > 0) {
            stepsLeft--;
            frozen = false;
        }
        // /tick sprint: sprint 틱이면 정지여도 진행한다. 전역을 앞서는지는 runTick 이 먼저 보고 이 틱 자체를 건너뛴다(lockstep).
        refreshSprintGeneration(tickState);
        if (sprintLeft > 0) {
            sprintLeft--;
            frozen = false;
        }
        // 플러그인 RegionTickStartEvent·RegionTickEndEvent — 구독자가 없으면 flag 읽기 하나만
        var gameEvents = world.levelServices().gameEvents();
        org.domi.furnace.api.world.RegionTick tickHook = null;
        long tickHookStart = 0L;
        if (gameEvents.wantsRegionTick()) {
            tickHookStart = System.nanoTime();
            tickHook = gameEvents.regionTickStart(this, !frozen);
        }
        sendPlayerChanges();
        if (level != null) {   // 바닐라 ServerLevel.tick: 블록·유체 예약 틱 → 청크 틱(무작위 틱) → 청크 변경 방송 → 블록 이벤트 → 엔티티
            level.pollLight();   // 빛 작업 모드: 끝난 빛 묶음을 이 틱이 보기 전에 건다(끄면 할 일 없음)
            TickZoneSet zones = world.tickZones();   // 플러그인 틱 구역 — 없으면 EMPTY 라 아래는 예전 길 그대로
            if (zones.isEmpty()) {
                zones = null;
                zoneStepsLeft = null;
            } else if (zones.anyStep() && !frozen) {
                if (zoneStepsLeft == null) zoneStepsLeft = new java.util.IdentityHashMap<>();
                zones = zones.thaw(zoneStepsLeft, world.gameTime());   // 구역 step: 남은 틱이 있으면 이번 틱은 안 언 것으로
            }
            level.activation().zones(zones != null && zones.anyActivation() ? zones : null);
            refreshTickRanges();
            int n = frozen ? 0 : collectTickingChunks(zones);
            // 판정(바닐라 1.21.1): 무작위 틱 = TickingTracker ≤ 32(randomTicking), 예약 틱·블록 엔티티 = blockTicking, 블록 이벤트 = blockEventTicking, 엔티티 섹션 = ChunkHolder
            // ENTITY_TICKING(시야 거리 — 버리기·사라짐 검사), 엔티티 틱 = TickingTracker ≤ 31(시뮬레이션 거리 — 엔티티 tick·추적)
            level.tickBlocks(tickingChunks, n, frozen ? 0 : spawnChunkCount, frozen || spawnChunkCount == 0 ? 0 : naturalSpawnChunkCount(), this::randomTicking,
                    this::blockTicking, this::blockEventTicking, this::entitySectionTicking, this::entityInRange,
                    pl -> players.containsKey(pl.entityId()), players.values(), frozen, zones);
            lap(0);
            level.lightTickEnd();   // 끄면 runLightUpdates 그대로, 켜면 빛 작업에 넘긴다
            lap(1);
        }
        List<Player> handoff = new ArrayList<>();
        // 복사본을 돈다 — 플레이어 틱 안의 플러그인 이벤트가 다른 플레이어를 이 region 으로·밖으로 옮길 수 있다(gatherRiders)
        for (Player p : players.values().toArray(new Player[0])) {
            if (players.get(p.entityId()) != p) continue;
            org.domi.furnace.server.net.LoopWakes.poll();
            if (p.isDisconnected()) {
                // ServerPlayer.disconnect: 자고 있었으면 깨운다(목록 갱신은 빠진 뒤 — onTrackingEnd)
                if (p.isSleeping() && level != null) org.domi.furnace.server.entity.PlayerSleeping.stopSleepInBed(p, level, true, false);
                org.domi.furnace.server.entity.PlayerVehicleSave.onDisconnect(p, world.playerIo(), world.worldDir());   // PlayerList.remove 의 탈것
                org.domi.furnace.server.entity.PlayerPearlSave.onDisconnect(p, world.playerIo(), world.worldDir());
                if (p.itemHold != null) p.stopUsingItem();   // 플러그인 아이템 동작의 오래 쓰기: 나가서 끊김
                p.cancelWorldTeleport();   // 걸어 둔 플러그인 텔레포트는 거짓으로 끝난다
                players.remove(p.entityId());
                List<ChunkPos> received = unsubscribeAll(p);
                for (Integer eid : p.tracked().keySet()) world.removeTracker(eid, p);
                untrackedAll(p);
                // 저장은 ConnectionHandler.channelInactive가 IO 위치+인벤토리로 수행(여기선 0,0,0 위험).
                world.playerOffline(p.entityId());   // 다른 관찰자는 grace 후 탭에서 뺀다
                world.updateSleepingPlayerList();   // ServerLevel EntityCallbacks.onTrackingEnd
                broadcastRemove(p.entityId());
                if (level != null) level.playerLeft(p);
                chunksForgotten(p, received);
                p.worldKnown(null, world.levelServices().gameEvents());
                continue;
            }
            p.tickDropSpam();
            // 바닐라 ServerGamePacketListenerImpl.tick: 마지막 행동 뒤 player-idle-timeout 분이 지나면 쫓아낸다
            int idleMinutes = world.levelServices().playerIdleTimeoutMinutes();
            if (p.kickReason() == null && !(p instanceof org.domi.furnace.server.entity.DrivenPlayer) && org.domi.furnace.server.entity.PlayerIdle.timedOut(System.currentTimeMillis(), p.lastActionTime(), idleMinutes)) {
                p.kick(new org.domi.furnace.server.net.protocol.play.Disconnect(org.domi.furnace.api.text.Text.translatable("multiplayer.disconnect.idling")), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.IDLING);
            }
            // 플러그인이 만든 접속자(placeNewPlayer): 아래의 서버 몸통 대신 객체의 tick() 이 정한다(Paper 는 doTick 을 부르지 않는다)
            var driven = p instanceof org.domi.furnace.server.entity.DrivenPlayer d && d.body() != null ? d : null;
            if (driven == null) {
                p.tickCooldowns();
                p.tickAttackStrength();
                p.tickSwing();
            }
            p.tickRiding();
            tickCamera(p);
            // 바닐라 ChunkMap.move — 이동 패킷마다 엔티티 보임을 다시 본다(탄 동안은 회전 패킷이 매 틱 온다)
            boolean moved = processMoves(p);
            if ((moved || p.vehicle() != null) && level != null) level.playerMoved(p);
            p.drainPending();
            org.domi.furnace.server.entity.PlayerMoveValidator.tick(p);   // 틱 머리: 기준 위치·패킷 수·떠 있는 틱(비행 킥)
            p.currentLevel = level;
            p.ownerRegion = this;
            p.drainOwnerTasks();   // 다른 스레드가 맡긴 플레이어 작업(발전 과제·통계·점수) — 주인 스레드에서
            // 플러그인 다른 월드 텔레포트(와 그 뒤에 걸린 같은 월드 텔레포트) — 다른 월드면 이 region 에서 떼어 목적 월드로 보낸다
            if (players.get(p.entityId()) != p) continue;   // 맡긴 작업이 다른 region 의 탈것에 태웠다 — 남은 틱은 그 region 이
            var worldTp = p.takeWorldTeleport();
            if (worldTp != null && sendAcrossForPlugin(p, worldTp)) { players.remove(p.entityId()); continue; }
            drivenDone: {   // 덤 틱 플레이어는 서버 몸통을 건너뛴다(고리를 메서드로 쪼개지 않는다 — 진짜 접속자 경로의 JIT 모양을 그대로 둔다)
            if (driven != null) {
                tickDriven(driven);
                break drivenDone;
            }
            if (level != null) org.domi.furnace.server.entity.PlayerSleeping.tick(p, level);   // Player.tick 머리의 잠 카운터·침대 확인
            tickVitals(p);
            org.domi.furnace.server.entity.PlayerShoulders.tick(p);   // 어깨 몹 울음·내려놓기 조건(aiStep 끝)
            if (level != null && world.probe() != null) org.domi.furnace.server.entity.PlayerPose.update(p, level, world.probe(), blocks);
            org.domi.furnace.server.entity.ElytraFlight.tick(p, level);   // aiStep 의 updateFallFlying·travel(겉날개)
            if (level != null) {
                p.motion().tick(level);   // 서버 물리 그림자(doTick → travel): 속도·충돌만, 자리는 그대로
                var m = p.motion();
                if (m.shadowMoved()) serverTravelEmission(p, m, m.shadowX(), m.shadowY(), m.shadowZ());
                // 이동 패킷들과 서버 travel 이 지나온 칸의 효과를 틱마다 한 번(바닐라 aiStep 의 applyEffectsFromBlocks). 엔드에서 크레딧을 띄우면 이 region 에서 뺀다
                if (applyEffectsFromBlocks(p, true)) { players.remove(p.entityId()); continue; }
            }
            p.tickBodyRotation(p.motion().shadowMoved() ? p.motion().shadowX() - p.x() : 0.0, p.motion().shadowMoved() ? p.motion().shadowZ() - p.z() : 0.0);
            // baseTick 의 handlePortal(차원을 옮기면 이 region 에서 빠진다)
            if (players.get(p.entityId()) != p) continue;
            if (level != null && handlePlayerPortal(p)) { players.remove(p.entityId()); continue; }
            org.domi.furnace.server.map.MapItems.tick(p, MapTerrain::new, p.dimension(), world.dayTime(),   // Inventory.tick 의 지도·나침반 + 갱신 패킷
                    (stack, slot) -> org.domi.furnace.server.item.LodestoneCompasses.tick(p, slot, stack, level, world));
            var enchantHooks = org.domi.furnace.server.block.EnchantmentHooks.get();
            if (enchantHooks != null) enchantHooks.tick(p);
            var itemHooks = org.domi.furnace.server.block.ItemBehaviorHooks.get();   // 같은 자리의 플러그인 아이템 동작 inventoryTick
            if (itemHooks != null) itemHooks.inventoryTick(p);
            if (p.takeXpDelay > 0) p.takeXpDelay--;
            org.domi.furnace.server.entity.Consuming.tick(p, this);
            org.domi.furnace.server.entity.Tridents.tickSpin(meleeWorld, p, t -> meleeAttack(p, t));   // 급류 회전 공격
            p.tickArrowCount();    // 박힌 화살이 20 × (30 − 수) 틱마다 하나씩 빠진다
            p.syncLivingFlags();   // 사용 중(먹기·활·방패) 플래그를 다른 사람에게
            org.domi.furnace.server.entity.PlayerLocationEffects.tick(p, level, () -> onSoulSpeedBlock(p));   // 칸 이동·발 장비 변경 시 영혼 가속·서리 걸음
            org.domi.furnace.server.entity.PlayerLocationEffects.tickEffects(p, level, () -> onSoulSpeedBlock(p));   // 영혼 가속 tick 효과(소울 입자·소리)
            p.syncEquipment();     // 든 아이템·방어구가 바뀌면 다른 사람에게(set_equipment)
            pushEntities(p);
            touchEntities(p);
            tickBreaking(p);
            broadcastInventory(p);
            }
            if (players.get(p.entityId()) != p) continue;
            if (p.takeChunkResend()) dropChunkTracking(p);   // 부활: 구독을 비워 새 플레이어처럼 다시 받는다
            if (handoffChunk(p) != null) {
                // 텔레포트 등으로 다른 region(또는 아무도 없는 곳)에 섰다 → 그 청크 주인에게 넘긴다
                players.remove(p.entityId());
                handoff.add(p);
                continue;
            }
            if (p.chunkUntracked()) {
                // 바닐라 ChunkMap.removeEntity(죽고 20틱 뒤 remove(KILLED) → onDestroyed): 청크 추적에서 빠졌다 — 더 보내지 않고 구독(=플레이어 티켓)을 푼다
                if (!p.loadedChunks().isEmpty() || p.queuedCenter() != null || !p.pendingChunks().isEmpty()) dropChunkTracking(p);
            } else {
                updateChunks(p);
                sendQueuedChunks(p);
                loadCornerChunks(p);
            }
        }
        if (level != null) {   // 플레이어를 뿌리로 둔 승객들(엔티티가 뿌리인 묶음은 엔티티 틱이 이미 돌았다)
            for (Player p : players.values().toArray(new Player[0])) {
                if (p.isVehicle() && !p.isPassenger() && !p.isDisconnected() && players.get(p.entityId()) == p) level.tickPlayerRiders(p);
            }
        }
        lap(2);
        if (!players.isEmpty()) {
            // 시야가 닿는 플레이어는 모두 같은 region 에 있다(시야 청크를 가진 region 끼리는 합쳐진다).
            Shown[] candidates = new Shown[players.size()];
            java.util.Set<Integer> here = new java.util.HashSet<>(candidates.length * 2);
            int n = 0;
            for (Player p : players.values()) {
                Shown s = new Shown(p, world.onlinePlayer(p.entityId()) == null);
                candidates[n++] = s;
                here.add(s.id);
            }
            Integer[] ids = visibleIds(candidates);
            for (Player p : players.values()) updateVisibility(p, candidates, ids, here);
            syncPlayerPassengers();
            if (++latencyCounter >= LATENCY_BROADCAST_TICKS) {
                latencyCounter = 0;
                broadcastLatencies();
            }
        }
        lap(3);
        for (Player p : handoff) {
            ChunkPos to = handoffChunk(p);
            stowRiders(p);
            world.runAtChunk(to != null ? to : p.chunkPos(), r -> r.adopt(p));
        }
        if (level != null && level.debug() != null) level.debug().tick(players.values());
        if (level != null) level.flushAcks();   // 바닐라: 연결 틱 첫머리의 블록 변경 ack — 이 틱의 방송 뒤
        handOffEntities();
        dropIdleBodies();
        freezeColdChunks();
        saveDeadline = System.nanoTime() + AUTOSAVE_BUDGET_NANOS;
        evictIdleChunks();
        if (!touchedChunks.isEmpty()) saveTouchedChunks();
        if (++autosaveCounter >= world.autosaveTicks() && world.autosaveEnabled()) {
            autosaveCounter = 0;
            beginAutosave();
        }
        if (autosaveEntityQueue != null || autosaveChunkQueue != null) stepAutosave();
        lap(4);
        if (tickHook != null) gameEvents.regionTickEnd(tickHook, System.nanoTime() - tickHookStart);
    }

    private void startTracking(Player a, int eid, PlayerTrack t) {
        a.track(eid, t);
        world.addTracker(eid, a);
    }

    /**
     * 바닐라 TrackedEntity.removePlayer(플레이어 대상, 관찰자 a 의 주인 스레드): 추적에서 빼고 지운다. Paper 추적기처럼 대상 청크의 주변 플레이어가
     * 바뀔 때까지 다시 스폰하지 않는다({@link Player#holdTrack}).
     */
    public void untrackPlayerEntity(Player a, int eid) {
        if (!ownsPlayer(a) || !stopTracking(a, eid)) return;
        a.send(new RemoveEntities(java.util.List.of(eid)));
        a.holdTrack(eid, true, playerHoldKey(eid));
    }

    /** 플레이어 대상 eid 의 청크 주변 플레이어 표지(이 region 의 플레이어 기준). 대상이 이 region 에 없으면 그 사실 자체가 표지다. */
    private long playerHoldKey(int eid) {
        Player b = players.get(eid);
        if (b == null) return Long.MIN_VALUE;
        var c = b.chunkPos();
        return org.domi.furnace.server.entity.EntityTracker.nearbyKey(c.x(), c.z(), players.values(), p -> Math.max(2, p.viewDistance()));
    }

    private boolean stopTracking(Player a, int eid) {
        if (!a.untrack(eid)) return false;
        world.removeTracker(eid, a);
        untracked(a, world.onlinePlayer(eid));
        return true;
    }

    /** 플레이어 a 가 플레이어 b 를 그만 본다(Paper PlayerUntrackEntityEvent). 이미 나가 찾을 수 없으면 부르지 않는다. */
    private void untracked(Player a, Player b) {
        if (b != null) world.levelServices().gameEvents().playerUntrackEntity(a, b);
    }

    /** a 가 보던 플레이어 모두(나감·차원 이동). */
    private void untrackedAll(Player a) {
        if (!world.levelServices().gameEvents().listensUntrack()) return;
        for (Integer eid : a.tracked().keySet().toArray(new Integer[0])) untracked(a, world.onlinePlayer(eid));
    }

    // ------------------------------------------------------------------ 생존(낙하·물·공기·허기)

    /** 이 region 이 가진 청크의 블록(없으면 -1). 마지막 청크를 기억해 같은 청크 연속 조회를 싸게 한다. */
    private final PlayerProbe.Blocks blocks = new PlayerProbe.Blocks() {
        private ChunkPos lastPos;
        private ChunkColumn last;

        @Override
        public int stateAt(int x, int y, int z) {
            int cx = x >> 4, cz = z >> 4;
            ChunkColumn c;
            if (lastPos != null && lastPos.x() == cx && lastPos.z() == cz) {
                c = last;
            } else {
                lastPos = new ChunkPos(cx, cz);
                last = c = ownedChunk(cx, cz);
            }
            if (c == null) return -1;
            if (y < c.minY() || y > c.maxY()) return ChunkSection.AIR;
            return c.getBlock(x & 15, y, z & 15);
        }
    };

    /** 이번 틱까지 들어온 위치 패킷들을 순서대로 — 점프·이동 소모와 낙하 판정(바닐라 handleMovePlayer 마다). */
    /** 이 region 이 그 플레이어를 가졌는가(region 스레드에서). */
    public boolean hasPlayer(Player p) { return players.containsKey(p.entityId()); }

    /** CraftBukkit PlayerMoveEvent 의 간격: 거리² 문턱(1/256 칸²)과 회전 합 문턱(10°). */
    private static final float MOVE_EVENT_DISTANCE_SQR = 1.0F / 256.0F;
    private static final float MOVE_EVENT_ROTATION = 10.0F;

    /**
     * 위치 패킷 하나를 받아들인 뒤의 PlayerMoveEvent(CraftBukkit ServerGamePacketListenerImpl.handleMovePlayer 의 규칙): 마지막으로 알린 자리에서
     * 거리² &gt; 1/256 이거나 |Δyaw| + |Δpitch| &gt; 10° 일 때만 부른다 — 시선만 크게 돌려도 불리고 작은 떨림은 불리지 않는다. 기준(from)은
     * 알린 자리이고 문턱 아래 움직임은 기준을 옮기지 않는다(쌓여서 문턱을 넘으면 그때 부른다). 죽은·자는 플레이어는 부르지 않는다(isImmobile).
     * 취소되면 서버 위치를 기준 자리로 되돌리고 보정 텔레포트(검증 거부와 같은 방식, 이벤트 우회, 시선도 기준 시선으로). 취소되지 않았으면 true.
     */
    private boolean movedEvent(Player p, Player.MoveSample prev, Player.MoveSample m, org.domi.furnace.server.entity.PlayerMoveValidator.Check packet) {
        boolean raw = packet != null && packet.hasRot();   // 회전이 든 패킷은 원값, 아니면 서버의 지금 시선
        float toYaw = raw ? packet.yaw() : p.yaw(), toPitch = raw ? packet.pitch() : p.pitch();
        if (!p.moveEventBaseSet()) {   // 접속·텔레포트 직후 첫 패킷: 이 자리가 기준(CraftBukkit lastPosX = 도착 자리) — 이 패킷은 부르지 않는다
            if (prev == null) { p.moveEventBase(m.x(), m.y(), m.z(), toYaw, toPitch); return true; }
            p.moveEventBase(prev.x(), prev.y(), prev.z(), toYaw, toPitch);
        }
        double dx = p.moveEventX() - m.x(), dy = p.moveEventY() - m.y(), dz = p.moveEventZ() - m.z();
        double distSqr = dx * dx + dy * dy + dz * dz;
        float angle = Math.abs(p.moveEventYaw() - toYaw) + Math.abs(p.moveEventPitch() - toPitch);
        if (!(distSqr > MOVE_EVENT_DISTANCE_SQR || angle > MOVE_EVENT_ROTATION)) return true;
        if (p.isSleeping() || p.vitals().health() <= 0.0F) return true;
        double fx = p.moveEventX(), fy = p.moveEventY(), fz = p.moveEventZ();
        float fyaw = p.moveEventYaw(), fpitch = p.moveEventPitch();
        p.moveEventBase(m.x(), m.y(), m.z(), toYaw, toPitch);
        var res = world.levelServices().gameEvents().playerMoveResult(p, fx, fy, fz, fyaw, fpitch, m.x(), m.y(), m.z(), toYaw, toPitch);
        if (!res.cancelled() && res.to() == null) return true;
        if (!res.cancelled()) {
            // 처리기가 setTo 로 도착 위치를 바꿨다(CraftBukkit): 그 자리로 텔레포트(원인 UNKNOWN)하고 이 패킷 처리는 여기서 끝낸다
            var t = res.to();
            p.pluginTeleport(t.x(), t.y(), t.z(), t.yaw(), t.pitch(), "UNKNOWN", 0, world::otherWorld);
            return false;
        }
        // 플러그인 PlayerMoveEvent 취소: 검증기가 이미 옮긴 서버 위치를 기준 자리로 되돌리고 보정 텔레포트
        p.moveEventBase(fx, fy, fz, fyaw, fpitch);
        p.applyMove(fx, fy, fz, org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(fyaw), org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(fpitch), prev != null ? prev.onGround() : p.onGround());
        p.moveAnchor(new Player.MoveSample(fx, fy, fz, prev != null ? prev.onGround() : p.onGround(), false));
        if (p.hasTeleporter()) {
            p.moveRejectHold = true;
            p.correctTo(fx, fy, fz, fyaw, fpitch);
        }
        return false;
    }

    /**
     * 조종하는 탈것의 위치 패킷(move_vehicle): 검증(VehicleMoves)을 지나면 걸을 때와 같은 문턱으로 PlayerMoveEvent 를 부른다(CraftBukkit
     * handleMoveVehicle — from 은 마지막으로 알린 자리, to 는 패킷의 자리·시선). 취소하면 탈것을 옮기기 전 자리로 되돌린다.
     */
    public void vehicleMove(Player p, double x, double y, double z, float yRot, float xRot, boolean onGround) {
        if (!(p.rootVehicle() instanceof org.domi.furnace.server.entity.Entity v)) return;
        double ox = v.x(), oy = v.y(), oz = v.z();
        float oyRot = v.yRot(), oxRot = v.xRot();
        if (org.domi.furnace.server.entity.VehicleMoves.handle(p, x, y, z, yRot, xRot, onGround) != org.domi.furnace.server.entity.VehicleMoves.Result.ACCEPTED) return;
        if (!p.moveEventBaseSet()) p.moveEventBase(p.x(), p.y(), p.z(), p.yaw(), p.pitch());
        double fx = p.moveEventX(), fy = p.moveEventY(), fz = p.moveEventZ();
        float fyaw = p.moveEventYaw(), fpitch = p.moveEventPitch();
        double dx = fx - x, dy = fy - y, dz = fz - z;
        if (!(dx * dx + dy * dy + dz * dz > MOVE_EVENT_DISTANCE_SQR || Math.abs(fyaw - yRot) + Math.abs(fpitch - xRot) > MOVE_EVENT_ROTATION)) return;
        p.moveEventBase(x, y, z, yRot, xRot);
        var res = world.levelServices().gameEvents().playerMoveResult(p, fx, fy, fz, fyaw, fpitch, x, y, z, yRot, xRot);
        if (res.cancelled()) {
            p.moveEventBase(fx, fy, fz, fyaw, fpitch);
            if (!v.isRemoved() && p.rootVehicle() == v) org.domi.furnace.server.entity.VehicleMoves.undo(p, v, ox, oy, oz, oyRot, oxRot);
        } else if (res.to() != null) {
            var t = res.to();
            p.pluginTeleport(t.x(), t.y(), t.z(), t.yaw(), t.pitch(), "UNKNOWN", 0, world::otherWorld);
        }
    }

    private boolean processMoves(Player p) {
        PlayerProbe probe = world.probe();
        Player.MoveSample m;
        boolean any = false;
        p.validatesMoves = true;   // 이 region 이 검증한다 — 연결은 위치를 발행하지 않고 검증 대기열에 넣는다
        while ((m = p.pollMove()) != null) {
            if (m == Player.MoveSample.TICK_END) { p.handleClientTickEnd(); continue; }
            any = true;
            double beforeX = p.x(), beforeY = p.y(), beforeZ = p.z();
            org.domi.furnace.server.entity.PlayerMoveValidator.Check packet = m.check();   // 패킷의 감기지 않은 시선 — CraftBukkit 은 to.setYaw(packet.yRot) 원값끼리 비교한다
            if (m.teleport()) {
                // 서버가 정한 자리: 뒤따르는 검증 패킷의 기준이 되도록 위치를 먼저 맞춘다(회전은 곧 드레인이 맞춘다)
                p.applyMove(m.x(), m.y(), m.z(), p.yaw(), p.pitch(), p.onGround());
                p.teleportApplied(m);
                org.domi.furnace.server.entity.PlayerMoveValidator.teleported(p, m.x(), m.y(), m.z());
                p.passedBlocks.clear();   // teleportSetPosition: movementThisTick.clear()
                p.clearMoveEventBase();   // CraftBukkit teleport: lastPos 를 도착 자리로 — 다음 이동 패킷이 그 자리(와 그때 시선)를 기준으로 잡는다
            } else if (m.check() != null) {
                // 바닐라 handleMovePlayer 검증: 되돌렸으면 이 패킷은 없던 것(위치·소모 계산 없음)
                if (p.moveRejectHold) continue;
                if (p.vehicle() != null) {
                    // 바닐라 handleMovePlayer 의 isPassenger 분기: 탄 동안 받은 위치는 버리고 회전만 받는다.
                    // 타기 직전에 보낸 걸음 패킷이 탄 뒤에 검증되면 탈것 위 자리와 비교해 moved wrongly 로 되돌리던 것을 막는다.
                    var c = m.check();
                    if (c.hasRot()) p.applyRotation(org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(c.yaw()),
                            org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(c.pitch()), p.onGround());
                    continue;
                }
                if (!org.domi.furnace.server.entity.PlayerMoveValidator.handle(level(), p, m.check(), m.onGround())) continue;
                m = new Player.MoveSample(p.x(), p.y(), p.z(), m.onGround(), false);
            }
            Player.MoveSample prev = p.moveAnchor();
            if (!m.teleport() && !movedEvent(p, prev, m, packet)) continue;
            if (level != null && packet != null) p.passedBlocks.record(beforeX, beforeY, beforeZ, m.x(), m.y(), m.z());   // recordMovementThroughBlocks
            else if (level != null && !m.teleport() && prev != null) p.passedBlocks.record(prev.x(), prev.y(), prev.z(), m.x(), m.y(), m.z());
            p.moveAnchor(m);
            if (m.teleport() || prev == null || probe == null) continue;
            boolean sneaking = p.sneaking();
            double height = p.bbHeight();
            double eye = p.eyeY() - p.y();
            double dx = m.x() - prev.x(), dy = m.y() - prev.y(), dz = m.z() - prev.z();
            int[] landingPos = probe.onPosLegacyPos(blocks, m.x(), m.y(), m.z(), p.bbWidth(), m.onGround());
            int landingState = blocks.stateAt(landingPos[0], landingPos[1], landingPos[2]);
            String landing = landingState < 0 ? null : probe.nameOf(landingState);
            boolean inWater = probe.inWater(blocks, m.x(), m.y(), m.z(), p.bbWidth(), height);
            boolean eyeInWater = probe.eyeInWater(blocks, m.x(), m.y(), m.z(), eye);
            String climbable = probe.climbable(blocks, m.x(), m.y(), m.z());
            boolean waterOnPath = dy < 0 && probe.waterOnPath(blocks, m.x(), prev.y(), m.y(), m.z());
            p.vitals().currentMoveY(m.y());
            p.vitals().landingStalagmite(landingState >= 0 && org.domi.furnace.server.block.B.behavior(landingState)
                    instanceof org.domi.furnace.server.block.types.PointedDripstoneBlock
                    && org.domi.furnace.server.block.types.PointedDripstoneBlock.isStalagmiteTip(landingState)
                    ? new org.domi.furnace.server.block.Pos(landingPos[0], landingPos[1], landingPos[2]) : null);
            p.vitals().onMove(dx, dy, dz, prev.onGround(), m.onGround(), p.sprinting(), sneaking,
                    inWater, eyeInWater, climbable, landing, waterOnPath);
            double landed = p.vitals().landedFallDistance();
            if (landed > 0.0f && level != null && landingState >= 0) {   // ServerPlayer.checkFallDamage: 철퇴 착지 입자가 LivingEntity 입자보다 먼저
                org.domi.furnace.server.entity.LandingParticles.spawnMaceDustPillar(level, p.vitals(), landingPos[0], landingPos[1], landingPos[2], landingState, landed);
            }
            // LivingEntity.checkFallDamage 머리의 onChangedBlock(위치에 따라 켜지는 마법 부여) — 착지 입자보다 먼저
            if (landed > 0.0f && level != null) org.domi.furnace.server.entity.PlayerLocationEffects.landed(p, level, () -> onSoulSpeedBlock(p));
            if (landed > 0.0f && level != null && landingState >= 0) {
                // 바닐라 LivingEntity.checkFallDamage 의 착지 블록 입자(ServerPlayer.doCheckFallDamage → super): 발밑 칸 getOnPosLegacy
                org.domi.furnace.server.entity.LandingParticles.spawn(level, m.x(), m.y(), m.z(),
                        new org.domi.furnace.server.block.Pos((int) Math.floor(m.x()), (int) Math.floor(m.y()), (int) Math.floor(m.z())),
                        new org.domi.furnace.server.block.Pos(landingPos[0], landingPos[1], landingPos[2]), landingState, landed,
                        p.attributes().value(org.domi.furnace.server.attribute.Attribute.SAFE_FALL_DISTANCE));
            }
            if (landed > 0.0f && level != null) {
                // 바닐라 doCheckFallDamage → Block.fallOn(getOnPosLegacy 칸). 피해는 위 onMove 가 이미 처리했다
                int[] at = probe.onPos(blocks, 0.2f, m.x(), m.y(), m.z(), p.bbWidth(), m.onGround());
                var onPos = new org.domi.furnace.server.block.Pos(at[0], at[1], at[2]);
                int state = level.getBlockState(onPos);
                if (org.domi.furnace.server.block.types.FarmBlock.isFarmland(state)) {
                    org.domi.furnace.server.block.types.FarmBlock.playerFallOn(level, state, onPos, new org.domi.furnace.server.block.PlayerActor(p),
                            landed, p.bbWidth(), p.bbHeight());
                }
            }
            // Block.fallOn 의 블록 쪽(피해는 위에서): 거북 알은 1/3 로 하나 깨진다
            if (level != null && landingState >= 0 && p.gameMode() != GameMode.SPECTATOR && p.vitals().landedOnLastMove()
                    && org.domi.furnace.server.block.B.behavior(landingState) instanceof org.domi.furnace.server.block.types.TurtleEggBlock egg) {
                egg.fallOnPlayer(level, new org.domi.furnace.server.block.Pos(landingPos[0], landingPos[1], landingPos[2]), landingState, p);
            }
            if (landed > 0.0f && level != null) {
                // Entity.checkFallDamage: fallOn 뒤 HIT_GROUND 게임 이벤트. 맥락 블록은 지지 블록(getOnPos 1e-5 아래; 지지 블록이 없을 때 바닐라는 getOnPosLegacy 칸 — 여기선 발 밑 칸으로 근사)
                int[] support = probe.onPos(blocks, 1.0E-5f, m.x(), m.y(), m.z(), p.bbWidth(), m.onGround());
                int hitState = blocks.stateAt(support[0], support[1], support[2]);
                level.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.HIT_GROUND,
                        new org.domi.furnace.server.entity.Vec3(m.x(), m.y(), m.z()),
                        org.domi.furnace.server.world.gameevent.GameEventContext.of(p, hitState < 0 ? landingState : hitState));
            }
            if (level != null && p.gameMode() != GameMode.SPECTATOR) {
                p.movementEmission.onMove(level, p, m.x(), m.y(), m.z(), dx, dy, dz, m.onGround(), inWater);
            }
        }
        return any;
    }

    /**
     * Player.touch(바닐라 aiStep 끝): 살아 있고 관전자가 아니면 몸통을 (1, 0.5, 1) 넓힌 상자에 걸친 엔티티마다 playerTouch(아이템 줍기).
     */
    /**
     * LivingEntity.pushEntities(서버, ServerPlayer.doTick 의 aiStep): 플레이어 몸통에 걸친 밀 수 있는 엔티티·플레이어를 모아
     * maxEntityCramming 판정(1/4 확률 → cramming 6 피해) 뒤 후보마다 후보.push(player). 다른 플레이어 쪽 속도는 클라이언트 권위라 버린다.
     */
    private void pushEntities(Player p) {
        if (level == null) return;
        if (p.vitals().health() <= 0.0F) return;
        level.pushScratch.pushFor(level, p);
    }

    private void touchEntities(Player p) {
        if (level == null || level.entities().isEmpty()) return;
        if (p.vitals().health() <= 0.0F || p.gameMode() == GameMode.SPECTATOR) return;
        var box = p.boundingBox();
        var vehicle = p.vehicle();
        if (vehicle != null && !vehicle.isRemoved()) {   // 타고 있으면 탈것 상자까지 합쳐 옆으로만 넓힌다
            var v = vehicle.boundingBox();
            box = org.domi.furnace.server.entity.AABB.of(Math.min(box.minX(), v.minX()), Math.min(box.minY(), v.minY()), Math.min(box.minZ(), v.minZ()),
                    Math.max(box.maxX(), v.maxX()), Math.max(box.maxY(), v.maxY()), Math.max(box.maxZ(), v.maxZ())).inflate(1.0, 0.0, 1.0);
        } else {
            box = box.inflate(1.0, 0.5, 1.0);
        }
        // 경험치 구슬은 모아서 틱마다 하나만 골라 줍는다(플레이어 난수)
        java.util.List<org.domi.furnace.server.entity.Entity> orbs = null;
        for (var e : level.getEntities(null, box, null)) {
            if (e instanceof org.domi.furnace.server.entity.ExperienceOrb) {
                if (orbs == null) orbs = new java.util.ArrayList<>();
                orbs.add(e);
            } else if (!e.isRemoved()) {
                e.playerTouch(p);
            }
        }
        if (orbs != null) orbs.get(p.random().nextInt(orbs.size())).playerTouch(p);
    }

    /** 다른 region 의 청크로 들어간 엔티티를 그 주인에게 넘긴다(추적 상태는 그대로 — 그쪽에 없는 보는 사람은 grace 뒤 빠진다). */
    private void handOffEntities() {
        if (level == null || level.entities().isEmpty()) return;
        for (var e : level.entities().tickSnapshot()) {
            if (e.isPassenger()) {   // 승객은 뿌리 탈것을 따라간다. 뿌리가 이 region 에 없을 때만(드묾 — 태운 순간 못 데려왔다) 뿌리의 region 으로 보낸다
                if (e.rootVehicle().isRemoved() || ownsRider(e.rootVehicle()) || !level.entities().contains(e)) continue;
                ChunkPos to = handoffChunk(e);
                if (to == null || rz().ownerOf(to.x(), to.z()) == null) continue;
                RiderGroup g = takeRiders(e, true);
                world.runAtChunk(to, r -> r.adoptRiders(g));
                continue;
            }
            int cx = e.chunkX(), cz = e.chunkZ();
            Region owner = rz().ownerOf(cx, cz);
            if (owner == null) {   // 아무도 갖지 않은(로드되지 않은) 청크 — 저장해 내린다
                if (world.loadedChunk(cx, cz) == null && world.loadingChunk(Regionizer.chunkKey(cx, cz)) == null) level.evictToDisk(e);
                continue;
            }
            if (owner == this || rz().merging(this, owner)) continue;
            java.util.List<org.domi.furnace.server.entity.Entity> moving = new java.util.ArrayList<>();
            moving.add(e);
            if (e.isVehicle()) {
                java.util.List<org.domi.furnace.server.entity.Rider> riders = new java.util.ArrayList<>();
                e.collectIndirectPassengers(riders);
                for (var r : riders) if (r instanceof org.domi.furnace.server.entity.Entity pe && level.entities().contains(pe)) moving.add(pe);
            }
            for (var m : moving) level.entities().remove(m);
            world.runAtChunk(new ChunkPos(cx, cz), r -> { for (var m : moving) r.level().adoptEntity(m); });
        }
    }

    // ------------------------------------------------------------------ 청크 틱 대상(ServerChunkCache.tickChunks)

    private long[] tickingChunks = new long[64];

    /**
     * 청크 틱(스폰·무작위 틱) 대상 — 바닐라 ServerChunkCache.tickChunks(aqs.t): 이 region 이 가진 로드된 청크 중
     * isNaturalSpawningAllowed(엔티티 틱 단계 — naturalSpawningAllowed, 서버 시야 거리 안이라 시뮬레이션 거리와 무관)이고
     * anyPlayerCloseEnoughForSpawning(관전자가 아닌 플레이어가 자연 스폰 범위 8 청크 안이고 청크 가운데에서 128 블록 안)인 것.
     * 이 청크들은 inhabitedTime 이 늘고 스폰을 받는다. 무작위 틱은 그중 shouldTickBlocksAt(randomTicking — 시뮬레이션 거리 + 1)만.
     * 순서는 레벨이 섞는다. (예전에는 체비셰프 min(sim − 1, 8) 하나로 둘 다 정해 시뮬레이션 거리 8 이하에서 바닐라보다 좁았다.)
     */
    private int collectTickingChunks() { return collectTickingChunks(null); }

    /** zones: 플러그인 틱 구역(없으면 null) — 얼린 구역의 청크는 뺀다. */
    private int collectTickingChunks(TickZoneSet zones) {
        spawnChunkCount = 0;
        org.domi.furnace.server.block.BlockBehaviors.ofBlock(0);   // 무작위 틱 표를 섹션에 건다
        int n = 0;
        var near = players.isEmpty() ? null : spawnCenters();
        for (long key : players.isEmpty() ? new long[0] : spawnCandidates()) {
            int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
            if (!closeToSpawnCenter(cx, cz, near)) continue;
            ChunkColumn col = cachedChunk(cx, cz);
            if (col == null || !sectionInRange(cx, cz) || readyLevel(cx, cz) < 3) continue;   // 바닐라: 엔티티 틱 단계에 오른 청크만
            if (zones != null && zones.frozenAt(cx, cz)) continue;   // 얼린 틱 구역: /tick freeze 처럼 tickChunks 를 통째로 건너뛴다(inhabitedTime 도)
            col.inhabitedTime(col.inhabitedTime() + 1);   // LevelChunk.incrementInhabitedTime(1)
            if (n == tickingChunks.length) tickingChunks = java.util.Arrays.copyOf(tickingChunks, n * 2);
            tickingChunks[n++] = key;
        }
        // 바닐라: 천둥·스폰·inhabitedTime 은 anyPlayerCloseEnoughForSpawning 청크만
        spawnChunkCount = n;
        // 1.21.8 forEachBlockTickingChunk: 얼음·눈과 무작위 틱은 플레이어가 가깝지 않아도 블록 틱 범위(시뮬레이션 거리·강제 로드)의 청크 모두
        for (long key : present.snapshot()) {
            int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
            if (!randomTicking(key) || cachedChunk(cx, cz) == null || !sectionInRange(cx, cz) || readyLevel(cx, cz) < 2) continue;
            if (zones != null && zones.frozenAt(cx, cz)) continue;
            if (n == tickingChunks.length) tickingChunks = java.util.Arrays.copyOf(tickingChunks, n * 2);
            tickingChunks[n++] = key;
        }
        return n;
    }

    /**
     * ServerLevel.isNaturalSpawningAllowed(ChunkPos/BlockPos) = PersistentEntitySectionManager.canPositionTick: ChunkHolder 가 ENTITY_TICKING
     * (티켓 레벨 ≤ 31). 플레이어 시야 티켓(DistanceManager.PlayerTicketTracker, 레벨 aqk.b = 31)이 서버 시야 거리 안(체비셰프) 청크 전부에 붙어
     * 시뮬레이션 거리와 무관하다. 관전자는 spectatorsGenerateChunks 일 때만 티켓을 단다(skipPlayer). 강제 로드·포털·플러그인 티켓도 엔티티 틱이다.
     * 자기 틱 거리를 정한 플레이어의 티켓은 Paper 처럼 그 거리까지만 이 단계다.
     */
    boolean naturalSpawningAllowed(int cx, int cz) {
        var forced = world.forcedChunksOrNull();
        if (forced != null && forced.size() > 0 && forced.contains(cx, cz)) return true;
        if (world.entityTicketed(cx, cz) || world.pluginTicking(cx, cz)) return true;
        return playerSectionWithin(cx, cz, 0);
    }

    /**
     * ServerChunkCache.tickChunks 의 무작위 틱 조건 ServerLevel.shouldTickBlocksAt(long) = DistanceManager.inBlockTickingRange(TickingTracker 레벨 ≤ 32).
     * 블록 이벤트와 같은 판정({@link #inBlockTickingRange}). 키는 Regionizer.chunkKey.
     */
    boolean randomTicking(long key) {
        return blockInRange(Regionizer.chunkX(key), Regionizer.chunkZ(key), false);
    }

    // ------------------------------------------------------------------ 틱 범위 표(위 판정들과 같은 답, 틱 안에서만 쓴다)

    private final TickRangeGrid ranges = new TickRangeGrid();

    /**
     * 틱 범위 표를 지금 플레이어·거리·티켓에 맞춘다. 틱 머리와 틱의 단계(블록 이벤트·엔티티·블록 엔티티) 앞에서 부른다 — 한 단계 안에서는 범위가 그대로다
     * (바닐라도 티켓 레벨을 틱마다 한 번 runDistanceManagerUpdates 에서만 옮긴다).
     */
    void refreshTickRanges() {
        var forced = world.forcedChunksOrNull();
        ranges.begin(forced == null ? -1 : forced.version(), world.pluginTickingVersion());
        if (!players.isEmpty()) {
            boolean spectators = world.levelServices().gameRule("spectatorsGenerateChunks"), anyOwn = Player.anyOwnDistances();
            int view = Math.clamp(world.viewDistance(), 2, 32), sim = Math.min(Math.max(world.simulationDistance(), 2), 31);
            for (Player p : players.values()) {
                if (p.chunkUntracked() || !spectators && p.gameMode() == GameMode.SPECTATOR) continue;   // ticketPlayerWithin 과 같다
                int cx = (int) Math.floor(p.x()) >> 4, cz = (int) Math.floor(p.z()) >> 4;
                var own = anyOwn ? p.ownDistances() : null;
                if (own == null) ranges.player(cx, cz, view, Math.min(sim, view), sim + 1, Math.min(sim, view) + 1, view);
                else ranges.player(cx, cz, ownRange(p, own, OWN_SECTION, 0), ownRange(p, own, OWN_TICK_IN_VIEW, 0), ownRange(p, own, OWN_TICK, 1), ownRange(p, own, OWN_TICK_IN_VIEW, 1), world.ticketView(p));
            }
        }
        long tickets = world.blockTicketVersion();
        Object spawn = world.spawnTicketOrNull();
        boolean painted = ranges.end();
        if (painted) paintEpoch++;
        if (painted | loadedVersion != epochLoaded | tickets != epochTickets | spawn != epochSpawn) {
            rangeEpoch++;
            epochLoaded = loadedVersion;
            epochTickets = tickets;
            epochSpawn = spawn;
        }
    }

    /**
     * 틱 범위의 세대: 플레이어 청크·거리·티켓이나 올라온 청크(엔티티 포함)가 바뀔 때마다 는다. 같은 세대에서 {@link #blockTicking} 이 거짓이던 청크는
     * 계속 거짓이다(시간이 지나 끝나는 티켓은 참을 거짓으로만 바꾼다).
     */
    private long rangeEpoch, epochLoaded = -1, epochTickets = -1;
    /** 그중 플레이어 청크·거리(와 강제 로드·플러그인 티켓)가 바뀐 것만. */
    private long paintEpoch;
    private Object epochSpawn;

    long rangeEpoch() { return rangeEpoch; }

    /** 레벨 31 티켓(/forceload·플러그인 ticking)이 그 청크({@link TickRangeGrid#TICKET_HERE}) 또는 둘레 한 칸(TICKET_NEAR)에 있는가. */
    private boolean ticket31(int cx, int cz, int cell, int bits, int want) {
        var forced = world.forcedChunksOrNull();
        if ((forced == null || forced.size() == 0) && !world.anyPluginTicking()) return false;
        if ((bits & TickRangeGrid.TICKET_KNOWN) == 0) {
            bits = (ticking31Within(cx, cz, 0) ? TickRangeGrid.TICKET_HERE : 0) | (ticking31Within(cx, cz, 1) ? TickRangeGrid.TICKET_NEAR : 0);
            ranges.ticketBits(cell, bits);
        }
        return (bits & want) != 0;
    }

    /** {@link #naturalSpawningAllowed} 를 표로. */
    boolean sectionInRange(int cx, int cz) {
        if (!ranges.usable()) return naturalSpawningAllowed(cx, cz);
        int cell = ranges.cell(cx, cz), bits = ranges.bits(cell);
        return (bits & TickRangeGrid.SECTION) != 0 || ticket31(cx, cz, cell, bits, TickRangeGrid.TICKET_HERE) || world.entityTicketed(cx, cz);
    }

    /** {@link #entityTicking} 을 표로. */
    boolean entityInRange(long key) {
        if (!ranges.usable()) return entityTicking(key);
        int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key), cell = ranges.cell(cx, cz), bits = ranges.bits(cell);
        return (bits & TickRangeGrid.ENTITY) != 0 || ticket31(cx, cz, cell, bits, TickRangeGrid.TICKET_HERE) || world.entityTicketed(cx, cz);
    }

    /** {@link #inBlockTickingRange} 를 표로. */
    boolean blockInRange(int cx, int cz, boolean withChunkStatus) {
        if (!ranges.usable()) return inBlockTickingRange(cx, cz, withChunkStatus);
        int cell = ranges.cell(cx, cz), bits = ranges.bits(cell);
        return (bits & (withChunkStatus ? TickRangeGrid.BLOCK : TickRangeGrid.BLOCK_LEVEL)) != 0 || ticket31(cx, cz, cell, bits, TickRangeGrid.TICKET_NEAR) || world.blockTicketed(cx, cz);
    }

    /**
     * 티켓을 다는 플레이어(바닐라 DistanceManager.addPlayer — ChunkMap.skipPlayer 가 아닌: 관전자는 spectatorsGenerateChunks 일 때만) 중
     * 그 청크에서 체비셰프로 그 사람의 거리 안인 사람이 있는가. 시야 티켓·TickingTracker·스폰 수 세기가 모두 이 플레이어 집합을 쓴다.
     * range 는 자기 거리를 정하지 않은 플레이어(거의 모두)의 거리이고, 정한 플레이어만 kind·extra 로 따로 푼다({@link #ownRange}).
     */
    private boolean ticketPlayerWithin(int cx, int cz, int range, int kind, int extra) {
        if (players.isEmpty()) return false;
        return Player.anyOwnDistances() ? ticketPlayerWithinOwn(cx, cz, range, kind, extra) : ticketPlayerWithin(cx, cz, range);
    }

    /** 아무도 자기 거리를 정하지 않은 서버의 길. 매 틱 청크 수 × 플레이어 수만큼 돌아 플레이어별 값을 보는 것만으로도 10% 넘게 느려져 따로 둔다. */
    private boolean ticketPlayerWithin(int cx, int cz, int range) {
        boolean spectators = world.levelServices().gameRule("spectatorsGenerateChunks");
        for (Player p : players.values()) {
            if (p.chunkUntracked()) continue;   // 죽고 20틱 뒤 ChunkMap 에서 빠진 플레이어는 티켓을 달지 않는다(DistanceManager.removePlayer)
            if (!spectators && p.gameMode() == GameMode.SPECTATOR) continue;
            int pcx = (int) Math.floor(p.x()) >> 4, pcz = (int) Math.floor(p.z()) >> 4;
            if (Math.max(Math.abs(pcx - cx), Math.abs(pcz - cz)) <= range) return true;
        }
        return false;
    }

    private boolean ticketPlayerWithinOwn(int cx, int cz, int range, int kind, int extra) {
        boolean spectators = world.levelServices().gameRule("spectatorsGenerateChunks");
        for (Player p : players.values()) {
            if (p.chunkUntracked()) continue;
            if (!spectators && p.gameMode() == GameMode.SPECTATOR) continue;
            int pcx = (int) Math.floor(p.x()) >> 4, pcz = (int) Math.floor(p.z()) >> 4;
            var own = p.ownDistances();
            if (Math.max(Math.abs(pcx - cx), Math.abs(pcz - cz)) <= (own == null ? range : ownRange(p, own, kind, extra))) return true;
        }
        return false;
    }

    /** ownRange 의 kind: 불러오는 시야 / 섹션 단계(시야, 틱 거리를 정했으면 그것까지) / 틱 거리(시야로 자름) / 틱 거리. */
    private static final int OWN_VIEW = 0, OWN_SECTION = 1, OWN_TICK_IN_VIEW = 2, OWN_TICK = 3;

    /** 자기 거리를 정한 플레이어의 티켓 거리 + extra(Paper RegionizedPlayerChunkLoader: 틱 티켓은 틱 거리까지, FULL 은 불러오는 시야 + 2 까지). */
    private int ownRange(Player p, Player.OwnDistances own, int kind, int extra) {
        if (kind == OWN_VIEW) return world.ticketView(p) + extra;
        if (kind == OWN_SECTION) return (own.tick() < 0 ? world.ticketView(p) : Math.min(own.tick(), world.ticketView(p))) + extra;
        int tick = Math.min(own.tick() < 0 ? Math.max(world.simulationDistance(), 2) : own.tick(), 31);
        tick = Math.min(tick, own.load() >= 0 ? own.load() : world.viewDistance() + 1);   // Paper 1.21.1: 틱 거리는 불러오는 거리를 넘지 않는다
        return (kind == OWN_TICK ? tick : Math.min(tick, world.ticketView(p))) + extra;
    }

    /** 플레이어 시야 티켓이 그 청크에서 extra 고리 안까지 덮는가(플레이어마다 자기 불러오는 시야). */
    private boolean playerViewWithin(int cx, int cz, int extra) {
        return ticketPlayerWithin(cx, cz, Math.clamp(world.viewDistance(), 2, 32) + extra, OWN_VIEW, extra);
    }

    /** 플레이어 티켓이 그 청크(또는 둘레 extra 고리)를 엔티티 틱 단계로 올리는가 — 시야 안, 틱 거리를 정한 플레이어는 그 거리 안. */
    private boolean playerSectionWithin(int cx, int cz, int extra) {
        return ticketPlayerWithin(cx, cz, Math.clamp(world.viewDistance(), 2, 32) + extra, OWN_SECTION, extra);
    }

    /**
     * 그 청크의 엔티티가 tick 을 받는가 — 바닐라 DistanceManager.inEntityTickingRange: TickingTracker 레벨 ≤ 31. 플레이어 티켓 레벨이
     * max(0, 31 − sim)이라 체비셰프 ≤ min(sim, 31)(관전자는 spectatorsGenerateChunks 일 때만). 엔티티가 entityTickList 에 있으려면 섹션도
     * ENTITY_TICKING(시야 거리 안)이어야 해서 시야 거리로도 자른다. 강제 로드·포털·드래곤·플러그인 티켓은 그 범위. 예전엔 ≤ sim − 1 이었다(A10 검토 R2).
     * 사라짐 검사(checkDespawn)는 이 판정이 아니라 섹션 판정(naturalSpawningAllowed)을 따른다(ChunkLevel.tickEntities). 키는 (x << 32 | z).
     */
    boolean entityTicking(long key) {
        int cx = Regionizer.chunkX(key), cz = Regionizer.chunkZ(key);
        var forced = world.forcedChunksOrNull();
        if (forced != null && forced.size() > 0 && forced.contains(cx, cz)) return true;   // /forceload: 엔티티 틱 레벨 티켓
        if (world.entityTicketed(cx, cz) || world.pluginTicking(cx, cz)) return true;   // 포털·드래곤·플러그인 티켓
        int sim = Math.max(world.simulationDistance(), 2);
        return ticketPlayerWithin(cx, cz, Math.min(31 - Math.max(0, 31 - sim), Math.clamp(world.viewDistance(), 2, 32)), OWN_TICK_IN_VIEW, 0);
    }

    /** collectTickingChunks 가 모은 앞쪽 몇 칸이 자연 스폰 대상(플레이어 근처)인가. 뒤는 강제 로드 청크. */
    private int spawnChunkCount;

    /** 자연 스폰 상한 범위(바닐라 DistanceManager.naturalSpawnChunkCounter = FixedPlayerDistanceChunkTracker(8)): 체비셰프 8, 17×17. */
    static final int NATURAL_SPAWN_RANGE = 8;
    private long[] spawnCountKeys = new long[8], spawnCountCachedKeys = new long[0];
    private int spawnCountCached;

    /**
     * 자연 스폰 전역 상한의 청크 수(바닐라 DistanceManager.getNaturalSpawnChunkCount, A10-01): 이 region 플레이어 청크 둘레 체비셰프 8 칸의
     * 합집합 크기. 청크가 올라와 있는지·시뮬레이션 거리·128 블록 원과 무관하다(혼자면 늘 289 → 몬스터 상한 70). 관전자는
     * spectatorsGenerateChunks 가 켜져 있을 때만 센다(ChunkMap.skipPlayer). 플레이어 청크 집합이 그대로면 지난 값을 쓴다.
     * 바닐라는 차원 전체 합집합이다 — region 은 서로 떨어져 있어 각 region 합의 합과 같다(region 끼리 범위가 겹치는 짧은 때만 다르다).
     */
    int naturalSpawnChunkCount() {
        if (players.isEmpty()) return 0;
        boolean spectators = world.levelServices().gameRule("spectatorsGenerateChunks");
        if (spawnCountKeys.length < players.size()) spawnCountKeys = new long[players.size() * 2];
        long[] keys = spawnCountKeys;
        int k = 0;
        for (Player p : players.values()) {
            if (p.chunkUntracked()) continue;   // ticketPlayerWithin 과 같다
            if (!spectators && p.gameMode() == GameMode.SPECTATOR) continue;
            keys[k++] = Regionizer.chunkKey((int) Math.floor(p.x()) >> 4, (int) Math.floor(p.z()) >> 4);
        }
        if (k <= 1) return k == 0 ? 0 : (2 * NATURAL_SPAWN_RANGE + 1) * (2 * NATURAL_SPAWN_RANGE + 1);
        java.util.Arrays.sort(keys, 0, k);
        int d = 1;
        for (int i = 1; i < k; i++) if (keys[i] != keys[d - 1]) keys[d++] = keys[i];
        if (d == 1) return (2 * NATURAL_SPAWN_RANGE + 1) * (2 * NATURAL_SPAWN_RANGE + 1);
        if (java.util.Arrays.equals(keys, 0, d, spawnCountCachedKeys, 0, spawnCountCachedKeys.length)) return spawnCountCached;
        spawnCountCachedKeys = java.util.Arrays.copyOf(keys, d);
        int[] xs = new int[d], zs = new int[d];
        for (int i = 0; i < d; i++) {
            xs[i] = Regionizer.chunkX(keys[i]);
            zs[i] = Regionizer.chunkZ(keys[i]);
        }
        return spawnCountCached = unionOfSquares(xs, zs, d, NATURAL_SPAWN_RANGE);
    }

    /** 칸 (xs[i], zs[i]) 둘레 체비셰프 r 정사각형 n 개의 합집합 칸 수. 열(x)마다 겹치는 z 구간을 합친다. */
    static int unionOfSquares(int[] xs, int[] zs, int n, int r) {
        Integer[] byZ = new Integer[n];
        for (int i = 0; i < n; i++) byZ[i] = i;
        java.util.Arrays.sort(byZ, (a, b) -> Integer.compare(zs[a], zs[b]));
        int[] sx = java.util.Arrays.copyOf(xs, n);
        java.util.Arrays.sort(sx);
        int total = 0;
        int from = sx[0] - r, to = sx[0] + r;
        for (int j = 1; j <= n; j++) {
            if (j < n && sx[j] - r <= to + 1) {
                to = Math.max(to, sx[j] + r);
                continue;
            }
            for (int x = from; x <= to; x++) {   // 이 열을 덮는 정사각형들의 z 구간(z 순)을 합친다
                long runStart = Long.MIN_VALUE, runEnd = Long.MIN_VALUE;
                for (Integer i : byZ) {
                    if (Math.abs(xs[i] - x) > r) continue;
                    long s = (long) zs[i] - r, e = (long) zs[i] + r;
                    if (runStart == Long.MIN_VALUE || s > runEnd + 1) {
                        if (runStart != Long.MIN_VALUE) total += (int) (runEnd - runStart + 1);
                        runStart = s;
                        runEnd = e;
                    } else if (e > runEnd) {
                        runEnd = e;
                    }
                }
                if (runStart != Long.MIN_VALUE) total += (int) (runEnd - runStart + 1);
            }
            if (j < n) {
                from = sx[j] - r;
                to = sx[j] + r;
            }
        }
        return total;
    }

    /**
     * 그 청크가 블록 틱(예약 틱·유체 틱·블록 이벤트·블록 엔티티)을 받는가. 키는 (x << 32 | z). 바닐라 1.21.1:
     * 예약 틱은 ServerLevel.isPositionTickingWithEntitiesLoaded(엔티티 로드됨 && ServerChunkCache.isPositionTicking), 블록 이벤트·블록 엔티티는
     * shouldTickBlocksAt(TickingTracker 레벨 ≤ 32)과 LevelChunk.isTicking(청크 단계 BLOCK_TICKING 이상 && 엔티티 로드됨, 보더는 레벨이 본다).
     * <ul>
     * <li>플레이어: TickingTracker 표 레벨 max(0, 31 − 시뮬레이션 거리)에서 청크마다 +1 → 체비셰프 ≤ min(sim, 31) + 1. 청크 단계는 시야 거리(2~32)
     *     안 청크에 건 레벨 31 플레이어 티켓에서 +1 → 체비셰프 ≤ 시야 + 1. 두 조건 모두 가장 가까운 플레이어로 정해지므로 둘 중 작은 쪽.</li>
     * <li>/forceload·플러그인 ticking 티켓(레벨 31): 그 청크와 둘레 1칸.</li>
     * <li>포털·드래곤·순간 이동 뒤 티켓(레벨 33 − 거리): 거리 − 1 안({@link World#blockTicketed}).</li>
     * <li>관전자는 spectatorsGenerateChunks 가 꺼져 있으면 세지 않는다(ChunkMap.skipPlayer — 티켓을 걸지 않는다).</li>
     * </ul>
     * 엔티티 틱({@link #entityTicking})과는 범위가 다르다.
     */
    private boolean blockTicking(long key) {
        int cx = (int) (key >> 32), cz = (int) key;
        if (!blockInRange(cx, cz, true)) return false;
        ChunkColumn col = level != null ? level.chunkCached(cx, cz) : ownedChunk(cx, cz);
        return col != null && col.entitiesLoaded() && readyLevel(cx, cz) >= 2;
    }

    /**
     * 엔티티 섹션이 ENTITY_TICKING 인가(키 x << 32 | z): 티켓 레벨 ≤ 31({@link #naturalSpawningAllowed})이고 청크가 그 단계에 올랐다(둘레 2 청크가 FULL).
     * 엔티티 틱 목록(entityTickList)·사라짐 검사가 이것을 따른다.
     */
    private boolean entitySectionTicking(long key) {
        int cx = (int) (key >> 32), cz = (int) key;
        return sectionInRange(cx, cz) && readyLevel(cx, cz) >= 3;
    }

    /**
     * 그 청크가 BLOCK_TICKING 단계인가(키 x << 32 | z): 티켓 레벨 ≤ 32(시야 + 1, 시뮬레이션 거리와 무관)이고 둘레 1 청크가 FULL. 바닐라는 이 단계에
     * 오를 때 LevelChunk.postProcessGeneration 을 돌린다.
     */
    boolean postProcessing(long key) {
        int cx = (int) (key >> 32), cz = (int) key;
        return ticketChunkStatus(cx, cz) >= 2 && readyLevel(cx, cz) >= 2;
    }

    // ------------------------------------------------------------------ 청크 단계 오르기(바닐라 ChunkMap.prepareTickingChunk·prepareEntityTickingChunk)

    /**
     * 그 청크가 오를 수 있는 가장 높은 단계(티켓과 별개): 0 안 올라옴, 1 FULL(올라옴), 2 BLOCK_TICKING(둘레 1 청크가 모두 FULL), 3 ENTITY_TICKING(둘레 2 청크가 모두 FULL).
     * 바닐라는 티켓 레벨이 32·31 이어도 이웃이 다 FULL 이 되기 전엔 그 단계로 올리지 않는다(getChunkRangeFuture(holder, 1·2, FULL)) — 순간 이동 직후처럼
     * 이웃이 생성 중이면 예약 틱·블록 엔티티·무작위 틱·엔티티 틱이 미뤄진다. 그래서 틱 받는 청크는 늘 이웃 칸을 읽을 수 있다(안 올라온 이웃을 void_air 로 읽지 않는다).
     * 실제 단계 = min(티켓 단계, 이 값). 합치기 반경 덕에 올라온 이웃은 늘 같은 region 이다. 청크 집합이 그대로인 동안은 한 번 본 값을 기억한다({@link #readyMemo}).
     */
    int readyLevel(int cx, int cz) {
        long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
        if (loadedVersion != readyMemoVersion) {   // 이 region 의 청크가 오르내렸다 — 기억을 버린다
            readyMemo.clear();
            readyMemoVersion = loadedVersion;
        }
        int memo = readyMemo.get(key);
        if (memo >= 0) return memo;
        int r = computeReadyLevel(cx, cz);
        readyMemo.put(key, r);
        return r;
    }

    private int computeReadyLevel(int cx, int cz) {
        if (loadedForReady(cx, cz) == null) return 0;
        for (int ring = 1; ring <= 2; ring++) {
            for (int d = -ring; d <= ring; d++) {   // 체비셰프 거리가 정확히 ring 인 칸
                if (loadedForReady(cx + d, cz - ring) == null || loadedForReady(cx + d, cz + ring) == null) return ring;
                if (d != -ring && d != ring && (loadedForReady(cx - ring, cz + d) == null || loadedForReady(cx + ring, cz + d) == null)) return ring;
            }
        }
        return 3;
    }

    private ChunkColumn loadedForReady(int cx, int cz) { return level != null ? level.chunkCached(cx, cz) : ownedChunk(cx, cz); }

    /** {@link #readyLevel} 기억(청크 키 → 단계). 이 region 의 로드된 청크 집합이 바뀌면({@link #loadedVersion}) 버린다. 이 region 스레드에서만. */
    private final ReadyMemo readyMemo = new ReadyMemo();
    private long readyMemoVersion = -1;

    /**
     * 이 region 이 가진 로드된 청크 집합의 판: 올리고 내릴 때, 합치고 나눌 때 는다. 둘레 청크는 늘 같은 region 것이라 다른 region 의 청크는 답을 바꾸지 않는다
     * — 월드 하나로 세면 흩어진 region 이 수십 개일 때 남이 청크를 올릴 때마다 모두 다시 세게 된다. 이 region 스레드(또는 합치기·나누기 잠금 안)에서만.
     */
    private long loadedVersion;

    private void installed(int cx, int cz, ChunkColumn col) {
        world.putChunk(cx, cz, col);
        loadedVersion++;
    }

    private void uninstalled(int cx, int cz) {
        world.removeChunk(cx, cz);
        loadedVersion++;
    }

    /** 열린 주소 long → 단계(0..3) 표. 비우기는 세대 번호를 올리는 것으로(배열을 지우지 않는다). */
    static final class ReadyMemo {
        private long[] keys = new long[1024];
        private int[] stamps = new int[1024];
        private byte[] vals = new byte[1024];
        private int stamp = 1, size;

        void clear() {
            size = 0;
            if (++stamp == 0) {   // 한 바퀴 돌면 진짜로 지운다
                java.util.Arrays.fill(stamps, 0);
                stamp = 1;
            }
        }

        private static int mix(long k) { long h = k * 0x9E3779B97F4A7C15L; return (int) (h ^ h >>> 32); }

        int get(long key) {
            int m = keys.length - 1;
            for (int i = mix(key) & m; stamps[i] == stamp; i = i + 1 & m) if (keys[i] == key) return vals[i];
            return -1;
        }

        void put(long key, int v) {
            if (size * 2 >= keys.length) grow();
            int m = keys.length - 1, i = mix(key) & m;
            while (stamps[i] == stamp && keys[i] != key) i = i + 1 & m;
            if (stamps[i] != stamp) size++;
            keys[i] = key;
            stamps[i] = stamp;
            vals[i] = (byte) v;
        }

        private void grow() {
            long[] ok = keys;
            int[] os = stamps;
            byte[] ov = vals;
            int live = stamp;
            keys = new long[ok.length * 2];
            stamps = new int[ok.length * 2];
            vals = new byte[ok.length * 2];
            size = 0;
            for (int i = 0; i < ok.length; i++) if (os[i] == live) put(ok[i], ov[i]);
        }
    }

    /**
     * 바닐라 shouldTickBlocksAt(DistanceManager.inBlockTickingRange: TickingTracker 레벨 ≤ 32). 블록 이벤트가 이것만 본다. 키는 (x << 32 | z).
     */
    private boolean blockEventTicking(long key) { return blockInRange((int) (key >> 32), (int) key, false); }

    /**
     * TickingTracker 레벨 ≤ 32 인가. withChunkStatus 면 플레이어 쪽은 청크 단계(시야 + 1 까지 BLOCK_TICKING)도 본다 — 티켓 쪽은 두 추적기에
     * 같은 레벨로 들어가므로 따로 볼 것이 없다. 관전자는 spectatorsGenerateChunks 가 꺼져 있으면 티켓을 걸지 않는다(ChunkMap.skipPlayer).
     */
    boolean inBlockTickingRange(int cx, int cz, boolean withChunkStatus) {
        var forced = world.forcedChunksOrNull();
        boolean anyForced = forced != null && forced.size() > 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (anyForced && forced.contains(cx + dx, cz + dz) || world.pluginTicking(cx + dx, cz + dz)) return true;
            }
        }
        if (world.blockTicketed(cx, cz)) return true;
        int sim = Math.max(world.simulationDistance(), 2);
        int range = 32 - Math.max(0, 31 - sim);
        if (withChunkStatus) range = Math.min(range, Math.clamp(world.viewDistance(), 2, 32) + 1);
        return ticketPlayerWithin(cx, cz, range, withChunkStatus ? OWN_TICK_IN_VIEW : OWN_TICK, 1);
    }

    /**
     * /execute if loaded 의 바닐라 조건(amt): 청크가 FULL 이상이고 청크 단계가 ENTITY_TICKING(시야 티켓 — 시뮬레이션 거리와 무관)이며 엔티티가 불러와졌다(areEntitiesLoaded).
     * 이 region 이 가진 청크만 안다. 이 region 스레드에서만.
     */
    public boolean isEntityTickingLoaded(int cx, int cz) {
        world.assertOwns(this);
        ChunkColumn col = ownedChunk(cx, cz);
        return col != null && col.entitiesLoaded() && naturalSpawningAllowed(cx, cz) && readyLevel(cx, cz) >= 3;   // 바닐라 amt: getFullStatus() == ENTITY_TICKING(시야 거리)
    }

    /**
     * 바닐라 ChunkHolder 의 FullChunkStatus(LevelChunk.getFullStatus): 티켓 레벨(가운데 레벨 + 체비셰프 거리) ≤ 31 이면 ENTITY_TICKING(3), 32 BLOCK_TICKING(2),
     * 33 FULL(1), 그 밖 INACCESSIBLE(0). 티켓: 플레이어 시야(시야 안 모든 청크에 31), /forceload·플러그인 ticking(31), 플러그인 붙잡기(33),
     * 포털·드래곤·순간 이동(33 − 거리), 스폰 청크. Paper(Moonrise)는 플레이어 티켓을 시뮬레이션 거리로 걸어 값이 다르다 — Furnace 는 실제로 청크를 돌리는
     * 바닐라 값을 낸다(T-204 설계 4장). 이 region 스레드에서만.
     */
    public int fullChunkStatus(int cx, int cz) {
        world.assertOwns(this);
        return Math.min(ticketChunkStatus(cx, cz), readyLevel(cx, cz));   // 티켓이 허락해도 이웃이 다 올라와야 그 단계에 오른다
    }

    /** 티켓 레벨만 본 단계(이웃 준비는 안 본다): 3 ENTITY_TICKING, 2 BLOCK_TICKING, 1 FULL, 0 그 밖. */
    private int ticketChunkStatus(int cx, int cz) {
        if (naturalSpawningAllowed(cx, cz)) return 3;   // 레벨 ≤ 31: 강제·플러그인 ticking·포털 티켓 가운데, 시야 안 플레이어
        if (ticking31Within(cx, cz, 1) || world.blockTicketed(cx, cz) || playerSectionWithin(cx, cz, 1)) return 2;
        if (ticking31Within(cx, cz, 2) || world.pluginHeld(cx, cz) || world.timedTicketAlive(Regionizer.chunkKey(cx, cz))
                || world.spawnTicketWithin(cx, cz, 0) || playerViewWithin(cx, cz, 2)) return 1;
        return 0;
    }

    /**
     * 이 region 구역의 틱 받는 청크(Paper ChunkHolder#getTickingChunk != null = FullChunkStatus ≥ BLOCK_TICKING)의 {청크 수, 그 청크들의 블록 엔티티 수}.
     * 이 region 스레드에서만.
     */
    public int[] tickingChunkStats() {
        world.assertOwns(this);
        int chunks = 0, blockEntities = 0;
        int[] all = world.loadedChunkCoords();
        for (int i = 0; i < all.length; i += 2) {
            ChunkColumn col = ownedChunk(all[i], all[i + 1]);
            if (col == null || fullChunkStatus(all[i], all[i + 1]) < 2) continue;
            chunks++;
            blockEntities += col.blockEntities().size();
        }
        return new int[] {chunks, blockEntities};
    }

    /** 이 region 구역에 로드된 청크마다 {x, z, {@link #fullChunkStatus}} 를 이어 붙인 배열. 이 region 스레드에서만. */
    public int[] chunkStages() {
        world.assertOwns(this);
        int[] all = world.loadedChunkCoords();
        int[] out = new int[all.length / 2 * 3];
        int n = 0;
        for (int i = 0; i < all.length; i += 2) {
            if (ownedChunk(all[i], all[i + 1]) == null) continue;
            out[n++] = all[i];
            out[n++] = all[i + 1];
            out[n++] = fullChunkStatus(all[i], all[i + 1]);
        }
        return java.util.Arrays.copyOf(out, n);
    }

    /** 레벨 31 티켓(/forceload·플러그인 ticking)이 체비셰프 r 안에 있는가. */
    private boolean ticking31Within(int cx, int cz, int r) {
        var forced = world.forcedChunksOrNull();
        boolean anyForced = forced != null && forced.size() > 0;
        if (!anyForced && !world.anyPluginTicking()) return false;
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                if (anyForced && forced.contains(cx + dx, cz + dz) || world.pluginTicking(cx + dx, cz + dz)) return true;
            }
        }
        return false;
    }

    private long[] spawnCandidates = new long[0], spawnCandidatesOf;
    private long spawnCandidatesEpoch = -1;

    /** 플레이어 둘레 8 청크 안의 있는 청크(순서는 {@link ChunkKeySet#snapshot} 그대로) — 시야가 넓으면 있는 청크의 대부분은 여기 들지 않는다. */
    private long[] spawnCandidates() {
        long[] all = present.snapshot();
        if (!ranges.usable()) return all;
        if (all == spawnCandidatesOf && spawnCandidatesEpoch == paintEpoch) return spawnCandidates;
        long[] out = new long[all.length];
        int n = 0;
        for (long key : all) if ((ranges.bits(ranges.cell(Regionizer.chunkX(key), Regionizer.chunkZ(key))) & TickRangeGrid.SPAWN_NEAR) != 0) out[n++] = key;
        spawnCandidatesOf = all;
        spawnCandidatesEpoch = paintEpoch;
        return spawnCandidates = java.util.Arrays.copyOf(out, n);
    }

    /** 자연 스폰 범위의 가운데가 되는 플레이어들. 있는 청크마다 견주므로 틱에 한 번 모아 둔다. */
    private org.domi.furnace.server.entity.spawn.PlayersByX spawnCenters() {
        int[] index = new int[players.size()];
        double[] x = new double[index.length], z = new double[index.length];
        int n = 0;
        for (Player p : players.values()) {
            if (p.chunkUntracked() || p.gameMode() == GameMode.SPECTATOR) continue;   // anyPlayerCloseEnoughForSpawning 은 playerMap(추적 중인 플레이어)만 본다
            x[n] = p.x();
            z[n] = p.z();
            index[n] = n++;
        }
        return new org.domi.furnace.server.entity.spawn.PlayersByX(index, n, x, z);
    }

    /** 모아 둔 플레이어 하나가 체비셰프 {@link #NATURAL_SPAWN_RANGE} 청크 안이고 청크 중심에서 128 블록 안인가. */
    private static boolean closeToSpawnCenter(int cx, int cz, org.domi.furnace.server.entity.spawn.PlayersByX centers) {
        double mx = cx * 16 + 8, mz = cz * 16 + 8;
        for (int k = centers.from(mx, 128.0); centers.until(k, mx, 128.0); k++) {
            if (centers.within(k, mx, mz, 128.0) && Math.max(Math.abs(centers.chunkX(k) - cx), Math.abs(centers.chunkZ(k) - cz)) <= NATURAL_SPAWN_RANGE) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 블록 부수기(ServerPlayerGameMode)

    /** 플레이어가 살아 있는 엔티티를 때린다(Player.attack — PlayerMelee). */
    public void attack(Player p, org.domi.furnace.server.entity.LivingEntity target) {
        world.assertOwns(this);
        if (!players.containsKey(p.entityId()) || !target.isAlive()) return;
        if (!world.levelServices().gameEvents().prePlayerAttack(p, target, true)) return;   // Paper PrePlayerAttackEntityEvent
        meleeAttack(p, target);
    }

    /** 플레이어가 다른 플레이어를 때린다(pvp 는 피해 쪽 ServerPlayer.hurt 의 canHarmPlayer 가 본다). */
    public void attackPlayer(Player p, Player target) {
        world.assertOwns(this);
        if (target == p || !players.containsKey(p.entityId()) || !players.containsKey(target.entityId()) || !target.isAlive()) return;
        if (target.gameMode() == GameMode.SPECTATOR) return;
        if (!world.levelServices().gameEvents().prePlayerAttack(p, target, true)) return;   // Paper PrePlayerAttackEntityEvent
        meleeAttack(p, target);
    }

    /** 근접 공격 본체 + 무기 내구도(postHurtEnemy, 손 사본으로 깎고 연결 인벤토리에 반영). */
    private org.domi.furnace.server.entity.PlayerMelee.Result meleeAttack(Player p, org.domi.furnace.server.entity.Targetable target) {
        var r = org.domi.furnace.server.entity.PlayerMelee.attack(meleeWorld, p, target);
        if (r.weaponDamage() > 0) {
            var actor = breakerActor(p);
            ItemStack w = actor.itemInHand(org.domi.furnace.server.block.BlockActor.MAIN_HAND);
            org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(level(), actor, org.domi.furnace.server.block.BlockActor.MAIN_HAND, w, r.weaponDamage(), org.domi.furnace.api.event.entity.ItemDamageCause.ATTACK, target);
            writeBackHand(p, actor);
        }
        return r;
    }

    private final org.domi.furnace.server.entity.PlayerMelee.World meleeWorld = new org.domi.furnace.server.entity.PlayerMelee.World() {
        public org.domi.furnace.server.block.ChunkLevel level() { return Region.this.level(); }
        public Iterable<Player> players() { return java.util.List.copyOf(players.values()); }
    };

    /** 엔더 드래곤 파트를 때린다(Player.attack — PlayerMelee: 쿨다운·힘/나약함·마법 부여는 그대로, 치명타·내구도·통계는 LivingEntity 가 아니라 없다). */
    public void attackDragonPart(Player p, org.domi.furnace.server.entity.EnderDragonPart part) {
        world.assertOwns(this);
        if (!players.containsKey(p.entityId()) || p.gameMode() == GameMode.SPECTATOR) return;
        meleeAttack(p, part);
    }

    /**
     * 생물이 아닌 엔티티(보트·수레·액자·그림·수정 …)를 때린다(Player.attack — PlayerMelee). skipAttackInteraction 이면 그쪽이 처리하고,
     * 튕길 수 있는 투사체는 시선 방향으로 튕기고 끝난다. 그 밖에는 생물과 같은 쿨다운·힘/나약함·마법 부여·소리·밀치기를 탄다.
     */
    public void attackEntity(Player p, org.domi.furnace.server.entity.Entity target) {
        world.assertOwns(this);
        if (!players.containsKey(p.entityId()) || target.isRemoved()) return;
        boolean willAttack = target.isAttackable() && !target.skipAttackInteraction(p);
        if (!world.levelServices().gameEvents().prePlayerAttack(p, target, willAttack) || !willAttack) return;   // Paper PrePlayerAttackEntityEvent
        // Player.attack: redirectable_projectile 는 시선 방향으로 튕기고(AIM_DEFLECT, 주인은 플레이어) 피해·소모 없이 끝난다
        if (target instanceof org.domi.furnace.server.entity.Projectile fb && fb.isRedirectable()) {
            // Paper: 튕기기 전에 피해 이벤트(마법 부여 추가 피해 × 공격 세기, BASE 하나) — 취소면 아무 일 없이 끝난다
            if (org.domi.furnace.server.entity.PlayerMelee.deflectDamageCancelled(p, fb)) return;
        }
        if (target instanceof org.domi.furnace.server.entity.Projectile fb && fb.isRedirectable() && fb.deflectAim(p, p, true)) {
            // Paper Player.attack 은 공격 쿨다운을 초기화하지 않는다(휘두르기 패킷이 한다)
            level().playSound(null, p.x(), p.y(), p.z(), "entity.player.attack.nodamage", "players", 1.0F, 1.0F);
            return;
        }
        meleeAttack(p, new org.domi.furnace.server.entity.PlayerMelee.Raw(target));
    }

    /**
     * 플레이어 아이템 사용(use_item — 바닐라 handleUseItem): ack 를 걸고, 보낸 시선이 다르면 돌린 뒤 ServerPlayerGameMode.useItem.
     * 바뀐 손·갑옷 칸은 연결의 인벤토리로. 그 플레이어가 이 region 소속일 때만.
     */
    public void handleUseItem(Player p, int hand, int seq, float yRot, float xRot) {
        world.assertOwns(this);
        level().ackBlockChangesUpTo(p, seq);
        if (!players.containsKey(p.entityId())) return;
        var actor = breakerActor(p);
        if (actor.itemInHand(hand).isEmpty() || !org.domi.furnace.server.data.FeatureFlags.stackEnabled(actor.itemInHand(hand))) return;
        float y = wrapDegrees(yRot), x = wrapDegrees(xRot);
        if (x != p.pitch() || y != p.yaw()) {   // absRotateTo — 이벤트·먹기·방패보다 먼저
            p.applyRotation(y, Math.clamp(x, -90.0F, 90.0F), p.onGround());
            actor = breakerActor(p);
        }
        if (p.itemHold != null) return;   // 플러그인 동작으로 오래 쓰는 중: 사용 중 표시가 클라이언트에 닿기 전에 되풀이해 보낸 클릭
        if (p.followsBehaviorUse(hand, true)) {   // 플러그인 동작이 받아들인 클릭에 딸려 온 패킷
            org.domi.furnace.server.plugin.ClientResync.hand(p, hand);
            return;
        }
        if (!world.levelServices().gameEvents().playerInteract(p, hand, null, 0, 0, actor.itemInHand(hand))) {   // 플러그인 PlayerInteractEvent(허공 우클릭) 취소
            org.domi.furnace.server.plugin.ClientResync.hand(p, hand);   // 클라이언트 예측 되돌림
            return;
        }
        var itemHooks = org.domi.furnace.server.block.ItemBehaviorHooks.get();   // 플러그인 아이템 동작(Item.use 자리 — 먹기·활보다 먼저, 재사용 대기면 안 부름)
        if (itemHooks != null && p.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR && itemHooks.handles(actor.itemInHand(hand))
                && !actor.isOnCooldown(actor.itemInHand(hand))) {
            var r = itemHooks.use(level(), actor, hand, actor.itemInHand(hand), null);
            if (r != org.domi.furnace.server.block.InteractionResult.PASS) {
                p.behaviorUsed(hand, true);
                if (r.swingsFromServer()) p.swing(hand, true);
                writeBackHand(p, actor);
                return;
            }
        }
        if (p.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR && !actor.isOnCooldown(actor.itemInHand(hand))
                && org.domi.furnace.server.entity.Consuming.startsHere(actor.itemInHand(hand))
                && org.domi.furnace.server.entity.Consuming.tryStart(p, hand, actor.itemInHand(hand))) return;
        final ItemStack before = actor.itemInHand(hand);
        if (p.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR && !actor.isOnCooldown(actor.itemInHand(hand))
                && org.domi.furnace.server.entity.RangedWeapons.use(level(), actor, p, hand)) {   // 활·쇠뇌·낚싯대·삼지창
            writeBackHand(p, actor);
            sendInventoryAfterUse(p, hand, before, false);
            return;
        }
        var result = org.domi.furnace.server.block.ItemUse.useItem(level(), actor, hand);
        writeBackHand(p, actor);
        sendInventoryAfterUse(p, hand, before, result instanceof org.domi.furnace.server.block.InteractionResult.Success ok && ok.heldItemTransformedTo() != null);
        if (result.swingsFromServer()) p.swing(hand, true);   // handleUseItem: SwingSource.SERVER 면 본인 포함 animate
        if (actor.hasPendingOpenBook()) {   // 바닐라 openItemGui: 풀렸으면 containerMenu.broadcastChanges() → open_book
            try (var menuHeld = p.menuLock().hold()) { var m = p.containerMenu(); if (m != null) m.broadcastChanges(); }
        }
        actor.flushOpenBook();   // 쪽을 푼 서명된 책: 칸 갱신 뒤에 open_book
    }

    /**
     * ServerPlayerGameMode.useItem 의 끝: 손의 스택이 갈렸거나 개수·닳음이 바뀌었으면(쓰는 시간이 있는 아이템은 무엇이든 바뀌었으면) 계속 쓰는 중이
     * 아닐 때 인벤토리 전체를 보낸다(inventoryMenu.sendAllDataToRemote).
     */
    private void sendInventoryAfterUse(Player p, int hand, ItemStack before, boolean transformed) {
        if (p.usingHand >= 0 || p.inventoryMenu() == null) return;   // 창이 없는 시험용 플레이어
        ItemStack now = breakerActor(p).itemInHand(hand);
        if (!transformed && now.itemId() == before.itemId() && now.count() == before.count()
                && org.domi.furnace.server.item.ItemTools.damage(now) == org.domi.furnace.server.item.ItemTools.damage(before)
                && (org.domi.furnace.server.entity.MobItemUse.duration(now) <= 0 || now.equals(before))) return;
        try (var menuHeld = p.menuLock().hold()) { p.inventoryMenu().sendAllDataToRemote(); }
    }

    /**
     * 플러그인 아이템 동작의 엔티티 쓰기(Player.interactOn → Item.interactLivingEntity 자리). PASS 가 아니면 받아들인 것 — 엔티티 자신의 반응은 건너뛴다.
     * 소비했으면 entity_interact 게임 이벤트. 이 플레이어가 이 region 소속일 때만.
     */
    public org.domi.furnace.server.block.InteractionResult useItemOnEntity(Player p, int hand, org.domi.furnace.server.entity.Rider target) {
        final var pass = org.domi.furnace.server.block.InteractionResult.PASS;
        var hooks = org.domi.furnace.server.block.ItemBehaviorHooks.get();
        if (hooks == null) return pass;
        world.assertOwns(this);
        if (!players.containsKey(p.entityId()) || p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return pass;
        var actor = breakerActor(p);
        ItemStack held = actor.itemInHand(hand);
        if (held.isEmpty() || !hooks.handles(held)) return pass;
        var r = hooks.useOnEntity(level(), actor, hand, held, target);
        if (r == pass) return pass;
        p.behaviorUsed(hand, false);
        if (r.swingsFromServer()) p.swing(hand, true);
        writeBackHand(p, actor);
        if (r.consumesAction()) {
            level().gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_INTERACT, new org.domi.furnace.server.entity.Vec3(target.x(), target.y(), target.z()),
                    org.domi.furnace.server.world.gameevent.GameEventContext.of(p));
        }
        return r;
    }

    /** 솔 사용 틱(BrushItem.onUseTick): 계속 쓰면 true, 시선이 블록을 벗어났으면 false. 이 플레이어가 이 region 소속일 때만. */
    public boolean tickBrush(Player p) {
        world.assertOwns(this);
        if (!players.containsKey(p.entityId()) || p.usingHand < 0) return false;
        var actor = breakerActor(p);
        boolean keep = org.domi.furnace.server.entity.Brushing.onUseTick(level(), actor, p, p.usingHand, p.usingTicks);
        writeBackHand(p, actor);
        return keep;
    }

    /** 쇠뇌 사용 틱(CrossbowItem.onUseTick): 장전 소리와 장전. */
    public void tickCrossbow(Player p) {
        world.assertOwns(this);
        if (!players.containsKey(p.entityId()) || p.usingHand < 0) return;
        var actor = breakerActor(p);
        org.domi.furnace.server.entity.RangedWeapons.onUseTick(p, level(), actor, p.usingHand, actor.itemInHand(p.usingHand), p.usingTicks);
        writeBackHand(p, actor);
    }

    /** 사용 끝(player_action 5 — ServerPlayer.releaseUsingItem): 활·쇠뇌면 발사·장전, 아니면 그냥 멈춘다. */
    public void handleReleaseUsing(Player p) {
        world.assertOwns(this);
        if (p.usingHand >= 0 && players.containsKey(p.entityId())) {
            var using = breakerActor(p).itemInHand(p.usingHand);
            if (!using.isEmpty()) level().gameEvents().playerStopUsingItem(p, using,
                    (p.itemHold != null ? p.itemHold.duration() : org.domi.furnace.server.entity.MobItemUse.duration(using)) - p.usingTicks);   // Paper PlayerStopUsingItemEvent
            if (p.itemHold != null) {   // 플러그인 아이템 동작이 시작한 오래 쓰기
                p.itemHold.release(p, using);
                return;
            }
            var actor = breakerActor(p);
            if (org.domi.furnace.server.entity.RangedWeapons.usesRelease(actor.itemInHand(p.usingHand))) {
                org.domi.furnace.server.entity.RangedWeapons.release(level(), actor, p);
                writeBackHand(p, actor);
            }
        }
        if (p.usingHand >= 0) {
            var using = breakerActor(p).itemInHand(p.usingHand);
            if (org.domi.furnace.server.entity.Consuming.isSpyglass(using)) org.domi.furnace.server.entity.Consumables.finishUsing(p, using);   // SpyglassItem.releaseUsing: finishUsingItem 과 같다
        }
        org.domi.furnace.server.entity.Consuming.stop(p);
    }

    /**
     * Player.drop(stack, dropAround, includeThrower) + ServerPlayer.drop: 눈 높이 - 0.3 에서 줍기 지연 40 으로 던진다. dropAround 면 아무
     * 쪽으로(죽을 때), 아니면 보는 쪽으로 0.3 + 흔들림. 속도는 플레이어 난수(아이템 생성자는 레벨 난수 두 번을 먼저 쓴다).
     */
    public org.domi.furnace.server.entity.ItemEntity playerDrop(Player p, ItemStack stack, boolean dropAround, boolean includeThrower) {
        return playerDrop(p, stack, dropAround, includeThrower, true);
    }

    /**
     * callEvent 거짓이면 플러그인 PlayerDropItemEvent 를 부르지 않는다 — CraftBukkit 이 /give 의 가짜 아이템(줍는 연출)에 쓰는 drop(…, false)
     * (SPIGOT-2942). 아이템은 이미 인벤토리에 들어갔으므로 취소할 것이 없다.
     */
    public org.domi.furnace.server.entity.ItemEntity playerDrop(Player p, ItemStack stack, boolean dropAround, boolean includeThrower, boolean callEvent) {
        return playerDrop(p, stack, dropAround, includeThrower, callEvent, null);
    }

    /** beforeSpawn: 아이템 엔티티를 만든 직후(이벤트·월드 편입 전)에 플러그인이 손보는 자리(Paper drop 의 entityOperation). */
    public org.domi.furnace.server.entity.ItemEntity playerDrop(Player p, ItemStack stack, boolean dropAround, boolean includeThrower, boolean callEvent,
                                                                java.util.function.Consumer<org.domi.furnace.server.entity.ItemEntity> beforeSpawn) {
        world.assertOwns(this);
        if (stack.isEmpty()) return null;
        var events = callEvent ? world.levelServices().gameEvents() : null;
        // CraftBukkit 순서: 구독자가 있으면 던질 아이템 엔티티(와 속도)를 먼저 만들어 PlayerDropItemEvent 에 보이고, 취소하면 들어가지 않는다.
        // 구독자가 없으면 이전과 같이 난수·엔티티 번호를 쓰지 않는다.
        boolean early = beforeSpawn != null || events != null && events.wantsPlayerDrop();
        RegionLevel l = level();
        var ie = early ? throwItem(p, stack, dropAround, includeThrower, l) : null;
        if (beforeSpawn != null) beforeSpawn.accept(ie);
        if (events != null && !(early ? events.playerDrop(p, stack, ie) : events.playerDrop(p, stack))) {
            // 플러그인 PlayerDropItemEvent 취소(CraftBukkit): 든 칸으로 돌려놓고 — 안 되면 첫 빈 칸 — 클라이언트가 먼저 비운 칸·커서를 되돌려 보낸다
            stack = org.domi.furnace.server.plugin.ClientResync.returnToSlot(p, p.inventory().heldWindowSlot(), stack);
            if (!stack.isEmpty()) stack = p.inventory().add(stack, false, org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(stack), false);
            org.domi.furnace.server.plugin.ClientResync.inventory(p);
            if (stack.isEmpty()) return null;
            ie = null;   // 일부만 돌아가면 남은 만큼 아래에서 새로 던진다(이전 동작)
        }
        if (ie == null) {
            ie = throwItem(p, stack, dropAround, includeThrower, l);
            if (beforeSpawn != null) beforeSpawn.accept(ie);
        }
        l.addFreshEntity(ie);
        if (includeThrower) {   // ITEM_DROPPED · DROP 통계
            p.awardStat("minecraft:dropped:" + org.domi.furnace.server.item.ItemTools.itemName(stack), stack.count());
            p.awardStat("minecraft:drop", 1);
        }
        return ie;
    }

    /** Player.drop 가 던질 아이템 엔티티(눈 높이 - 0.3, 줍기 지연 40, 속도는 플레이어 난수)를 만든다 — 월드에는 아직 넣지 않는다. */
    private org.domi.furnace.server.entity.ItemEntity throwItem(Player p, ItemStack stack, boolean dropAround, boolean includeThrower, RegionLevel l) {
        double eye = p.eyeY() - 0.3F;
        var ie = new org.domi.furnace.server.entity.ItemEntity(l, l.nextEntityId(), p.x(), eye, p.z(), stack);
        ie.setPickUpDelay(40);
        if (includeThrower) ie.setThrower(p.uuid());
        var r = p.random();
        if (dropAround) {
            float f = r.nextFloat() * 0.5F;
            float g = r.nextFloat() * (float) (Math.PI * 2);
            ie.setDeltaMovement(-org.domi.furnace.server.block.Dir.sin(g) * f, 0.2F, org.domi.furnace.server.block.Dir.cos(g) * f);
        } else {
            float xr = p.pitch() * (float) (Math.PI / 180.0), yr = p.yaw() * (float) (Math.PI / 180.0);
            float g = org.domi.furnace.server.block.Dir.sin(xr), h = org.domi.furnace.server.block.Dir.cos(xr);
            float i = org.domi.furnace.server.block.Dir.sin(yr), j = org.domi.furnace.server.block.Dir.cos(yr);
            float k = r.nextFloat() * (float) (Math.PI * 2);
            float m = 0.02F * r.nextFloat();
            ie.setDeltaMovement((double) (-i * h * 0.3F) + Math.cos(k) * (double) m,
                    (double) (-g * 0.3F + 0.1F + (r.nextFloat() - r.nextFloat()) * 0.1F),
                    (double) (j * h * 0.3F) + Math.sin(k) * (double) m);
        }
        return ie;
    }

    /** 엔티티 이벤트(부서짐 47·48 등)를 그 플레이어 자신과 추적 중인 플레이어에게. */
    public void broadcastEntityEvent(Player p, byte event) {
        var pkt = new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), event);
        p.send(pkt);
        for (Player o : players.values()) if (o != p && o.tracked().containsKey(p.entityId())) o.send(pkt);
    }

    /** Mth.wrapDegrees(float). */
    private static float wrapDegrees(float v) {
        float f = v % 360.0F;
        if (f >= 180.0F) f -= 360.0F;
        if (f < -180.0F) f += 360.0F;
        return f;
    }

    /** 플레이어 블록 부수기 요청(player_action 0·1·2). 그 플레이어가 이 region 소속일 때만 — ack 는 부르는 쪽이. */
    public void handleBlockBreakAction(Player p, org.domi.furnace.server.block.Pos pos, int action, boolean mayInteract) {
        handleBlockBreakAction(p, pos, action, 1, mayInteract);
    }

    /** Paper PlayerArmSwingEvent: 취소되면 false(휘두르기를 보내지 않는다). */
    public boolean armSwing(Player p, int hand) {
        world.assertOwns(this);
        return world.levelServices().gameEvents().playerArmSwing(p, hand);
    }

    /**
     * 팔 휘두르기(swing 패킷)의 플러그인 LEFT_CLICK_AIR — Spigot handleAnimate 와 같이 눈에서 시선 방향 4.5칸(크리에이티브 5칸)에
     * 블록(OUTLINE, 유체 무시)도 집을 수 있는 엔티티도 없을 때만. 구독자가 없으면 시선 추적도 하지 않는다.
     * 가정: 왼손(hand 1) 휘두르기는 왼쪽 클릭이 아니므로 발화하지 않는다.
     */
    public void swingLeftClick(Player p, int hand) {
        world.assertOwns(this);
        if (hand != 0 || !players.containsKey(p.entityId())) return;
        var ev = world.levelServices().gameEvents();
        if (!ev.wantsInteract()) return;
        double ex = p.x(), ey = p.eyeY(), ez = p.z();
        double[] v = org.domi.furnace.server.block.Clip.viewVector(p.pitch(), p.yaw());
        double reach = Math.max(p.blockInteractionRange(), p.entityInteractionRange());   // Paper handleAnimate
        double tx = ex + v[0] * reach, ty = ey + v[1] * reach, tz = ez + v[2] * reach;
        if (!org.domi.furnace.server.block.Clip.clip(level(), ex, ey, ez, tx, ty, tz, org.domi.furnace.server.block.Clip.FluidMode.NONE).miss()) return;
        var sweep = new org.domi.furnace.server.entity.AABB(Math.min(ex, tx), Math.min(ey, ty), Math.min(ez, tz),
                Math.max(ex, tx), Math.max(ey, ty), Math.max(ez, tz)).inflate(1.0);
        for (var e : level().getEntities(null, sweep, e -> e.isPickable() && !e.isSpectator() && !e.isRemoved())) {
            if (rayHits(e.boundingBox(), ex, ey, ez, tx, ty, tz)) return;
        }
        for (Player o : players.values()) {
            if (o != p && !o.isSpectator() && !o.isDisconnected() && rayHits(o.boundingBox(), ex, ey, ez, tx, ty, tz)) return;
        }
        Player.InventoryHost inv = p.inventoryHost();
        ItemStack held = inv == null ? ItemStack.EMPTY : inv.slot(36 + inv.selected());
        ev.playerLeftClick(p, null, 0, -1, held);
    }

    private static boolean rayHits(org.domi.furnace.server.entity.AABB bb, double fx, double fy, double fz, double tx, double ty, double tz) {
        boolean inside = fx >= bb.minX() && fx <= bb.maxX() && fy >= bb.minY() && fy <= bb.maxY() && fz >= bb.minZ() && fz <= bb.maxZ();
        return inside || bb.clip(fx, fy, fz, tx, ty, tz) != null;
    }

    /** face: 누른 면(0 아래 … 5 동) — 플러그인 LEFT_CLICK_BLOCK 에 실린다. */
    public void handleBlockBreakAction(Player p, org.domi.furnace.server.block.Pos pos, int action, int face, boolean mayInteract) {
        world.assertOwns(this);
        if (!players.containsKey(p.entityId())) return;
        var actor = breakerActor(p);
        p.breaking().handleAction(level(), actor, breakHost(p, face, actor), pos, action, level().maxBuildHeight(), mayInteract);
        writeBackHand(p, actor);
    }

    /**
     * NMS {@code ServerPlayerGameMode#destroyBlock(pos)}(호환 계층 NMS shim 3번 묶음): 그 플레이어가 손으로 부순 것과 같은 길 — 블록 부수기 이벤트·드롭·
     * 도구 닳기·허기. 이 region 이 그 칸의 주인이어야 하고, 플레이어는 다른 region 에 있어도 된다(손은 인벤토리 비교 교체, 허기는 잠금, 도구 부서짐 알림은
     * 플레이어의 주인 스레드에서). 부쉈으면 true.
     */
    public boolean destroyBlockAsPlayer(Player p, org.domi.furnace.server.block.Pos pos) {
        world.assertOwns(this);
        var actor = breakerActor(p);
        boolean r = p.breaking().destroyBlock(level(), actor, breakHost(p, -1, actor), pos);
        writeBackHand(p, actor);
        return r;
    }

    /** BlockState.getDestroyProgress(player, level, pos)(Paper Block#getBreakSpeed): 부수기와 같은 행위자(손·머리 장비 사본, 눈 물속). */
    public float destroyProgress(Player p, org.domi.furnace.server.block.Pos pos) {
        world.assertOwns(this);
        int state = level().getBlockState(pos);
        return org.domi.furnace.server.block.BlockBehaviors.at(level(), pos, state).getDestroyProgress(state, breakerActor(p), level(), pos);
    }

    private void tickBreaking(Player p) {
        var holder = new org.domi.furnace.server.block.BreakerActor[1];
        p.breaking().tick(level(), () -> holder[0] = breakerActor(p), breakHost(p));
        if (holder[0] != null) writeBackHand(p, holder[0]);
    }

    /** 부수는 플레이어 행위자 — 손·머리 장비 사본(연결의 인벤토리에서), 눈이 물에 잠겼는지(지금 블록으로). */
    private org.domi.furnace.server.block.BreakerActor breakerActor(Player p) {
        Player.InventoryHost inv = p.inventoryHost();
        int held = inv == null ? 36 : 36 + inv.selected();
        ItemStack main = inv == null ? ItemStack.EMPTY : inv.slot(held), off = inv == null ? ItemStack.EMPTY : inv.slot(45),
                head = inv == null ? ItemStack.EMPTY : inv.slot(5);
        PlayerProbe probe = world.probe();
        boolean eyeInWater = false;
        if (probe != null && ownedChunk((int) Math.floor(p.x()) >> 4, (int) Math.floor(p.z()) >> 4) != null) {
            double eye = p.eyeY() - p.y();
            eyeInWater = probe.eyeInWater(blocks, p.x(), p.y(), p.z(), eye);
        }
        return new org.domi.furnace.server.block.BreakerActor(p, main, off, head, inv == null ? 0 : inv.permissionLevel(), eyeInWater, held) {
            @Override
            public void drop(ItemStack stack) { playerDrop(p, stack, false, false); }
            public void dropAround(ItemStack stack) { playerDrop(p, stack, true, false); }

            @Override
            protected void brokenEvent(int hand, ItemStack broken) {
                var pkt = new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) (47 + hand));
                if (ownsPlayer(p)) {
                    sendBroken(p, pkt);
                } else {   // 다른 region 의 칸을 부쉈다(NMS destroyBlock) — 추적자는 플레이어의 region 에 있다
                    p.runOnOwner(() -> {
                        var r = p.ownerRegion;
                        if (r != null) r.sendBroken(p, pkt);
                    });
                }
            }

            @Override
            public void swing(int hand) { p.swing(hand, true); }

            @Override
            public void usedEnderEye(org.domi.furnace.server.block.Pos structure) {
                // UsedEnderEyeTrigger.trigger: 플레이어와 구조물 칸의 수평 거리 제곱
                double dx = p.x() - structure.x(), dz = p.z() - structure.z();
                double distSqr = dx * dx + dz * dz;
                p.runOnOwner(() -> {
                    var adv = p.advancements();
                    if (adv != null) adv.trigger("minecraft:used_ender_eye", distSqr);
                });
            }
        }.withInventory(inv);
    }

    /**
     * 플러그인의 {@code ServerPlayerGameMode#useItemOn}: 그 플레이어가 그 블록을 우클릭한 것의 게임 모드 몫(PlayerInteractEvent → 블록·아이템 반응).
     * 패킷 처리 몫(거리·스폰 보호·팔 휘두르기·ack)은 하지 않는다. 창은 연결이 연다. 아이템 사용 통계·발전 과제 기준은 걸지 않는다.
     */
    public org.domi.furnace.server.block.InteractionResult useItemOnAsPlayer(Player p, int hand, org.domi.furnace.server.block.Hit hit) {
        world.assertOwns(this);
        Player.InventoryHost inv = p.inventoryHost();
        var base = breakerActor(p);
        ItemStack main = base.itemInHand(org.domi.furnace.server.block.BlockActor.MAIN_HAND), off = base.itemInHand(org.domi.furnace.server.block.BlockActor.OFF_HAND);
        ItemStack before = hand == 0 ? main : off;
        var pos = hit.pos();
        var events = world.levelServices().gameEvents();
        if (!events.playerInteract(p, hand, new int[]{pos.x(), pos.y(), pos.z()}, level().getBlockState(pos), hit.face(), before)) {
            org.domi.furnace.server.plugin.ClientResync.hands(p);
            org.domi.furnace.server.plugin.ClientResync.block(p, level(), pos);
            return org.domi.furnace.server.block.InteractionResult.SUCCESS;   // Paper: 둘 다 거절된 이벤트
        }
        var actor = new org.domi.furnace.server.block.BreakerActor(p, main, off, base.equipment(5), inv == null ? 0 : inv.permissionLevel(), false,
                base.heldWindowSlot()) {
            @Override
            public void drop(ItemStack stack) { playerDrop(p, stack, false, false); }

            @Override
            public void swing(int h) { p.swing(h, true); }

            @Override
            protected void brokenEvent(int h, ItemStack broken) { sendBroken(p, new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) (47 + h))); }

            private void menu(org.domi.furnace.api.menu.BlockMenu kind, org.domi.furnace.server.block.Pos at) {
                if (inv != null) inv.openBlockMenu(kind, at.x(), at.y(), at.z(), false, null, new java.util.concurrent.CompletableFuture<>());
            }

            @Override
            public void openContainer(org.domi.furnace.server.block.Pos at) { if (inv != null) inv.openContainerAt(at.x(), at.y(), at.z()); }

            @Override
            public void openCraftingTable(org.domi.furnace.server.block.Pos at) { menu(org.domi.furnace.api.menu.BlockMenu.CRAFTING_TABLE, at); }

            @Override
            public void openStonecutter(org.domi.furnace.server.block.Pos at) { menu(org.domi.furnace.api.menu.BlockMenu.STONECUTTER, at); }

            @Override
            public void openGrindstone(org.domi.furnace.server.block.Pos at) { menu(org.domi.furnace.api.menu.BlockMenu.GRINDSTONE, at); }

            @Override
            public void openAnvil(org.domi.furnace.server.block.Pos at) { menu(org.domi.furnace.api.menu.BlockMenu.ANVIL, at); }

            @Override
            public void openEnchanting(org.domi.furnace.server.block.Pos at, org.domi.furnace.api.text.Text title) {
                if (inv != null) inv.openBlockMenu(org.domi.furnace.api.menu.BlockMenu.ENCHANTING_TABLE, at.x(), at.y(), at.z(), false, title, new java.util.concurrent.CompletableFuture<>());
            }

            @Override
            public void openSmithing(org.domi.furnace.server.block.Pos at) { menu(org.domi.furnace.api.menu.BlockMenu.SMITHING_TABLE, at); }

            @Override
            public void openLoom(org.domi.furnace.server.block.Pos at) { menu(org.domi.furnace.api.menu.BlockMenu.LOOM, at); }

            @Override
            public void openCartography(org.domi.furnace.server.block.Pos at) { menu(org.domi.furnace.api.menu.BlockMenu.CARTOGRAPHY_TABLE, at); }

            @Override
            public boolean allowPlace(org.domi.furnace.server.block.Pos at, int state, org.domi.furnace.server.block.Pos against) {
                if (!events.wantsBlockPlace()) return true;
                boolean ok = events.blockPlace(p, at, state, level().getBlockState(at), against, before, hand == 0);
                if (!ok) org.domi.furnace.server.plugin.ClientResync.hands(p);
                return ok;
            }
        };
        actor.withInventory(inv);
        var result = org.domi.furnace.server.block.BlockPlacement.useItemOn(level(), actor, hand, hit);
        writeBackHand(p, actor);
        return result;
    }

    /** 도구 부서짐 엔티티 이벤트를 자신과 이 region 의 추적자에게. */
    private void sendBroken(Player p, org.domi.furnace.server.net.protocol.play.EntityEvent pkt) {
        p.send(pkt);
        for (Player o : players.values()) if (o != p && o.tracked().containsKey(p.entityId())) o.send(pkt);
    }

    private org.domi.furnace.server.block.BlockBreaking.Host breakHost(Player p) { return breakHost(p, -1, null); }

    private org.domi.furnace.server.block.BlockBreaking.Host breakHost(Player p, int face, org.domi.furnace.server.block.BreakerActor actor) {
        return new org.domi.furnace.server.block.BlockBreaking.Host() {
            public boolean allowStartDestroy(org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos) {
                var ev = world.levelServices().gameEvents();
                if (ev == org.domi.furnace.server.plugin.GameEvents.NONE) return true;
                ItemStack held = actor == null ? ItemStack.EMPTY : actor.itemInHand(org.domi.furnace.server.block.BlockActor.MAIN_HAND);
                return ev.playerLeftClick(p, new int[] {pos.x(), pos.y(), pos.z()}, level.getBlockState(pos), face, held);
            }

            public Boolean blockDamage(org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos, boolean instaBreak) {
                var ev = world.levelServices().gameEvents();
                if (!ev.wantsBlockDamage()) return instaBreak;
                ItemStack held = actor == null ? ItemStack.EMPTY : actor.itemInHand(org.domi.furnace.server.block.BlockActor.MAIN_HAND);
                return ev.blockDamage(p, level.dimension(), pos, face, held, instaBreak);
            }

            public void blockDamageAbort(org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos) {
                var ev = world.levelServices().gameEvents();
                ItemStack held = actor == null ? ItemStack.EMPTY : actor.itemInHand(org.domi.furnace.server.block.BlockActor.MAIN_HAND);
                ev.blockDamageAbort(p, level.dimension(), pos, held);
            }

            public void sendBlockUpdate(org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos) {
                org.domi.furnace.server.plugin.ClientResync.block(p, level, pos);
            }

            public void clientBreakSpeed(double factor) {
                p.clientBreakSpeed(factor);
            }

            public boolean allowBreak(org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos, int state) {
                Player.InventoryHost inv = p.inventoryHost();
                return inv == null || inv.allowBreak(pos.x(), pos.y(), pos.z(), state);
            }

            public boolean controlsBreak() {
                Player.InventoryHost inv = p.inventoryHost();
                return inv != null && inv.controlsBreak();
            }

            public org.domi.furnace.server.block.BlockBreaking.BreakDecision decideBreak(org.domi.furnace.server.block.BlockLevel level,
                    org.domi.furnace.server.block.Pos pos, int state, int exp) {
                Player.InventoryHost inv = p.inventoryHost();
                return inv == null ? new org.domi.furnace.server.block.BlockBreaking.BreakDecision(true, true, exp) : inv.breakDecision(pos.x(), pos.y(), pos.z(), state, exp);
            }

            public java.util.List<org.domi.furnace.server.entity.ItemEntity> dropItems(org.domi.furnace.server.block.BlockLevel level,
                    org.domi.furnace.server.block.Pos pos, int oldState, java.util.List<org.domi.furnace.server.entity.ItemEntity> items) {
                return world.levelServices().gameEvents().blockDropItem(p, level.dimension(), pos, oldState, items);
            }

            public boolean owns(org.domi.furnace.server.block.Pos pos) { return ownedChunk(pos.x() >> 4, pos.z() >> 4) != null; }
        };
    }

    /** 바뀐 손·갑옷 칸(도구 내구도·부서짐·양동이·장착)을 연결의 인벤토리에 반영한다. */
    private static void writeBackHand(Player p, org.domi.furnace.server.block.BreakerActor actor) {
        Player.InventoryHost inv = p.inventoryHost();
        if (inv == null) return;
        if (actor.handChanged(org.domi.furnace.server.block.BlockActor.MAIN_HAND)) {
            inv.replace(actor.heldWindowSlot(), actor.originalMainHand(), actor.itemInHand(org.domi.furnace.server.block.BlockActor.MAIN_HAND));
        }
        if (actor.handChanged(org.domi.furnace.server.block.BlockActor.OFF_HAND)) {
            inv.replace(45, actor.originalOffHand(), actor.itemInHand(org.domi.furnace.server.block.BlockActor.OFF_HAND));
        }
        for (int ws = 5; ws <= 8; ws++) {
            if (actor.armorChanged(ws)) inv.replace(ws, actor.originalArmor(ws), actor.equipment(ws));
        }
    }

    /**
     * 열린 창(없으면 인벤토리 창)의 틱 처리(ServerPlayer.tick): 창이 더는 유효하지 않으면(상자가 사라졌거나 멀어짐) 닫고,
     * AbstractContainerMenu.broadcastChanges 로 클라이언트가 아는 것과 다른 칸·커서만 보낸다(inventory_changed 는 슬롯 리스너가 건다).
     */
    private void broadcastInventory(Player p) {
        var menu = p.containerMenu();
        if (menu == null) return;
        var host = p.inventoryHost();
        if (menu != p.inventoryMenu() && host != null) {
            int[] bp = menu.containerBlockPos();
            if (bp != null) {
                // 블록에 매인 창의 유효성(블록 존재·거리·청크)은 그 블록의 region 스레드에서 — 그 region 의 큐에서 이미 대기 중인 클릭 뒤에 판정된다
                var m = menu;
                world.runAt(bp[0], bp[2], r -> host.validateBlockMenu(r, m));
            } else if (!host.menuStillValid(menu)) {
                host.closeContainer(menu, menu.invalidCloseReason());
            }
        }
        int every = world.game().i(org.domi.furnace.server.config.game.GameKeys.CONTAINER_UPDATE);
        if (every > 1 && (world.gameTime() + p.entityId()) % every != 0) return;
        try (var menuHeld = p.menuLock().hold()) {
            menu = p.containerMenu();
            menu.broadcastChanges();
        }
    }

    /** 지도가 읽는 지형: 이 region 이 가진 로드된 청크만(마지막 청크를 기억해 열 단위 연속 조회를 싸게). */
    final class MapTerrain implements org.domi.furnace.server.map.MapRenderer.Terrain {
        private int lastCx = Integer.MIN_VALUE, lastCz;
        private ChunkColumn last;

        private ChunkColumn chunk(int cx, int cz) {
            if (cx != lastCx || cz != lastCz || lastCx == Integer.MIN_VALUE) {
                last = ownedChunk(cx, cz);
                lastCx = cx;
                lastCz = cz;
            }
            return last;
        }

        @Override public boolean hasCeiling() { return world.dimensionType().hasCeiling(); }

        @Override public int minY() { return world.dimensionType().minY(); }

        @Override public boolean chunkAvailable(int cx, int cz) { return chunk(cx, cz) != null; }

        @Override public int surfaceHeight(int x, int z) {
            ChunkColumn c = chunk(x >> 4, z >> 4);
            return c == null ? world.dimensionType().minY() : c.surfaceBlockY(x & 15, z & 15) + 1;
        }

        @Override public int blockState(int x, int y, int z) {
            ChunkColumn c = chunk(x >> 4, z >> 4);
            return c == null || y < c.minY() || y > c.maxY() ? 0 : c.getBlock(x & 15, y, z & 15);
        }

        @Override public org.domi.furnace.server.map.MapData.Banner bannerAt(int x, int y, int z) {
            ChunkColumn c = chunk(x >> 4, z >> 4);
            if (c == null || y < c.minY() || y > c.maxY()) return null;
            return c.blockEntityAt(x, y, z) instanceof org.domi.furnace.server.block.entity.BannerBlockEntity be
                    ? new org.domi.furnace.server.map.MapData.Banner(x, y, z, be.baseColor(), be.customName) : null;
        }
    }

    /** 매 틱 생존 상태 — 주변 블록을 보고 공허·익사·허기·회복·사망 틱을 돌린다. */
    /** Entity.getBlockPosBelowThatAffectsMyMovement(getOnPos(0.500001F)) 의 블록이 #soul_speed_blocks 인가. */
    private boolean onSoulSpeedBlock(Player p) {
        PlayerProbe probe = world.probe();
        if (probe == null) return false;
        int[] o = probe.onPos(blocks, 0.500001F, p.x(), p.y(), p.z(), p.bbWidth(), p.onGround());
        int st = blocks.stateAt(o[0], o[1], o[2]);
        return st >= 0 && org.domi.furnace.server.block.B.isTag(st, "minecraft:soul_speed_blocks");
    }

    /**
     * Player.doWaterSplashEffect(관전자는 안 함) → Entity.doWaterSplashEffect: 첨벙 소리(본인 제외)와 splash 게임 이벤트.
     * 배를 타고 있으면 바닐라는 물에 닿지 않은 것으로 본다. firstTick 대신 물 상태를 한 번이라도 잰 뒤부터 본다(접속 직후 물속이면 첨벙 없음).
     */
    private void playerWaterSplash(Player p) {
        if (p.isSpectator() || p.vehicle() instanceof org.domi.furnace.server.entity.Boat) return;
        double[] m = p.knownMovement();
        float f = Math.min(1.0F, (float) Math.sqrt(m[0] * m[0] * 0.2F + m[1] * m[1] + m[2] * m[2] * 0.2F) * 0.2F);
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        level.playSound(new org.domi.furnace.server.block.PlayerActor(p), p.x(), p.y(), p.z(),
                f < 0.25F ? "minecraft:entity.player.splash" : "minecraft:entity.player.splash.high_speed", "players", f,
                1.0F + (r.nextFloat() - r.nextFloat()) * 0.4F);
        level.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SPLASH,
                new org.domi.furnace.server.entity.Vec3(p.x(), p.y(), p.z()), org.domi.furnace.server.world.gameevent.GameEventContext.of(p));
    }

    /**
     * 서버 travel 의 Entity.move 끝(그림자 자리): 걸음 거리·걸음/헤엄 소리·게임 이벤트(관전자는 noPhysics 라 없음)와
     * ServerPlayer.travel 의 checkMovementStatistics. 클라이언트 move 와 별개로 한 번 더 — 바닐라와 같다.
     */
    private void serverTravelEmission(Player p, org.domi.furnace.server.entity.PlayerMotion m, double sx, double sy, double sz) {
        double dx = sx - p.x(), dy = sy - p.y(), dz = sz - p.z();
        if (p.gameMode() != GameMode.SPECTATOR) p.movementEmission.onMove(level, p, sx, sy, sz, dx, dy, dz, m.serverOnGround(), p.wasTouchingWater, m.moveVelocity());
        PlayerProbe probe = world.probe();
        boolean eyeInWater = probe != null && probe.eyeInWater(blocks, sx, sy, sz, p.eyeY() - p.y());
        p.vitals().onServerTravel(dx, dy, dz, m.serverOnGround(), p.sprinting(), p.sneaking(), p.wasTouchingWater, eyeInWater, p.onClimbable ? "climbable" : null);
    }

    private void vitalsStep(Player p, PlayerVitals.Surroundings s, PlayerVitals.TickParts parts) {
        boolean removedBefore = p.vitals().removedAfterDeath();
        p.vitals().tick(s, parts);
        // LivingEntity.tickDeath: 죽고 20틱 뒤 remove(KILLED) → 차원 레벨 목록에서 빠진다(잠 비율·사라짐·스폰 판정에서 제외)
        if (!removedBefore && p.vitals().removedAfterDeath()) {
            p.dropPassengersOnRemoval();   // Entity.setRemoved: 위에 탄 것이 내린다
            world.playerRemovedFromLevel(p, true);
            if (level != null && p.chunkUntracked()) level.playerUntracked(p);
            p.worldKnown(null, world.levelServices().gameEvents());
        }
    }

    /** 바닐라 Player.tick 의 시간 통계(time_since_rest 는 깨어 있을 때만). */
    private void awardTimeStats(Player p) {
        if (p.stats() == null) return;
        p.awardStat("minecraft:play_time", 1);
        p.awardStat("minecraft:total_world_time", 1);
        if (!p.vitals().isDeadOrDying()) p.awardStat("minecraft:time_since_death", 1);
        if (p.sneaking()) p.awardStat("minecraft:sneak_time", 1);
        if (!p.isSleeping()) p.awardStat("minecraft:time_since_rest", 1);
    }

    /**
     * 플러그인이 접속한 플레이어의 틱 메서드를 직접 불렀을 때의 덤 틱(도미니코 12-23: Paper 처럼 한 번 더). 이 region 의 주인 스레드에서만 부른다.
     * method: {@code tick}(Paper {@code ServerPlayer#tick}), {@code baseTick}, {@code aiStep}, {@code doTick}(뒤의 둘을 부른 다음의 나머지).
     * 이동은 여기서 하지 않는다 — {@code aiStep} 의 travel 은 호환 계층이 객체 메서드로 부른다.
     */
    public void extraPlayerTick(Player p, String method) {
        var owned = p.currentLevel;
        if (players.get(p.entityId()) != p || owned == null) throw new IllegalStateException("the player is not in the world right now");
        switch (method) {
            case "tick" -> {
                p.vitals().tickTimers();
                p.wardenSpawnTracker().tick();
                tickCamera(p);
            }
            case "baseTick" -> {
                p.startExtraBaseTick();
                PlayerVitals.Surroundings s = surroundings(p);
                if (s.chunkLoaded()) org.domi.furnace.server.entity.PlayerFire.tick(p, owned);
                vitalsStep(p, s, PlayerVitals.TickParts.BASE);
            }
            case "aiStep" -> {
                p.tickSwing();
                vitalsStep(p, surroundings(p), PlayerVitals.TickParts.AI_STEP);
                org.domi.furnace.server.entity.PlayerShoulders.tick(p);
                org.domi.furnace.server.entity.ElytraFlight.tick(p, owned);
                if (owned == level) applyEffectsFromBlocks(p, false);
            }
            case "doTick" -> {
                org.domi.furnace.server.entity.PlayerSleeping.tick(p, owned);
                vitalsStep(p, surroundings(p), PlayerVitals.TickParts.FOOD);
                awardTimeStats(p);
                p.tickAttackStrength();
                p.tickCooldowns();
                if (world.probe() != null) org.domi.furnace.server.entity.PlayerPose.update(p, owned, world.probe(), blocks);
                p.tickBodyRotation(0.0, 0.0);
            }
            default -> throw new IllegalArgumentException("unknown tick method " + method);
        }
    }

    private PlayerVitals.Surroundings surroundings(Player p) {
        PlayerProbe probe = world.probe();
        PlayerVitals.Surroundings s;
        double x = p.x(), y = p.y(), z = p.z();
        if (probe == null || ownedChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4) == null) {
            s = PlayerVitals.Surroundings.NONE;
        } else {
            boolean sneaking = p.sneaking();
            double height = p.bbHeight();
            double eye = p.eyeY() - p.y();
            // Entity.isInWall: 관전자(noPhysics)는 아니다. getBlockStateOnLegacy: 받침 블록 방식의 0.2 아래 칸(tryAddFrost)
            boolean inWall = level != null && p.gameMode() != GameMode.SPECTATOR
                    && org.domi.furnace.server.entity.LivingEntity.isInWall(level, x, p.eyeY(), z, p.bbWidth());
            int legacy = probe.onPosLegacyState(blocks, x, y, z, p.bbWidth(), p.onGround());
            boolean groundNotAir = legacy >= 0 && !org.domi.furnace.server.block.B.isAir(legacy);
            s = new PlayerVitals.Surroundings(true, probe.inWater(blocks, x, y, z, p.bbWidth(), height),
                    probe.eyeInWater(blocks, x, y, z, eye), probe.eyeInBubbleColumn(blocks, x, y, z, eye),
                    probe.climbable(blocks, x, y, z), probe.stuckInBlock(blocks, x, y, z, p.bbWidth(), height), world.dimensionType().minY(),
                    inWall, p.inPowderSnowThisTick(), groundNotAir);
        }
        return s;
    }

    /** 플러그인이 만든 접속자의 틱: 객체의 tick()(docs/compat/plugin-made-player-tick-table-2026-12-23.md) 뒤에 서버가 가진 일(차원 이동·보임)만 한다. */
    private void tickDriven(org.domi.furnace.server.entity.DrivenPlayer p) {
        try {
            p.body().run();
        } catch (RuntimeException | LinkageError | AssertionError | StackOverflowError e) {   // 플러그인 코드 — region 틱은 계속
            if (p.firstBodyFailure()) LOG.warn(Lang.t("entity.driven-tick-failed", p.name()), e);
        }
        if (players.get(p.entityId()) != p) return;
        if (level != null && drivenInsidePortals(p)) { players.remove(p.entityId()); return; }
        if (level != null && handlePlayerPortal(p)) { players.remove(p.entityId()); return; }
        p.syncLivingFlags();
        p.syncEquipment();
        broadcastInventory(p);
    }

    private void tickVitals(Player p) {
        if (p.gameMode() == GameMode.SPECTATOR || p.vehicle() != null) p.clearOnGround();
        PlayerVitals.Surroundings s = surroundings(p);
        if (s.inWater() && !p.wasTouchingWater && p.waterStateKnown && s.chunkLoaded() && level != null) playerWaterSplash(p);
        p.waterStateKnown = s.chunkLoaded();
        p.wasTouchingWater = s.inWater();
        p.onClimbable = s.climbable() != null && !p.vitals().isFlying();   // Player.onClimbable: 나는 동안은 아니다
        if (level != null && s.chunkLoaded()) level.raids().tickOmens(p);   // 나쁜 징조·습격 징조(효과 틱 직전)
        if (s.chunkLoaded()) org.domi.furnace.server.entity.PlayerFire.tick(p, level);   // Entity.baseTick 의 불: 20틱마다 1 피해
        if (!p.vitals().removedAfterDeath()) org.domi.furnace.server.world.waypoint.WaypointReports.player(world.waypoints(), p);
        vitalsStep(p, s, PlayerVitals.TickParts.FULL);
        p.wardenSpawnTracker().tick();   // ServerPlayer.tick
        awardTimeStats(p);
        var adv = p.advancements();
        if (adv != null) {
            var v = p.vitals();
            var veh = p.vehicleEntity();
            adv.tickPlayer(new org.domi.furnace.server.advancement.PlayerAdvancements.TickState(new double[] {p.x(), p.y(), p.z()}, v.tickCount(),
                    v.hasEffect(org.domi.furnace.server.effect.MobEffect.LEVITATION), (float) v.fallDistance(), v.health() > 0.0F,
                    veh == null ? 0 : veh.isInLava() ? 1 : -1, v.currentImpulsePos(), v.currentImpulseCause()));
        }
    }

    /**
     * 바닐라 Entity.applyEffectsFromBlocks 의 플레이어 쪽: 발밑 블록의 stepOn → 이동 패킷들과 서버 travel 이 지나온 칸마다 한 번씩
     * entityInside 와 enter_block 트리거 → 모은 효과 적용 → 비에 불 끄기. 몸통은 서버 travel 이 끝난 그림자 자리의 것이다. 속도에 닿는 효과(끼임·거품·꿀)는
     * PlayerMotion 이 같은 길에서 이미 걸었다.
     *
     * @param portals 차원문 칸도 처리한다
     * @return 엔드 크레딧을 띄워 월드에서 빠졌으면 참(호출자가 목록에서 지운다)
     */
    private boolean applyEffectsFromBlocks(Player p, boolean portals) {
        p.resetInPowderSnowTick();
        // isAffectedByBlocks: 관전자(noPhysics)와 월드에서 빠진 플레이어는 받지 않는다
        if (p.gameMode() == GameMode.SPECTATOR || p.vitals().removedAfterDeath()) {
            p.passedBlocks.clear();
            return false;
        }
        var m = p.motion();
        boolean shadow = m.shadowMoved(), onGround = shadow ? m.serverOnGround() : p.onGround();
        double x = shadow ? m.shadowX() : p.x(), y = shadow ? m.shadowY() : p.y(), z = shadow ? m.shadowZ() : p.z();
        if (onGround) {
            var on = org.domi.furnace.server.entity.Entity.onPos(level, m.supportingBlockPos(), x, y, z, 0.2F);
            org.domi.furnace.server.entity.PlayerMovementEmission.stepOn(level, on, level.getBlockState(on), p, x, y, z);
        }
        var adv = p.advancements();
        boolean enterBlock = adv != null && adv.hasListeners("minecraft:enter_block"), heard = level.gameEvents().listensInsideBlock();
        double[] known = p.knownMovement();
        boolean[] credits = {false};
        boolean wasOnFire = p.isOnFire(), wasFreezing = p.vitals().ticksFrozen() > 0;
        int fireBefore = p.remainingFireTicks();
        var effects = new org.domi.furnace.server.entity.InsideBlockEffectApplier(
                (type, at) -> org.domi.furnace.server.entity.PlayerFire.apply(p, type, at, level.random()));
        effects.begin();
        p.passedBlocks.walk(level, p::boundingBoxAt, p.x(), p.y(), p.z(), x, y, z, (pos, s) -> {
            if (p.vitals().isDeadOrDying()) return false;
            var beh = org.domi.furnace.server.block.B.behavior(s);
            boolean portal = org.domi.furnace.server.block.InsideBlocks.isPortal(beh);
            if (portal && !portals || heard && org.domi.furnace.server.block.InsideBlocks.reacts(s)
                    && !level.gameEvents().entityInsideBlock(p, pos)) {   // Paper EntityInsideBlockEvent
                // 이 칸은 아무것도 하지 않는다(아래 enter_block 은 entityInside 밖이라 그대로)
            } else if (portal) {
                if (insidePortal(p, beh, pos)) {
                    credits[0] = true;
                    return false;
                }
            } else {
                insideBlock(p, beh, s, pos, onGround, y, known, effects);
            }
            if (enterBlock) adv.trigger("minecraft:enter_block", org.domi.furnace.server.loot.LootBlockState.of(world.blockRegistry(), s));
            return true;
        }, effects, (pos, f) -> {
            if (org.domi.furnace.server.block.Fluids.isWater(f)) {
                effects.apply(org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.EXTINGUISH, pos);
            } else {
                p.setLastLavaContactPos(pos);   // Paper
                effects.apply(org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.LAVA_IGNITE, pos);
                effects.runAfter(org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.LAVA_IGNITE,
                        () -> org.domi.furnace.server.entity.PlayerFire.lavaHurt(p, level));
            }
            return true;
        });
        effects.applyAndClear(() -> !p.vitals().isDeadOrDying());
        p.passedBlocks.clear();
        if (credits[0]) return true;
        org.domi.furnace.server.entity.PlayerFire.afterBlocks(p, level, wasOnFire, wasFreezing, fireBefore, x, y, z);
        return false;
    }

    /** 칸 하나의 entityInside 플레이어 쪽(차원문 빼고). */
    private void insideBlock(Player p, org.domi.furnace.server.block.BlockBehavior beh, int s, org.domi.furnace.server.block.Pos pos, boolean onGround, double y,
                             double[] known, org.domi.furnace.server.entity.InsideBlockEffectApplier effects) {
        if (beh instanceof org.domi.furnace.server.block.types.BasePressurePlateBlock plate) {
            plate.pressedBy(s, level, pos);
        } else if (beh instanceof org.domi.furnace.server.block.types.TripWireBlock wire) {
            wire.pressedBy(s, level, pos);
        } else if (beh instanceof org.domi.furnace.server.block.types.WitherRoseBlock) {
            if (level.difficulty() != 0) p.vitals().addEffect(new org.domi.furnace.server.effect.MobEffectInstance(org.domi.furnace.server.effect.MobEffect.WITHER, 40),
                    org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.WITHER_ROSE);
        } else if (beh instanceof org.domi.furnace.server.block.types.CampfireBlock cf) {
            cf.entityInsidePlayer(s, pos, p.vitals());
        } else if (beh instanceof org.domi.furnace.server.block.types.BaseFireBlock fb) {
            effects.apply(org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.FIRE_IGNITE, pos);
            effects.runAfter(org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.FIRE_IGNITE,
                    () -> p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.byKey("in_fire"), fb.fireDamage()));
        } else if (insideCauldronOrSnow(p, beh, s, pos, effects)) {
            // 용암·물·가루눈 가마솥, 가루눈
        } else if (beh instanceof org.domi.furnace.server.block.types.BigDripleafBlock bd) {
            bd.entityInsideAt(s, level, pos, onGround, y, p);
        } else if (beh instanceof org.domi.furnace.server.block.types.SweetBerryBushBlock) {
            // 클라이언트가 조종하므로 마지막으로 알려 온 움직임을 본다(getKnownMovement)
            if (org.domi.furnace.server.block.types.SweetBerryBushBlock.hurtsPlayer(s, known[0], known[2])) blockHurt(p, pos, "sweet_berry_bush");
        } else if (beh instanceof org.domi.furnace.server.block.types.CactusBlock) {
            blockHurt(p, pos, "cactus");
        } else if (pos.equals(p.motion().honeySlidePos())) {
            // HoneyBlock.entityInside: 미끄러진 칸이면 maybeDoSlideAchievement(20틱마다 slide_down_block) → maybeDoSlideEffects
            var adv = p.advancements();
            if (adv != null && level.gameTime() % 20L == 0L && adv.hasListeners("minecraft:slide_down_block")) {
                adv.trigger("minecraft:slide_down_block", org.domi.furnace.server.loot.LootBlockState.of(world.blockRegistry(), s));
            }
            org.domi.furnace.server.block.types.HoneyBlock.playerSlideEffects(level,
                    () -> org.domi.furnace.server.entity.Shields.playSoundExceptSelf(p, level, "minecraft:block.honey_block.slide", 1.0F, 1.0F),
                    () -> {
                        var ev = new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) 53);
                        p.send(ev);
                        p.vitals().broadcastToTrackers(ev);
                    });
        }
    }

    /** 블록이 주는 피해 1(Paper directBlock). */
    private static void blockHurt(Player p, org.domi.furnace.server.block.Pos pos, String type) {
        org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.block(pos),
                () -> p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.byKey(type), 1.0F));
    }

    /**
     * 용암 가마솥(LAVA_IGNITE 뒤 lavaHurt)·층 가마솥(불 끄기·한 단계 줄임)·가루눈(얼기·불 끄기, 불붙은 플레이어가 녹임)의 entityInside 플레이어 쪽.
     * 해당 블록이면 참. mayInteract 는 스폰 보호 밖 + 월드 보더 안(Level.mayInteract).
     */
    private boolean insideCauldronOrSnow(Player p, org.domi.furnace.server.block.BlockBehavior beh, int s, org.domi.furnace.server.block.Pos pos,
                                         org.domi.furnace.server.entity.InsideBlockEffectApplier effects) {
        var extinguish = org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.EXTINGUISH;
        if (beh instanceof org.domi.furnace.server.block.types.LavaCauldronBlock) {
            var lava = org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.LAVA_IGNITE;
            effects.apply(lava, pos);
            effects.runAfter(lava, () -> org.domi.furnace.server.entity.PlayerFire.lavaHurt(p, level));
            return true;
        }
        if (beh instanceof org.domi.furnace.server.block.types.LayeredCauldronBlock lay) {
            effects.runBefore(extinguish, () -> {
                if (p.isOnFire()) lay.entityInsidePlayer(s, level, pos, p, playerMayInteract(p, pos.x(), pos.z()));
            });
            effects.apply(extinguish, pos);
            return true;
        }
        if (beh instanceof org.domi.furnace.server.block.types.PowderSnowBlock ps) {
            effects.runBefore(extinguish, () -> ps.entityInsidePlayer(level, pos, p, playerMayInteract(p, pos.x(), pos.z())));
            effects.apply(org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.FREEZE, pos);
            effects.apply(extinguish, pos);
            return true;
        }
        return false;
    }

    private static boolean playerMayInteract(Player p, int x, int z) {
        var host = p.inventoryHost();
        return host == null || host.mayInteract(x, z);
    }

    // ------------------------------------------------------------------ 포털·차원 이동(플레이어)

    /** canUsePortal(false) + 관전자 제외: 관전자는 noPhysics 라 Entity.move 가 checkInsideBlocks 를 건너뛰어 포털 칸에 들 수 없다. */
    public static boolean canTriggerPortals(Player p) {
        return p.vehicle() == null && !p.vitals().isDeadOrDying() && p.gameMode() != GameMode.SPECTATOR;
    }

    /**
     * 차원문 칸 하나의 entityInside: 지옥문·엔드 차원문·관문. 엔드에서 크레딧을 본 적 없이 엔드 차원문에 들면 크레딧을 띄우고 참을 돌려준다
     * (호출자가 목록에서 지운다).
     */
    private boolean insidePortal(Player p, org.domi.furnace.server.block.BlockBehavior b, org.domi.furnace.server.block.Pos pos) {
        if (!canTriggerPortals(p)) return false;
        if (b instanceof org.domi.furnace.server.block.types.NetherPortalBlock np) {
            if (level.gameEvents().entityPortalEnter(p, pos, org.domi.furnace.server.plugin.GameEvents.PORTAL_NETHER)) p.setAsInsidePortal(np, pos);
        } else if (b instanceof org.domi.furnace.server.block.types.EndPortalBlock ep) {
            if (!level.gameEvents().entityPortalEnter(p, pos, org.domi.furnace.server.plugin.GameEvents.PORTAL_END)) return false;
            if (world.dimensionType().sameLevel(DimensionType.END) && world.game().bool(org.domi.furnace.server.config.game.GameKeys.DISABLE_END_CREDITS)) p.seenCredits = true;   // Paper misc.disable-end-credits
            if (world.dimensionType().sameLevel(DimensionType.END) && !p.seenCredits) {
                showEndCredits(p);
                return true;
            }
            p.setAsInsidePortal(ep, pos);
        } else if (b instanceof org.domi.furnace.server.block.types.EndGatewayBlock gw) {
            gw.entityInsidePlayer(level, pos, p);
        }
        return false;
    }

    /** 플러그인이 만든 접속자: 차원문 칸만 서버가 본다(나머지 칸은 객체의 aiStep 이 한다). */
    private boolean drivenInsidePortals(Player p) {
        if (!canTriggerPortals(p)) return false;
        boolean[] credits = {false};
        boolean heard = level.gameEvents().listensInsideBlock();
        p.passedBlocks.walk(level, p::boundingBoxAt, p.x(), p.y(), p.z(), p.x(), p.y(), p.z(), (pos, s) -> {
            var b = org.domi.furnace.server.block.B.behavior(s);
            if (!org.domi.furnace.server.block.InsideBlocks.isPortal(b) || heard && !level.gameEvents().entityInsideBlock(p, pos)) return true;
            credits[0] = insidePortal(p, b, pos);
            return !credits[0];
        }, null, null);
        p.passedBlocks.clear();
        return credits[0];
    }

    /**
     * ServerPlayer.showEndCredits: 레벨에서 빼고(CHANGED_DIMENSION) 크레딧(win_game)을 띄운다. 클라이언트가 client_command 0 을
     * 보내면 연결이 오버월드로 리스폰시킨다(PlayerList.respawn(keepAll = true)).
     */
    private void showEndCredits(Player p) {
        detachForDimensionChange(p);
        p.takeLeftBehind().forEach(p::send);
        p.worldKnown(null, world.levelServices().gameEvents());
        world.playerRemovedFromLevel(p, false);   // removePlayerImmediately: 차원 레벨 목록에서 즉시(20틱 기다리지 않는다)
        if (!p.wonGame) {
            p.wonGame = true;
            p.send(new org.domi.furnace.server.net.protocol.play.GameEvent(org.domi.furnace.server.net.protocol.play.GameEvent.WIN_GAME, 0.0F));
            p.seenCredits = true;
        }
    }

    /** Entity.handlePortal(플레이어): 시간이 차면 원천 쪽 계획을 만들어 목적 차원으로 보낸다. 보냈으면 참(이 region 에서 빠졌다). */
    private boolean handlePlayerPortal(Player p) {
        if (p.portalCooldown > 0 && !p.changingDimension) p.portalCooldown--;   // ServerPlayer.processPortalCooldown
        var pp = p.portalProcess();
        if (pp == null) return false;
        boolean canUse = p.vehicle() == null && !p.vitals().isDeadOrDying();
        int timeBefore = pp.getPortalTime();
        if (pp.processPlayerPortalTeleportation(level, p.vitals().invulnerableAbility(), canUse)) {
            p.portalCooldown = Player.DIMENSION_CHANGING_DELAY;
            var events = world.levelServices().gameEvents();
            int cause = pp.portal() instanceof org.domi.furnace.server.block.types.EndPortalBlock ? org.domi.furnace.server.plugin.GameEvents.PORTAL_END
                    : pp.portal().withinLevel() ? org.domi.furnace.server.plugin.GameEvents.PORTAL_GATEWAY : org.domi.furnace.server.plugin.GameEvents.PORTAL_NETHER;
            if (pp.portal().withinLevel()) {
                if (!events.playerPortal(p, world.dimension(), cause)) return false;   // 플러그인 PlayerPortalEvent 취소
                sendWithinLevel(p, pp);
                return true;
            }
            var travel = world.travelService();
            boolean[] cancelled = {false};
            var plan = pp.prepareTravel(level, org.domi.furnace.server.entity.Traveler.of(p), p, cancelled);
            if (cancelled[0]) p.portalProcess(null);
            if (plan == null || plan.targetDimension().equals(world.dimension()) || !travel.isLevelEnabled(plan.targetDimension())) return false;
            if (plan.exit() == null) {   // 엔드에서 나가는 문: 리스폰 자리로(Paper 도 도착 자리를 묻는 PlayerPortalEvent 없이 PlayerRespawnEvent)
                if (!events.playerPortal(p, plan.targetDimension(), cause)) return false;
                sendAcrossToRespawn(p);   // findRespawnPositionAndUseSpawnBlock(false, DO_NOTHING)
                return true;
            }
            var to = events.playerPortal(p, plan.exit(), cause);
            // Paper 는 엔드로 가는 문의 단상을 이벤트 앞에서 만든다 — 취소하거나 다른 곳으로 돌려도 단상은 새로 깔린다
            if (cause == org.domi.furnace.server.plugin.GameEvents.PORTAL_END && !plan.exit().equals(to)) travel.travel(plan, (target, t) -> { });
            if (to == null || !travel.isLevelEnabled(to.dimension())) return false;
            sendAcross(p, to.equals(plan.exit()) ? plan : plan.redirect().apply(to), cause == org.domi.furnace.server.plugin.GameEvents.PORTAL_END ? "END_PORTAL" : "NETHER_PORTAL");
            return true;
        } else if (pp.getPortalTime() == timeBefore + 1 && timeBefore % PREWARM_INTERVAL_TICKS == 0) {
            prewarmPortal(p, pp);   // 기다림이 막 시작됐다(그 뒤로는 유예가 지나기 전마다) — 목적 청크를 미리 올린다
        } else if (pp.hasExpired()) {
            p.portalProcess(null);
        }
        return false;
    }

    /** 지옥문 대기 중 목적 청크 미리 올리기 간격(청크 퇴출 유예 100틱보다 짧게 — 오래 기다려도 내려가지 않게). */
    private static final int PREWARM_INTERVAL_TICKS = 60;

    /**
     * 플레이어가 차원을 옮기는 포털에서 기다리는 동안(바닐라 playersNetherPortalDefaultDelay 기본 80틱) 지금 자리로 만든 계획의 목적 청크를 올려
     * 둔다 — 넘어갈 때 목적 청크가 이미 있어 바로 도착한다(바닐라는 넘어가는 틱에 서버를 멈추고 청크를 만든다). 같은 레벨 포털·엔드 출구는 하지 않는다.
     */
    private void prewarmPortal(Player p, org.domi.furnace.server.entity.PortalProcessor pp) {
        if (pp.portal().withinLevel() || pp.portal() instanceof org.domi.furnace.server.block.types.EndPortalBlock) return;
        if (pp.getPortalTime() > pp.portal().getPlayerTransitionTime(level, p.vitals().invulnerableAbility())) return;   // 바로 넘어간다
        var travel = world.travelService();
        try {
            var plan = pp.prepareTravel(level, org.domi.furnace.server.entity.Traveler.of(p));
            if (plan != null && !plan.targetDimension().equals(world.dimension()) && travel.isLevelEnabled(plan.targetDimension())) travel.prewarm(plan);
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(Region.class).debug("[PORTAL] 미리 올리기 계획 실패", e);
        }
    }

    /**
     * 같은 레벨 안으로 보내는 포털(엔드 관문): 바닐라 ServerPlayer.changeDimension 의 같은 차원 쪽(connection.teleport(위치, 목적 회전)
     * → resetPosition → 도착 칸 포털 티켓). 출구 청크를 비동기로 올리는 동안은 이 region 에서 떼어 두고(다시 들어가지 못하게),
     * 정해지면 떠난 자리 region 에 되돌린 뒤 보정 텔레포트한다. 목적지가 없으면 제자리로만 되돌린다.
     */
    void sendWithinLevel(Player p, org.domi.furnace.server.entity.PortalProcessor pp) {
        var entry = pp.getEntryPosition();
        var traveler = org.domi.furnace.server.entity.Traveler.of(p);
        var src = level;
        stowRiders(p);   // 같은 레벨 이동은 connection.teleport 라 승객을 태운 채다
        detachForDimensionChange(p);
        World w = world;
        pp.portal().travelWithinLevel(src, entry, traveler, (target, t) -> w.runAt(p.x(), p.z(), r -> {
            r.adopt(p);
            if (t != null) {
                // Paper ServerPlayer.changeDimension: PlayerTeleportEndGatewayEvent — 취소하거나 도착 위치를 비우면 옮기지 않는다(정해진 목적지를 바꿀 수도 있다)
                var dest = w.levelServices().gameEvents().playerTeleportEndGateway(p,
                        new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(w.dimension(), t.x(), t.y(), t.z(), t.yRot(), t.xRot()), entry);
                if (dest == null) return;
                p.correctTo(dest.x(), dest.y(), dest.z(), dest.yaw(), dest.pitch());   // Paper connection.teleport(Location) = internalTeleport — PlayerTeleportEvent 를 또 부르지 않는다
                if (t.ticketPos() != null) w.placePortalTicket(t.ticketPos().x(), t.ticketPos().z());
            }
        }));
    }

    /**
     * 엔드 귀환 포털: 리스폰 위치(ServerPlayer.findRespawnPositionAndUseSpawnBlock(false) — 침대·정박기(충전은 그대로)·강제 지점, 없으면
     * 오버월드 월드 스폰)로 보낸다. 목적지를 못 정하면 이 월드로 되돌린다. 목적지가 이 차원이면 떠난 자리로 되돌려 텔레포트.
     */
    void sendAcrossToRespawn(Player p) {
        final int cooldown = p.portalCooldown;
        detachForDimensionChange(p);
        World src = world;
        RespawnFinder.travel(src, p, (target, t, worldSpawn, kind) -> {
            var events = src.levelServices().gameEvents();
            if (!(target instanceof RegionLevel rl) || t == null || !events.listensPlayerRespawn()) {
                arriveAtRespawn(src, p, target, t, cooldown);
                return;
            }
            src.runAt(p.x(), p.z(), r -> {   // Paper findRespawnPositionAndUseSpawnBlock: 자리를 정한 뒤 아직 떠나는 월드에서 PlayerRespawnEvent
                var first = new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(rl.world().dimension(), t.x(), t.y(), t.z(), t.yRot(), t.xRot());
                var to = events.playerRespawn(p, first, worldSpawn, kind, org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason.END_PORTAL, t.missingRespawnBlock());
                if (p.isDisconnected() || !src.travelService().isLevelEnabled(to.dimension())) {
                    r.adopt(p);
                    return;
                }
                if (to.equals(first)) {
                    arriveAtRespawn(src, p, target, t, cooldown);
                    return;
                }
                src.travelService().travel(new org.domi.furnace.server.entity.PortalTravel(to.dimension(), org.domi.furnace.server.entity.Entity.floor(to.x()),
                        org.domi.furnace.server.entity.Entity.floor(to.z()), 0, 0, lvl -> t.redirected(lvl, to.x(), to.y(), to.z(), 0.0, 0.0, 0.0, to.yaw(), to.pitch())),
                        (lvl, t2) -> arriveAtRespawn(src, p, lvl, t2, cooldown));
            });
        });
    }

    private static void arriveAtRespawn(World src, Player p, org.domi.furnace.server.block.ChunkLevel target, org.domi.furnace.server.entity.TeleportTransition t, int cooldown) {
        if (target instanceof RegionLevel rl && t != null && rl.world() == src) {
            src.runAt(p.x(), p.z(), r -> r.adopt(p));
            p.teleportTo(t.x(), t.y(), t.z(), t.yRot(), t.xRot());
        } else {
            askThenArrive(src, p, target, t, cooldown, "UNKNOWN");   // Paper: 리스폰 자리의 전이에는 원인이 없다
        }
    }

    /**
     * 플러그인 다른 월드 텔레포트(Paper CraftPlayer#teleport 의 다른 월드 가지: portalProcess = null → PlayerList.respawn(위치)). 플레이어 틱
     * 순회 안에서 부른다 — 보냈으면 참(호출자가 순회에서 뺀다). 그새 죽었으면 done(거짓). 탈것에서 내리고 깨운 뒤, 목적이 지금 월드면
     * (그 월드에 와 있거나 다른 월드 요청 뒤에 걸린 같은 월드 요청) 같은 월드 텔레포트로, 목적 월드를 쓸 수 없으면 그 자리에 둔 채
     * done(거짓). 목적 청크를 올린 뒤 목적 region 스레드에서 연결이 Paper 순서로 패킷을 보내고 편입한다.
     */
    private boolean sendAcrossForPlugin(Player p, Player.WorldTeleport wt) {
        if (p.vitals().isDeadOrDying()) {   // 걸어 둔 사이에 죽었다(CraftPlayer#teleport: isDead 면 거짓)
            p.finishWorldTeleport(wt, false);
            return false;
        }
        p.leaveSeatsForTeleport();
        World target = wt.target();
        if (target == world || target.dimension().equals(world.dimension())) {
            p.correctTo(wt.x(), wt.y(), wt.z(), wt.yaw(), wt.pitch());
            p.finishWorldTeleport(wt, true);
            return false;
        }
        var travel = world.travelService();
        if (target.isUnloaded() || !travel.isLevelEnabled(target.dimension())) {
            p.finishWorldTeleport(wt, false);
            return false;
        }
        double x = wt.x(), y = wt.y(), z = wt.z();
        float yaw = wt.yaw(), pitch = wt.pitch();
        var plan = new org.domi.furnace.server.entity.PortalTravel(target.dimension(), org.domi.furnace.server.entity.Entity.floor(x),
                org.domi.furnace.server.entity.Entity.floor(z), 0, 0,
                lvl -> new org.domi.furnace.server.entity.TeleportTransition(lvl, x, y, z, yaw, pitch,
                        wt.relatives()));
        p.portalProcess(null);
        detachForDimensionChange(p);
        World src = world;
        java.util.function.Consumer<Boolean> fin = ok -> p.finishWorldTeleport(wt, ok);
        travel.travel(plan, (lvl, t) -> {
            if (lvl instanceof RegionLevel rl && t != null) {
                if (!wt.keepMovement()) {
                    if (p.changeWorldForPlugin(rl.world(), t, fin)) return;
                } else if (p.changeDimension(rl.world(), t, p.portalCooldown)) {
                    fin.accept(true);
                    return;
                }
            }
            src.runAt(p.x(), p.z(), r -> r.adopt(p));   // 갈 곳이 없다 — 원래 자리로
            fin.accept(false);
        });
        return true;
    }

    // ------------------------------------------------------------------ 관전 시점(바닐라 ServerPlayer.setCamera / tick 의 카메라 동기)

    /**
     * 바닐라 ServerPlayer.setCamera(target): target 이 null 이면 자기 자신. 카메라가 바뀌면 관전자 자신의 회전으로 대상의 자리(x·y·z)에
     * 보정 텔레포트(타고 있으면 내리고 자고 있으면 깨운다)한 뒤 set_camera 패킷을 보낸다. 패킷 순서는 위치 → 카메라. 바뀌지 않았으면 패킷 없음.
     * 대상이 다른 차원이면 바닐라(teleportTo 6인자의 첫 줄 setCamera(this))처럼 먼저 자기 자리로 보정 텔레포트 → set_camera(자기 id)
     * → 차원 이동 → set_camera(자기 id) 이고 카메라는 자기 자신으로 끝난다. 어느 쪽이든 done 을 한 번 부른다.
     * p 는 이 region 의 플레이어여야 한다(region 스레드).
     */
    public void setCamera(Player p, Rider target, String dimension, double x, double y, double z, Runnable done) {
        world.assertOwns(this);
        Rider old = p.cameraOrSelf();
        Rider now = target == null ? p : target;
        float yaw = p.riderYRot(), pitch = p.riderXRot();   // 바닐라: 대상이 아니라 관전자 자신의 회전
        if (old == now) {
            p.cameraField(target);
            done.run();
            return;
        }
        // Paper: 카메라가 바뀔 때 Start/StopSpectatingEntityEvent — 취소하면 시점 그대로(패킷·텔레포트 없음)
        if (level != null && !level.gameEvents().playerSpectate(p, old, now)) {
            done.run();
            return;
        }
        boolean across = target != null && !dimension.equals(p.dimension()) && world.otherWorld(dimension) != null;
        if (across) {
            // 안쪽 setCamera(this): 자기 자리로 텔레포트 + 자기 id, 그다음 차원 이동, 바깥 쪽이 자기 id 를 또 보낸다
            p.cameraField(null);
            p.teleportTo(p.x(), p.y(), p.z(), yaw, pitch, "SPECTATE");   // Paper: teleportTo(…, SPECTATE) — 취소돼도 카메라 패킷은 간다
            p.send(new org.domi.furnace.server.net.protocol.play.SetCamera(p.id()));
            world.otherWorld(dimension).addTicket((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4, 1, 5);
            if (p.vehicle() != null) org.domi.furnace.server.entity.Entity.stopRidingForced(p, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            if (p.isSleeping() && level != null) org.domi.furnace.server.entity.PlayerSleeping.stopSleepInBed(p, level, true, true);
            Runnable finish = () -> {
                p.send(new org.domi.furnace.server.net.protocol.play.SetCamera(p.id()));
                done.run();
            };
            // Paper teleportTo(level, …, SPECTATE) = CraftPlayer.teleport: 취소돼도 바깥 쪽 카메라 패킷은 간다
            if (!p.pluginTeleportToWorld(world.otherWorld(dimension), x, y, z, yaw, pitch, "SPECTATE", 0, ok -> finish.run(), world::otherWorld)) finish.run();
            return;
        }
        p.cameraField(target);
        world.addTicket((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4, 1, 5);   // POST_TELEPORT 티켓
        if (p.vehicle() != null) org.domi.furnace.server.entity.Entity.stopRidingForced(p, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
        if (p.isSleeping() && level != null) org.domi.furnace.server.entity.PlayerSleeping.stopSleepInBed(p, level, true, true);
        p.teleportTo(x, y, z, yaw, pitch, "SPECTATE");   // Paper: teleportTo(…, SPECTATE) — 취소돼도 카메라 패킷은 간다
        p.send(new org.domi.furnace.server.net.protocol.play.SetCamera(now.id()));
        done.run();
    }

    /** 같은 차원의 대상(이 region 이 가진)을 카메라로: 대상의 지금 자리로. target 이 null 이면 자기 자리에서 자기 시점으로. */
    public void setCamera(Player p, Rider target) {
        Rider at = target == null ? p : target;
        setCamera(p, target, p.dimension(), at.x(), at.y(), at.z(), () -> { });
    }

    /** 이 region 이 r 을 갖고 있는가(소유 스레드에서만 부른다). */
    private boolean ownsRider(Rider r) {
        if (r instanceof Player pl) return players.get(pl.entityId()) == pl;
        return r instanceof org.domi.furnace.server.entity.Entity e && level != null && level.entities().contains(e);
    }

    /** 소유 스레드에서 r 의 자리·회전·생존을 한 번에 뜬 표본(위치 찢어짐 없음). */
    private Player.CameraView viewOf(Rider r) {
        boolean alive = r instanceof Player pl ? pl.isAlive() && !pl.isDisconnected()
                : r instanceof org.domi.furnace.server.entity.Entity e && e.isAlive();
        return new Player.CameraView(r, r.x(), r.y(), r.z(), r.riderYRot(), r.riderXRot(), alive);
    }

    /** 대상이 이 만큼 틱 동안 어느 region 에서도 확인되지 않으면(차원을 옮긴 비플레이어 엔티티 등 — 옛 객체는 사라진다) 되돌아온다. */
    private static final int CAMERA_MISS_LIMIT = 40;

    /**
     * ServerPlayer.tick 의 카메라 동기: 카메라가 자기 자신이 아니면 대상이 살아 있는 동안 대상의 자리·회전으로 서버 쪽 위치를 맞추고(패킷 없이)
     * 청크·가시성 추적을 갱신한다. 웅크리면·대상이 죽거나 사라지면·관전 모드가 아니면 자기 시점으로 돌아간다.
     * 대상이 이 region 에 있으면 직접 읽고, 아니면 대상 주인 region 이 뜬 표본(비동기 갱신)을 쓴다 — 다른 스레드 상태를 직접 읽지 않는다.
     */
    private void tickCamera(Player p) {
        Rider cam = p.cameraTarget();
        if (cam == null) return;
        if (p.gameMode() == GameMode.SPECTATOR && cam instanceof org.domi.furnace.server.entity.Entity e
                && e.movedBy() != null && e.movedBy().newLevel() instanceof RegionLevel rl) {
            // 보던 엔티티가 다른 차원으로 갔다: 같은 이동으로 따라간 뒤 자기 시점(1.21.8 teleportSpectators)
            var t = e.movedBy();
            p.cameraView(null);
            setCamera(p, null);
            p.changeDimension(rl.world(), t, p.portalCooldown);
            return;
        }
        Player.CameraView view;
        if (ownsRider(cam)) {
            view = viewOf(cam);
            p.cameraView(view);
            p.cameraMisses.set(0);
        } else {
            view = p.cameraView();
            if (view != null && view.target() != cam) view = null;
            if (p.cameraRefreshing.compareAndSet(false, true)) {
                // 라우팅에 쓰는 대상 좌표 읽기만 비소유(EntityOps.runOnOwner 와 같은 가정)
                World w = world.otherWorld(cam.dimensionKey());
                (w != null ? w : world).runAt(cam.x(), cam.z(), region -> {
                    try {
                        if (region.ownsRider(cam)) {
                            p.cameraView(region.viewOf(cam));
                            p.cameraMisses.set(0);
                        } else {
                            p.cameraMisses.incrementAndGet();
                        }
                    } finally {
                        p.cameraRefreshing.set(false);
                    }
                });
            }
        }
        boolean lost = p.cameraMisses.get() > CAMERA_MISS_LIMIT || (view != null && !view.alive());
        if (p.gameMode() == GameMode.SPECTATOR && !lost) {
            if (view != null) {
                p.applyMove(view.x(), view.y(), view.z(), view.yaw(), view.pitch(), p.onGround());
                if (level != null) level.playerMoved(p);
            }
            if (!p.isShiftKeyDown()) return;
        }
        p.cameraView(null);
        setCamera(p, null);
    }

    /**
     * 이 region 에서 떼어 목적 차원으로 보낸다. 목적지를 못 정하면 이 월드로 되돌린다. PlayerTeleportEvent 를 듣는 처리기가 있으면 목적지가 정해진 뒤
     * 떠나온 칸의 region 스레드로 돌아와 부르고(Paper ServerPlayer.changeDimension), 취소면 그 자리에, 아니면 이벤트가 정한 자리로 간다.
     */
    void sendAcross(Player p, org.domi.furnace.server.entity.PortalTravel plan, String cause) {
        final int cooldown = p.portalCooldown;
        detachForDimensionChange(p);
        World src = world;
        src.travelService().travel(plan, (target, t) -> askThenArrive(src, p, target, t, cooldown, cause));
    }

    /** 목적지(target·t)가 정해진 플레이어를 PlayerTeleportEvent 를 거쳐 보낸다. 아무 스레드에서나. 갈 곳이 없으면 원래 자리로. */
    private static void askThenArrive(World src, Player p, org.domi.furnace.server.block.ChunkLevel target, org.domi.furnace.server.entity.TeleportTransition t,
                                      int cooldown, String cause) {
        if (target == null || t == null || !(target instanceof RegionLevel rl)) {
            src.runAt(p.x(), p.z(), r -> r.adopt(p));
            return;
        }
        if (!src.levelServices().gameEvents().listensPlayerTeleport()) {
            arriveOrReturn(src, p, rl, t, cooldown);
            return;
        }
        final String dim = rl.world().dimension();
        src.runAt(p.x(), p.z(), r -> {
            var at = t.absoluteFrom(p.positionMoveRotation());
            var first = new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(dim, at.x(), at.y(), at.z(), at.yRot(), at.xRot());
            var to = src.levelServices().gameEvents().playerTeleportTarget(p, dim, at.x(), at.y(), at.z(), at.yRot(), at.xRot(), cause, 0);
            if (to == null || !src.travelService().isLevelEnabled(to.dimension())) {
                r.adopt(p);
                return;
            }
            var fixed = new org.domi.furnace.server.entity.PortalTravel(to.dimension(), org.domi.furnace.server.entity.Entity.floor(to.x()),
                    org.domi.furnace.server.entity.Entity.floor(to.z()), 0, 0, lvl -> to.equals(first) ? t : t.redirected(lvl, to.x(), to.y(), to.z(), 0.0, 0.0, 0.0, to.yaw(), to.pitch()));
            src.travelService().travel(fixed, (lvl, t2) -> {
                if (lvl instanceof RegionLevel l2 && t2 != null) arriveOrReturn(src, p, l2, t2, cooldown);
                else src.runAt(p.x(), p.z(), back -> back.adopt(p));
            });
        });
    }

    /** 목적 region 스레드에서: 다른 차원이면 넘어가고, 이벤트가 떠나온 차원으로 돌렸으면 제자리로 되돌려 그 차원 안에서 옮긴다. */
    private static void arriveOrReturn(World src, Player p, RegionLevel target, org.domi.furnace.server.entity.TeleportTransition t, int cooldown) {
        if (target.world() == src) {
            src.runAt(p.x(), p.z(), r -> {
                r.adopt(p);
                p.sendTeleport(t);
                if (t.ticketPos() != null) src.placePortalTicket(t.ticketPos().x(), t.ticketPos().z());
            });
        } else if (!p.changeDimension(target.world(), t, cooldown)) {
            src.runAt(p.x(), p.z(), r -> r.adopt(p));   // 갈 곳이 없다 — 원래 자리로
        }
    }

    /**
     * 청크 추적을 잃은 플레이어(죽고 20틱 뒤, {@link Player#chunkUntracked}): 바닐라 {@code ChunkMap.updatePlayerStatus(player, false)} 대로 구독과 시야·대기 목록을 비운다.
     * 틱마다 이어 받던 청크 전송·블록 변경·빛 방송이 멈추고, 그 구독이 붙들던 청크는 다른 이유(다른 플레이어·티켓)가 없으면 내려간다.
     * 바닐라는 이때 클라이언트에 청크 잊기(ForgetLevelChunk)를 보내지 않는다(PlayerChunkSender.dropChunk 가 살아 있을 때만) — 죽음 화면 뒤 세계는 그대로 보인다.
     * 리스폰하면 {@link Player#chunkUntracked} 가 거짓이 되고 새 플레이어처럼 시야 전체를 처음부터 다시 받는다(lastCenter·queuedCenter 가 비어 SetCenterChunk 도 다시 간다).
     */
    private void dropChunkTracking(Player p) {
        List<ChunkPos> received = unsubscribeAll(p);
        p.loadedChunks().clear();
        p.pendingChunks().clear();
        p.cornerLoads().clear();
        p.lastCenter(null);
        p.queuedCenter(null);
        p.trackedViewDistance(-1);
        p.trackedTicketView(-1);
        chunksForgotten(p, received);
    }

    /** 그 플레이어의 청크 구독을 모두 푼다. 돌려준 값은 이미 받은 청크들(PlayerChunkUnloadEvent 를 듣는 이가 없으면 빈 목록). */
    private List<ChunkPos> unsubscribeAll(Player p) {
        boolean tell = world.levelServices().gameEvents().wantsPlayerChunkUnload();
        List<ChunkPos> received = tell ? new ArrayList<>() : List.of();
        for (ChunkPos cp : p.loadedChunks()) {
            if (tell && world.chunkReceived(cp, p)) received.add(cp);
            world.unsubscribeChunk(cp, p);
        }
        return received;
    }

    /** Paper RegionizedPlayerChunkLoader.sendUnloadChunkRaw: 받았던 청크마다 PlayerChunkUnloadEvent(퇴장·차원 이동·죽어서 빠질 때도). */
    private void chunksForgotten(Player p, List<ChunkPos> received) {
        var ge = world.levelServices().gameEvents();
        for (ChunkPos cp : received) ge.playerChunkUnload(p, world.dimension(), cp.x(), cp.z());
    }

    /**
     * 차원을 옮기려고 떼어 낸다(바닐라 removePlayerImmediately(CHANGED_DIMENSION)): 이 월드의 청크 구독·추적을 지우고 주변 관찰자에게서
     * 엔티티를 지운다. 탭 목록은 그대로(접속자 집합은 서버 전체). 호출자가 players 에서 뺀다.
     */
    void detachForDimensionChange(Player p) {
        world.assertOwns(this);
        if (p.stowedRiders() == null) p.dropPassengersOnRemoval();   // Entity.setRemoved(CHANGED_DIMENSION): 위에 탄 것은 이 레벨에 내린다
        List<ChunkPos> received = unsubscribeAll(p);
        p.loadedChunks().clear();
        p.pendingChunks().clear();
        p.cornerLoads().clear();
        p.lastCenter(null);
        p.queuedCenter(null);
        p.trackedViewDistance(-1);
        p.trackedTicketView(-1);
        for (Integer eid : p.tracked().keySet()) world.removeTracker(eid, p);
        untrackedAll(p);
        p.leaveBehind(p.tracked().keySet());   // 지우라는 패킷은 부활 패킷과의 바닐라 순서에 맞춰 연결이, 같은 레벨이면 adopt 가 보낸다
        p.untrackAll();
        p.missingTicks().clear();
        for (Player other : players.values()) {
            if (stopTracking(other, p.entityId())) other.send(new RemoveEntities(java.util.List.of(p.entityId())));
        }
        if (level != null) level.playerChangedDimension(p);
        chunksForgotten(p, received);
    }

    /**
     * 탈것과 함께 포털을 건너는 승객 플레이어를 뗀다(바닐라 changeDimension 의 passenger.changeDimension — 원천 region 스레드에서, 탈것에서
     * 내린 뒤). 이 region 에 없으면 거짓(내려놓기만 한다).
     */
    boolean detachCarried(Player p) {
        world.assertOwns(this);
        if (players.get(p.entityId()) != p) return false;
        players.remove(p.entityId());
        // 떼기는 이 플레이어를 옛 탈것(과 보던 엔티티 모두)의 관찰자에서 빼므로, 곧 빠질 옛 탈것의 RemoveEntities 를 받지 못한다 —
        // 다른 차원이면 연결이 부활 패킷 뒤에, 같은 레벨(엔드 관문)·되돌림이면 adopt 가 지우라고 보낸다.
        detachForDimensionChange(p);
        return true;
    }

    /**
     * 같은 레벨 안(엔드 관문)으로 탈것과 함께 건넌 승객 플레이어 편입(바닐라 ServerPlayer.changeDimension 의 같은 차원 쪽: connection.teleport
     * (위치, 목적 회전) → onTransition 뒤 탈것의 startRiding(새 탈것, true)). 연결이 보정 텔레포트를 처리한 뒤 출구 칸 주인 region 에서 부른다
     * — 내릴 때 보낸 텔레포트가 남긴 옛 자리 이동 표본은 그 보정이 이미 비웠다.
     */
    void adoptCarriedWithinLevel(Player p, org.domi.furnace.server.entity.TeleportTransition t, org.domi.furnace.server.entity.Entity vehicle) {
        world.assertOwns(this);
        var at = t.absoluteFrom(p.positionMoveRotation());
        p.applyMove(at.x(), at.y(), at.z(), at.yRot(), at.xRot(), p.onGround());   // 어느 region 에도 없는 동안이라 이 스레드가 써도 된다
        adopt(p);
        if (level != null) level.afterDimensionTransition(t);
        remountCarried(p, vehicle);
    }

    /** 목적지가 없어 되돌린 승객 플레이어(원천 칸 주인 region 스레드): 제자리로 되돌리고 되살린 탈것에 다시 태운다. */
    void returnCarried(Player p, org.domi.furnace.server.entity.Entity vehicle) {
        world.assertOwns(this);
        adopt(p);
        remountCarried(p, vehicle);
    }

    /**
     * 승객 플레이어를 탈것에 다시 태운다(startRiding(탈것, true)) — 그 탈것이 살아서 이 region 레벨에 있을 때만(아니면 내린 채로 둔다).
     * 바닐라 ServerPlayer.startRiding 처럼 바로 탈것 위 자리로 옮긴다(positionRider — 연결의 보정 텔레포트는 차원 이동이 이미 보냈다).
     */
    private void remountCarried(Player p, org.domi.furnace.server.entity.Entity vehicle) {
        if (vehicle == null || vehicle.isRemoved() || level == null || !level.entities().contains(vehicle)) return;
        if (p.startRiding(vehicle, true)) vehicle.positionRider(p);
    }

    /** 이 region 에 있으면 떼어 낸다(다른 차원으로 리스폰할 때 — 연결 스레드가 모든 region 에 묻는다). */
    public void removeForDimensionChange(Player p) {
        if (players.remove(p.entityId()) != null) detachForDimensionChange(p);
    }

    /** 차원 이동 도착(목적 region 스레드): 다음 틱에 체력·경험치를 다시 보내고 편입, 도착 뒤 처리(포털 티켓), 발전 과제(from 이 null 이면 없음 — 죽어서 리스폰). */
    public void adoptAfterDimensionChange(Player p, org.domi.furnace.server.entity.TeleportTransition t, String fromDimension) {
        adoptAfterDimensionChange(p, t, fromDimension, fromDimension);
    }

    /** changedFrom: 플러그인 PlayerChangedWorldEvent 의 떠나온 차원(다른 차원 리스폰은 발전 과제 없이 이것만, null 이면 안 부른다). */
    public void adoptAfterDimensionChange(Player p, org.domi.furnace.server.entity.TeleportTransition t, String fromDimension, String changedFrom) {
        p.vitals().resetSentInfo();
        adopt(p);
        // EntityCallbacks.onTrackingStart/End: 들어온 차원과 떠난 차원의 잠 목록
        world.updateSleepingPlayerList();
        var dims = world.dimensions();
        if (dims != null) {
            for (World other : dims.all()) if (other != world) other.updateSleepingPlayerList();
        }
        p.worldKnown(world.dimension(), world.levelServices().gameEvents());   // 떠난 월드에서 빠짐 → 이 월드에 들어옴
        if (level != null) level.afterDimensionTransition(t);
        if (fromDimension != null) triggerDimensionChange(p, fromDimension, world.dimension());
        if (fromDimension != null && !fromDimension.equals(world.dimension())) p.stopUsingItem();   // ServerPlayer.teleport(1.21.3) — 플러그인 월드 이동·리스폰(목적 → 목적)은 아니다
        if (changedFrom != null && !changedFrom.equals(world.dimension())) world.levelServices().gameEvents().playerChangedWorld(p, changedFrom);
        // 탈것째 포털을 건넌 승객이면 건너간 새 탈것에 다시 탄다 — 바닐라는 승객의 changeDimension(발전 과제 포함)이 끝난 뒤 탈것 쪽이 태운다
        remountCarried(p, p.takeCarriedVehicle());
    }

    /**
     * 바닐라 ServerPlayer.triggerDimensionChangeTriggers(origin): changed_dimension(origin → 지금), 네더 → 오버월드면 nether_travel(들어갈 때
     * 오버월드 위치 → 지금), 지금이 네더가 아니면 그 기록을 지운다. 플레이어 소유 스레드에서(발전 과제가 없으면 아무것도 안 한다).
     */
    public static void triggerDimensionChange(Player p, String fromDimension, String toDimension) {
        var adv = p.advancements();
        if (adv == null) return;
        adv.trigger("minecraft:changed_dimension", new String[] {fromDimension, toDimension});
        var entered = p.enteredNetherPosition;
        if ("minecraft:the_nether".equals(fromDimension) && "minecraft:overworld".equals(toDimension) && entered != null) {
            adv.triggerMoved("minecraft:nether_travel", entered, new double[] {p.x(), p.y(), p.z()}, 0, null);
        }
        if (!"minecraft:the_nether".equals(toDimension)) p.enteredNetherPosition = null;
    }

    /** 이 region의 타 플레이어들에게서 eid를 디스폰(추적 중이면)하고 탭 목록에서도 뺀다(퇴장). */
    private void broadcastRemove(int eid) {
        for (Player other : players.values()) {
            if (stopTracking(other, eid)) {
                other.send(new RemoveEntities(java.util.List.of(eid)));
            }
            removeFromTabList(other, eid);
        }
    }

    /** 탭 목록에 올려둔 eid가 있으면 PlayerInfoRemove로 빼고 기록을 지운다. */
    private static void removeFromTabList(Player a, int eid) {
        Player.Listed was = a.listed().remove(eid);
        a.tabEpoch = -1;   // 다음 동기화에서 다시 훑는다(아직 접속 중이면 다시 올린다)
        a.missingTicks().remove(eid);
        if (was != null) a.send(new PlayerInfoRemove(java.util.List.of(was.uuid())));
    }

    /**
     * 중심 이동 또는 시야 거리 변경 시 시야 청크를 pending 큐에 적재(+구독), 시야 밖은 언로드. 전송은 sendQueuedChunks가 틱당 스로틀.
     * 바닐라 ChunkMap.updateChunkTracking: 중심과 거리가 둘 다 그대로일 때만 건너뛴다 — 거리만 바뀌어도 그 틱에 차이를 반영한다.
     * SetCenterChunk 는 중심이 바뀔 때만 보낸다(applyChunkTrackingView).
     */
    private void updateChunks(Player p) {
        chunksForgotten(p, updateView(p));   // 처리기가 플레이어를 옮겨도 되게 시야 처리가 다 끝난 뒤에 알린다
    }

    /** {@link #updateChunks} 의 몸통. 돌려준 값은 시야를 벗어난, 이미 받았던 청크들(PlayerChunkUnloadEvent 를 듣는 이가 없으면 빈 목록). */
    private List<ChunkPos> updateView(Player p) {
        ChunkPos center = p.chunkPos();
        int vd = trackingDistance(p);
        boolean vdChanged = vd != p.trackedViewDistance();
        int ticketView = world.ticketView(p);
        boolean ticketsChanged = ticketView != p.trackedTicketView();   // 보내는 거리는 그대로인데 불러오는 시야만 바뀌었다 — 모서리를 다시 모은다
        if (!vdChanged && !ticketsChanged && center.equals(p.lastCenter()) && center.equals(p.queuedCenter())) return List.of();
        List<ChunkPos> toForget = new ArrayList<>();
        List<ChunkPos> received = List.of();
        boolean moved = !center.equals(p.lastCenter());
        if (moved || vdChanged) {
            // 시야 밖이 된 청크는 대기 청크가 많든 적든 항상 정리한다(구독 해제·대기열 제거). 예전엔 대기가 512를 넘으면 건너뛰어
            // 클라가 버린 청크가 구독에 남고 오래된 위치의 대기 청크가 계속 생성·직렬화됐다.
            boolean tell = world.levelServices().gameEvents().wantsPlayerChunkUnload();
            if (tell) received = new ArrayList<>();
            var it = p.loadedChunks().iterator();
            while (it.hasNext()) {
                ChunkPos cp = it.next();
                if (!ChunkTrackingView.contains(center.x(), center.z(), vd, cp.x(), cp.z())) {
                    it.remove();
                    if (tell && world.chunkReceived(cp, p)) received.add(cp);
                    world.unsubscribeChunk(cp, p);
                    // 아직 안 보낸(pending) 청크면 forget 패킷 불필요 — 큐서만 제거.
                    if (!p.pendingChunks().remove(cp)) toForget.add(cp);
                }
            }
            if (moved) p.send(new SetCenterChunk(center.x(), center.z()));
            for (ChunkPos cp : toForget) p.send(new UnloadChunk(cp.x(), cp.z()));
            p.lastCenter(center);
        }
        if (!vdChanged && !ticketsChanged && center.equals(p.queuedCenter())) return received;
        // 대기열은 언제나 지금 시야 전체를 담고 새 중심 기준으로 정렬한다(대기열은 좌표뿐이라 싸다). 실제 작업량은
        // sendQueuedChunks 의 동시 진행 상한이 막는다 — 예전처럼 대기가 많다고 새 중심의 청크를 안 넣으면 큰 시야에서
        // 플레이어 바로 옆 청크가 대기열에 없어 한참 비어 보였다.
        List<ChunkPos> toQueue = new ArrayList<>();
        // 바닐라 ChunkTrackingView: 시야 안은 정사각이 아니라 둥근 모양이고 축 방향으로는 시야 + 1 칸까지 간다(둘레 포함).
        int reach = ChunkTrackingView.reach(vd);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (!ChunkTrackingView.contains(center.x(), center.z(), vd, center.x() + dx, center.z() + dz)) continue;
                ChunkPos cp = new ChunkPos(center.x() + dx, center.z() + dz);
                if (p.loadedChunks().add(cp)) {   // 새로 시야 진입
                    // 청크를 만들지 않는 관전자(spectatorsGenerateChunks 꺼짐)는 구독·구역 확보를 보내는 때로 미룬다 — 로드돼 있을 때만 보낸다
                    if (!skipsGeneration(p)) {
                        world.subscribeChunk(cp, p);
                        rz().want(cp.x(), cp.z(), this);   // 시야 구역을 이 region 이 갖는다(다른 region 것이면 합칠 대상)
                    }
                    toQueue.add(cp);              // 전송 대기열(아직 미전송)
                }
            }
        }
        orderNearestFirst(center, toQueue);
        p.pendingChunks().addAll(toQueue);
        reorderPendingNearestFirst(center, p.pendingChunks());
        collectCornerLoads(p, center, vd, ticketView);
        p.queuedCenter(center);
        p.trackedViewDistance(vd);
        p.trackedTicketView(ticketView);
        return received;
    }

    /**
     * 바닐라 플레이어 티켓(DistanceManager.PlayerTicketTracker)은 시야 안 체비셰프 정사각 전부를 엔티티 틱 단계로, 그 둘레 두 고리를 FULL 로
     * 올려 둔다 — 보내는 것만 둥근 모양이다. 구독은 보낼 집합(둥근 모양)만 하므로, 정사각에만 있는 모서리 청크는 구독 없이 올려만 둔다. 그중 아직 안 올라온 것을
     * 가까운 것부터 모은다(구독하지 않으니 블록 변경 방송·빛 경계에는 끼지 않는다). 올라온 뒤 안 내리는 것은 evictIdleChunks 가 맡는다.
     */
    private void collectCornerLoads(Player p, ChunkPos center, int vd, int ticketView) {
        var corners = p.cornerLoads();
        corners.clear();
        // 관전자(규칙 꺼짐)여도 모은다 — 올릴 때(loadCornerChunks)만 거른다. 제자리에서 모드·게임룰이 바뀌어도 이 목록이 이미 있어 모서리가
        // 올라온다(바닐라는 skipPlayer 변화를 보고 티켓을 단다). 구역 확보(want)도 올릴 때 한다 — 관전자에게 구역을 걸지 않으려고.
        // 범위는 바닐라 플레이어 티켓처럼 *서버* 시야 정사각이다(클라 시야가 더 작아도 — heldByPlayerTicket·naturalSpawningAllowed 와 같은 판정).
        // 플러그인이 이 플레이어의 거리를 정했으면 그 시야다(World.ticketView).
        // 시야 안은 레벨 31, 거기서 청크마다 +1 이라 시야 + 2 고리까지 FULL(레벨 33)로 올라 있다 — 그래야 시야 끝 청크도 둘레가 차서 틱 단계에 오른다.
        int sq = Math.max(vd, ticketView) + 2;
        List<ChunkPos> list = new ArrayList<>();
        for (int dx = -sq; dx <= sq; dx++) {
            for (int dz = -sq; dz <= sq; dz++) {
                int x = center.x() + dx, z = center.z() + dz;
                if (ChunkTrackingView.contains(center.x(), center.z(), vd, x, z) || world.isChunkLoaded(x, z)) continue;
                list.add(new ChunkPos(x, z));
            }
        }
        orderNearestFirst(center, list);
        corners.addAll(list);
    }

    /** 모서리 청크 올리기의 동시 상한: 보이는 청크의 생성 요청을 밀지 않게 동시 진행 상한의 4분의 1(최소 2). */
    private int cornerLoadSlots() {
        return Math.max(2, world.maxChunkSendsInFlight() / 4);
    }

    /** 모서리 청크(시야 정사각 ∖ 둥근 모양)를 조금씩 올린다. 둥근 모양으로 보낼 청크가 모두 나간 뒤에만 시작한다(보이는 것이 먼저). */
    private void loadCornerChunks(Player p) {
        // 다 올렸거나 막 실패한 채 쉬는 동안 CORNER_RECOLLECT_TICKS 마다 목록을 다시 모은다(다음 updateChunks 가 queuedCenter(null) 을 보고 모은다,
        // 이미 올라온 칸은 빠진다). 모은 뒤 상황이 바뀌는 경로(생존↔관전 왕복으로 내려간 모서리, 실행 중 서버 시야 증가, 로드 실패)를 신호
        // 하나씩 달지 않고 한꺼번에 덮는다. 바닐라는 티켓이 남아 있는 한 모자라면 다시 올린다.
        if (!skipsGeneration(p) && p.cornerLoads().isEmpty() && p.pendingChunks().isEmpty() && p.cornerInFlight().isEmpty()) {
            if (p.cornerIdleTicks() + 1 >= CORNER_RECOLLECT_TICKS) {
                p.cornerIdleTicks(0);
                p.queuedCenter(null);
            } else p.cornerIdleTicks(p.cornerIdleTicks() + 1);
        } else p.cornerIdleTicks(0);
        var corners = p.cornerLoads();
        if (corners.isEmpty() || !p.pendingChunks().isEmpty() || skipsGeneration(p)) return;
        int slots = cornerLoadSlots() - p.cornerInFlight().size();
        int genFree = Integer.MIN_VALUE;
        var it = corners.iterator();
        while (it.hasNext() && slots > 0) {
            ChunkPos cp = it.next();
            if (world.isChunkLoaded(cp.x(), cp.z()) || p.chunkPrefetches().contains(cp)) { it.remove(); continue; }
            boolean gen = !world.knownOnDisk(cp.x(), cp.z());
            if (gen && genFree == Integer.MIN_VALUE) genFree = genFree(p);
            if (gen && (genFree <= 0 || !takeGenToken())) break;   // 생성 칸이 없다 — 남은 모서리는 다음 틱에(T-170)
            it.remove();
            if (!p.chunkPrefetches().add(cp)) { if (gen) releaseGenToken(); continue; }
            if (gen) { p.genPrefetches().add(cp); genFree--; }
            rz().want(cp.x(), cp.z(), this);   // 구역을 이 region 이 갖는다(다른 region 것이면 합칠 대상)
            p.cornerInFlight().add(cp);
            slots--;
            startPrefetch(p, cp, gen).whenComplete((col, ex) -> p.cornerInFlight().remove(cp));
        }
    }

    /** 모서리 목록을 다시 모으는 간격(틱). 시야 32 에서도 5초에 한 번 (2·32+1)² 칸 조회. */
    private static final int CORNER_RECOLLECT_TICKS = 100;

    /**
     * 그 청크의 생성·디스크 로드를 건다(구독은 호출한 쪽이 이미 했거나 하지 않는다). 이 region 의 청크면 작업 큐(다음 틱)를 거치지 않고
     * 바로 건다 — 디스크에 있는 청크는 그만큼 일찍 온다. 끝나면 chunkPrefetches 에서 뺀다(호출한 쪽이 먼저 add 해 둔다).
     */
    private CompletableFuture<ChunkColumn> startPrefetch(Player p, ChunkPos cp, boolean genSlot) {
        final int owner = p.entityId();
        CompletableFuture<ChunkColumn> load;
        if (mine(Regionizer.chunkKey(cp.x(), cp.z()))) {
            try {
                load = loadChunkForPlayer(cp, owner);
            } catch (RuntimeException e) {
                load = CompletableFuture.failedFuture(e);
            }
        } else {
            load = world.submitAtChunk(cp, r -> r.loadChunkForPlayer(cp, owner)).thenCompose(f -> f);
        }
        return load.whenComplete((col, ex) -> {
            p.chunkPrefetches().remove(cp);
            if (genSlot && p.genPrefetches().remove(cp)) releaseGenToken();
            if (ex != null && !isCancellation(ex)) org.slf4j.LoggerFactory.getLogger(Region.class).warn(Lang.t("world.chunk-preload-failed", cp), ex);
        });
    }

    private static boolean isCancellation(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof java.util.concurrent.CancellationException) return true;
            if (t.getCause() == t) break;
        }
        return false;
    }

    /**
     * 이 플레이어가 더 걸 수 있는 생성 칸(디스크에 없는 청크의 미리 불러오기, T-170). 거리 순 생성 대기열이 없으면(시험의 단순 풀,
     * fifo 모드) 따로 묶지 않는다 — 예전처럼 전체 동시 진행 상한만.
     */
    private int genFree(Player p) {
        GenQueue q = world.genQueue();
        long now = System.nanoTime();
        long want = p.genWantNanos();
        boolean newcomer = p.genPrefetches().isEmpty() && (want == 0 || now - want >= GenQueue.WANT_WINDOW_NANOS);
        p.genWantNanos(now);
        if (q == null) return Integer.MAX_VALUE;
        int cap = q.capFor(p.entityId(), newcomer);
        return cap == Integer.MAX_VALUE ? cap : cap - p.genPrefetches().size();
    }

    private boolean takeGenToken() {
        GenQueue q = world.genQueue();
        return q == null || q.tryAcquireGenToken();
    }

    private void releaseGenToken() {
        GenQueue q = world.genQueue();
        if (q != null) q.releaseGenToken();
    }

    /** chunks를 중심 거리 오름차순 정렬 — 스폰/근접 청크 먼저 전송해 클라가 즉시 "로드된 청크"에 스폰(낙하 방지). */
    static void orderNearestFirst(ChunkPos center, List<ChunkPos> chunks) {
        chunks.sort(java.util.Comparator.comparingInt(cp -> {
            int dx = cp.x() - center.x(), dz = cp.z() - center.z();
            return dx * dx + dz * dz;
        }));
    }

    static void reorderPendingNearestFirst(ChunkPos center, java.util.Set<ChunkPos> pending) {
        if (pending.size() < 2) return;
        List<ChunkPos> ordered = new ArrayList<>(pending);
        orderNearestFirst(center, ordered);
        pending.clear();
        pending.addAll(ordered);
    }

    /** 매 틱: pending 큐서 최대 CHUNKS_PER_TICK개를 nearest-first로 한 배치 전송(vanilla PlayerChunkSender식 스로틀).
     *  스폰 청크가 첫 틱 소량 배치에 들어가 빨리 도착 → 클라가 즉시 안착(289개 일괄 async fan-out 회피).
     *  아직 끝나지 않은 요청이 상한(world.maxChunkSendsInFlight)에 닿으면 더 꺼내지 않는다 — 생성이 수요를 못 따라갈 때
     *  요청이 생성 큐에 한없이 쌓여(FIFO) 플레이어 바로 옆 청크까지 수십 초 밀리는 것을 막는다. 남은 청크는 대기열에 남아
     *  플레이어가 움직이면 새 중심 기준으로 다시 정렬되므로, 다음에 꺼내는 것은 언제나 지금 위치에서 가장 가까운 청크다.
     *  배치는 겹치지 않는다(앞 배치 Finished 전엔 새 배치를 열지 않음) — 한 배치의 가장 느린 청크가 끝나야 다음 배치가 열린다. */
    private void sendQueuedChunks(Player p) {
        if (p.pendingChunks().isEmpty()) return;
        if (world.autoChunkRate()) { sendQueuedChunksAuto(p); return; }
        // 바닐라 PlayerChunkSender 처럼 배치는 겹치지 않는다: 앞 배치의 Finished 가 나가기 전엔 새 배치를 열지 않는다(auto 와 같은 규칙).
        // 동시 진행 상한은 청크 단위라, 앞 배치 청크 일부만 끝나도 예산이 생겨 Start 가 앞 배치 안에 끼어들었다.
        if (p.chunkBatchOpen()) return;
        int adaptive = p.chunkSendRate().nextBudget();   // 바닐라 PlayerChunkSender: 클라이언트가 알린 속도·미확인 배치 한도
        if (adaptive <= 0) return;
        int budget = p.capChunkBudget(Math.min(Math.min(world.chunksPerTick(), adaptive), world.maxChunkSendsInFlight() - p.chunkSendsInFlight().get()));
        if (budget <= 0) return;
        List<ChunkPos> batch = new ArrayList<>(Math.min(budget, p.pendingChunks().size()));
        var it = p.pendingChunks().iterator();
        // 바닐라 ChunkMap.skipPlayer: 관전자는 spectatorsGenerateChunks 가 꺼져 있으면 청크를 만들게 하지 않고, 이미 로드된 청크만 받는다
        boolean loadedOnly = skipsGeneration(p);
        while (it.hasNext() && batch.size() < budget) {
            ChunkPos next = it.next();
            if (loadedOnly && !world.isChunkLoaded(next.x(), next.z())) continue;   // 로드될 때까지 대기열에 둔다
            batch.add(next);
            it.remove();
        }
        if (batch.isEmpty()) return;
        sendBatchGuarded(p, batch, false);
    }

    /** 매 틱 바뀌는 청크를 region 스레드에서 바로 직렬화하는 틱당 상한(이 region 의 모든 플레이어 합). 넘으면 다음 틱으로 미룬다. */
    static final int MAX_SYNC_BODIES_PER_TICK = 4;
    /** 이번 틱에 남은 바로 직렬화 수. tick() 이 채운다. */
    private int syncBodiesLeft = MAX_SYNC_BODIES_PER_TICK;

    /** auto 전송의 틱당 상한 — 바닐라 PlayerChunkSender 의 클라이언트 속도 상한(64)과 같다. 첫 응답 전에도 이만큼까지. */
    static final int AUTO_MAX_CHUNKS_PER_TICK = (int) ChunkSendRate.MAX_CHUNKS_PER_TICK;
    /** auto 전송이 한 틱에 대기열에서 훑는 최대 수 — 시야 32(4225청크)에서도 틱 비용을 묶는다. 가까운 것부터 훑는다. */
    static final int AUTO_SCAN_LIMIT = 1024;
    /** 생성 칸이 찬 뒤 디스크 청크를 찾아 더 훑는 "디스크에 없는 청크" 수(새 땅만 있으면 이만큼 보고 그만, T-170). */
    static final int GEN_FULL_SCAN = 32;

    /**
     * chunks-per-tick=auto: 바닐라 PlayerChunkSender 처럼 이미 로드된(준비된) 청크만, 클라이언트가 알린 속도(최대 64/틱)만큼 배치로 보낸다.
     * 아직 없는 청크는 가까운 것부터 생성·디스크 로드를 미리 걸어 두고(동시 생성 상한 world.maxChunkSendsInFlight, 디스크 읽기는 64), 다 되면 다음 틱에 보낸다.
     * 예전 방식(숫자)은 준비 안 된 청크도 배치에 넣어 배치 끝(Finished)이 가장 느린 생성을 기다렸고, 동시 진행 상한이 이미 있는 청크까지 막았다.
     */
    private void sendQueuedChunksAuto(Player p) {
        // 바닐라처럼 배치는 겹치지 않는다: 앞 배치의 Finished 가 나가기 전(본문 직렬화가 다음 틱까지 걸린 경우)엔 새 배치를 열지 않는다.
        // 겹치면 클라이언트가 재는 배치 시간(ChunkBatchSizeCalculator)이 어긋난다. 미리 불러오기는 계속한다.
        boolean batchOpen = p.chunkBatchOpen();
        int adaptive = p.chunkSendRate().nextBudget();   // 미확인 배치가 한도면 0 — 그래도 생성 요청은 계속 건다
        int budget = batchOpen ? 0 : p.capChunkBudget(Math.min(Math.max(adaptive, 0), AUTO_MAX_CHUNKS_PER_TICK));
        // 디스크에 있는 청크는 읽기가 싸다. 생성과 같은 상한(4코어에서 16)으로 묶으면 틱마다 16개씩밖에 못 채워, 만든 땅의 시야 32 가
        // 13초 걸렸다(Paper 11초). 디스크 읽기는 auto 전송 상한(64)까지 걸고, 새로 만드는 청크는 예전 상한을 그대로 쓴다.
        int loadSlots = Math.max(world.maxChunkSendsInFlight(), AUTO_MAX_CHUNKS_PER_TICK) - p.chunkPrefetches().size();
        int genSlots = world.maxChunkSendsInFlight() - p.genPrefetches().size();
        // 생성 칸(T-170): 디스크에 없는 청크는 이 수까지만 건다. 다 차면 생성 거리를 넘긴 미리 불러오기 몇 개만 더 보고 그만 훑는다.
        int genFree = Integer.MIN_VALUE;   // 디스크에 없는 청크를 처음 만날 때 센다(원하기 시작한 사람을 바로 인원에 넣으려고)
        int genMisses = 0;
        // 본문 미리 직렬화 창: 이번 배치 다음으로 볼 로드된 청크 수. 클라이언트 속도의 2배쯤 앞만 만든다(느린 클라이언트에 64개씩
        // 미리 만들면 매 틱 바뀌는 청크가 끝없이 다시 직렬화된다). 첫 응답 전에는 auto 상한.
        float rate = p.chunkSendRate().clientReported() ? p.chunkSendRate().desiredChunksPerTick() : AUTO_MAX_CHUNKS_PER_TICK;
        int bodySlots = Math.clamp(2L * (long) Math.ceil(Math.max(budget, rate)), 2, AUTO_MAX_CHUNKS_PER_TICK);
        List<ChunkPos> batch = new ArrayList<>(Math.min(budget, p.pendingChunks().size()));
        int scanned = 0;
        // 바닐라 ChunkMap.skipPlayer: 청크를 만들지 않는 관전자는 미리 불러오기(생성·디스크 로드)를 걸지 않고 이미 로드된 것만 받는다
        boolean loadedOnly = skipsGeneration(p);
        boolean plain = world.seesThroughAntiXray(p);
        var it = p.pendingChunks().iterator();
        while (it.hasNext() && (batch.size() < budget || (loadSlots > 0 && genMisses < GEN_FULL_SCAN) || bodySlots > 0) && scanned++ < AUTO_SCAN_LIMIT) {
            ChunkPos cp = it.next();
            if (world.isChunkLoaded(cp.x(), cp.z())) {
                boolean room = batch.size() < budget;
                if (!room && bodySlots <= 0) continue;
                // 바닐라 PlayerChunkSender 처럼 배치는 한 틱 안에 Start → 청크 → Finished 로 끝나야 한다(클라이언트가 그 시간으로 속도를 정한다).
                // 본문이 아직 없으면 직렬화만 걸어 두고 다음 틱에 보낸다. 다른 region 청크는 예전처럼 배치 안에서 기다린다(드묾).
                int body = mine(Regionizer.chunkKey(cp.x(), cp.z()))
                        ? world.chunkBodyReadyOrPrefetch(cp, room, syncBodiesLeft > 0, loadedOnly ? null : p.pendingChunks(), tickCount, plain) : World.BODY_READY;
                if (body == World.BODY_SYNC) syncBodiesLeft--;
                if (room && body != World.BODY_PENDING) {
                    batch.add(cp);
                    it.remove();
                } else {
                    bodySlots--;   // 창은 배치 다음의 로드된 청크 수 — 준비된 것도 센다(예산 0 인 틱에 대기열 끝까지 훑지 않게)
                }
            } else if (!loadedOnly && loadSlots > 0 && genMisses < GEN_FULL_SCAN && !p.chunkPrefetches().contains(cp)) {
                boolean gen = !world.knownOnDisk(cp.x(), cp.z());
                if (gen && genFree == Integer.MIN_VALUE) genFree = genFree(p);
                if (gen && (genSlots <= 0 || genFree <= 0 || !takeGenToken())) {   // 생성 칸이 없다 — 디스크 청크만 계속 건다
                    genMisses++;
                    continue;
                }
                if (!p.chunkPrefetches().add(cp)) { if (gen) releaseGenToken(); continue; }
                loadSlots--;
                if (gen) { p.genPrefetches().add(cp); genFree--; genSlots--; }
                // 구독은 updateChunks 가 해 두었으므로 로드된 뒤 유휴 정리로 내려가지 않는다(evictIdleChunks 는 구독자가 있으면 건너뛴다).
                startPrefetch(p, cp, gen);
            }
        }
        if (!batch.isEmpty()) {
            sendBatchGuarded(p, batch, true);
        }
    }

    /** 배치를 연 표시를 하고 보낸다. Finished 가 나가면(또는 실패하면) 닫는다 — 동기 예외로 영영 열린 채 남지 않게. */
    private void sendBatchGuarded(Player p, List<ChunkPos> batch, boolean inline) {
        p.chunkBatchOpen(true);
        try {
            sendBatch(p, batch, inline).whenComplete((v, ex) -> p.chunkBatchOpen(false));
        } catch (RuntimeException | Error e) {
            p.chunkBatchOpen(false);
            throw e;
        }
    }

    /** 배치 하나: Start → 청크들(본문이 준비되는 대로) → Finished(실제로 보낸 수). */
    private CompletableFuture<Void> sendBatch(Player p, List<ChunkPos> batch, boolean inline) {
        final long traceT0 = ChunkTrace.ON ? System.nanoTime() : 0L;
        final java.util.concurrent.atomic.AtomicInteger traceCached = ChunkTrace.ON ? new java.util.concurrent.atomic.AtomicInteger() : null;
        p.chunkSendRate().batchSent(batch.size());
        p.send(new ChunkBatchStart());
        // 실제 전송 수(stale 드롭으로 batch.size와 다를 수 있음) — ChunkBatchFinished에 정확히 보고.
        java.util.concurrent.atomic.AtomicInteger sent = new java.util.concurrent.atomic.AtomicInteger();
        List<CompletableFuture<?>> sends = new ArrayList<>(batch.size());
        boolean plain = world.seesThroughAntiXray(p);
        for (ChunkPos cp : batch) {
            // 구독은 updateChunks에서 큐에 넣을 때 했다. 이 구독이 청크 전달 전까지 블록 변경을 보류한다.
            World.Subscription existing = world.subscriptionOf(cp, p);
            if (existing == null && p.loadedChunks().contains(cp)) {   // 구독을 미뤄 둔 청크(관전자 규칙) — 보내는 지금 구독한다
                existing = world.subscribeChunk(cp, p);
                rz().want(cp.x(), cp.z(), this);
            }
            final World.Subscription sub = existing;
            if (sub == null) continue;   // 그 사이 언로드됨 — 보낼 것 없음
            p.chunkSendsInFlight().incrementAndGet();
            CompletableFuture<byte[]> bodyF = world.serializedChunkBodyFor(cp, inline, plain);
            if (ChunkTrace.ON && bodyF.isDone()) traceCached.incrementAndGet();
            CompletableFuture<?> f = bodyF
                    .whenComplete((b, ex) -> p.chunkSendsInFlight().decrementAndGet())
                    .thenAccept(body -> {
                        // gen 지연 동안 플레이어가 시야 밖으로 이동했거나(재구독 포함) 언로드됐으면 보내봐야 클라가
                        // "not in view range"로 버림 → 드롭. 위치는 volatile이라 완료 스레드서 안전하게 읽음.
                        if (inView(p, cp) && world.isSubscribed(cp, p, sub)) {
                            var tap = world.chunkSendTap;
                            if (tap != null) tap.accept(cp, body);
                            p.send(LevelChunkWithLight.ofShared(body));
                            sent.incrementAndGet();
                            world.chunkDelivered(cp, p, sub);   // 청크가 채널 큐에 들어간 뒤 보류된 변경을 흘려보낸다
                        }
                    })
                    .exceptionally(ex -> {           // 실패해도 배치 닫아 클라 무한 로딩 방지
                        org.slf4j.LoggerFactory.getLogger(Region.class)
                                .warn(Lang.t("region.chunk-send-failed", cp), ex);
                        return null;
                    });
            sends.add(f);
        }
        // allOf로 모든 future(전송/예외) 완료 후 Finished 1회 — 마샬 누락에 의한 batch 미종료(클라 stall) 방지.
        return CompletableFuture.allOf(sends.toArray(new CompletableFuture[0]))
                .thenRun(() -> {
                    p.send(new ChunkBatchFinished(sent.get()));
                    if (ChunkTrace.ON) {
                        ChunkTrace.nanos("batch", System.nanoTime() - traceT0);
                        ChunkTrace.value("batch.size", batch.size());
                        ChunkTrace.value("batch.cached", traceCached.get());
                    }
                });
    }

    /** 관전자이고 spectatorsGenerateChunks 가 꺼져 있나 — 이 플레이어의 시야는 청크를 새로 만들게 하지 않는다. */
    private boolean skipsGeneration(Player p) {
        return p.gameMode() == GameMode.SPECTATOR && !world.levelServices().gameRule("spectatorsGenerateChunks");
    }

    /** 청크가 플레이어의 현재 시야(per-player view distance, 바닐라 ChunkTrackingView 의 둥근 모양) 안인지. stale 드롭·전송 게이트용. */
    private boolean inView(Player p, ChunkPos cp) {
        ChunkPos c = p.chunkPos();
        return ChunkTrackingView.contains(c.x(), c.z(), trackingDistance(p), cp.x(), cp.z());
    }

    /** 바닐라 ChunkMap.getPlayerViewDistance: clamp(클라이언트가 요청한 시야, 2, 서버 시야 — 이 플레이어의 거리를 정했으면 그 시야). 서버 시야가 2 보다 작아도 2 이상. */
    private int trackingDistance(Player p) {
        return Math.clamp(p.viewDistance(), 2, world.ticketView(p));
    }

    /**
     * 탭 목록 동기화(바닐라/Paper와 같은 관찰 결과): 본인 포함 접속 중인 모든 플레이어를 거리와 무관하게 올리고,
     * 새로 올릴 항목은 한 패킷으로 묶는다. 퇴장한 플레이어는 grace 없이 엔티티·탭에서 뺀다(관찰자 region의 다음 틱).
     * 스폰 패킷보다 반드시 먼저 호출해야 한다(탭 항목 없이 플레이어 엔티티를 스폰하면 안 됨).
     */
    private void syncTabList(Player a) {
        // 접속자 집합이 그대로면 훑을 것이 없다(예전엔 매 틱 관찰자 × 접속자 O(P²) 조회)
        long epoch = Player.rosterEpoch();
        if (a.tabEpoch == epoch) return;
        List<UUID> gone = new ArrayList<>();
        var it = a.listed().entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            Player b = world.onlinePlayer(e.getKey());
            if (b == null || b.isDisconnected() || b != a && !org.domi.furnace.server.entity.view.EntityViewRules.canSee(a, b.uuid())) {   // 퇴장 또는 플러그인이 숨김(Bukkit hidePlayer 처럼 탭에서도 뺀다)
                if (stopTracking(a, e.getKey())) a.send(new RemoveEntities(java.util.List.of(e.getKey())));
                a.missingTicks().remove(e.getKey());
                gone.add(e.getValue().uuid());
                it.remove();
            }
        }
        if (!gone.isEmpty()) a.send(new PlayerInfoRemove(gone));
        List<PlayerInfoUpdate.Entry> add = null;
        for (Player b : world.onlinePlayers()) {
            if (b.isDisconnected() || b.tabListingHeld()   // 조인 이벤트가 끝나기 전 — 보류를 풀 때 번호가 올라 다음 틱에 올린다
                    || b != a && !org.domi.furnace.server.entity.view.EntityViewRules.canSee(a, b.uuid())) continue;
            Player.ProfileState st = b.profileState();   // 한 번 읽어 이름·속성·세대를 같은 묶음에서
            Player.ListName ln = b.listName();            // 탭 표시 이름도 묶음째 한 번
            Player.Listed was = a.listed().get(b.entityId());
            if (was == null) {
                a.listed().put(b.entityId(), new Player.Listed(b.uuid(), st.generation(), ln.generation()));
                if (add == null) add = new ArrayList<>();
                add.add(tabEntry(b, st, ln, b.uuid()));
            } else if (was.generation() != st.generation()) {
                // 다른 region·월드에서 프로필이 바뀌었다(Paper setPlayerProfile 은 canSee 인 모두에게): 엔티티·탭을 엔티티 UUID 로 빼고
                // 새 프로필 id 로 다시 올린다(trackAndShowEntity 의 uuid 덮어쓰기). 보고 있었다면 이어지는 가시성 갱신이 다시 스폰한다.
                if (stopTracking(a, b.entityId())) a.send(new RemoveEntities(java.util.List.of(b.entityId())));
                a.send(new PlayerInfoRemove(java.util.List.of(was.uuid())));
                a.listed().put(b.entityId(), new Player.Listed(b.uuid(), st.generation(), ln.generation()));
                a.send(new PlayerInfoUpdate(java.util.List.of(tabEntry(b, st, ln, st.profile().id()))));
                world.levelServices().gameEvents().playerShowPlayer(a, b);   // Paper trackAndShowEntity → PlayerShowEntityEvent
            } else if (was.nameGeneration() != ln.generation()) {
                // 탭 표시 이름만 바뀌었다(Paper setPlayerListName 은 canSee 인 모두에게 UPDATE_DISPLAY_NAME): 이름만 갱신
                a.listed().put(b.entityId(), new Player.Listed(was.uuid(), was.generation(), ln.generation()));
                a.send(PlayerInfoUpdate.updateDisplayName(was.uuid(), ln.text()));
            }
        }
        if (add != null) a.send(new PlayerInfoUpdate(add));
        a.tabEpoch = epoch;
    }

    /** 탭 항목(createPlayerInitializing): UUID 칸은 보통 엔티티 UUID, 프로필을 바꿔 다시 올릴 때만 새 프로필 id(Paper uuid 덮어쓰기). */
    public static PlayerInfoUpdate.Entry tabEntry(Player b, Player.ProfileState st, Player.ListName ln, UUID uuid) {
        var session = b.chat().announcedSession();
        return new PlayerInfoUpdate.Entry(uuid, st.profile().name(), st.profile().properties(), session == null ? null : session.asData(),
                b.gameMode().id(), b.latencyMs(), ln.text(), b.listOrder(), b.showsHat());
    }

    /**
     * Paper CraftPlayer.setPlayerProfile(소유 스레드, 접속 탭을 보낸 뒤): 이 region 에서 대상을 볼 수 있는 모두(본인 포함)에게서 엔티티·탭 항목을
     * 빼고({@code unregisterEntity}: 보고 있었으면 RemoveEntities, 늘 PlayerInfoRemove(엔티티 UUID)) → 프로필 교체 → 같은 사람들에게 새 프로필 id 로
     * 탭을 다시 올리고 시야 안이면 그 자리에서 엔티티 UUID 로 스폰 → PlayerShowEntityEvent → 본인 화면 갱신(refreshPlayer). 엔티티를 볼 수 있는
     * 관찰자는 모두 같은 region 이라 같은 틱에 끝난다. 다른 region·월드 관찰자는 세대가 어긋난 탭 항목을 다음 틱에 다시 올린다({@link #syncTabList}).
     */
    public void applyProfileChange(Player t, org.domi.furnace.server.players.GameProfile profile) {
        assert ownsPlayer(t);
        int eid = t.entityId();
        List<Player> viewers = new ArrayList<>();
        for (Player v : players.values()) {
            // 접속 탭을 아직 안 받은 관찰자는 빼 둔다(그 접속 탭이 새 프로필로 올린다). 지금은 보류가 region 편입 전에 풀려 닿지 않는 지킴이다.
            if (v.isDisconnected() || v.tabListingHeld()) continue;
            if (v == t || org.domi.furnace.server.entity.view.EntityViewRules.canSee(v, t.uuid())) viewers.add(v);
        }
        for (Player v : viewers) {   // 옛 프로필로 등록된 것을 모두 뺀다
            if (stopTracking(v, eid)) v.send(new RemoveEntities(java.util.List.of(eid)));
            v.listed().remove(eid);
            v.missingTicks().remove(eid);
            v.send(new PlayerInfoRemove(java.util.List.of(t.uuid())));
        }
        Player.ProfileState st = t.swapProfile(profile);
        Player.ListName ln = t.listName();
        EntityView tv = EntityView.of(t);
        for (Player v : viewers) {   // 새 프로필로 다시 등록
            v.listed().put(eid, new Player.Listed(t.uuid(), st.generation(), ln.generation()));
            v.send(new PlayerInfoUpdate(java.util.List.of(tabEntry(t, st, ln, st.profile().id()))));
            if (v != t && seesPlayerEntity(v, tv, playerTrackRange(v))) spawnPlayerFor(v, tv, new PlayerTrack.Pose(tv));
            world.levelServices().gameEvents().playerShowPlayer(v, t);
        }
        t.refreshAfterProfileChange();
    }

    /** 바닐라처럼 600틱마다 접속자 전원의 핑을 모든 플레이어에게 갱신해 보낸다. */
    private void broadcastLatencies() {
        List<PlayerInfoLatency.Entry> all = new ArrayList<>();
        for (Player b : world.onlinePlayers()) {
            if (!b.isDisconnected() && !b.tabListingHeld()) all.add(new PlayerInfoLatency.Entry(b.uuid(), b.latencyMs()));   // 아직 아무 탭에도 없는 접속자는 뺀다
        }
        if (all.isEmpty()) return;
        PlayerInfoLatency pkt = new PlayerInfoLatency(all);
        if (!org.domi.furnace.server.entity.view.EntityViewRules.active()) {
            for (Player p : players.values()) p.send(pkt);
            return;
        }
        for (Player p : players.values()) {   // 플러그인이 숨긴 플레이어는 그 사람의 탭에 없다 — 모르는 항목을 보내지 않는다
            List<PlayerInfoLatency.Entry> mine = null;
            for (int i = 0; i < all.size(); i++) {
                PlayerInfoLatency.Entry en = all.get(i);
                boolean see = en.uuid().equals(p.uuid()) || org.domi.furnace.server.entity.view.EntityViewRules.canSee(p, en.uuid());
                if (!see && mine == null) mine = new ArrayList<>(all.subList(0, i));
                else if (see && mine != null) mine.add(en);
            }
            if (mine == null) p.send(pkt);
            else if (!mine.isEmpty()) p.send(new PlayerInfoLatency(mine));
        }
    }

    /**
     * 한 틱 동안 플레이어 하나를 관찰자들에게 보내는 데 쓰는 값. 대부분의 관찰자는 지난 틱에 같은 위치를 받았으므로 움직임 패킷을 한 번만
     * 만들어 나눠 쓴다(패킷은 바뀌지 않는 값이다). 번호는 상자(Integer)로 들고 다녀 조회마다 새로 만들지 않는다.
     */
    private static final class Shown {
        final EntityView view;
        final Integer id;
        /** 이미 퇴장 처리된 플레이어 — (재)스폰하지 않는다. */
        final boolean gone;
        /** 지금 모습. 지난번에 알린 것과 같으면 그 객체 그대로다. */
        final PlayerTrack.Pose pose;
        private PlayerTrack.Pose from;
        private org.domi.furnace.server.net.protocol.Packet move, turn;

        Shown(Player p, boolean gone) {
            this.view = EntityView.of(p);
            this.id = p.entityId();
            this.gone = gone;
            PlayerTrack.Pose was = p.shownPose;
            this.pose = was != null && was.at(view) ? was : new PlayerTrack.Pose(view);
            p.shownPose = pose;
        }

        /** 마지막에 보낸 값 last 에서 지금 모습으로 가는 패킷(바뀐 것이 있을 때만 부른다). */
        org.domi.furnace.server.net.protocol.Packet move(PlayerTrack.Pose last) {
            if (from != last) {
                from = last;
                move = movePacket(view, last);
            }
            return move;
        }

        org.domi.furnace.server.net.protocol.Packet turn() {
            if (turn == null) turn = new SetHeadRotation(view.entityId(), view.yaw());
            return turn;
        }
    }

    /** candidates 의 번호 배열 — 지난 틱과 같은 사람·같은 차례면 같은 배열({@link Player#trackRow} 의 열쇠). */
    private Integer[] visibleIds(Shown[] candidates) {
        Integer[] ids = shownIds;
        boolean same = ids.length == candidates.length;
        for (int i = 0; same && i < ids.length; i++) same = ids[i].equals(candidates[i].id);
        if (same) return ids;
        ids = new Integer[candidates.length];
        for (int i = 0; i < ids.length; i++) ids[i] = candidates[i].id;
        return shownIds = ids;
    }

    private Integer[] shownIds = {};

    private void updateVisibility(Player a, Shown[] candidates, Integer[] ids, java.util.Set<Integer> here) {
        syncTabList(a);
        double range = playerTrackRange(a);
        PlayerTrack[] row = a.trackRow(ids);
        int version = a.trackedVersion();
        // 움직임은 모았다가 이벤트 루프 작업 하나로 보낸다. 다른 패킷을 보내기 전에는 먼저 비워 차례를 지킨다.
        List<org.domi.furnace.server.net.protocol.Packet> moves = new ArrayList<>();
        int present = 0;   // 후보 가운데 이 관찰자가 추적 중인 수
        // 바닐라 ChunkMap.removeEntity → TrackedEntity.removePlayer: 죽고 20틱 뒤 추적에서 빠진 관찰자는 보던 플레이어를 모두 잃고 새로 보지 못한다
        for (int i = 0; i < candidates.length; i++) {
            Shown s = candidates[i];
            EntityView b = s.view;
            if (b.entityId() == a.entityId()) continue;
            PlayerTrack last = row[i];
            if (s.gone) {
                if (last != null) present++;
                continue;
            }
            boolean near = seesPlayerEntity(a, b, range);
            if (near && last != null && (last.generation != b.generation() || last.epoch != org.domi.furnace.server.entity.view.EntityViewRules.epochFor(a, b.uuid()))) {
                // 리스폰(바닐라: 옛 ServerPlayer 제거 + 새 ServerPlayer 추가) 또는 플러그인 변장이 바뀜 — 지웠다 다시 스폰한다.
                moves = flushMoves(a, moves);
                a.send(new RemoveEntities(java.util.List.of(s.id)));
                stopTracking(a, b.entityId());
                version = a.trackRowChanged(ids, i, version);
                last = row[i];
            }
            if (near && last == null) {
                if (!a.listed().containsKey(s.id)) continue;   // syncTabList가 올리지 않은(퇴장 경합) 대상은 스폰 안 함
                if (a.trackHeld(b.entityId(), true, () -> playerHoldKey(b.entityId()))) continue;   // 플러그인 removePlayer — 주변이 바뀔 때까지(Paper)
                if (world.onlinePlayer(b.entityId()) == null) continue;   // 틱이 도는 사이 퇴장했다
                moves = flushMoves(a, moves);
                spawnPlayerFor(a, b, s.pose);
                version = a.trackRowChanged(ids, i, version);
                present++;
            } else if (!near && last != null) {
                moves = flushMoves(a, moves);
                a.send(new RemoveEntities(java.util.List.of(s.id)));
                stopTracking(a, b.entityId());
                version = a.trackRowChanged(ids, i, version);
            } else if (near) {
                addMoves(s, last, moves);
                present++;
            }
        }
        flushMoves(a, moves);
        Map<Integer, PlayerTrack> tracked = a.tracked();
        // 추적 중인 플레이어가 모두 후보에 있으면(보통) 아래에서 할 일이 없다
        if (present == tracked.size() && a.missingTicks().isEmpty()) return;
        // 후보서 완전히 사라진 엔티티: grace 틱 후 despawn. 탭은 건드리지 않는다.
        // 핸드오프는 인접 region 스냅샷 갭이 1틱 정도라 grace 미만 → 깜빡임 없음.
        // (전제: 도착 region 스레드가 핸드오프 후 약 2틱(≈100ms) 안에 편입·공개할 때만 성립한다. 그보다 밀리면 관찰자가
        //  RemoveEntities→SpawnEntity 로 한 번 깜빡인다 — 자가 치유되는 외형 결함. 결정적으로 막으려면
        //  World 수준 in-transit 후보 집합이 필요하다: docs/remote-pr1-port/context-notes.md "F7" 참고.)
        for (var e : a.listed().entrySet()) {
            int eid = e.getKey();
            // 추적하지 않는 플레이어(먼 곳·다른 차원)는 셀 것이 없다 — 다시 추적하려면 먼저 후보에 들어와야 한다
            if (here.contains(e.getKey()) || !tracked.containsKey(e.getKey())) { a.missingTicks().remove(eid); continue; }
            if (a.missingTicks().merge(eid, 1, Integer::sum) >= ENTITY_DESPAWN_GRACE) {
                if (stopTracking(a, eid)) a.send(new RemoveEntities(java.util.List.of(eid)));
                a.missingTicks().remove(eid);   // 접속 중이면 엔티티만 디스폰하고 탭은 유지(퇴장은 위에서 즉시 처리)
            }
        }
    }

    /**
     * 상대 이동 패킷(1/4096 블록 단위 short)으로 인코딩 가능한 델타인가. 정확히 8블록 부근은 반올림하면 32768로
     * 넘쳐 반대 방향으로 이동하므로(예: 7.9999 → -32768) 임계값 비교 대신 인코딩 결과 범위로 판정한다.
     */
    static boolean fitsDelta(double d) {
        long v = Math.round(d * 4096);
        return v >= Short.MIN_VALUE && v <= Short.MAX_VALUE;
    }

    /** 바닐라 TrackedEntity.updatePlayer: min(플레이어 추적 거리 × 방송 비율, 시야 × 16). 플레이어 추적 거리는 바닐라 512, Paper 기본 128(T-122). */
    private double playerTrackRange(Player viewer) {
        int playerRange = world.game().handles().playerRange() * world.levelServices().entityBroadcastRangePercentage() / 100;
        return Math.min(world.effectiveEntityChunks(viewer) * 16.0, playerRange);
    }

    /** 관찰자 a 가 플레이어 b 의 엔티티를 볼 수 있는가(관찰자 쪽 추적 해제는 부르는 쪽이 본다). 사망 후 제거된 엔티티·플러그인이 숨긴 플레이어는 보이지 않는다. */
    private boolean seesPlayerEntity(Player a, EntityView b, double range) {
        if (world.game().bool(org.domi.furnace.server.config.game.GameKeys.TRACKING_Y)) {   // Paper tracking-range-y
            int ry = world.game().i(org.domi.furnace.server.config.game.GameKeys.TRACKING_Y_PLAYERS);
            if (ry >= 0 && Math.abs(a.y() - b.y()) > ry) return false;
        }
        return !a.chunkUntracked() && !b.removed() && within(a, b, range) && org.domi.furnace.server.entity.view.EntityViewRules.canSee(a, b.uuid());
    }

    /** ServerEntity.addPairing: 생성 묶음은 바닐라처럼 번들 하나로(맨몸·기본 모습·변장 전 모습이 한 프레임 보이지 않게). 스폰은 늘 엔티티 UUID. */
    /** 플레이어 b 의 스폰 묶음(ServerEntity.sendPairingData). 묶음의 값은 b 의 공개 사본이라 아무 스레드. */
    public static java.util.List<org.domi.furnace.server.net.protocol.Packet> playerPairing(World world, EntityView b) {
        var bundle = new java.util.ArrayList<org.domi.furnace.server.net.protocol.Packet>(6);
        bundle.add(new SpawnEntity(b.entityId(), b.uuid(), b.x(), b.y(), b.z(), b.yaw(), b.pitch()));
        bundle.add(new SetHeadRotation(b.entityId(), b.yaw()));
        Player bp = world.onlinePlayer(b.entityId());   // ServerEntity.sendPairingData: 탄 플레이어면 탈것의 승객 목록
        var bd = bp == null ? null : bp.pairingData();   // 웅크림·자세·사용 중(활·방패·먹기) 손 비트
        if (bd != null) bundle.add(bd);
        var ba = bp == null ? null : bp.pairingAttributes();   // 속성(update_attributes) — 엔티티 데이터 다음, 장비 앞
        if (ba != null) bundle.add(ba);
        var be = bp == null ? null : bp.pairingEquipment();   // 든 아이템·방어구(set_equipment)
        if (be != null) bundle.add(be);
        if (bp != null && bp.isVehicle()) bundle.add(org.domi.furnace.server.net.protocol.play.SetPassengers.of(bp));
        var bv = bp == null ? null : bp.vehicle();
        if (bv != null) bundle.add(org.domi.furnace.server.net.protocol.play.SetPassengers.of(bv));
        return bundle;
    }

    /**
     * {@link #playerPairing} 을 번들로. 바로 앞에 만든 것과 내용이 같으면 그것을 그대로 준다 — 한곳에 몰려 접속하면 모두가 모두에게 이 묶음을 보내므로
     * 바이트를 받는 사람마다 새로 만들지 않는다.
     */
    private static org.domi.furnace.server.net.io.PacketBundle pairingBundle(World world, EntityView b, Player shown) {
        var now = playerPairing(world, b);
        if (shown == null) return new org.domi.furnace.server.net.io.PacketBundle(now);
        var last = shown.pairingBundle;
        if (last != null && samePackets(last.packets(), now)) return last;
        return shown.pairingBundle = new org.domi.furnace.server.net.io.PacketBundle(now);
    }

    private static boolean samePackets(java.util.List<org.domi.furnace.server.net.protocol.Packet> a, java.util.List<org.domi.furnace.server.net.protocol.Packet> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            var x = a.get(i);
            var y = b.get(i);
            // 데이터·속성·장비는 바뀔 때마다 새로 만드는 공개 사본이라 같은 객체일 때만 같다. 자리와 머리 방향은 매번 새로 만드니 값으로 본다
            if (x != y && !((x instanceof SpawnEntity || x instanceof SetHeadRotation) && x.equals(y))) return false;
        }
        return true;
    }

    /**
     * 플러그인 ServerEntity.sendChanges(플레이어 대상, 대상의 주인 스레드): 이 region 에서 b 를 추적하는 관찰자마다 지금 바뀐 이동·회전을 보낸다
     * (매 틱 하는 broadcastMove 를 한 번 더 — 바닐라도 부르면 그만큼 더 보낸다).
     */
    public void sendPlayerChanges(Player b) {
        if (!isOwnerThread()) return;
        Shown v = new Shown(b, false);
        for (Player a : players.values()) {
            if (a == b) continue;
            PlayerTrack last = a.tracked().get(v.id);
            if (last == null) continue;
            List<org.domi.furnace.server.net.protocol.Packet> moves = new ArrayList<>(2);
            addMoves(v, last, moves);
            flushMoves(a, moves);
        }
    }

    /** pose 는 b 의 모습. */
    private void spawnPlayerFor(Player a, EntityView b, PlayerTrack.Pose pose) {
        Player shown = world.onlinePlayer(b.entityId());
        // Paper TrackedEntity.updatePlayer: PlayerTrackEntityEvent 가 취소되면 추적은 하되 스폰 묶음을 보내지 않는다
        if (shown == null || world.levelServices().gameEvents().playerTrackEntity(a, shown)) a.sendBundle(pairingBundle(world, b, shown));
        startTracking(a, b.entityId(), new PlayerTrack(pose, b.generation(), org.domi.furnace.server.entity.view.EntityViewRules.epochFor(a, b.uuid())));
        if (shown != null && shown.ownerRegion == this) shown.motion().velocityShown();
    }

    private static boolean within(Player a, EntityView b, double range) {
        double dx = a.x() - b.x();
        double dz = a.z() - b.z();
        return dx * dx + dz * dz <= range * range;
    }

    /** 모은 움직임을 보내고 다음에 모을 빈 목록을 준다(보낸 목록은 이벤트 루프가 읽으므로 다시 쓰지 않는다). */
    private static List<org.domi.furnace.server.net.protocol.Packet> flushMoves(Player a, List<org.domi.furnace.server.net.protocol.Packet> moves) {
        if (moves.isEmpty()) return moves;
        a.sendAll(moves);
        return new ArrayList<>();
    }

    /** 마지막에 보낸 값에서 바뀐 것이 있으면 움직임·머리 각도 패킷을 더하고 last 를 지금 값으로 고친다. */
    private static void addMoves(Shown s, PlayerTrack t, List<org.domi.furnace.server.net.protocol.Packet> out) {
        PlayerTrack.Pose last = t.sent;
        if (last == s.pose) return;
        t.sent = s.pose;
        if (last.at(s.view)) return;
        out.add(s.move(last));
        // 바닐라 ServerEntity.sendChanges: 머리 각도(256분할 내림 값)가 바뀌었을 때만 RotateHead 를 보낸다(이동만 했으면 보내지 않음)
        if (s.pose.head != last.head) out.add(s.turn());
    }

    private static org.domi.furnace.server.net.protocol.Packet movePacket(EntityView b, PlayerTrack.Pose last) {
        double ddx = b.x() - last.x, ddy = b.y() - last.y, ddz = b.z() - last.z;
        if (!fitsDelta(ddx) || !fitsDelta(ddy) || !fitsDelta(ddz)) {
            return new EntityPositionSync(b.entityId(), b.x(), b.y(), b.z(), 0.0, 0.0, 0.0, b.yaw(), b.pitch(), b.onGround());
        }
        if (ddx != 0 || ddy != 0 || ddz != 0) {
            short sdx = (short) Math.round(ddx * 4096);
            short sdy = (short) Math.round(ddy * 4096);
            short sdz = (short) Math.round(ddz * 4096);
            return new MoveEntityPosRot(b.entityId(), sdx, sdy, sdz, b.yaw(), b.pitch(), b.onGround());
        }
        return new MoveEntityRot(b.entityId(), b.yaw(), b.pitch(), b.onGround());
    }
}
