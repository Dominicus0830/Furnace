package net.minecraft.world.level.chunk;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.domi.furnace.compat.nms.NmsBlockEntityClasses;

/**
 * Furnace: 플러그인이 {@code new LevelChunk(…)} 로 직접 만든 청크의 몸통(2026-12-23, {@link ChunkAccess#furnaceLoose()}). 월드에 없는 청크라 섹션·하이트맵·블록
 * 엔티티 표만 바닐라 순서로 고치고, <b>그 자리의 서버 월드에 닿는 일(놓기·치우기 반응, 빛 다시 계산)은 하지 않는다</b> — Paper 는 반응을 월드의 같은 칸에 돌린다.
 */
final class FurnaceLooseLevelChunk {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(LevelChunk.class);
    /** 바닐라 setBlockState 가 고치는 차례. */
    private static final Heightmap.Types[] LIVE = {Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Heightmap.Types.OCEAN_FLOOR,
            Heightmap.Types.WORLD_SURFACE};

    private FurnaceLooseLevelChunk() {}

    static BlockState getBlockState(LevelChunk c, BlockPos pos) {
        LevelChunkSection s = c.sections[c.getSectionIndex(pos.getY())];
        return s.hasOnlyAir() ? Blocks.AIR.defaultBlockState() : s.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
    }

    static BlockState setBlockState(LevelChunk c, BlockPos pos, BlockState state) {
        int x = pos.getX() & 15, y = pos.getY(), z = pos.getZ() & 15;
        LevelChunkSection s = c.sections[c.getSectionIndex(y)];
        if (s.hasOnlyAir() && state.isAir()) return null;
        BlockState old = s.setBlockState(x, y & 15, z, state);
        if (old == state) return null;
        for (Heightmap.Types t : LIVE) c.heightmaps.get(t).update(x, y, z, state);
        if (old.hasBlockEntity() && old.getBlock() != state.getBlock()) c.removeBlockEntity(pos);
        if (state.hasBlockEntity()) {
            BlockEntity be = getBlockEntity(c, pos, false);
            if (be != null && !be.getType().isValid(state)) {
                c.removeBlockEntity(pos);
                be = null;
            }
            if (be != null) {
                be.setBlockState(state);
            } else {
                be = create(pos, state);
                if (be != null) c.addAndRegisterBlockEntity(be);
            }
        }
        c.setUnsaved(true);
        return old;
    }

    /** 바닐라 getBlockEntity(pos, 종류): 표 → 아직 안 만든 NBT → (create 면) 블록이 가지는 새것. 지워진 것은 표에서 뺀다. */
    static BlockEntity getBlockEntity(LevelChunk c, BlockPos pos, boolean create) {
        Map<BlockPos, BlockEntity> table = c.blockEntities;
        BlockEntity be = table.get(pos);
        if (be == null) {
            CompoundTag waiting = c.pendingBlockEntities.remove(pos);
            if (waiting != null) {
                be = promote(c, pos, waiting);
                if (be != null) return be;
            }
        }
        if (be == null) {
            if (!create) return null;
            be = create(pos, c.getBlockState(pos));
            if (be != null) c.addAndRegisterBlockEntity(be);
        } else if (be.isRemoved()) {
            table.remove(pos);
            return null;
        }
        return be;
    }

    private static BlockEntity create(BlockPos pos, BlockState state) {
        return state.hasBlockEntity() && state.getBlock() instanceof EntityBlock ? NmsBlockEntityClasses.newBlockEntity(state.getBlock(), pos, state) : null;
    }

    private static BlockEntity promote(LevelChunk c, BlockPos pos, CompoundTag tag) {
        BlockState here = c.getBlockState(pos);
        BlockEntity be;
        if (!"DUMMY".equals(tag.getString("id"))) {
            be = Load.of(pos, here, tag, c.level.registryAccess());
        } else {
            be = create(pos, here);
            if (be == null) LOG.warn("Tried to load a DUMMY block entity @ {} but found not block entity block {} at location", pos, here);
        }
        if (be == null) {
            LOG.warn("Tried to load a block entity for block {} but failed at location {}", here, pos);
            return null;
        }
        be.setLevel(c.level);
        c.addAndRegisterBlockEntity(be);
        return be;
    }

    /** Paper 몸통 {@code BlockEntity.loadStatic}(껍데기가 채운다 — 컴파일 때는 보이지 않는다). */
    private static final class Load {
        private static final MethodHandle STATIC;

        static {
            try {
                STATIC = MethodHandles.lookup().findStatic(BlockEntity.class, "loadStatic",
                        MethodType.methodType(BlockEntity.class, BlockPos.class, BlockState.class, CompoundTag.class, HolderLookup.Provider.class));
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        static BlockEntity of(BlockPos pos, BlockState state, CompoundTag tag, HolderLookup.Provider registries) {
            try {
                return (BlockEntity) STATIC.invokeExact(pos, state, tag, registries);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
