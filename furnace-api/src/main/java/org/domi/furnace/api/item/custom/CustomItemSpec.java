// 사용자 아이템 종류의 명세: 클라이언트가 보는 바닐라 바탕 아이템과 이름·텍스처 등 아이템 값. 불변 값(서버 안에서만 만든다).
package org.domi.furnace.api.item.custom;

import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.Marker;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.api.text.TriState;

/**
 * {@code CustomItemSpec.of("minecraft:stick").name(Text.text("루비 지팡이")).model(1001)} 처럼 만든다.
 *
 * <p>1.20.1 에서 최대 개수·최대 내구도·희귀도는 아이템 종류에 매여 있어 바꿀 수 없다. 원하는 값을 가진 바탕 아이템을 고른다.
 *
 * <p>바탕 아이템이 클라이언트의 기본 그림·누르는 자세를 정하고, 동작이 PASS 한 클릭은 바탕 아이템의 바닐라 동작이 된다. 조합·연료 같은 바닐라 쓰임도
 * 바탕 아이템 그대로이니, 그런 쓰임이 없어야 하면 쓰임이 적은 아이템을 고른다.
 *
 * @param prototype 바탕 아이템 하나와 아이템 값(사용자 아이템 키는 서버가 단다 — {@link CustomItemType#stack()})
 */
public record CustomItemSpec(ItemStack prototype) {

    public CustomItemSpec {
        Objects.requireNonNull(prototype, "prototype");
        if (prototype.isEmpty()) throw new IllegalArgumentException("base item must not be empty");
        if (prototype.amount() != 1) prototype = prototype.withAmount(1);
    }

    /** base 아이템 종류(예: {@code minecraft:stick})를 바탕으로. */
    public static CustomItemSpec of(String base) { return new CustomItemSpec(ItemStack.of(base)); }

    /** 이미 꾸민 스택을 그대로 바탕으로(개수는 버린다). */
    public static CustomItemSpec of(ItemStack prototype) { return new CustomItemSpec(prototype); }

    /** 아이템 이름. 기울임을 안 정한 글은 기울임 없이 보인다. 1.20.1 에는 이름 자리가 하나뿐이라 모루로 바꾼 이름이 이 이름을 덮는다. */
    public CustomItemSpec name(Text name) {
        Style st = name.style();
        if (st.decoration(TextDecoration.ITALIC) == TriState.NOT_SET) name = name.style(st.decoration(TextDecoration.ITALIC, false));
        return with(ItemComponents.CUSTOM_NAME, name);
    }

    /** 설명 줄. 색·기울임을 안 정한 글은 바닐라처럼 보라색 기울임으로 보인다. */
    public CustomItemSpec lore(Text... lines) { return with(ItemComponents.LORE, List.of(lines)); }

    /** 텍스처 번호(custom_model_data) — 자원 팩이 바탕 아이템 모델의 이 번호에 그림을 붙인다. */
    public CustomItemSpec model(int customModelData) { return with(ItemComponents.CUSTOM_MODEL_DATA, customModelData); }

    /** 다른 아이템 값 아무거나(1.20.1 에 없는 값이면 등록할 때 IllegalArgumentException). */
    public <T> CustomItemSpec with(ItemComponent<T> component, T value) { return new CustomItemSpec(prototype.with(component, value)); }

    /** 값 없는 표시(hide_additional_tooltip 등). */
    public CustomItemSpec with(ItemComponent<Marker> marker) { return new CustomItemSpec(prototype.with(marker)); }

    /** 바탕 아이템의 값을 없앤다. */
    public CustomItemSpec without(ItemComponent<?> component) { return new CustomItemSpec(prototype.without(component)); }
}
