// 바닐라 InteractionResult(1.21.3 모양): 블록·아이템·엔티티에 쓴 결과. 손의 스택이 다른 스택으로 바뀌었으면 Success 가 그 스택을 들고 있다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.InteractionResult")
public sealed interface InteractionResult {
    /** 썼다. 클라이언트가 스스로 팔을 휘두르므로 서버는 휘두르지 않는다. */
    Success SUCCESS = new Success(SwingSource.CLIENT, ItemContext.DEFAULT);
    /** 썼다. 클라이언트는 결과를 모르므로 서버가 팔을 휘두르고 본인에게도 알린다. */
    Success SUCCESS_SERVER = new Success(SwingSource.SERVER, ItemContext.DEFAULT);
    /** 썼다. 아무도 팔을 휘두르지 않는다. */
    Success CONSUME = new Success(SwingSource.NONE, ItemContext.DEFAULT);
    Fail FAIL = new Fail();
    Pass PASS = new Pass();
    /** 블록의 useItemOn 이 넘겼다: 주 손이면 useWithoutItem 을 이어서 부른다. */
    TryEmptyHandInteraction TRY_WITH_EMPTY_HAND = new TryEmptyHandInteraction();

    default boolean consumesAction() { return false; }

    /** 서버가 팔을 휘두를 결과인가(handleUseItem·handleUseItemOn·handleInteract). */
    default boolean swingsFromServer() { return false; }

    /** 바닐라 상수 이름(플러그인 다리로 넘길 때). 바뀐 스택은 이름에 없다. */
    String name();

    enum SwingSource { NONE, CLIENT, SERVER }

    /** 손의 아이템으로 한 일인가, 손의 스택이 무엇으로 바뀌었나(null = 손에 있는 그대로). */
    record ItemContext(boolean wasItemInteraction, ItemStack heldItemTransformedTo) {
        static final ItemContext NONE = new ItemContext(false, null);
        static final ItemContext DEFAULT = new ItemContext(true, null);
    }

    record Success(SwingSource swingSource, ItemContext itemContext) implements InteractionResult {
        @Override
        public boolean consumesAction() { return true; }

        @Override
        public boolean swingsFromServer() { return swingSource == SwingSource.SERVER; }

        /** 여기 스택은 불변이라, 바닐라가 그 자리에서 개수·컴포넌트를 고치는 경우도 고친 스택을 이것으로 넘긴다. */
        public Success heldItemTransformedTo(ItemStack stack) { return new Success(swingSource, new ItemContext(true, stack)); }

        public Success withoutItem() { return new Success(swingSource, ItemContext.NONE); }

        public boolean wasItemInteraction() { return itemContext.wasItemInteraction(); }

        /** 바뀐 스택, 그대로면 null. */
        public ItemStack heldItemTransformedTo() { return itemContext.heldItemTransformedTo(); }

        @Override
        public String name() {
            return switch (swingSource) {
                case CLIENT -> "SUCCESS";
                case SERVER -> "SUCCESS_SERVER";
                case NONE -> "CONSUME";
            };
        }
    }

    record Fail() implements InteractionResult {
        @Override
        public String name() { return "FAIL"; }
    }

    record Pass() implements InteractionResult {
        @Override
        public String name() { return "PASS"; }
    }

    record TryEmptyHandInteraction() implements InteractionResult {
        @Override
        public String name() { return "TRY_WITH_EMPTY_HAND"; }
    }
}
