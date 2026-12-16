// Bukkit 레시피 ↔ Furnace API 레시피 변환(Server.addRecipe·getRecipe·recipeIterator·제작 조회가 쓴다).
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.ComplexRecipe;
import org.bukkit.inventory.recipe.CookingBookCategory;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.recipe.CraftingBookCategory;
import org.bukkit.inventory.CraftingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.SmithingTrimRecipe;
import org.bukkit.inventory.SmokingRecipe;
import org.bukkit.inventory.StonecuttingRecipe;
import org.domi.furnace.api.recipe.RecipeCategory;

public final class CompatRecipes {

    private CompatRecipes() {}

    /** 키가 있는 Bukkit 레시피의 키(없으면 null — 옛 키 없는 생성자로 만든 레시피). */
    public static NamespacedKey keyOf(Recipe r) {
        return r instanceof org.bukkit.Keyed k ? k.getKey() : null;
    }

    // ------------------------------------------------------------------ Bukkit → API

    /** 등록할 수 있는 종류면 변환하고, 아니면 null(Paper addRecipe 가 false 를 돌려주는 종류). 특수 레시피는 UnsupportedOperationException. */
    public static org.domi.furnace.api.recipe.Recipe toApi(Recipe r) {
        if (r instanceof SmithingTrimRecipe s) {   // Paper 에서 ComplexRecipe 이기도 하다 — 특수 레시피 검사보다 먼저
            return new org.domi.furnace.api.recipe.Recipe.SmithingTrim(choice(s.getTemplate()), choice(s.getBase()), choice(s.getAddition()));
        }
        if (r instanceof ComplexRecipe) throw new UnsupportedOperationException("Cannot add custom complex recipe");
        if (r instanceof ShapedRecipe s) {
            Map<Character, org.domi.furnace.api.recipe.RecipeChoice> key = new LinkedHashMap<>();
            for (var e : s.getChoiceMap().entrySet()) if (e.getValue() != null) key.put(e.getKey(), choice(e.getValue()));
            return new org.domi.furnace.api.recipe.Recipe.Shaped(s.getGroup(), crafting(s.getCategory()), List.of(s.getShape()), key,
                    CompatItems.toFurnace(s.getResult()), true);
        }
        if (r instanceof ShapelessRecipe s) {
            List<org.domi.furnace.api.recipe.RecipeChoice> in = new ArrayList<>();
            for (RecipeChoice c : s.getChoiceList()) in.add(choice(c));
            return new org.domi.furnace.api.recipe.Recipe.Shapeless(s.getGroup(), crafting(s.getCategory()), in, CompatItems.toFurnace(s.getResult()));
        }
        if (r instanceof CookingRecipe<?> c) {
            var kind = c instanceof BlastingRecipe ? org.domi.furnace.api.recipe.Recipe.CookingKind.BLASTING
                    : c instanceof SmokingRecipe ? org.domi.furnace.api.recipe.Recipe.CookingKind.SMOKING
                    : c instanceof CampfireRecipe ? org.domi.furnace.api.recipe.Recipe.CookingKind.CAMPFIRE
                    : c instanceof FurnaceRecipe ? org.domi.furnace.api.recipe.Recipe.CookingKind.SMELTING : null;
            if (kind == null) return null;
            return new org.domi.furnace.api.recipe.Recipe.Cooking(kind, c.getGroup(), cooking(c.getCategory()), choice(c.getInputChoice()),
                    CompatItems.toFurnace(c.getResult()), c.getExperience(), c.getCookingTime());
        }
        if (r instanceof StonecuttingRecipe s) {
            return new org.domi.furnace.api.recipe.Recipe.Stonecutting(s.getGroup(), choice(s.getInputChoice()), CompatItems.toFurnace(s.getResult()));
        }
        if (r instanceof SmithingTransformRecipe s) {
            return new org.domi.furnace.api.recipe.Recipe.SmithingTransform(choice(s.getTemplate()), choice(s.getBase()), choice(s.getAddition()),
                    CompatItems.toFurnace(s.getResult()));
        }
        if (r instanceof SmithingTrimRecipe s) {
            return new org.domi.furnace.api.recipe.Recipe.SmithingTrim(choice(s.getTemplate()), choice(s.getBase()), choice(s.getAddition()));
        }
        return null;
    }

    private static org.domi.furnace.api.recipe.RecipeChoice choice(RecipeChoice c) {
        if (c == null || c == RecipeChoice.empty()) return org.domi.furnace.api.recipe.RecipeChoice.NONE;
        if (c instanceof RecipeChoice.MaterialChoice m) {
            List<String> names = new ArrayList<>();
            for (Material x : m.getChoices()) names.add(x.getKey().toString());
            return new org.domi.furnace.api.recipe.RecipeChoice.Items(names);
        }
        if (c instanceof RecipeChoice.ExactChoice e) {
            List<org.domi.furnace.api.item.ItemStack> stacks = new ArrayList<>();
            for (ItemStack s : e.getChoices()) stacks.add(CompatItems.toFurnace(s).withAmount(1));
            return new org.domi.furnace.api.recipe.RecipeChoice.Exact(stacks);
        }
        throw new IllegalArgumentException("Unsupported recipe choice: " + c);
    }

    private static RecipeCategory crafting(CraftingBookCategory c) { return RecipeCategory.valueOf(c.name()); }

    private static RecipeCategory cooking(CookingBookCategory c) { return RecipeCategory.valueOf(c.name()); }

    // ------------------------------------------------------------------ API → Bukkit

    public static Recipe toBukkit(String key, org.domi.furnace.api.recipe.Recipe r) {
        NamespacedKey k = NamespacedKey.fromString(key);
        if (k == null) return null;
        switch (r) {
            case org.domi.furnace.api.recipe.Recipe.Shaped s -> {
                ShapedRecipe out = new ShapedRecipe(k, CompatItems.copyOf(s.result()));
                out.setGroup(s.group());
                out.setCategory(CraftingBookCategory.valueOf(s.category().name()));
                out.shape(s.pattern().toArray(String[]::new));
                for (var e : s.ingredients().entrySet()) out.setIngredient(e.getKey(), choice(e.getValue()));
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.Shapeless s -> {
                ShapelessRecipe out = new ShapelessRecipe(k, CompatItems.copyOf(s.result()));
                out.setGroup(s.group());
                out.setCategory(CraftingBookCategory.valueOf(s.category().name()));
                for (var c : s.ingredients()) out.addIngredient(choice(c));
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.Cooking c -> {
                ItemStack result = CompatItems.copyOf(c.result());
                RecipeChoice in = choice(c.ingredient());
                CookingRecipe<?> out = switch (c.kind()) {
                    case SMELTING -> new FurnaceRecipe(k, result, in, c.experience(), c.cookingTime());
                    case BLASTING -> new BlastingRecipe(k, result, in, c.experience(), c.cookingTime());
                    case SMOKING -> new SmokingRecipe(k, result, in, c.experience(), c.cookingTime());
                    case CAMPFIRE -> new CampfireRecipe(k, result, in, c.experience(), c.cookingTime());
                };
                out.setGroup(c.group());
                out.setCategory(CookingBookCategory.valueOf(c.category().name()));
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.Stonecutting s -> {
                StonecuttingRecipe out = new StonecuttingRecipe(k, CompatItems.copyOf(s.result()), choice(s.ingredient()));
                out.setGroup(s.group());
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.SmithingTransform s -> {
                return new SmithingTransformRecipe(k, CompatItems.copyOf(s.result()), choice(s.template()), choice(s.base()), choice(s.addition()));
            }
            case org.domi.furnace.api.recipe.Recipe.SmithingTrim s -> {
                return new SmithingTrimRecipe(k, choice(s.template()), choice(s.base()), choice(s.addition()));
            }
            case org.domi.furnace.api.recipe.Recipe.Special s -> {
                return new Special(k);
            }
        }
    }

    private static RecipeChoice choice(org.domi.furnace.api.recipe.RecipeChoice c) {
        switch (c) {
            case org.domi.furnace.api.recipe.RecipeChoice.Items it -> {
                List<Material> ms = new ArrayList<>();
                for (String n : it.items()) {
                    Material m = Material.matchMaterial(n);
                    if (m != null) ms.add(m);
                }
                return ms.isEmpty() ? RecipeChoice.empty() : new RecipeChoice.MaterialChoice(ms);
            }
            case org.domi.furnace.api.recipe.RecipeChoice.Tag t -> {
                NamespacedKey k = NamespacedKey.fromString(t.tag());
                org.bukkit.Tag<Material> tag = k == null ? null : org.bukkit.Bukkit.getTag("items", k, Material.class);
                if (tag == null || tag.getValues().isEmpty()) return RecipeChoice.empty();
                return new RecipeChoice.MaterialChoice(tag);
            }
            case org.domi.furnace.api.recipe.RecipeChoice.Exact e -> {
                List<ItemStack> ss = new ArrayList<>();
                for (var s : e.stacks()) ss.add(CompatItems.copyOf(s, 1));
                return new RecipeChoice.ExactChoice(ss);
            }
            case org.domi.furnace.api.recipe.RecipeChoice.Any a -> {
                // 여러 갈래를 섞은 재료: 아이템 종류와 태그는 한 목록으로 합친다(정확 일치 갈래는 따로 둘 수 없어 버린다)
                List<Material> ms = new ArrayList<>();
                for (var x : a.choices()) {
                    if (choice(x) instanceof RecipeChoice.MaterialChoice m) ms.addAll(m.getChoices());
                }
                return ms.isEmpty() ? RecipeChoice.empty() : new RecipeChoice.MaterialChoice(ms);
            }
        }
    }

    /** 갑옷 염색 같은 특수 제작 레시피(Paper CraftComplexRecipe 에 해당). 결과는 입력에 따라 달라 공기다. */
    public static final class Special extends CraftingRecipe implements ComplexRecipe {
        Special(NamespacedKey key) { super(key, new ItemStack(Material.AIR)); }
    }
}
