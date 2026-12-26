// 마법부여(minecraft:enchantment) 하나의 정보. 1.20.1 의 마법부여 39종은 게임에 박혀 있어 읽기만 한다(GameRegistries.enchantment).
// 효과는 들어 있지 않다. 플러그인은 이벤트에서 ItemEnchantments.level(키) 로 레벨을 읽는다.
//   supportedItems: 붙일 수 있는 아이템 id 목록(모루·/enchant).
//   primaryItems: 마법 부여대에서 나오는 아이템 id 목록(null 이면 supportedItems 와 같다).
//   exclusiveSet: 함께 붙을 수 없는 마법부여 id 목록(비면 없음).
//   비용: 레벨 L 의 최소·최대 비용 = base + perLevelAboveFirst × (L - 1). 마법 부여대·전리품의 레벨 선택에 쓰인다.
//   slots: 효과가 도는 장비 칸 묶음. any, mainhand, offhand, hand, feet, legs, chest, head, armor, body.
package org.domi.furnace.api.registry;

import java.util.List;
import org.domi.furnace.api.text.Text;

public record EnchantmentDefinition(Text description, List<String> supportedItems, List<String> primaryItems, List<String> exclusiveSet,
                                    int weight, int maxLevel, Cost minCost, Cost maxCost, int anvilCost, List<String> slots) {

    /** 레벨에 따른 비용 = base + perLevelAboveFirst × (레벨 - 1). */
    public record Cost(int base, int perLevelAboveFirst) {
        public int at(int level) { return base + perLevelAboveFirst * (level - 1); }
    }

    private static final java.util.Set<String> SLOTS =
            java.util.Set.of("any", "mainhand", "offhand", "hand", "feet", "legs", "chest", "head", "armor", "body");

    public EnchantmentDefinition {
        java.util.Objects.requireNonNull(description, "description");
        supportedItems = HolderSets.check("supportedItems", supportedItems, false);
        primaryItems = primaryItems == null ? null : HolderSets.check("primaryItems", primaryItems, false);
        exclusiveSet = exclusiveSet == null ? List.of() : HolderSets.check("exclusiveSet", exclusiveSet, true);
        if (weight < 1 || weight > 1024) throw new IllegalArgumentException("weight must be 1~1024: " + weight);
        if (maxLevel < 1 || maxLevel > 255) throw new IllegalArgumentException("maxLevel must be 1~255: " + maxLevel);
        java.util.Objects.requireNonNull(minCost, "minCost");
        java.util.Objects.requireNonNull(maxCost, "maxCost");
        if (anvilCost < 0) throw new IllegalArgumentException("anvilCost must be at least 0: " + anvilCost);
        slots = List.copyOf(slots);
        for (String s : slots) if (!SLOTS.contains(s)) throw new IllegalArgumentException("unknown equipment slot group: " + s);
    }

    public static Builder builder(Text description) { return new Builder(description); }

    public static final class Builder {
        private final Text description;
        private List<String> supported = List.of(), primary, exclusive = List.of(), slots = List.of("mainhand");
        private int weight = 1, maxLevel = 1, anvilCost = 1;
        private Cost minCost = new Cost(1, 10), maxCost = new Cost(51, 10);

        private Builder(Text description) { this.description = description; }

        public Builder supportedItems(String... items) { supported = List.of(items); return this; }
        public Builder primaryItems(String... items) { primary = List.of(items); return this; }
        public Builder exclusiveSet(String... enchantments) { exclusive = List.of(enchantments); return this; }
        public Builder weight(int weight) { this.weight = weight; return this; }
        public Builder maxLevel(int maxLevel) { this.maxLevel = maxLevel; return this; }
        public Builder minCost(int base, int perLevelAboveFirst) { minCost = new Cost(base, perLevelAboveFirst); return this; }
        public Builder maxCost(int base, int perLevelAboveFirst) { maxCost = new Cost(base, perLevelAboveFirst); return this; }
        public Builder anvilCost(int anvilCost) { this.anvilCost = anvilCost; return this; }
        public Builder slots(String... slots) { this.slots = List.of(slots); return this; }

        public EnchantmentDefinition build() {
            return new EnchantmentDefinition(description, supported, primary, exclusive, weight, maxLevel, minCost, maxCost, anvilCost, slots);
        }
    }
}
