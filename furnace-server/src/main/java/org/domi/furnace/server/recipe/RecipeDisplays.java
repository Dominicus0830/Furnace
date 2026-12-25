// 조합법 → 표시 정보. 바닐라 Recipe.display()·recipeBookCategory()·placementInfo() 를 한곳에 모았다.
package org.domi.furnace.server.recipe;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.CraftRemainders;
import org.domi.furnace.server.net.io.Types;

@VanillaPort({"net.minecraft.world.item.crafting.display.RecipeDisplayEntry", "net.minecraft.world.item.crafting.PlacementInfo"})
public final class RecipeDisplays {

    private RecipeDisplays() {}

    /**
     * 표시 하나. id 는 표 전체에서의 번호(place_recipe·seen_recipe·remove 패킷이 쓴다). group 은 없으면 -1.
     * requirements 는 특수 조합법이면 null(바닐라 craftingRequirements 가 비어 있다).
     */
    public record Entry(int id, ResourceId recipe, RecipeDisplay display, int group, int category, List<Ingredient> requirements,
                        boolean showNotification) {

        /** 바닐라 RecipeDisplayEntry.STREAM_CODEC. */
        public void write(ByteBuf buf, RecipeContext ctx) {
            Types.writeVarInt(buf, id);
            display.write(buf);
            Types.writeVarInt(buf, group + 1);   // OPTIONAL_VAR_INT
            Types.writeVarInt(buf, category);
            buf.writeBoolean(requirements != null);
            if (requirements != null) {
                Types.writeVarInt(buf, requirements.size());
                for (Ingredient i : requirements) i.writeContents(buf, ctx);
            }
        }
    }

    /** 조합법 책에 올릴 수 있는 재료(빈 칸 제외). 재료 하나라도 아이템이 없으면 바닐라 NOT_PLACEABLE 이라 빈 목록. */
    static List<Ingredient> requirements(Recipe r, RecipeContext ctx) {
        List<Ingredient> out = new ArrayList<>();
        for (Ingredient i : r.placementIngredients()) {
            if (i.isEmpty()) continue;
            if (i.itemIds(ctx).length == 0) return List.of();
            out.add(i);
        }
        return out;
    }

    /** 재료가 비어 아무 데도 놓을 수 없는가(바닐라 isImpossibleToPlace, 특수 조합법 제외). */
    public static boolean impossible(Recipe r, RecipeContext ctx) {
        return !r.isSpecial() && requirements(r, ctx).isEmpty() && r.placementIngredients().stream().anyMatch(i -> !i.isEmpty());
    }

    private static int id(RecipeContext ctx, String item) {
        Integer n = ctx.itemId(ResourceId.parse(item));
        return n == null ? 0 : n;
    }

    private static SlotDisplay item(RecipeContext ctx, String item) { return new SlotDisplay.Item(id(ctx, item)); }

    private static SlotDisplay stack(Recipe.Result result, RecipeContext ctx) { return new SlotDisplay.Stack(result.stack(ctx)); }

    /** 바닐라 Ingredient.displayForSingleItem: 제작 뒤 남는 것이 있는 아이템은 함께 보인다. */
    private static SlotDisplay single(int itemId) {
        SlotDisplay item = new SlotDisplay.Item(itemId);
        ItemStack remainder = CraftRemainders.of(new ItemStack(itemId, 1));
        return remainder.isEmpty() ? item : new SlotDisplay.WithRemainder(item, new SlotDisplay.Stack(remainder));
    }

    /** 바닐라 Ingredient.display(). 선택 재료가 없으면 빈 칸. */
    static SlotDisplay ingredient(Ingredient i, RecipeContext ctx) {
        if (i.isEmpty()) return new SlotDisplay.Empty();
        List<SlotDisplay> list = new ArrayList<>();
        if (!i.exact().isEmpty()) {   // Paper: 정확 재료는 스택 그대로
            for (ItemStack s : i.exact()) list.add(new SlotDisplay.Stack(s));
            return new SlotDisplay.Composite(list);
        }
        if (i.values().size() == 1 && i.values().get(0).tag()) return new SlotDisplay.Tag(i.values().get(0).id());
        for (int id : i.itemIds(ctx)) list.add(single(id));
        return new SlotDisplay.Composite(list);
    }

    private static List<SlotDisplay> ingredients(List<Ingredient> list, RecipeContext ctx) {
        List<SlotDisplay> out = new ArrayList<>(list.size());
        for (Ingredient i : list) out.add(ingredient(i, ctx));
        return out;
    }

    /** 바닐라 Recipe.display(). 특수 제작은 지도 넓히기(모양 있는 조합법을 잇는다)만 표시가 있고 나머지는 null. */
    static RecipeDisplay display(Recipe r, RecipeContext ctx) {
        return switch (r) {
            case Recipe.Shaped s -> new RecipeDisplay.Shaped(s.width(), s.height(), ingredients(s.ingredients(), ctx),
                    stack(s.result(), ctx), item(ctx, "minecraft:crafting_table"));
            case Recipe.Shapeless s -> new RecipeDisplay.Shapeless(ingredients(s.ingredients(), ctx), stack(s.result(), ctx),
                    item(ctx, "minecraft:crafting_table"));
            case Recipe.Transmute t -> new RecipeDisplay.Shapeless(ingredients(t.placementIngredients(), ctx),
                    new SlotDisplay.Item(id(ctx, t.result().toString())), item(ctx, "minecraft:crafting_table"));
            case Recipe.Special s -> s.type().equals("minecraft:crafting_special_mapextending") ? mapExtending(ctx) : null;
            case Recipe.Cooking c -> new RecipeDisplay.Furnace(ingredient(c.ingredient(), ctx), new SlotDisplay.AnyFuel(),
                    stack(c.result(), ctx), item(ctx, switch (c.type()) {
                        case "minecraft:blasting" -> "minecraft:blast_furnace";
                        case "minecraft:smoking" -> "minecraft:smoker";
                        case "minecraft:campfire_cooking" -> "minecraft:campfire";
                        default -> "minecraft:furnace";
                    }), c.cookingTime(), c.experience());
            case Recipe.Stonecutting s -> new RecipeDisplay.Stonecutter(ingredient(s.ingredient(), ctx), stack(s.result(), ctx),
                    item(ctx, "minecraft:stonecutter"));
            case Recipe.SmithingTransform s -> new RecipeDisplay.Smithing(ingredient(s.template(), ctx), ingredient(s.base(), ctx),
                    ingredient(s.addition(), ctx), stack(s.result(), ctx), item(ctx, "minecraft:smithing_table"));
            case Recipe.SmithingTrim s -> {
                SlotDisplay template = ingredient(s.template(), ctx), base = ingredient(s.base(), ctx), addition = ingredient(s.addition(), ctx);
                yield new RecipeDisplay.Smithing(template, base, addition, new SlotDisplay.SmithingTrim(base, addition, template),
                        item(ctx, "minecraft:smithing_table"));
            }
            default -> null;
        };
    }

    private static RecipeDisplay mapExtending(RecipeContext ctx) {
        SlotDisplay paper = new SlotDisplay.Composite(List.of(single(id(ctx, "minecraft:paper"))));
        SlotDisplay map = new SlotDisplay.Composite(List.of(single(id(ctx, "minecraft:filled_map"))));
        return new RecipeDisplay.Shaped(3, 3, List.of(paper, paper, paper, paper, map, paper, paper, paper, paper),
                new SlotDisplay.Stack(new ItemStack(id(ctx, "minecraft:map"), 1)), item(ctx, "minecraft:crafting_table"));
    }

    /** 바닐라 recipe_book_category 등록표 번호. */
    static int category(Recipe r) {
        return switch (r) {
            case Recipe.Shaped s -> crafting(s.category());
            case Recipe.Shapeless s -> crafting(s.category());
            case Recipe.Transmute t -> crafting(t.category());
            case Recipe.Special s -> crafting(s.category());
            case Recipe.Cooking c -> switch (c.type()) {
                case "minecraft:blasting" -> c.category() == Recipe.CookingCategory.BLOCKS ? 7 : 8;
                case "minecraft:smoking" -> 9;
                case "minecraft:campfire_cooking" -> 12;
                default -> c.category() == Recipe.CookingCategory.FOOD ? 4 : c.category() == Recipe.CookingCategory.BLOCKS ? 5 : 6;
            };
            case Recipe.Stonecutting s -> 10;
            default -> 11;   // 대장장이
        };
    }

    private static int crafting(Recipe.CraftingCategory c) {
        return switch (c) {
            case BUILDING -> 0;
            case REDSTONE -> 1;
            case EQUIPMENT -> 2;
            case MISC -> 3;
        };
    }
}
