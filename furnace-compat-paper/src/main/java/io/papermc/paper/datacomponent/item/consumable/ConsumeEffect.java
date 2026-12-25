// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item.consumable;

public interface ConsumeEffect {
    static io.papermc.paper.datacomponent.item.consumable.ConsumeEffect.TeleportRandomly teleportRandomlyEffect(float amount) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.teleportRandomlyEffect(amount); }
    static io.papermc.paper.datacomponent.item.consumable.ConsumeEffect.RemoveStatusEffects removeEffects(io.papermc.paper.registry.set.RegistryKeySet<org.bukkit.potion.PotionEffectType> registryKeySet) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.removeEffects(registryKeySet); }
    static io.papermc.paper.datacomponent.item.consumable.ConsumeEffect.PlaySound playSoundConsumeEffect(net.kyori.adventure.key.Key key) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.playSoundConsumeEffect(key); }
    static io.papermc.paper.datacomponent.item.consumable.ConsumeEffect.ClearAllStatusEffects clearAllStatusEffects() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.clearAllStatusEffects(); }
    static io.papermc.paper.datacomponent.item.consumable.ConsumeEffect.ApplyStatusEffects applyStatusEffects(java.util.List<org.bukkit.potion.PotionEffect> list, float amount) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.applyStatusEffects(list, amount); }

    interface ApplyStatusEffects extends io.papermc.paper.datacomponent.item.consumable.ConsumeEffect {
        java.util.List<org.bukkit.potion.PotionEffect> effects();
        float probability();
    }

    interface ClearAllStatusEffects extends io.papermc.paper.datacomponent.item.consumable.ConsumeEffect {
    }

    interface PlaySound extends io.papermc.paper.datacomponent.item.consumable.ConsumeEffect {
        net.kyori.adventure.key.Key sound();
    }

    interface RemoveStatusEffects extends io.papermc.paper.datacomponent.item.consumable.ConsumeEffect {
        io.papermc.paper.registry.set.RegistryKeySet<org.bukkit.potion.PotionEffectType> removeEffects();
    }

    interface TeleportRandomly extends io.papermc.paper.datacomponent.item.consumable.ConsumeEffect {
        float diameter();
    }
}
