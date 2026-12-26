package net.minecraft.world.item.crafting;

/** 레시피(Mojang 이름 shim). 바닐라·Paper 가 default 로 가진 재료 목록 규칙만 둔다(Paper 바이트코드: 빈 목록, 정확한 재료 없음). */
interface Recipe {

    net.minecraft.resources.ResourceLocation getId();

    default net.minecraft.core.NonNullList<Ingredient> getIngredients() { return net.minecraft.core.NonNullList.create(); }

    default boolean hasExactIngredients() { return false; }
}
