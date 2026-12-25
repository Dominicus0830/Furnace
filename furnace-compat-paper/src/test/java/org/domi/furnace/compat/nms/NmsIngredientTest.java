package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 재료(Ingredient) — 몹 목표(TemptGoal 등)가 먹이 확인에 쓴다. 규칙은 바닐라 1.21.1 test·of·EMPTY 와 같다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsIngredientTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void itemsMatchByKindNotCount() {
        Ingredient wheat = Ingredient.of(Items.WHEAT, Items.CARROT);
        assertTrue(wheat.test(new ItemStack(Items.WHEAT, 3)));
        assertTrue(wheat.test(new ItemStack(Items.CARROT)));
        assertFalse(wheat.test(new ItemStack(Items.APPLE)));
        assertFalse(wheat.test(ItemStack.EMPTY));
        assertEquals(2, wheat.items().size());
    }

    @Test
    void emptySlotsAreOptionalsAndIngredientsAreNeverEmpty() {   // 1.21.2: Ingredient.EMPTY 가 없어지고 빈칸은 Optional 이다
        assertThrows(UnsupportedOperationException.class, () -> Ingredient.of());
        assertThrows(UnsupportedOperationException.class, () -> Ingredient.of(Items.AIR));
        assertTrue(Ingredient.testOptionalIngredient(java.util.Optional.empty(), ItemStack.EMPTY));
        assertFalse(Ingredient.testOptionalIngredient(java.util.Optional.empty(), new ItemStack(Items.WHEAT)));
        assertTrue(Ingredient.testOptionalIngredient(java.util.Optional.of(Ingredient.of(Items.WHEAT)), new ItemStack(Items.WHEAT)));
        assertFalse(Ingredient.testOptionalIngredient(java.util.Optional.of(Ingredient.of(Items.WHEAT)), ItemStack.EMPTY));
    }

    private static Ingredient planks() {
        return Ingredient.of(net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(ItemTags.PLANKS).orElseThrow());
    }

    @Test
    void tagIngredientReadsTheTag() {
        Ingredient planks = planks();
        assertTrue(planks.test(new ItemStack(Items.OAK_PLANKS)));
        assertFalse(planks.test(new ItemStack(Items.STONE)));
        assertTrue(planks.items().size() > 5);
    }

    @Test
    void equalsFollowsTheValues() {
        assertEquals(Ingredient.of(Items.WHEAT), Ingredient.of(Items.WHEAT));
        assertNotEquals(Ingredient.of(Items.WHEAT), Ingredient.of(Items.CARROT));
        assertEquals(planks(), planks());
    }
}
