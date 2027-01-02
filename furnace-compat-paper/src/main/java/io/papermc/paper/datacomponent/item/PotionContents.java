// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface PotionContents {
    static io.papermc.paper.datacomponent.item.PotionContents.Builder potionContents() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.potionContents(); }
    org.bukkit.potion.PotionType potion();
    org.bukkit.Color customColor();
    java.util.List<org.bukkit.potion.PotionEffect> customEffects();
    String customName();
    java.util.List<org.bukkit.potion.PotionEffect> allEffects();
    org.bukkit.Color computeEffectiveColor();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.PotionContents> {
        io.papermc.paper.datacomponent.item.PotionContents.Builder potion(org.bukkit.potion.PotionType potionType);
        io.papermc.paper.datacomponent.item.PotionContents.Builder customColor(org.bukkit.Color color);
        io.papermc.paper.datacomponent.item.PotionContents.Builder customName(String text);
        io.papermc.paper.datacomponent.item.PotionContents.Builder addCustomEffect(org.bukkit.potion.PotionEffect potionEffect);
        io.papermc.paper.datacomponent.item.PotionContents.Builder addCustomEffects(java.util.List<org.bukkit.potion.PotionEffect> list);
    }
}
