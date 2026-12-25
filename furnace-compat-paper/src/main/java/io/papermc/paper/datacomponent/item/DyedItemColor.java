// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface DyedItemColor extends io.papermc.paper.datacomponent.item.ShownInTooltip<DyedItemColor> {
    static io.papermc.paper.datacomponent.item.DyedItemColor dyedItemColor(org.bukkit.Color color, boolean flag) { return dyedItemColor().color(color).showInTooltip(flag).build(); }
    static io.papermc.paper.datacomponent.item.DyedItemColor.Builder dyedItemColor() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.dyedItemColor(); }
    org.bukkit.Color color();

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.DyedItemColor> {
        io.papermc.paper.datacomponent.item.DyedItemColor.Builder color(org.bukkit.Color color);
    }
}
