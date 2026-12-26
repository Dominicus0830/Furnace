package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.util.misc.PlayerAreaMap;
import com.destroystokyo.paper.util.misc.PooledLinkedHashSets;
import java.util.List;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

/**
 * 필드 리다이렉트 대상(명세 {@code =>} 줄): Paper 1.20.1 의 청크마다 가까운 플레이어 표. Paper 는 플레이어가 움직일 때마다 표를 고치지만 Furnace 는 표를 두지 않으므로,
 * 읽을 때 지금 자리로 만들고 플레이어의 청크·거리·목록이 그대로인 동안 그 표를 다시 준다(여러 스레드가 읽기만 한다).
 */
public final class NmsPlayerAreaMaps {

    private NmsPlayerAreaMaps() {}

    /** 만들 때의 플레이어와 청크·거리. 나간 플레이어를 붙잡지 않게 {@code ChunkMap} 은 이것을 약하게 든다. */
    public record Built(PlayerAreaMap map, List<ServerPlayer> players, long[] chunks, int[] ranges) {

        private boolean current(List<ServerPlayer> now) {
            if (now.size() != players.size()) return false;
            for (int i = 0; i < chunks.length; i++) {
                ServerPlayer p = now.get(i);
                if (p != players.get(i) || p.chunkPosition().toLong() != chunks[i] || range(p) != ranges[i]) return false;
            }
            return true;
        }
    }

    private static int range(ServerPlayer p) { return p.getBukkitEntity().getSimulationDistance(); }

    /** {@code playerMobDistanceMap}: 플레이어마다 틱 거리의 정사각형. 플레이어마다 몹 수를 세지 않는 설정이면 Paper 처럼 null. */
    public static PlayerAreaMap mobDistance(ChunkMap self) {
        if (!self.level.paperConfig().entities.spawning.perPlayerMobSpawns) return null;
        List<ServerPlayer> now = List.copyOf(self.level.players());
        Built built = self.furnaceMobDistance.get();
        if (built != null && built.current(now)) return built.map;
        synchronized (self) {
            built = self.furnaceMobDistance.get();
            if (built == null || !built.current(now)) self.furnaceMobDistance = new java.lang.ref.WeakReference<>(built = build(now));
            return built.map;
        }
    }

    private static Built build(List<ServerPlayer> players) {
        PlayerAreaMap map = new PlayerAreaMap(new PooledLinkedHashSets<>());
        long[] chunks = new long[players.size()];
        int[] ranges = new int[chunks.length];
        for (int i = 0; i < chunks.length; i++) {
            ServerPlayer p = players.get(i);
            ChunkPos at = p.chunkPosition();
            chunks[i] = at.toLong();
            ranges[i] = range(p);
            map.add(p, at.x, at.z, ranges[i]);
        }
        return new Built(map, players, chunks, ranges);
    }

    /** {@code ServerPlayer.cachedSingleHashSet}: 이 플레이어 하나만 든 묶음(플레이어마다 같은 객체). */
    public static PooledLinkedHashSets.PooledObjectLinkedOpenHashSet<ServerPlayer> single(ServerPlayer self) { return self.furnaceSingleSet(); }
}
