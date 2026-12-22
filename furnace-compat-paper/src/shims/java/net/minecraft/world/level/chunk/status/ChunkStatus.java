package net.minecraft.world.level.chunk.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 청크 생성 단계(Mojang 이름, N2a). 1.21.1 순서 그대로(empty … full). Furnace 는 이 단계를 그대로 거치지 않으므로
 * 서버가 돌려주는 청크는 늘 {@link #FULL}(로드된 청크) 이다 — 생성 중 청크(ProtoChunk)는 플러그인에게 보이지 않는다.
 * 이름·비교·번호·하이트맵 묶음·청크 종류가 바닐라와 같고, Paper(moonrise)가 단계마다 적어 두는 값은 그 필드에 있다.
 */
class ChunkStatus {

    public static final int MAX_STRUCTURE_DISTANCE = 8;

    private static final List<ChunkStatus> ALL = new ArrayList<>();

    private static final EnumSet<Heightmap.Types> WORLDGEN_HEIGHTMAPS = EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG);
    public static final EnumSet<Heightmap.Types> FINAL_HEIGHTMAPS = EnumSet.of(
            Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.WORLD_SURFACE, Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);

    public static final ChunkStatus EMPTY = register("empty", null, WORLDGEN_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus STRUCTURE_STARTS = register("structure_starts", EMPTY, WORLDGEN_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus STRUCTURE_REFERENCES = register("structure_references", STRUCTURE_STARTS, WORLDGEN_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus BIOMES = register("biomes", STRUCTURE_REFERENCES, WORLDGEN_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus NOISE = register("noise", BIOMES, WORLDGEN_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus SURFACE = register("surface", NOISE, WORLDGEN_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus CARVERS = register("carvers", SURFACE, FINAL_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus FEATURES = register("features", CARVERS, FINAL_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus INITIALIZE_LIGHT = register("initialize_light", FEATURES, FINAL_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus LIGHT = register("light", INITIALIZE_LIGHT, FINAL_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus SPAWN = register("spawn", LIGHT, FINAL_HEIGHTMAPS, ChunkType.PROTOCHUNK);
    public static final ChunkStatus FULL = register("full", SPAWN, FINAL_HEIGHTMAPS, ChunkType.LEVELCHUNK);

    private final int index;
    private final ChunkStatus parent;
    private final ChunkType chunkType;
    private final EnumSet<Heightmap.Types> heightmapsAfter;
    private ResourceLocation name;
    /** Paper(moonrise) 청크 계획기가 단계마다 적는 값. 이 서버의 생성기는 읽지 않는다. */
    private boolean isParallelCapable;
    private boolean emptyLoadTask;
    private int writeRadius = -1;
    private ChunkStatus nextStatus = this;
    private final AtomicBoolean warnedAboutNoImmediateComplete = new AtomicBoolean();

    private static ChunkStatus register(String name, ChunkStatus parent, EnumSet<Heightmap.Types> heightmapsAfter, ChunkType chunkType) {
        ChunkStatus s = new ChunkStatus(parent, heightmapsAfter, chunkType);
        s.name = ResourceLocation.withDefaultNamespace(name);
        ALL.add(s);
        return s;
    }

    protected ChunkStatus(ChunkStatus parent, EnumSet<Heightmap.Types> heightmapsAfter, ChunkType chunkType) {
        this.index = parent == null ? 0 : parent.getIndex() + 1;
        this.parent = parent == null ? this : parent;   // 바닐라: empty 의 부모는 자기 자신
        if (parent != null) parent.nextStatus = this;
        this.chunkType = chunkType;
        this.heightmapsAfter = heightmapsAfter;
    }

    /** empty … full 순서의 목록. */
    public static List<ChunkStatus> getStatusList() { return Collections.unmodifiableList(ALL); }

    public int getIndex() { return index; }

    public ChunkStatus getParent() { return parent; }

    /** 바닐라: 레지스트리에서 찾고 없으면 기본값(empty). */
    public static ChunkStatus byName(String name) {
        ResourceLocation loc = ResourceLocation.tryParse(name);
        if (loc != null) for (ChunkStatus s : ALL) if (s.name.equals(loc)) return s;
        return EMPTY;
    }

    public boolean isOrAfter(ChunkStatus other) { return index >= other.index; }

    public boolean isAfter(ChunkStatus other) { return index > other.index; }

    public boolean isOrBefore(ChunkStatus other) { return index <= other.index; }

    public boolean isBefore(ChunkStatus other) { return index < other.index; }

    public static ChunkStatus max(ChunkStatus a, ChunkStatus b) { return a.isAfter(b) ? a : b; }

    /** 바닐라: 레지스트리 키 문자열(minecraft:full). */
    public String getName() { return name.toString(); }

    @Override
    public String toString() { return getName(); }
}
