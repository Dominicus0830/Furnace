package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingTrimRecipe;
import org.bukkit.inventory.StonecuttingRecipe;
import org.domi.furnace.api.recipe.RecipeChoice.Exact;
import org.domi.furnace.api.recipe.RecipeChoice.Items;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Bukkit 레시피 ↔ Furnace API 레시피 변환(Server.addRecipe·getRecipe 가 쓴다). 서버 쪽 맞춤·제작 조회는 furnace-server 의 PluginRecipeBukkitSupportTest. */
class BukkitServerRecipesTest {

    private static final NamespacedKey KEY = new NamespacedKey("furnacetest", "k");

    @Test
    void convertsBothWays() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            ShapedRecipe shaped = new ShapedRecipe(KEY, new ItemStack(Material.GOLDEN_APPLE, 2));
            shaped.shape("DD", "DS").setIngredient('D', Material.DIAMOND).setIngredient('S', new RecipeChoice.MaterialChoice(Material.STICK, Material.BLAZE_ROD));
            shaped.setGroup("g");
            var api = CompatRecipes.toApi(shaped);
            var s = assertInstanceOf(org.domi.furnace.api.recipe.Recipe.Shaped.class, api);
            assertEquals(List.of("DD", "DS"), s.pattern());
            assertEquals(new Items(List.of("minecraft:stick", "minecraft:blaze_rod")), s.ingredients().get('S'));
            assertEquals("g", s.group());
            Recipe back = CompatRecipes.toBukkit(KEY.toString(), api);
            assertArrayEquals(new String[] {"DD", "DS"}, ((ShapedRecipe) back).getShape());
            assertEquals("g", ((ShapedRecipe) back).getGroup());
            assertEquals(new ItemStack(Material.GOLDEN_APPLE, 2), back.getResult());

            ItemStack named = new ItemStack(Material.STICK);
            var meta = named.getItemMeta();
            meta.setDisplayName("magic");
            named.setItemMeta(meta);
            ShapelessRecipe wand = new ShapelessRecipe(KEY, new ItemStack(Material.BLAZE_ROD));
            wand.addIngredient(new RecipeChoice.ExactChoice(named));
            wand.addIngredient(Material.GOLD_INGOT);
            var ws = assertInstanceOf(org.domi.furnace.api.recipe.Recipe.Shapeless.class, CompatRecipes.toApi(wand));
            assertInstanceOf(Exact.class, ws.ingredients().get(0));
            assertEquals(1, ((Exact) ws.ingredients().get(0)).stacks().get(0).amount());
            ShapelessRecipe wandBack = (ShapelessRecipe) CompatRecipes.toBukkit(KEY.toString(), ws);
            assertInstanceOf(RecipeChoice.ExactChoice.class, wandBack.getChoiceList().get(0));
            assertTrue(wandBack.getChoiceList().get(0).test(named));
            assertFalse(wandBack.getChoiceList().get(0).test(new ItemStack(Material.STICK)));

            var blast = assertInstanceOf(org.domi.furnace.api.recipe.Recipe.Cooking.class,
                    CompatRecipes.toApi(new BlastingRecipe(KEY, new ItemStack(Material.IRON_INGOT), Material.RAW_IRON, 0.7F, 50)));
            assertEquals(org.domi.furnace.api.recipe.Recipe.CookingKind.BLASTING, blast.kind());
            assertEquals(50, blast.cookingTime());
            assertInstanceOf(BlastingRecipe.class, CompatRecipes.toBukkit(KEY.toString(), blast));
            assertInstanceOf(FurnaceRecipe.class, CompatRecipes.toBukkit(KEY.toString(),
                    CompatRecipes.toApi(new FurnaceRecipe(KEY, new ItemStack(Material.COAL), Material.STICK, 0.5F, 100))));
            assertInstanceOf(StonecuttingRecipe.class, CompatRecipes.toBukkit(KEY.toString(),
                    CompatRecipes.toApi(new StonecuttingRecipe(KEY, new ItemStack(Material.STONE_SLAB, 2), Material.STONE))));
            var trim = CompatRecipes.toApi(new SmithingTrimRecipe(KEY, new RecipeChoice.MaterialChoice(Material.COAST_ARMOR_TRIM_SMITHING_TEMPLATE),
                    new RecipeChoice.MaterialChoice(Material.IRON_CHESTPLATE), new RecipeChoice.MaterialChoice(Material.COPPER_INGOT)));
            assertInstanceOf(org.domi.furnace.api.recipe.Recipe.SmithingTrim.class, trim);
            assertInstanceOf(SmithingTrimRecipe.class, CompatRecipes.toBukkit(KEY.toString(), trim));

            assertInstanceOf(org.bukkit.inventory.ComplexRecipe.class,
                    CompatRecipes.toBukkit("minecraft:armor_dye", new org.domi.furnace.api.recipe.Recipe.Special("minecraft:crafting_special_armordye")));
            assertThrows(UnsupportedOperationException.class, () -> CompatRecipes.toApi(
                    CompatRecipes.toBukkit("minecraft:armor_dye", new org.domi.furnace.api.recipe.Recipe.Special("minecraft:crafting_special_armordye"))));
            assertFalse(Bukkit.addRecipe(null));
            assertInstanceOf(org.bukkit.craftbukkit.inventory.CraftShapedRecipe.class, back);
            assertInstanceOf(org.bukkit.craftbukkit.inventory.CraftBlastingRecipe.class, CompatRecipes.toBukkit(KEY.toString(), blast));
            var asCraft = org.bukkit.craftbukkit.inventory.CraftShapedRecipe.fromBukkitRecipe(shaped);
            assertEquals(KEY, asCraft.getKey());
            assertArrayEquals(shaped.getShape(), asCraft.getShape());
            assertSame(asCraft, org.bukkit.craftbukkit.inventory.CraftShapedRecipe.fromBukkitRecipe(asCraft), "이미 Craft 레시피면 그대로");
            assertThrows(IllegalArgumentException.class, () -> Bukkit.craftItemResult(new ItemStack[4], Bukkit.getWorlds().get(0)));
        }
    }
}
