// 화로 블록 엔티티 시험: 연료 소모·lit 켜짐·굽는 시간 뒤 결과·재료 감소·연료가 떨어지면 꺼짐·진행 되감기·저장 왕복.
package org.domi.furnace.server.block;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import org.domi.furnace.server.block.entity.FurnaceBlockEntity;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.recipe.RecipeManager;
import org.domi.furnace.server.recipe.TestRecipes;
import org.junit.jupiter.api.Test;

class FurnaceBlockEntityTest {

    static ItemStack item(String name, int n) { return TestRecipes.item(name, n); }

    @Test
    void smeltsRawIronConsumingCoalAndRewindsWhenFuelRunsOut() throws Exception {
        RecipeManager rm = TestRecipes.manager();
        assumeTrue(rm != null, "로컬 바닐라 데이터 없음");
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var level = new BlockPlacementTest.TestLevel() {
            @Override public Object recipes() { return rm; }
        };
        Pos pos = new Pos(1, -60, 1);
        int off = reg.stateIdOrAir("minecraft:furnace", java.util.Map.of("facing", "north", "lit", "false"));
        level.setBlock(pos, off, 3);
        FurnaceBlockEntity be = FurnaceBlockEntity.furnace(pos, off);
        be.items[0] = item("raw_iron", 2);
        be.items[1] = item("coal", 1);
        be.cookingTotalTime = 200;
        be.tick(level);
        assertTrue(be.isLit());
        assertEquals(1600, be.litTime, "감소는 점화보다 먼저라 첫 틱엔 그대로");
        assertEquals(1600, be.litDuration);
        assertTrue(be.items[1].isEmpty());
        assertEquals(reg.stateIdOrAir("minecraft:furnace", java.util.Map.of("facing", "north", "lit", "true")), level.getBlockState(pos));
        for (int i = 0; i < 199; i++) be.tick(level);
        assertEquals("minecraft:iron_ingot", org.domi.furnace.server.item.ItemTools.itemName(be.items[2]));
        assertEquals(1, be.items[2].count());
        assertEquals(1, be.items[0].count());
        assertEquals(0, be.cookingProgress);
        var used = new ArrayList<org.domi.furnace.server.data.ResourceId>();
        be.takeExperience(rm, used);
        assertEquals(1, used.size());
        // 저장 왕복
        var tag = be.saveWithoutMetadata();
        FurnaceBlockEntity back = FurnaceBlockEntity.furnace(pos, off);
        back.load(tag);
        assertEquals(be.litTime, back.litTime);
        assertEquals(be.items[2].count(), back.items[2].count());
        assertEquals(0, back.litDuration, "연료 칸이 비어 litDuration 은 0");
    }

    /** Paper 굽기 속도 배율: 총 시간 = ceil(레시피 시간 / 배율), 진행이 총 시간을 넘으면(배율을 바꾼 뒤) 곧 굽는다. 1.0 이면 NBT 키를 적지 않는다(바닐라와 같은 저장). */
    @Test
    void cookSpeedMultiplierFollowsPaper() throws Exception {
        RecipeManager rm = TestRecipes.manager();
        assumeTrue(rm != null, "로컬 바닐라 데이터 없음");
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var level = new BlockPlacementTest.TestLevel() {
            @Override public Object recipes() { return rm; }
        };
        Pos pos = new Pos(1, -60, 1);
        int off = reg.stateIdOrAir("minecraft:furnace", java.util.Map.of("facing", "north", "lit", "false"));
        level.setBlock(pos, off, 3);
        FurnaceBlockEntity be = FurnaceBlockEntity.furnace(pos, off);
        assertFalse(be.saveWithoutMetadata().contains("Paper.CookSpeedMultiplier"), "1.0 이면 바닐라 저장 그대로");

        var tag = be.saveWithoutMetadata();
        tag.putDouble("Paper.CookSpeedMultiplier", 3.0);
        be.load(tag);
        assertEquals(3.0, be.cookSpeedMultiplier);
        be.items[0] = item("raw_iron", 2);
        be.onItemSet(0, ItemStack.EMPTY, be.items[0], level);
        assertEquals(67, be.cookingTotalTime, "ceil(200 / 3)");
        assertEquals(3.0, be.saveWithoutMetadata().getDouble("Paper.CookSpeedMultiplier"));

        be.items[1] = item("coal", 1);
        be.cookingProgress = 80;   // 배율을 바꾼 뒤처럼 진행이 총 시간을 넘었다
        be.tick(level);
        assertEquals("minecraft:iron_ingot", org.domi.furnace.server.item.ItemTools.itemName(be.items[2]), "Paper 는 >= 로 비교");
        assertEquals(0, be.cookingProgress);

        be.cookSpeedMultiplier = 0;
        be.items[0] = item("raw_gold", 1);
        be.onItemSet(0, ItemStack.EMPTY, be.items[0], level);
        assertEquals(Integer.MAX_VALUE, be.cookingTotalTime, "배율 0 은 영영 안 구워진다(Paper 와 같다)");
    }

    @Test
    void noFuelNoFire() throws Exception {
        RecipeManager rm = TestRecipes.manager();
        assumeTrue(rm != null, "로컬 바닐라 데이터 없음");
        var level = new BlockPlacementTest.TestLevel() {
            @Override public Object recipes() { return rm; }
        };
        Pos pos = new Pos(1, -60, 1);
        FurnaceBlockEntity be = FurnaceBlockEntity.furnace(pos, B.defaultState("minecraft:furnace"));
        be.items[0] = item("raw_iron", 1);
        be.cookingProgress = 10;
        be.cookingTotalTime = 200;
        be.tick(level);
        assertFalse(be.isLit());
        assertEquals(8, be.cookingProgress, "불이 꺼진 채 진행도는 틱마다 2씩 되감긴다");
    }

    // ------------------------------------------------------------------ 플러그인 취소: 상태가 하나도 안 바뀐다(서버 주도 — 되돌려 보낼 클라이언트 예측 없음)

    /** 이벤트 입구를 바꿔 끼운 시험 레벨. */
    private static BlockPlacementTest.TestLevel levelWith(org.domi.furnace.server.recipe.RecipeManager rm, org.domi.furnace.server.plugin.GameEvents events) {
        return new BlockPlacementTest.TestLevel() {
            @Override public Object recipes() { return rm; }
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() { return events; }
        };
    }

    @Test
    void furnaceBurnCancelKeepsFuelAndFireOut(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp) throws Exception {
        RecipeManager rm = org.domi.furnace.server.recipe.SyntheticRecipes.manager(tmp);
        int[] asked = {0};
        var level = levelWith(rm, new org.domi.furnace.server.plugin.GameEvents() {
            @Override public FurnaceBurn furnaceBurn(String dimension, Pos pos, int state, ItemStack fuel, int burnTime) { asked[0]++; return null; }
        });
        Pos pos = new Pos(1, -60, 1);
        FurnaceBlockEntity be = FurnaceBlockEntity.furnace(pos, B.defaultState("minecraft:furnace"));
        be.items[0] = org.domi.furnace.server.recipe.SyntheticRecipes.item("raw_iron", 2);
        be.items[1] = org.domi.furnace.server.recipe.SyntheticRecipes.item("coal", 1);
        be.cookingTotalTime = 200;
        for (int i = 0; i < 5; i++) be.tick(level);
        assertTrue(asked[0] >= 1, "연료를 태우기 전에 물었다");
        assertFalse(be.isLit(), "취소하면 불이 켜지지 않는다");
        assertEquals(1, be.items[1].count(), "취소하면 연료가 줄지 않는다");
        assertEquals(2, be.items[0].count());
    }

    @Test
    void furnaceSmeltCancelKeepsInputAndOutput(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp) throws Exception {
        RecipeManager rm = org.domi.furnace.server.recipe.SyntheticRecipes.manager(tmp);
        int[] asked = {0};
        var level = levelWith(rm, new org.domi.furnace.server.plugin.GameEvents() {
            @Override public ItemStack furnaceSmelt(String dimension, Pos pos, int state, ItemStack source, ItemStack result) { asked[0]++; return null; }
        });
        Pos pos = new Pos(1, -60, 1);
        FurnaceBlockEntity be = FurnaceBlockEntity.furnace(pos, B.defaultState("minecraft:furnace"));
        be.items[0] = org.domi.furnace.server.recipe.SyntheticRecipes.item("raw_iron", 2);
        be.items[1] = org.domi.furnace.server.recipe.SyntheticRecipes.item("coal", 1);
        be.cookingTotalTime = 200;
        for (int i = 0; i < 205; i++) be.tick(level);
        assertTrue(asked[0] >= 1, "다 구워졌을 때 물었다");
        assertEquals(2, be.items[0].count(), "취소하면 재료가 줄지 않는다");
        assertTrue(be.items[2].isEmpty(), "취소하면 결과가 나오지 않는다");
    }

    /** 처리기가 이벤트에서 칸을 비우고 가져간 스택은 칸에 되살아나지 않는다(바닐라는 가져간 옛 객체만 고친다). */
    @Test
    void stacksTakenByHandlersDoNotComeBack(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp) throws Exception {
        RecipeManager rm = org.domi.furnace.server.recipe.SyntheticRecipes.manager(tmp);
        Pos pos = new Pos(1, -60, 1);
        FurnaceBlockEntity be = FurnaceBlockEntity.furnace(pos, B.defaultState("minecraft:furnace"));
        int[] taken = new int[3];
        var level = levelWith(rm, new org.domi.furnace.server.plugin.GameEvents() {
            private void take(int slot) {
                taken[slot] += be.items[slot].count();
                be.items[slot] = ItemStack.EMPTY;
            }
            @Override public FurnaceBurn furnaceBurn(String dimension, Pos p, int state, ItemStack fuel, int burnTime) {
                take(1);
                return new FurnaceBurn(burnTime, true);
            }
            @Override public ItemStack furnaceSmelt(String dimension, Pos p, int state, ItemStack source, ItemStack result) {
                take(0);
                take(2);
                return result;
            }
        });
        be.items[0] = org.domi.furnace.server.recipe.SyntheticRecipes.item("raw_iron", 20);
        be.items[1] = org.domi.furnace.server.recipe.SyntheticRecipes.item("coal", 30);
        be.items[2] = org.domi.furnace.server.recipe.SyntheticRecipes.item("iron_ingot", 40);
        be.cookingTotalTime = 200;
        for (int i = 0; i < 205; i++) be.tick(level);
        assertArrayEquals(new int[] {20, 30, 40}, taken);
        for (int i = 0; i < 3; i++) assertTrue(be.items[i].isEmpty(), "칸 " + i);
    }

    /** FurnaceStartSmeltEvent: 진행 0 에서 굽기를 시작하는 첫 틱에 한 번 불리고, 처리기가 정한 총 시간이 쓰인다. */
    @Test
    void furnaceStartSmeltSetsTotalCookTimeOnceAtProgressZero(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp) throws Exception {
        RecipeManager rm = org.domi.furnace.server.recipe.SyntheticRecipes.manager(tmp);
        java.util.List<String> asked = new java.util.ArrayList<>();
        var level = levelWith(rm, new org.domi.furnace.server.plugin.GameEvents() {
            @Override public int furnaceStartSmelt(String dimension, Pos pos, ItemStack source, String recipeId, int totalCookTime) {
                asked.add(recipeId + ":" + totalCookTime);
                return 5;
            }
        });
        FurnaceBlockEntity be = FurnaceBlockEntity.furnace(new Pos(1, -60, 1), B.defaultState("minecraft:furnace"));
        be.items[0] = org.domi.furnace.server.recipe.SyntheticRecipes.item("raw_iron", 2);
        be.items[1] = org.domi.furnace.server.recipe.SyntheticRecipes.item("coal", 1);
        be.cookingTotalTime = 200;
        for (int i = 0; i < 4; i++) be.tick(level);
        assertEquals(1, asked.size(), "첫 틱에 한 번만: " + asked);
        assertEquals(5, be.cookingTotalTime);
        assertEquals(4, be.cookingProgress);
        for (int i = 0; i < 2; i++) be.tick(level);
        assertEquals(1, be.items[2].count(), "총 시간 5 로 한 개 구워졌다");
    }

    /** CampfireStartEvent: 음식을 올릴 때 한 번 불리고, 처리기가 정한 목표 틱이 그 칸에 들어간다. */
    @Test
    void campfireStartSetsTheSlotsCookingTime(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp) throws Exception {
        // 합성 레시피 표엔 모닥불 레시피가 없어 먼저 하나 놓는다
        java.nio.file.Path dir = tmp.resolve("data/minecraft/recipe");
        java.nio.file.Files.createDirectories(dir);
        java.nio.file.Files.writeString(dir.resolve("iron_ingot_from_campfire_cooking_raw_iron.json"),
                "{\"type\":\"minecraft:campfire_cooking\",\"category\":\"food\",\"cookingtime\":600,\"experience\":0.7,"
                + "\"ingredient\":{\"item\":\"minecraft:raw_iron\"},\"result\":{\"id\":\"minecraft:iron_ingot\"}}");
        RecipeManager rm = org.domi.furnace.server.recipe.SyntheticRecipes.manager(tmp);
        java.util.List<String> asked = new java.util.ArrayList<>();
        var level = levelWith(rm, new org.domi.furnace.server.plugin.GameEvents() {
            @Override public int campfireStart(String dimension, Pos pos, ItemStack source, String recipeId, int totalCookTime) {
                asked.add(recipeId + ":" + totalCookTime);
                return 77;
            }
        });
        var be = new org.domi.furnace.server.block.entity.CampfireBlockEntity(new Pos(1, -60, 1), B.defaultState("minecraft:campfire"));
        var food = org.domi.furnace.server.recipe.SyntheticRecipes.item("raw_iron", 2);
        assertTrue(be.placeFood(null, 0, food, 600, level));
        assertEquals(java.util.List.of("minecraft:iron_ingot_from_campfire_cooking_raw_iron:600"), asked);
        assertEquals(77, be.cookingTime[0]);
    }
}
