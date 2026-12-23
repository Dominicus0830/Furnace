// 플레이어가 받았던 청크를 더 보지 않게 된 바로 뒤 그 플레이어를 가진 region 스레드에서 불린다(Paper PlayerChunkUnloadEvent).
// 시야에서 벗어났을 때(청크를 잊으라는 패킷을 보낸 뒤)와 퇴장, 차원 이동, 죽어서 월드에서 빠질 때 받았던 청크마다 한 번씩이다. 취소할 수 없다.
// 구독자가 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerChunkUnloadEvent extends PlayerEvent {

    private final String world;
    private final int chunkX, chunkZ;

    public PlayerChunkUnloadEvent(Player player, String world, int chunkX, int chunkZ) {
        super(player);
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    public String world() { return world; }

    public int chunkX() { return chunkX; }

    public int chunkZ() { return chunkZ; }
}
