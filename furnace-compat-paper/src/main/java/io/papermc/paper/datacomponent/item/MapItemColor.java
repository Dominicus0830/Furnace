// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface MapItemColor {
    static io.papermc.paper.datacomponent.item.MapItemColor.Builder mapItemColor() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.mapItemColor(); }
    org.bukkit.Color color();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.MapItemColor> {
        io.papermc.paper.datacomponent.item.MapItemColor.Builder color(org.bukkit.Color color);
    }
}
