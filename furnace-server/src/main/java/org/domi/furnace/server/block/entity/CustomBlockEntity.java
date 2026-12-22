// 사용자 블록(공개 API CustomBlocks)의 블록 엔티티 표시. 칸의 바닐라 상태는 블록 엔티티가 없는 블록이라, 이것은 서버 안에만 있다:
// 클라이언트로 보내지 않고, 청크의 block_entities 에도 쓰지 않고(칸 표시와 함께 저장), NMS·Bukkit 의 블록 엔티티 목록에도 안 보인다.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.block.CustomBlockLogic;

public interface CustomBlockEntity {

    /** 블록 엔티티 종류 키(바닐라 레지스트리에 없는 이름 — 서버 안에서만 쓴다). */
    String TYPE = "furnace:custom_block";

    CustomBlockLogic logic();
}
