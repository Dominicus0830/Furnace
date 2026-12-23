package net.minecraft.world.level.levelgen.structure;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.domi.furnace.api.internal.FeatureInternals;
import org.domi.furnace.compat.nms.NmsPaperBody;

/**
 * 구조물 시작(Mojang 이름 shim, T-211 2단계) — {@link Structure#generate} 의 결과이거나, 청크가 든 시작점의 보기({@link #furnaceStored} —
 * {@code ChunkAccess#getStartForStructure}). 조각은 서버가 들고 있다(바닐라 1.21.1 이식): 이 객체는 그 손잡이와 바닐라 값(시작 청크·참조 수·구조물)을 든다.
 * 조각 객체({@link #getPieces})는 처음 물을 때 서버 조각의 저장 꼴에서 푼 사본이다. 플러그인이 만든 시작(바닐라 생성자·{@code loadStaticStart})은 서버 손잡이가 없고
 * Paper 몸통으로 돈다(설계 docs/compat/plugin-world-generation-2026-12-22.md).
 */
public final class StructureStart {

    public static final String INVALID_START_ID = "INVALID";
    private static final org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry DATA_TYPE_REGISTRY = new org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry();
    public static final StructureStart INVALID_START = new StructureStart(null, new ChunkPos(0, 0), 0, null, null);

    private final Structure structure;
    private final ChunkPos chunkPos;
    private int references;
    private final org.domi.furnace.api.world.World world;
    private final FeatureInternals.StructureStartHandle handle;
    private volatile BoundingBox cachedBoundingBox;
    private volatile int[] pieces;
    /** Paper 칸: 조각 묶음. 서버가 든 시작이면 {@link #furnacePieces} 가 처음 물을 때 채운다. */
    private volatile PiecesContainer pieceContainer;
    /** Paper 칸: 플러그인 영속 데이터. 청크가 든 시작점이면 서버 값의 살아 있는 보기다. */
    public org.bukkit.craftbukkit.persistence.DirtyCraftPersistentDataContainer persistentDataContainer;
    /** Paper 칸: 이 시작을 만든 까닭(Paper 몸통이 놓기 이벤트에 싣는다). */
    public org.bukkit.event.world.AsyncStructureGenerateEvent.Cause generationEventCause = org.bukkit.event.world.AsyncStructureGenerateEvent.Cause.WORLD_GENERATION;

    /** 호환 모듈 전용: 서버가 만든 시작(handle 이 null 이면 유효하지 않은 시작). */
    public StructureStart(Structure structure, ChunkPos chunkPos, int references, org.domi.furnace.api.world.World world,
                          FeatureInternals.StructureStartHandle handle) {
        this.structure = structure;
        this.chunkPos = chunkPos;
        this.references = references;
        this.world = world;
        this.handle = handle;
        this.persistentDataContainer = handle instanceof Stored
                ? org.domi.furnace.compat.paper.PdcViews.craftDirty(new org.domi.furnace.compat.paper.StructurePdc(world.dimension(), chunkPos.x, chunkPos.z, handle.structureId()))
                : new org.bukkit.craftbukkit.persistence.DirtyCraftPersistentDataContainer(DATA_TYPE_REGISTRY);
    }

    /** 조각 묶음 — 유효하지 않은 시작이면 null. */
    private PiecesContainer furnacePieces() {
        PiecesContainer p = pieceContainer;
        if (p == null && handle != null) {
            synchronized (this) {
                p = pieceContainer;
                if (p == null) pieceContainer = p = org.domi.furnace.compat.nms.NmsStructures.pieces(handle);
            }
        }
        return p;
    }

    /** 바닐라 getPieces: 이 시작의 조각들. 서버가 든 시작이면 사본이라 고쳐도 서버의 구조물은 그대로다 — 목록은 고칠 수 없다. */
    public java.util.List<StructurePiece> getPieces() {
        PiecesContainer p = furnacePieces();
        return p == null ? java.util.List.of() : p.pieces();
    }

    /** 바닐라 createTag: 저장 꼴(조각·참조 수·영속 데이터). 유효하지 않으면 id 만 INVALID. */
    public net.minecraft.nbt.CompoundTag createTag(StructurePieceSerializationContext context, ChunkPos chunkPos) {
        furnacePieces();
        return furnacePaperCreateTag(context, chunkPos);
    }

    @NmsPaperBody("createTag")
    private net.minecraft.nbt.CompoundTag furnacePaperCreateTag(StructurePieceSerializationContext context, ChunkPos chunkPos) { throw noPaperBody("createTag"); }

    private static org.domi.furnace.compat.nms.UnsupportedNmsCall noPaperBody(String method) {
        return new org.domi.furnace.compat.nms.UnsupportedNmsCall("StructureStart#" + method, "the body for a plugin-made structure start is not in the shells");
    }

    /** 바닐라 getBoundingBox: 조각을 감싸는 상자를 구조물이 넓힌 것(지형 보정). 처음 계산한 객체를 다시 준다. 조각이 없으면 바닐라처럼 IllegalStateException. */
    public BoundingBox getBoundingBox() {
        if (handle == null && pieceContainer != null) return furnacePaperGetBoundingBox();
        BoundingBox b = cachedBoundingBox;
        if (b == null) {
            if (handle == null) throw new IllegalStateException("Unable to calculate boundingbox without pieces");
            int[] v = handle.boundingBox();
            cachedBoundingBox = b = new BoundingBox(v[0], v[1], v[2], v[3], v[4], v[5]);
        }
        return b;
    }

    @NmsPaperBody("getBoundingBox")
    private BoundingBox furnacePaperGetBoundingBox() { throw noPaperBody("getBoundingBox"); }

    /**
     * 바닐라(Paper) placeInChunk: 청크 상자에 닿는 조각을 놓고 구조물의 afterPlace 를 부른다. 서버 레벨이고 쓰기 기록 중이 아니면 서버 월드에 바로
     * (/place structure 와 같은 반영), 그 밖(FAWE populator·BlockStateListPopulator·기록 중인 서버 레벨)은 그 레벨의 setBlock 으로 —
     * {@link org.domi.furnace.compat.nms.NmsStructures#placeInChunk}.
     */
    public void placeInChunk(WorldGenLevel world, StructureManager structureAccessor, ChunkGenerator chunkGenerator, RandomSource random,
                             BoundingBox chunkBox, ChunkPos chunkPos) {
        if (handle == null) {
            if (pieceContainer != null) furnacePaperPlaceInChunk(world, structureAccessor, chunkGenerator, random, chunkBox, chunkPos);
            return;   // 바닐라: 조각이 없으면 아무것도 하지 않는다
        }
        if (handle instanceof Stored) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("StructureStart#placeInChunk(" + handle.structureId() + ")",
                    "this start was read from a chunk; the server keeps no placeable pieces for it (generate it with Structure#generate)");
        }
        if (pieceContainer != null && !java.util.Arrays.equals(boxes(pieceContainer), handle.pieceBoxes())) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("StructureStart#placeInChunk(" + handle.structureId() + ")",
                    "its pieces were moved after the server generated them; build a new StructureStart from the changed pieces");
        }
        org.domi.furnace.compat.nms.NmsStructures.placeInChunk(this.world, handle, world, structureAccessor, chunkGenerator, random, chunkBox, chunkPos,
                org.domi.furnace.api.event.world.StructureGenerateEvent.Cause.valueOf(generationEventCause.name()));
    }

    @NmsPaperBody("placeInChunk")
    private void furnacePaperPlaceInChunk(WorldGenLevel world, StructureManager structureAccessor, ChunkGenerator chunkGenerator, RandomSource random,
                                          BoundingBox chunkBox, ChunkPos chunkPos) { throw noPaperBody("placeInChunk"); }

    private static int[] boxes(PiecesContainer pieces) {
        int[] out = new int[pieces.pieces().size() * 6];
        int o = 0;
        for (StructurePiece p : pieces.pieces()) {
            BoundingBox b = p.getBoundingBox();
            out[o++] = b.minX(); out[o++] = b.minY(); out[o++] = b.minZ(); out[o++] = b.maxX(); out[o++] = b.maxY(); out[o++] = b.maxZ();
        }
        return out;
    }

    /**
     * 호환 모듈 전용 — 청크가 든 시작점의 보기(서버 시작점의 그때 값: 상자·조각 상자·참조 수). 놓기({@link #placeInChunk})는 생성으로 얻은 시작만 된다.
     */
    public static StructureStart furnaceStored(org.domi.furnace.api.world.World world, Structure structure, org.domi.furnace.api.world.StructureStartInfo info, int references) {
        return new StructureStart(structure, new ChunkPos(info.chunkX(), info.chunkZ()), references, world, new Stored(world, info));
    }

    /** 청크가 든 시작점의 손잡이(조각 상자 값 사본). */
    private record Stored(org.domi.furnace.api.world.World world, org.domi.furnace.api.world.StructureStartInfo info) implements FeatureInternals.StructureStartHandle {
        @Override public String structureId() { return info.structure(); }
        @Override public int chunkX() { return info.chunkX(); }
        @Override public int chunkZ() { return info.chunkZ(); }

        @Override
        public int[] boundingBox() {
            var b = info.box();
            return new int[]{b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()};
        }

        /** 청크가 든 그때의 조각들(로드돼 있지 않으면 null). */
        @Override
        public org.domi.furnace.api.nbt.NbtCompound toNbt() {
            return org.domi.furnace.compat.nms.NmsOwner.call(world, info.chunkX() << 4, org.domi.furnace.compat.nms.NmsOwner.CHUNK_LEVEL, info.chunkZ() << 4, "StructureStart#getPieces",
                    () -> org.domi.furnace.compat.nms.NmsChunks.bridge().structureStartNow(world, info.chunkX(), info.chunkZ(), info.structure()));
        }

        @Override
        public int[] pieceBoxes() {
            int[] out = new int[info.pieces().size() * 6];
            int o = 0;
            for (var b : info.pieces()) {
                out[o++] = b.minX(); out[o++] = b.minY(); out[o++] = b.minZ(); out[o++] = b.maxX(); out[o++] = b.maxY(); out[o++] = b.maxZ();
            }
            return out;
        }
    }

    /** 호환 모듈 전용 — 바닐라 {@code StructureManager#structureHasPieceAt}: 조각 상자 하나라도 pos 를 담는가(유효하지 않은 시작은 조각이 없어 거짓). */
    public boolean furnaceHasPieceAt(net.minecraft.core.BlockPos pos) {
        if (!isValid()) return false;
        int[] p = pieces;
        if (p == null) {
            p = handle == null ? boxes(pieceContainer) : handle.pieceBoxes();
            if (handle != null) pieces = p;   // 플러그인이 만든 조각은 옮겨질 수 있다
        }
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (int i = 0; i < p.length; i += 6) {
            if (x >= p[i] && x <= p[i + 3] && z >= p[i + 2] && z <= p[i + 5] && y >= p[i + 1] && y <= p[i + 4]) return true;
        }
        return false;
    }

    public boolean isValid() {
        PiecesContainer p = pieceContainer;
        return handle != null || p != null && !p.isEmpty();
    }

    public ChunkPos getChunkPos() { return chunkPos; }

    public boolean canBeReferenced() { return references < getMaxReferences(); }

    public void addReference() { references++; }

    public int getReferences() { return references; }

    protected int getMaxReferences() { return 1; }

    public Structure getStructure() { return structure; }
}
