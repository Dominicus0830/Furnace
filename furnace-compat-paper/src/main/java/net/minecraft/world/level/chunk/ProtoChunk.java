package net.minecraft.world.level.chunk;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * 생성 중 청크(Mojang 이름 shim). Furnace 는 생성 중 청크를 플러그인에 보이지 않는다(서버가 돌려주는 청크는 늘 {@link LevelChunk}) —
 * 이 클래스는 {@link ImposterProtoChunk} 가 Paper 와 같은 상위 사슬(ImposterProtoChunk → ProtoChunk → ChunkAccess)을 갖게 하는 자리다.
 * 상위 사슬이 같아야 몸통 복사 생성기가 그 하위 클래스를 건너뛰지 않는다. 직접 만드는 생성자는 없다(Paper 의 생성자는 던지는 멤버로 붙는다).
 * 블록·유체 읽기는 바닐라 ProtoChunk 와 같다(높이 밖은 VOID_AIR·빈 유체, 공기뿐인 섹션은 AIR·빈 유체) — 섹션은 ChunkAccess 의 서버 보기다.
 */
public class ProtoChunk extends ChunkAccess {

    protected ProtoChunk(org.domi.furnace.api.world.World furnaceWorld, int chunkX, int chunkZ) {
        super(furnaceWorld, chunkX, chunkZ);
    }

    /** 호환 모듈 전용: 생성 중 청크(서버 청크의 보기가 아니다 — {@code NmsStageChunk}). */
    protected ProtoChunk(org.domi.furnace.api.world.World furnaceWorld, int chunkX, int chunkZ, boolean generating) {
        super(furnaceWorld, chunkX, chunkZ, generating);
    }

    /** 호환 모듈 전용: 월드에 올라오지 않은 청크의 내용(null 이면 서버 청크의 보기). */
    ProtoChunk(org.domi.furnace.api.world.World furnaceWorld, int chunkX, int chunkZ, org.domi.furnace.api.internal.ChunkInternals.ChunkView fixed) {
        super(furnaceWorld, chunkX, chunkZ, fixed);
    }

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
}
