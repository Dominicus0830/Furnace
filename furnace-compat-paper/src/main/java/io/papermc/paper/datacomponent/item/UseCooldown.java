// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface UseCooldown {
    static io.papermc.paper.datacomponent.item.UseCooldown.Builder useCooldown(float amount) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.useCooldown(amount); }
    float seconds();
    net.kyori.adventure.key.Key cooldownGroup();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.UseCooldown> {
        io.papermc.paper.datacomponent.item.UseCooldown.Builder cooldownGroup(net.kyori.adventure.key.Key key);
    }
}
