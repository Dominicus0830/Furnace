// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ShownInTooltip<T> {
    boolean showInTooltip();
    T showInTooltip(boolean flag);

    interface Builder<B> {
        B showInTooltip(boolean flag);
    }
}
