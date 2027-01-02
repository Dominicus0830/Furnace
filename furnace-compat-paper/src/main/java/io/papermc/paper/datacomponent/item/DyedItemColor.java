// Paper 1.21.8 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder; // api-copy:import
public interface DyedItemColor {
    static io.papermc.paper.datacomponent.item.DyedItemColor dyedItemColor(org.bukkit.Color color) { return dyedItemColor().color(color).build(); }
    static io.papermc.paper.datacomponent.item.DyedItemColor.Builder dyedItemColor() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.dyedItemColor(); }
    org.bukkit.Color color();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.DyedItemColor> {
        io.papermc.paper.datacomponent.item.DyedItemColor.Builder color(org.bukkit.Color color);
    }
}
