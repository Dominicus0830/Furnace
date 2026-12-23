// 청크 패킷을 그 플레이어에게 보낸 바로 뒤 그 청크를 가진 region 스레드에서 불린다(Paper PlayerChunkLoadEvent).
// 플레이어가 그 청크를 새로 받을 때 한 번이고, 같은 청크를 다시 보낼 때(World#refreshChunk)는 부르지 않는다. 취소할 수 없다.
// 구독자가 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerChunkLoadEvent extends PlayerEvent {

    private final String world;
    private final int chunkX, chunkZ;

    public PlayerChunkLoadEvent(Player player, String world, int chunkX, int chunkZ) {
        super(player);
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    public String world() { return world; }

    public int chunkX() { return chunkX; }

    public int chunkZ() { return chunkZ; }
}
