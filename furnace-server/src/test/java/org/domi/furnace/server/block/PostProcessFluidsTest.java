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

    private static NbtCompound marks(Pos... cells) {
        var sections = new NbtList(NbtIo.TAG_LIST);
        for (int i = 0; i < 24; i++) sections.add(new NbtList(NbtIo.TAG_SHORT));
        for (Pos p : cells) ((NbtList) sections.items().get((p.y() + 64) >> 4)).add((short) (p.x() & 15 | (p.y() & 15) << 4 | (p.z() & 15) << 8));
        var root = new NbtCompound();
        root.putList("PostProcessing", sections);
        return root;
    }

    private static java.util.List<Integer> shorts(NbtCompound root) {
        var out = new java.util.ArrayList<Integer>();
        var sections = root.getList("PostProcessing").items();
        for (int i = 0; i < sections.size(); i++) for (Object o : ((NbtList) sections.get(i)).items()) out.add(i << 12 | (Short) o);
        return out;
    }

    /** 바닐라·Paper 저장본의 PostProcessing: 유체는 흘리고, 울타리처럼 유체가 아닌 블록은 이웃에 맞춰 모양을 고친다. 한 번만. */
    @Test
    void vanillaMarksFlowAndReshape() {
        var l = scene();
        Pos fence = new Pos(10, -50, 10);
        l.setBlock(fence, B.defaultState("oak_fence"), 18);
        l.setBlock(fence.relative(Dir.EAST), B.defaultState("stone"), 18);
        assertEquals("false", B.prop("east").valueName(l.getBlockState(fence)));
        var root = marks(MID.relative(Dir.WEST), MID.relative(Dir.EAST), fence);
        l.loadChunkTicks(root, 0, 0);
        assertFalse(root.contains("PostProcessing"), "읽은 목록은 메모리에 남기지 않는다");
        l.runScheduledTicks();
        assertEquals(B.defaultState("water"), l.getBlockState(MID));
        assertEquals("true", B.prop("east").valueName(l.getBlockState(fence)));
        var after = new NbtCompound();
        l.saveChunkTicks(0, 0, after, false);
        assertFalse(after.contains("PostProcessing"));
    }

    /** 아직 돌리지 않은 표시는 읽은 그대로 다시 저장하고, 그것만으로는 청크를 다시 저장하지 않는다. */
    @Test
    void pendingVanillaMarksAreWrittenBack() {
        var l = scene();
        Pos low = new Pos(15, -64, 15), high = new Pos(0, 319, 9);
        l.loadChunkTicks(marks(low, MID, high, MID.above()), 0, 0);
        l.runScheduledTicks(k -> false);
        assertTrue(l.hasChunkTicks(0, 0));
        assertFalse(l.hasUnsavedTicks(0, 0));
        var saved = new NbtCompound();
        l.saveChunkTicks(0, 0, saved, true);
        assertEquals(24, saved.getList("PostProcessing").size());
        assertEquals(shorts(marks(low, MID, high, MID.above())), shorts(saved));
        assertEquals(0, saved.getList("fluid_ticks").size());
        assertFalse(l.hasChunkTicks(0, 0));
    }
}
