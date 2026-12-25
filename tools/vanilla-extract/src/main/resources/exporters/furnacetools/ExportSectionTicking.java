package furnacetools;

import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import net.minecraft.core.IdMapper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

/**
 * 바닐라 LevelChunkSection 을 직접 돌려 뽑은 isRandomlyTicking 열(시험 SectionTickingVanillaParityTest 의 정답).
 * 줄: P 풀 상태 id… / N 새 구역 / S x y z 상태 → 결과 / C 4096칸을 공기로 → 결과 / R 씨앗 마스크 → 결과(풀 부분집합으로 채워 다시 센 구역).
 * 인자: <출력>.
 */
public class ExportSectionTicking {

    static IdMapper<BlockState> ids;
    static BlockState air;

    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        ids = Block.BLOCK_STATE_REGISTRY;
        air = Blocks.AIR.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState(), lava = Blocks.LAVA.defaultBlockState();
        // 유체(물·용암, 높이별), 물에 잠긴 것, 무작위 틱 블록과 틱이 없는 같은 블록의 다른 상태, 그냥 블록
        List<BlockState> pool = List.of(air, Blocks.STONE.defaultBlockState(), water, water.setValue(LiquidBlock.LEVEL, 3), water.setValue(LiquidBlock.LEVEL, 8),
                lava, lava.setValue(LiquidBlock.LEVEL, 4), Blocks.WHEAT.defaultBlockState(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7),
                Blocks.STONE_SLAB.defaultBlockState(), Blocks.STONE_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true),
                Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.KELP.defaultBlockState(), Blocks.KELP_PLANT.defaultBlockState(), Blocks.SEAGRASS.defaultBlockState(),
                Blocks.OAK_LEAVES.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(BlockStateProperties.WATERLOGGED, true));
        int[] p = pool.stream().mapToInt(ids::getId).toArray();
        List<String> out = new ArrayList<>();
        out.add("# 바닐라 LevelChunkSection(setBlockState·recalcBlockCounts) 로 뽑은 isRandomlyTicking 열. 다시 만들기: :vanilla-extract:run -Ptools=section-ticking");
        out.add("# C : 4096칸 전부 공기로 setBlockState.  S x y z 상태id → 결과 : setBlockState 뒤.  R 씨앗 마스크 → 결과 : 풀 부분집합(마스크)으로 4096칸을 채운 뒤 recalcBlockCounts.  N : 새 구역.");
        StringBuilder head = new StringBuilder("P");
        for (int s : p) head.append(' ').append(s);
        out.add(head.toString());
        for (long seed = 1; seed <= 8; seed++) {
            SplittableRandom r = new SplittableRandom(seed * 7919);
            LevelChunkSection sec = new LevelChunkSection(container(ids, air), null);
            out.add("N -> " + bit(sec));
            for (int step = 0; step < 200; step++) {
                int q = r.nextInt(100);
                if (q < 3) {
                    for (int i = 0; i < 4096; i++) sec.setBlockState(i & 15, i >> 8, i >> 4 & 15, air);
                    out.add("C -> " + bit(sec));
                } else if (q < 7) {
                    long fill = r.nextInt(1 << 30);
                    int mask = 0;
                    for (int k = 1 + r.nextInt(3); k > 0; k--) mask |= 1 << r.nextInt(p.length);
                    PalettedContainer<BlockState> raw = container(ids, air);
                    int[] cells = fill(p, fill, mask);
                    for (int i = 0; i < 4096; i++) raw.set(i & 15, i >> 8, i >> 4 & 15, ids.byId(cells[i]));
                    sec = new LevelChunkSection(raw, null);
                    out.add("R " + fill + " " + mask + " -> " + bit(sec));
                } else {
                    // 좁은 칸(3×3×3)이라 같은 칸을 자주 덮어쓴다
                    int x = r.nextInt(3), y = r.nextInt(3), z = r.nextInt(3), s = p[r.nextInt(4) == 0 ? 0 : r.nextInt(p.length)];
                    sec.setBlockState(x, y, z, ids.byId(s));
                    out.add("S " + x + " " + y + " " + z + " " + s + " -> " + bit(sec));
                }
            }
        }
        try (Writer w = new OutputStreamWriter(new FileOutputStream(a[0]), "UTF-8")) {
            for (String l : out) w.write(l + "\n");
        }
    }

    /** 블록 상태 섹션 컨테이너. 1.21.9 부터 (기본값, Strategy). */
    @SuppressWarnings("unchecked")
    static PalettedContainer<BlockState> container(IdMapper<BlockState> ids, BlockState air) throws Exception {
        for (var c : PalettedContainer.class.getConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length == 3 && p[0] == net.minecraft.core.IdMap.class)
                return (PalettedContainer<BlockState>) c.newInstance(ids, air, p[2].getField("SECTION_STATES").get(null));
            if (p.length == 2)
                return (PalettedContainer<BlockState>) c.newInstance(air, Vanilla.callStatic(p[1], "createForBlockStates", ids));
        }
        throw new IllegalStateException("PalettedContainer 생성자 모양이 바뀌었다 — 도구를 맞춰야 한다");
    }

    static int bit(LevelChunkSection s) { return s.isRandomlyTicking() ? 1 : 0; }

    /** 시험(SectionTickingVanillaParityTest.fill)과 글자 그대로 같아야 한다. */
    static int[] fill(int[] pool, long seed, int mask) {
        int c = Integer.bitCount(mask);
        int[] sub = new int[c];
        for (int i = 0, k = 0; i < pool.length; i++) if ((mask >> i & 1) != 0) sub[k++] = pool[i];
        SplittableRandom rr = new SplittableRandom(seed);
        int[] arr = new int[4096];
        for (int i = 0; i < 4096; i++) arr[i] = sub[rr.nextInt(sub.length)];
        return arr;
    }
}
