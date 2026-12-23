package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.domi.furnace.api.internal.LevelInternals.ChunkTick;

/**
 * 로드된 청크 하나의 예약 틱(바닐라 {@code LevelChunk.blockTicks}·{@code fluidTicks}, 2026-12-23): 서버 큐의 보기라 부를 때마다 그 청크 주인에게서 읽고 쓴다
 * ({@link NmsOwner}). 넣기는 레벨 예약({@link NmsLevelTicks#schedule})과 같다. 순번은 서버가 매긴다.
 */
public final class NmsChunkTicks<T> extends LevelChunkTicks<T> {

    private final ServerLevel level;
    private final ChunkPos pos;
    private final boolean fluid;

    public NmsChunkTicks(ServerLevel level, ChunkPos pos, boolean fluid) {
        this.level = level;
        this.pos = pos;
        this.fluid = fluid;
    }

    @SuppressWarnings("unchecked")
    private LevelTicks<T> all() { return (LevelTicks<T>) (fluid ? level.getFluidTicks() : level.getBlockTicks()); }

    private <R> R owned(String what, Supplier<R> task) {
        return NmsOwner.call(NmsEffects.world(level, what), pos.getMinBlockX(), NmsOwner.CHUNK_LEVEL, pos.getMinBlockZ(), what, task);
    }

    /** 바닐라 큐의 배열 차례. 실행 시각은 레벨 게임 시각 + 남은 틱. */
    private List<ScheduledTick<T>> ticks(String what) {
        List<ChunkTick> now = owned(what, () -> NmsLevels.bridge().chunkTicksNow(level.getWorld().furnaceHandle(), pos.x, pos.z, fluid));
        long time = level.serverLevelData.getGameTime();
        List<ScheduledTick<T>> out = new ArrayList<>(now.size());
        for (ChunkTick t : now) out.add(view(t, time));
        return out;
    }

    private ScheduledTick<T> view(ChunkTick t, long time) {
        return new ScheduledTick<>(type(t.type()), new BlockPos(t.x(), t.y(), t.z()), time + t.delay(), TickPriority.byValue(t.priority()), t.order());
    }

    @SuppressWarnings("unchecked")
    private T type(int id) {
        if (!fluid) return (T) NmsChunks.state(id).getBlock();
        return (T) switch (id) {
            case 1 -> Fluids.FLOWING_WATER;
            case 2 -> Fluids.WATER;
            case 3 -> Fluids.FLOWING_LAVA;
            case 4 -> Fluids.LAVA;
            default -> Fluids.EMPTY;
        };
    }

    private static ChunkTick first(List<ChunkTick> ticks) {   // 바닐라 ScheduledTick.DRAIN_ORDER
        ChunkTick best = null;
        for (ChunkTick t : ticks) if (best == null || ORDER.compare(t, best) < 0) best = t;
        return best;
    }

    private static final java.util.Comparator<ChunkTick> ORDER =
            java.util.Comparator.comparingLong(ChunkTick::delay).thenComparingInt(ChunkTick::priority).thenComparingLong(ChunkTick::order);

    @Override
    public void schedule(ScheduledTick<T> tick) { all().schedule(tick); }

    @Override
    public boolean hasScheduledTick(BlockPos at, T type) {
        return at.getX() >> 4 == pos.x && at.getZ() >> 4 == pos.z && all().hasScheduledTick(at, type);   // 바닐라: 이 청크의 묶음에 있는 칸만
    }

    @Override
    public ScheduledTick<T> peek() {
        ChunkTick t = first(owned("LevelChunkTicks#peek", () -> NmsLevels.bridge().chunkTicksNow(level.getWorld().furnaceHandle(), pos.x, pos.z, fluid)));
        return t == null ? null : view(t, level.serverLevelData.getGameTime());
    }

    @Override
    public ScheduledTick<T> poll() {
        ChunkTick t = owned("LevelChunkTicks#poll", () -> {
            var world = level.getWorld().furnaceHandle();
            ChunkTick head = first(NmsLevels.bridge().chunkTicksNow(world, pos.x, pos.z, fluid));
            if (head != null) NmsLevels.bridge().removeChunkTicksNow(world, pos.x, pos.z, fluid, head::equals);
            return head;
        });
        return t == null ? null : view(t, level.serverLevelData.getGameTime());
    }

    @Override
    public void removeIf(Predicate<ScheduledTick<T>> remove) {
        long time = level.serverLevelData.getGameTime();
        owned("LevelChunkTicks#removeIf", () ->
                NmsLevels.bridge().removeChunkTicksNow(level.getWorld().furnaceHandle(), pos.x, pos.z, fluid, t -> remove.test(view(t, time))));
    }

    @Override
    public Stream<ScheduledTick<T>> getAll() { return ticks("LevelChunkTicks#getAll").stream(); }

    @Override
    public int count() { return ticks("LevelChunkTicks#count").size(); }

    @Override
    public ListTag save(long time, Function<T, String> name) {
        var copy = new LevelChunkTicks<T>();
        for (ScheduledTick<T> t : ticks("LevelChunkTicks#save")) copy.schedule(t);
        return copy.save(time, name);
    }

    /** 로드된 청크의 예약은 서버가 이미 풀었다. */
    @Override
    public void unpack(long time) {}

    @Override
    public void setOnTickAdded(BiConsumer<LevelChunkTicks<T>, ScheduledTick<T>> listener) {
        throw new UnsupportedNmsCall("LevelChunkTicks#setOnTickAdded", "the ticks of a loaded chunk are run by the server, which does not report each new tick");
    }

    @Override
    public String toString() { return "NmsChunkTicks[" + pos + (fluid ? ", fluid]" : ", block]"); }

    /** 블록 이름(저장 꼴)을 블록으로. */
    public static java.util.Optional<Block> block(String name) {
        return java.util.Optional.ofNullable(net.minecraft.resources.ResourceLocation.tryParse(name))
                .flatMap(k -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(k));
    }

    /** 유체 이름을 유체로. */
    public static java.util.Optional<net.minecraft.world.level.material.Fluid> fluid(String name) {
        return java.util.Optional.ofNullable(net.minecraft.resources.ResourceLocation.tryParse(name))
                .flatMap(k -> net.minecraft.core.registries.BuiltInRegistries.FLUID.getOptional(k));
    }
}
