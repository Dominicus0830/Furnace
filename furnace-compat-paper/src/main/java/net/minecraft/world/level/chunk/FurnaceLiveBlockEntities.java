package net.minecraft.world.level.chunk;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/** Furnace: 로드된 청크의 블록 엔티티 표({@link LevelChunk#blockEntities}) — 서버 청크를 비추는 보기. */
final class FurnaceLiveBlockEntities extends AbstractMap<BlockPos, BlockEntity> {

    private final LevelChunk chunk;

    FurnaceLiveBlockEntities(LevelChunk chunk) { this.chunk = chunk; }

    @Override
    public Set<Entry<BlockPos, BlockEntity>> entrySet() { return Collections.unmodifiableMap(chunk.getBlockEntities()).entrySet(); }

    @Override
    public BlockEntity get(Object key) { return key instanceof BlockPos p ? chunk.getBlockEntity(p) : null; }

    @Override
    public boolean containsKey(Object key) { return get(key) != null; }

    @Override
    public BlockEntity remove(Object key) { return key instanceof BlockPos p ? chunk.furnaceRemoveBlockEntity(p) : null; }

    @Override
    public BlockEntity put(BlockPos key, BlockEntity value) {
        throw new UnsupportedNmsCall("LevelChunk#blockEntities.put", "putting into the chunk table directly skips the setBlockEntity checks; use addAndRegisterBlockEntity");
    }
}
