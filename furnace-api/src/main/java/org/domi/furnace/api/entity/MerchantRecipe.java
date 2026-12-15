// 상인 거래 하나(불변). ingredient2 가 없으면 ItemStack.EMPTY 다.
// uses 와 maxUses 는 사용 횟수, xp 는 주민이 얻는 경험치다.
// demand 는 수요, specialPrice 는 평판·특가로 더하는 값 A 개수 차이, ignoreDiscounts 는 평판·영웅 할인을 받지 않는지다.
// priceMultiplier 는 수요와 평판에 따른 가격 배율이고, rewardExp 는 거래한 플레이어가 경험치 구슬을 받는지다.
package org.domi.furnace.api.entity;

import org.domi.furnace.api.item.ItemStack;

public record MerchantRecipe(ItemStack ingredient1, ItemStack ingredient2, ItemStack result,
                             int uses, int maxUses, int xp, float priceMultiplier, boolean rewardExp,
                             int demand, int specialPrice, boolean ignoreDiscounts) {

    public MerchantRecipe {
        if (ingredient1 == null || ingredient1.isEmpty()) throw new IllegalArgumentException("the first ingredient is empty");
        if (result == null || result.isEmpty()) throw new IllegalArgumentException("the result is empty");
        if (ingredient2 == null) ingredient2 = ItemStack.EMPTY;
        if (uses < 0 || maxUses < 1) throw new IllegalArgumentException("uses >= 0, maxUses >= 1: " + uses + "/" + maxUses);
    }

    /** 기본값: 사용 0, 최대 maxUses, 경험치 1, 배율 0.05, 경험치 구슬 줌. */
    /** 수요·특가·할인 무시 없이 만든다(0, 0, false). */
    public MerchantRecipe(ItemStack ingredient1, ItemStack ingredient2, ItemStack result,
                          int uses, int maxUses, int xp, float priceMultiplier, boolean rewardExp) {
        this(ingredient1, ingredient2, result, uses, maxUses, xp, priceMultiplier, rewardExp, 0, 0, false);
    }

    public static MerchantRecipe of(ItemStack ingredient1, ItemStack ingredient2, ItemStack result, int maxUses) {
        return new MerchantRecipe(ingredient1, ingredient2, result, 0, maxUses, 1, 0.05f, true);
    }
}
