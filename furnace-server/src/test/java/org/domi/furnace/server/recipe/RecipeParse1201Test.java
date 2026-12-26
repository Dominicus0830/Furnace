// 레시피 JSON 의 자료형·모양 오류를 바닐라 1.20.1 처럼 거절하는지.
package org.domi.furnace.server.recipe;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import org.domi.furnace.server.data.ResourceId;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RecipeParse1201Test {

    static RecipeContext ctx;

    @BeforeAll
    static void load() throws Exception {
        var rm = TestRecipes.manager();
        Assumptions.assumeTrue(rm != null, "로컬 바닐라 데이터 없음");
        ctx = rm.context();
    }

    private static Recipe parse(String json) { return Recipe.parse(JsonParser.parseString(json).getAsJsonObject(), ctx); }

    private static void rejected(String json) { assertThrows(IllegalArgumentException.class, () -> parse(json), json); }

    private static final String RESULT = "\"result\":{\"item\":\"minecraft:stick\"}";

    @Test
    void typesAreNotConverted() {
        String shaped = "{\"type\":\"crafting_shaped\",\"key\":{\"#\":{\"item\":\"minecraft:stone\"}},\"pattern\":[\"#\"],";
        assertNotNull(parse(shaped + RESULT + "}"));
        rejected(shaped + "\"result\":{\"item\":\"minecraft:stick\",\"count\":\"2\"}}");
        rejected(shaped + RESULT + ",\"show_notification\":\"false\"}");
        rejected(shaped + RESULT + ",\"group\":1}");
        rejected("{\"type\":\"smelting\",\"ingredient\":{\"item\":\"minecraft:stone\"},\"result\":\"minecraft:stick\",\"cookingtime\":\"10\"}");
    }

    /** 화로·모닥불의 quickCheck: 맞는 레시피가 여럿이면 지난 것을 그대로 쓴다. */
    @Test
    void cookingPrefersLastRecipe() throws Exception {
        var rm = TestRecipes.manager();
        var iron = new org.domi.furnace.server.entity.ItemStack(ctx.itemId(ResourceId.parse("minecraft:iron_ore")), 1);
        var first = rm.findCooking("minecraft:smelting", iron);
        var other = ResourceId.parse("test:other");
        rm.change(java.util.Map.of(other, first.recipe()), java.util.List.of());
        try {
            assertEquals(first.id(), rm.findCooking("minecraft:smelting", iron, null).id());
            assertEquals(other, rm.findCooking("minecraft:smelting", iron, other).id());
            assertEquals("minecraft:blasting", rm.findCooking("minecraft:blasting", iron, other).recipe().type(), "종류가 다르면 지난 것을 쓰지 않는다");
        } finally {
            rm.change(java.util.Map.of(), java.util.List.of(other));
        }
    }

    @Test
    void blankPatternIsRejected() {
        rejected("{\"type\":\"crafting_shaped\",\"key\":{},\"pattern\":[\"  \"]," + RESULT + "}");
    }

    // 1.20.1 StackedContents 는 겹치기 한도가 아니라 칸마다 64개까지 센다.
    @Test
    void stackedContentsCountsUpToSixtyFour() {
        StackedContents sc = new StackedContents();
        int pearl = ctx.itemId(ResourceId.parse("minecraft:ender_pearl"));
        sc.accountSimpleStack(new org.domi.furnace.server.entity.ItemStack(pearl, 40));
        sc.accountSimpleStack(new org.domi.furnace.server.entity.ItemStack(pearl, 99));
        assertEquals(104, sc.contents.get(pearl));
    }
}
