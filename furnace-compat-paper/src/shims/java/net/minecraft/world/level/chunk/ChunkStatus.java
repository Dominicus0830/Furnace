package net.minecraft.world.level.chunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 청크 생성 단계(Mojang 이름, N2a). 바닐라 순서 그대로(empty … full). Furnace 는 이 단계를 그대로 거치지 않으므로
 * 서버가 돌려주는 청크는 늘 {@link #FULL}(로드된 청크) 이다 — 생성 중 청크(ProtoChunk)는 플러그인에게 보이지 않는다.
 * 이름·비교·번호·하이트맵 묶음·청크 종류가 바닐라와 같고, Paper 가 단계마다 적어 두는 값은 그 필드에 있다.
 */
class ChunkStatus {

    public static final int MAX_STRUCTURE_DISTANCE = 8;

    protected static final List<ChunkStatus> statuses = new ArrayList<>();

    private static final EnumSet<Heightmap.Types> PRE_FEATURES = EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG);
    public static final EnumSet<Heightmap.Types> POST_FEATURES = EnumSet.of(
            Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.WORLD_SURFACE, Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);

    public static final ChunkStatus EMPTY = register("empty", null, -1, false, PRE_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus STRUCTURE_STARTS = register("structure_starts", EMPTY, 0, false, PRE_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus STRUCTURE_REFERENCES = register("structure_references", STRUCTURE_STARTS, 8, false, PRE_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus BIOMES = register("biomes", STRUCTURE_REFERENCES, 8, false, PRE_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus NOISE = register("noise", BIOMES, 8, false, PRE_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus SURFACE = register("surface", NOISE, 8, false, PRE_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus CARVERS = register("carvers", SURFACE, 8, false, POST_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus FEATURES = register("features", CARVERS, 8, false, POST_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus INITIALIZE_LIGHT = register("initialize_light", FEATURES, 0, false, POST_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus LIGHT = register("light", INITIALIZE_LIGHT, 1, true, POST_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus SPAWN = register("spawn", LIGHT, 0, false, POST_FEATURES, ChunkType.PROTOCHUNK);
    public static final ChunkStatus FULL = register("full", SPAWN, 0, false, POST_FEATURES, ChunkType.LEVELCHUNK);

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
    private final int range;
    private final boolean hasLoadDependencies;
    /** Paper 청크 계획기가 단계마다 적는 값. 이 서버의 생성기는 읽지 않는다. */
    public boolean isParallelCapable;
    public int writeRadius = -1;
    public int loadRange;
    private ChunkStatus nextStatus;
    public final AtomicBoolean warnedAboutNoImmediateComplete = new AtomicBoolean();

    private static ChunkStatus register(String name, ChunkStatus parent, int range, boolean hasLoadDependencies, EnumSet<Heightmap.Types> heightmapsAfter, ChunkType chunkType) {
        ChunkStatus s = new ChunkStatus(parent, range, hasLoadDependencies, heightmapsAfter, chunkType);
        s.name = new ResourceLocation(name);
        statuses.add(s);
        return s;
    }

    private ChunkStatus(ChunkStatus parent, int range, boolean hasLoadDependencies, EnumSet<Heightmap.Types> heightmapsAfter, ChunkType chunkType) {
        this.index = parent == null ? 0 : parent.getIndex() + 1;
        this.parent = parent == null ? this : parent;   // 바닐라: empty 의 부모는 자기 자신
        this.range = range;
        this.hasLoadDependencies = hasLoadDependencies;
        this.nextStatus = this;
        if (parent != null) parent.nextStatus = this;
        this.chunkType = chunkType;
        this.heightmapsAfter = heightmapsAfter;
    }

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
