package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 플러그인이 블록 엔티티 틱 목록에 넣은 것(ChunkLevel.ExtraTicker, 2026-12-23): 틱 받는 청크에서만 돌고, region 이 합쳐지거나 나뉘면 그 칸을 가진 쪽으로 간다. */
class ExtraTickerTest {

    @BeforeAll
    static void data() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    private static final class Counter implements ChunkLevel.ExtraTicker {
        final Pos pos;
        int ticks;
        boolean removed;
        Runnable onTick = () -> {};

        Counter(Pos pos) { this.pos = pos; }

        @Override public Pos pos() { return pos; }

        @Override public boolean removed() { return removed; }

        @Override
        public void tick() {
            ticks++;
            onTick.run();
        }
    }

    private static List<ChunkLevel.ExtraTicker> listed(ChunkLevel level) {
        List<ChunkLevel.ExtraTicker> out = new ArrayList<>();
        level.forEachTicker(be -> {}, out::add);
        return out;
    }

    @Test
    void ticksOnlyInTickingChunksAndDropsRemovedAndFailingOnes() {
        var level = new BlockPlacementTest.TestLevel();
        Counter near = new Counter(new Pos(3, -60, 3)), far = new Counter(new Pos(-13, -60, 3)), broken = new Counter(new Pos(4, -60, 3)), late = new Counter(new Pos(5, -60, 3));
        broken.onTick = () -> { throw new IllegalStateException("fails on purpose"); };
        near.onTick = () -> { if (near.ticks == 1) level.addExtraTicker(late); };
        level.addExtraTicker(near);
        level.addExtraTicker(far);
        level.addExtraTicker(broken);
        assertEquals(3, level.tickerCount());
        level.tickBlockEntities(chunk -> chunk == 0L);
        assertEquals(List.of(1, 0, 1, 0), List.of(near.ticks, far.ticks, broken.ticks, late.ticks), "도는 동안 넣은 것은 다음 틱부터");
        assertEquals(List.of(near, far, late), listed(level), "예외를 던진 것은 빠진다");
        near.removed = true;
        level.tickBlockEntities(chunk -> chunk == 0L);
        assertEquals(List.of(1, 1), List.of(near.ticks, late.ticks));
        assertEquals(List.of(far, late), listed(level));
    }

    @Test
    void followsItsChunkThroughMergeAndSplit() {
        var a = new BlockPlacementTest.TestLevel();
        var b = new BlockPlacementTest.TestLevel();
        Counter inside = new Counter(new Pos(3, -60, 3)), outside = new Counter(new Pos(-13, -60, 3));
        b.addExtraTicker(inside);
        b.addExtraTicker(outside);
        a.absorb(b);
        assertEquals(List.of(inside, outside), listed(a));
        assertEquals(List.of(), listed(b));
        a.splitTo(b, (cx, cz) -> cx == 0 && cz == 0);
        assertEquals(List.of(outside), listed(a));
        assertEquals(List.of(inside), listed(b));
        b.tickBlockEntities(chunk -> true);
        assertEquals(List.of(1, 0), List.of(inside.ticks, outside.ticks));
    }
}
