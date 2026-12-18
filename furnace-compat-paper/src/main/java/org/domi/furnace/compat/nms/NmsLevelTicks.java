package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.world.World;

/**
 * 서버 레벨의 예약 틱(바닐라 {@code ServerLevel.blockTicks}·{@code fluidTicks}, 2026-12-18): {@code getBlockTicks()}·{@code getFluidTicks()} 가 준다.
 * 껍데기 {@code LevelTicks} 의 진짜 생성자로 빈 것을 만든 뒤 서버 예약 틱을 읽고 쓰는 공개 멤버를 덮는다(덮지 않은 비공개 몸통은 빈 필드만 본다).
 * <ul>
 *   <li>schedule: 서버 scheduleTick 과 같다({@link NmsEffects#run} — 다른 스레드면 주인 region 작업으로, 기다리지 않는다). 지연은 바닐라 createTick 의
 *       반대로 실행 시각 - 레벨 게임 시각, 순번은 서버가 매긴다(바닐라도 레벨 카운터에서 받는다).</li>
 *   <li>hasScheduledTick·willTickThisTick: 그 칸의 주인 region 에서 서버 예약을 본다({@link NmsOwner} — 틱 스레드가 아니면 주인에게 넘겨 기다린다).
 *       청크가 로드돼 있지 않으면 거짓(바닐라: 그 청크의 예약 컨테이너가 없다).</li>
 *   <li>count: region 마다 마지막 틱 끝에 잰 예약 수의 합(아무 스레드).</li>
 * </ul>
 * 영역 복사·지우기(copyArea·clearArea)와 틱 돌리기·컨테이너 넣기·빼기는 서버가 하는 일이라 덮지 않는다.
 */
public final class NmsLevelTicks<T> extends LevelTicks<T> {

    private final ServerLevel level;
    private final boolean fluid;

    @SuppressWarnings({"rawtypes", "unchecked"})
    public NmsLevelTicks(ServerLevel level, boolean fluid) {
        super(pos -> true, (java.util.function.Supplier) () -> null);
        this.level = level;
        this.fluid = fluid;
    }

    @Override
    public void schedule(ScheduledTick<T> tick) {
        long delay = tick.triggerTick() - level.serverLevelData.getGameTime();
        int d = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, delay));
        if (fluid) {
            NmsEffects.run(level, tick.pos(), NmsEffects.SCHEDULE_FLUID_TICK, fluidType(tick.type()), d, tick.priority().getValue(), 0L,
                    "LevelTicks#schedule(Fluid)");
        } else {
            NmsEffects.run(level, tick.pos(), NmsEffects.SCHEDULE_BLOCK_TICK, blockState(tick.type()), d, tick.priority().getValue(), 0L,
                    "LevelTicks#schedule(Block)");
        }
    }

    @Override
    public boolean hasScheduledTick(BlockPos pos, T type) {
        return query(pos, type, fluid ? ChunkInternals.EFFECT_HAS_FLUID_TICK : ChunkInternals.EFFECT_HAS_BLOCK_TICK, "LevelTicks#hasScheduledTick");
    }

    @Override
    public boolean willTickThisTick(BlockPos pos, T type) {
        return query(pos, type, fluid ? ChunkInternals.EFFECT_WILL_FLUID_TICK : ChunkInternals.EFFECT_WILL_BLOCK_TICK, "LevelTicks#willTickThisTick");
    }

    @Override
    public int count() { return NmsChunks.bridge().scheduledTickCount(NmsEffects.world(level, "LevelTicks#count"), fluid); }

    private boolean query(BlockPos pos, T type, int kind, String what) {
        World w = NmsEffects.world(level, what);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ(), a = fluid ? fluidType(type) : blockState(type);
        var br = NmsChunks.bridge();
        if (!br.isLoaded(w, x >> 4, z >> 4)) return false;
        return NmsOwner.call(w, x, y, z, what, () -> br.blockEffectNow(w, kind, x, y, z, a, 0, 0, 0L)) > 0;
    }

    private static int blockState(Object block) { return ((net.minecraft.world.level.block.Block) block).defaultBlockState().furnaceStateId(); }

    private static int fluidType(Object fluid) { return NmsPlacement.fluidType((net.minecraft.world.level.material.Fluid) fluid); }
}
