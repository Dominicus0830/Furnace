package org.domi.furnace.compat.nms;

import net.minecraft.core.AxisCycle;
import net.minecraft.core.Direction;
import org.domi.furnace.compat.nms.link.LinkTarget;

/**
 * 모양 격자(바닐라 몸통 VoxelShape·DiscreteVoxelShape, 2026-12-05)가 기대는 작은 바닐라 동작의 연결 대상.
 * AxisCycle 은 상수마다 몸통이 있는 열거형(바닐라 AxisCycle$1~3)이라 껍데기가 상수를 평범한 객체로 만들고 메서드를 던진다 — 여기서 상수별 동작을 그대로 준다.
 */
public final class NmsShapeLinks {

    private NmsShapeLinks() {}

    /** 바닐라 AxisCycle.cycle(x, y, z, axis): NONE (x,y,z), FORWARD (z,x,y), BACKWARD (y,z,x) 순서로 축이 고른다. */
    @LinkTarget(check = "pure")
    public static int cycle(AxisCycle self, int x, int y, int z, Direction.Axis axis) {
        return switch (self.ordinal()) {
            case 0 -> axis.choose(x, y, z);
            case 1 -> axis.choose(z, x, y);
            default -> axis.choose(y, z, x);
        };
    }

    @LinkTarget(check = "pure")
    public static double cycle(AxisCycle self, double x, double y, double z, Direction.Axis axis) {
        return switch (self.ordinal()) {
            case 0 -> axis.choose(x, y, z);
            case 1 -> axis.choose(z, x, y);
            default -> axis.choose(y, z, x);
        };
    }

    /** 바닐라 AxisCycle.cycle(axis): NONE 그대로, FORWARD 다음 축, BACKWARD 앞 축(Math.floorMod(서수 ±1, 3)). */
    @LinkTarget(check = "pure")
    public static Direction.Axis cycle(AxisCycle self, Direction.Axis axis) {
        int o = self.ordinal();
        if (o == 0) return axis;
        return AxisCycle.AXIS_VALUES[Math.floorMod(axis.ordinal() + (o == 1 ? 1 : -1), 3)];
    }

    /** 바닐라 AxisCycle.inverse(): NONE 자기, FORWARD ↔ BACKWARD. */
    @LinkTarget(check = "pure")
    public static AxisCycle inverse(AxisCycle self) {
        return switch (self.ordinal()) {
            case 0 -> self;
            case 1 -> AxisCycle.BACKWARD;
            default -> AxisCycle.FORWARD;
        };
    }

    /** 바닐라 Util.pauseInIde(t): 개발 환경(SharedConstants.IS_RUNNING_IN_IDE)이 아니면 받은 것을 그대로 돌려준다 — 서버는 늘 아니다. */
    @LinkTarget(check = "pure")
    public static Throwable pauseInIde(Throwable t) {
        return t;
    }
}
