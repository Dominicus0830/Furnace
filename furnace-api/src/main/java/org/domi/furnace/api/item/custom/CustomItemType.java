// 등록된 사용자 아이템 종류 하나(CustomItems#register 가 만든다).
package org.domi.furnace.api.item.custom;

import java.util.Objects;
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.ItemBehaviors;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.persistence.PersistentDataType;

/**
 * @param key 종류 키({@code test:testitem}) — 스택의 영속 데이터({@link ItemBehaviors#CUSTOM_ITEM_KEY})에 남는 값
 * @param spec 바탕 아이템과 컴포넌트
 * @param behavior 종류의 동작(종류마다 하나)
 */
public record CustomItemType(String key, CustomItemSpec spec, ItemBehavior behavior) {
    public CustomItemType {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(spec, "spec");
        Objects.requireNonNull(behavior, "behavior");
    }

    /** 이 아이템 하나. */
    public ItemStack stack() { return spec.prototype().withPersistentData(c -> c.set(ItemBehaviors.CUSTOM_ITEM_KEY, PersistentDataType.STRING, key)); }

    /** 이 아이템 amount 개. */
    public ItemStack stack(int amount) { return stack().withAmount(amount); }

    /** stack 이 이 종류인가(개수·내구도·바꾼 이름과 무관하게 키만 본다). */
    public boolean is(ItemStack stack) {
        return !stack.isEmpty() && key.equals(stack.persistentData().get(ItemBehaviors.CUSTOM_ITEM_KEY, PersistentDataType.STRING));
    }
}
