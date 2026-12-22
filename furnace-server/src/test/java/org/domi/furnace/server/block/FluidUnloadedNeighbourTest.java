package org.domi.furnace.server.block;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * 물이 안 올라온 옆 청크 쪽으로는 흐르지 않고 BlockFromToEvent 도 없다(Paper "Prevent chunk loading from Fluid Flowing" — FlowingFluid 의
 * getBlockStateIfLoaded 네 곳). 예전엔 void_air 로 읽어 흐르려 했고, 플러그인(ItemsAdder)이 이벤트의 목적 칸을 읽다
 * "the chunk is not loaded" 로 실패했다. 시험 레벨은 청크 ±2 만 있다 — 청크 2 의 동쪽 끝(x=47)에 물 원천을 둔다.
 */
class FluidUnloadedNeighbourTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void waterDoesNotFlowIntoAnUnloadedChunk() {
        List<Pos> targets = new ArrayList<>();
        GameEvents events = new GameEvents() {
            @Override
            public boolean blockFromTo(String dimension, Pos pos, int state, Pos to, int dir) {
                targets.add(to);
                return true;
            }
        };
        var level = new BlockPlacementTest.TestLevel() {
            @Override
            protected LevelServices services() {
                return new LevelServices.Delegating(LevelServices.DEFAULT) {
                    @Override
                    public GameEvents gameEvents() { return events; }
                };
            }
        };
        Pos src = new Pos(47, -60, 8);
        assertFalse(level.hasChunkAt(src.relative(Dir.EAST)), "시험 전제: 동쪽은 안 올라온 청크");
        level.setBlock(src, B.defaultState(B.id("minecraft:water")), 3);
        level.scheduleFluidTick(src, Fluids.type(Fluids.WATER_SOURCE), 5);
        for (int i = 0; i < 60; i++) level.runScheduledTicks();

        assertFalse(targets.isEmpty(), "올라온 쪽으로는 흐른다");
        assertTrue(targets.stream().allMatch(level::hasChunkAt), () -> "안 올라온 청크로 흐르려 했다: " + targets);
        assertTrue(targets.contains(src.relative(Dir.WEST)), targets::toString);
        // 원천 둘레 남·북·서 칸은 흐르는 물이 됐다
        for (int dir : new int[] {Dir.WEST, Dir.NORTH, Dir.SOUTH}) {
            assertTrue(Fluids.isWater(level.getFluidState(src.relative(dir))), "dir " + dir);
        }
    }
}
