package io.papermc.paper.util;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.compat.nms.NmsChunks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Paper(Moonrise) 틱 스레드 확인 자리. Paper 는 틱 스레드(주 스레드 하나)면 모든 칸에서 참이지만, Furnace 는 스레드가 여럿이라
 * "틱 스레드인가"({@link #isTickThread}: 전역 스레드 또는 region 스레드)와 "그 칸의 주인인가"({@code isTickThreadFor}: 그 칸의 청크를 가진 스레드, 전역 스레드의 빌림 구간 포함)를 가른다.
 * {@code ensureTickThread} 는 Paper 처럼 오류를 기록하고 {@link IllegalStateException} 을 던진다.
 * Furnace 의 틱 스레드는 이 클래스의 객체가 아니라서 {@link #getCurrentTickThread} 는 이 클래스 객체인 스레드에서만 값이 있다(아니면 null — Paper 는 ClassCastException).
 */
public class TickThread extends Thread {

    private static final Logger LOGGER = LoggerFactory.getLogger(TickThread.class);

    /** @deprecated Paper 와 같다. */
    @Deprecated
    public static void ensureTickThread(final String reason) {
        if (!isTickThread()) fail(reason);
    }

    /** Paper: {@code -Dpaper.strict-thread-checks} 를 켠 서버에서만 확인한다. */
    public static void softEnsureTickThread(final String reason) {
        if (Boolean.getBoolean("paper.strict-thread-checks")) ensureTickThread(reason);
    }

    public static void ensureTickThread(final ServerLevel world, final BlockPos pos, final String reason) {
        if (!isTickThreadFor(world, pos)) fail(reason);
    }

    public static void ensureTickThread(final ServerLevel world, final ChunkPos pos, final String reason) {
        if (!isTickThreadFor(world, pos)) fail(reason);
    }

    public static void ensureTickThread(final ServerLevel world, final int chunkX, final int chunkZ, final String reason) {
        if (!isTickThreadFor(world, chunkX, chunkZ)) fail(reason);
    }

    public static void ensureTickThread(final Entity entity, final String reason) {
        if (!isTickThreadFor(entity)) fail(reason);
    }

    public static void ensureTickThread(final ServerLevel world, final AABB aabb, final String reason) {
        if (!isTickThreadFor(world, aabb)) fail(reason);
    }

    public static void ensureTickThread(final ServerLevel world, final double blockX, final double blockZ, final String reason) {
        if (!isTickThreadFor(world, blockX, blockZ)) fail(reason);
    }

    private static void fail(final String reason) {
        LOGGER.error("Thread " + Thread.currentThread().getName() + " failed main thread check: " + reason, new Throwable());
        throw new IllegalStateException(reason);
    }

    public final int id; /* Paper 와 같다: getId 는 덮지 않는다(스레드 번호는 유일해야 한다) */

    private static final AtomicInteger ID_GENERATOR = new AtomicInteger();

    public TickThread(final String name) {
        this(null, name);
    }

    public TickThread(final Runnable run, final String name) {
        this(run, name, ID_GENERATOR.incrementAndGet());
    }

    private TickThread(final Runnable run, final String name, final int id) {
        super(run, name);
        this.id = id;
    }

    public static TickThread getCurrentTickThread() {
        return Thread.currentThread() instanceof TickThread t ? t : null;
    }

    /** 전역 스레드이거나 region 스레드인가. */
    public static boolean isTickThread() {
        return org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.api.Furnace.server().scheduler().isTickThread();
    }

    public static boolean isShutdownThread() {
        return false;
    }

    public static boolean isTickThreadFor(final ServerLevel world, final BlockPos pos) {
        return isTickThreadFor(world, pos.getX() >> 4, pos.getZ() >> 4);
    }

    public static boolean isTickThreadFor(final ServerLevel world, final ChunkPos pos) {
        return isTickThreadFor(world, pos.x, pos.z);
    }

    public static boolean isTickThreadFor(final ServerLevel world, final Vec3 pos) {
        return isTickThreadFor(world, pos.x, pos.z);
    }

    public static boolean isTickThreadFor(final ServerLevel world, final int chunkX, final int chunkZ) {
        return NmsChunks.bridge().ownsChunk(((org.bukkit.craftbukkit.CraftWorld) world.getWorld()).furnaceHandle(), chunkX, chunkZ);
    }

    public static boolean isTickThreadFor(final ServerLevel world, final AABB aabb) {
        return isTickThreadFor(world, floorToChunk(aabb.minX), floorToChunk(aabb.minZ), floorToChunk(aabb.maxX), floorToChunk(aabb.maxZ));
    }

    public static boolean isTickThreadFor(final ServerLevel world, final double blockX, final double blockZ) {
        return isTickThreadFor(world, floorToChunk(blockX), floorToChunk(blockZ));
    }

    /** 위치에서 속도만큼(buffer 칸 더) 움직일 범위의 청크를 모두 가졌는가. */
    public static boolean isTickThreadFor(final ServerLevel world, final Vec3 position, final Vec3 deltaMovement, final int buffer) {
        final int fromX = floorToChunk(position.x - buffer), fromZ = floorToChunk(position.z - buffer);
        final int toX = floorToChunk(position.x + deltaMovement.x + buffer), toZ = floorToChunk(position.z + deltaMovement.z + buffer);
        return isTickThreadFor(world, Math.min(fromX, toX), Math.min(fromZ, toZ), Math.max(fromX, toX), Math.max(fromZ, toZ));
    }

    /** 두 청크 모서리가 이루는 네모 안의 청크를 모두 가졌는가. */
    public static boolean isTickThreadFor(final ServerLevel world, final int fromChunkX, final int fromChunkZ, final int toChunkX, final int toChunkZ) {
        for (int x = Math.min(fromChunkX, toChunkX), maxX = Math.max(fromChunkX, toChunkX); x <= maxX; ++x) {
            for (int z = Math.min(fromChunkZ, toChunkZ), maxZ = Math.max(fromChunkZ, toChunkZ); z <= maxZ; ++z) {
                if (!isTickThreadFor(world, x, z)) return false;
            }
        }
        return true;
    }

    /** 가운데 청크에서 radius 만큼 둘레의 청크를 모두 가졌는가. */
    public static boolean isTickThreadFor(final ServerLevel world, final int chunkX, final int chunkZ, final int radius) {
        return isTickThreadFor(world, chunkX - radius, chunkZ - radius, chunkX + radius, chunkZ + radius);
    }

    public static boolean isTickThreadFor(final Entity entity) {
        final org.domi.furnace.api.entity.Entity h = entity.furnaceHandleOrNull();
        return h == null ? isTickThread() : h.isOwnedByCurrentThread();
    }

    private static int floorToChunk(final double v) {
        return (int) Math.floor(v) >> 4;
    }
}
