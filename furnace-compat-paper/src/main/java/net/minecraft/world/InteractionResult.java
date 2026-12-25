package net.minecraft.world;

import net.minecraft.world.item.ItemStack;

/** 상호작용 결과(Mojang 이름 shim, T-212). 상수·판정은 바닐라 1.21.3 바이트코드와 같다. 손의 스택이 다른 것으로 바뀌었으면 {@link Success} 가 그 스택을 든다. */
public sealed interface InteractionResult
        permits InteractionResult.Success, InteractionResult.Fail, InteractionResult.Pass, InteractionResult.TryEmptyHandInteraction {

    Success SUCCESS = new Success(SwingSource.CLIENT, ItemContext.DEFAULT);
    Success SUCCESS_SERVER = new Success(SwingSource.SERVER, ItemContext.DEFAULT);
    Success CONSUME = new Success(SwingSource.NONE, ItemContext.DEFAULT);
    Fail FAIL = new Fail();
    Pass PASS = new Pass();
    TryEmptyHandInteraction TRY_WITH_EMPTY_HAND = new TryEmptyHandInteraction();

    default boolean consumesAction() { return false; }

    enum SwingSource { NONE, CLIENT, SERVER }

    record ItemContext(boolean wasItemInteraction, ItemStack heldItemTransformedTo) {
        static ItemContext NONE = new ItemContext(false, null);
        static ItemContext DEFAULT = new ItemContext(true, null);
    }

    record Success(SwingSource swingSource, ItemContext itemContext) implements InteractionResult {
        @Override
        public boolean consumesAction() { return true; }

        public Success heldItemTransformedTo(ItemStack newHandStack) { return new Success(swingSource, new ItemContext(true, newHandStack)); }

        public Success withoutItem() { return new Success(swingSource, ItemContext.NONE); }

        public boolean wasItemInteraction() { return itemContext.wasItemInteraction(); }

        /** 손의 스택이 바뀌지 않았으면 null. */
        public ItemStack heldItemTransformedTo() { return itemContext.heldItemTransformedTo(); }
    }

    record Fail() implements InteractionResult {}

    record Pass() implements InteractionResult {}

    record TryEmptyHandInteraction() implements InteractionResult {}
}
