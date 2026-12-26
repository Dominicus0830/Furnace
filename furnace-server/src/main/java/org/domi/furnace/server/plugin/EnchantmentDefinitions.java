// 게임에 박힌 1.20.1 마법부여 39종을 API 정의로 바꾼다. 아이템 묶음은 분류(EnchantmentCategory)와 하위 클래스 규칙을 아이템마다 물어 만든 id 목록이다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.loot.Enchantment;
import org.domi.furnace.server.loot.LootStack;

final class EnchantmentDefinitions {

    private static final Map<String, EnchantmentDefinition> MADE = new ConcurrentHashMap<>();

    private EnchantmentDefinitions() {}

    /** 없는 id 면 null. */
    static EnchantmentDefinition of(String id) {
        Enchantment e = Enchantment.VANILLA.get(id);
        return e == null ? null : MADE.computeIfAbsent(id, k -> make(e));
    }

    private static EnchantmentDefinition make(Enchantment e) {
        List<String> exclusive = new ArrayList<>();
        for (Enchantment o : Enchantment.VANILLA.values()) if (o != e && !Enchantment.areCompatible(e, o, null)) exclusive.add(o.id());
        return new EnchantmentDefinition(Text.translatable("enchantment." + e.id().replace(':', '.')), items(s -> e.isSupportedItem(s, null)),
                items(s -> e.isPrimaryItem(s, null)), exclusive, e.weight(), e.maxLevel(),
                cost(e.minCost(1), e.minCost(2)), cost(e.maxCost(1), e.maxCost(2)), e.anvilCost(), e.slots());
    }

    /** 1.20.1 의 비용은 모두 단계에 비례해 늘거나 그대로다. */
    private static EnchantmentDefinition.Cost cost(int first, int second) { return new EnchantmentDefinition.Cost(first, second - first); }

    private static List<String> items(Predicate<LootStack> test) {
        List<String> out = new ArrayList<>();
        for (int i = 1, n = ItemContext.size("minecraft:item"); i < n; i++) {
            String name = ItemContext.name("minecraft:item", i);
            if (test.test(new LootStack(name, 1))) out.add(name);
        }
        return out;
    }
}
