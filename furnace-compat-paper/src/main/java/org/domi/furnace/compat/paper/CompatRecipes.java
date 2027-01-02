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
            return new org.domi.furnace.api.recipe.Recipe.SmithingTrim(choice(s.getTemplate()), choice(s.getBase()), choice(s.getAddition()),
                    s.getTrimPattern().getKey().toString());
        }
        if (r instanceof org.bukkit.inventory.TransmuteRecipe t) {   // ComplexRecipe 이기도 하다
            return new org.domi.furnace.api.recipe.Recipe.Transmute(t.getGroup(), crafting(t.getCategory()), choice(t.getInput()), choice(t.getMaterial()),
                    CompatItems.toFurnace(t.getResult()));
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
            return new org.domi.furnace.api.recipe.Recipe.SmithingTrim(choice(s.getTemplate()), choice(s.getBase()), choice(s.getAddition()),
                    s.getTrimPattern().getKey().toString());
        }
        return null;
    }

    /** 대장장이 작업대의 형판·바탕·재료에 맞는 서버 레시피(없으면 null). 빈 칸은 재료를 정하지 않은 자리에만 맞는다(바닐라 Ingredient.EMPTY). */
    public static Recipe smithing(ItemStack template, ItemStack base, ItemStack addition) {
        var registry = Compat.furnace().recipes();
        for (String key : registry.keys()) {
            var r = registry.get(key).orElse(null);
            boolean fits = switch (r) {
                case org.domi.furnace.api.recipe.Recipe.SmithingTransform s -> fits(s.template(), template) && fits(s.base(), base) && fits(s.addition(), addition);
                case org.domi.furnace.api.recipe.Recipe.SmithingTrim s -> fits(s.template(), template) && fits(s.base(), base) && fits(s.addition(), addition);
                case null, default -> false;
            };
            if (fits) return toBukkit(key, r);
        }
        return null;
    }

    private static boolean fits(org.domi.furnace.api.recipe.RecipeChoice want, ItemStack has) {
        RecipeChoice c = choice(want);
        boolean empty = has == null || has.getType().isAir();
        return c == null ? empty : !empty && c.test(has);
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

    /** 서버 레시피 표에 올린다(Craft*Recipe.addToCraftingManager 가 쓴다). 같은 키가 있으면 IllegalStateException. */
    public static void add(Recipe r) {
        NamespacedKey key = keyOf(r);
        org.domi.furnace.api.recipe.Recipe converted = toApi(r);
        if (key == null || converted == null) throw new IllegalArgumentException("Cannot add recipe: " + r);
        var registry = Compat.furnace().recipes();
        if (registry.get(key.toString()).isPresent()) throw new IllegalStateException("Duplicate recipe ignored with ID " + key);
        registry.registerPermanent(key.toString(), converted);
    }

    /** 서버 레시피 → Paper 의 Craft*Recipe(Paper RecipeHolder.toBukkitRecipe 와 같은 클래스). */
    public static Recipe toBukkit(String key, org.domi.furnace.api.recipe.Recipe r) {
        NamespacedKey k = NamespacedKey.fromString(key);
        if (k == null) return null;
        switch (r) {
            case org.domi.furnace.api.recipe.Recipe.Shaped s -> {
                var out = new org.bukkit.craftbukkit.inventory.CraftShapedRecipe(k, CompatItems.copyOf(s.result()));
                out.setGroup(s.group());
                out.setCategory(CraftingBookCategory.valueOf(s.category().name()));
                out.shape(s.pattern().toArray(String[]::new));
                for (var e : s.ingredients().entrySet()) out.setIngredient(e.getKey(), choice(e.getValue()));
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.Shapeless s -> {
                var out = new org.bukkit.craftbukkit.inventory.CraftShapelessRecipe(k, CompatItems.copyOf(s.result()));
                out.setGroup(s.group());
                out.setCategory(CraftingBookCategory.valueOf(s.category().name()));
                for (var c : s.ingredients()) out.addIngredient(choice(c));
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.Cooking c -> {
                ItemStack result = CompatItems.copyOf(c.result());
                RecipeChoice in = choice(c.ingredient());
                CookingRecipe<?> out = switch (c.kind()) {
                    case SMELTING -> new org.bukkit.craftbukkit.inventory.CraftFurnaceRecipe(k, result, in, c.experience(), c.cookingTime());
                    case BLASTING -> new org.bukkit.craftbukkit.inventory.CraftBlastingRecipe(k, result, in, c.experience(), c.cookingTime());
                    case SMOKING -> new org.bukkit.craftbukkit.inventory.CraftSmokingRecipe(k, result, in, c.experience(), c.cookingTime());
                    case CAMPFIRE -> new org.bukkit.craftbukkit.inventory.CraftCampfireRecipe(k, result, in, c.experience(), c.cookingTime());
                };
                out.setGroup(c.group());
                out.setCategory(CookingBookCategory.valueOf(c.category().name()));
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.Stonecutting s -> {
                var out = new org.bukkit.craftbukkit.inventory.CraftStonecuttingRecipe(k, CompatItems.copyOf(s.result()), choice(s.ingredient()));
                out.setGroup(s.group());
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.SmithingTransform s -> {
                return new org.bukkit.craftbukkit.inventory.CraftSmithingTransformRecipe(k, CompatItems.copyOf(s.result()), choice(s.template()), choice(s.base()),
                        choice(s.addition()));
            }
            case org.domi.furnace.api.recipe.Recipe.SmithingTrim s -> {
                return new org.bukkit.craftbukkit.inventory.CraftSmithingTrimRecipe(k, choice(s.template()), choice(s.base()), choice(s.addition()),
                        org.bukkit.Registry.TRIM_PATTERN.getOrThrow(NamespacedKey.fromString(s.pattern())));
            }
            case org.domi.furnace.api.recipe.Recipe.Transmute t -> {
                var out = new org.bukkit.craftbukkit.inventory.CraftTransmuteRecipe(k, CompatItems.copyOf(t.result()).getType(), choice(t.input()), choice(t.material()));
                out.setGroup(t.group());
                out.setCategory(CraftingBookCategory.valueOf(t.category().name()));
                return out;
            }
            case org.domi.furnace.api.recipe.Recipe.Special s -> {
                return new org.bukkit.craftbukkit.inventory.CraftComplexRecipe(k, new ItemStack(Material.AIR));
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
            case org.domi.furnace.api.recipe.RecipeChoice.Matching m -> {
                return choice(m.base());   // Bukkit 에는 판정 코드가 없다: 바탕 재료로 보인다
            }
        }
    }
}
