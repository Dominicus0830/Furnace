// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface Tool {
    static io.papermc.paper.datacomponent.item.Tool.Builder tool() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.tool(); }
    static io.papermc.paper.datacomponent.item.Tool.Rule rule(io.papermc.paper.registry.set.RegistryKeySet<org.bukkit.block.BlockType> registryKeySet, Float amount, net.kyori.adventure.util.TriState triState) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.rule(registryKeySet, amount, triState); }
    float defaultMiningSpeed();
    int damagePerBlock();
    java.util.List<io.papermc.paper.datacomponent.item.Tool.Rule> rules();
    boolean canDestroyBlocksInCreative();

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.Tool> {
        io.papermc.paper.datacomponent.item.Tool.Builder damagePerBlock(int value);
        io.papermc.paper.datacomponent.item.Tool.Builder defaultMiningSpeed(float amount);
        io.papermc.paper.datacomponent.item.Tool.Builder addRule(io.papermc.paper.datacomponent.item.Tool.Rule rule);
        io.papermc.paper.datacomponent.item.Tool.Builder canDestroyBlocksInCreative(boolean canDestroyBlocksInCreative);
        io.papermc.paper.datacomponent.item.Tool.Builder addRules(java.util.Collection<io.papermc.paper.datacomponent.item.Tool.Rule> collection);
    }

    interface Rule {
        io.papermc.paper.registry.set.RegistryKeySet<org.bukkit.block.BlockType> blocks();
        Float speed();
        net.kyori.adventure.util.TriState correctForDrops();
    }
}
