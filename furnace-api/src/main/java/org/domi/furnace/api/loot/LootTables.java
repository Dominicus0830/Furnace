// 데이터 팩 전리품 표 굴리기·상자 채우기(바닐라 LootTable#getRandomItems·fill). Furnace.server().lootTables() 로 얻는다.
package org.domi.furnace.api.loot;

import java.util.List;
import org.domi.furnace.api.item.ItemStack;

/**
 * 표 키는 {@code minecraft:chests/simple_dungeon} 처럼 쓴다(이름공간이 없으면 minecraft). 플러그인 데이터 팩의 표도 같다.
 *
 * <p>스레드: 위치 칸의 청크를 가진 region 스레드에서 부른다. 다른 스레드에서 부르면 위치·바이옴을 보는 조건은 거짓으로 답하고,
 * {@link LootContext} 에 든 엔티티가 이 스레드 소유가 아니면 {@link org.domi.furnace.api.concurrent.ThreadOwnershipException}.
 */
public interface LootTables {

    /** 그 키의 표가 지금 데이터 팩에 있는가. */
    boolean exists(String table);

    /** 표를 굴린 아이템(최대 스택 크기로 나눈 것). 표가 없으면 빈 목록. 씨앗은 표의 random_sequence 또는 월드 난수(바닐라와 같다). */
    default List<ItemStack> roll(String table, LootContext context) { return roll(table, context, 0L); }

    /** {@link #roll(String, LootContext)} 를 정한 씨앗으로 — 같은 씨앗·같은 값이면 같은 결과(0 이면 씨앗 없음). */
    List<ItemStack> roll(String table, LootContext context, long seed);

    /**
     * 바닐라 상자 채우기: {@code contents}(빈 칸은 {@link ItemStack#EMPTY})에 표 결과를 바닐라 난수 순서(굴리기 → 빈 칸 섞기 → 나누기 → 아이템 섞기)대로
     * 흩어 넣은 새 내용을 같은 길이로 돌려준다. 그 전에 {@code LootGenerateEvent}(플러그인이 채움 표시)를 부르고, 취소되면 {@code contents} 를 그대로 돌려준다.
     */
    List<ItemStack> fill(String table, LootContext context, long seed, List<ItemStack> contents);
}
