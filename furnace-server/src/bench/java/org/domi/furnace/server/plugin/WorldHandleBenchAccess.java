// 벤치가 플러그인 쪽 칸 쓰기(Block.set — Bukkit Block#setType 이 타는 길)를 서버 조립 없이 부르는 통로(LagSceneBench).
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.world.World;

public final class WorldHandleBenchAccess {
    private final WorldHandle handle;

    public WorldHandleBenchAccess(World world) { handle = new WorldHandle(null, world); }

    public boolean set(int x, int y, int z, BlockData data) { return handle.setNow(new BlockPos(x, y, z), data); }
}
