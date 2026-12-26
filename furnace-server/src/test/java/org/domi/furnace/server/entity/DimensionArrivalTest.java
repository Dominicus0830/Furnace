// 바닐라 ItemEntity 의 changeDimension 재정의: 닿은 아이템은 둘레와 합친다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.EndPortalBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DimensionArrivalTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 서버 차원 이동 대역: 그 자리에서 목적 레벨로 넘긴다. */
    private static LevelServices.DimensionTravel into(DimensionTestLevel source, DimensionTestLevel target) {
        return new LevelServices.DimensionTravel() {
            @Override public boolean isLevelEnabled(String dimension) { return true; }
            @Override public void travel(PortalTravel plan, BiConsumer<ChunkLevel, DimensionTransition> arrive) { arrive.accept(target, plan.complete().apply(target)); }
            @Override public void runAtSource(int blockX, int blockZ, Consumer<ChunkLevel> task) { task.accept(source); }
        };
    }

    private static DimensionTestLevel[] levels() {
        var over = new DimensionTestLevel(EndPortalBlock.OVERWORLD);
        var end = new DimensionTestLevel(EndPortalBlock.THE_END);
        DimensionTestLevel.link(over, end);
        over.travel = into(over, end);
        return new DimensionTestLevel[] {over, end};
    }

    private static <T extends Entity> T only(DimensionTestLevel level, Class<T> c) {
        var all = level.entities().tickSnapshot().stream().filter(c::isInstance).filter(e -> !e.isRemoved()).toList();
        assertEquals(1, all.size(), () -> c.getSimpleName() + " 수: " + all);
        return c.cast(all.get(0));
    }

    private static ItemStack stone(int count) {
        return new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "stone"), count);
    }

    @Test
    void itemMergesWithNeighboursOnArrival() {
        var l = levels();
        var end = l[1];
        ItemEntity there = new ItemEntity(end, end.nextEntityId(), 4.5, -60.0, 4.5, stone(5), 0, 0, 0);
        end.addFreshEntity(there);
        ItemEntity here = new ItemEntity(l[0], l[0].nextEntityId(), 0.5, -60.0, 0.5, stone(7), 0, 0, 0);
        l[0].addFreshEntity(here);
        assertTrue(here.changeDimensionTo(EndPortalBlock.THE_END, 4.6, -60.0, 4.5, 0.0F, 0.0F, 0, 0, 0, null));
        assertEquals(12, only(end, ItemEntity.class).getItem().count(), "틱 없이 곧바로 합쳐졌다");
    }
}
