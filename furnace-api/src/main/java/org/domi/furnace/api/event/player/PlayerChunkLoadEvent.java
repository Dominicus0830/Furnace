// 청크를 플레이어에게 보낸 직후 플레이어를 가진 region 스레드에서 불린다. 이 뒤에 보낸 가짜 블록은 청크에 덮이지 않는다.
// 청크 하나마다 불리므로 듣는 것이 없으면 만들지도 않는다. 이미 보는 청크를 통째로 다시 보낼 때는 불리지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerChunkLoadEvent extends PlayerEvent {

    private final String world;
    private final int chunkX;
    private final int chunkZ;

    public PlayerChunkLoadEvent(Player player, String world, int chunkX, int chunkZ) {
        super(player);
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    /** 청크가 있는 월드 키. */
    public String world() { return world; }

    /** 청크 X. */
    public int chunkX() { return chunkX; }

    /** 청크 Z. */
    public int chunkZ() { return chunkZ; }

    /** 청크 핸들(월드가 없으면 null). */
    public org.domi.furnace.api.world.Chunk chunk() {
        var w = org.domi.furnace.api.Furnace.server().world(world);
        return w == null ? null : w.chunkAt(chunkX, chunkZ);
    }
}
