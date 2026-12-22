// 사용자 블록 종류의 명세: 청크에 저장되는 바탕 상태·클라이언트가 보는 상태와 캐기·드롭 규칙. 불변 값.
package org.domi.furnace.api.world.custom;

import java.util.Objects;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockData;

/**
 * {@code CustomBlockSpec.of(BlockData.parse("minecraft:note_block[instrument=banjo,note=3]")).breakAs(BlockData.of("minecraft:iron_ore")).item(ruby)}
 * 처럼 만든다.
 *
 * @param carrier 청크에 저장되는 바닐라 상태. 적지 않은 속성은 그 블록의 기본값. 충돌·빛·레드스톤 전도·폭발 저항도 이 상태의 것이다
 * @param appearance 클라이언트가 보는 바닐라 상태. 기본은 carrier. 다르면 충돌 모양·빛·미끄러짐·오르기 같은 클라이언트 예측이 carrier 와 같아야 한다
 *                   (등록 때 검사, 어긋나면 {@link IllegalArgumentException}). 캐기 속도는 서버가 클라이언트에 맞춰 준다
 * @param breakAs 캐기를 흉내 낼 바닐라 상태 — 단단함·맞는 도구(드롭 여부)·도구 속도가 이 상태로 계산된다. 기본은 carrier
 * @param hardness 단단함(바닐라 destroyTime, -1 이면 부술 수 없음). NaN 이면 breakAs 의 값
 * @param item 이 블록을 놓는 아이템이자 기본 드롭(사용자 아이템 키는 서버가 단다 — {@link CustomBlockType#item()}). null 이면 아이템 설치·기본 드롭 없음
 * @param lootTable 기본 드롭을 정하는 전리품 표 id(블록 문맥 — block_state 는 carrier). null 이면 item 하나(맞는 도구일 때만)
 * @param randomlyTicking 무작위 틱({@link CustomBlockBehavior#randomTick})을 받는가 — 바닐라와 같은 확률(구역마다 randomTickSpeed / 4096)이지만 레벨 난수는 쓰지 않는다
 * @param inventory 칸마다 드는 아이템 칸(바닐라 용기 블록 엔티티 자리). null 이면 없음
 * @param ticking 매 틱({@link CustomBlockBehavior#blockTick})을 받는가 — 바닐라 블록 엔티티 틱 자리·조건 그대로(청크가 블록 틱을 받고 보더 안일 때)
 */
public record CustomBlockSpec(BlockData carrier, BlockData appearance, BlockData breakAs, float hardness, ItemStack item, String lootTable, boolean randomlyTicking,
                              CustomBlockInventory inventory, boolean ticking) {

    public CustomBlockSpec {
        Objects.requireNonNull(carrier, "carrier");
        if (appearance == null) appearance = carrier;
        if (breakAs == null) breakAs = carrier;
        if (carrier.isAir()) throw new IllegalArgumentException("carrier must not be air");
        if (appearance.isAir()) throw new IllegalArgumentException("appearance must not be air");
        if (!Float.isNaN(hardness) && hardness < 0 && hardness != -1.0F) throw new IllegalArgumentException("hardness must be >= 0, -1 or NaN: " + hardness);
        if (item != null && item.isEmpty()) item = null;
    }

    /** carrier 만 정한 명세(나머지는 바탕 상태 그대로, 아이템·드롭 없음, 무작위 틱 없음). */
    public static CustomBlockSpec of(BlockData carrier) { return new CustomBlockSpec(carrier, carrier, carrier, Float.NaN, null, null, false, null, false); }

    /** 클라이언트가 볼 상태(같은 충돌·빛 성질의 다른 바닐라 상태 — 자원 팩이 그 상태에 모양을 입힌다). */
    public CustomBlockSpec appearance(BlockData state) { return new CustomBlockSpec(carrier, state, breakAs, hardness, item, lootTable, randomlyTicking, inventory, ticking); }

    public CustomBlockSpec breakAs(BlockData state) { return new CustomBlockSpec(carrier, appearance, state, hardness, item, lootTable, randomlyTicking, inventory, ticking); }

    public CustomBlockSpec hardness(float value) { return new CustomBlockSpec(carrier, appearance, breakAs, value, item, lootTable, randomlyTicking, inventory, ticking); }

    public CustomBlockSpec item(ItemStack stack) { return new CustomBlockSpec(carrier, appearance, breakAs, hardness, stack, lootTable, randomlyTicking, inventory, ticking); }

    public CustomBlockSpec lootTable(String id) { return new CustomBlockSpec(carrier, appearance, breakAs, hardness, item, id, randomlyTicking, inventory, ticking); }

    public CustomBlockSpec randomlyTicking(boolean on) { return new CustomBlockSpec(carrier, appearance, breakAs, hardness, item, lootTable, on, inventory, ticking); }

    /** 칸마다 아이템 칸을 든다(열기·깔때기·비교기·저장·부서질 때 쏟기까지 서버가 한다). */
    public CustomBlockSpec inventory(CustomBlockInventory inv) { return new CustomBlockSpec(carrier, appearance, breakAs, hardness, item, lootTable, randomlyTicking, inv, ticking); }

    /** 매 틱 {@link CustomBlockBehavior#blockTick} 을 받는다. */
    public CustomBlockSpec ticking(boolean on) { return new CustomBlockSpec(carrier, appearance, breakAs, hardness, item, lootTable, randomlyTicking, inventory, on); }
}
