// 청크 컬럼: 차원 높이만큼의 섹션(오버월드 24개, y −64..319) + 하이트맵.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;

public final class ChunkColumn {

    public static final int SECTION_COUNT = 24;
    public static final int MIN_Y = -64;
    public static final int MAX_Y = MIN_Y + SECTION_COUNT * 16 - 1; // 319 — 블록 좌표 상한(포함)
    public static final int DEFAULT_BIOME_DIRECT_BITS = 7;
    private static final short UNSET_HEIGHT = Short.MIN_VALUE;

    /** 차원의 최저 블록 y 와 섹션 수(오버월드 -64/24, 네더·엔드 0/16). */
    private final int minY;
    private final int sectionCount;
    private final int heightmapBits;
    private final ChunkSection[] sections;
    // 높이맵 값은 바닥에서 센 칸 수(차원 높이는 4064 까지)라 short 에 든다
    // 높이맵 다섯(칸마다 256개, 값 = 첫 빈 y - minY, 0 = 바닥 아래 없음)을 배열 하나에 이어 둔다 — 청크마다 드는 배열 머리를 아낀다. {@link #heights()} 로만 읽고 쓴다.
    /** WORLD_SURFACE(!isAir, 항상 라이브). */
    private static final int SURFACE = 0;
    /** WORLD_SURFACE_WG 미러 — carve 완료 시 얼어붙음(WG_OCEAN_FLOOR 와 동일 패턴). */
    private static final int SURFACE_WG = 256;
    private static final int OCEAN_FLOOR = 2 * 256, WG_OCEAN_FLOOR = 3 * 256;
    /** vanilla MOTION_BLOCKING(blocksMotion || fluid) 전용, 항상 라이브. */
    private static final int MOTION_BLOCKING = 4 * 256;
    private static final int HEIGHTS = 5 * 256;
    /** 높이맵 값. null 이면 {@link #packedHeights} 에 압축돼 있다. */
    private short[] heights = new short[HEIGHTS];
    private byte[] packedHeights;
    private final java.util.Map<Long, org.domi.furnace.server.block.entity.BlockEntity> blockEntities = new java.util.HashMap<>();
    /** 월드젠(구조물 템플릿)이 만든 블록 엔티티 NBT — 키 = blockEntityKey(로컬 x,y,z). 저장/복원 연동 전 단계의 보관소. */
    private java.util.Map<Long, org.domi.furnace.server.net.io.nbt.NbtCompound> generatedBlockEntities;
    private boolean dirty;
    // 수정 카운터(단조 증가, 소유 스레드 전용). 비동기 직렬화가 "스냅샷 이후 청크가 바뀌었는가"를 dirty 플래그가 아니라
    // 이 값으로 판정한다 — dirty는 autosave가 clearDirty()로 내리므로 캐시 유효성과는 다른 의미다.
    private long modCount;
    // vanilla ChunkStatus: OCEAN_FLOOR_WG/WORLD_SURFACE_WG는 WORLDGEN_HEIGHTMAPS(EMPTY..SURFACE)에만 속하고
    // CARVERS 이후(FINAL_HEIGHTMAPS)에는 라이브 갱신 대상에서 제외된다 — carve 완료 시점의 값으로 얼어붙는다
    // (round12: OreFeature의 OCEAN_FLOOR_WG 게이트가 carve 이후 decoration 중 라이브로 계속 갱신되던 버그 수정).
    private boolean wgHeightmapsFrozen;
    private byte[] cachedSerializedBody;
    private int cachedBodyLooks;
    /** 엑스레이 막기의 이 청크 몫(이웃에게 줄 면·본문을 만든 조건). 켜진 적이 없으면 null. 주인 region 스레드가 만든다. */
    private AntiXrayColumn antiXray;
    // 지금 직렬화 중인 본문(현재 modCount 기준). 같은 버전을 동시에 요청한 플레이어들이 하나의 결과(같은 byte[])를 받아
    // 스냅샷·직렬화·공유 압축 프레임이 한 번씩만 돈다. touch() 가 비운다. 쓰기는 주인 region 스레드 전용이고, 직렬화 풀은 일을 시작할 때
    // 읽기만 한다(volatile — 자기 일이 아직 진행 표시인가 = 그 사이 청크가 안 바뀌었나, T-011). touch() 는 비어 있지 않을 때만 쓴다.
    private volatile java.util.concurrent.CompletableFuture<byte[]> inflightSerializedBody;
    // auto 전송이 이 청크를 보내려 했는데 본문이 준비 안 돼 미룬 횟수(보낼 때 0). 레드스톤처럼 매 틱 블록이 바뀌는 청크는 직렬화가 끝나
    // 캐시에 들어가도 보내기 직전에 다시 비워지므로, 이 값이 차면 그 자리에서 직렬화한다(World.chunkBodyReadyOrPrefetch). 주인 region 스레드 전용.
    private int bodyWaits;
    // auto 전송이 이 청크의 본문 직렬화를 "이웃 청크가 올라오는 중"이라 미룬 횟수(보낼 때 0, T-011). 이웃이 올라오면 가장자리 빛이 이 청크로
    // 번져 본문이 낡으므로 그 뒤에 직렬화한다. 이 값이 상한에 닿으면 더 미루지 않는다(World.chunkBodyReadyOrPrefetch). 주인 region 스레드 전용.
    private int lightWaits;
    // lightWaits 를 마지막으로 센 region 틱(틱당 한 번만 센다 — 여럿이 같은 청크를 기다려도 상한이 줄지 않게). 주인 region 스레드 전용.
    private long lightWaitTick = Long.MIN_VALUE;
    private long[] cachedMotionBlockingHeightmap;
    private long[] cachedWorldSurfaceHeightmap;
    private ChunkSnapshot cachedSnapshot;
    /**
     * 이번 로드를 나타내는 불투명 표시(NMS 청크 shim 정체성 캐시의 약한 키). 컬럼 자체를 내주면 플러그인이 쥘 때 내린 청크 전체가
     * 풀리지 않으므로 따로 둔다. 재생성은 옛 표시를 이어받는다(Paper regenerateChunk 는 같은 LevelChunk 에 써 넣는다).
     */
    private Object loadToken = new Object();

    /** 이번 로드의 불투명 표시(아무 스레드). */
    public Object loadToken() { return loadToken; }

    /** 재생성: 바꿔 넣을 새 컬럼이 옛 컬럼의 로드 표시를 이어받는다(설치 전, 주인 스레드). */
    void inheritLoadToken(ChunkColumn old) {
        loadToken = old.loadToken;
        viewHolder = old.viewHolder;   // 같은 shim(Paper regenerateChunk 는 같은 LevelChunk) — 공개도 이어 간다
        viewVersion = old.viewVersion;
        viewTouched = old.viewTouched || old.readView != null;
        // 거울(N2b-4)도 이어 간다 — 들여오지 않은 쓰기는 새 컬럼에 맞춘다. 내용 판 번호는 옛 것보다 크게(거울이 실체화한 Data 가 낡았음을 알게)
        mirrorHeld = old.mirrorHeld;
        mirrorPending = old.mirrorPending;
        old.mirrorPending = 0;   // 대기 수는 새 컬럼이 이어 센다
        importedUnsaved = old.importedUnsaved;
        modCount = Math.max(modCount, old.modCount) + 1;
    }

    // ------------------------------------------------------------------ 공개 스냅샷(N2b-3, 설계 3.6)
    // 다른 스레드(비동기·다른 region)가 NMS 청크 shim 을 기다리지 않고 읽도록 주인이 틱 끝에 내는 불변 사본. 내는 대상은 shim 이 붙어 있거나
    // 최근에 다른 스레드가 읽었거나 부탁한 청크뿐이다(Region.viewWatch). 바뀌지 않은 섹션은 앞 판을 그대로 쓴다.

    /** 지금 공개된 판(없으면 null). 쓰기는 주인 스레드, 읽기는 아무 스레드. */
    private volatile ChunkReadView readView;
    /** 붙은 LevelChunk shim(약한 참조). 아무 스레드가 CAS 로 붙인다. */
    private volatile java.lang.ref.WeakReference<Object> viewHolder;
    /** 마지막 공개 뒤 다른 스레드가 읽었다(읽는 쪽이 세우고 주인이 공개 때 내린다). */
    private volatile boolean viewTouched;
    /** 공개 부탁이 주인에게 가는 중(중복 작업 막기). 0/1, CAS. */
    private volatile int viewRequested;
    /** 주인 전용: 아무도 읽지 않고 붙은 shim 도 없이 지난 공개 횟수, 판 번호. */
    private int viewIdle;
    private long viewVersion;

    private static final java.lang.invoke.VarHandle VIEW_HOLDER, VIEW_REQUESTED;
    static {
        try {
            var l = java.lang.invoke.MethodHandles.lookup();
            VIEW_HOLDER = l.findVarHandle(ChunkColumn.class, "viewHolder", java.lang.ref.WeakReference.class);
            VIEW_REQUESTED = l.findVarHandle(ChunkColumn.class, "viewRequested", int.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** 공개된 판(아무 스레드, 없으면 null). 읽은 표시를 남긴다(그동안 공개가 이어진다). */
    public ChunkReadView readViewTouch() {
        ChunkReadView v = readView;
        if (v != null && !viewTouched) viewTouched = true;
        return v;
    }

    /** 공개된 판(표시 없이 — 시험·주인용). */
    public ChunkReadView readView() { return readView; }

    /** 붙은 shim(사라졌으면 null). 아무 스레드. */
    public Object viewHolder() {
        var r = viewHolder;
        return r == null ? null : r.get();
    }

    /** shim 을 붙인다 — 살아 있는 것이 이미 있으면 그것(먼저 붙은 쪽이 이긴다). 아무 스레드. */
    public Object attachViewHolder(Object shim) { return attachViewHolder(shim, null); }

    /** shim 과 그 거울(N2b-4, null 이면 없음)을 함께 붙인다 — 살아 있는 shim 이 이미 있으면 그것(먼저 붙은 쪽이 이긴다, 거울도 그쪽 것). 아무 스레드. */
    public Object attachViewHolder(Object shim, Object mirror) {
        java.util.Objects.requireNonNull(shim, "shim");
        while (true) {
            var cur = viewHolder;
            Object alive = cur == null ? null : cur.get();
            if (alive != null) return alive;
            if (VIEW_HOLDER.compareAndSet(this, cur, new ShimRef(shim, mirror))) {
                viewTouched = true;   // 주인이 받아 볼 때까지 지금 판을 버리지 않게
                return shim;
            }
        }
    }

    /**
     * 붙은 shim 의 약한 참조와 그 거울의 약한 참조(N2b-4). shim 과 거울은 서로를 강하게 쥐어 함께 사라진다 — 따로 두는 것은 서버가 shim 의 클래스(호환 계층)를
     * 모르고 거울을 형 없이 들어 훅({@link ChunkMirrorOps})으로만 부르기 위해서다.
     */
    private static final class ShimRef extends java.lang.ref.WeakReference<Object> {
        final java.lang.ref.WeakReference<Object> mirror;

        ShimRef(Object shim, Object mirror) {
            super(shim);
            this.mirror = mirror == null ? null : new java.lang.ref.WeakReference<>(mirror);
        }
    }

    // ------------------------------------------------------------------ 거울·들여오기(N2b-4, 설계 3.2·3.4)
    // 플러그인이 고친 NMS 청크 shim(거울)을 주인 region 스레드가 맞춤 지점마다 서버 청크로 들여온다. 대기 상태는 이 컬럼에 둔다(R8 — region 나누기·합치기·
    // 재생성 때 청크와 함께 간다). 들여오기는 표시를 보고 그때의 거울 상태로 서버를 맞추는 멱등 연산이다.

    /** 거울을 부르는 훅(다리가 꽂는다 — {@link #installMirrorOps}). 거울은 다리로만 붙으므로 거울이 있으면 꽂혀 있다. */
    private static volatile ChunkMirrorOps mirrorOps;

    /** 다리가 거울 훅을 꽂는다(처음 것이 이긴다 — 구현은 하나뿐이다). */
    public static void installMirrorOps(ChunkMirrorOps ops) {
        if (mirrorOps == null) mirrorOps = java.util.Objects.requireNonNull(ops, "ops");
    }

    private static ChunkMirrorOps ops() {
        ChunkMirrorOps o = mirrorOps;
        if (o == null) throw new IllegalStateException("a chunk mirror is attached but no mirror hook is installed");
        return o;
    }

    /** 들여오지 않은 거울 쓰기가 있다(0/1). 아무 스레드가 CAS 로 세우고(세운 쪽이 주인을 깨운다) 주인이 맞출 때 내린다. */
    private volatile int mirrorPending;
    /** 대기 동안 거울을 강하게 쥔다(R14 — 플러그인이 참조를 모두 놓아도 들여올 쓰기를 잃지 않게). 아무 스레드가 세우고 주인이 맞춘 뒤 내린다. */
    private volatile Object mirrorHeld;
    /** 주인 전용: 맞추는 중(거울이 다리로 서버에 쓰는 동안 다시 들어오지 않게). */
    private boolean mirrorSyncing;
    /** 주인 전용: 저장 표시 없이 들여왔거나 원시로 쓴 내용이 있고 그 뒤 저장되지 않았다(D3 — 이대로 내려가면 경고). */
    private boolean importedUnsaved;

    private static final java.lang.invoke.VarHandle MIRROR_PENDING;
    static {
        try {
            MIRROR_PENDING = java.lang.invoke.MethodHandles.lookup().findVarHandle(ChunkColumn.class, "mirrorPending", int.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** 붙은 거울(없거나 shim 이 사라졌으면 null, 대기 중이면 쥐고 있는 것). 아무 스레드. */
    public Object mirror() {
        var held = mirrorHeld;
        if (held != null) return held;
        return viewHolder instanceof ShimRef r && r.mirror != null ? r.mirror.get() : null;
    }

    /**
     * 아무 스레드: 거울에 들여오지 않은 쓰기가 생겼다. 이 로드에 붙은 거울이 아니면 false(그 쓰기는 월드에 닿지 않는다). 대기 표시를 처음 세운 호출만
     * {@code woke[0]} 이 참 — 그 호출자가 주인을 깨운다(대기 청크 수도 센다).
     */
    public boolean markMirrorPending(Object m, boolean[] woke) {
        var r = viewHolder;
        if (!(r instanceof ShimRef ref) || ref.mirror == null || ref.mirror.get() != m) return false;
        mirrorHeld = m;   // 대기 표시보다 먼저 — 주인이 표시를 보고 내리는 순서와 맞물린다(syncMirror)
        woke[0] = mirrorPending == 0 && MIRROR_PENDING.compareAndSet(this, 0, 1);
        if (woke[0]) mirrorHeld = m;   // 위 쓰기와 CAS 사이에 주인이 표시 0 을 보고 쥠을 내렸을 수 있다 — 세운 쪽이 다시 쥔다(PR #396 검토 R4)
        return true;
    }

    /** 대기 표시를 거둔다(부탁을 보내지 못했거나 내린 컬럼). 거뒀으면 true(부르는 쪽이 대기 청크 수를 줄인다). 아무 스레드. */
    public boolean dropMirrorPending() {
        boolean dropped = MIRROR_PENDING.compareAndSet(this, 1, 0);
        if (dropped) mirrorHeld = null;
        return dropped;
    }

    /** 들여오지 않은 거울 쓰기가 있는가(아무 스레드, volatile 하나). */
    public boolean mirrorPending() { return mirrorPending != 0; }

    /** 주인 전용: 저장 표시 없이 들여온 내용이 있는가(D3). */
    public boolean importedUnsaved() { return importedUnsaved; }

    /**
     * 주인 스레드: 거울을 맞춘다. force 면 대기 표시가 없어도 훑는다(틱 끝·저장·언로드 — 장벽이 못 본 필드·배열 대입을 잡는 정식 경로, 설계 3.3-1).
     * 대기 표시를 내리면 pendingChunks(월드의 대기 청크 수)를 하나 줄인다. 맞추는 중에 다시 불리면 아무것도 하지 않는다. 거울이 낸 예외는 그대로 던진다
     * (대기 표시는 내린 채 — 남은 쓰기는 다음 맞춤 지점의 훑기가 다시 본다).
     */
    public void syncMirror(boolean force, java.util.concurrent.atomic.AtomicInteger pendingChunks) {
        if (mirrorSyncing) return;
        var m = mirror();
        try {
            for (int round = 0; round < 4; round++) {   // 맞추는 동안 들어온 쓰기는 몇 번 더 — 그래도 남으면 다음 맞춤 지점에
                boolean pending = mirrorPending != 0;
                if (!pending && !(force && round == 0)) break;
                if (pending && MIRROR_PENDING.compareAndSet(this, 1, 0)) pendingChunks.decrementAndGet();
                if (m == null) break;
                mirrorSyncing = true;
                boolean left;
                try {
                    left = ops().sync(m);
                } finally {
                    mirrorSyncing = false;
                }
                if (!left && mirrorPending == 0) break;
            }
        } finally {
            if (mirrorPending == 0 && mirrorHeld != null) {
                mirrorHeld = null;
                if (mirrorPending != 0) mirrorHeld = m;   // 내린 사이 다른 스레드가 세웠다 — 다시 쥔다(세우는 쪽은 mirrorHeld 를 먼저 쓴다)
            }
        }
    }

    /** 주인 스레드: 틱 끝 공개 뒤 거울에 알린다(개수 필드·덧칠 새로 고침). */
    public void mirrorPublished() {
        var m = mirror();
        if (m != null) ops().published(m, readView);
    }

    /** 주인 스레드, 내리기 직전(맞춘 뒤): 거울을 떼어 낸다(남은 대기는 버린다 — 바닐라: 죽은 LevelChunk 에 쓴 것). */
    public void mirrorUnloaded(java.util.concurrent.atomic.AtomicInteger pendingChunks) {
        var m = mirror();
        if (MIRROR_PENDING.compareAndSet(this, 1, 0)) pendingChunks.decrementAndGet();
        mirrorHeld = null;
        if (m != null) ops().unloaded(m);
    }

    /**
     * 거울 들여오기 단일 입구(N2b-4, 설계 3.4 R9): 섹션 하나의 블록·바이옴·바닐라 개수를 그 값으로. 바닐라에 없는 경로라 바닐라가 하지 않는 일은 하지 않는다 —
     * <b>저장 표시·빛·하늘빛 원천·하이트맵 재계산·POI·블록 엔티티·패킷·이웃 갱신 없음</b>(블록을 바꾸면 하이트맵은 고정 모드로 들어가 낡은 값을 든다).
     * Furnace 전용 파생 캐시(직렬화 본문·스냅샷·하이트맵 캐시·비공기 수·무작위 틱 마스크·COW·빛 작업 얼림·공개 스냅샷 재사용)는 ownSection·섹션 판 올림·
     * touch 가 맞춘다(필드 전수 시험 ChunkFieldCensusTest). 디스크 로드 경로(loadSectionIndexed — 저장 표시·하이트맵 UNSET)는 쓰지 않는다.
     * null 인 구성 요소는 그대로. counts 가 null 이면 바닐라 개수도 그대로다(바닐라는 컨테이너 데이터를 갈아도 다시 세지 않는다). 주인 스레드.
     */
    public void importSection(int index, int[] states, int[] biomes, int[] counts) {
        if (states != null && states.length != 4096) throw new IllegalArgumentException("there must be 4096 block cells: " + states.length);
        if (biomes != null && biomes.length != 64) throw new IllegalArgumentException("there must be 64 biome cells: " + biomes.length);
        if (counts != null && counts.length != 3) throw new IllegalArgumentException("there must be three counts: " + counts.length);
        if (states == null && biomes == null && counts == null) return;
        // 바닐라 하이트맵은 섹션을 갈아도 낡은 값을 든다 — 블록·개수(nonEmpty 0 섹션은 바닐라 하이트맵 갱신이 공기로 훑는다)를 바꾸기 전에 고정
        if (states != null || counts != null) fixHeightmaps();
        ChunkSection s = ownSection(index);
        if (states != null && customBlocks != null) {
            for (int k : customBlocks.keySet().toArray(new Integer[0])) {
                if ((k >>> 12) == index && s.blockAt(k & 4095) != states[k & 4095]) removeCustomBlock(k);
            }
        }
        if (states != null) {
            int[] keep = counts != null ? counts : s.vanillaCounts();   // 모르면 바꾸기 전 블록에서 세 둔다(바닐라 필드는 옛 블록의 값)
            s.replaceBlocks(states, 0);
            s.setVanillaCounts(keep[0], keep[1], keep[2]);
        } else if (counts != null) {
            s.setVanillaCounts(counts[0], counts[1], counts[2]);
        }
        if (biomes != null) s.replaceBiomes(biomes, 0);
        if (states != null || biomes != null) importedUnsaved = true;
        touch();
    }

    /** 다른 스레드: 주인에게 공개를 부탁해야 하는가(처음 부탁한 스레드만 true — 그 스레드가 작업을 보낸다). */
    public boolean claimViewRequest() {
        viewTouched = true;
        return viewRequested == 0 && VIEW_REQUESTED.compareAndSet(this, 0, 1);
    }

    /** 부탁 작업을 보내지 못했다(내린 월드) — 표시를 내려 다음 부탁이 다시 보낼 수 있게. */
    public void publishRequestFailed() { viewRequested = 0; }

    /**
     * 주인 스레드: 공개를 이어 갈지 정하고(붙은 shim 이 살아 있거나, 최근 keepTicks 번의 공개 안에 누가 읽었거나 부탁했으면 이어 간다) 이어 가면
     * 지금 판을 낸다(바뀐 것이 없으면 같은 판). 그만두면 판을 거두고 false.
     */
    boolean refreshReadView(int chunkX, int chunkZ, int keepTicks) {
        boolean wanted = viewHolder() != null || viewRequested != 0;
        if (viewTouched) {
            viewTouched = false;
            viewIdle = 0;
            wanted = true;
        } else if (!wanted && ++viewIdle < keepTicks) {
            wanted = true;
        }
        if (!wanted) {
            readView = null;
            viewIdle = 0;
            // 거둔 뒤 다시 본다: 다른 스레드가 방금 shim 을 붙이고 공개본이 있다고 본 뒤라면(volatile 순서상 둘 중 하나는 상대를 본다) 거두지 않는다(R16)
            if (viewHolder() == null && viewRequested == 0) return false;
        }
        publishReadView(chunkX, chunkZ);
        return true;
    }

    /** 주인 스레드: 지금 판을 낸다(바뀐 것이 없으면 앞 판 그대로). 부탁 표시를 내린다. */
    ChunkReadView publishReadView(int chunkX, int chunkZ) {
        viewRequested = 0;
        ChunkReadView v = buildReadView(chunkX, chunkZ);
        readView = v;
        return v;
    }

    /** 주인 스레드: 지금 내용의 사본. 공개하지 않으므로(지켜보기·판 이어 내기 없음) 플러그인이 한 번 뜨는 청크 사본에 쓴다. 공개된 판이 있으면 안 바뀐 섹션은 나눠 쓴다. */
    ChunkReadView buildReadView(int chunkX, int chunkZ) {
        ChunkReadView prev = readView;
        ChunkSection[] secs = sections;
        org.domi.furnace.server.light.ChunkLight cl = light;
        if (prev != null && prev.modCount == modCount && prev.loadToken() == loadToken && prev.sectionCount() == secs.length && prev.sameLight(cl)) {
            boolean same = true;
            for (int i = 0; i < secs.length && same; i++) same = prev.section(i).reusableFor(secs[i]);
            if (same) return prev;
        }
        ChunkReadView.SectionView[] out = new ChunkReadView.SectionView[secs.length];
        for (int i = 0; i < secs.length; i++) {
            ChunkReadView.SectionView old = prev == null || i >= prev.sectionCount() ? null : prev.section(i);
            out[i] = old != null && old.reusableFor(secs[i]) ? old : new ChunkReadView.SectionView(secs[i]);
        }
        int[][] heights = fixedHeights != null ? copyFixed(fixedHeights) : currentHeights();
        long[] bePos = blockEntityPositions(chunkX, chunkZ);
        // 빛(T-205): 층을 복사하지 않고 넘긴다 — 넘긴 층은 ChunkLight 가 다음 쓰기 때 복사한다(쓰기 시 복사). 빛 작업 묶음(T-064)이 도는 동안에도
        // 보이는 층은 아무도 고치지 않으므로 지금 값이 그대로 한 순간의 값이다
        byte[][] skyLayers = null, blockLayers = null;
        if (cl != null) {
            skyLayers = new byte[cl.sections][];
            blockLayers = new byte[cl.sections][];
            cl.shareLayersWithView(skyLayers, blockLayers);
        }
        return new ChunkReadView(loadToken, ++viewVersion, minY, out, heights, bePos, modCount,
                cl != null && cl.lightEnabled, skyLayers, blockLayers, inhabitedTime);
    }

    /** 블록 엔티티 칸(바닐라 getBlockEntitiesPos, BlockPos.asLong 꼴). 주인 스레드. */
    public long[] blockEntityPositions(int chunkX, int chunkZ) {
        java.util.ArrayList<Long> be = new java.util.ArrayList<>(blockEntities.keySet());
        if (hasCustomBlocks()) be.removeIf(k -> blockEntities.get(k) instanceof org.domi.furnace.server.block.entity.CustomBlockEntity);   // 바닐라로는 블록 엔티티가 없는 블록
        if (generatedBlockEntities != null) {
            for (long k : generatedBlockEntities.keySet()) {
                int lx = (int) (k >> 38) & 15, lz = (int) (k >> 12) & 15, y = (int) (k << 52 >> 52);
                long w = ChunkReadView.packPos((chunkX << 4) + lx, y, (chunkZ << 4) + lz);
                if (!blockEntities.containsKey(w)) be.add(w);
            }
        }
        long[] out = new long[be.size()];
        for (int i = 0; i < out.length; i++) out[i] = be.get(i);
        return out;
    }

    public ChunkColumn(int biomeId) {
        this(MIN_Y, SECTION_COUNT);
        for (int i = 0; i < sectionCount; i++) {
            sections[i] = new ChunkSection();
            sections[i].attach(this, i);
            sections[i].fillBiome(biomeId);
        }
        unsetHeights(OCEAN_FLOOR);
        unsetHeights(WG_OCEAN_FLOOR);
        unsetHeights(MOTION_BLOCKING);
    }

    public ChunkColumn(int biomeId, int directBits, int biomeDirectBits) {
        this(biomeId, directBits, biomeDirectBits, MIN_Y, SECTION_COUNT);
    }

    public ChunkColumn(int biomeId, int directBits, int biomeDirectBits, int minY, int sectionCount) {
        this(minY, sectionCount);
        for (int i = 0; i < sectionCount; i++) {
            sections[i] = new ChunkSection(directBits, biomeDirectBits);
            sections[i].attach(this, i);
            sections[i].fillBiome(biomeId);
        }
        unsetHeights(OCEAN_FLOOR);
        unsetHeights(WG_OCEAN_FLOOR);
        unsetHeights(MOTION_BLOCKING);
    }

    private ChunkColumn(int minY, int sectionCount) {
        this.minY = minY;
        this.sectionCount = sectionCount;
        this.heightmapBits = 32 - Integer.numberOfLeadingZeros(sectionCount * 16);   // ceil(log2(height + 1))
        this.sections = new ChunkSection[sectionCount];
        this.randomTickMask = allSectionsMask(sectionCount);
        this.tickCells = new long[Math.min(sectionCount, 64)];
    }

    public int minY() { return minY; }

    public int sectionCount() { return sectionCount; }

    /** 블록 좌표 상한(포함). */
    public int maxY() { return minY + sectionCount * 16 - 1; }

    /**
     * 독립된 상태를 가진 깊은 복사본(ChunkPipeline pristine 캐시용 — CARVERS 상태를 캐시해두고 매 요청마다
     * 이 메서드로 복사해서 쓴다, decoration이 원본을 변형하지 않도록). 클래스 필드 전수 포함 —
     * sections(블록+바이옴), heightmap 5종, freeze 플래그, blockEntities, dirty. cached* 필드는 이 시점에
     * 항상 null이므로(decoration 전에는 조회된 적 없음) 복사하지 않고 null로 둔다(최초 조회 시 재계산, 기존과 동일 동작).
     */
    public ChunkColumn copy() {
        ChunkColumn c = new ChunkColumn(minY, sectionCount);
        for (int i = 0; i < sectionCount; i++) (c.sections[i] = sections[i].copy()).attach(c, i);
        System.arraycopy(tickCells, 0, c.tickCells, 0, tickCells.length);
        c.tickCellsKnown = tickCellsKnown;
        copyHeightsTo(c);
        copyBlockEntitiesTo(c);
        c.dirty = dirty;
        c.wgHeightmapsFrozen = wgHeightmapsFrozen;
        c.fixedHeights = copyFixed(fixedHeights);
        c.structures = structures;
        c.customBlocks = customBlocks == null ? null : new java.util.HashMap<>(customBlocks);
        copyGenerationMarksTo(c);
        return c;
    }

    /** 쓰기 시 복사 사본: 섹션은 원본과 같이 쓰다가 처음 쓸 때 그 섹션만 복사한다(블록 쪽 feature 배치용, 사본이 사는 동안 원본을 바꾸지 않는다는 전제). */
    public ChunkColumn cowCopy() {
        ChunkColumn c = new ChunkColumn(minY, sectionCount);
        System.arraycopy(sections, 0, c.sections, 0, sectionCount);
        c.sharedSections = new boolean[sectionCount];
        java.util.Arrays.fill(c.sharedSections, true);
        c.randomTickMask = allSectionsMask(sectionCount);   // 공유 구역의 주인은 원본 컬럼이라 이쪽 비트는 켜 둔다(켜진 비트는 훑어 볼 뿐 결과가 같다). 복사해 가지면 그때 맞춘다
        copyHeightsTo(c);
        copyBlockEntitiesTo(c);
        c.dirty = dirty;
        c.wgHeightmapsFrozen = wgHeightmapsFrozen;
        c.fixedHeights = copyFixed(fixedHeights);
        c.structures = structures;
        c.customBlocks = customBlocks == null ? null : new java.util.HashMap<>(customBlocks);
        copyGenerationMarksTo(c);
        return c;
    }

    /** 사본에 블록 엔티티를 얕게 넣는다. 사용자 블록의 것은 뺀다 — 사본의 칸을 바꾸면 표시와 함께 진짜 블록 엔티티가 빠진 것으로 표시된다. */
    private void copyBlockEntitiesTo(ChunkColumn c) {
        c.blockEntities.putAll(blockEntities);
        if (hasCustomBlocks()) c.blockEntities.values().removeIf(be -> be instanceof org.domi.furnace.server.block.entity.CustomBlockEntity);
    }

    /** cowCopy 의 아직 공유 중인 섹션 표시(보통 null). */
    private boolean[] sharedSections;

    private ChunkSection ownSection(int i) {
        if (sharedSections != null && sharedSections[i]) {
            replaceSection(i, sections[i].copy());
            sharedSections[i] = false;
        } else if (sections[i].lightFrozen()) {
            replaceSection(i, sections[i].copy());   // 빛 작업이 옛 객체를 읽는 중 — 복사본에 쓴다(복사본은 얼지 않았다)
        }
        return sections[i];
    }

    /** 자리 i 의 구역 객체를 그 사본 fresh 로 갈아 끼운다(무작위 틱 마스크 주인도 옮긴다, T-053). 블록이 같으므로 덩어리 비트는 그대로 쓴다. */
    private void replaceSection(int i, ChunkSection fresh) {
        long cells = tickCellsKnown;
        sections[i].detach(this);
        sections[i] = fresh;
        fresh.attach(this, i);
        tickCellsKnown = cells;
    }

    // ------------------------------------------------------------------ 무작위 틱 구역 마스크(T-053)
    // 비트 i(구역 0..63) 가 꺼져 있으면 그 구역은 무작위 틱 받는 칸이 없다(구역의 센 값 = 0). 켜진 비트는 "있을 수도"(센 값 > 0, 모름 -1,
    // 또는 cowCopy 공유 구역) — 그 구역은 지금처럼 isRandomlyTicking 으로 확인한다. 비트는 구역 자신의 쓰기 메서드가 고치므로
    // sections() 배열을 받아 구역에 직접 쓰는 바깥 경로도 빠지지 않는다. 64 이상 구역(높이 1024 넘는 데이터 팩 차원)은 비트 없이 늘 확인한다.
    // 주인 스레드 전용(구역 쓰기와 같은 스레드).
    private long randomTickMask;

    /** 구역 0..n-1 비트(64 이상은 비트 없음). */
    private static long allSectionsMask(int n) { return n >= 64 ? -1L : (1L << n) - 1; }

    void sectionTickingChanged(int i, boolean maybeTicking) {
        if (i >= 64) return;
        if (maybeTicking) randomTickMask |= 1L << i;
        else randomTickMask &= ~(1L << i);
    }

    /** 시험·단언용: 지금 마스크. */
    public long randomTickMask() { return randomTickMask; }

    /**
     * from(포함) 이상에서 무작위 틱 받을 수도 있는 첫 구역 번호, 없으면 sectionCount. 마스크를 부를 때마다 새로 읽는다 — 앞 구역의
     * 무작위 틱이 뒤 구역에 블록을 놓으면(사탕수수가 위 구역으로 자람) 그 구역도 같은 틱에 돈다(바닐라 tickChunk 가 구역마다 그 자리에서 확인하듯).
     */
    public int nextRandomTickingSection(int from) {
        if (from < 64) {
            long m = randomTickMask & (-1L << from);
            if (m != 0) return Long.numberOfTrailingZeros(m);
            from = 64;
        }
        return Math.min(from, sectionCount);
    }

    /**
     * 구역마다 4×4×4 덩어리 64개의 비트: 꺼져 있으면 그 덩어리에 무작위 틱 받는 칸(용암 포함)이 없다. 무작위 틱은 구역마다 아무 칸이나 뽑아 보는데
     * 거의 모두 틱 받지 않는 칸이라, 그 칸을 읽으러 가는 것(청크마다 다른 메모리)이 흩어진 region 틱에서 가장 큰 몫이었다.
     * {@link #tickCellsKnown} 비트가 켜진 구역만 맞다 — 구역을 통째로 바꾸면 모름이 되고, 칸 쓰기는 비트를 켜기만 한다(지운 자리는 켜진 채 = 읽어 볼 뿐).
     * 아는 구역은 센 값도 정해져 있다(둘 다 countsUnknown·attach 가 버리고 recount 가 정한다). 주인 스레드 전용.
     */
    private final long[] tickCells;
    private long tickCellsKnown;

    void sectionTickCells(int i, long cells) {
        if (i >= tickCells.length) return;
        tickCells[i] = cells;
        tickCellsKnown |= 1L << i;
    }

    void sectionTickCell(int i, long cell) { if (i < tickCells.length) tickCells[i] |= cell; }

    void sectionTickCellsUnknown(int i) { if (i < tickCells.length) tickCellsKnown &= ~(1L << i); }

    /** 구역 i 의 덩어리 비트를 아는가 — 알면 {@link #randomTickMask} 비트가 켜진 구역은 무작위 틱 대상이다(구역에 물을 것 없다). */
    public boolean randomTickCellsKnown(int i) { return i < tickCells.length && (tickCellsKnown & 1L << i) != 0; }

    /** 구역 i 의 무작위 틱 받는 칸이 있을 수 있는 4×4×4 덩어리 비트(y, z, x 순으로 두 비트씩). 모르면 구역을 훑어 정하고, 정할 수 없으면 모두 켠 값. */
    public long randomTickCells(int i) {
        if (randomTickCellsKnown(i)) return tickCells[i];
        if (i >= tickCells.length) return -1L;
        Long cells = sections[i].tickCells(this);
        if (cells == null) return -1L;
        sectionTickCells(i, cells);
        return cells;
    }

    /** 단언용(-ea): 꺼진 비트의 구역은 모두 이 컬럼이 주인이고 센 값이 0 이다(마스크를 구역 센 값에서 다시 만든 것과 어긋나지 않음). */
    public boolean randomTickMaskCovers() {
        int n = Math.min(sectionCount, 64);
        for (int i = 0; i < n; i++) {
            if ((randomTickMask & (1L << i)) != 0) continue;
            if (sharedSections != null && sharedSections[i]) return false;
            if (!sections[i].knownNotTicking(this)) return false;
        }
        return true;
    }

    /**
     * 빛 작업(T-064)에 넘길 블록 읽기 사본: 지금 구역 객체들을 그대로 넘기고 얼린다. 이후 이 컬럼의 블록 쓰기는 그 구역을 복사해서 하므로
     * 넘긴 객체는 {@link LightBlocks#thaw} 까지 바뀌지 않는다(다른 스레드에서 잠금 없이 읽어도 된다). 주인 스레드에서.
     * 바이옴 쓰기는 얼린 객체에도 그 자리에서 할 수 있다 — 빛 작업은 바이옴을 읽지 않는다.
     */
    public LightBlocks freezeForLight() {
        ChunkSection[] secs = sections.clone();
        for (ChunkSection cs : secs) cs.freezeLight();
        return new LightBlocks(secs, minY);
    }

    /** 얼린 구역 묶음 — 빛 스레드가 읽는다. 월드 높이 안 좌표만 받는다. */
    public static final class LightBlocks implements org.domi.furnace.server.light.LevelLight.StateReader {
        private final ChunkSection[] secs;
        private final int minY;

        LightBlocks(ChunkSection[] secs, int minY) {
            this.secs = secs;
            this.minY = minY;
        }

        @Override public int state(int x, int y, int z) {
            int local = y - minY;
            return secs[local >> 4].getBlock(x & 15, local & 15, z & 15);
        }

        @Override public int uniformSectionState(int sectionY) {
            int i = sectionY - (minY >> 4);
            return i < 0 || i >= secs.length ? -1 : secs[i].uniformBlock();
        }

        @Override public boolean sectionMayEmit(int sectionY) {
            int i = sectionY - (minY >> 4);
            return i < 0 || i >= secs.length || secs[i].maybeHasBlock(org.domi.furnace.server.light.LightTables.EMITS);
        }

        @Override public boolean sectionHasOnlyAir(int chunkX, int sectionY, int chunkZ) {
            int i = sectionY - (minY >> 4);
            return i < 0 || i >= secs.length || secs[i].onlyAirExact();   // 월드 높이 밖 구역은 없다(void_air) — computeSources 는 묻지 않는다
        }

        /** 빛 계산이 끝났다 — 넘긴 객체를 녹인다(다른 계산이 얼리지 않았고 아직 컬럼에 남아 있으면 다시 그 자리에서 고칠 수 있다). 한 번만, 아무 스레드. */
        public void thaw() { for (ChunkSection cs : secs) cs.thawLight(); }
    }

    private void ownAllSections() {
        if (sharedSections != null) for (int i = 0; i < sectionCount; i++) ownSection(i);
    }

    /** 구역 배열 원본. 원소를 읽고 구역에 쓰는 것은 되지만 원소 대입은 금지 — 교체는 replaceSection 만(무작위 틱 마스크 주인, T-053). */
    public ChunkSection[] sections() {
        ownAllSections();
        return sections;
    }

    /** 읽기 전용(공유 섹션을 복사하지 않음): 구역 높이 sy(월드 y >> 4)의 공기 아닌 칸 비트(y*256+z*16+x), 공기뿐이면 null. 폭발 계산용, 주인 스레드. */
    public long[] nonAirBits(int sy) { return sections[sy - (minY >> 4)].nonAirBits(); }

    /** 그 구역(월드 y >> 4)의 바뀜 표 — 구역 객체가 갈리거나 블록이 바뀌면 달라진다. 주인 스레드. */
    public long sectionStamp(int sy) {
        ChunkSection s = sections[sy - (minY >> 4)];
        return (long) System.identityHashCode(s) << 32 | s.version() & 0xFFFFFFFFL;
    }

    /** 읽기 전용(공유 섹션을 복사하지 않음): 그 구역(0 = 맨 아래)의 모든 칸이 한 상태면 그 상태, 아니면 -1. */
    public int sectionUniformBlock(int sectionIndex) { return sections[sectionIndex].uniformBlock(); }

    /** 읽기 전용(공유 섹션을 복사하지 않음): 그 구역(0 = 맨 아래)이 공기뿐인가 — scratch 가 열려 있어도 정확하다(빛 원천 계산용). */
    public boolean sectionOnlyAirExact(int sectionIndex) { return sections[sectionIndex].onlyAirExact(); }

    /** 읽기 전용: 그 구역에 조건을 만족하는 상태가 있을 수도 있는가(바닐라 maybeHas — 팔레트만 본다). false 면 확실히 없다. */
    public boolean sectionMaybeHas(int sectionIndex, java.util.function.IntPredicate p) { return sections[sectionIndex].maybeHasBlock(p); }

    public int[] sectionBlocks(int sectionIndex) {
        return ownSection(sectionIndex).openScratch();
    }

    // key = ((x&0x3FFFFFF)<<38) | ((z&0x3FFFFFF)<<12) | (y&0xFFF) — Types.writeBlockPos와 동형(자체 인코딩, 프로토콜과 무관)
    public void putGeneratedBlockEntity(int x, int y, int z, org.domi.furnace.server.net.io.nbt.NbtCompound nbt) {
        if (generatedBlockEntities == null) generatedBlockEntities = new java.util.HashMap<>();
        generatedBlockEntities.put(blockEntityKey(x, y, z), nbt);
    }

    // 바닐라 ChunkAccess.markPosForPostprocessing — 청크가 FULL이 될 때 neighbour shape 갱신을 받을 칸(로컬 x,z + 월드 y).
    private PosMarks postProcessMarks;

    public void markPosForPostprocessing(int lx, int y, int lz) {
        if (postProcessMarks == null) postProcessMarks = new PosMarks();
        postProcessMarks.add(lx, y, lz);
    }

    /** 표시된 칸 {lx, y, lz} 목록(표시 순서). */
    public java.util.List<int[]> postProcessMarks() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        if (postProcessMarks != null) {
            for (int i = 0; i < postProcessMarks.size(); i++) out.add(postProcessMarks.get(i));
        }
        return out;
    }

    public void clearPostProcessMarks() { postProcessMarks = null; }

    /** 한동안 안 쓸 생성 중 청크: 후처리 표시의 찾기 표를 놓는다. */
    public void compactMarks() { if (postProcessMarks != null) postProcessMarks.compact(); }

    // 바닐라 ProtoChunk 의 유체 예약 틱(ProtoChunkTicks — 칸·종류로 중복 없이, 예약 순서). 생성 중에는 지연을 0 으로 저장한다
    // (ProtoChunkTicks.schedule 이 SavedTick(…, 0, 우선순위) 로 바꾼다). /place 같은 실제 월드 격자에서는 지연을 그대로 둔다.
    // 키 = 종류 << 48 | lx << 40 | lz << 32 | y, 값 = 지연.
    private java.util.LinkedHashMap<Long, Integer> generatedFluidTicks;

    /** 생성 중 유체 예약 틱(로컬 x, z + 월드 y, 종류 = Fluids.T_*). 같은 칸·종류가 이미 있으면 무시한다. */
    public void scheduleGeneratedFluidTick(int lx, int y, int lz, int fluidType, int delay) {
        if (generatedFluidTicks == null) generatedFluidTicks = new java.util.LinkedHashMap<>();
        generatedFluidTicks.putIfAbsent(((long) fluidType << 48) | ((long) lx << 40) | ((long) lz << 32) | (y & 0xFFFFFFFFL), delay);
    }

    /** 생성 중 유체 예약 틱 {lx, y, lz, 종류, 지연} 목록(예약 순서). */
    public java.util.List<int[]> generatedFluidTicks() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        if (generatedFluidTicks != null) {
            for (var e : generatedFluidTicks.entrySet()) {
                long k = e.getKey();
                out.add(new int[]{(int) (k >> 40) & 0xFF, (int) k, (int) (k >> 32) & 0xFF, (int) (k >> 48) & 0xFF, e.getValue()});
            }
        }
        return out;
    }

    public void clearGeneratedFluidTicks() { generatedFluidTicks = null; }

    // 바닐라 ProtoChunk 의 블록 예약 틱 — 생성 중 updateShape 가 예약한 나뭇잎(거리 다시 재기)·떨어지는 블록. 키는 유체 틱과 같은 칸 배치, 값 = 예약할 때의 상태.
    private java.util.LinkedHashMap<Long, Integer> generatedBlockTicks;

    /** 생성 중 블록 예약 틱(로컬 x, z + 월드 y). 바닐라처럼 돌 때 블록 종류가 바뀌었으면 아무 일도 없으므로 칸마다 마지막 상태만 남긴다. */
    public void scheduleGeneratedBlockTick(int lx, int y, int lz, int state) {
        if (generatedBlockTicks == null) generatedBlockTicks = new java.util.LinkedHashMap<>();
        generatedBlockTicks.put(((long) lx << 40) | ((long) lz << 32) | (y & 0xFFFFFFFFL), state);
    }

    /** 생성 중 블록 예약 틱 {lx, y, lz, 상태} 목록(예약 순서). */
    public java.util.List<int[]> generatedBlockTicks() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        if (generatedBlockTicks != null) {
            generatedBlockTicks.forEach((k, s) -> out.add(new int[] {(int) (k >> 40) & 0xFF, (int) (long) k, (int) (k >> 32) & 0xFF, s}));
        }
        return out;
    }

    public void clearGeneratedBlockTicks() { generatedBlockTicks = null; }

    /** 복사본에 후처리 표시·생성 유체 틱을 함께 넘긴다(노이즈·카버 단계 표시가 pristine 복사에서 빠지지 않게). */
    private void copyGenerationMarksTo(ChunkColumn c) {
        if (postProcessMarks != null) c.postProcessMarks = new PosMarks(postProcessMarks);
        if (generatedFluidTicks != null) c.generatedFluidTicks = new java.util.LinkedHashMap<>(generatedFluidTicks);
        if (generatedBlockTicks != null) c.generatedBlockTicks = new java.util.LinkedHashMap<>(generatedBlockTicks);
    }

    // 월드젠 중 구조물 등이 스폰한 엔티티(NBT: id, Pos, Rotation …) — 청크 로드/저장 쪽에서 소비한다.
    private java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> generatedEntities;

    private boolean freshlyGenerated;
    /** 이번에 생성기가 만든 청크(저장된 것을 읽지 않았다) — 설치 때 ChunkLoadEvent 의 isNewChunk 로 한 번 읽고 내린다. */
    private boolean newlyCreated;
    /** 새 청크라 ChunkPopulateEvent 가 아직 안 불렸다(엔티티까지 불러와지면 부르고 내린다). */
    private boolean populateEventPending;

    public boolean populateEventPending() { return populateEventPending; }

    public void populateEventPending(boolean v) { this.populateEventPending = v; }

    public boolean newlyCreated() { return newlyCreated; }

    public void newlyCreated(boolean v) { this.newlyCreated = v; }


    /** 방금 생성기로 만든 청크(디스크에서 읽은 것이 아님) — 올릴 때 한 번 동물을 놓는다(NaturalSpawner.spawnMobsForChunkGeneration). */
    public boolean freshlyGenerated() { return freshlyGenerated; }

    public void freshlyGenerated(boolean v) { this.freshlyGenerated = v; }

    /** 동물을 놓을 때 쓸 레벨 난수(바닐라 WorldGenRegion.getRandom — 시드와 청크로 정해진다). 없으면 null. */
    private org.domi.furnace.server.block.RandomSource spawnRandom;

    /** 생성기가 동물을 놓을 청크로 표시한다. */
    public void spawnsOriginalMobs(org.domi.furnace.server.block.RandomSource levelRandom) {
        this.freshlyGenerated = true;
        this.spawnRandom = levelRandom;
    }

    /** 표시된 레벨 난수를 꺼내고 지운다. */
    public org.domi.furnace.server.block.RandomSource takeSpawnRandom() {
        var r = spawnRandom;
        spawnRandom = null;
        return r;
    }

    private boolean lightPrecomputed;

    /** 빛을 생성 스레드에서 미리 계산해 뒀다(이웃과 가장자리만 맞추면 된다). */
    public boolean lightPrecomputed() { return lightPrecomputed; }

    public void lightPrecomputed(boolean v) { this.lightPrecomputed = v; }

    private boolean lightStored;

    /** 빛을 디스크에서 읽었다(T-012 — 다시 계산하지 않음). 올릴 때 하늘빛 원천만 세고 이웃과 가장자리를 맞춘다. 설치 뒤에는 false. */
    public boolean lightStored() { return lightStored; }

    public void lightStored(boolean v) { this.lightStored = v; }

    private long lightStaleSeq;

    /**
     * 저장 빛을 믿지 않는다는 표시(LightStaleChunks) 때문에 빛을 다시 계산했다 — 그 표시 번호. 다음 저장이 디스크에 써지면 표시를 지운다
     * (World.saveChunkAsync). 0 이면 지울 표시가 없다.
     */
    public long lightStaleSeq() { return lightStaleSeq; }

    public void lightStaleSeq(long v) { this.lightStaleSeq = v; }

    // 떠난 청크를 미리 저장하며(Region.saveIdleChunk) 덮은 앞의 저장본. 내릴 때 플러그인이 저장을 막으면 되돌린다. 보통 저장이 지나가면 버린다.
    private World.IdleSaveUndo idleUndo;
    /** 플레이어가 만진 청크를 다시 미리 저장할 수 있는 때(System.nanoTime, 0 = 아직 없음 — Region.saveTouchedChunks). */
    long touchSaveAfter;

    World.IdleSaveUndo idleUndo() { return idleUndo; }

    void idleUndo(World.IdleSaveUndo v) { idleUndo = v; }

    public void addGeneratedEntity(org.domi.furnace.server.net.io.nbt.NbtCompound nbt) {
        if (generatedEntities == null) generatedEntities = new java.util.ArrayList<>();
        generatedEntities.add(nbt);
    }

    /** 월드젠 엔티티 목록을 비운다(저장 대상으로 표시는 부르는 쪽 — addWorldGenChunkEntities 가 markDirty). */
    public void clearGeneratedEntities() { generatedEntities = null; touch(); }

    public java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> generatedEntities() {
        return generatedEntities == null ? java.util.List.of() : generatedEntities;
    }

    public org.domi.furnace.server.net.io.nbt.NbtCompound generatedBlockEntity(int x, int y, int z) {
        return generatedBlockEntities == null ? null : generatedBlockEntities.get(blockEntityKey(x, y, z));
    }

    public java.util.Map<Long, org.domi.furnace.server.net.io.nbt.NbtCompound> generatedBlockEntities() {
        return generatedBlockEntities == null ? java.util.Map.of() : generatedBlockEntities;
    }

    private static long blockEntityKey(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    public ChestBlockEntity chestAt(int x, int y, int z) {
        var be = blockEntities.get(blockEntityKey(x, y, z));
        if (be == null && generatedBlockEntities != null) return adoptGeneratedChest(x, y, z);
        return be instanceof ChestBlockEntity c ? c : null;
    }

    /** 월드젠이 남긴 상자 NBT 를 처음 쓸 때 상자 블록 엔티티로 바꾼다. */
    private ChestBlockEntity adoptGeneratedChest(int x, int y, int z) {
        long local = blockEntityKey(x & 15, y, z & 15);
        org.domi.furnace.server.net.io.nbt.NbtCompound nbt = generatedBlockEntities.get(local);
        if (nbt == null) return null;
        Object id = nbt.tags().get("id");
        if (!"minecraft:chest".equals(id) && !"minecraft:trapped_chest".equals(id)) return null;
        ChestBlockEntity c = ChestBlockEntity.empty((String) id, x, y, z);
        // 다른 용기의 디스크 읽기와 같이: 아이템·전리품 표·이름·잠금·컴포넌트·영속 데이터(구조물 템플릿, 생성 중 플러그인이 채운 상자)
        c.load(nbt);
        c.readBukkitValues(nbt);
        c.loadComponents(nbt);
        generatedBlockEntities.remove(local);
        blockEntities.put(blockEntityKey(x, y, z), c);
        touch();
        return c;
    }

    public void putChest(ChestBlockEntity chest) { putBlockEntity(chest); }

    /** 구역 y 별 게임 이벤트 리스너(바닐라 LevelChunk.gameEventListenerRegistrySections). 저장하지 않는다. */
    private java.util.Map<Integer, org.domi.furnace.server.world.gameevent.GameEventListenerRegistry> listenerRegistries;

    /** getListenerRegistry(sectionY): create 면 없을 때 만든다(비면 스스로 빠진다). 없으면 null. */
    public org.domi.furnace.server.world.gameevent.GameEventListenerRegistry listenerRegistry(int sectionY, boolean create) {
        if (listenerRegistries == null) {
            if (!create) return null;
            listenerRegistries = new java.util.HashMap<>();
        }
        var r = listenerRegistries.get(sectionY);
        if (r == null && create) {
            r = new org.domi.furnace.server.world.gameevent.GameEventListenerRegistry(() -> listenerRegistries.remove(sectionY));
            listenerRegistries.put(sectionY, r);
        }
        return r;
    }

    /** 그 칸의 블록 엔티티(상자 포함, 없으면 null). 월드젠이 남긴 NBT 는 포함하지 않는다. */
    public org.domi.furnace.server.block.entity.BlockEntity blockEntityAt(int x, int y, int z) {
        return blockEntities.isEmpty() ? null : blockEntities.get(blockEntityKey(x, y, z));
    }

    /** 블록 엔티티를 그 칸에 둔다(같은 칸의 월드젠 NBT 는 지운다 — 바닐라 setBlockEntity 가 이전 것을 갈아 치우듯). */
    public void putBlockEntity(org.domi.furnace.server.block.entity.BlockEntity be) {
        var p = be.pos();
        var old = blockEntities.put(blockEntityKey(p.x(), p.y(), p.z()), be);
        if (old != null && old != be) old.setRemoved();
        if (generatedBlockEntities != null) generatedBlockEntities.remove(blockEntityKey(p.x() & 15, p.y(), p.z() & 15));
        touch();
    }

    public void removeBlockEntityAt(int x, int y, int z) {
        var old = blockEntities.remove(blockEntityKey(x, y, z));
        if (old != null) old.setRemoved();
        if (generatedBlockEntities != null) generatedBlockEntities.remove(blockEntityKey(x & 15, y, z & 15));
        touch();
    }

    /** 블록별: 블록 엔티티가 있어야 하는가(newBlockEntity 가 만든다, 또는 상자·덫 상자 — 상자는 ChestBlockEntity 별도 경로). */
    private static volatile boolean[] HAS_BE;

    private static boolean[] hasBlockEntityTable() {
        boolean[] t = HAS_BE;
        if (t != null) return t;
        var blocks = org.domi.furnace.server.block.Blocks.get();
        t = new boolean[blocks.blockCount()];
        var origin = new org.domi.furnace.server.block.Pos(0, 0, 0);
        for (int b = 0; b < t.length; b++) {
            int s = blocks.defaultState(b);
            t[b] = org.domi.furnace.server.block.BlockBehaviors.ofBlock(b).newBlockEntity(origin, s) != null;
        }
        t[blocks.block("minecraft:chest")] = true;
        t[blocks.block("minecraft:trapped_chest")] = true;
        return HAS_BE = t;
    }

    /** 그 블록 상태에 블록 엔티티가 있어야 하는가. */
    public static boolean stateHasBlockEntity(int state) {
        return hasBlockEntityTable()[org.domi.furnace.server.block.Blocks.get().blockOf(state)];
    }

    /**
     * LevelChunk.registerAllBlockEntitiesAfterLevelLoad 의 promotePendingBlockEntity 부분(청크를 올리기 전, 소유 스레드 밖에서 아직 공개 전인 청크에).
     * 월드젠·저장 파일이 남긴 NBT 중 이식한 종류는 블록 엔티티로 바꾼다. 상자는 adoptGeneratedChest 로.
     * 상자도 청크 패킷 block_entities 에 있어야 클라이언트가 그린다.
     * dummyScan 이면 바닐라 WorldGenRegion.setBlock 의 "DUMMY" NBT 처럼, 블록 엔티티가 있어야 할 칸에 없으면 newBlockEntity 로 만든다.
     * 침대·종은 블록 엔티티가 없으면 클라이언트가 그리지 않는다(사용자 테스트 D1·D3).
     */
    public void promotePendingBlockEntities(int chunkX, int chunkZ, boolean dummyScan) {
        long before = modCount;
        promote(chunkX, chunkZ, dummyScan);
        // 바뀌었으면 저장 대상으로 — 디스크 청크도 한 번 다시 써서 승격·채운 블록 엔티티를 영속시킨다(다음 로드부터는 할 일이 없다)
        if (modCount != before) markDirty();
    }

    private void promote(int chunkX, int chunkZ, boolean dummyScan) {
        if (generatedBlockEntities != null && !generatedBlockEntities.isEmpty()) {
            java.util.List<int[]> keys = new java.util.ArrayList<>();
            forEachGeneratedBlockEntity((lx, y, lz, nbt) -> {
                Object id = nbt.tags().get("id");
                if (id instanceof String s && ("minecraft:chest".equals(s) || "minecraft:trapped_chest".equals(s)
                        || org.domi.furnace.server.block.entity.BlockEntities.known(s))) keys.add(new int[]{lx, y, lz});
                else if (id == null) keys.add(new int[]{lx, y, lz});   // 구조물 템플릿 NBT 는 id 가 없을 수 있다(시련 생성기) — 종류는 블록이 정한다
            });
            for (int[] k : keys) {
                var nbt = generatedBlockEntities.get(blockEntityKey(k[0], k[1], k[2]));
                Object cid = nbt.tags().get("id");
                if ("minecraft:chest".equals(cid) || "minecraft:trapped_chest".equals(cid)) {
                    int cs = getBlock(k[0], k[1], k[2]);
                    if (chestMatches(cs, cid)) adoptGeneratedChest((chunkX << 4) + k[0], k[1], (chunkZ << 4) + k[2]);
                    else dropMismatchedGenerated(k[0], k[1], k[2]);   // 바닐라 promotePendingBlockEntity: 블록과 안 맞으면 경고하고 버린다
                    continue;
                }
                int state = getBlock(k[0], k[1], k[2]);
                var pos = new org.domi.furnace.server.block.Pos((chunkX << 4) + k[0], k[1], (chunkZ << 4) + k[2]);
                org.domi.furnace.server.block.entity.BlockEntity be;
                if (cid == null) {
                    // StructureTemplate.placeInWorld: 블록이 만든 블록 엔티티에 loadWithComponents(nbt)
                    be = org.domi.furnace.server.block.BlockBehaviors.of(state).newBlockEntity(pos, state);
                    if (be == null || !org.domi.furnace.server.block.entity.BlockEntities.known(be.type())) continue;
                    be.loadWithBukkitValues(nbt);
                    be.loadComponents(nbt);
                } else {
                    be = org.domi.furnace.server.block.entity.BlockEntities.loadStatic(pos, state, nbt);
                }
                if (be != null && be.isValid(state)) putBlockEntity(be);
                else if (be != null && cid != null) dropMismatchedGenerated(k[0], k[1], k[2]);   // 바닐라: BlockEntity 생성자의 validateBlockState 가 던져 loadStatic 이 null → 버림
            }
        }
        if (!dummyScan) return;
        boolean[] has = hasBlockEntityTable();
        var blocks = org.domi.furnace.server.block.Blocks.get();
        int baseX = chunkX, baseZ = chunkZ;
        for (int i = 0; i < sectionCount; i++) {
            ChunkSection cs = sections[i];
            if (cs == null || cs.hasOnlyAir()) continue;
            boolean any = false;
            for (int s : cs.blocks()) if (has[blocks.blockOf(s)]) { any = true; break; }
            if (!any) continue;
            int by = minY + (i << 4);
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int s = cs.getBlock(x, y, z);
                        if (!has[blocks.blockOf(s)]) continue;
                        int wy = by + y;
                        if (blockEntities.containsKey(blockEntityKey((baseX << 4) + x, wy, (baseZ << 4) + z))) continue;
                        if (generatedBlockEntities != null && generatedBlockEntities.containsKey(blockEntityKey(x, wy, z))) continue;
                        var pos = new org.domi.furnace.server.block.Pos((baseX << 4) + x, wy, (baseZ << 4) + z);
                        String chestId = chestIdOf(s);
                        if (chestId != null) {
                            putBlockEntity(ChestBlockEntity.empty(chestId, pos.x(), pos.y(), pos.z()));
                            continue;
                        }
                        var be = org.domi.furnace.server.block.BlockBehaviors.of(s).newBlockEntity(pos, s);
                        if (be != null) putBlockEntity(be);
                    }
                }
            }
        }
    }

    /** 그 칸 블록과 안 맞는 대기 블록 엔티티 NBT 를 버린다(바닐라는 다시 저장하지 않는다). 저장 대상으로 표시한다. */
    private void dropMismatchedGenerated(int lx, int y, int lz) {
        if (generatedBlockEntities != null && generatedBlockEntities.remove(blockEntityKey(lx, y, lz)) != null) touch();
    }

    private static String chestIdOf(int state) {
        String n = org.domi.furnace.server.block.Blocks.get().nameOfState(state);
        return "minecraft:chest".equals(n) || "minecraft:trapped_chest".equals(n) ? n : null;
    }

    /** 그 칸 블록이 NBT 의 상자 종류와 같은가(BlockEntityType.isValid). */
    private static boolean chestMatches(int state, Object id) { return id.equals(chestIdOf(state)); }

    /** 생성·로드된 미지원 블록 엔티티를 (로컬 x, 월드 y, 로컬 z, NBT) 로 순회. */
    public void forEachGeneratedBlockEntity(GeneratedBlockEntityVisitor v) {
        if (generatedBlockEntities == null) return;
        for (var e : generatedBlockEntities.entrySet()) {
            long k = e.getKey();
            int lx = (int) (k >>> 38) & 0x3FFFFFF;
            int lz = (int) (k >>> 12) & 0x3FFFFFF;
            int y = ((int) k << 20) >> 20;
            v.visit(lx, y, lz, e.getValue());
        }
    }

    @FunctionalInterface
    public interface GeneratedBlockEntityVisitor {
        void visit(int lx, int y, int lz, org.domi.furnace.server.net.io.nbt.NbtCompound nbt);
    }

    // 저장 파일에서 읽었지만 서버가 해석하지 않는 청크 NBT 키(구조물 시작점·틱 목록·다른 서버의 확장 키 등) — 저장 시 그대로 되돌린다.
    private org.domi.furnace.server.net.io.nbt.NbtCompound extraNbt;
    private long inhabitedTime;
    /** 빛 데이터(빛 엔진이 켠 뒤에만 있다). 복사본에는 따라가지 않는다. */
    private org.domi.furnace.server.light.ChunkLight light;

    public org.domi.furnace.server.light.ChunkLight light() { return light; }

    public void light(org.domi.furnace.server.light.ChunkLight l) { this.light = l; }

    public org.domi.furnace.server.net.io.nbt.NbtCompound extraNbt() { return extraNbt; }

    public void extraNbt(org.domi.furnace.server.net.io.nbt.NbtCompound nbt) { this.extraNbt = nbt; }

    // 사용자 블록 표시(공개 API CustomBlocks): 칸 열쇠((y - minY) << 8 | z << 4 | x = 섹션 번호 << 12 | 섹션 칸) → 표시. 없으면 null.
    // 칸의 상태가 바뀌는 모든 쓰기(setBlock·원시 쓰기·섹션 들여오기)가 그 칸의 표시를 지운다. 저장은 청크 영속 데이터(ChunkBukkitValues)의 한 키.
    private java.util.HashMap<Integer, org.domi.furnace.server.block.CustomBlockEntry> customBlocks;

    /** 그 칸의 사용자 블록 표시, 없으면 null. */
    public org.domi.furnace.server.block.CustomBlockEntry customBlockAt(int x, int worldY, int z) {
        return customBlocks == null ? null : customBlocks.get(((worldY - minY) << 8) | (z << 4) | x);
    }

    /** 표시를 떼고 그 놓임의 블록 엔티티도 칸에서 뺀다(내용물 쏟기는 부르는 쪽 — 표시의 Cell 이 아직 들고 있다). 뗐으면 true. */
    private boolean removeCustomBlock(int key) {
        var gone = customBlocks.remove(key);
        if (gone == null) return false;
        var be = gone.cell().entity();
        if (be != null && blockEntityAt(be.pos().x(), be.pos().y(), be.pos().z()) == be) removeBlockEntityAt(be.pos().x(), be.pos().y(), be.pos().z());
        return true;
    }

    /** 표시를 단다(entry 가 null 이면 뗀다). 저장 대상으로 표시한다. 그 칸에 다른 놓임의 표시가 있었으면 그것의 블록 엔티티는 빠진다. */
    public void putCustomBlock(int x, int worldY, int z, org.domi.furnace.server.block.CustomBlockEntry entry) {
        int key = ((worldY - minY) << 8) | (z << 4) | x;
        if (entry == null) {
            if (customBlocks == null || !removeCustomBlock(key)) return;
        } else {
            if (customBlocks == null) customBlocks = new java.util.HashMap<>();
            var old = customBlocks.get(key);
            if (old != null && old.samePlacement(entry) && old.key().equals(entry.key())) {   // 데이터만: 보이는 것·높이 지도와 무관하다 — 본문 캐시는 그대로
                customBlocks.put(key, entry);
                dirty = true;
                return;
            }
            removeCustomBlock(key);
            customBlocks.put(key, entry);
        }
        dirty = true;
        touch();   // 보이는 상태가 바뀔 수 있다(다른 모양 종류) — 본문 캐시를 버린다
    }

    /** 표시가 하나라도 있는가. */
    public boolean hasCustomBlocks() { return customBlocks != null && !customBlocks.isEmpty(); }

    /** 표시를 칸 열쇠와 함께 훑는다(사본 위에서 — 처리기가 표시를 바꿔도 된다). */
    public void forEachCustomBlock(CustomBlockVisitor v) {
        if (customBlocks == null || customBlocks.isEmpty()) return;
        for (var e : java.util.List.copyOf(customBlocks.entrySet())) {
            int k = e.getKey();
            v.visit(k & 15, minY + (k >>> 8), (k >>> 4) & 15, e.getValue());
        }
    }

    /** p 인 상태의 칸마다(청크 안 x·z, 절대 y). 팔레트에 그런 상태가 없는 섹션은 건너뛴다. 도는 동안 칸을 바꾸지 않는다. */
    public void forEachBlock(java.util.function.IntPredicate p, BlockVisitor v) {
        for (int i = 0; i < sectionCount; i++) {
            ChunkSection s = sections[i];
            if (!s.maybeHasBlock(p)) continue;
            for (int c = 0; c < 4096; c++) if (p.test(s.blockAt(c))) v.visit(c & 15, minY + (i << 4) + (c >>> 8), (c >>> 4) & 15);
        }
    }

    @FunctionalInterface
    public interface BlockVisitor {
        void visit(int lx, int worldY, int lz);
    }

    @FunctionalInterface
    public interface CustomBlockVisitor {
        void visit(int lx, int worldY, int lz, org.domi.furnace.server.block.CustomBlockEntry entry);
    }

    /** 저장용: 표시 목록(청크 영속 데이터의 {@code furnace:custom_blocks} 값 — {pos: [x,y,z], id, data?, block_entity?, generated?}), 없으면 null. chunkX·chunkZ 는 절대 좌표용. */
    public org.domi.furnace.server.net.io.nbt.NbtList customBlocksNbt(int chunkX, int chunkZ) {
        if (customBlocks == null || customBlocks.isEmpty()) return null;
        var list = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
        var sorted = new java.util.TreeMap<>(customBlocks);   // 저장 결과가 해시 순서에 따라 흔들리지 않게
        for (var e : sorted.entrySet()) {
            int k = e.getKey();
            var c = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            c.putIntArray("pos", new int[] {(chunkX << 4) | (k & 15), minY + (k >>> 8), (chunkZ << 4) | ((k >>> 4) & 15)});
            e.getValue().write(c);
            if (e.getValue().cell().awaitingCopied()) c.putByte("generated", (byte) 1);
            list.add(c);
        }
        return list;
    }

    /** 불러오기: customBlocksNbt 꼴 목록을 표시로. 높이 밖·꼴이 틀린 줄은 건너뛴다. */
    public void loadCustomBlocks(org.domi.furnace.server.net.io.nbt.NbtList list) {
        for (Object o : list.items()) {
            if (!(o instanceof org.domi.furnace.server.net.io.nbt.NbtCompound c) || !(c.tags().get("pos") instanceof int[] p) || p.length != 3
                    || !(c.tags().get("id") instanceof String id)) continue;
            if (p[1] < minY || p[1] > maxY()) continue;
            var data = c.tags().get("data") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound d ? d : null;
            if (customBlocks == null) customBlocks = new java.util.HashMap<>();
            var be = c.tags().get("block_entity") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound d ? d : null;
            var entry = org.domi.furnace.server.block.CustomBlockEntry.loaded(id, data, be);
            entry.cell().awaitingCopied(c.contains("generated"));
            customBlocks.put(((p[1] - minY) << 8) | ((p[2] & 15) << 4) | (p[0] & 15), entry);
        }
    }

    // POI(poi/ 지역 파일). poiNbt 는 디스크에서 읽은 원본(복구 전), poi 는 블록과 맞춘 뒤의 것. 복사본에는 따라가지 않는다.
    private org.domi.furnace.server.net.io.nbt.NbtCompound poiNbt;
    private org.domi.furnace.server.world.poi.PoiChunk poi;

    public org.domi.furnace.server.net.io.nbt.NbtCompound poiNbt() { return poiNbt; }

    public void poiNbt(org.domi.furnace.server.net.io.nbt.NbtCompound nbt) { this.poiNbt = nbt; }

    public org.domi.furnace.server.world.poi.PoiChunk poi() { return poi; }

    public void poi(org.domi.furnace.server.world.poi.PoiChunk p) { this.poi = p; this.poiNbt = null; }

    // 구조물 시작점·참조(청크 NBT `structures`). 생성 스레드나 불러오기에서 한 번 정하고 바꾸지 않는다.
    private volatile org.domi.furnace.server.world.gen.structure.ChunkStructures structures =
        org.domi.furnace.server.world.gen.structure.ChunkStructures.EMPTY;

    public org.domi.furnace.server.world.gen.structure.ChunkStructures structures() { return structures; }

    /** 디버그 구독자에게 마지막으로 보낸 값(구독이 없으면 null). region 스레드만. */
    org.domi.furnace.server.debug.DebugCache debugCache;

    public void structures(org.domi.furnace.server.world.gen.structure.ChunkStructures s) {
        this.structures = s == null ? org.domi.furnace.server.world.gen.structure.ChunkStructures.EMPTY : s;
    }

    // 엔티티 저장(entities/ 지역 파일): 아직 다루지 못하는 종류의 엔티티는 원본 NBT 그대로 들고 있다가 다시 쓴다.
    private java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> foreignEntities = new java.util.ArrayList<>();
    private boolean entitiesOnDisk;
    private boolean entitiesLoaded;

    public java.util.List<org.domi.furnace.server.net.io.nbt.NbtCompound> foreignEntities() { return foreignEntities; }

    /** 디스크에 이 청크의 엔티티 묶음이 있는가(비어서 쓸 필요가 없는지 — 바닐라 EntityStorage.emptyChunks 의 반대). */
    public boolean entitiesOnDisk() { return entitiesOnDisk; }

    public void entitiesOnDisk(boolean v) { entitiesOnDisk = v; }

    /** 디스크의 엔티티를 불러왔는가(불러오기 전에는 저장하지 않는다 — 덮어쓰면 잃는다). */
    public boolean entitiesLoaded() { return entitiesLoaded; }

    public void entitiesLoaded(boolean v) { entitiesLoaded = v; }

    /** 디스크 엔티티 읽기가 진행 중이면 그 완료(엔티티를 넣은 뒤 owner 스레드에서 끝난다), 아니면 null. 청크 재생성이 기다린다. */
    private volatile java.util.concurrent.CompletableFuture<Void> pendingEntityLoad;

    public java.util.concurrent.CompletableFuture<Void> pendingEntityLoad() { return pendingEntityLoad; }

    public void pendingEntityLoad(java.util.concurrent.CompletableFuture<Void> f) { pendingEntityLoad = f; }

    public long inhabitedTime() { return inhabitedTime; }

    public void inhabitedTime(long t) { this.inhabitedTime = t; }

    /** 바닐라 ChunkAccess#setInhabitedTime. 소유 스레드에서만(이식 줄 kind=chunk 가 주인 region 으로 넘긴다). */
    public void setInhabitedTime(long t) { this.inhabitedTime = t; }

    /** 바닐라 ChunkAccess#incrementInhabitedTime(틱마다 Region 이 1 올리는 것과 같은 식). */
    public void incrementInhabitedTime(long t) { this.inhabitedTime += t; }

    /** 바닐라(Paper) ChunkAccess#isUnsaved: 저장할 변경이 있는가 — Furnace 는 dirty 가 그 뜻이다. */
    public boolean isUnsaved() { return dirty; }

    public java.util.Map<Long, org.domi.furnace.server.block.entity.BlockEntity> blockEntities() {
        return blockEntities;
    }

    public void compactSections() {
        ownAllSections();
        for (ChunkSection section : sections) section.compact();
    }

    /** {@link #compactSections()} 이면서, opened 로 표시한 섹션은 이미 압축돼 있어도 처음부터 다시 압축한다(안 쓰는 팔레트 항목이 빠지고 개수는 다시 센다). */
    public void compactSections(boolean[] opened) {
        if (opened != null) for (int i = 0; i < opened.length; i++) if (opened[i]) ownSection(i).openScratch();
        compactSections();
    }

    /** 지금 펼친(scratch) 섹션. */
    public boolean[] openSections() {
        boolean[] open = new boolean[sections.length];
        for (int i = 0; i < open.length; i++) open[i] = sections[i].scratchOpen();
        return open;
    }

    /** 펼친(scratch) 섹션이 하나라도 있는가. */
    public boolean anyScratchOpen() {
        for (ChunkSection section : sections) if (section.scratchOpen()) return true;
        return false;
    }

    /** worldY 절대좌표에 블록 설정. */
    public void setBlock(int x, int worldY, int z, int stateId) {
        int local = worldY - minY;
        int old = ownSection(local >> 4).setBlockAt(cellIndex(x, local & 15, z), stateId, true);
        if (customBlocks != null && old != stateId) removeCustomBlock((local << 8) | (z << 4) | x);   // 상태가 바뀌면 사용자 블록 표시도 빠진다
        if (fixedHeights != null && old != stateId) fixedUpdateAll(x, worldY, z, stateId);
        heights()[OCEAN_FLOOR + z * 16 + x] = UNSET_HEIGHT;
        heights()[MOTION_BLOCKING + z * 16 + x] = UNSET_HEIGHT;
        updateWgOceanFloor(x, worldY, z, stateId);
        updateSurface(x, worldY, z, stateId);
        updateSurfaceWg(x, worldY, z, stateId);
        dirty = true;
        touch();
    }

    public void setGeneratedBlock(int x, int worldY, int z, int stateId) {
        int local = worldY - minY;
        int old = ownSection(local >> 4).setBlockAt(cellIndex(x, local & 15, z), stateId, true);
        if (fixedHeights != null && old != stateId) fixedUpdateAll(x, worldY, z, stateId);
        heights()[OCEAN_FLOOR + z * 16 + x] = UNSET_HEIGHT;
        heights()[MOTION_BLOCKING + z * 16 + x] = UNSET_HEIGHT;
        touch();
    }

    // ------------------------------------------------------------------ NMS 원시 쓰기(N2b-2, 주인 스레드)

    /**
     * 섹션 칸 원시 쓰기: vanillaCounts 면 바닐라 LevelChunkSection.setBlockState(개수 ±1), 아니면 살아 있는 블록 컨테이너 set(개수 그대로).
     * 바닐라처럼 그 칸만 바꾸고 <b>하이트맵·빛·하늘빛 원천·저장 표시·클라이언트·블록 엔티티·POI·이웃</b>은 건드리지 않는다 — 하이트맵은 처음이면 고정 모드로
     * 들어가 낡은 값을 그대로 든다. Furnace 전용 캐시(직렬화 본문·스냅샷·하이트맵 캐시·비공기 수·무작위 틱 마스크·COW·빛 작업 얼림)만 맞춘다. 옛 상태.
     */
    public int setSectionStateRaw(int sectionIndex, int cellIndex, int stateId, boolean vanillaCounts) {
        fixHeightmaps();
        int old = ownSection(sectionIndex).setBlockAt(cellIndex, stateId, vanillaCounts);
        if (old != stateId) importedUnsaved = true;
        if (customBlocks != null && old != stateId) removeCustomBlock((sectionIndex << 12) | cellIndex);   // 저장 표시 없는 내용 변경(D3)
        touch();
        return old;
    }

    /** 섹션 바이옴 칸 원시 쓰기(바닐라 바이옴 컨테이너 getAndSet — 저장 표시·패킷 없음). 옛 바이옴 번호. */
    public int setSectionBiomeRaw(int sectionIndex, int cellIndex, int biomeId) {
        int old = ownSection(sectionIndex).setBiomeAt(cellIndex, biomeId);
        if (old != biomeId) importedUnsaved = true;
        touch();
        return old;
    }

    /** 섹션의 바닐라 개수 {nonEmptyBlockCount, tickingBlockCount, tickingFluidCount}. */
    public int[] sectionVanillaCounts(int sectionIndex) { return sections[sectionIndex].vanillaCounts(); }

    /** 섹션의 바닐라 개수를 그 값으로(플러그인이 필드에 대입). 블록·하이트맵은 그대로, 무작위 틱 대상이 따라간다. */
    public void setSectionVanillaCounts(int sectionIndex, int nonEmptyBlockCount, int tickingBlockCount, int tickingFluidCount) {
        // 바닐라 하이트맵 갱신·prime 은 nonEmpty 0 섹션을 공기로 훑는다 — 블록에서 세는 보통 모드로는 그 뒤를 따라갈 수 없어 지금 값으로 고정한다
        fixHeightmaps();
        ownSection(sectionIndex).setVanillaCounts(nonEmptyBlockCount, tickingBlockCount, tickingFluidCount);
    }

    /** 청크 내용이 바뀌었음을 기록하고 파생 캐시를 전부 버린다. 모든 변경자는 이 한 곳을 거친다. */
    private void touch() {
        modCount++;
        cachedSerializedBody = null;
        if (inflightSerializedBody != null) inflightSerializedBody = null;   // volatile 쓰기는 진행 중일 때만(월드젠 블록마다 불린다)
        if (antiXray != null) antiXray.dropPlain();
        cachedMotionBlockingHeightmap = null;
        cachedWorldSurfaceHeightmap = null;
        cachedSnapshot = null;
    }

    /**
     * 빛 배열만 바뀌었다(이웃 청크의 블록 변경·가짜 광원): 빛을 담는 캐시(청크 패킷 본문·스냅샷)만 버린다. 블록·높이 지도는 그대로다.
     * 저장 대상 표시는 따로 {@link #markLightDirty}(바닐라 ChunkHolder.sectionLightChanged → setUnsaved).
     */
    public void lightTouched() {
        modCount++;
        cachedSerializedBody = null;
        if (inflightSerializedBody != null) inflightSerializedBody = null;
        if (antiXray != null) antiXray.dropPlain();
        cachedSnapshot = null;
    }

    AntiXrayColumn antiXray() { return antiXray; }

    AntiXrayColumn antiXrayOrCreate() {
        AntiXrayColumn a = antiXray;
        if (a == null) antiXray = a = new AntiXrayColumn();
        return a;
    }

    public long modCount() { return modCount; }

    public boolean dirty() { return dirty; }

    /**
     * 빛만 바뀌어 저장해야 한다(바닐라 sectionLightChanged 의 setUnsaved(true) — T-012 부터 디스크 빛을 읽으므로 바뀐 빛도 저장해야 한다).
     * 캐시는 {@link #lightTouched} 가 버린다. 새로 dirty 가 됐으면 true.
     */
    public boolean markLightDirty() {
        if (dirty) return false;
        dirty = true;
        return true;
    }
    /** 저장했다(저장 경로가 스냅샷을 뜬 뒤 부른다) — 저장 표시 없이 들여온 내용도 이 저장에 들어갔다(D3). */
    public void clearDirty() {
        dirty = false;
        importedUnsaved = false;
    }

    /** 블록 자체는 안 바뀌었지만(체스트 아이템 등 블록엔티티 내용 변경) 저장이 필요할 때 호출(§3.6). */
    public void markDirty() {
        dirty = true;
        touch();
    }
    /** 청크 패킷 본문 캐시. 만들 때의 모양 세대가 지금과 다르면 없는 것으로 본다(사용자 블록·바닐라 블록의 보이는 상태가 달라짐). */
    /** 지난번 훑은 뒤 본문을 읽거나 넣었다. */
    private boolean bodyUsed;

    /** 지난번 부른 뒤 아무도 읽지 않은 패킷 본문을 놓는다(주인 스레드). */
    void ageBody() {
        if (!bodyUsed) {
            cachedSerializedBody = null;
            cachedSnapshot = null;
            cachedMotionBlockingHeightmap = null;   // 본문·저장본을 만들 때만 쓴다
            cachedWorldSurfaceHeightmap = null;
        }
        bodyUsed = false;
    }

    /** 다시 만들 수 있는 패킷 본문을 지금 놓는다(주인 스레드 — 메모리 부족). 진행 중인 직렬화는 그대로다. */
    void dropBody() {
        cachedSerializedBody = null;
        cachedSnapshot = null;
        cachedMotionBlockingHeightmap = null;
        cachedWorldSurfaceHeightmap = null;
        bodyUsed = false;
    }

    /** 지난번 {@link #freezeIfIdle} 때의 수정 카운터. */
    private long idleMod = -1;

    /**
     * 메모리가 모자랄 때: 지난번 본 뒤 바뀌지 않은 청크의 블록·빛 배열을 압축해 둔다(읽으면 그 부분만 다시 풀린다 — 내용·저장·패킷은 그대로).
     * 주인 스레드. 이번에 새로 압축한 것이 있으면 true.
     */
    boolean freezeIfIdle() {
        if (idleMod != modCount) {
            idleMod = modCount;
            return false;
        }
        boolean any = freezeSections();
        var l = light;
        return l != null && l.freeze() | any;
    }

    /** 블록 팔레트를 압축해 둔다. 이 청크를 고치는 스레드에서만. 새로 압축한 것이 있으면 true. */
    public boolean freezeSections() {
        boolean any = false;
        for (ChunkSection s : sections) {
            if (s.frozen()) continue;
            s.freeze();
            any |= s.frozen();
        }
        return any | freezeHeights();
    }

    private void unsetHeights(int kind) { java.util.Arrays.fill(heights(), kind, kind + 256, UNSET_HEIGHT); }

    private short[] heights() {
        short[] h = heights;
        return h != null ? h : openHeights();
    }

    /** 여럿이 함께 풀어도 하나만 끼운다(PaletteStorage.unfreeze 와 같은 까닭). */
    private synchronized short[] openHeights() {
        short[] h = heights;
        if (h != null) return h;
        h = unpackHeights(packedHeights);
        java.lang.invoke.VarHandle.storeStoreFence();   // 다른 스레드가 덜 채워진 배열을 보지 않게
        heights = h;
        packedHeights = null;
        return h;
    }

    private static short[] unpackHeights(byte[] packed) {
        byte[] raw = ColdPack.unpackBytes(packed, HEIGHTS * 2);
        short[] h = new short[HEIGHTS];
        short at = 0;
        for (int i = 0; i < HEIGHTS; i++) {
            int z = raw[i] & 0xFF | (raw[HEIGHTS + i] & 0xFF) << 8;
            h[i] = at += (short) (z >>> 1 ^ -(z & 1));
        }
        return h;
    }

    /** 읽기만 할 높이맵. 압축돼 있으면 압축된 채 두고 사본만 푼다 — 저장·전송 스냅샷이 청크를 다시 부풀리지 않게. */
    private synchronized short[] peekHeights() { return heights != null ? heights : unpackHeights(packedHeights); }

    /** 높이맵을 압축해 둔다(주인 스레드). 이웃 칸과의 차이를 아래·위 바이트로 나눠 적으면 대부분 0 이라 잘 줄고, 월드젠용 사본은 거의 공짜가 된다. */
    private synchronized boolean freezeHeights() {
        short[] h = heights;
        if (h == null) return false;
        byte[] raw = new byte[HEIGHTS * 2];
        short at = 0;
        for (int i = 0; i < HEIGHTS; i++) {
            short d = (short) (h[i] - at);
            at = h[i];
            int z = (d << 1 ^ d >> 15) & 0xFFFF;
            raw[i] = (byte) z;
            raw[HEIGHTS + i] = (byte) (z >>> 8);
        }
        byte[] p = ColdPack.pack(raw);
        if (ColdPack.incompressible(p)) return false;
        packedHeights = p;
        heights = null;
        return true;
    }

    private synchronized void copyHeightsTo(ChunkColumn c) {
        c.heights = heights == null ? null : heights.clone();
        c.packedHeights = packedHeights;   // 고치지 않는 배열
    }

    /** 높이맵이 압축돼 있는가(시험용). */
    boolean heightsFrozen() { return heights == null; }

    /** 다시 쓰이는 청크: 풀린 배열의 압축본을 놓는다. 주인 스레드. */
    void dropPacked() { for (ChunkSection s : sections) s.dropPacked(); }

    public byte[] cachedSerializedBody() {
        bodyUsed = true;
        byte[] b = cachedSerializedBody;
        if (b != null && cachedBodyLooks != org.domi.furnace.server.block.CustomBlockHooks.epoch()) return null;
        return b;
    }
    public void cachedSerializedBody(byte[] body) { cachedSerializedBody(body, org.domi.furnace.server.block.CustomBlockHooks.epoch()); }
    /** looks: 본문 스냅샷을 뜰 때의 {@link org.domi.furnace.server.block.CustomBlockHooks#epoch()}. */
    public void cachedSerializedBody(byte[] body, int looks) {
        this.cachedSerializedBody = body;
        bodyUsed = true;
        this.cachedBodyLooks = looks;
    }
    public java.util.concurrent.CompletableFuture<byte[]> inflightSerializedBody() { return inflightSerializedBody; }
    public void inflightSerializedBody(java.util.concurrent.CompletableFuture<byte[]> f) { this.inflightSerializedBody = f; }
    public int bodyWaits() { return bodyWaits; }
    public void bodyWaits(int n) { this.bodyWaits = n; }
    public int lightWaits() { return lightWaits; }
    public void lightWaits(int n) { this.lightWaits = n; }
    public long lightWaitTick() { return lightWaitTick; }
    public void lightWaitTick(long t) { this.lightWaitTick = t; }
    public ChunkSnapshot cachedSnapshot() { return cachedSnapshot; }
    public void cachedSnapshot(ChunkSnapshot snapshot) { this.cachedSnapshot = snapshot; }

    /** 읽기 전용(공유 섹션을 복사하지 않음 — getBlock 과 같다): 구역 번호(0 = 맨 아래)의 섹션. 고치지 말 것. scratch 가 열린 섹션의 hasOnlyAir 는 낡을 수 있다. */
    public ChunkSection sectionForRead(int sectionIndex) { return sections[sectionIndex]; }

    /** worldY 가 든 구역이 공기뿐인가(Furnace 정확한 비공기 수 == 0). 바닐라 개수 판정은 {@link #sectionVanillaHasOnlyAir}. */
    public boolean sectionHasOnlyAir(int worldY) { return sections[(worldY - minY) >> 4].hasOnlyAir(); }

    /** worldY 가 든 구역의 바닐라 LevelChunkSection.hasOnlyAir(nonEmptyBlockCount == 0 — 칸과 어긋날 수 있다, ChunkSection.nonEmpty 참고). */
    public boolean sectionVanillaHasOnlyAir(int worldY) { return sections[(worldY - minY) >> 4].vanillaHasOnlyAir(); }

    /** worldY 절대좌표 블록 조회. */
    public int getBlock(int x, int worldY, int z) {
        int local = worldY - minY;
        return sections[local >> 4].getBlock(x, local & 15, z);
    }

    /**
     * 청크 내 quart 좌표(quartX,quartY,quartZ)에 바이옴 id 설정.
     * quartX, quartZ 0..3, quartY 0..95 (블록 y = -64 + quartY*4).
     */
    public void setBiome(int quartX, int quartY, int quartZ, int biomeId) {
        ownSection(quartY / 4).setBiome(quartX, quartY % 4, quartZ, biomeId);
        touch();
    }

    /**
     * N-09: 디스크 로드 전용 — 전부 AIR(0)인 새 섹션에 4096 블록을 한 번에 넣는다. 블록마다 setBlock 한 것과 결과가 같도록
     * 높이맵 캐시를 미설정으로 돌리고 dirty 를 세운다. 표면·WG 높이맵은 호출 측이 rebuildHeightmapsAfterSurface 로 다시 만든다.
     */
    public void loadSectionBlocks(int sectionIdx, int[] blocks) {
        ownSection(sectionIdx).replaceBlocks(blocks, 0);
        for (int i = 0; i < 4096; i++) {
            if (blocks[i] != ChunkSection.AIR) {
                unsetHeights(OCEAN_FLOOR);
                unsetHeights(MOTION_BLOCKING);
                dirty = true;
                break;
            }
        }
        touch();
    }

    /** {@link #loadSectionBlocks} 와 같되 디스크 NBT 꼴(팔레트 값 + 칸별 팔레트 인덱스) 그대로 받는다(펼치지 않음). */
    public void loadSectionIndexed(int sectionIdx, int[] paletteVals, BitStorage indices) {
        ChunkSection section = ownSection(sectionIdx);
        section.replaceBlocksIndexed(paletteVals, indices);
        if (section.nonAirCount() > 0 || hasNonAirZero(paletteVals, indices)) {
            unsetHeights(OCEAN_FLOOR);
            unsetHeights(MOTION_BLOCKING);
            dirty = true;
        }
        touch();
    }

    /** loadSectionBlocks 의 "AIR(0) 아닌 칸이 있는가" — 동굴·빈 공간 공기(isAir 지만 0 아님)만 있는 섹션도 참이다. */
    private static boolean hasNonAirZero(int[] paletteVals, BitStorage indices) {
        boolean any = false;
        for (int v : paletteVals) if (v != ChunkSection.AIR) { any = true; break; }
        if (!any) return false;
        for (int i = 0; i < 4096; i++) if (paletteVals[indices.get(i)] != ChunkSection.AIR) return true;
        return false;
    }

    public void loadGenerated(int[] blockIds, int[] biomeIds) {
        for (int i = 0; i < sectionCount; i++) {
            ownSection(i).replaceBlocks(blockIds, i * 4096);
            sections[i].replaceBiomes(biomeIds, i * 64);
        }
        rebuildSurface(blockIds);
        short[] h = heights();
        System.arraycopy(h, OCEAN_FLOOR, h, WG_OCEAN_FLOOR, 256);
        System.arraycopy(h, SURFACE, h, SURFACE_WG, 256);
        unsetHeights(MOTION_BLOCKING);
        dirty = false;
        touch();
    }

    /**
     * 표면 단계(SurfaceSystem)가 섹션 블록 배열을 직접 고쳐 쓴 뒤 높이맵을 다시 만든다 — 침식 배드랜드 기둥·얼어붙은 바다 빙산처럼
     * 높이를 바꾸는 확장이 있기 때문. 바닐라는 이 단계에서 WG 높이맵(OCEAN_FLOOR_WG, WORLD_SURFACE_WG)을 setBlockState마다 라이브 갱신한다.
     */
    public void rebuildHeightmapsAfterSurface() {
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int surfaceValue = 0;
                int oceanFloorValue = 0;
                for (int sec = sectionCount - 1; sec >= 0 && (surfaceValue == 0 || oceanFloorValue == 0); sec--) {
                    // scratch 를 열지 않고 읽는다 — 디스크 로드 청크가 표면 위 섹션마다 int[4096] 을 쥐고 있던 것.
                    // 한 값뿐인 섹션(대부분 공기)은 맨 위 칸 하나로 판정이 끝난다(아래 칸도 같은 값이라 결과가 같다).
                    ChunkSection section = sections[sec];
                    int uniform = section.uniformBlock();
                    for (int ly = 15; ly >= 0; ly--) {
                        int stateId = uniform >= 0 ? uniform : section.blockAt(ly * 256 + lz * 16 + lx);
                        int y1 = sec * 16 + ly + 1;
                        if (surfaceValue == 0 && !ChunkSection.isAir(stateId)) surfaceValue = y1;
                        if (oceanFloorValue == 0 && isOceanFloorBlock(stateId)) oceanFloorValue = y1;
                        if (surfaceValue != 0 && oceanFloorValue != 0) break;
                        if (uniform >= 0) break;
                    }
                }
                int index = lz * 16 + lx;
                heights()[SURFACE + index] = (short) surfaceValue;
                heights()[OCEAN_FLOOR + index] = (short) oceanFloorValue;
            }
        }
        short[] h = heights();
        System.arraycopy(h, OCEAN_FLOOR, h, WG_OCEAN_FLOOR, 256);
        System.arraycopy(h, SURFACE, h, SURFACE_WG, 256);
        unsetHeights(MOTION_BLOCKING);
        touch();
    }

    private void rebuildSurface(int[] blockIds) {
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int surfaceValue = 0;
                int oceanFloorValue = 0;
                for (int y = minY + sectionCount * 16 - 1; y >= minY; y--) {
                    int idx = (y - minY) * 256 + lz * 16 + lx;
                    int stateId = blockIds[idx];
                    if (surfaceValue == 0 && !ChunkSection.isAir(stateId)) {
                        surfaceValue = (y - minY) + 1;
                    }
                    if (oceanFloorValue == 0 && isOceanFloorBlock(stateId)) {
                        oceanFloorValue = (y - minY) + 1;
                    }
                    if (surfaceValue != 0 && oceanFloorValue != 0) {
                        break;
                    }
                }
                int index = lz * 16 + lx;
                heights()[SURFACE + index] = (short) surfaceValue;
                heights()[OCEAN_FLOOR + index] = (short) oceanFloorValue;
            }
        }
    }

    /** (x,z) heightmap 값(= surfaceWorldY − minY + 1). */
    public void setSurface(int x, int z, int value) {
        heights()[SURFACE + z * 16 + x] = (short) value;
        touch();
    }

    public int surfaceBlockY(int x, int z) {
        int[][] f = fixedHeights;
        return minY + (f != null ? f[WS][z * 16 + x] : heights()[SURFACE + z * 16 + x]) - 1;
    }

    /** WORLD_SURFACE_WG 전용 조회 — carve 완료 이후 값이 얼어붙는다(oceanFloorBlockY의 WG류와 대응). */
    public int worldSurfaceWgBlockY(int x, int z) {
        return minY + heights()[SURFACE_WG + z * 16 + x] - 1;
    }

    public int oceanFloorBlockY(int x, int z) {
        int index = z * 16 + x;
        int[][] f = fixedHeights;
        if (f != null) return minY + f[OF][index] - 1;
        int value = heights()[OCEAN_FLOOR + index];
        if (value == UNSET_HEIGHT) {
            value = recomputeOceanFloorHeight(x, z);
            heights()[OCEAN_FLOOR + index] = (short) value;
        }
        return minY + value - 1;
    }

    /**
     * vanilla Heightmap.update(OCEAN_FLOOR_WG) 미러 — ProtoChunk.setBlockState가 worldgen 중 매 블록 쓰기마다
     * WG 계열 heightmap을 라이브 갱신하는 것과 동일(Heightmap.java:76-103). carver·구조물·feature가 setBlock으로
     * 쓴 변경이 이후 OreFeature.place의 OCEAN_FLOOR_WG 게이트에 반영돼야 RNG 소비가 vanilla와 일치한다.
     */
    /** carve 완료 시점 이후로는 OCEAN_FLOOR_WG를 더 이상 갱신하지 않는다(vanilla CARVERS 상태부터 FINAL_HEIGHTMAPS만 라이브). */
    public void freezeWgHeightmaps() {
        wgHeightmapsFrozen = true;
    }

    private void updateWgOceanFloor(int x, int worldY, int z, int stateId) {
        if (wgHeightmapsFrozen) return;
        int index = z * 16 + x;
        int first = heights()[WG_OCEAN_FLOOR + index]; // firstAvailable - minY
        if (first == UNSET_HEIGHT) return; // loadGenerated 이전 — 미프라임 상태는 갱신 대상 아님
        int y = worldY - minY;
        if (y <= first - 2) return;
        if (isOceanFloorBlock(stateId)) {
            if (y >= first) heights()[WG_OCEAN_FLOOR + index] = (short) (y + 1);
        } else if (first - 1 == y) {
            for (int i = y - 1; i >= 0; i--) {
                if (isOceanFloorBlock(getBlock(x, minY + i, z))) {
                    heights()[WG_OCEAN_FLOOR + index] = (short) (i + 1);
                    return;
                }
            }
            heights()[WG_OCEAN_FLOOR + index] = 0;
        }
    }

    /**
     * vanilla Heightmap.update(WORLD_SURFACE_WG/MOTION_BLOCKING 등)의 라이브 갱신 미러 — updateWgOceanFloor와
     * 동일 패턴이나 술어가 "!isAir"(surface[] 초기값은 rebuildSurface가 이미 이 술어로 계산). 이 갱신이 없으면
     * feature decoration 도중 나무가 심은 log/leaf가 같은 스텝 내 이후 candidate의 WORLD_SURFACE_WG heightmap
     * 조회(HeightmapPlacement, getSurfaceY)에 반영되지 않아 vanilla ProtoChunk.setBlockState의 라이브 heightmap과
     * 어긋난다(같은 origin 내 tree-tree spill 시 heightmap 불일치로 이어짐).
     */
    private void updateSurface(int x, int worldY, int z, int stateId) {
        int index = z * 16 + x;
        int first = heights()[SURFACE + index];
        // first==0 은 "열 전체가 공기"다 — 바닐라 Heightmap.update 처럼 그대로 갱신한다(공허·스카이블록·파낸 열). 미프라임 열은 이후 rebuild 가 덮어쓴다.
        int y = worldY - minY;
        if (y <= first - 2) return;
        boolean isAir = stateId == ChunkSection.AIR || stateId == StateIds.VOID_AIR || stateId == StateIds.CAVE_AIR;
        if (!isAir) {
            if (y >= first) heights()[SURFACE + index] = (short) (y + 1);
        } else if (first - 1 == y) {
            for (int i = y - 1; i >= 0; i--) {
                int below = getBlock(x, minY + i, z);
                if (below != ChunkSection.AIR && below != StateIds.VOID_AIR && below != StateIds.CAVE_AIR) {
                    heights()[SURFACE + index] = (short) (i + 1);
                    return;
                }
            }
            heights()[SURFACE + index] = 0;
        }
    }

    /** WORLD_SURFACE_WG 미러 — updateWgOceanFloor와 동일 패턴(freeze 이후 no-op)으로 surfaceWg[]를 라이브 갱신. */
    private void updateSurfaceWg(int x, int worldY, int z, int stateId) {
        if (wgHeightmapsFrozen) return;
        int index = z * 16 + x;
        int first = heights()[SURFACE_WG + index];
        // first==0 은 "열 전체가 공기"다 — 바닐라 Heightmap.update 처럼 그대로 갱신한다(공허·스카이블록·파낸 열). 미프라임 열은 이후 rebuild 가 덮어쓴다.
        int y = worldY - minY;
        if (y <= first - 2) return;
        boolean isAir = stateId == ChunkSection.AIR || stateId == StateIds.VOID_AIR || stateId == StateIds.CAVE_AIR;
        if (!isAir) {
            if (y >= first) heights()[SURFACE_WG + index] = (short) (y + 1);
        } else if (first - 1 == y) {
            for (int i = y - 1; i >= 0; i--) {
                int below = getBlock(x, minY + i, z);
                if (below != ChunkSection.AIR && below != StateIds.VOID_AIR && below != StateIds.CAVE_AIR) {
                    heights()[SURFACE_WG + index] = (short) (i + 1);
                    return;
                }
            }
            heights()[SURFACE_WG + index] = 0;
        }
    }

    public int wgOceanFloorHeight(int x, int z) {
        int value = heights()[WG_OCEAN_FLOOR + z * 16 + x];
        if (value == UNSET_HEIGHT || value == 0) {
            return minY;
        }
        return minY + value;
    }

    /**
     * vanilla MOTION_BLOCKING(blocksMotion() || fluid) 미러 — surface[](WORLD_SURFACE, !isAir)와 달리
     * 유리·레일·토치·버튼·압력판 등 blocksMotion=false 블록은 바닥으로 세지 않는다(motionblocking-predicate task).
     * oceanFloor[]와 동일한 "invalidate to UNSET_HEIGHT + lazy 전체 재스캔" 패턴 — 증분 갱신 로직 없이도
     * setBlock/setGeneratedBlock/loadGenerated 시 무효화되면 다음 조회에서 항상 실제 블록 기준으로 재계산된다.
     */
    /** 저장용 OCEAN_FLOOR(blocksMotion) 높이맵 — 호출마다 계산. */
    public long[] oceanFloorHeightmap() {
        return packHeights(fixedHeights != null ? fixedHeights[OF] : knownHeights(OCEAN_FLOOR, TOP_OCEAN_FLOOR, new PaletteStorage[sectionCount]));
    }

    /** 저장용 MOTION_BLOCKING_NO_LEAVES 높이맵 — 호출마다 계산. */
    public long[] motionBlockingNoLeavesHeightmap() {
        if (fixedHeights != null) return packHeights(fixedHeights[MBNL]);
        PaletteStorage[] peek = new PaletteStorage[sectionCount];
        int[] h = knownHeights(MOTION_BLOCKING, TOP_MB, peek);
        for (int i = 0; i < 256; i++) h[i] = mbnlLocalY(h[i], i & 15, i >> 4, peek) + 1;
        return packHeights(h);
    }

    private long[] packHeights(int[] values) {
        BitStorage bs = new BitStorage(heightmapBits, 256);
        for (int i = 0; i < 256; i++) bs.set(i, values[i]);
        return bs.data();
    }

    /**
     * 한 높이맵의 256칸 사본. 모르는 칸은 블록에서 세어 적어 둔다. 압축해 둔 청크는 압축된 채 두고 읽는다 — 자동 저장이 멀리 있는 청크를
     * 한 바퀴 돌며 모두 다시 풀어 놓으면 그만큼이 한꺼번에 오래된 영역으로 넘어간다.
     */
    private int[] knownHeights(int kind, int top, PaletteStorage[] peek) {
        short[] h = peekHeights();
        int[] out = new int[256];
        boolean found = false;
        for (int i = 0; i < 256; i++) {
            int v = h[kind + i];
            if (v == UNSET_HEIGHT) {
                v = topLocalY(i & 15, i >> 4, top, peek) + 1;
                found = true;
            }
            out[i] = v;
        }
        if (found) {
            h = heights();
            for (int i = 0; i < 256; i++) h[kind + i] = (short) out[i];
        }
        return out;
    }

    /** 섹션 로컬 칸의 블록. peek 이 있으면 압축된 섹션은 사본만 풀어 거기서 읽는다. */
    private int blockAt(int sec, int idx, PaletteStorage[] peek) {
        if (peek != null) {
            if (peek[sec] == null && sections[sec].frozen()) peek[sec] = sections[sec].blocksReadCopy();
            if (peek[sec] != null) return peek[sec].get(idx);
        }
        return sections[sec].blockAt(idx);
    }

    public long[] motionBlockingHeightmap() {
        if (cachedMotionBlockingHeightmap != null) return cachedMotionBlockingHeightmap;
        cachedMotionBlockingHeightmap = packHeights(fixedHeights != null ? fixedHeights[MB] : knownHeights(MOTION_BLOCKING, TOP_MB, new PaletteStorage[sectionCount]));
        return cachedMotionBlockingHeightmap;
    }

    /** vanilla MOTION_BLOCKING_NO_LEAVES 최상단 블록 y (잎 제외) — 구조물 지면 높이용, 매 호출 스캔. */
    public int motionBlockingNoLeavesBlockY(int x, int z) {
        int[][] f = fixedHeights;
        if (f != null) return minY + f[MBNL][z * 16 + x] - 1;
        return minY + mbnlLocalY(motionBlockingHeightValue(x, z), x, z, null);
    }

    /**
     * MOTION_BLOCKING_NO_LEAVES 꼭대기의 (y - minY), 없으면 -1(PR #373 검토 R6). 술어가 MOTION_BLOCKING 의 부분집합이라 MB 꼭대기(지연 캐시) 위에는
     * 답이 없다 — MB 꼭대기가 잎이 아니면 그 칸이 답이고, 잎이면 그 아래부터만 훑는다. MB 캐시가 낡았을 수 있는 길(구역 직접 쓰기)에 대비해
     * MB 꼭대기 칸이 정말 MB 인지 확인하고 아니면 처음부터 훑는다(예전과 같은 답).
     */
    private int mbnlLocalY(int mb, int x, int z, PaletteStorage[] peek) {   // mb: MOTION_BLOCKING 의 첫 빈 칸 - minY
        if (mb <= 0) return topLocalY(x, z, TOP_MB_NO_LEAVES, peek);
        int top = mb - 1;
        int st = blockAt(top >> 4, cellIndex(x, top & 15, z), peek);
        if (!isMotionBlockingBlock(st)) return topLocalY(x, z, TOP_MB_NO_LEAVES, peek);
        if (!isLeaves(st)) return top;
        for (int y = top - 1; y >= 0; y--) {
            int v = blockAt(y >> 4, cellIndex(x, y & 15, z), peek);
            if (isMotionBlockingBlock(v) && !isLeaves(v)) return y;
        }
        return -1;
    }

    private static final int TOP_MB_NO_LEAVES = 0, TOP_MB = 1, TOP_OCEAN_FLOOR = 2, TOP_WORLD_SURFACE = 3;

    private static boolean topMatch(int kind, int st) {
        return switch (kind) {
            case TOP_MB_NO_LEAVES -> isMotionBlockingBlock(st) && !isLeaves(st);
            case TOP_MB -> isMotionBlockingBlock(st);
            case TOP_WORLD_SURFACE -> !ChunkSection.isAir(st);
            default -> isOceanFloorBlock(st);
        };
    }

    /**
     * 그 기둥에서 조건을 만족하는 가장 높은 칸의 (y - minY), 없으면 -1. 위에서 아래로 한 칸씩 getBlock 하던 것과 같은 결과를,
     * 섹션 단위로 읽는다 — 한 값뿐인 섹션(대부분 하늘 공기)은 값 하나로 판정하고 건너뛴다. scratch 는 열지 않는다.
     * 저장 스냅샷(region 스레드)이 기둥 256개 × 표면 위 수백 칸을 getBlock 으로 훑던 비용이 컸다.
     */
    private int topLocalY(int x, int z, int kind) { return topLocalY(x, z, kind, null); }

    private int topLocalY(int x, int z, int kind, PaletteStorage[] peek) {
        int column = z * 16 + x;
        for (int sec = sectionCount - 1; sec >= 0; sec--) {
            ChunkSection section = sections[sec];
            int uniform = section.uniformBlock();
            if (uniform >= 0) {
                if (topMatch(kind, uniform)) return sec * 16 + 15;
                continue;
            }
            for (int ly = 15; ly >= 0; ly--) {
                if (topMatch(kind, blockAt(sec, ly * 256 + column, peek))) return sec * 16 + ly;
            }
        }
        return -1;
    }

    private static volatile boolean[] leavesTable;

    private static boolean isLeaves(int stateId) {
        boolean[] t = leavesTable;
        if (t == null) {
            BlockRegistry reg = fluidRegistry();
            t = new boolean[reg.totalStateCount()];
            for (int i = 0; i < t.length; i++) {
                String key = reg.canonicalKeyOf(i);
                if (key == null) continue;
                int semi = key.indexOf(';');
                t[i] = (semi < 0 ? key : key.substring(0, semi)).endsWith("_leaves");
            }
            leavesTable = t;
        }
        return stateId >= 0 && stateId < t.length && t[stateId];
    }

    public int motionBlockingBlockY(int x, int z) {
        return minY + motionBlockingHeightValue(x, z) - 1;
    }

    private int motionBlockingHeightValue(int x, int z) {
        int index = z * 16 + x;
        int[][] f = fixedHeights;
        if (f != null) return f[MB][index];
        int value = heights()[MOTION_BLOCKING + index];
        if (value == UNSET_HEIGHT) {
            value = recomputeMotionBlockingHeight(x, z);
            heights()[MOTION_BLOCKING + index] = (short) value;
        }
        return value;
    }

    private int recomputeMotionBlockingHeight(int x, int z) {
        return topLocalY(x, z, TOP_MB) + 1;
    }

    /**
     * vanilla WORLD_SURFACE(isOpaque = not air) 미러 — surface[]는 updateSurface의 !isAir 술어로
     * 라이브 갱신되므로(§updateSurface 문서 참조) WORLD_SURFACE semantics와 동일한 소스다.
     */
    public long[] worldSurfaceHeightmap() {
        if (cachedWorldSurfaceHeightmap != null) return cachedWorldSurfaceHeightmap;
        BitStorage bs = new BitStorage(heightmapBits, 256);
        int[][] f = fixedHeights;
        short[] h = f != null ? null : peekHeights();
        for (int i = 0; i < 256; i++) bs.set(i, f != null ? f[WS][i] : h[SURFACE + i]);
        cachedWorldSurfaceHeightmap = bs.data();
        return cachedWorldSurfaceHeightmap;
    }

    private int recomputeOceanFloorHeight(int x, int z) {
        return topLocalY(x, z, TOP_OCEAN_FLOOR) + 1;
    }

    // ------------------------------------------------------------------ 고정 하이트맵(N2b 설계 3.5)
    // 보통 모드의 하이트맵은 "지금 블록에서" 나온다(WORLD_SURFACE 라이브, OCEAN_FLOOR·MOTION_BLOCKING 지연, MBNL 매번). 블록이 setBlock 으로만
    // 바뀌면 바닐라 증분 갱신(Heightmap.update)과 같다. 그러나 섹션 원시 쓰기(NMS LevelChunkSection.setBlockState·컨테이너 set·섹션 교체)는
    // 바닐라에서 하이트맵을 고치지 않고, Heightmap.setRawData 는 아무 값이나 넣으며, 디스크의 낡은 하이트맵은 로드 뒤에도 그대로 쓰인다.
    // 그런 청크는 고정 모드로 들어가 네 종류를 배열로 들고 바닐라 Heightmap.update 포팅으로만 고친다(저장 → 다시 읽기에도 이어진다).
    // 주인 스레드 전용. 값 = 첫 빈 y - minY(바닐라 Heightmap.data 와 같은 값).

    /** fixedHeights 의 종류 자리(HeightmapType 순서와 같다). */
    private static final int WS = 0, OF = 1, MB = 2, MBNL = 3;

    /** 고정 하이트맵 [종류][z*16+x], 보통 모드면 null. */
    private int[][] fixedHeights;

    private static int[][] copyFixed(int[][] f) {
        if (f == null) return null;
        int[][] c = new int[f.length][];
        for (int i = 0; i < f.length; i++) c[i] = f[i].clone();
        return c;
    }

    /** 섹션 로컬 칸 번호(바닐라 YZX). */
    private static int cellIndex(int x, int localY, int z) { return localY * 256 + z * 16 + x; }

    /** 고정 하이트맵 모드인가. */
    public boolean heightmapsFixed() { return fixedHeights != null; }

    /** 바닐라 하이트맵 저장 배열의 long 수(SimpleBitStorage: 값 256개, 칸당 heightmapBits 비트, long 을 넘지 않게). */
    public int heightmapRawLength() {
        int perLong = 64 / heightmapBits;
        return (256 + perLong - 1) / perLong;
    }

    /** 보통 모드(fixedHeights == null)의 네 종류 값 — 지연 계산 칸은 이참에 채워 둔다(로드 때 비교 비용이 나중 조회로 돌아온다). */
    private int[][] currentHeights() {
        assert fixedHeights == null;
        int[][] h = new int[4][256];
        for (int i = 0; i < 256; i++) {
            int x = i & 15, z = i >> 4;
            h[WS][i] = heights()[SURFACE + i];
            h[OF][i] = oceanFloorBlockY(x, z) - minY + 1;
            h[MB][i] = motionBlockingHeightValue(x, z);
            h[MBNL][i] = mbnlLocalY(h[MB][i], x, z, null) + 1;
        }
        return h;
    }

    /**
     * 고정 모드로 들어간다(이미 고정이면 아무것도 안 함): 지금 값 네 종류를 그대로 실체화한다. 그 순간의 값은 바닐라 하이트맵과 같다 —
     * 그때까지 블록은 setBlock(= 바닐라 증분 갱신과 같음)으로만 바뀌었고, 낡은 저장값으로 로드된 청크는 이미 고정이다.
     */
    public void fixHeightmaps() {
        if (fixedHeights == null) fixedHeights = currentHeights();
    }

    /** 바닐라 Heightmap.Types 술어(종류 자리별). */
    private static boolean heightmapPredicate(int kind, int stateId) {
        return switch (kind) {
            case WS -> !ChunkSection.isAir(stateId);                           // NOT_AIR
            case OF -> isOceanFloorBlock(stateId);                             // blocksMotion
            case MB -> isMotionBlockingBlock(stateId);                         // blocksMotion || 유체
            default -> isMotionBlockingBlock(stateId) && !isLeaves(stateId);   // 위에서 잎(LeavesBlock) 제외
        };
    }

    /**
     * 바닐라 LevelChunk.getBlockState 처럼 읽는다 — 섹션이 바닐라 hasOnlyAir(nonEmptyBlockCount == 0)면 칸과 상관없이 공기. 블록 컨테이너 원시 쓰기로
     * 칸과 개수가 어긋난 섹션에서만 칸 값과 다르다. 하이트맵 갱신·prime 의 아래로 훑기가 쓴다. 높이 밖은 공기(바닐라 — setRawData 로 높이보다 큰 값을
     * 넣은 뒤 update 가 그 위에서 내려올 수 있다).
     */
    private int vanillaChunkBlock(int x, int worldY, int z) {
        int local = worldY - minY;
        if (local < 0 || local >= sectionCount * 16) return ChunkSection.AIR;
        ChunkSection s = sections[local >> 4];
        return s.vanillaHasOnlyAir() ? ChunkSection.AIR : s.getBlock(x, local & 15, z);
    }

    /** 바닐라 Heightmap.update(x, y, z, state) 그대로(kind 자리). 값이 바뀌면 true. 고정 모드 전용. */
    private boolean fixedUpdate(int kind, int x, int worldY, int z, int stateId) {
        int[] h = fixedHeights[kind];
        int index = z * 16 + x;
        int first = h[index];
        int y = worldY - minY;
        if (y <= first - 2) return false;
        if (heightmapPredicate(kind, stateId)) {
            if (y >= first) {
                // 바닐라 setHeight → SimpleBitStorage.set 범위 검사(저장 전에 던진다 — 받아 두면 저장·패킷 때 비트가 잘린다)
                long max = (1L << heightmapBits) - 1L, v = y + 1L;
                if (v < 0 || v > max) {
                    throw new IllegalArgumentException(String.format("The value %s is not in the specified inclusive range of %s to %s", v, 0L, max));
                }
                h[index] = y + 1;
                return true;
            }
        } else if (first - 1 == y) {
            for (int j = y - 1; j >= 0; j--) {
                if (heightmapPredicate(kind, vanillaChunkBlock(x, minY + j, z))) {
                    h[index] = j + 1;
                    return true;
                }
            }
            h[index] = 0;
            return true;
        }
        return false;
    }

    /** 바닐라 LevelChunk.setBlockState 의 하이트맵 넷 갱신(MOTION_BLOCKING, MBNL, OCEAN_FLOOR, WORLD_SURFACE 순 — 서로 독립). */
    private void fixedUpdateAll(int x, int worldY, int z, int stateId) {
        fixedUpdate(MB, x, worldY, z, stateId);
        fixedUpdate(MBNL, x, worldY, z, stateId);
        fixedUpdate(OF, x, worldY, z, stateId);
        fixedUpdate(WS, x, worldY, z, stateId);
    }

    /**
     * NMS Heightmap.update(x, y, z, state) 를 플러그인이 직접 부를 때(바닐라 그대로 — 주어진 상태로 술어를 보고, 내려갈 때만 칸을 읽는다).
     * 고정 모드로 들어간다. 값이 바뀌면 true(바닐라 반환값).
     */
    public boolean heightmapUpdate(HeightmapType type, int x, int worldY, int z, int stateId) {
        fixHeightmaps();
        boolean changed = fixedUpdate(type.ordinal(), x, worldY, z, stateId);
        if (changed) touch();
        return changed;
    }

    /**
     * 바닐라 primeHeightmaps(그 종류 하나)를 h 에: 바닐라 hasOnlyAir 가 아닌 가장 높은 섹션의 맨 위부터 아래로, 술어를 처음 만족하는 칸 y + 1.
     * 바닐라 그대로 <b>못 찾은 열은 원래 값을 둔다</b>(prime 은 찾은 열에만 setHeight — 새 하이트맵이면 0, setRawData 길이 틀림이면 옛 값).
     */
    private void primeOne(int kind, int[] h) {
        int top = -1;
        for (int i = sectionCount - 1; i >= 0; i--) if (!sections[i].vanillaHasOnlyAir()) { top = i; break; }
        if (top < 0) return;
        for (int i = 0; i < 256; i++) {
            int x = i & 15, z = i >> 4;
            for (int y = top * 16 + 15; y >= 0; y--) {
                if (heightmapPredicate(kind, vanillaChunkBlock(x, minY + y, z))) {
                    h[i] = y + 1;
                    break;
                }
            }
        }
    }

    /**
     * NMS Heightmap.setRawData(chunk, type, raw): 길이가 바닐라 배열과 같으면 그 값을 그대로(검사 없이), 다르면 그 종류만 지금 블록에서 prime 하고
     * false(바닐라는 경고를 남긴다 — 위치를 아는 부르는 쪽이 남긴다). 고정 모드로 들어간다. 저장 표시는 하지 않는다(바닐라도 안 한다).
     */
    public boolean setHeightmapRaw(HeightmapType type, long[] raw) {
        fixHeightmaps();
        int kind = type.ordinal();
        boolean ok = raw.length == heightmapRawLength();
        if (ok) {
            BitStorage bs = BitStorage.wrap(heightmapBits, 256, raw);
            int[] h = fixedHeights[kind];
            for (int i = 0; i < 256; i++) h[i] = bs.get(i);
        } else {
            primeOne(kind, fixedHeights[kind]);
        }
        touch();
        return ok;
    }

    /**
     * 디스크 청크를 읽은 뒤(블록을 다 넣고 표면을 다시 만든 다음, 공개 전): 저장된 하이트맵(HeightmapType 순서, 없으면 null)을 바닐라 로드처럼 받는다 —
     * 길이가 맞는 저장값은 그대로, 없거나 길이가 틀린 종류는 지금 블록에서(prime). 그 결과가 지금 블록에서 계산한 값과 하나라도 다르면 고정 모드로
     * 시작하고(바닐라·Paper 가 남긴 낡은 하이트맵, 원시 쓰기 뒤 저장된 청크), 같으면 보통 모드 그대로(설계 R7). 길이가 틀린 종류를 돌려준다(경고용).
     */
    public java.util.List<HeightmapType> adoptStoredHeightmaps(long[][] stored) {
        java.util.List<HeightmapType> bad = new java.util.ArrayList<>(0);
        if (fixedHeights != null) throw new IllegalStateException("the heightmaps are already fixed - call this right after loading only");
        int[][] now = currentHeights();
        int[][] merged = null;
        HeightmapType[] types = HeightmapType.values();
        for (int k = 0; k < 4; k++) {
            long[] raw = stored == null || k >= stored.length ? null : stored[k];
            if (raw == null) continue;
            if (raw.length != heightmapRawLength()) {
                bad.add(types[k]);
                continue;
            }
            BitStorage bs = BitStorage.wrap(heightmapBits, 256, raw);
            int[] h = now[k];
            for (int i = 0; i < 256; i++) {
                int v = bs.get(i);
                if (v != h[i]) {
                    if (merged == null) merged = now;
                    h[i] = v;
                }
            }
        }
        if (merged != null) {
            fixedHeights = merged;
            touch();
        }
        return bad;
    }

    /** Heightmap.Types.MOTION_BLOCKING 술어(평지 층 판정 — FlatLevelGeneratorSettings.adjustGenerationSettings 가 쓴다). */
    public static boolean motionBlocking(int stateId) { return isMotionBlockingBlock(stateId); }

    /**
     * vanilla MOTION_BLOCKING 술어 {@code state.blocksMotion() || !state.getFluidState().isEmpty()}.
     * blocksMotion은 바닐라에서 export한 정확한 값(BlockAttrs)이고, 유체 상태는 물/용암·버블 기둥·켈프·해초·waterlogged 블록이다.
     */
    private static boolean isMotionBlockingBlock(int stateId) {
        boolean[] t = motionBlockingTable;
        if (t == null) {
            // blocksMotion || fluid 를 상태별 한 표로 합쳐 둔다(같은 술어, 조회 1회).
            boolean[] motion = blocksMotionTable();
            boolean[] fluid = hasFluidTable();
            t = new boolean[Math.max(motion.length, fluid.length)];
            for (int i = 0; i < t.length; i++) {
                t[i] = (i < motion.length && motion[i]) || (i < fluid.length && fluid[i]);
            }
            motionBlockingTable = t;
        }
        return stateId >= 0 && stateId < t.length && t[stateId];
    }

    private static volatile boolean[] motionBlockingTable;

    /**
     * vanilla OCEAN_FLOOR/OCEAN_FLOOR_WG 술어 {@code BlockBehaviour.BlockStateBase::blocksMotion}.
     * 잎·통나무는 포함이고 덩굴·묘목·꽃·카펫류·수중 식물은 제외라서 surface_water_depth_filter(WORLD_SURFACE − OCEAN_FLOOR)와
     * 나무/식생 배치 후보 판정이 바닐라와 같아진다.
     */
    private static boolean isOceanFloorBlock(int stateId) {
        boolean[] table = blocksMotionTable();
        return stateId >= 0 && stateId < table.length && table[stateId];
    }

    private static volatile boolean[] blocksMotionTable;
    private static volatile boolean[] hasFluidTable;

    private static boolean[] blocksMotionTable() {
        boolean[] t = blocksMotionTable;
        if (t == null) {
            BlockAttrs attrs = BlockAttrs.get();
            int n = fluidRegistry().totalStateCount();
            t = new boolean[n];
            for (int i = 0; i < n; i++) t[i] = attrs.blocksMotion(i);
            blocksMotionTable = t;
        }
        return t;
    }

    private static boolean[] hasFluidTable() {
        boolean[] t = hasFluidTable;
        if (t == null) {
            BlockRegistry r = fluidRegistry();
            int n = r.totalStateCount();
            t = new boolean[n];
            for (int i = 0; i < n; i++) {
                String key = r.canonicalKeyOf(i);
                if (key == null) continue;
                int semi = key.indexOf(';');
                String name = semi < 0 ? key : key.substring(0, semi);
                t[i] = switch (name) {
                    case "minecraft:water", "minecraft:lava", "minecraft:bubble_column", "minecraft:kelp",
                         "minecraft:kelp_plant", "minecraft:seagrass", "minecraft:tall_seagrass" -> true;
                    default -> semi >= 0 && key.indexOf("waterlogged=true", semi) >= 0;
                };
            }
            hasFluidTable = t;
        }
        return t;
    }

    // 높이맵 술어 표를 만들 때 쓰는 지연 로드 레지스트리(ChunkColumn은 생성자에 registry를 받지 않는 기존 설계라, 다른 곳들처럼
    // 명시적 주입 대신 FurnaceMain과 동일 리소스를 1회 지연 로드해 재사용한다).
    private static volatile BlockRegistry fluidRegistry;

    private static BlockRegistry fluidRegistry() {
        BlockRegistry r = fluidRegistry;
        if (r == null) {
            r = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
            fluidRegistry = r;
        }
        return r;
    }

}
