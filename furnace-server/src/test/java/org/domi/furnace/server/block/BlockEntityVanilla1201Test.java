// 1.20.1 블록 엔티티 저장·동작 가운데 1.21.1 과 다르거나 Paper 가 따로 정한 것: 벌집이 버리는 태그, 신호기 단계·효과, 현수막 무늬 수, 걸러진 표지판 글,
// 화로 결과 합치기, 양조대 다시 읽기, 책장 빈 스택, 상자를 연 플레이어, 전리품 씨앗, 번개가 노리는 상자, 스폰되는 엔티티의 게임 이벤트.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.entity.BannerBlockEntity;
import org.domi.furnace.server.block.entity.BarrelBlockEntity;
import org.domi.furnace.server.block.entity.BeaconBlockEntity;
import org.domi.furnace.server.block.entity.BeehiveBlockEntity;
import org.domi.furnace.server.block.entity.BrewingStandBlockEntity;
import org.domi.furnace.server.block.entity.ChiseledBookShelfBlockEntity;
import org.domi.furnace.server.block.entity.FurnaceBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.PotionBrewing;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.recipe.TestRecipes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockEntityVanilla1201Test {

    @BeforeAll
    static void install() { DispenserBlockTest.install(); }

    static final Pos POS = new Pos(1, -60, 1);

    private static ItemStack named(ItemStack s, String json) {
        NbtCompound display = new NbtCompound(), tag = new NbtCompound();
        display.putString("Name", json);
        tag.putCompound("display", display);
        NbtCompound t = new NbtCompound();
        t.putString("id", org.domi.furnace.server.item.ItemTools.itemName(s));
        t.putByte("Count", (byte) s.count());
        t.putCompound("tag", tag);
        return org.domi.furnace.server.entity.ItemStackNbt.read(t);
    }

    @Test
    void hiveDropsHivePositionAndLeashButKeepsSleepingPosition() {
        NbtCompound bee = new NbtCompound();
        bee.putString("id", "minecraft:bee");
        bee.putInt("SleepingX", 3);
        bee.putCompound("HivePos", new NbtCompound());
        bee.putCompound("Leash", new NbtCompound());
        bee.putShort("Health", (short) 5);
        BeehiveBlockEntity.removeIgnoredBeeTags(bee);
        assertEquals(java.util.Set.of("id", "SleepingX", "Health"), bee.tags().keySet());
    }

    /** CraftBukkit: Levels 를 읽고, 신호기 효과가 아닌 번호도 그대로 둔다. */
    @Test
    void beaconReadsLevelsAndAnyEffect() {
        NbtCompound tag = new NbtCompound();
        tag.putInt("Levels", 3);
        tag.putInt("Primary", 7);
        tag.putInt("Secondary", 10);
        var be = new BeaconBlockEntity(POS, B.defaultState("minecraft:beacon"));
        be.load(tag);
        NbtCompound back = be.saveCustomOnly();
        assertEquals(3, back.getInt("Levels"));
        assertEquals(7, back.getInt("Primary"));
        assertEquals(10, back.getInt("Secondary"));
    }

    /** CraftBukkit: 무늬는 스무 개까지만 읽는다. */
    @Test
    void bannerKeepsTwentyPatterns() {
        NbtList list = new NbtList(NbtIo.TAG_COMPOUND);
        for (int i = 0; i < 25; i++) {
            NbtCompound p = new NbtCompound();
            p.putString("Pattern", "cr");
            p.putInt("Color", i % 16);
            list.add(p);
        }
        NbtCompound tag = new NbtCompound();
        tag.putList("Patterns", list);
        var be = new BannerBlockEntity(POS, B.defaultState("minecraft:white_banner"));
        be.load(tag);
        assertEquals(20, be.patterns().items().size());
        assertEquals(19 % 16, ((NbtCompound) be.patterns().items().get(19)).getInt("Color"));
        assertEquals(25, list.items().size(), "읽은 태그는 그대로");
    }

    /** 화로: 구울 수 있는지는 종류만 보지만, 굽는 순간에는 태그까지 같아야 합친다(CraftBukkit) — 다르면 재료도 줄지 않는다. */
    @Test
    void furnaceDoesNotMergeIntoRenamedResult() throws Exception {
        assumeTrue(TestRecipes.manager() != null, "로컬 바닐라 데이터 없음");
        var rm = TestRecipes.manager();
        var level = new BlockPlacementTest.TestLevel() {
            @Override public Object recipes() { return rm; }
        };
        int state = B.defaultState("minecraft:furnace");
        level.setBlock(POS, state, 3);
        var be = FurnaceBlockEntity.furnace(POS, state);
        be.items[0] = TestRecipes.item("raw_iron", 2);
        be.items[1] = TestRecipes.item("coal", 1);
        be.items[2] = named(TestRecipes.item("iron_ingot", 1), "{\"text\":\"x\"}");
        for (int i = 0; i < 450; i++) be.tick(level);
        assertEquals(2, be.items[0].count());
        assertEquals(1, be.items[2].count());
        assertTrue(be.items[1].isEmpty(), "불은 켠다");
        be.items[2] = TestRecipes.item("iron_ingot", 1);
        for (int i = 0; i < 200; i++) be.tick(level);
        assertEquals(1, be.items[0].count());
        assertEquals(2, be.items[2].count());
    }

    /** 양조 중에 저장했다 읽으면 재료를 잊어 처음부터 다시 끓인다(1.20.1 은 재료를 저장하지 않는다). */
    @Test
    void reloadedBrewStartsOver() throws Exception {
        assumeTrue(TestRecipes.manager() != null, "로컬 바닐라 데이터 없음");
        var level = new BlockPlacementTest.TestLevel();
        int state = B.defaultState("minecraft:brewing_stand");
        level.setBlock(POS, state, 3);
        var be = new BrewingStandBlockEntity(POS, state);
        be.items[0] = PotionBrewing.createItemStack("minecraft:potion", "minecraft:water");
        be.items[3] = TestRecipes.item("nether_wart", 1);
        be.items[4] = TestRecipes.item("blaze_powder", 1);
        for (int i = 0; i < 101; i++) be.tick(level);
        assertEquals(300, be.brewTime);
        var back = new BrewingStandBlockEntity(POS, state);
        back.load(be.saveCustomOnly());
        assertEquals(300, back.brewTime);
        back.tick(level);
        assertEquals(0, back.brewTime, "재료가 바뀐 것으로 보고 멈춘다");
        back.tick(level);
        assertEquals(400, back.brewTime);
        assertEquals(18, back.fuel, "연료를 하나 더 쓴다");
    }

    /** Paper: 책장의 setItem 은 빈 스택도 받아 칸을 비운다. */
    @Test
    void bookshelfAcceptsEmptyStack() {
        var level = new BlockPlacementTest.TestLevel();
        level.setBlock(POS, B.defaultState("minecraft:chiseled_bookshelf"), 3);
        var be = (ChiseledBookShelfBlockEntity) level.getBlockEntity(POS);
        be.setItem(2, DispenserBlockTest.item("book", 1), level);
        assertTrue(B.prop("slot_2_occupied").is(level.getBlockState(POS)));
        be.setItem(2, DispenserBlockTest.item("stone", 1), level);
        assertEquals(DispenserBlockTest.item("book", 1).itemId(), be.getItem(2).itemId(), "책이 아니면 무시");
        be.setItem(2, ItemStack.EMPTY, level);
        assertTrue(be.getItem(2).isEmpty());
        assertFalse(B.prop("slot_2_occupied").is(level.getBlockState(POS)));
    }

    /** 상자를 열고 닫는 게임 이벤트에는 연 플레이어가 실린다(블록 상태는 없다). */
    @Test
    void containerGameEventsCarryThePlayer() {
        List<String> seen = new ArrayList<>();
        Object who = new Object();
        var level = new BlockPlacementTest.TestLevel() {
            @Override public void gameEventFrom(String event, Pos pos, Object entity, int state) {
                if (event.startsWith("minecraft:container_")) seen.add(event + ":" + (entity == who) + ":" + state);
            }
        };
        for (String block : new String[] {"barrel", "shulker_box"}) {
            level.setBlock(POS, B.defaultState("minecraft:" + block), 3);
            var be = (org.domi.furnace.server.block.entity.OpenersBlockEntity) level.getBlockEntity(POS);
            be.startOpen(level, who);
            be.stopOpen(level, who);
            assertEquals(List.of("minecraft:container_open:true:-1", "minecraft:container_close:true:-1"), seen, block);
            seen.clear();
        }
    }

    /** /data 로 넣은 정수 씨앗도 읽는다(CompoundTag.getLong). */
    @Test
    void lootSeedAcceptsAnyNumber() {
        NbtCompound tag = new NbtCompound();
        tag.putString("LootTable", "minecraft:chests/simple_dungeon");
        tag.putInt("LootTableSeed", 42);
        var be = new BarrelBlockEntity(POS, B.defaultState("minecraft:barrel"));
        be.load(tag);
        assertEquals(42L, be.lootSeed);
    }

    /** 번개가 노리는 생물 상자: 한 줄(x, y..꼭대기, z)을 3칸 넓힌 것이라 3칸 넘게 떨어진 생물은 맞지 않는다. */
    @Test
    void lightningTargetBoxIsAColumnInflatedByThree() {
        var level = new BlockPlacementTest.TestLevel();
        int y = level.getMotionBlockingHeight(0, 0);
        var cow = org.domi.furnace.server.entity.Entities.create(level, "minecraft:cow");
        cow.moveTo(3.9, y, 0.5, 0, 0);   // 상자 x 3.45..4.35: 1.21.1 상자(-3..4)에는 닿고 1.20.1 상자(-3..3)에는 닿지 않는다
        assertTrue(level.addFreshEntity(cow));
        assertNull(level.findLightningTargetAround(new Pos(0, y, 0), true));
        cow.moveTo(3.4, y, 0.5, 0, 0);   // 2.95..3.85
        assertEquals(cow.blockPosition(), level.findLightningTargetAround(new Pos(0, y, 0), true));
    }
}
