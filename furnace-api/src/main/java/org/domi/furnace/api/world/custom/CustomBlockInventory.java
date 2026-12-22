// 사용자 블록이 칸마다 드는 아이템 칸(명세 CustomBlockSpec#inventory). 불변 값.
package org.domi.furnace.api.world.custom;

import java.util.Objects;
import org.domi.furnace.api.menu.MenuType;
import org.domi.furnace.api.text.Text;

/**
 * {@code CustomBlockInventory.of(MenuType.CHEST_1, Text.text("분쇄기"))} 처럼 만든다. 칸은 바닐라 용기처럼 움직인다: 여러 사람이 같이 열고, 깔때기가 넣고 빼고,
 * 비교기가 찬 정도를 읽고, 청크와 함께 저장된다. 칸마다 무엇을 넣고 뺄 수 있는지는 {@link CustomBlockBehavior#canInsert}·{@link CustomBlockBehavior#canExtract}.
 *
 * @param shape 창 모양이자 칸 수(1~6줄 상자, 3×3, 깔때기 5칸)
 * @param title 창 제목
 * @param openOnUse 오른쪽 클릭으로 연다({@link CustomBlockBehavior#use} 가 PASS 일 때). 거짓이면 {@link CustomBlock#openInventory} 로만
 * @param dropOnRemove 블록이 빠질 때({@link CustomBlockBehavior#removed} 뒤) 남은 내용물을 쏟는다. 거짓이면 내용물은 사라진다 — 드롭 아이템에 담는 블록용
 */
public record CustomBlockInventory(MenuType shape, Text title, boolean openOnUse, boolean dropOnRemove) {

    public CustomBlockInventory {
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(title, "title");
    }

    /** 오른쪽 클릭으로 열리고, 부서지면 내용물을 쏟는 것(바닐라 통과 같다). */
    public static CustomBlockInventory of(MenuType shape, Text title) { return new CustomBlockInventory(shape, title, true, true); }

    public CustomBlockInventory openOnUse(boolean on) { return new CustomBlockInventory(shape, title, on, dropOnRemove); }

    public CustomBlockInventory dropOnRemove(boolean on) { return new CustomBlockInventory(shape, title, openOnUse, on); }

    /** 칸 수. */
    public int size() { return shape.size(); }
}
