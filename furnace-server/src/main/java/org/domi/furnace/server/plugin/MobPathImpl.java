// 서버 길(바닐라 Path)의 API 모습(MobPath) — 같은 객체를 보여 주므로 몹이 따라가면 다음 칸 번호가 바뀐다. 읽기마다 소유 스레드를 확인한다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.entity.MobPath;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.entity.ai.navigation.Node;
import org.domi.furnace.server.entity.ai.navigation.Path;

final class MobPathImpl implements MobPath {

    final Path path;
    private final Runnable check;

    MobPathImpl(Path path, Runnable check) {
        this.path = path;
        this.check = check;
    }

    private static BlockPos pos(Node n) { return new BlockPos(n.x, n.y, n.z); }

    @Override
    public List<BlockPos> nodes() {
        check.run();
        List<BlockPos> out = new ArrayList<>(path.getNodeCount());
        for (int i = 0; i < path.getNodeCount(); i++) out.add(pos(path.getNode(i)));
        return out;
    }

    @Override public int nextIndex() { check.run(); return path.getNextNodeIndex(); }

    @Override
    public BlockPos endNode() {
        check.run();
        Node n = path.getEndNode();
        return n == null ? null : pos(n);
    }

    @Override public boolean canReach() { check.run(); return path.canReach(); }
}
