// 월드 생성이 구조물의 시작점을 만든 뒤 받아들이기 직전에 청크 생성 스레드에서 불린다(Paper AsyncStructureSpawnEvent). 비동기 이벤트라 월드를 만지지 않는다.
// 취소하면 그 구조물은 생기지 않는다(같은 자리의 다른 후보로 바뀌지도 않는다). 시작점마다 한 번만 묻고, 답은 월드에 남는다.
// /locate 처럼 구조물을 찾다가 아직 만들지 않은 시작점을 확인할 때도 불린다. 구독자가 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.StructureStartInfo;

public final class StructureStartEvent extends WorldEvent implements Cancellable {

    private final String structure;
    private final StructureStartInfo.Box box;
    private final int chunkX, chunkZ;
    private boolean cancelled;

    public StructureStartEvent(String world, String structure, StructureStartInfo.Box box, int chunkX, int chunkZ) {
        super(world, true);
        this.structure = structure;
        this.box = box;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    /** 구조물 키(예: minecraft:village_plains). */
    public String structure() { return structure; }

    /** 구조물 전체 상자(지형을 맞추는 구조물은 12칸 넓힌 것 — 바닐라 StructureStart 와 같다). */
    public StructureStartInfo.Box box() { return box; }

    public int chunkX() { return chunkX; }

    public int chunkZ() { return chunkZ; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
