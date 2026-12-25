// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface BlockItemDataProperties {
    static io.papermc.paper.datacomponent.item.BlockItemDataProperties.Builder blockItemStateProperties() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.blockItemStateProperties(); }
    org.bukkit.block.data.BlockData createBlockData(org.bukkit.block.BlockType blockType);
    org.bukkit.block.data.BlockData applyTo(org.bukkit.block.data.BlockData blockData);

    interface Builder extends io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.BlockItemDataProperties> {
    }
}
