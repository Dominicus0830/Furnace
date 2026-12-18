package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 서버 레벨 예약 틱(ServerLevel#getBlockTicks·getFluidTicks, 2026-12-18) — shim 쪽. {@link LevelTicksShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * Paper 처럼: 예약하면 그 칸·종류의 예약이 있고, 실행 시각이 지나 돌면 없어지고, 다른 블록·로드 안 된 청크는 없고, count 는 예약 수를 센다.
 */
public final class ShimLevelTicksProbe {
    static FurnaceTestServer server;

    private ShimLevelTicksProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 레코드 생성자(T, BlockPos, long, TickPriority, long) — 틀에 생성자가 없어 반사로. */
    @SuppressWarnings("unchecked")
    static <T> ScheduledTick<T> tick(T type, net.minecraft.core.BlockPos pos, long trigger) throws ReflectiveOperationException {
        return (ScheduledTick<T>) ScheduledTick.class.getConstructor(Object.class, net.minecraft.core.BlockPos.class, long.class, TickPriority.class, long.class)
                .newInstance(type, pos, trigger, TickPriority.NORMAL, 0L);
    }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("TicksProbe");
            server.tick(3);
            var loc = tp.player().location();
            BlockPos at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()) + 3, (int) Math.floor(loc.z()) + 2);
            ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            var pos = new net.minecraft.core.BlockPos(at.x(), at.y(), at.z());
            var far = new net.minecraft.core.BlockPos(at.x() + 100_000, at.y(), at.z());
            LevelTicks<net.minecraft.world.level.block.Block> blocks = level.getBlockTicks();
            LevelTicks<net.minecraft.world.level.material.Fluid> fluids = level.getFluidTicks();
            check(out, "same view", blocks, level.getBlockTicks());

            long now = level.serverLevelData.getGameTime();
            server.onRegion(at, () -> {
                try {
                    blocks.schedule(tick(Blocks.STONE, pos, now + 40));
                    fluids.schedule(tick(Fluids.WATER, pos.above(), now + 40));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                check(out, "block scheduled", true, blocks.hasScheduledTick(pos, Blocks.STONE));
                check(out, "other block", false, blocks.hasScheduledTick(pos, Blocks.DIRT));
                check(out, "fluid scheduled", true, fluids.hasScheduledTick(pos.above(), Fluids.WATER));
                check(out, "fluid other kind", false, fluids.hasScheduledTick(pos.above(), Fluids.LAVA));
                check(out, "not this tick", false, blocks.willTickThisTick(pos, Blocks.STONE));
                return null;
            });
            // 다른 스레드(시험 스레드)에서 물으면 주인 region 에 넘겨 기다린다
            check(out, "block scheduled from another thread", true, blocks.hasScheduledTick(pos, Blocks.STONE));
            check(out, "unloaded chunk", false, blocks.hasScheduledTick(far, Blocks.STONE));
            server.tick(2);
            check(out, "block count at least one", true, blocks.count() >= 1);
            check(out, "fluid count at least one", true, fluids.count() >= 1);
            server.tick(45);
            check(out, "ran and gone", false, blocks.hasScheduledTick(pos, Blocks.STONE));
        } finally {
            server.close();
        }
        return out;
    }
}
