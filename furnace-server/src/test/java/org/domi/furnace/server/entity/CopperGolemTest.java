// 구리 골렘: 구리 상자에서 나무 상자로 옮기기, 조각상 되기·깨우기, 호박으로 만들기, 저장.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.CopperGolemStatueBlockEntity;
import org.domi.furnace.server.world.ChestBlockEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CopperGolemTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static void tick(SkeletonCombatTest.ArenaLevel level, int n) {
        for (int t = 0; t < n; t++) {
            level.time++;
            for (Entity e : level.entities().tickSnapshot()) {
                e.setOldPosAndRot();
                e.tickCount++;
                e.tick();
            }
        }
    }

    private static CopperGolem golem(SkeletonCombatTest.ArenaLevel level) {
        var g = new CopperGolem(level, level.nextEntityId());
        g.moveTo(0.5, -60, 0.5, 0, 0);
        g.setOnGround(true);
        level.addFreshEntity(g);
        return g;
    }

    private static int count(ChestBlockEntity chest) {
        int n = 0;
        for (ItemStack s : chest.items) if (s != null && !s.isEmpty()) n += s.count();
        return n;
    }

    @Test
    void movesItemsFromCopperChestToChest() {
        var level = new SkeletonCombatTest.ArenaLevel();
        Pos from = new Pos(3, -60, 0), to = new Pos(-3, -60, 0);
        level.setBlock(from, B.defaultState("copper_chest"), 3);
        level.setBlock(to, B.defaultState("chest"), 3);
        // 시험 레벨은 상자 블록 엔티티를 만들지 않는다(RegionLevel 의 몫) — 직접 넣는다
        var source = ChestBlockEntity.empty("minecraft:chest", from.x(), from.y(), from.z());
        var target = ChestBlockEntity.empty("minecraft:chest", to.x(), to.y(), to.z());
        level.listenerChunk(from.x() >> 4, from.z() >> 4).putChest(source);
        level.listenerChunk(to.x() >> 4, to.z() >> 4).putChest(target);
        source.items[0] = Mob.stackOf("minecraft:stone").withCount(20);
        golem(level);
        tick(level, 2000);
        assertEquals(0, count(source), "원천 상자가 비었다");
        assertEquals(20, count(target), "목표 상자로 옮겼다");
    }

    @Test
    void oxidizedGolemBecomesStatueAndStatueWakes() {
        var level = new SkeletonCombatTest.ArenaLevel();
        var g = golem(level);
        g.setNoAi(true);
        g.setCustomName(org.domi.furnace.api.text.Text.text("똘이"));
        g.setWeatherState(3);
        for (int t = 0; t < 5000 && !g.isRemoved(); t++) tick(level, 1);
        assertTrue(g.isRemoved(), "조각상이 되었다");
        Pos at = g.blockPosition();
        int state = level.getBlockState(at);
        assertTrue(B.is(state, "oxidized_copper_golem_statue"));
        var be = (CopperGolemStatueBlockEntity) level.getBlockEntity(at);
        var woke = be.removeStatue(level, state);
        assertEquals(g.getCustomName(), woke.getCustomName());
    }

    @Test
    void pumpkinOnCopperBlockMakesGolemAndChest() {
        var level = new SkeletonCombatTest.ArenaLevel();
        Pos copper = new Pos(2, -60, 2);
        level.setBlock(copper, B.defaultState("waxed_exposed_copper"), 3);
        level.setBlock(copper.above(1), B.defaultState("carved_pumpkin"), 3);
        var golems = level.entities().tickSnapshot().stream().filter(e -> e instanceof CopperGolem).toList();
        assertEquals(1, golems.size());
        assertEquals(1, ((CopperGolem) golems.get(0)).getWeatherState());
        assertTrue(B.isTag(level.getBlockState(copper), "minecraft:copper_chests"), "구리 상자가 되었다");
        assertTrue(level.getBlockState(copper.above(1)) == B.defaultState("air"));
        var loaded = (CopperGolem) Entities.load(level, golems.get(0).save());
        assertEquals(1, loaded.getWeatherState());
    }
}
