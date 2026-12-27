package net.minecraft.world.level.chunk;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.blending.BlendingData;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * 생성 중 청크(Mojang 이름 shim). 플러그인이 Paper 생성자로 만든 것(2026-12-22)은 서버와 이어지지 않는 바닐라 생성 중 청크 그대로다 — 단계·엔티티·동굴 자국·
 * 예약 틱은 아래 Paper 필드에 있고 몸통은 Paper 것이다. 서버가 만드는 하위 클래스는 셋이다: 다 만든 청크를 감싼 {@link ImposterProtoChunk}, 아직 만들지 않은
 * 청크 {@link FurnaceUngeneratedChunk}, 생성 단계의 청크 {@code NmsStageChunk}.
 * 블록·유체 읽기는 바닐라 ProtoChunk 와 같다(높이 밖은 VOID_AIR·빈 유체, 공기뿐인 섹션은 AIR·빈 유체).
 */
public class ProtoChunk extends ChunkAccess {

    private volatile net.minecraft.world.level.lighting.LevelLightEngine lightEngine;
    private volatile ChunkStatus status = ChunkStatus.EMPTY;
    private final java.util.List<net.minecraft.nbt.CompoundTag> entities;
    private final java.util.Map<net.minecraft.world.level.levelgen.GenerationStep.Carving, CarvingMask> carvingMasks;
    private net.minecraft.world.level.levelgen.BelowZeroRetrogen belowZeroRetrogen;
    private final net.minecraft.world.ticks.ProtoChunkTicks<net.minecraft.world.level.block.Block> blockTicks;
    private final net.minecraft.world.ticks.ProtoChunkTicks<net.minecraft.world.level.material.Fluid> fluidTicks;

    /** 바닐라 생성자: 빈 청크. */
    public ProtoChunk(ChunkPos pos, UpgradeData upgradeData, LevelHeightAccessor heightAccessor, Registry<Biome> biomeRegistry, BlendingData blendingData) {
        this(pos, upgradeData, null, new net.minecraft.world.ticks.ProtoChunkTicks<>(), new net.minecraft.world.ticks.ProtoChunkTicks<>(), heightAccessor, biomeRegistry,
                blendingData);
    }

    /** 바닐라 생성자: 넘긴 섹션·예약 틱을 그대로 쥔 청크. */
    public ProtoChunk(ChunkPos pos, UpgradeData upgradeData, LevelChunkSection[] sections,
                      net.minecraft.world.ticks.ProtoChunkTicks<net.minecraft.world.level.block.Block> blockTicks,
                      net.minecraft.world.ticks.ProtoChunkTicks<net.minecraft.world.level.material.Fluid> fluidTicks,
                      LevelHeightAccessor heightAccessor, Registry<Biome> biomeRegistry, BlendingData blendingData) {
        super(pos, upgradeData, heightAccessor, biomeRegistry, 0L, sections, blendingData);
        this.entities = new java.util.ArrayList<>();
        this.carvingMasks = new it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap<>();
        this.blockTicks = blockTicks;
        this.fluidTicks = fluidTicks;
    }

    protected ProtoChunk(org.domi.furnace.api.world.World furnaceWorld, int chunkX, int chunkZ) {
        this(furnaceWorld, chunkX, chunkZ, null);
    }

    /** 호환 모듈 전용: 생성 중 청크(서버 청크의 보기가 아니다 — {@code NmsStageChunk}). */
    protected ProtoChunk(org.domi.furnace.api.world.World furnaceWorld, int chunkX, int chunkZ, boolean generating) {
        super(furnaceWorld, chunkX, chunkZ, generating);
        this.status = ChunkStatus.FULL;
        this.entities = new java.util.ArrayList<>();
        this.carvingMasks = new it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap<>();
        this.blockTicks = null;   // 생성 단계의 예약 틱은 서버가 쥔다(NmsStageChunk 가 거절한다)
        this.fluidTicks = null;
    }

    /** 호환 모듈 전용: 다 만든 청크의 덮개({@link ImposterProtoChunk}). */
    ProtoChunk(LevelChunk wrapped) {
        super(wrapped);
        this.status = ChunkStatus.FULL;
        this.entities = new java.util.ArrayList<>();
        this.carvingMasks = new it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap<>();
        this.blockTicks = furnaceTicks();
        this.fluidTicks = furnaceTicks();
    }

    /** 호환 모듈 전용: 월드에 올라오지 않은 청크의 내용(null 이면 서버 청크의 보기). */
    ProtoChunk(org.domi.furnace.api.world.World furnaceWorld, int chunkX, int chunkZ, org.domi.furnace.api.internal.ChunkInternals.ChunkView fixed) {
        super(furnaceWorld, chunkX, chunkZ, fixed);
        this.status = ChunkStatus.FULL;
        this.entities = new java.util.ArrayList<>();
        this.carvingMasks = new it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap<>();
        this.blockTicks = furnaceTicks();
        this.fluidTicks = furnaceTicks();
    }

    /** 빈 예약 틱. 껍데기 없는 컴파일 틀에서는 만들 수 없어 null 이다(그때는 틱 메서드도 틀이다). */
    private static <T> net.minecraft.world.ticks.ProtoChunkTicks<T> furnaceTicks() {
        try {
            return new net.minecraft.world.ticks.ProtoChunkTicks<>();
        } catch (UnsupportedOperationException thin) {
            return null;
        }
    }

    @Override
    public ChunkStatus getStatus() { return status; }

    /** 바닐라: 블록 엔티티 표(칸 → 블록 엔티티)와 아직 만들지 않은 것의 NBT. */
    public java.util.Map<BlockPos, net.minecraft.world.level.block.entity.BlockEntity> getBlockEntities() { return blockEntities; }

    public java.util.Map<BlockPos, net.minecraft.nbt.CompoundTag> getBlockEntityNbts() { return pendingBlockEntities; }

    /** 바닐라: 생성 중 쌓은 예약을 다 만든 청크의 예약 묶음으로. */
    public net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.block.Block> unpackBlockTicks() {
        return new net.minecraft.world.ticks.LevelChunkTicks<>(blockTicks.scheduledTicks());
    }

    public net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.material.Fluid> unpackFluidTicks() {
        return new net.minecraft.world.ticks.LevelChunkTicks<>(fluidTicks.scheduledTicks());
    }

    @Override
    public net.minecraft.world.level.levelgen.BelowZeroRetrogen getBelowZeroRetrogen() { return belowZeroRetrogen; }

    @Override
    public BlockState getBlockState(BlockPos pos) { return getBlockState(pos.getX(), pos.getY(), pos.getZ()); }

    /** 바닐라 ProtoChunk.getBlockState(x, y, z). */
    public BlockState getBlockState(int x, int y, int z) {
        if (isOutsideBuildHeight(y)) return Blocks.VOID_AIR.defaultBlockState();
        LevelChunkSection s = getSections()[getSectionIndex(y)];
        return s.hasOnlyAir() ? Blocks.AIR.defaultBlockState() : s.getBlockState(x & 15, y & 15, z & 15);
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        int y = pos.getY();
        if (isOutsideBuildHeight(y)) return Fluids.EMPTY.defaultFluidState();
        LevelChunkSection s = getSection(getSectionIndex(y));
        return s.hasOnlyAir() ? Fluids.EMPTY.defaultFluidState() : s.getFluidState(pos.getX() & 15, y & 15, pos.getZ() & 15);
    }

    /** Paper getEntities: 생성 중 담아 둔 엔티티 NBT. */
    public java.util.List<net.minecraft.nbt.CompoundTag> getEntities() { return entities; }
}
