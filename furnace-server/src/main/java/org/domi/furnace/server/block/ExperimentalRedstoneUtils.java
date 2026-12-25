// 바닐라 ExperimentalRedstoneUtils(1.21.3): 실험 기능이 켜졌을 때만 이웃 갱신의 방향을 만든다. 꺼져 있으면 null 이고 난수도 쓰지 않는다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.FeatureFlags;

@VanillaPort("net.minecraft.world.level.redstone.ExperimentalRedstoneUtils")
public final class ExperimentalRedstoneUtils {

    private ExperimentalRedstoneUtils() {}

    /** front·up 은 방향 번호, 없으면 -1. */
    public static Orientation initialOrientation(BlockLevel level, int front, int up) {
        if (!FeatureFlags.redstoneExperiments()) return null;
        Orientation o = Orientation.random(level.random()).withSideBias(Orientation.LEFT);
        if (up >= 0) o = o.withUp(up);
        if (front >= 0) o = o.withFront(front);
        return o;
    }

    public static Orientation withFront(Orientation o, int dir) { return o == null ? null : o.withFront(dir); }
}
