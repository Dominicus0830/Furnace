// 가장 가까운 구조물을 찾기 직전에 찾기를 부른 스레드에서 불린다(Paper StructuresLocateEvent). /locate structure, 엔더의 눈, 탐험 지도(전리품·주민 거래),
// 돌고래, World#locateStructureNow, Structures#locate 가 모두 이 이벤트를 거친다. 찾을 구조물이 하나도 없으면 부르지 않는다.
// 취소하면 못 찾은 것이 된다. setResult 로 답을 정하면 찾지 않고 그 답을 쓴다. 구조물 목록·반경·"아직 안 찾은 것만"도 바꿀 수 있다.
package org.domi.furnace.api.event.world;

import java.util.List;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.StructureFound;

public final class StructuresLocateEvent extends WorldEvent implements Cancellable {

    private final BlockPos origin;
    private List<String> structures;
    private int radius;
    private boolean findUnexplored;
    private StructureFound result;
    private boolean cancelled;

    public StructuresLocateEvent(String world, BlockPos origin, List<String> structures, int radius, boolean findUnexplored) {
        super(world);
        this.origin = origin;
        this.structures = List.copyOf(structures);
        this.radius = radius;
        this.findUnexplored = findUnexplored;
    }

    /** 찾기를 시작하는 자리. */
    public BlockPos origin() { return origin; }

    /** 찾을 구조물 키들(고칠 수 없다 — {@link #setStructures}). */
    public List<String> structures() { return structures; }

    public void setStructures(List<String> structures) { this.structures = List.copyOf(structures); }

    /** 찾을 반경(청크). */
    public int radius() { return radius; }

    public void setRadius(int radius) { this.radius = radius; }

    /** 탐험 지도가 아직 가리키지 않은 구조물만 찾는가. */
    public boolean findUnexplored() { return findUnexplored; }

    public void setFindUnexplored(boolean findUnexplored) { this.findUnexplored = findUnexplored; }

    /** 처리기가 정한 답(없으면 null — 서버가 찾는다). */
    public StructureFound result() { return result; }

    public void setResult(StructureFound result) { this.result = result; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
