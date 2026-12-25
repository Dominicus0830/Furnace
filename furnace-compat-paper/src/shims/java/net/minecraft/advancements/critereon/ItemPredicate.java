package net.minecraft.advancements.critereon;

/** 아이템 술어(Mojang 이름 shim, 손 조각): 종류 → 개수 → 컴포넌트 → 하위 술어 차례로 본다(바닐라 test 와 같은 차례). */
record ItemPredicate {

    public boolean test(net.minecraft.world.item.ItemStack stack) {
        if (items.isPresent() && !stack.is(items.get())) return false;
        if (!count.matches(stack.getCount())) return false;
        if (!components.test(stack.getComponents())) return false;
        for (Object p : subPredicates.values()) if (!((ItemSubPredicate) p).matches(stack)) return false;
        return true;
    }
}
