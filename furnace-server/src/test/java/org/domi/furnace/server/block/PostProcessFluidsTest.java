// 새로 만든 청크의 후처리 유체(LevelChunk.postProcessGeneration): 청크가 처음 틱을 받을 때 어느 예약보다 먼저 흐른다.
// 받침 자갈이 떨어지기 전에 흘러야 두 수원 사이에 수원이 생긴다 — 바닐라 1.20.1 서버에서 본 자리(물 두 칸 사이, 아래 자갈, 그 아래 빈칸)와 같은 모양.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PostProcessFluidsTest {

    @BeforeAll
    static void install() { DispenserBlockTest.install(); }

    private static final Pos MID = new Pos(5, -50, 5);

    private static NbtCompound tick(String type, Pos p, int t) {
        var e = new NbtCompound();
        e.putString("i", type);
        e.putInt("x", p.x());
        e.putInt("y", p.y());
        e.putInt("z", p.z());
        e.putInt("t", t);
        e.putInt("p", 0);
        return e;
    }

    private static BlockPlacementTest.TestLevel scene() {
        var l = new BlockPlacementTest.TestLevel();
        for (int x = 3; x <= 7; x++) for (int z = 4; z <= 6; z++) {
            l.setBlock(new Pos(x, -51, z), B.defaultState("stone"), 18);
            l.setBlock(new Pos(x, -50, z), B.defaultState("stone"), 18);
        }
        l.setBlock(MID.below(), B.defaultState("gravel"), 18);
        l.setBlock(MID, 0, 18);
        l.setBlock(MID.relative(Dir.WEST), B.defaultState("water"), 18);
        l.setBlock(MID.relative(Dir.EAST), B.defaultState("water"), 18);
        l.saveChunkTicks(0, 0, new NbtCompound(), true);   // 놓으면서 건 예약은 버린다
        return l;
    }

    private static NbtCompound ticks(int fluidT) {
        NbtList blocks = new NbtList(NbtIo.TAG_COMPOUND), fluids = new NbtList(NbtIo.TAG_COMPOUND);
        blocks.add(tick("minecraft:gravel", MID.below(), 0));
        fluids.add(tick("minecraft:water", MID.relative(Dir.WEST), fluidT));
        fluids.add(tick("minecraft:water", MID.relative(Dir.EAST), fluidT));
        var root = new NbtCompound();
        root.putList("block_ticks", blocks);
        root.putList("fluid_ticks", fluids);
        return root;
    }

    @Test
    void flowsBeforeTheGravelFalls() {
        var l = scene();
        l.loadChunkTicks(ticks(ChunkLevel.POST_PROCESS_T), 0, 0);
        l.runScheduledTicks();
        assertEquals(B.defaultState("water"), l.getBlockState(MID), "받침이 있을 때 흘러 수원이 된다");
        assertEquals(0, l.getBlockState(MID.below()), "그다음 자갈이 떨어진다");
        var left = new NbtCompound();
        l.saveChunkTicks(0, 0, left, false);
        for (Object o : left.getList("fluid_ticks").items()) assertNotEquals(ChunkLevel.POST_PROCESS_T, ((NbtCompound) o).getInt("t"), "한 번만 돈다");

        var late = scene();
        late.loadChunkTicks(ticks(0), 0, 0);
        late.runScheduledTicks();
        assertNotEquals(B.defaultState("water"), late.getBlockState(MID), "보통 예약은 블록 틱 다음이라 받침이 없다");
    }

    /** 틱 범위 밖이면 기다리고, 저장·region 나누기·합치기를 거쳐도 후처리 칸으로 남는다. */
    @Test
    void pendingCellsSurviveSaveSplitAndMerge() {
        var a = scene();
        a.loadChunkTicks(ticks(ChunkLevel.POST_PROCESS_T), 0, 0);
        a.runScheduledTicks(k -> false);
        assertTrue(a.hasChunkTicks(0, 0));
        assertEquals(0, a.getBlockState(MID));
        var saved = new NbtCompound();
        a.saveChunkTicks(0, 0, saved, true);
        assertFalse(a.hasChunkTicks(0, 0));
        assertEquals(ChunkLevel.POST_PROCESS_T, ((NbtCompound) saved.getList("fluid_ticks").items().get(0)).getInt("t"));

        var b = scene();
        b.loadChunkTicks(saved, 0, 0);
        var c = scene();
        b.splitTo(c, (x, z) -> true);
        assertFalse(b.hasChunkTicks(0, 0));
        var d = scene();
        d.absorb(c);
        d.runScheduledTicks();
        assertEquals(B.defaultState("water"), d.getBlockState(MID));
    }
}
