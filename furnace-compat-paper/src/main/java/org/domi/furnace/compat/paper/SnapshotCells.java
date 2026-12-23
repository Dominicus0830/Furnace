package org.domi.furnace.compat.paper;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.block.data.BlockData;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.world.ChunkCapture;

/**
 * Bukkit 청크 사본(CraftChunkSnapshot)이 읽는 내용. 만든 뒤 바뀌지 않으며 아무 스레드나 읽는다. 좌표는 부르는 쪽이 범위를 본 뒤 준다(x·z 0..15, y 는 월드 높이).
 * 돌려주는 블록 자료는 사본끼리 나눠 쓰는 것이니 플러그인에 줄 때는 복제한다.
 */
public interface SnapshotCells {

    int minY();

    int height();

    BlockData block(int x, int y, int z);

    /** 빛을 함께 떴는가. */
    boolean hasLight();

    int light(boolean sky, int x, int y, int z);

    int highest(int x, int z);

    String biome(int x, int y, int z);

    boolean sectionEmpty(int section);

    boolean containsBlock(String state);

    boolean containsBiome(java.util.function.Predicate<String> biome);

    /** 월드 청크의 사본: 서버 섹션 저장소 사본을 그대로 들고 읽을 때 한 칸씩 푼다. */
    static SnapshotCells of(ChunkInternals.ChunkCells cells, boolean light) { return new Packed(cells, light, new ConcurrentHashMap<>()); }

    /** 펼친 사본(빈 청크). */
    static SnapshotCells of(ChunkCapture cap) { return new Flat(cap, new BlockData[cap.palette().size()]); }

    record Packed(ChunkInternals.ChunkCells cells, boolean hasLight, ConcurrentHashMap<Integer, BlockData> made) implements SnapshotCells {

        @Override public int minY() { return cells.minY(); }

        @Override public int height() { return cells.height(); }

        @Override public BlockData block(int x, int y, int z) { return state(cells.view().stateId(x, y, z)); }

        private BlockData state(int id) {
            BlockData d = made.get(id);
            if (d == null) {
                d = CompatBlockData.of(Compat.furnace().blockTypes().byStateId(id).orElseThrow(() -> new IllegalStateException("state id unknown to the server " + id)));
                made.put(id, d);
            }
            return d;
        }

        @Override
        public int light(boolean sky, int x, int y, int z) {
            if (sky && !cells.hasSkyLight()) return 0;
            int v = cells.view().light(sky, x, y, z);
            return v >= 0 ? v : sky ? 15 : 0;
        }

        @Override public int highest(int x, int z) { return cells.view().firstAvailable("WORLD_SURFACE", x, z) - 1; }

        private String biomeName(int id) { return id >= 0 && id < cells.biomeNames().size() ? cells.biomeNames().get(id) : "null"; }

        @Override
        public String biome(int x, int y, int z) {
            int local = y - minY();
            return biomeName(cells.view().biomeId(local >> 4, (local >> 2 & 3) << 4 | z >> 2 << 2 | x >> 2));
        }

        @Override public boolean sectionEmpty(int section) { return cells.view().sectionNonAir(section) == 0; }

        @Override
        public boolean containsBlock(String state) {
            for (int s = 0; s < cells.view().sectionCount(); s++) {
                var packed = cells.view().sectionStatesPacked(s);
                if (packed != null && packed.paletteSize() >= 0) {   // 팔레트에는 이제 없는 상태가 남아 있을 수 있어, 있으면 칸까지 본다
                    boolean maybe = false;
                    for (int i = 0; i < packed.paletteSize() && !maybe; i++) maybe = state(packed.paletteValue(i)).getAsString().equals(state);
                    if (!maybe) continue;
                }
                int last = -1;
                for (int id : cells.view().sectionStates(s)) {
                    if (id == last) continue;
                    last = id;
                    if (state(id).getAsString().equals(state)) return true;
                }
            }
            return false;
        }

        @Override
        public boolean containsBiome(java.util.function.Predicate<String> biome) {
            for (int s = 0; s < cells.view().sectionCount(); s++) {
                int last = -1;
                for (int id : cells.view().sectionBiomes(s)) {
                    if (id == last) continue;
                    last = id;
                    if (biome.test(biomeName(id))) return true;
                }
            }
            return false;
        }
    }

    record Flat(ChunkCapture cap, BlockData[] made) implements SnapshotCells {

        @Override public int minY() { return cap.minY(); }

        @Override public int height() { return cap.height(); }

        private int at(int x, int y, int z) { return ((y - cap.minY()) * 16 + z) * 16 + x; }

        @Override public BlockData block(int x, int y, int z) { return palette(cap.blocks()[at(x, y, z)]); }

        private BlockData palette(int i) {
            BlockData d = made[i];
            return d != null ? d : (made[i] = CompatBlockData.of(cap.palette().get(i)));
        }

        @Override public boolean hasLight() { return cap.skyLight() != null; }

        @Override public int light(boolean sky, int x, int y, int z) { return (sky ? cap.skyLight() : cap.blockLight())[at(x, y, z)]; }

        @Override public int highest(int x, int z) { return cap.highest()[z * 16 + x]; }

        @Override
        public String biome(int x, int y, int z) { return cap.biomes().get(cap.biomeIds()[(((y - cap.minY()) >> 2) * 4 + (z >> 2)) * 4 + (x >> 2)]); }

        @Override public boolean sectionEmpty(int section) { return cap.sectionEmpty()[section]; }

        @Override
        public boolean containsBlock(String state) {
            for (int i = 0; i < made.length; i++) if (palette(i).getAsString().equals(state)) return true;
            return false;
        }

        @Override public boolean containsBiome(java.util.function.Predicate<String> biome) { return cap.biomes().stream().anyMatch(biome); }
    }
}
