// Paper CraftStructureTransformer 자리: 배치 중간에 블록·엔티티 변형기를 부른다. FeatureWorldView 에 걸어 두면 그 보기의 모든 쓰기가 거친다
// (플러그인 Structure#place, 구조물 생성 이벤트).
package org.domi.furnace.server.world.gen.structure.template;

import org.domi.furnace.server.net.io.nbt.NbtCompound;

public interface PlaceHook {

    /** 블록 변형기가 있는가(Paper canTransformBlocks). 없으면 block 을 부르지 않는다. */
    boolean transformsBlocks();

    /** 놓기 직전 칸(월드 좌표, 회전·대칭 뒤 상태, 블록 엔티티 NBT 사본 또는 null — 전리품 상자면 시드까지). 돌려준 상태·NBT 로 놓는다(좌표는 그대로). */
    StructureTemplate.BlockInfo block(StructureTemplate.BlockInfo current);

    /** 넣을 엔티티 NBT(월드 위치·회전 반영). null 이면 넣지 않는다. */
    NbtCompound entity(NbtCompound entity);

    /** 배치가 끝났다(Paper discard — 변형기가 영역에 소환한 엔티티를 넣고 영역을 닫는다). 보기에서 뗀 뒤에 부른다. */
    default void finish() {}
}
