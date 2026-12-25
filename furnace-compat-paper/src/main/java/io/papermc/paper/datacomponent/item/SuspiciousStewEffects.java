// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface SuspiciousStewEffects {
    static io.papermc.paper.datacomponent.item.SuspiciousStewEffects suspiciousStewEffects(java.util.Collection<io.papermc.paper.potion.SuspiciousEffectEntry> collection) { return suspiciousStewEffects().addAll(collection).build(); }
    static io.papermc.paper.datacomponent.item.SuspiciousStewEffects.Builder suspiciousStewEffects() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.suspiciousStewEffects(); }
    java.util.List<io.papermc.paper.potion.SuspiciousEffectEntry> effects();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.SuspiciousStewEffects> {
        io.papermc.paper.datacomponent.item.SuspiciousStewEffects.Builder add(io.papermc.paper.potion.SuspiciousEffectEntry suspiciousEffectEntry);
        io.papermc.paper.datacomponent.item.SuspiciousStewEffects.Builder addAll(java.util.Collection<io.papermc.paper.potion.SuspiciousEffectEntry> collection);
    }
}
