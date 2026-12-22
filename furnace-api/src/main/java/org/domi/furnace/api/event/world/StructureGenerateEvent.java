// 구조물이 청크 하나에 놓이기 직전에 불린다(Bukkit AsyncStructureGenerateEvent). 변형기를 더하면 이 청크에 놓는 블록·엔티티를 하나씩 바꾸거나 뺄 수 있다.
// 구조물 하나가 여러 청크에 걸치면 조각이 닿는 청크마다 한 번씩 불린다. 월드 생성이면 청크 생성 스레드(비동기)에서, 명령·플러그인 배치면 region 스레드에서.
// 취소는 없다(구조물을 막으려면 StructureStartEvent). 구독자가 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.structure.TemplateTransform;
import org.domi.furnace.api.world.StructureStartInfo;

public final class StructureGenerateEvent extends WorldEvent {

    public enum Cause {
        /** /place structure. */
        COMMAND,
        /** 월드 생성. */
        WORLD_GENERATION,
        /** 플러그인이 정한 것. */
        CUSTOM
    }

    private final Cause cause;
    private final String structure;
    private final StructureStartInfo.Box box;
    private final int chunkX, chunkZ;
    private final List<TemplateTransform> transforms = new ArrayList<>();

    public StructureGenerateEvent(String world, boolean async, Cause cause, String structure, StructureStartInfo.Box box, int chunkX, int chunkZ) {
        super(world, async);
        this.cause = Objects.requireNonNull(cause, "cause");
        this.structure = structure;
        this.box = box;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    public Cause cause() { return cause; }

    /** 구조물 키(예: minecraft:village_plains). */
    public String structure() { return structure; }

    /** 지금 쓸 수 있는 상자(이 청크 한 칸 기둥 — 구조물 전체가 아니다). */
    public StructureStartInfo.Box box() { return box; }

    public int chunkX() { return chunkX; }

    public int chunkZ() { return chunkZ; }

    /** 변형기를 더한다. 더한 차례대로 앞의 결과를 받아 돈다. */
    public void addTransform(TemplateTransform transform) { transforms.add(Objects.requireNonNull(transform, "transform")); }

    /** 지금까지 더한 변형기(읽기 전용). */
    public List<TemplateTransform> transforms() { return Collections.unmodifiableList(transforms); }
}
