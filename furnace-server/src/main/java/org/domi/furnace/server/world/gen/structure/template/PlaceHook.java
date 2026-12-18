// Paper CraftStructureTransformer 자리: 플러그인 Structure#place 의 블록·엔티티 변형기를 배치 중간에 부른다(TemplatePlacer).
package org.domi.furnace.server.world.gen.structure.template;

import org.domi.furnace.server.net.io.nbt.NbtCompound;

public interface PlaceHook {

    /** 블록 변형기가 있는가(Paper canTransformBlocks). 없으면 block 을 부르지 않고 상자 전리품 시드도 평소대로 뽑는다. */
    boolean transformsBlocks();

    /** 놓기 직전 칸(월드 좌표, 회전·대칭 뒤 상태, 블록 엔티티 NBT 사본 또는 null). 돌려준 상태·NBT 로 놓는다(좌표는 그대로). */
    StructureTemplate.BlockInfo block(StructureTemplate.BlockInfo current);

    /** 넣을 엔티티 NBT(월드 위치·회전 반영). null 이면 넣지 않는다. */
    NbtCompound entity(NbtCompound entity);
}
