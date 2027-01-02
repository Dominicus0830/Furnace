// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder; // api-copy:import
import org.bukkit.Color; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.Contract; // api-copy:import
import org.jspecify.annotations.NullMarked; // api-copy:import
public interface DyedItemColor extends io.papermc.paper.datacomponent.item.ShownInTooltip<DyedItemColor> {
    static io.papermc.paper.datacomponent.item.DyedItemColor dyedItemColor(org.bukkit.Color color, boolean flag) { return dyedItemColor().color(color).showInTooltip(flag).build(); }
    static io.papermc.paper.datacomponent.item.DyedItemColor.Builder dyedItemColor() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.dyedItemColor(); }
    org.bukkit.Color color();

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.DyedItemColor> {
        io.papermc.paper.datacomponent.item.DyedItemColor.Builder color(org.bukkit.Color color);
    }

    // api-copy:begin m10
    @Contract(value = "_, _ -> new", pure = true)
    static DyedItemColor dyedItemColor(final Color color) {
        return dyedItemColor().color(color).build();
    }
    // api-copy:end m10
}
