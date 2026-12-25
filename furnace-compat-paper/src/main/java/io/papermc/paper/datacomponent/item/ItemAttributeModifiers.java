// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface ItemAttributeModifiers extends io.papermc.paper.datacomponent.item.ShownInTooltip<ItemAttributeModifiers> {
    static io.papermc.paper.datacomponent.item.ItemAttributeModifiers.Builder itemAttributes() { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.itemAttributes(); }
    java.util.List<io.papermc.paper.datacomponent.item.ItemAttributeModifiers.Entry> modifiers();

    interface Builder extends io.papermc.paper.datacomponent.item.ShownInTooltip.Builder<Builder>, io.papermc.paper.datacomponent.DataComponentBuilder<io.papermc.paper.datacomponent.item.ItemAttributeModifiers> {
        io.papermc.paper.datacomponent.item.ItemAttributeModifiers.Builder addModifier(org.bukkit.attribute.Attribute attribute, org.bukkit.attribute.AttributeModifier attributeModifier);
        io.papermc.paper.datacomponent.item.ItemAttributeModifiers.Builder addModifier(org.bukkit.attribute.Attribute attribute, org.bukkit.attribute.AttributeModifier attributeModifier, org.bukkit.inventory.EquipmentSlotGroup equipmentSlotGroup);
    }

    interface Entry {
        org.bukkit.attribute.Attribute attribute();
        org.bukkit.attribute.AttributeModifier modifier();
        default org.bukkit.inventory.EquipmentSlotGroup getGroup() { return modifier().getSlotGroup(); }
    }
}
