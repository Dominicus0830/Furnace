// furnace.yml chunk-mob-limit: 한 청크(모든 높이)에 몹이 정한 수만큼 있으면 저절로 늘어나는 길(자연 스폰·스포너·번식·던진 달걀·지옥문)을 막는다.
// 이미 있는 몹은 지우지 않고, 옮겨 온 몹·불러온 몹·명령·플러그인·스폰알·양동이는 막지 않는다 — 막으면 가진 것을 잃는다.
package org.domi.furnace.server.entity.spawn;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.EntityType;
import org.domi.furnace.server.entity.Mob;

public final class ChunkMobLimit {

    private ChunkMobLimit() {}

    /** 그 칸이 든 청크에 이 종류가 한 마리 더 들어갈 자리가 있는가. 아무것도 정하지 않았으면 세지 않는다. */
    public static boolean hasRoom(ChunkLevel level, String type, double x, double z) {
        GameValues g = level.game();
        int total = g.i(GameKeys.CHUNK_MOBS);
        int same = g.typed(GameKeys.CHUNK_SAME_MOB) ? g.i(GameKeys.CHUNK_SAME_MOB, EntityType.registryId(type)) : g.i(GameKeys.CHUNK_SAME_MOB);
        if (total < 0 && same < 0) return true;
        int all = 0, sameType = 0;
        for (Entity e : level.entities().inChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4)) {
            if (!(e instanceof Mob) || e.isRemoved()) continue;
            all++;
            if (e.type().name().equals(type)) sameType++;
        }
        return (total < 0 || all < total) && (same < 0 || sameType < same);
    }

    /** 부모와 같은 종류의 새끼가 태어날 자리가 있는가. */
    public static boolean hasRoomForChild(ChunkLevel level, Entity parent) { return hasRoom(level, parent.type().name(), parent.x(), parent.z()); }
}
