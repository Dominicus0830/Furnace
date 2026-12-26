// 몹이 쓰는 아이템 만들기: 장비 마법 부여처럼 여러 몹이 함께 부르는 것.
package org.domi.furnace.server.entity;

import java.util.Set;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.item.ItemProps;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.loot.Enchantments;
import org.domi.furnace.server.loot.LegacyNoiseRandom;
import org.domi.furnace.server.loot.LootStack;

public final class MobItems {
    private MobItems() { }

    /** getMobType() == UNDEAD. */
    static boolean isUndead(Object e) {
        return e instanceof Zombie || e instanceof AbstractSkeleton || e instanceof WitherBoss || e instanceof Phantom || e instanceof Zoglin || e instanceof SkeletonHorse || e instanceof ZombieHorse;
    }

    /** Item.isEdible 이면서 FoodProperties.isMeat 인 것(Foods 의 meat()). */
    private static final Set<String> MEAT = Set.of("minecraft:beef", "minecraft:cooked_beef", "minecraft:chicken", "minecraft:cooked_chicken", "minecraft:mutton", "minecraft:cooked_mutton",
            "minecraft:porkchop", "minecraft:cooked_porkchop", "minecraft:rabbit", "minecraft:cooked_rabbit", "minecraft:rotten_flesh");

    static boolean isMeat(ItemStack s) { return !s.isEmpty() && MEAT.contains(ItemTools.itemName(s)); }

    /** 먹는 것인가(Item.isEdible). */
    static boolean isEdible(ItemStack s) { return !s.isEmpty() && ItemProps.of(s).food() != null; }

    /** FoodProperties.getNutrition, 먹는 것이 아니면 0. */
    static int nutrition(ItemStack s) {
        var food = s.isEmpty() ? null : ItemProps.of(s).food();
        return food == null ? 0 : food.nutrition();
    }

    /** Ingredient.of(아이템들).test: 빈 칸은 어느 것도 아니다. */
    public static boolean is(ItemStack s, String... names) {
        if (s.isEmpty()) return false;
        String name = ItemTools.itemName(s);
        for (String n : names) if (n.equals(name)) return true;
        return false;
    }

    /** EnchantmentHelper.enchantItem(random, stack, level, allowTreasure). 데이터 팩이 없으면 그대로 돌려준다. */
    static ItemStack enchantItem(ChunkLevel level, RandomSource r, ItemStack stack, int cost, boolean treasure) {
        var data = level.lootData();
        if (data == null) return stack;
        LootStack out = Enchantments.enchantItem(new LegacyNoiseRandom(r), new LootStack(ItemTools.itemName(stack), stack.count(), stack.tag().copy()), cost,
                treasure, data.registries());
        return out.tag() == null ? stack : stack.withTag(out.tag());
    }
}
