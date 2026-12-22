// 시야를 벗어난 청크를 잊으라고 플레이어에게 알린 직후 플레이어를 가진 region 스레드에서 불린다. 월드를 옮기거나 되살아나거나 나갈 때는 클라이언트가 스스로 버리므로 불리지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerChunkUnloadEvent extends PlayerEvent {

    private final String world;
    private final int chunkX;
    private final int chunkZ;

    public PlayerChunkUnloadEvent(Player player, String world, int chunkX, int chunkZ) {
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
