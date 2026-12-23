// 바닐라 Raid 메서드 하나를 서버 습격에서 돌린다(ChunkInternals.RaidCall — 호환 계층의 습격 보기가 부른다). 습격의 소유 region 스레드에서만.
package org.domi.furnace.server.plugin;

import java.util.UUID;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Raider;
import org.domi.furnace.server.world.raid.Raid;

final class RaidCalls {
    private RaidCalls() {}

    static Object call(Raid raid, ChunkInternals.RaidCall c) {
        switch (c.op()) {
            case "tick" -> raid.tick();
            case "updateBossbar" -> raid.updateBossbar();
            case "updatePlayers" -> raid.updatePlayers();
            case "updateRaiders" -> raid.updateRaiders();
            case "moveRaidCenterToNearbyVillageSection" -> raid.moveRaidCenterToNearbyVillageSection();
            case "shouldSpawnGroup" -> { return raid.shouldSpawnGroup(); }
            case "absorbRaidOmen" -> {
                var who = raid.level().playerByUuid(c.raider());
                if (who == null) throw new IllegalArgumentException("player " + c.raider() + " is not in the region of this raid");
                return raid.absorbRaidOmen(who);
            }
            case "save" -> { return ApiNbt.toApi(raid.save()); }
            case "removeLeader" -> raid.removeLeader(c.wave());
            case "getValidSpawnPos" -> { return api(raid.getValidSpawnPos(c.wave())); }
            case "findRandomSpawnPos" -> { return api(raid.findRandomSpawnPos(c.wave(), c.n())); }
            case "spawnGroup" -> raid.spawnGroup(pos(c.pos()));
            case "playSound" -> raid.playSound(pos(c.pos()));
            case "setCenter" -> {
                if (!raid.level().hasChunkAt(pos(c.pos()))) throw new IllegalArgumentException("the new raid center " + c.pos() + " is not in this region");
                raid.setCenter(pos(c.pos()));
            }
            case "setLeader" -> raid.setLeader(c.wave(), raider(raid, c.raider()));
            case "addWaveMob" -> { return raid.addWaveMob(c.wave(), raider(raid, c.raider()), c.flag()); }
            case "joinRaid" -> raid.joinRaid(c.wave(), raider(raid, c.raider()), c.pos() == null ? null : pos(c.pos()), c.flag());
            case "removeFromRaid" -> raid.removeFromRaid(raider(raid, c.raider()), c.flag());
            default -> throw new IllegalArgumentException("unknown raid call: " + c.op());
        }
        return null;
    }

    private static Raider raider(Raid raid, UUID id) {
        if (raid.level().entities().get(id) instanceof Raider r) return r;
        throw new IllegalArgumentException("no raider " + id + " in the region of this raid (a raider joins after it is added to the world)");
    }

    private static Pos pos(BlockPos p) { return new Pos(p.x(), p.y(), p.z()); }

    private static BlockPos api(Pos p) { return p == null ? null : new BlockPos(p.x(), p.y(), p.z()); }
}
