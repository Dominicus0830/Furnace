// 청크가 내려가기 전(엔티티를 저장하고 내리기 앞, ChunkUnloadEvent 앞) 그 청크를 가진 region 스레드에서 불린다(Bukkit EntitiesUnloadEvent).
// 그 청크에 있던 엔티티가 들어 있고, 비어 있어도 불린다. 취소할 수 없다.
package org.domi.furnace.api.event.world;

import java.util.List;
import org.domi.furnace.api.entity.Entity;

public final class EntitiesUnloadEvent extends WorldEvent {

    private final int chunkX, chunkZ;
    private final List<Entity> entities;

    public EntitiesUnloadEvent(String world, int chunkX, int chunkZ, List<Entity> entities) {
        super(world);
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.entities = List.copyOf(entities);
    }

    public int chunkX() { return chunkX; }

    public int chunkZ() { return chunkZ; }

    /** 그 청크에서 내려가는 엔티티들(고칠 수 없다). */
    public List<Entity> entities() { return entities; }
}
