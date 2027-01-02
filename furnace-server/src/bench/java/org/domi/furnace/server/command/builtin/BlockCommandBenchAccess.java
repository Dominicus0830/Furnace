// 벤치가 /fill·/clone 의 본문을 명령 풀이 없이 부르는 통로(LagSceneBench).
package org.domi.furnace.server.command.builtin;

import org.domi.furnace.server.command.arguments.BlockStateArgument;
import org.domi.furnace.server.world.RegionLevel;

public final class BlockCommandBenchAccess {
    private BlockCommandBenchAccess() {}

    public static int fill(RegionLevel l, int x0, int y0, int z0, int x1, int y1, int z1, int state) {
        return BlockCommands.fillArea(l, x0, y0, z0, x1, y1, z1, BlockCommands.Mode.REPLACE, null, new BlockStateArgument.BlockInput(state, null), false);
    }

    public static int clone(RegionLevel l, int x0, int y0, int z0, int x1, int y1, int z1, int dx, int dy, int dz) {
        try {
            return CloneCommand.doClone(null, l, x0, y0, z0, x1, y1, z1, dx, dy, dz, (level, pos) -> true, CloneCommand.Mode.NORMAL, false);
        } catch (CloneCommand.Failed e) {
            throw new IllegalStateException(e.cause);
        }
    }
}
