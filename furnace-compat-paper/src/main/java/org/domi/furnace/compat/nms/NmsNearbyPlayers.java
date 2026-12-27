package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Paper 가 {@code ChunkMap.playerGeneralAreaMap} 으로 찾는 둘레 플레이어(청크마다 반경 40청크 네모 안의 사람). Paper 는 사람이 움직일 때마다 지도를 고치고,
 * 여기서는 물을 때 그 월드의 플레이어를 거른다.
 */
public final class NmsNearbyPlayers {

    private NmsNearbyPlayers() {}

    /** Paper {@code ChunkMap.GENERAL_AREA_MAP_SQUARE_RADIUS}. */
    private static final int GENERAL_AREA = 40;

    public static List<ServerPlayer> around(ServerLevel level, int chunkX, int chunkZ) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            var c = p.chunkPosition();
            if (Math.abs(c.x - chunkX) <= GENERAL_AREA && Math.abs(c.z - chunkZ) <= GENERAL_AREA) out.add(p);
        }
        return out;
    }

    /** 둘레에서 조건에 맞고 거리 제곱이 maxSqr 보다 작은 가장 가까운 사람, 없으면 null. */
    public static ServerPlayer nearest(ServerLevel level, int chunkX, int chunkZ, double x, double y, double z, double maxSqr, Predicate<? super Entity> condition) {
        double closest = maxSqr;
        ServerPlayer found = null;
        for (ServerPlayer p : around(level, chunkX, chunkZ)) {
            double d = distanceSqr(p, x, y, z);
            if (d < closest && condition.test(p)) {
                found = p;
                closest = d;
            }
        }
        return found;
    }

    public static double distanceSqr(ServerPlayer p, double x, double y, double z) {
        double dx = p.getX() - x, dy = p.getY() - y, dz = p.getZ() - z;
        return dx * dx + dy * dy + dz * dz;
    }
}
