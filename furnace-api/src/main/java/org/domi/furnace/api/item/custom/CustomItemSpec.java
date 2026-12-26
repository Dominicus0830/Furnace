// 사용자 아이템 종류의 명세: 클라이언트가 보는 바닐라 바탕 아이템과 이름·텍스처·최대 개수 등 컴포넌트. 불변 값(서버 안에서만 만든다).
package org.domi.furnace.api.item.custom;

import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.Marker;
import org.domi.furnace.api.item.Rarity;
import org.domi.furnace.api.text.Text;

/**
 * {@code CustomItemSpec.of("minecraft:stick").name(Text.text("루비 지팡이")).model(1001).maxStackSize(1)} 처럼 만든다.
 *
 * <p>바탕 아이템이 클라이언트의 기본 그림·누르는 자세를 정하고, 동작이 PASS 한 클릭은 바탕 아이템의 바닐라 동작이 된다. 조합·연료 같은 바닐라 쓰임도
 * 바탕 아이템 그대로이니, 그런 쓰임이 없어야 하면 쓰임이 적은 아이템을 고른다.
 *
 * @param prototype 바탕 아이템 하나와 컴포넌트(사용자 아이템 키는 서버가 단다 — {@link CustomItemType#stack()})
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

    /** 아이템 이름(item_name). 모루로 바꾼 이름이 있으면 그쪽이 보이고, 기울임꼴이 아니다. */
    public CustomItemSpec name(Text name) { return with(ItemComponents.ITEM_NAME, name); }

    /** 설명 줄. 색·기울임을 안 정한 글은 바닐라처럼 보라색 기울임으로 보인다. */
    public CustomItemSpec lore(Text... lines) { return with(ItemComponents.LORE, List.of(lines)); }

    /** 텍스처 번호(custom_model_data 의 첫 수) — 자원 팩이 바탕 아이템 모델의 이 번호에 그림을 붙인다. */
    public CustomItemSpec model(int customModelData) { return with(ItemComponents.CUSTOM_MODEL_DATA, org.domi.furnace.api.item.CustomModelData.of(customModelData)); }

    /** 한 칸에 겹치는 최대 개수(1~99). 내구도가 있는 바탕 아이템이면 1 만 된다. */
    public CustomItemSpec maxStackSize(int size) { return with(ItemComponents.MAX_STACK_SIZE, size); }

    /** 내구도를 준다(최대 개수는 1 이 된다). */
    public CustomItemSpec maxDamage(int uses) {
        return with(ItemComponents.MAX_STACK_SIZE, 1).with(ItemComponents.MAX_DAMAGE, uses).with(ItemComponents.DAMAGE, 0);
    }

    /** 이름 색을 정하는 희귀도. */
    public CustomItemSpec rarity(Rarity rarity) { return with(ItemComponents.RARITY, rarity); }

    /** 마법이 부여된 것처럼 반짝이게(또는 안 반짝이게). */
    public CustomItemSpec glint(boolean on) { return with(ItemComponents.ENCHANTMENT_GLINT_OVERRIDE, on); }

    /** 다른 컴포넌트 아무거나. */
    public <T> CustomItemSpec with(ItemComponent<T> component, T value) { return new CustomItemSpec(prototype.with(component, value)); }

    /** 값 없는 표시 컴포넌트(hide_tooltip·intangible_projectile 등). */
    public CustomItemSpec with(ItemComponent<Marker> marker) { return new CustomItemSpec(prototype.with(marker)); }

    /** 바탕 아이템의 컴포넌트를 없앤다. */
    public CustomItemSpec without(ItemComponent<?> component) { return new CustomItemSpec(prototype.without(component)); }
}
