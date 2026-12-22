package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.material.FluidState;
import org.domi.furnace.api.internal.GeneratorInternals;
import org.domi.furnace.api.world.World;

/**
 * 생성 중 청크(바닐라 ProtoChunk 자리) — 생성기를 바꿔 끼운 월드에서 서버가 플러그인 생성기에 건네는 청크({@link NmsGeneratorSwap}). 블록·바이옴은 서버의
 * 그 단계 청크를 바로 읽고 쓴다(그 청크를 만드는 스레드에서만). 좌표는 바닐라 ProtoChunk 처럼 청크 안 자리만 본다(x·z 의 아래 4비트).
 * 장식 단계의 청크는 자리만 있다(블록 읽기·쓰기는 UnsupportedNmsCall — 장식은 원래 생성기의 단계가 한다).
 */
public final class NmsStageChunk extends ProtoChunk {

    private final GeneratorInternals.StageChunk stage;

    NmsStageChunk(World world, GeneratorInternals.StageChunk stage) {
        super(world, stage.chunkX(), stage.chunkZ(), true);
        this.stage = stage;
    }

    NmsStageChunk(World world, int chunkX, int chunkZ) {
        super(world, chunkX, chunkZ, true);
        this.stage = null;
    }

    private GeneratorInternals.StageChunk stage(String what) {
        if (stage == null) throw new UnsupportedNmsCall("ProtoChunk#" + what, "the decoration step's chunk only tells its position");
        return stage;
    }

    private int wx(int x) { return getPos().x << 4 | (x & 15); }

    private int wz(int z) { return getPos().z << 4 | (z & 15); }

    @Override
    public int getMinBuildHeight() { return stage != null ? stage.minY() : super.getMinBuildHeight(); }

    @Override
    public int getHeight() { return stage != null ? stage.height() : super.getHeight(); }

    @Override
    public BlockState getBlockState(BlockPos pos) { return getBlockState(pos.getX(), pos.getY(), pos.getZ()); }

    /** 바닐라 ProtoChunk.getBlockState: 높이 밖은 VOID_AIR. */
    @Override
    public BlockState getBlockState(int x, int y, int z) {
        GeneratorInternals.StageChunk s = stage("getBlockState");
        if (isOutsideBuildHeight(y)) return Blocks.VOID_AIR.defaultBlockState();
        return NmsChunks.state(s.blockState(wx(x), y, wz(z)));
    }

    @Override
    public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }

    /** 바닐라 ProtoChunk.setBlockState: 높이 밖은 VOID_AIR 를 돌려주고 놓지 않는다. 아니면 옛 상태. */
    public BlockState setBlockState(BlockPos pos, BlockState state, boolean moved) {
        GeneratorInternals.StageChunk s = stage("setBlockState");
        int y = pos.getY();
        if (isOutsideBuildHeight(y)) return Blocks.VOID_AIR.defaultBlockState();
        int x = wx(pos.getX()), z = wz(pos.getZ());
        BlockState old = NmsChunks.state(s.blockState(x, y, z));
        s.setBlockState(x, y, z, state.furnaceStateId());
        return old;
    }

    /** 바닐라 ChunkAccess.getNoiseBiome(높이는 끝 칸으로 죈다). */
    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz) {
        GeneratorInternals.StageChunk s = stage("getNoiseBiome");
        int minQ = s.minY() >> 2, maxQ = minQ + (s.height() >> 2) - 1;
        String key = s.biome(qx, Math.max(minQ, Math.min(maxQ, qy)), qz);
        Holder<Biome> h = NmsChunks.biome(key);
        if (h == null) throw new IllegalStateException("unknown biome in a generating chunk: " + key);
        return h;
    }

    // ------------------------------------------------------------------ 서버가 쥔 단계 자료 — 이 객체에 쓰면 조용히 사라지므로 거절한다

    private static UnsupportedNmsCall kept(String what) {
        return new UnsupportedNmsCall("ProtoChunk#" + what, "the server keeps this part of a generating chunk itself");
    }

    public void addEntity(net.minecraft.world.entity.Entity entity) { throw kept("addEntity"); }

    public void addEntity(net.minecraft.nbt.CompoundTag tag) { throw kept("addEntity"); }

    public java.util.List<net.minecraft.nbt.CompoundTag> getEntities() { throw kept("getEntities"); }

    public net.minecraft.world.ticks.TickContainerAccess<net.minecraft.world.level.block.Block> getBlockTicks() { throw kept("getBlockTicks"); }

    public net.minecraft.world.ticks.TickContainerAccess<net.minecraft.world.level.material.Fluid> getFluidTicks() { throw kept("getFluidTicks"); }

    public net.minecraft.world.level.chunk.CarvingMask getCarvingMask(net.minecraft.world.level.levelgen.GenerationStep.Carving step) { throw kept("getCarvingMask"); }

    public net.minecraft.world.level.chunk.CarvingMask getOrCreateCarvingMask(net.minecraft.world.level.levelgen.GenerationStep.Carving step) { throw kept("getOrCreateCarvingMask"); }

    public void setCarvingMask(net.minecraft.world.level.levelgen.GenerationStep.Carving step, net.minecraft.world.level.chunk.CarvingMask mask) { throw kept("setCarvingMask"); }
}
