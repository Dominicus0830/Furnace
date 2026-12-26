package org.domi.furnace.compat.paper;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;

/** Paper CraftItemType#getDefaultAttributeModifiers: 아이템 종류의 기본 속성 수정자(원형 컴포넌트, 비었으면 코드 기본값)를 칸 조건으로 거른다. */
public final class CompatItemAttributes {
    private CompatItemAttributes() {}

    /** slot 이 null 이면 모든 칸. */
    public static Multimap<Attribute, AttributeModifier> defaults(Material material, EquipmentSlot slot) {
        Predicate<EquipmentSlotGroup> test = slot == null ? g -> true : g -> g.test(slot);
        ImmutableMultimap.Builder<Attribute, AttributeModifier> out = ImmutableMultimap.builder();
        for (var e : Compat.furnace().gameRegistries().defaultItemAttributeModifiers(material.getKey().toString())) {
            EquipmentSlotGroup group = EquipmentSlotGroup.getByName(e.slot());
            if (!test.test(group)) continue;
            Attribute attribute = org.bukkit.Registry.ATTRIBUTE.get(NamespacedKey.fromString(e.attribute()));
            out.put(attribute, new AttributeModifier(NamespacedKey.fromString(e.id()), e.amount(),
                    AttributeModifier.Operation.values()[e.operation().ordinal()], group));
        }
        return out.build();
    }
}
