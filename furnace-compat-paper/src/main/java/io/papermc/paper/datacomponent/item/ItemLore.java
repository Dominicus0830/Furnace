// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ItemLore {
    static io.papermc.paper.datacomponent.item.ItemLore lore(java.util.List<? extends net.kyori.adventure.text.ComponentLike> list) { return lore().lines(list).build(); }
    static io.papermc.paper.datacomponent.item.ItemLore.Builder lore() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.lore(); }
    java.util.List<net.kyori.adventure.text.Component> lines();
    java.util.List<net.kyori.adventure.text.Component> styledLines();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ItemLore> {
        io.papermc.paper.datacomponent.item.ItemLore.Builder lines(java.util.List<? extends net.kyori.adventure.text.ComponentLike> list);
        io.papermc.paper.datacomponent.item.ItemLore.Builder addLine(net.kyori.adventure.text.ComponentLike componentLike);
        io.papermc.paper.datacomponent.item.ItemLore.Builder addLines(java.util.List<? extends net.kyori.adventure.text.ComponentLike> list);
    }
}
