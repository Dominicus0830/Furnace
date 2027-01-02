// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface Consumable extends io.papermc.paper.datacomponent.BuildableDataComponent<Consumable, Consumable.Builder> {
    static io.papermc.paper.datacomponent.item.Consumable.Builder consumable() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.consumable(); }
    float consumeSeconds();
    io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation animation();
    net.kyori.adventure.key.Key sound();
    boolean hasConsumeParticles();
    java.util.List<io.papermc.paper.datacomponent.item.consumable.ConsumeEffect> consumeEffects();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.Consumable> {
        io.papermc.paper.datacomponent.item.Consumable.Builder consumeSeconds(float amount);
        io.papermc.paper.datacomponent.item.Consumable.Builder animation(io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation itemUseAnimation);
        io.papermc.paper.datacomponent.item.Consumable.Builder sound(net.kyori.adventure.key.Key key);
        io.papermc.paper.datacomponent.item.Consumable.Builder hasConsumeParticles(boolean flag);
        io.papermc.paper.datacomponent.item.Consumable.Builder effects(java.util.List<io.papermc.paper.datacomponent.item.consumable.ConsumeEffect> effects);
        io.papermc.paper.datacomponent.item.Consumable.Builder addEffect(io.papermc.paper.datacomponent.item.consumable.ConsumeEffect consumeEffect);
        io.papermc.paper.datacomponent.item.Consumable.Builder addEffects(java.util.List<io.papermc.paper.datacomponent.item.consumable.ConsumeEffect> list);
    }
}
