// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface Unbreakable extends io.papermc.paper.datacomponent.item.ShownInTooltip<Unbreakable> {
    static io.papermc.paper.datacomponent.item.Unbreakable unbreakable(boolean flag) { return unbreakable().showInTooltip(flag).build(); }
    static io.papermc.paper.datacomponent.item.Unbreakable.Builder unbreakable() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.unbreakable(); }

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.Unbreakable> {
    }
}
