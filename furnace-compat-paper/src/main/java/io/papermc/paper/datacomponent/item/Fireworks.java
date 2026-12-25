// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface Fireworks {
    static io.papermc.paper.datacomponent.item.Fireworks fireworks(java.util.List<org.bukkit.FireworkEffect> list, int value) { return fireworks().addEffects(list).flightDuration(value).build(); }
    static io.papermc.paper.datacomponent.item.Fireworks.Builder fireworks() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.fireworks(); }
    java.util.List<org.bukkit.FireworkEffect> effects();
    int flightDuration();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.Fireworks> {
        io.papermc.paper.datacomponent.item.Fireworks.Builder flightDuration(int value);
        io.papermc.paper.datacomponent.item.Fireworks.Builder addEffect(org.bukkit.FireworkEffect fireworkEffect);
        io.papermc.paper.datacomponent.item.Fireworks.Builder addEffects(java.util.List<org.bukkit.FireworkEffect> list);
    }
}
