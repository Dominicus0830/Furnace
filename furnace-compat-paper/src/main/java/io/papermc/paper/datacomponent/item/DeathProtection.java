// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface DeathProtection {
    static io.papermc.paper.datacomponent.item.DeathProtection deathProtection(java.util.List<io.papermc.paper.datacomponent.item.consumable.ConsumeEffect> list) { return deathProtection().addEffects(list).build(); }
    static io.papermc.paper.datacomponent.item.DeathProtection.Builder deathProtection() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.deathProtection(); }
    java.util.List<io.papermc.paper.datacomponent.item.consumable.ConsumeEffect> deathEffects();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.DeathProtection> {
        io.papermc.paper.datacomponent.item.DeathProtection.Builder addEffect(io.papermc.paper.datacomponent.item.consumable.ConsumeEffect consumeEffect);
        io.papermc.paper.datacomponent.item.DeathProtection.Builder addEffects(java.util.List<io.papermc.paper.datacomponent.item.consumable.ConsumeEffect> list);
    }
}
