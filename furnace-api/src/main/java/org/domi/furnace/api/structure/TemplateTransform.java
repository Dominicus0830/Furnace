// 구조물을 놓는 중간에 칸·엔티티를 바꾸는 변형기(Paper BlockTransformer·EntityTransformer 의 서버 쪽 자리, CraftStructureTransformer 와 같은 순서).
// region 은 놓는 원점 청크 둘레의 영역(Paper LimitedRegion — 읽기 ±2, 쓰기 ±1 청크)이고, 놓기가 끝나면 닫힌다.
package org.domi.furnace.api.structure;

import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.worldgen.DecorationRegion;

public interface TemplateTransform {

    /** 블록 변형기가 있는가(Paper canTransformBlocks). 거짓이면 block 을 부르지 않고, 상자 전리품 시드는 놓은 뒤 평소대로 뽑는다. */
    boolean transformsBlocks();

    /**
     * 놓기 직전 칸 하나(월드 좌표, 회전·대칭·처리기 뒤 상태, 블록 엔티티 NBT 사본 또는 null — 전리품 시드는 아직 없다). 돌려준 상태·NBT 를 그 자리에 놓는다.
     * 상자 전리품 시드는 Paper 처럼 변형기 쪽이 정한다.
     */
    TemplateBlock block(DecorationRegion region, TemplateBlock current);

    /** 넣을 엔티티(월드 위치·회전을 반영한 NBT). null 이면 넣지 않는다. */
    NbtCompound entity(DecorationRegion region, NbtCompound entity);

    /** 놓기가 끝나 영역을 닫기 직전(Paper discard — 변형기가 영역에 소환한 엔티티를 이때 넣는다). */
    default void finish(DecorationRegion region) {}
}
