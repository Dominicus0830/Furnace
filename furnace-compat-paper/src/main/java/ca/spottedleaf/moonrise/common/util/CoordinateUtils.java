package ca.spottedleaf.moonrise.common.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Paper(Moonrise) 좌표·키 계산 모음. 청크 키는 바닐라 {@code ChunkPos.asLong} 과 같다(z 위 32비트·x 아래 32비트). 구역 키는 y(아래 20비트)·z(22비트)·x(22비트) 순서로
 * 바닐라 {@code SectionPos.asLong} 과 같다. 순수 계산이라 아무 스레드.
 */
public final class CoordinateUtils {

    private CoordinateUtils() {}

    public static long getChunkKey(final BlockPos pos) { return getChunkKey(pos.getX() >> 4, pos.getZ() >> 4); }

    public static long getChunkKey(final Entity entity) { return ((Mth.lfloor(entity.getZ()) >> 4) << 32) | ((Mth.lfloor(entity.getX()) >> 4) & 0xFFFFFFFFL); }

    public static long getChunkKey(final ChunkPos pos) { return getChunkKey(pos.x, pos.z); }

    public static long getChunkKey(final SectionPos pos) { return getChunkKey(pos.getX(), pos.getZ()); }

    public static long getChunkKey(final int x, final int z) { return ((long) z << 32) | (x & 0xFFFFFFFFL); }

    public static int getChunkX(final long chunkKey) { return (int) chunkKey; }

    public static int getChunkZ(final long chunkKey) { return (int) (chunkKey >>> 32); }

    public static int getChunkCoordinate(final double blockCoordinate) { return Mth.floor(blockCoordinate) >> 4; }

    private static final int SECTION_X_BITS = 22;
    private static final long SECTION_X_MASK = (1L << SECTION_X_BITS) - 1;
    private static final int SECTION_Y_BITS = 20;
    private static final long SECTION_Y_MASK = (1L << SECTION_Y_BITS) - 1;
    private static final int SECTION_Z_BITS = 22;
    private static final long SECTION_Z_MASK = (1L << SECTION_Z_BITS) - 1;
    private static final int SECTION_Y_SHIFT = 0;
    private static final int SECTION_Z_SHIFT = SECTION_Y_SHIFT + SECTION_Y_BITS;
    private static final int SECTION_X_SHIFT = SECTION_Z_SHIFT + SECTION_Z_BITS;

    public static long getChunkSectionKey(final int x, final int y, final int z) {
        return ((x & SECTION_X_MASK) << SECTION_X_SHIFT) | ((y & SECTION_Y_MASK) << SECTION_Y_SHIFT) | ((z & SECTION_Z_MASK) << SECTION_Z_SHIFT);
    }

    public static long getChunkSectionKey(final SectionPos pos) { return getChunkSectionKey(pos.getX(), pos.getY(), pos.getZ()); }

    public static long getChunkSectionKey(final ChunkPos pos, final int y) { return getChunkSectionKey(pos.x, y, pos.z); }

    public static long getChunkSectionKey(final BlockPos pos) { return getChunkSectionKey(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4); }

    public static long getChunkSectionKey(final Entity entity) {
        return getChunkSectionKey((int) (Mth.lfloor(entity.getX()) >> 4), (int) (Mth.lfloor(entity.getY()) >> 4), (int) (Mth.lfloor(entity.getZ()) >> 4));
    }

    public static int getChunkSectionX(final long key) { return (int) (key << (Long.SIZE - (SECTION_X_SHIFT + SECTION_X_BITS)) >> (Long.SIZE - SECTION_X_BITS)); }

    public static int getChunkSectionY(final long key) { return (int) (key << (Long.SIZE - (SECTION_Y_SHIFT + SECTION_Y_BITS)) >> (Long.SIZE - SECTION_Y_BITS)); }

    public static int getChunkSectionZ(final long key) { return (int) (key << (Long.SIZE - (SECTION_Z_SHIFT + SECTION_Z_BITS)) >> (Long.SIZE - SECTION_Z_BITS)); }

    public static int getBlockX(final Vec3 pos) { return Mth.floor(pos.x); }

    public static int getBlockY(final Vec3 pos) { return Mth.floor(pos.y); }

    public static int getBlockZ(final Vec3 pos) { return Mth.floor(pos.z); }

    public static int getChunkX(final Vec3 pos) { return Mth.floor(pos.x) >> 4; }

    public static int getChunkY(final Vec3 pos) { return Mth.floor(pos.y) >> 4; }

    public static int getChunkZ(final Vec3 pos) { return Mth.floor(pos.z) >> 4; }
}
