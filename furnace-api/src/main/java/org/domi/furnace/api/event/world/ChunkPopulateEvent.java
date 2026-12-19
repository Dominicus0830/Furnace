// 이번에 새로 만들어진 청크가 불러와진 뒤, 그 청크의 엔티티까지 불러와진 직후에 한 번 그 청크를 가진 region 스레드에서 불린다(Bukkit ChunkPopulateEvent).
// Paper 1.21.1 에서는 ChunkLoadEvent(newChunk=true) 와 EntitiesLoadEvent 다음에 BlockPopulator 가 돈 뒤 불린다. 취소할 수 없다.
package org.domi.furnace.api.event.world;

public final class ChunkPopulateEvent extends WorldEvent {

    private final int chunkX, chunkZ;

    public ChunkPopulateEvent(String world, int chunkX, int chunkZ) {
        super(world);
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    public int chunkX() { return chunkX; }

    public int chunkZ() { return chunkZ; }
}
