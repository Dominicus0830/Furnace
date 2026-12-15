package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemType;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/** Paper API: 마법부여 레지스트리 항목의 데이터(효과는 다루지 않는다 — Paper 와 같다). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface EnchantmentRegistryEntry {

    Component description();

    RegistryKeySet<ItemType> supportedItems();

    @Nullable RegistryKeySet<ItemType> primaryItems();

    int weight();

    int maxLevel();

    EnchantmentCost minimumCost();

    EnchantmentCost maximumCost();

    int anvilCost();

    List<EquipmentSlotGroup> activeSlots();

    RegistryKeySet<Enchantment> exclusiveWith();

    /** 마법부여 항목 빌더. 설정하지 않은 필드를 읽거나 만들면 IllegalStateException("<이름> has not been configured"). */
    @ApiStatus.Experimental
    @ApiStatus.NonExtendable
    interface Builder extends EnchantmentRegistryEntry, RegistryBuilder<Enchantment> {

        Builder description(Component description);

        Builder supportedItems(RegistryKeySet<ItemType> supportedItems);

        Builder primaryItems(@Nullable RegistryKeySet<ItemType> primaryItems);

        Builder weight(int weight);

        Builder maxLevel(int maxLevel);

        Builder minimumCost(EnchantmentCost minimumCost);

        Builder maximumCost(EnchantmentCost maximumCost);

        Builder anvilCost(int anvilCost);

        default Builder activeSlots(final EquipmentSlotGroup... activeSlots) { return this.activeSlots(List.of(activeSlots)); }

        Builder activeSlots(Iterable<EquipmentSlotGroup> activeSlots);

        Builder exclusiveWith(RegistryKeySet<Enchantment> exclusiveWith);
    }

    /** 레벨에 따른 비용 = 기본 + 레벨당 추가 × (레벨 − 1). */
    @ApiStatus.Experimental
    interface EnchantmentCost {

        int baseCost();

        int additionalPerLevelCost();

        static EnchantmentCost of(final int baseCost, final int additionalPerLevelCost) {
            record Impl(int baseCost, int additionalPerLevelCost) implements EnchantmentCost {
            }
            return new Impl(baseCost, additionalPerLevelCost);
        }
    }
}
