// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface DamageResistant {
    static io.papermc.paper.datacomponent.item.DamageResistant damageResistant(io.papermc.paper.registry.tag.TagKey<org.bukkit.damage.DamageType> tagKey) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.damageResistant(tagKey); }
    io.papermc.paper.registry.tag.TagKey<org.bukkit.damage.DamageType> types();
}
