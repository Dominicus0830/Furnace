package net.minecraft.world.level.chunk;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.domi.furnace.compat.nms.NmsChunks;

/**
 * 로드된 청크 shim(Mojang 이름, N2a): 서버 청크의 <b>보기</b>({@link ChunkAccess} 참고). {@code ServerLevel#getChunk} 등이 돌려준다.
 * 블록 쓰기 {@link #setBlockState} 는 바닐라처럼 그 칸만 바꾼다(이웃·모양 갱신, 클라이언트 알림, POI 없음 — 블록 자체의 놓기·치우기 반응, 블록 엔티티,
 * 빛, 하이트맵, 저장 표시는 바닐라대로). 블록 엔티티는 읽기·만들기(IMMEDIATE)·지우기가 있고(T-198 — 보기는 서버 블록 엔티티에 묶인다), 틱 상태
 * (getFullStatus)는 바닐라 티켓 값(T-204), 엔티티는 아직 없다. 다른 스레드에서 읽으면 공개 스냅샷과 자기 쓰기(N2b-3·4), 다른 스레드의 쓰기는 거울 일지로 주인이 재생한다(N2b-4,
 * {@link ChunkAccess} 참고). 청크가 내려가면 이 shim 의 섹션은 그 순간 내용으로 굳는다(바닐라: 떨어진 LevelChunk).
 */
class LevelChunk {

    /** 이 청크의 월드(Paper 는 공개 필드 — 어댑터가 바로 읽는다). */
    public final net.minecraft.server.level.ServerLevel level;
    /**
     * Paper: 청크 시스템이 올려 둔 동안 참. Furnace 는 이 보기를 로드된 청크로만 만들므로 참으로 시작한다(내린 뒤 옛 보기도 참으로 남는다 —
     * 내림 여부는 {@code getLevel().hasChunk} 로 본다).
     */
    public boolean loaded = true;
    /** 바닐라: 참이면 저장하지 않는다. Furnace 는 이 필드를 보지 않는다(받기만 한다 — 설계 3.8). */
    public boolean mustNotSave;

    /** Furnace: 플러그인이 직접 만든 청크({@link #furnaceLoose()})의 예약 틱, 저장된 청크의 예약 틱(처음 물을 때 읽는다), 로드된 청크의 보기(처음 물을 때 만든다). */
    private volatile net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.block.Block> furnaceBlockTicks;
    private volatile net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.material.Fluid> furnaceFluidTicks;
    /** Furnace: 월드에 없는 청크의 게임 이벤트 듣는 이(구역 → 목록). */
    private java.util.Map<Integer, net.minecraft.world.level.gameevent.GameEventListenerRegistry> furnaceListeners;
    /** Furnace: 직접 만든 청크에 넘긴 마무리 일과 단계. */
    private PostLoadProcessor furnacePostLoad;
    private java.util.function.Supplier<net.minecraft.server.level.FullChunkStatus> furnaceFullStatus;

    /** 바닐라: 청크를 월드에 올린 뒤 한 번 하는 일. */
    @FunctionalInterface
    public interface PostLoadProcessor {
        void run(LevelChunk chunk);
    }

    /** 바닐라 생성자 — 플러그인이 직접 만드는 빈 청크. 서버 청크와 이어지지 않는다({@link FurnaceLooseLevelChunk}). */
    public LevelChunk(Level level, net.minecraft.world.level.ChunkPos pos) {
        this(level, pos, UpgradeData.EMPTY, new net.minecraft.world.ticks.LevelChunkTicks<>(), new net.minecraft.world.ticks.LevelChunkTicks<>(), 0L, null, null, null);
    }

    /** 바닐라 생성자: 넘긴 섹션·예약 틱을 그대로 쥔 청크. */
    public LevelChunk(Level level, net.minecraft.world.level.ChunkPos pos, UpgradeData upgradeData,
                      net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.block.Block> blockTicks,
                      net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.material.Fluid> fluidTicks, long inhabitedTime,
                      LevelChunkSection[] sections, PostLoadProcessor postLoad, net.minecraft.world.level.levelgen.blending.BlendingData blendingData) {
        super(pos, upgradeData, level, net.minecraft.server.MinecraftServer.getServer().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME),
                inhabitedTime, sections, blendingData);
        this.loaded = false;
        this.level = (net.minecraft.server.level.ServerLevel) level;
        this.furnaceBlockTicks = blockTicks;
        this.furnaceFluidTicks = fluidTicks;
        this.furnacePostLoad = postLoad;
        this.blockEntities = super.blockEntities;
        for (var t : net.minecraft.world.level.levelgen.Heightmap.Types.values()) {
            if (t.keepAfterWorldgen()) heightmaps.put(t, new net.minecraft.world.level.levelgen.Heightmap(this, t));
        }
    }

    /** 바닐라 생성자: 생성 중 청크를 다 만든 청크로 옮긴다(섹션·예약 틱·블록 엔티티·구조물·하이트맵·빛). */
    public LevelChunk(net.minecraft.server.level.ServerLevel level, ProtoChunk from, PostLoadProcessor postLoad) {
        this(level, from.getPos(), from.upgradeData, from.unpackBlockTicks(), from.unpackFluidTicks(), from.getInhabitedTime(), from.getSections(), postLoad,
                from.getBlendingData());
        for (var be : java.util.List.copyOf(from.getBlockEntities().values())) addAndRegisterBlockEntity(be);
        pendingBlockEntities.putAll(from.getBlockEntityNbts());
        System.arraycopy(from.postProcessing, 0, postProcessing, 0, postProcessing.length);
        setAllStarts(from.getAllStarts());
        setAllReferences(from.getAllReferences());
        for (var e : from.getHeightmaps()) {
            if (e.getKey().keepAfterWorldgen()) heightmaps.get(e.getKey()).setRawData(this, e.getKey(), e.getValue().getRawData());
        }
        setLightCorrect(from.isLightCorrect());
        skyLightSources = from.getSkyLightSources();
        setBlockNibbles(from.getBlockNibbles());
        setSkyNibbles(from.getSkyNibbles());
        setSkyEmptinessMap(from.getSkyEmptinessMap());
        setBlockEmptinessMap(from.getBlockEmptinessMap());
        setUnsaved(true);
    }

    private LevelChunk(Level level, int chunkX, int chunkZ, org.domi.furnace.api.internal.ChunkInternals.ChunkView fixed) {
        super(level.getWorld().furnaceHandle(), chunkX, chunkZ, fixed);
        this.loaded = fixed == null;
        this.level = (net.minecraft.server.level.ServerLevel) level;
        this.blockEntities = furnaceLiveTable();
    }

    /** 호환 모듈 전용: 로드된 청크의 새 보기(로드 여부는 부르는 쪽이 확인한다). 정체성 캐시({@code NmsChunks.loadedChunk})만 부른다. */
    public static LevelChunk furnaceView(Level level, int chunkX, int chunkZ) { return new LevelChunk(level, chunkX, chunkZ, null); }

    /**
     * 호환 모듈 전용: 디스크에 저장된 다 만든 청크(월드에 올리지 않은 것)의 LevelChunk — 바닐라 ChunkSerializer.read 가 {@link ImposterProtoChunk} 안에 만드는 것의 자리.
     * 내용은 읽은 순간 그대로이고 쓰기는 이 객체에만 남는다(Paper 는 그 청크를 이어서 올리면 쓴 것이 남는다).
     */
    public static LevelChunk furnaceStored(Level level, int chunkX, int chunkZ, org.domi.furnace.api.internal.ChunkInternals.ChunkView stored) {
        return new LevelChunk(level, chunkX, chunkZ, java.util.Objects.requireNonNull(stored, "stored"));
    }

    public Level getLevel() { return level; }

    // ------------------------------------------------------------------ 이웃 청크(Paper: 둘레 3청크까지 적어 둔 표 — Furnace 는 물을 때 서버에서 본다)

    private static void furnaceNeighbour(int relativeX, int relativeZ) {
        if (Math.max(Math.abs(relativeX), Math.abs(relativeZ)) > 3) throw new ArrayIndexOutOfBoundsException("neighbour " + relativeX + ", " + relativeZ);
    }

    /** Paper: 그만큼 떨어진 청크(0,0 은 자기)가 올라와 있으면 그 청크, 아니면 null. 자기가 내려갔으면 모두 null 이다. */
    public final LevelChunk getRelativeNeighbourIfLoaded(int relativeX, int relativeZ) {
        furnaceNeighbour(relativeX, relativeZ);
        var at = getPos();
        var chunks = level.getChunkSource();
        return chunks.getChunkNow(at.x, at.z) != this ? null : chunks.getChunkNow(at.x + relativeX, at.z + relativeZ);
    }

    public final boolean isNeighbourLoaded(int relativeX, int relativeZ) {
        furnaceNeighbour(relativeX, relativeZ);
        var at = getPos();
        var chunks = level.getChunkSource();
        return chunks.getChunkNow(at.x, at.z) == this && chunks.hasChunk(at.x + relativeX, at.z + relativeZ);
    }

    /** Paper: 자기 자리(0,0)도 표에 있어 올라와 있는 동안 참이다. */
    public final boolean isAnyNeighborsLoaded() { return isNeighbourLoaded(0, 0); }

    public final boolean areNeighboursLoaded(int radius) {
        if (radius < 0 || radius > 3) throw new IllegalArgumentException("Radius not recognized: " + radius);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) if (!isNeighbourLoaded(dx, dz)) return false;
        }
        return true;
    }

    /** Paper: 둘레 플레이어 표에서 가장 가까운 플레이어({@link Level#getNearestPlayer} 와 같다). */
    public net.minecraft.server.level.ServerPlayer findNearestPlayer(double sourceX, double sourceY, double sourceZ, double maxRange,
            java.util.function.Predicate<net.minecraft.world.entity.Entity> predicate) {
        return level.getNearestPlayer(null, sourceX, sourceY, sourceZ, maxRange, predicate);
    }

    public void getNearestPlayers(double sourceX, double sourceY, double sourceZ, java.util.function.Predicate<net.minecraft.world.entity.Entity> predicate, double range,
            java.util.List<net.minecraft.server.level.ServerPlayer> ret) {
        ret.addAll(level.getNearbyPlayers(null, sourceX, sourceY, sourceZ, range, predicate));
    }

    /**
     * 높이 밖·공기뿐인 섹션은 minecraft:air(바닐라 LevelChunk.getBlockState — 섹션의 바닐라 hasOnlyAir(nonEmptyBlockCount == 0)를 본다. 동굴 공기만
     * 있는 섹션도 air 를 주고, 컨테이너 원시 쓰기로 개수가 0 인 채 블록이 든 섹션도 바닐라처럼 air 를 준다).
     */
    @Override
    public BlockState getBlockState(BlockPos pos) {
        int y = pos.getY();
        if (isOutsideBuildHeight(y)) return Blocks.AIR.defaultBlockState();
        if (furnaceLoose()) return FurnaceLooseLevelChunk.getBlockState(this, pos);
        if (!furnaceMirror.dead()) {
            var b = NmsChunks.bridge();
            Object mine = b.ownedColumn(furnaceWorld, chunkPos.x, chunkPos.z);
            if (mine != null && b.columnShim(mine) != this) mine = null;   // 옛 로드의 shim
            // 이미 가진 청크이고 들여올 쓰기도 없다: 한 번 찾은 컬럼에서 바로(들여왔으면 그 반응이 컬럼을 갈았을 수 있어 아래에서 다시 찾는다)
            if (mine != null && !furnaceMirror.ownerSync(getSectionIndex(y))) return NmsChunks.state(b.columnVanillaState(mine, pos.getX(), y, pos.getZ()));
            if (furnaceOwner()) return NmsChunks.state(furnaceVanillaStateIdAt(pos.getX(), y, pos.getZ()));   // 맞춘 뒤 살아 있는 값
        }
        // 다른 스레드·내린 청크: 바닐라처럼 섹션 배열을 거친다 — 플러그인이 넣은 섹션·자기 쓰기·떼어 낸 내용을 그대로 읽는다(N2b-4)
        LevelChunkSection s = sections[getSectionIndex(y)];
        if (s == null || s.hasOnlyAir()) return Blocks.AIR.defaultBlockState();
        return s.getBlockState(pos.getX() & 15, y & 15, pos.getZ() & 15);
    }

    /** 호환 모듈 전용: 주인 스레드가 이미 찾은 이 청크의 컬럼({@code ChunkInternals#ownedColumn})에서 읽는 {@link #getBlockState}. y 는 높이 안. */
    public BlockState furnaceOwnedState(Object column, BlockPos pos) {
        int y = pos.getY();
        if (furnaceMirror.dead() || furnaceMirror.ownerSync(getSectionIndex(y))) return getBlockState(pos);
        return NmsChunks.state(NmsChunks.bridge().columnVanillaState(column, pos.getX(), y, pos.getZ()));
    }

    public FluidState getFluidState(int x, int y, int z) { return getBlockState(new BlockPos(x, y, z)).getFluidState(); }

    /**
     * 바닐라 LevelChunk.setBlockState 그대로(서버의 바닐라 포팅): 그 칸만 바꾸고 옛 상태를 돌려준다. 이웃·모양 갱신, 클라이언트 알림, POI 갱신은 없다.
     * 같은 상태·공기뿐인 섹션에 공기류·치우기 반응이 칸을 갈아 치움이면 null. 높이 밖이면 바닐라는 섹션 배열 밖 예외지만 여기서는 null.
     */
    public BlockState setBlockState(BlockPos pos, BlockState state, boolean moved) { return setBlockState(pos, state, moved, true); }

    /**
     * Paper LevelChunk.setBlockState(pos, state, moved, doPlace): doPlace 가 거짓이면 새 블록의 놓기 반응(onPlace)을 건너뛴다(블록 엔티티는 그대로 만든다 —
     * Paper 와 같다). 그 밖은 3인자 판과 같다(다른 스레드는 거울 일지 — 재생도 놓기 반응을 건너뛴다). 플러그인이 넣은 떨어진 섹션에는 반응이 없다.
     */
    public BlockState setBlockState(BlockPos pos, BlockState state, boolean moved, boolean doPlace) {
        int y = pos.getY();
        if (isOutsideBuildHeight(y)) return null;
        if (furnaceLoose()) return FurnaceLooseLevelChunk.setBlockState(this, pos, state);
        int slot = getSectionIndex(y);
        if (!furnaceMirror.dead() && furnaceOwner()) {
            furnaceMirror.ownerSync(slot);
            int old = NmsChunks.bridge().setBlockStateNow(furnaceWorld, pos.getX(), y, pos.getZ(), state.furnaceStateId(), moved, doPlace);
            return old < 0 ? null : NmsChunks.state(old);
        }
        // 다른 스레드(N2b-4, 결정 D1): 바닐라처럼 그 자리 섹션을 본다. 서버 섹션의 보기면 일지에 쌓아 주인이 바닐라 LevelChunk.setBlockState 를 그대로 재생한다
        // (블록 엔티티·빛·하이트맵·저장 표시까지). 플러그인이 넣은 떨어진 섹션이면 그 섹션에 쓴다(들여오기가 가져간다 — 그 밖 부수 효과는 없다).
        LevelChunkSection s = sections[slot];
        if (s == null) return null;
        if (s.hasOnlyAir() && state.isAir()) return null;
        int x = pos.getX(), z = pos.getZ();
        if (!furnaceMirror.dead() && s.furnaceChunk() == this && s.furnaceIndex() == slot && s.getStates().furnaceLiveNow()) {
            BlockState old = s.getBlockState(x & 15, y & 15, z & 15);
            if (old == state) return null;
            if (furnaceMirror.chunkSet(s, slot, x, y, z, state.furnaceStateId(), old.furnaceStateId(), moved, doPlace)) return old;
            // 그 사이 그 섹션이 배열에서 빠져 떼어 내졌다 — 아래 바닐라 길로 그 섹션에(PR #396 검토 R2)
        }
        BlockState old = s.setBlockState(x & 15, y & 15, z & 15, state);
        return old == state ? null : old;
    }

    /**
     * 바닐라 LevelChunk.getFullStatus: 청크 홀더의 단계(바닐라 티켓 레벨 — Paper 는 플레이어 티켓을 시뮬레이션 거리로 걸어 다를 수 있다, T-204 설계 4장).
     * 내린 청크(이 로드가 끝난 보기)는 INACCESSIBLE. 주인 스레드면 바로, 틱 스레드가 아닌 스레드는 주인을 기다리고(최대 10초), 다른 region·전역 스레드는
     * ThreadOwnershipException({@link org.domi.furnace.compat.nms.NmsOwner}).
     */
    public net.minecraft.server.level.FullChunkStatus getFullStatus() {
        if (furnaceFullStatus != null) return furnaceFullStatus.get();
        if (furnaceLoose() || furnaceFixedView != null) return net.minecraft.server.level.FullChunkStatus.FULL;   // 바닐라: 단계를 묻는 자리가 아직 없으면 FULL
        if (furnaceMirror.dead()) return net.minecraft.server.level.FullChunkStatus.INACCESSIBLE;
        var p = getPos();
        int s = org.domi.furnace.compat.nms.NmsOwner.call(furnaceWorld, p.getMinBlockX(), org.domi.furnace.compat.nms.NmsOwner.CHUNK_LEVEL, p.getMinBlockZ(), "LevelChunk#getFullStatus",
                () -> NmsChunks.bridge().fullChunkStatusNow(furnaceWorld, p.x, p.z));
        return net.minecraft.server.level.FullChunkStatus.furnaceOf(s);
    }

    private volatile boolean furnacePostProcessed;

    /**
     * Paper {@code isPostProcessingDone} 필드(명세 {@code =>} 줄): 생성 뒤 마무리(미룬 모양 맞추기)가 끝났는가. 서버의 청크는 틱 단계에 오르기 전에 서버가 끝내고,
     * Paper 처럼 한 번 참이 되면 단계가 내려가도 참이다.
     */
    public boolean furnacePostProcessingDone() {
        if (!furnacePostProcessed && !furnaceLoose() && furnaceFixedView == null && getFullStatus().isOrAfter(net.minecraft.server.level.FullChunkStatus.BLOCK_TICKING)) furnacePostProcessed = true;
        return furnacePostProcessed;
    }

    public void furnacePostProcessingDone(boolean done) { furnacePostProcessed = done; }

    // ------------------------------------------------------------------ 블록 엔티티(N2b-6 읽기, T-198 쓰기)

    /** 바닐라 LevelChunk.EntityCreationType: IMMEDIATE 는 없으면 만들고, QUEUED·CHECK 는 있는 것만(1.21.1 서버에서 둘은 같다). */
    public enum EntityCreationType {
        IMMEDIATE, QUEUED, CHECK
    }

    /**
     * Paper: 청크의 블록 엔티티 표(공개 필드). Furnace: 서버 블록 엔티티로 만드는 보기 — 읽기(get·containsKey·entrySet 등)는 {@link #getBlockEntities()} 와 같고,
     * {@code remove(pos)} 는 {@link #removeBlockEntity} 처럼 그 칸의 블록 엔티티를 청크에서 떼고(지움 표시·틱·게임 이벤트까지 — FAWE 의 신호기 지우기가 뒤이어
     * 리스너·틱을 떼고 지움 필드를 세우는 것과 끝 상태가 같다) 뗀 것을 돌려준다. {@code put} 은 없다(UnsupportedNmsCall — 표에 바로 넣으면 setBlockEntity 의 판정·옛 것 지우기를 건너뛴다. 넣기는 {@link #addAndRegisterBlockEntity}).
     */
    public final java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.entity.BlockEntity> blockEntities;

    private java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.entity.BlockEntity> furnaceLiveTable() { return new FurnaceLiveBlockEntities(this); }

    /**
     * 바닐라 getBlockEntities: 이 청크의 블록 엔티티(칸 → 블록 엔티티 보기, 새 표 — 고쳐도 청크에 닿지 않는다). 아무 스레드(다른 스레드는 공개 판 + 자기 쓰기).
     * 보기는 칸·서버 블록 엔티티마다 같은 객체다.
     */
    public java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.entity.BlockEntity> getBlockEntities() { return furnaceLoose() ? blockEntities : furnaceBlockEntities(); }

    /** 바닐라 getBlockEntity(pos, 종류): IMMEDIATE 는 없고 블록이 블록 엔티티를 가지는 종류면 만든다(바닐라 Level#getBlockEntity 길). */
    public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(net.minecraft.core.BlockPos pos, EntityCreationType type) {
        if (furnaceLoose()) return FurnaceLooseLevelChunk.getBlockEntity(this, pos, type == EntityCreationType.IMMEDIATE);
        return furnaceBlockEntity(pos, type == EntityCreationType.IMMEDIATE);
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(net.minecraft.core.BlockPos pos) { return getBlockEntity(pos, EntityCreationType.CHECK); }

    /**
     * 바닐라 removeBlockEntity: 그 칸의 블록 엔티티를 청크에서 떼고 지움 표시, 틱·게임 이벤트에서 뺀다(블록은 그대로, 저장 표시 없음). 주인이 아닌 스레드
     * (FAWE 일꾼)는 거울 일지 — 주인이 다음 맞춤 지점에 그 순서대로 지운다(같은 맞추기에서 들여오는 섹션보다 먼저, Paper 의 FAWE 순서와 같다).
     */
    public void removeBlockEntity(net.minecraft.core.BlockPos pos) {
        if (furnaceLoose()) {
            var be = blockEntities.remove(pos);
            if (be != null) be.setRemoved();
            return;
        }
        furnaceRemoveBlockEntity(pos);
    }

    /** 바닐라 clearAllBlockEntities: 모든 블록 엔티티를 떼고 지움 표시한다(블록은 그대로). */
    public void clearAllBlockEntities() {
        for (var pos : java.util.List.copyOf(getBlockEntities().keySet())) removeBlockEntity(pos);
    }

    /**
     * 바닐라 private 도우미(Paper 와 같은 이름·서명 — 어댑터가 리플렉션으로 찾아 부른다): 블록 엔티티의 게임 이벤트 청취를 청크에서 뗀다. Furnace 는 블록 엔티티를
     * 청크에서 뗄 때({@link #removeBlockEntity}·{@code blockEntities.remove}) 리스너도 함께 떼므로, 이미 떨어진 블록 엔티티면 할 일이 없다. 청크에 붙은 채
     * 리스너만 떼는 것은 없다(UnsupportedNmsCall).
     */
    private <T extends net.minecraft.world.level.block.entity.BlockEntity> void removeGameEventListener(T blockEntity, net.minecraft.server.level.ServerLevel level) {
        if (furnaceLoose() || blockEntity.isRemoved() || getBlockEntity(blockEntity.getBlockPos()) != blockEntity) return;
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelChunk#removeGameEventListener", "detaching only the game event listener of a block entity that stays in the chunk does not exist");
    }

    /**
     * 바닐라 addAndRegisterBlockEntity(NMS shim 5d — Axiom 블록 버퍼): 블록 엔티티를 그 칸의 것으로 넣고(setBlockEntity) 틱·게임 이벤트에 등록한다.
     * 바닐라 setBlockEntity 그대로: 그 칸 블록(이 스레드가 보는 것)이 블록 엔티티를 갖지 않으면 Paper 처럼 내부 오류를 남기고 넣지 않는다. 블록 엔티티가 든 상태는
     * 칸과 달라도 그대로 둔다(1.20.1 은 견주지 않는다). 그 칸에 있던 것은 지움 표시. 로드된 청크에서 그 칸 블록과 종류가 다른 블록 엔티티는 서버가 가질 수 없어 거절한다.
     * Furnace: 넣은 객체는 그 칸 서버 블록 엔티티의 보기가 된다(든 내용을 싣는다). 다른 스레드는 거울 일지로 주인이 넣는다. 이미 월드의 보기인 객체는 같은 칸에
     * 다시 넣는 것(바닐라: 같은 객체라 바뀌지 않는다)만 된다.
     */
    public void addAndRegisterBlockEntity(net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        net.minecraft.core.BlockPos at = blockEntity.getBlockPos();
        if (blockEntity.furnaceIsView()) {
            if (getBlockEntity(at) == blockEntity) return;
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelChunk#addAndRegisterBlockEntity", "putting a block entity that already belongs to a world"
                    + " into another position or chunk (" + blockEntity + ") is not supported");
        }
        BlockState here = getBlockState(at);
        if (!here.hasBlockEntity()) {
            String msg = "Trying to set block entity %s at position %s, but state %s does not allow it".formatted(blockEntity, at, here);
            LOG.error(msg, new IllegalStateException(msg));   // Paper: ServerInternalException 를 찍고 넣지 않는다
            return;
        }
        if (!furnaceLoose() && !blockEntity.getType().isValid(here)) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelChunk#addAndRegisterBlockEntity", "a block entity whose type does not fit the block there ("
                    + blockEntity + " in " + here + ") is not supported");
        }
        blockEntity.setLevel(level);
        blockEntity.clearRemoved();
        if (furnaceLoose()) {
            var old = blockEntities.put(at.immutable(), blockEntity);
            if (old != null && old != blockEntity) old.setRemoved();
            return;
        }
        furnaceAddBlockEntity(blockEntity);
    }

    /**
     * 바닐라 private 도우미(Paper 와 같은 이름·서명 — Axiom 이 리플렉션으로 부른다): 블록 엔티티가 든 상태로 틱터를 다시 고른다. Furnace 서버는 틱마다 칸의 지금
     * 상태로 할 일을 고르고(모닥불은 켜졌는가로 굽기·식히기), 든 상태는 {@code setBlockState} 가 이미 서버에 넣었으므로 더 할 일이 없다.
     */
    private <T extends net.minecraft.world.level.block.entity.BlockEntity> void updateBlockEntityTicker(T blockEntity) {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(LevelChunk.class);

    /** 바닐라 private 도우미(위와 같은 규칙): 그 칸의 블록 엔티티 틱터를 뗀다. 그 칸에 블록 엔티티가 없으면(이미 뗐다) 할 일이 없다. 붙은 채 틱만 끄는 것은 없다. */
    private void removeBlockEntityTicker(net.minecraft.core.BlockPos pos) {
        if (furnaceLoose() || getBlockEntity(pos) == null) return;
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelChunk#removeBlockEntityTicker", "stopping the ticker of a block entity that stays in the chunk does not exist");
    }

    // ------------------------------------------------------------------ 예약 틱·게임 이벤트·올리기 마무리(2026-12-23)

    private static final String FURNACE_NOT_IN_WORLD = "this chunk object is not a chunk of the world, so the server cannot run its ticks";

    /** 바닐라 getBlockTicks: 이 청크의 블록 예약 틱. 로드된 청크는 서버 큐의 보기({@link org.domi.furnace.compat.nms.NmsChunkTicks}). */
    public net.minecraft.world.ticks.TickContainerAccess<net.minecraft.world.level.block.Block> getBlockTicks() { return furnaceBlockTicks(); }

    /** 바닐라 getFluidTicks: 이 청크의 유체 예약 틱(위와 같다). */
    public net.minecraft.world.ticks.TickContainerAccess<net.minecraft.world.level.material.Fluid> getFluidTicks() { return furnaceFluidTicks(); }

    public ChunkAccess.TicksToSave getTicksForSerialization() { return new ChunkAccess.TicksToSave(furnaceBlockTicks(), furnaceFluidTicks()); }

    private net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.block.Block> furnaceBlockTicks() {
        var t = furnaceBlockTicks;
        if (t != null) return t;
        if (furnaceFixedView != null) furnaceReadStoredTicks();
        else furnaceBlockTicks = new org.domi.furnace.compat.nms.NmsChunkTicks<>(level, getPos(), false);
        return furnaceBlockTicks;
    }

    private net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.material.Fluid> furnaceFluidTicks() {
        var t = furnaceFluidTicks;
        if (t != null) return t;
        if (furnaceFixedView != null) furnaceReadStoredTicks();
        else furnaceFluidTicks = new org.domi.furnace.compat.nms.NmsChunkTicks<>(level, getPos(), true);
        return furnaceFluidTicks;
    }

    /** 저장된 청크: 저장 파일의 block_ticks·fluid_ticks 를 바닐라처럼 푼다({@link #unpackTicks} 전까지는 기다리는 예약이다). */
    private synchronized void furnaceReadStoredTicks() {
        if (furnaceBlockTicks != null) return;
        var saved = org.domi.furnace.compat.nms.NmsLevelStorages.storedChunkTag(level, getPos());
        furnaceFluidTicks = net.minecraft.world.ticks.LevelChunkTicks.load(saved.getList("fluid_ticks", 10), org.domi.furnace.compat.nms.NmsChunkTicks::fluid, getPos());
        furnaceBlockTicks = net.minecraft.world.ticks.LevelChunkTicks.load(saved.getList("block_ticks", 10), org.domi.furnace.compat.nms.NmsChunkTicks::block, getPos());
    }

    /** 바닐라 unpackTicks: 저장된 예약의 남은 틱을 게임 시각으로 푼다. 로드된 청크는 서버가 이미 풀었다. */
    public void unpackTicks(long gameTime) {
        furnaceBlockTicks().unpack(gameTime);
        furnaceFluidTicks().unpack(gameTime);
    }

    /** 바닐라: 이 청크의 예약 묶음을 레벨에 건다. 로드된 청크는 서버가 이미 걸었다. */
    public void registerTickContainerInLevel(net.minecraft.server.level.ServerLevel level) {
        if (furnaceLoose() || furnaceFixedView != null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelChunk#registerTickContainerInLevel", FURNACE_NOT_IN_WORLD);
    }

    /** 바닐라: 이 청크의 예약 묶음을 레벨에서 뗀다 — 월드에 없는 청크는 걸린 적이 없다. 로드된 청크의 예약만 멈추는 것은 없다. */
    public void unregisterTickContainerFromLevel(net.minecraft.server.level.ServerLevel level) {
        if (furnaceLoose() || furnaceFixedView != null || furnaceMirror.dead()) return;
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelChunk#unregisterTickContainerFromLevel", "the scheduled ticks of a loaded chunk cannot be detached from the server");
    }

    /**
     * 바닐라 getListenerRegistry(구역 y): 그 구역에서 진동을 듣는 이들. 로드된 청크는 서버 목록의 보기({@link org.domi.furnace.compat.nms.NmsGameEventRegistry})라
     * 넣으면 진동을 듣는다. 월드에 없는 청크는 자기 목록이다.
     */
    public net.minecraft.world.level.gameevent.GameEventListenerRegistry getListenerRegistry(int sectionY) {
        if (!furnaceLoose() && furnaceFixedView == null) return new org.domi.furnace.compat.nms.NmsGameEventRegistry(level, getPos().x, sectionY, getPos().z);
        synchronized (this) {
            if (furnaceListeners == null) furnaceListeners = new java.util.HashMap<>();
            return furnaceListeners.computeIfAbsent(sectionY, y -> new net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry(level, y, this::removeGameEventListenerRegistry));
        }
    }

    /** 바닐라 private 도우미: 빈 목록을 치운다. */
    private synchronized void removeGameEventListenerRegistry(int sectionY) { if (furnaceListeners != null) furnaceListeners.remove(sectionY); }

    /** 바닐라 private 도우미(Paper 와 같은 이름·서명): 블록 엔티티의 게임 이벤트 청취를 건다. 서버가 블록 엔티티를 붙일 때 이미 걸었다. */
    private <T extends net.minecraft.world.level.block.entity.BlockEntity> void addGameEventListener(T blockEntity, net.minecraft.server.level.ServerLevel level) {}

    /** Paper: 둘레 플레이어 가운데 가장 가까운 사람(maxRange 가 음수면 거리 제한 없음). 없으면 null. */
    public net.minecraft.server.level.ServerPlayer findNearestPlayer(double sourceX, double sourceY, double sourceZ, double maxRange,
                                                                     java.util.function.Predicate<net.minecraft.world.entity.Entity> predicate) {
        return org.domi.furnace.compat.nms.NmsNearbyPlayers.nearest(level, getPos().x, getPos().z, sourceX, sourceY, sourceZ,
                maxRange < 0.0 ? Double.MAX_VALUE : maxRange * maxRange, predicate);
    }

    /** Paper: 거리 안(range 가 음수면 모두)의 둘레 플레이어를 ret 에 더한다. */
    public void getNearestPlayers(double sourceX, double sourceY, double sourceZ, java.util.function.Predicate<net.minecraft.world.entity.Entity> predicate, double range,
                                  java.util.List<net.minecraft.server.level.ServerPlayer> ret) {
        for (var p : org.domi.furnace.compat.nms.NmsNearbyPlayers.around(level, getPos().x, getPos().z)) {
            if (range >= 0.0 && org.domi.furnace.compat.nms.NmsNearbyPlayers.distanceSqr(p, sourceX, sourceY, sourceZ) > range * range) continue;
            if (predicate == null || predicate.test(p)) ret.add(p);
        }
    }

    /** Paper: 반경 3 안의 이웃 청크(로드 안 됐으면 null). 반경 밖은 Paper 도 배열 예외다. */
    public final LevelChunk getRelativeNeighbourIfLoaded(int relativeX, int relativeZ) {
        java.util.Objects.checkIndex(relativeX + NEIGHBOUR_CACHE_RADIUS, 2 * NEIGHBOUR_CACHE_RADIUS + 1);
        java.util.Objects.checkIndex(relativeZ + NEIGHBOUR_CACHE_RADIUS, 2 * NEIGHBOUR_CACHE_RADIUS + 1);
        return level.getChunkIfLoaded(getPos().x + relativeX, getPos().z + relativeZ);
    }

    public final boolean isNeighbourLoaded(int relativeX, int relativeZ) { return getRelativeNeighbourIfLoaded(relativeX, relativeZ) != null; }

    public final boolean isAnyNeighborsLoaded() {
        for (int x = -NEIGHBOUR_CACHE_RADIUS; x <= NEIGHBOUR_CACHE_RADIUS; x++) {
            for (int z = -NEIGHBOUR_CACHE_RADIUS; z <= NEIGHBOUR_CACHE_RADIUS; z++) if (isNeighbourLoaded(x, z)) return true;
        }
        return false;
    }

    public final boolean areNeighboursLoaded(int radius) {
        if (radius < 0 || radius > NEIGHBOUR_CACHE_RADIUS) throw new IllegalArgumentException("Radius not recognized: " + radius);
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) if (!isNeighbourLoaded(x, z)) return false;
        return true;
    }

    static final int NEIGHBOUR_CACHE_RADIUS = 3;

    /** 바닐라 runPostLoad: 청크를 올린 뒤 한 번 할 일을 한다. 서버 청크는 서버가 이미 했다. */
    public void runPostLoad() {
        PostLoadProcessor p = furnacePostLoad;
        if (p == null) return;
        p.run(this);
        furnacePostLoad = null;
    }

    /** 바닐라 setFullStatus: 단계를 답할 자리를 건다. 서버 청크의 단계는 서버가 정한다. */
    public void setFullStatus(java.util.function.Supplier<net.minecraft.server.level.FullChunkStatus> status) {
        if (!furnaceLoose()) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelChunk#setFullStatus", "the ticket level of a loaded chunk decides its status");
        furnaceFullStatus = status;
    }
}
