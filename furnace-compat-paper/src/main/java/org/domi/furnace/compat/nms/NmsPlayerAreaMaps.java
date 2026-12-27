package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.util.misc.PlayerAreaMap;
import com.destroystokyo.paper.util.misc.PooledLinkedHashSets;
import java.util.List;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.spigotmc.TrackingRange;

/**
 * 필드 리다이렉트 대상(명세 {@code =>} 줄): Paper 1.20.1 의 청크마다 가까운 플레이어 표. Paper 는 플레이어가 움직일 때마다 표를 고치지만 Furnace 는 표를 두지 않으므로,
 * 읽을 때 지금 자리로 만들고 플레이어의 청크·거리·목록이 그대로인 동안 그 표를 다시 준다(여러 스레드가 읽기만 한다).
 */
public final class NmsPlayerAreaMaps {

    private NmsPlayerAreaMaps() {}

    private static final TrackingRange.TrackingRangeType[] TYPES = TrackingRange.TrackingRangeType.values();
    private static final int MOB_DISTANCE = 0, CHUNK_TICK = 1, GENERAL = 2, MOB_SPAWN = 3, TRACKERS = 4;
    /** {@code ChunkMap} 이 드는 표의 수. */
    public static final int KINDS = TRACKERS + TYPES.length;

    /** 만들 때의 플레이어와 청크·거리. 나간 플레이어를 붙잡지 않게 {@code ChunkMap} 은 이것을 약하게 든다. */
    public record Built(PlayerAreaMap map, List<ServerPlayer> players, long[] chunks, int[] ranges) {

        private boolean current(List<ServerPlayer> now, java.util.function.ToIntFunction<ServerPlayer> range) {
            if (now.size() != players.size()) return false;
            for (int i = 0; i < chunks.length; i++) {
                ServerPlayer p = now.get(i);
                if (p != players.get(i) || p.chunkPosition().toLong() != chunks[i] || range.applyAsInt(p) != ranges[i]) return false;
            }
            return true;
        }
    }

    private static int range(ServerPlayer p) { return p.getBukkitEntity().getSimulationDistance(); }

    /** {@code playerMobDistanceMap}: 플레이어마다 틱 거리의 정사각형. 플레이어마다 몹 수를 세지 않는 설정이면 Paper 처럼 null. */
    public static PlayerAreaMap mobDistance(ChunkMap self) {
        if (!self.level.paperConfig().entities.spawning.perPlayerMobSpawns) return null;
        return area(self, MOB_DISTANCE, NmsPlayerAreaMaps::range);
    }

    /** {@code playerChunkTickRangeMap}: 플레이어마다 무작위 틱이 도는 8청크. */
    public static PlayerAreaMap chunkTick(ChunkMap self) { return area(self, CHUNK_TICK, p -> 8); }

    /** {@code playerGeneralAreaMap}: 플레이어마다 40청크(가까운 플레이어 찾기). */
    public static PlayerAreaMap general(ChunkMap self) { return area(self, GENERAL, p -> 40); }

    /** {@code playerMobSpawnMap}: 플레이어마다 몹이 저절로 나는 거리. */
    public static PlayerAreaMap mobSpawn(ChunkMap self) { return area(self, MOB_SPAWN, p -> spawnRange(self)); }

    /** Paper 가 PlayerNaturallySpawnCreaturesEvent 에 싣는 거리: 설정값, 시야 거리와 8 을 넘지 않는다. */
    static int spawnRange(ChunkMap self) {
        var c = self.level.spigotConfig;
        return Math.min(8, Math.min(c.mobSpawnRange, c.viewDistance));
    }

    /** {@code entityTrackerTrackRanges}: 엔티티 종류 묶음마다 보이는 거리(청크, 올림). */
    public static int[] trackerRanges(ChunkMap self) {
        var c = self.level.spigotConfig;
        int[] out = new int[TYPES.length];
        for (int i = 0; i < out.length; i++) {
            int blocks = switch (TYPES[i]) {
                case PLAYER -> c.playerTrackingRange;
                case ANIMAL -> c.animalTrackingRange;
                case MONSTER -> c.monsterTrackingRange;
                case MISC -> c.miscTrackingRange;
                case OTHER -> c.otherTrackingRange;
                case ENDERDRAGON -> (int) NmsMenuCalls.call(net.minecraft.world.entity.EntityType.ENDER_DRAGON, "clientTrackingRange") * 16;
                case DISPLAY -> c.displayTrackingRange;
            };
            blocks = (int) NmsMenuCalls.call(net.minecraft.server.MinecraftServer.getServer(), "getScaledTrackingDistance", int.class, blocks);
            out[i] = (blocks >>> 4) + ((blocks & 15) != 0 ? 1 : 0);
        }
        return out;
    }

    /** {@code playerEntityTrackerTrackMaps}: 종류 묶음마다, 그 묶음을 볼 수 있는 거리의 플레이어 표. */
    public static PlayerAreaMap[] trackers(ChunkMap self) {
        int[] ranges = trackerRanges(self);
        PlayerAreaMap[] out = new PlayerAreaMap[ranges.length];
        for (int i = 0; i < out.length; i++) {
            int r = ranges[i];
            out[i] = area(self, TRACKERS + i, p -> Math.min(r, p.getBukkitEntity().getSendViewDistance()));
        }
        return out;
    }

    private static PlayerAreaMap area(ChunkMap self, int kind, java.util.function.ToIntFunction<ServerPlayer> range) {
        List<ServerPlayer> now = List.copyOf(self.level.players());
        var held = self.furnaceAreas;
        var ref = held.get(kind);
        Built built = ref == null ? null : ref.get();
        if (built != null && built.current(now, range)) return built.map;
        synchronized (self) {
            ref = held.get(kind);
            built = ref == null ? null : ref.get();
            if (built == null || !built.current(now, range)) held.set(kind, new java.lang.ref.WeakReference<>(built = build(now, range)));
            return built.map;
        }
    }

    private static Built build(List<ServerPlayer> players, java.util.function.ToIntFunction<ServerPlayer> range) {
        PlayerAreaMap map = new PlayerAreaMap(new PooledLinkedHashSets<>());
        long[] chunks = new long[players.size()];
        int[] ranges = new int[chunks.length];
        for (int i = 0; i < chunks.length; i++) {
            ServerPlayer p = players.get(i);
            ChunkPos at = p.chunkPosition();
            chunks[i] = at.toLong();
            ranges[i] = range.applyAsInt(p);
            map.add(p, at.x, at.z, ranges[i]);
        }
        return new Built(map, players, chunks, ranges);
    }

    /** {@code ServerPlayer.cachedSingleHashSet}: 이 플레이어 하나만 든 묶음(플레이어마다 같은 객체). */
    public static PooledLinkedHashSets.PooledObjectLinkedOpenHashSet<ServerPlayer> single(ServerPlayer self) { return self.furnaceSingleSet(); }

    /** {@code ChunkHolder.playersInMobSpawnRange}: 그 청크에 몹이 나게 할 수 있는 플레이어들(없으면 null). */
    public static PooledLinkedHashSets.PooledObjectLinkedOpenHashSet<ServerPlayer> inMobSpawnRange(net.minecraft.server.level.ChunkHolder self) {
        return mobSpawn(self.furnaceChunkMap()).getObjectsInRange(self.getPos());
    }

    /** {@code ChunkHolder.playersInChunkTickRange}: 그 청크를 틱하게 할 수 있는 플레이어들(없으면 null). */
    public static PooledLinkedHashSets.PooledObjectLinkedOpenHashSet<ServerPlayer> inChunkTickRange(net.minecraft.server.level.ChunkHolder self) {
        return chunkTick(self.furnaceChunkMap()).getObjectsInRange(self.getPos());
    }

    /** {@code ServerPlayer.lastEntitySpawnRadiusSquared}: 몹이 저절로 나는 거리(칸)의 제곱. */
    public static double spawnRadiusSquared(ServerPlayer self) {
        double blocks = spawnRange(self.serverLevel().getChunkSource().chunkMap) << 4;
        return blocks * blocks;
    }
}
