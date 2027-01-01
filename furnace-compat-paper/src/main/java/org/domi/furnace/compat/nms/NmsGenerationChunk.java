package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.worldgen.GenerationChunk;

/** NMS 청크({@link ChunkAccess})를 Furnace {@link GenerationChunk} 로(Paper CraftChunkData 를 플러그인이 NMS 청크로 직접 만든 길). */
public final class NmsGenerationChunk implements GenerationChunk {

    private final ChunkAccess access;
    private final int minY, maxY;

    public NmsGenerationChunk(ChunkAccess access, int minHeight, int maxHeight) {
        this.access = java.util.Objects.requireNonNull(access, "chunk");
        this.minY = minHeight;
        this.maxY = maxHeight - 1;
    }

    /** 바닐라 ChunkAccess 의 추상 쓰기 — 몸통이 전체 껍데기에만 있고 컴파일 틀에는 없어 손잡이로 부른다. */
    private static final java.lang.invoke.MethodHandle SET_STATE = method("setBlockState",
            net.minecraft.world.level.block.state.BlockState.class, BlockPos.class, net.minecraft.world.level.block.state.BlockState.class, boolean.class);
    private static final java.lang.invoke.MethodHandle SET_ENTITY = method("setBlockEntity", void.class, net.minecraft.world.level.block.entity.BlockEntity.class);

    private static java.lang.invoke.MethodHandle method(String name, Class<?> returns, Class<?>... args) {
        try {
            return java.lang.invoke.MethodHandles.publicLookup().findVirtual(ChunkAccess.class, name, java.lang.invoke.MethodType.methodType(returns, args));
        } catch (ReflectiveOperationException e) {
            return null;   // 컴파일 틀만 있는 실행(껍데기 없음)
        }
    }

    private void invoke(java.lang.invoke.MethodHandle method, Object... args) {
        if (method == null) throw new UnsupportedNmsCall("NmsGenerationChunk#setBlock", "the chunk class has no write method here");
        try {
            method.bindTo(access).invokeWithArguments(args);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    public ChunkAccess access() { return access; }

    private BlockPos pos(int x, int y, int z) { return new BlockPos(access.getPos().getMinBlockX() + (x & 15), y, access.getPos().getMinBlockZ() + (z & 15)); }

    @Override public String world() { throw new UnsupportedNmsCall("NmsGenerationChunk#world", "a chunk built by a plugin has no world"); }
    @Override public int chunkX() { return access.getPos().x; }
    @Override public int chunkZ() { return access.getPos().z; }
    @Override public long seed() { throw new UnsupportedNmsCall("NmsGenerationChunk#seed", "a chunk built by a plugin has no world"); }
    @Override public int minY() { return minY; }
    @Override public int maxY() { return maxY; }
    @Override public int seaLevel() { throw new UnsupportedNmsCall("NmsGenerationChunk#seaLevel", "a chunk built by a plugin has no world"); }

    @Override public BlockData block(int x, int y, int z) { return CraftBlockData.fromData(access.getBlockState(pos(x, y, z))).furnace(); }

    @Override public String blockType(int x, int y, int z) { return block(x, y, z).type(); }

    @Override
    public void setBlock(int x, int y, int z, BlockData data) {
        BlockPos at = pos(x, y, z);
        var state = ((CraftBlockData) org.domi.furnace.compat.paper.CompatBlockData.of(data)).getState();
        invoke(SET_STATE, at, state, false);
        // Paper CraftChunkData#setBlock: 블록 엔티티가 있는 블록이면 만들어 넣는다
        if (state.getBlock() instanceof EntityBlock block) {
            var entity = block.newBlockEntity(at, state);
            if (entity != null) invoke(SET_ENTITY, entity);
        }
    }

    @Override
    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockData data) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) setBlock(x, y, z, data);
            }
        }
    }

    @Override
    public String biome(int x, int y, int z) {
        return access.getNoiseBiome(x >> 2, y >> 2, z >> 2).unwrapKey().map(k -> k.location().toString()).orElse(null);
    }

    @Override
    public void setBiome(int x, int y, int z, String biome) {
        access.setBiome(x >> 2, y >> 2, z >> 2, access.biomeRegistry.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(
                Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(biome))));
    }

    @Override
    public int highestBlockY(int x, int z) { return access.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x & 15, z & 15); }
}
