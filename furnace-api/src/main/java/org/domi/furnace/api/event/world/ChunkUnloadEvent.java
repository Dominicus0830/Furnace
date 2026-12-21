// 청크가 메모리에서 내려간 직후(청크 데이터 저장은 이 이벤트 뒤에 보낸다) 그 청크를 가진 region 스레드에서 불린다. chunk() 로 청크 핸들을 얻는다.
package org.domi.furnace.api.event.world;

public final class ChunkUnloadEvent extends WorldEvent {

    private final int chunkX, chunkZ;

    public ChunkUnloadEvent(String world, int chunkX, int chunkZ) {
        super(world);
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    private boolean saveChunk = true;

    /** 이 청크의 저장 여부(기본 true). 처리기가 false 로 바꾸면 내리면서 청크 데이터를 저장하지 않는다(Paper ChunkUnloadEvent#setSaveChunk). */
    public boolean saveChunk() { return saveChunk; }

    public void saveChunk(boolean save) { this.saveChunk = save; }

    public int chunkX() { return chunkX; }

    public int chunkZ() { return chunkZ; }

    /** 이 청크의 핸들(월드가 없으면 null). */
    public org.domi.furnace.api.world.Chunk chunk() {
        var w = org.domi.furnace.api.Furnace.server().world(world());
        return w == null ? null : w.chunkAt(chunkX, chunkZ);
    }
}
