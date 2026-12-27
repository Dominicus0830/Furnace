package net.minecraft.world.level.chunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import com.mojang.datafixers.util.Either;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.domi.furnace.compat.nms.NmsPaperBody;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 청크 생성 단계(Mojang 이름, N2a). 바닐라 순서 그대로(empty … full). Furnace 는 이 단계를 그대로 거치지 않으므로
 * 서버가 돌려주는 청크는 늘 {@link #FULL}(로드된 청크) 이다 — 생성 중 청크(ProtoChunk)는 플러그인에게 보이지 않는다.
 * 이름·비교·번호·하이트맵 묶음·청크 종류가 바닐라와 같고, Paper 가 단계마다 적어 두는 값은 그 필드에 있다.
 *
 * <p>{@code generate}·{@code load}(2026-12-27)는 플러그인이 만든 청크(월드에 붙지 않은 ProtoChunk) 묶음에 그 단계의 일을 Paper 몸통 그대로 돌린다.
 * 서버가 가진 청크를 넘기면 생성기가 그 단계 밖이라고 거절한다({@code NmsGeneratorSwap}).
 */
class ChunkStatus {

    public static final int MAX_STRUCTURE_DISTANCE = 8;

    protected static final List<ChunkStatus> statuses = new ArrayList<>();

    private static final EnumSet<Heightmap.Types> PRE_FEATURES = EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG);
    public static final EnumSet<Heightmap.Types> POST_FEATURES = EnumSet.of(
            Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.WORLD_SURFACE, Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);

    /** 바닐라: 저장된 청크를 불러올 때 할 일이 없는 단계 — 그 청크 그대로. */
    private static final LoadingTask PASSTHROUGH_LOAD_TASK = (status, level, templates, light, full, chunk) -> done(chunk);

    public static final ChunkStatus EMPTY = register("empty", null, -1, false, PRE_FEATURES, ChunkType.PROTOCHUNK, simple((status, level, generator, chunks, chunk) -> {}), PASSTHROUGH_LOAD_TASK);
    public static final ChunkStatus STRUCTURE_STARTS = register("structure_starts", EMPTY, 0, false, PRE_FEATURES, ChunkType.PROTOCHUNK, ChunkStatus::structureStarts, ChunkStatus::loadStructureStarts);
    public static final ChunkStatus STRUCTURE_REFERENCES = register("structure_references", STRUCTURE_STARTS, 8, false, PRE_FEATURES, ChunkType.PROTOCHUNK, simple(ChunkStatus::structureReferences), PASSTHROUGH_LOAD_TASK);
    public static final ChunkStatus BIOMES = register("biomes", STRUCTURE_REFERENCES, 8, false, PRE_FEATURES, ChunkType.PROTOCHUNK, ChunkStatus::biomes, PASSTHROUGH_LOAD_TASK);
    public static final ChunkStatus NOISE = register("noise", BIOMES, 8, false, PRE_FEATURES, ChunkType.PROTOCHUNK, ChunkStatus::noise, PASSTHROUGH_LOAD_TASK);
    public static final ChunkStatus SURFACE = register("surface", NOISE, 8, false, PRE_FEATURES, ChunkType.PROTOCHUNK, simple(ChunkStatus::surface), PASSTHROUGH_LOAD_TASK);
    public static final ChunkStatus CARVERS = register("carvers", SURFACE, 8, false, POST_FEATURES, ChunkType.PROTOCHUNK, simple(ChunkStatus::carvers), PASSTHROUGH_LOAD_TASK);
    public static final ChunkStatus FEATURES = register("features", CARVERS, 8, false, POST_FEATURES, ChunkType.PROTOCHUNK, simple(ChunkStatus::features), PASSTHROUGH_LOAD_TASK);
    public static final ChunkStatus INITIALIZE_LIGHT = register("initialize_light", FEATURES, 0, false, POST_FEATURES, ChunkType.PROTOCHUNK, ChunkStatus::firstLight, ChunkStatus::loadFirstLight);
    public static final ChunkStatus LIGHT = register("light", INITIALIZE_LIGHT, 1, true, POST_FEATURES, ChunkType.PROTOCHUNK, ChunkStatus::light, ChunkStatus::loadLight);
    public static final ChunkStatus SPAWN = register("spawn", LIGHT, 0, false, POST_FEATURES, ChunkType.PROTOCHUNK, simple(ChunkStatus::originalMobs), PASSTHROUGH_LOAD_TASK);
    public static final ChunkStatus FULL = register("full", SPAWN, 0, false, POST_FEATURES, ChunkType.LEVELCHUNK, (status, executor, level, generator, templates, light, full, chunks, chunk) -> full.apply(chunk), (status, level, templates, light, full, chunk) -> full.apply(chunk));

    static {
        // Paper 는 청크 작업 스케줄러가 처음 쓰일 때 적는다(켜진 서버에서는 늘 적혀 있다)
        for (ChunkStatus s : statuses) s.writeRadius = 0;
        FEATURES.writeRadius = 1;
        LIGHT.writeRadius = 2;
        for (ChunkStatus s : statuses) s.isParallelCapable = s != FEATURES && s != LIGHT && s != SPAWN && s != FULL;
    }

    private final int index;
    private final ChunkStatus parent;
    private final ChunkType chunkType;
    private final EnumSet<Heightmap.Types> heightmapsAfter;
    private ResourceLocation name;
    /** 바닐라: 이 단계가 새 청크·불러온 청크에 하는 일. */
    private final GenerationTask generationTask;
    private final LoadingTask loadingTask;
    private final int range;
    private final boolean hasLoadDependencies;
    /** Paper 청크 계획기가 단계마다 적는 값. 이 서버의 생성기는 읽지 않는다. */
    public boolean isParallelCapable;
    public int writeRadius = -1;
    public int loadRange;
    private ChunkStatus nextStatus;
    public final AtomicBoolean warnedAboutNoImmediateComplete = new AtomicBoolean();

    private static ChunkStatus register(String name, ChunkStatus parent, int range, boolean hasLoadDependencies, EnumSet<Heightmap.Types> heightmapsAfter, ChunkType chunkType,
            GenerationTask generationTask, LoadingTask loadingTask) {
        ChunkStatus s = new ChunkStatus(parent, range, hasLoadDependencies, heightmapsAfter, chunkType, generationTask, loadingTask);
        s.name = new ResourceLocation(name);
        statuses.add(s);
        return s;
    }

    ChunkStatus(ChunkStatus parent, int range, boolean hasLoadDependencies, EnumSet<Heightmap.Types> heightmapsAfter, ChunkType chunkType,
            GenerationTask generationTask, LoadingTask loadingTask) {
        this.generationTask = generationTask;
        this.loadingTask = loadingTask;
        this.index = parent == null ? 0 : parent.getIndex() + 1;
        this.parent = parent == null ? this : parent;   // 바닐라: empty 의 부모는 자기 자신
        this.range = range;
        this.hasLoadDependencies = hasLoadDependencies;
        this.nextStatus = this;
        if (parent != null) parent.nextStatus = this;
        this.chunkType = chunkType;
        this.heightmapsAfter = heightmapsAfter;
    }

    // ------------------------------------------------------------------ 단계마다의 일(Paper 몸통 — 1.20.1 은 정적 초기화의 람다에 있다)

    /** 바닐라 SimpleGenerationTask: 기다릴 것이 없는 단계 — 일을 하고 가운데 청크를 준다. */
    private interface Simple {
        void run(ChunkStatus status, ServerLevel level, ChunkGenerator generator, List<ChunkAccess> chunks, ChunkAccess chunk);
    }

    private static GenerationTask simple(Simple task) {
        return (status, executor, level, generator, templates, light, full, chunks, chunk) -> {
            task.run(status, level, generator, chunks, chunk);
            return done(chunk);
        };
    }

    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> done(ChunkAccess chunk) { return CompletableFuture.completedFuture(Either.left(chunk)); }

    private static UnsupportedOperationException noBody(ChunkStatus status) {
        return new org.domi.furnace.compat.nms.UnsupportedNmsCall("ChunkStatus#generate(" + status + ")", "needs the Paper method bodies of the full shells");
    }

    @NmsPaperBody("lambda$static$2")
    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> structureStarts(ChunkStatus status, Executor executor, ServerLevel level, ChunkGenerator generator,
            StructureTemplateManager templates, ThreadedLevelLightEngine light, Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> full, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$3")
    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> loadStructureStarts(ChunkStatus status, ServerLevel level, StructureTemplateManager templates,
            ThreadedLevelLightEngine light, Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> full, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$4")
    private static void structureReferences(ChunkStatus status, ServerLevel level, ChunkGenerator generator, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$6")
    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> biomes(ChunkStatus status, Executor executor, ServerLevel level, ChunkGenerator generator,
            StructureTemplateManager templates, ThreadedLevelLightEngine light, Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> full, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$8")
    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> noise(ChunkStatus status, Executor executor, ServerLevel level, ChunkGenerator generator,
            StructureTemplateManager templates, ThreadedLevelLightEngine light, Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> full, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$9")
    private static void surface(ChunkStatus status, ServerLevel level, ChunkGenerator generator, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$10")
    private static void carvers(ChunkStatus status, ServerLevel level, ChunkGenerator generator, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$11")
    private static void features(ChunkStatus status, ServerLevel level, ChunkGenerator generator, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$12")
    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> firstLight(ChunkStatus status, Executor executor, ServerLevel level, ChunkGenerator generator,
            StructureTemplateManager templates, ThreadedLevelLightEngine light, Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> full, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$13")
    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> loadFirstLight(ChunkStatus status, ServerLevel level, StructureTemplateManager templates,
            ThreadedLevelLightEngine light, Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> full, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$14")
    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> light(ChunkStatus status, Executor executor, ServerLevel level, ChunkGenerator generator,
            StructureTemplateManager templates, ThreadedLevelLightEngine light, Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> full, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$15")
    private static CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> loadLight(ChunkStatus status, ServerLevel level, StructureTemplateManager templates,
            ThreadedLevelLightEngine light, Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> full, ChunkAccess chunk) { throw noBody(status); }

    @NmsPaperBody("lambda$static$16")
    private static void originalMobs(ChunkStatus status, ServerLevel level, ChunkGenerator generator, List<ChunkAccess> chunks, ChunkAccess chunk) { throw noBody(status); }

    /** empty … full 순서의 목록. */
    public static List<ChunkStatus> getStatusList() { return Collections.unmodifiableList(statuses); }

    public int getIndex() { return index; }

    public ChunkStatus getParent() { return parent; }

    /** Paper: 저장된 청크를 불러올 때 이 단계에서 할 일이 없는가(1.20.1 에서 할 일이 있는 단계는 넷이다). */
    public final boolean isEmptyLoadStatus() { return this != STRUCTURE_STARTS && this != INITIALIZE_LIGHT && this != LIGHT && this != FULL; }

    /** 바닐라: 레지스트리에서 찾고 없으면 기본값(empty). */
    public static ChunkStatus byName(String name) {
        ResourceLocation loc = ResourceLocation.tryParse(name);
        if (loc != null) for (ChunkStatus s : statuses) if (s.name.equals(loc)) return s;
        return EMPTY;
    }

    public boolean isOrAfter(ChunkStatus other) { return index >= other.index; }

    public int getRange() { return range; }

    public boolean hasLoadDependencies() { return hasLoadDependencies; }

    public ChunkType getChunkType() { return chunkType; }

    public EnumSet<Heightmap.Types> heightmapsAfter() { return heightmapsAfter; }

    public final ChunkStatus getNextStatus() { return nextStatus; }

    /** 바닐라: 레지스트리 키 문자열(minecraft:full). */
    @Override
    public String toString() { return name.toString(); }
}
