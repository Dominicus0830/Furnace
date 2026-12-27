package net.minecraft.world.level.lighting;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import org.domi.furnace.compat.nms.NmsPaperBody;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 빛 엔진 한 층(Mojang 이름 shim, NMS shim 5d). 서버의 빛 계산은 서버가 region 마다 하고 이 클래스를 쓰지 않는다. Paper 도 1.21.1 에서는 서버 빛을
 * 이 클래스로 계산하지 않고(별빛 엔진) 클래스만 남겨 둔다. 그래서 여기 있는 것은 두 가지다: Axiom 이 섹션에 직접 쓴 뒤 빛을 다시 계산할지 고르는 판정
 * ({@link #hasDifferentLightProperties})과, 플러그인이 자기 청크 묶음으로 엔진을 직접 만들어 돌릴 때 Paper 몸통이 읽고 쓰는 칸들(2026-12-23,
 * 값은 모두 그 엔진 객체 안에만 있다).
 */
@org.domi.furnace.compat.nms.NmsFrameCtorOnly   // 블록빛·하늘빛 엔진 ref 틀이 ShimCtor 를 요구할 뿐, 객체는 바닐라 생성자로 만든다
class LightEngine {

    /** 바닐라: 가장 밝은 값. */
    public static final int MAX_LEVEL = 15;
    /** 바닐라: 빛이 한 칸 갈 때 적어도 줄어드는 값. */
    protected static final int MIN_OPACITY = 1;
    /** 바닐라: 둘레의 빛을 끌어오라는 줄기 항목 — 아래 4비트가 세기(1), 그 위 6비트가 여섯 쪽 모두({@code QueueEntry.decreaseAllDirections(1)} 의 값). */
    protected static final long PULL_LIGHT_IN_ENTRY = 0b111111_0001L;
    protected static final Direction[] PROPAGATION_DIRECTIONS = Direction.values();
    /** 바닐라 처음 크기·갈무리 크기. */
    private static final int MIN_QUEUE_SIZE = 512, CACHE_SIZE = 2;

    protected final LightChunkGetter chunkSource;
    protected final S storage;
    private final LongOpenHashSet blockNodesToCheck = new LongOpenHashSet(MIN_QUEUE_SIZE, 0.5F);
    private final LongArrayFIFOQueue decreaseQueue = new LongArrayFIFOQueue();
    private final LongArrayFIFOQueue increaseQueue = new LongArrayFIFOQueue();
    private final BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
    private final long[] lastChunkPos = new long[CACHE_SIZE];
    private final LightChunk[] lastChunk = new LightChunk[CACHE_SIZE];

    protected LightEngine(LightChunkGetter chunkSource, S storage) {
        this.chunkSource = chunkSource;
        this.storage = storage;
        clearChunkCache();
    }

    /** 컴파일 틀 전용(바닐라에 없음) — 실행 때 객체는 위의 생성자로만 만든다. */
    protected LightEngine(org.domi.furnace.compat.nms.ShimCtor tag) {
        this.chunkSource = null;
        this.storage = null;
    }

    /** 바닐라: 가까이서 물은 청크 갈무리를 비운다(청크는 다음 계산에서 다시 찾는다). */
    private void clearChunkCache() {
        java.util.Arrays.fill(lastChunkPos, net.minecraft.world.level.ChunkPos.INVALID_CHUNK_POS);
        java.util.Arrays.fill(lastChunk, null);
    }

    /**
     * 바닐라: 두 상태의 빛 성질이 다른가 — 같은 객체면 거짓, 아니면 빛 가림 정도나 빛 세기가 다르거나 어느 한쪽이 빛 가림에 모양을 쓰면 참.
     * 서버 빛 엔진의 같은 판정(LightTables.hasDifferentLightProperties)과 같은 표를 읽는다.
     */
    public static boolean hasDifferentLightProperties(BlockGetter level, BlockPos pos, BlockState oldState, BlockState newState) {
        if (oldState == newState) return false;
        return newState.getLightBlock(level, pos) != oldState.getLightBlock(level, pos) || newState.getLightEmission() != oldState.getLightEmission()
                || newState.useShapeForLightOcclusion() || oldState.useShapeForLightOcclusion();
    }

    // 바닐라 층 듣기 메서드 — 모두 이 객체의 저장소({@link #storage})와 큐만 읽고 쓴다. 몸통은 Paper 것을 그대로 옮긴다(NmsPaperBody).

    @Override
    public void checkBlock(BlockPos pos) { ownCheckBlock(pos); }

    @NmsPaperBody("checkBlock")
    private void ownCheckBlock(BlockPos pos) { throw noBody("checkBlock"); }

    @Override
    public boolean hasLightWork() { return ownHasLightWork(); }

    @NmsPaperBody("hasLightWork")
    private boolean ownHasLightWork() { throw noBody("hasLightWork"); }

    @Override
    public int runLightUpdates() { return ownRunLightUpdates(); }

    @NmsPaperBody("runLightUpdates")
    private int ownRunLightUpdates() { throw noBody("runLightUpdates"); }

    @Override
    public void updateSectionStatus(SectionPos pos, boolean notReady) { ownUpdateSectionStatus(pos, notReady); }

    @NmsPaperBody("updateSectionStatus")
    private void ownUpdateSectionStatus(SectionPos pos, boolean notReady) { throw noBody("updateSectionStatus"); }

    @Override
    public void setLightEnabled(ChunkPos pos, boolean retainData) { ownSetLightEnabled(pos, retainData); }

    @NmsPaperBody("setLightEnabled")
    private void ownSetLightEnabled(ChunkPos pos, boolean retainData) { throw noBody("setLightEnabled"); }

    @Override
    public DataLayer getDataLayerData(SectionPos pos) { return ownGetDataLayerData(pos); }

    @NmsPaperBody("getDataLayerData")
    private DataLayer ownGetDataLayerData(SectionPos pos) { throw noBody("getDataLayerData"); }

    @Override
    public int getLightValue(BlockPos pos) { return ownGetLightValue(pos); }

    @NmsPaperBody("getLightValue")
    private int ownGetLightValue(BlockPos pos) { throw noBody("getLightValue"); }

    private static UnsupportedNmsCall noBody(String method) {
        return new UnsupportedNmsCall("LightEngine#" + method, "an engine made by a plugin needs the Paper method bodies of the full shells");
    }
}
