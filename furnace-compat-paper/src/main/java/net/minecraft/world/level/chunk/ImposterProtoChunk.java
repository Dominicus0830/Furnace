package net.minecraft.world.level.chunk;

/**
 * 바닐라 ImposterProtoChunk(Mojang 이름 shim): 다 만든 청크를 생성 중 청크처럼 감싸는 덮개. 바닐라처럼 {@link ProtoChunk} 를 잇는다
 * (ProtoChunk shim 은 상위 사슬을 맞추는 자리다). 월드에 올라온 청크는 늘 {@link LevelChunk} 이고, 디스크에서 EMPTY 단계로만 읽은 다 만든 청크를
 * {@link org.domi.furnace.compat.nms.NmsChunkLoads} 가 바닐라처럼 이것으로 감싸 준다.
 */
public class ImposterProtoChunk extends ProtoChunk {

    private final LevelChunk wrapped;
    private final boolean allowWrites;

    public ImposterProtoChunk(LevelChunk wrapped, boolean allowWrites) {
        super(wrapped.furnaceWorld(), wrapped.getPos().x, wrapped.getPos().z, wrapped.furnaceFixedView);
        this.wrapped = wrapped;
        this.allowWrites = allowWrites;
    }

    public LevelChunk getWrapped() { return wrapped; }

    public boolean furnaceAllowWrites() { return allowWrites; }

    // 바닐라 ImposterProtoChunk: 읽기는 감싼 청크로 넘긴다
    @Override
    public LevelChunkSection[] getSections() { return wrapped.getSections(); }

    @Override
    public net.minecraft.world.level.levelgen.Heightmap getOrCreateHeightmapUnprimed(net.minecraft.world.level.levelgen.Heightmap.Types type) {
        return wrapped.getOrCreateHeightmapUnprimed(type);
    }

    @Override
    public int getHeight(net.minecraft.world.level.levelgen.Heightmap.Types type, int x, int z) { return wrapped.getHeight(type, x, z); }

    @Override
    public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getNoiseBiome(int qx, int qy, int qz) { return wrapped.getNoiseBiome(qx, qy, qz); }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(net.minecraft.core.BlockPos pos) { return wrapped.getBlockEntity(pos); }

    @Override
    public net.minecraft.world.level.block.state.BlockState getBlockState(net.minecraft.core.BlockPos pos) { return wrapped.getBlockState(pos); }

    @Override
    public net.minecraft.world.level.material.FluidState getFluidState(net.minecraft.core.BlockPos pos) { return wrapped.getFluidState(pos); }
}
