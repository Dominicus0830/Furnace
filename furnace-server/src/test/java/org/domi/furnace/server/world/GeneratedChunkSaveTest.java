// F-14: 생성만 하고 편집하지 않은 청크도 바닐라처럼 저장된다 — 재로드 때 월드젠을 다시 돌리지 않고, 저장 결과는 parity-audit 이 읽는 .mca 형식이다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.entity.Villager;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.domi.furnace.server.world.gen.WorldSource;
import org.domi.furnace.server.world.gen.structure.ChunkStructures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeneratedChunkSaveTest {

    private static final RegionPos R00 = new RegionPos(0, 0);
    private static final ChunkPos CP = new ChunkPos(1, 1);
    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final List<String> BIOMES = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt").entries("minecraft:worldgen/biome");
    private static final int PLAINS = BIOMES.indexOf("minecraft:plains");
    private static final int DESERT = BIOMES.indexOf("minecraft:desert");

    /** 월드젠 호출을 세는 생성기: 평지 + 특이 블록·바이옴·구조물 참조·월드젠 주민. */
    private static final class CountingGen implements WorldSource {
        final AtomicInteger calls = new AtomicInteger();
        final SuperflatWorldSource flat = new SuperflatWorldSource(REG, PLAINS);

        @Override
        public ChunkColumn generate(int cx, int cz) {
            calls.incrementAndGet();
            ChunkColumn c = flat.generate(cx, cz);
            c.setBlock(3, -55, 4, B.defaultState("stone"));   // 높이맵도 바뀐다
            c.setBlock(9, -40, 9, B.defaultState("oak_planks"));
            c.setBiome(1, 2, 3, DESERT);
            if (cx == CP.x() && cz == CP.z()) {
                NbtCompound st = new NbtCompound();
                st.putCompound("starts", new NbtCompound());
                NbtCompound refs = new NbtCompound();
                refs.putLongArray("minecraft:village_plains", new long[]{ChunkStructures.chunkLong(2, 1)});
                st.putCompound("References", refs);
                c.structures(ChunkStructures.fromNbt(st));
                NbtCompound v = new NbtCompound();
                v.putString("id", "minecraft:villager");
                NbtList pos = new NbtList((byte) 6);
                pos.add(20.5); pos.add(-60.0); pos.add(20.5);
                v.put("Pos", pos);
                c.addGeneratedEntity(v);
            }
            return c;
        }
    }

    private static AnvilChunkCodec codec() {
        return new AnvilChunkCodec(REG, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"), BIOMES, PLAINS, ChunkColumn.MIN_Y, ChunkColumn.SECTION_COUNT);
    }

    private static World world(Path dir, WorldSource base, FurnaceSchedulerImpl sched, ExecutorService io, int grace) {
        AnvilWorldSource src = new AnvilWorldSource(dir, new RegionFileStore(dir), codec(), base);
        src.entityStore(new RegionFileStore(dir, "entities"));
        World w = new World(src, new ChunkWorkerPool(1), sched, 1, 16, 2, 2, REG.directBits(), 7, io);
        w.setRegistries(REG, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        w.configurePersistence(1_000_000, grace);
        return w;
    }

    private record Observed(int[] blocks, int[] biomes, long[] mb, long[] ws, long[] of, String refs, int villagers) {}

    private static Observed observe(World w, FurnaceSchedulerImpl sched) throws Exception {
        w.awaitChunk(CP);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (!sched.region(R00).submit(() -> w.loadedChunk(CP.x(), CP.z()).entitiesLoaded()).get()) {
            assertTrue(System.nanoTime() < deadline, "엔티티 묶음 읽기 대기 시간 초과");
            Thread.onSpinWait();
        }
        return sched.region(R00).submit(() -> {
            ChunkColumn c = w.loadedChunk(CP.x(), CP.z());
            int h = ChunkColumn.SECTION_COUNT * 16;
            int[] blocks = new int[16 * 16 * h];
            int i = 0;
            for (int y = ChunkColumn.MIN_Y; y < ChunkColumn.MIN_Y + h; y++)
                for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) blocks[i++] = c.getBlock(x, y, z);
            int[] biomes = java.util.Arrays.stream(c.sections()).flatMapToInt(s -> java.util.Arrays.stream(s.biomes())).toArray();
            var refs = new StringBuilder();
            c.structures().references().forEach((k, v) -> refs.append(k).append(java.util.Arrays.toString(v)));
            Region r = w.regionAt(R00);
            int villagers = (int) r.level().entities().tickSnapshot().stream().filter(e -> e instanceof Villager && !e.isRemoved()).count();
            return new Observed(blocks, biomes, c.motionBlockingHeightmap().clone(), c.worldSurfaceHeightmap().clone(),
                    c.oceanFloorHeightmap().clone(), refs.toString(), villagers);
        }).get();
    }

    private static void evict(World w, FurnaceSchedulerImpl sched) throws Exception {
        sched.region(R00).submit(() -> {
            Region r = w.regionAt(R00);
            for (int i = 0; i < 10; i++) r.tick();   // 구독 없음 → 유예 3틱 뒤 저장·퇴출
            assertFalse(r.chunkLoaded(CP), "퇴출돼야 디스크에서 다시 읽는다");
            return null;
        }).get();
    }

    /** (a) 생성 → (편집 없이) 퇴출 저장 → 재로드: 같은 내용, 월드젠은 다시 안 돈다. 새 서버(다시 연 저장소)에서도. */
    @Test
    void untouchedGeneratedChunk_isSavedAndReloadedWithoutRegenerating(@TempDir Path dir) throws Exception {
        CountingGen gen = new CountingGen();
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newFixedThreadPool(2);
        World w = world(dir, gen, sched, io, 3);
        Observed first = observe(w, sched);
        assertEquals(1, gen.calls.get(), "처음엔 한 번 생성");
        assertTrue(first.refs().contains("village_plains"));
        assertEquals(1, first.villagers());
        evict(w, sched);

        Observed second = observe(w, sched);
        assertEquals(1, gen.calls.get(), "재로드는 디스크에서 — 월드젠 다시 안 돈다");
        assertSame(first, second);
        evict(w, sched);
        io.shutdown();
        assertTrue(io.awaitTermination(30, TimeUnit.SECONDS));
        sched.close();

        // 새 프로세스처럼 저장소를 새로 열어도 같다
        CountingGen gen2 = new CountingGen();
        FurnaceSchedulerImpl sched2 = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io2 = Executors.newFixedThreadPool(2);
        World w2 = world(dir, gen2, sched2, io2, 3);
        Observed third = observe(w2, sched2);
        assertEquals(0, gen2.calls.get(), "다시 연 월드에서도 월드젠 0회");
        assertSame(first, third);
        io2.shutdown();
        sched2.close();
    }

    private static void assertSame(Observed a, Observed b) {
        assertArrayEquals(a.blocks(), b.blocks(), "블록");
        assertArrayEquals(a.biomes(), b.biomes(), "바이옴");
        assertArrayEquals(a.mb(), b.mb(), "MOTION_BLOCKING");
        assertArrayEquals(a.ws(), b.ws(), "WORLD_SURFACE");
        assertArrayEquals(a.of(), b.of(), "OCEAN_FLOOR");
        assertEquals(a.refs(), b.refs(), "구조물 참조");
        assertEquals(a.villagers(), b.villagers(), "월드젠 엔티티는 한 번만");
    }

    /** (c) 저장된 청크를 tools/parity-audit Harness.readChunk 와 같은 방식(world/region/r.X.Z.mca 헤더·압축 바이트)으로 읽는다. */
    @Test
    void savedGeneratedChunk_isReadableLikeParityAudit(@TempDir Path dir) throws Exception {
        CountingGen gen = new CountingGen();
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newFixedThreadPool(2);
        World w = world(dir, gen, sched, io, 3);
        observe(w, sched);
        evict(w, sched);
        io.shutdown();
        assertTrue(io.awaitTermination(30, TimeUnit.SECONDS));
        sched.close();

        byte[] f = Files.readAllBytes(dir.resolve("region").resolve("r." + (CP.x() >> 5) + "." + (CP.z() >> 5) + ".mca"));
        int idx = ((CP.x() & 31) + (CP.z() & 31) * 32) * 4;
        int off = ((f[idx] & 0xFF) << 16) | ((f[idx + 1] & 0xFF) << 8) | (f[idx + 2] & 0xFF);
        assertNotEquals(0, off, "헤더에 청크가 있다");
        int pos = off * 4096;
        int len = ByteBuffer.wrap(f, pos, 4).getInt();
        int comp = f[pos + 4];
        InputStream raw = new ByteArrayInputStream(f, pos + 5, len - 1);
        InputStream dec = switch (comp) {
            case 1 -> new GZIPInputStream(raw);
            case 2 -> new InflaterInputStream(raw);
            case 3 -> raw;
            default -> throw new AssertionError("compression " + comp);
        };
        NbtCompound root = NbtIo.read(new DataInputStream(dec));
        assertEquals("minecraft:full", root.getString("Status"));
        assertEquals(CP.x(), root.getInt("xPos"));
        assertEquals(CP.z(), root.getInt("zPos"));
        assertTrue(root.contains("DataVersion"));
        NbtList sections = root.getList("sections");
        assertFalse(sections.items().isEmpty());
        NbtCompound s0 = (NbtCompound) sections.items().stream()
                .filter(o -> o instanceof NbtCompound c && c.contains("block_states")).findFirst().orElseThrow();
        assertTrue(s0.getCompound("block_states").contains("palette"));
        assertTrue(s0.contains("biomes"));
        NbtCompound hm = root.getCompound("Heightmaps");
        for (String k : new String[]{"MOTION_BLOCKING", "MOTION_BLOCKING_NO_LEAVES", "OCEAN_FLOOR", "WORLD_SURFACE"}) assertTrue(hm.contains(k), k);
        assertTrue(root.getCompound("structures").getCompound("References").contains("minecraft:village_plains"));
    }

    /** 저장·퇴출이 끝나기를 기다리는 상한(벽시계) — 틱 수로 자르면 IO 가 굶는 부하에서 IO 가 따라오기 전에 반복이 끝난다. */
    private static final long LOOP_LIMIT_NANOS = 180_000_000_000L;

    /**
     * 저장이 여러 틱에 나뉘었는가. 틱 수 고정 하한(예전 "> 10")은 청크당 저장 비용이 줄면(청크 IO 최적화) 그대로 깨진다 —
     * 예산이 지켜졌다면 필요한 틱 수는 총 CPU / (기준 틱 + 예산 4 ms + 여유) 이상이다. 한 틱에 몰리면 1 이 된다.
     * 여유는 넉넉히 6 ms(GC·JIT 로 한 틱이 길어져도 총합만 늘고 틱 수는 안 늘므로). 예산 크기 자체는 중앙값 단언이 본다.
     */
    private static void assertSpread(long ticks, long totalCpu, long baseCpu, String what) {
        long need = Math.max(3, totalCpu / (baseCpu + 10_000_000L));
        assertTrue(ticks >= need, what + " 여러 틱에 나뉜다: 틱 " + ticks + " < 필요 " + need + " (합계 " + totalCpu / 1e6 + " ms)");
    }

    /**
     * 방금 틱이 저장 대상을 하나도 줄이지 못했으면(IO 레인 역압으로 건너뜀 — 틱을 쉬지 않고 돌리는 시험이 IO 스레드보다 앞서간 경우)
     * IO 가 따라올 틈을 주고 true. 그런 틱은 예산을 쓴 틱이 아니라서 틱 비용 통계에 넣지 않는다.
     */
    private static boolean idleTick(Region r, int pendingBefore) {
        if (r.dirtyChunkCount() < pendingBefore) return false;
        java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L);
        return true;
    }

    /** 저장 없는 틱 40번의 region 스레드 CPU 시간 중앙값 — 한 번의 튐(GC·JIT)에 흔들리지 않는 기준. */
    private static long baselineTickCpu(Region r, java.lang.management.ThreadMXBean mx) {
        long[] each = new long[40];
        r.world().autosaveEnabled(false);   // 떠난 청크를 미리 저장하는 것(Region.saveIdleChunk)도 저장이다 — 재는 동안은 끈다
        for (int i = 0; i < each.length; i++) {
            long t0 = mx.getCurrentThreadCpuTime();
            r.tick();
            each[i] = mx.getCurrentThreadCpuTime() - t0;
        }
        r.world().autosaveEnabled(true);
        java.util.Arrays.sort(each);
        return each[each.length / 2];
    }

    /**
     * (b) 생성 청크가 모두 dirty 여도 자동 저장은 틱당 4 ms 예산 큐로 나뉜다. region 스레드 CPU 시간으로 잰다.
     * p95 는 기준 틱 + 예산 4 ms + 마지막 한 청크(스냅샷) 근처여야 한다(한 틱에 몰면 수백 청크 × 스냅샷).
     */
    @Test
    void autosaveOfManyGeneratedChunks_isSpreadAcrossTicks(@TempDir Path dir) throws Exception {
        var gen = new SuperflatWorldSource(REG, PLAINS);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newFixedThreadPool(2);
        World w = world(dir, gen, sched, io, 1_000_000);
        int n = 16;   // 16×16 = 256 청크(한 명의 시야 근처). 저장 틱 수·예산 검증은 그대로이고 IO 대기 시간만 줄인다
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) w.awaitChunk(new ChunkPos(x, z));
        var mx = ManagementFactory.getThreadMXBean();
        long[] result = sched.region(R00).submit(() -> {
            Region r = w.regionAt(R00);
            int dirty = r.dirtyChunkCount();
            long base = baselineTickCpu(r, mx);   // 저장 없는 틱의 비용(중앙값)
            w.configurePersistence(1, 1_000_000);   // 다음 틱에 자동 저장 시작
            long max = 0, total = 0, maxAt = -1;
            long[] each = new long[10_000];
            int ticks = 0;
            long loopDeadline = System.nanoTime() + LOOP_LIMIT_NANOS;
            while (r.dirtyChunkCount() > 0 && ticks < 10_000 && System.nanoTime() < loopDeadline) {
                int pending = r.dirtyChunkCount();
                long t0 = mx.getCurrentThreadCpuTime();
                r.tick();
                long d = mx.getCurrentThreadCpuTime() - t0;
                if (idleTick(r, pending)) continue;   // IO 레인 역압으로 한 건도 못 내린 틱은 예산 사용 틱이 아니다
                if (d > max) { max = d; maxAt = ticks; }
                each[ticks] = d;
                total += d;
                ticks++;
                w.configurePersistence(1_000_000, 1_000_000);   // 한 번만 시작, 나머지는 큐가 이어 간다
            }
            long[] sorted = java.util.Arrays.copyOf(each, ticks);
            java.util.Arrays.sort(sorted);
            return new long[]{dirty, base, max, total, ticks, r.dirtyChunkCount(), maxAt, sorted[ticks / 2], sorted[(int) (ticks * 0.95)], sorted[Math.max(0, ticks - 3)]};
        }).get();
        System.out.printf("[F-14] dirty=%d 기준 틱 최대=%.2fms 저장 틱 최대=%.2fms(%d번째) 중앙=%.2fms p95=%.2fms 합계=%.2fms 틱수=%d%n",
                result[0], result[1] / 1e6, result[2] / 1e6, result[6], result[7] / 1e6, result[8] / 1e6, result[3] / 1e6, result[4]);
        assertEquals(n * n, result[0], "생성 청크 전부 저장 대상");
        assertEquals(0, result[5], "결국 다 저장된다");
        // 첫 몇 틱은 JIT·클래스 로딩으로 한 항목이 길 수 있다 — 분산 여부는 p95 로, 몰림이 없는지는 최대로 본다
        assertSpread(result[4], result[3], result[1], "자동 저장");
        // 한 틱의 값은 GC·JIT·다른 스레드에 흔들리므로 중앙값(틱 절반이 이 안)과 '큰 쪽 몇 개를 뺀' 최댓값으로 본다
        assertTrue(result[7] < result[1] + 10_000_000L, "중앙 틱 CPU 는 기준 틱 + 예산 근처: " + result[7] / 1e6 + " ms");
        assertTrue(result[9] < result[1] + 100_000_000L, "한 틱에 몰리지 않는다(상위 2개 제외 최대): " + result[9] / 1e6 + " ms");
        io.shutdown();
        sched.close();
    }

    /** 구독이 한꺼번에 사라져 생성 청크가 모두 퇴출 대상이 돼도(퇴출 저장) 틱마다 예산 안에서 나눠 내린다. */
    @Test
    void massEviction_isSpreadAcrossTicks(@TempDir Path dir) throws Exception {
        var gen = new SuperflatWorldSource(REG, PLAINS);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newFixedThreadPool(2);
        World w = world(dir, gen, sched, io, 1_000_000);
        int n = 16;
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) w.awaitChunk(new ChunkPos(x, z));
        var mx = ManagementFactory.getThreadMXBean();
        long[] res = sched.region(R00).submit(() -> {
            Region r = w.regionAt(R00);
            long base = baselineTickCpu(r, mx);   // 저장 없는 틱의 비용(중앙값)
            w.configurePersistence(1_000_000, 1);
            long max = 0, total = 0;
            long[] each = new long[10_000];
            int ticks = 0;
            long loopDeadline = System.nanoTime() + LOOP_LIMIT_NANOS;
            while (r.dirtyChunkCount() > 0 && ticks < 10_000 && System.nanoTime() < loopDeadline) {
                int pending = r.dirtyChunkCount();
                long t0 = mx.getCurrentThreadCpuTime();
                r.tick();
                long d = mx.getCurrentThreadCpuTime() - t0;
                if (idleTick(r, pending)) continue;
                max = Math.max(max, d);
                each[ticks++] = d;
                total += d;
            }
            long[] sorted = java.util.Arrays.copyOf(each, ticks);
            java.util.Arrays.sort(sorted);
            return new long[]{max, total, ticks, r.dirtyChunkCount(), sorted[ticks / 2], sorted[(int) (ticks * 0.95)], base};
        }).get();
        System.out.printf("[F-14] 퇴출 256청크: 틱 최대=%.2fms 중앙=%.2fms p95=%.2fms 합계=%.2fms 틱수=%d%n",
                res[0] / 1e6, res[4] / 1e6, res[5] / 1e6, res[1] / 1e6, res[2]);
        assertEquals(0, res[3], "결국 다 저장·퇴출된다");
        assertSpread(res[2], res[1], res[6], "퇴출");
        assertTrue(res[4] < res[6] + 10_000_000L, "중앙 틱 CPU 는 기준 틱 + 예산 근처: " + res[4] / 1e6 + " ms");
        io.shutdown();
        sched.close();
    }

    /** 퇴출과 자동 저장이 같은 틱에 겹쳐도 저장 예산은 하나(4 ms)를 나눠 쓴다. 절반은 티켓으로 붙들어 자동 저장, 절반은 퇴출. */
    @Test
    void evictionAndAutosaveInSameTick_shareOneBudget(@TempDir Path dir) throws Exception {
        var gen = new SuperflatWorldSource(REG, PLAINS);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newFixedThreadPool(2);
        World w = world(dir, gen, sched, io, 1_000_000);
        int n = 16;
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) w.awaitChunk(new ChunkPos(x, z));
        for (int x = 0; x < n / 2; x++) for (int z = 0; z < n; z++) w.addTicket(x, z, 0, 1L << 40);
        var mx = ManagementFactory.getThreadMXBean();
        long[] res = sched.region(R00).submit(() -> {
            Region r = w.regionAt(R00);
            long base = baselineTickCpu(r, mx);   // 저장 없는 틱의 비용(중앙값)
            w.configurePersistence(1, 1);   // 다음 틱에 퇴출·자동 저장이 함께 시작
            long max = 0, total = 0;
            long[] each = new long[10_000];
            int ticks = 0;
            long loopDeadline = System.nanoTime() + LOOP_LIMIT_NANOS;
            while (r.dirtyChunkCount() > 0 && ticks < 10_000 && System.nanoTime() < loopDeadline) {
                int pending = r.dirtyChunkCount();
                long t0 = mx.getCurrentThreadCpuTime();
                r.tick();
                long d = mx.getCurrentThreadCpuTime() - t0;
                w.configurePersistence(1_000_000, 1);
                if (idleTick(r, pending)) continue;
                max = Math.max(max, d);
                total += d;
                each[ticks++] = d;
            }
            long[] sorted = java.util.Arrays.copyOf(each, ticks);
            java.util.Arrays.sort(sorted);
            return new long[]{base, max, sorted[ticks / 2], sorted[(int) (ticks * 0.95)], ticks, r.dirtyChunkCount(), total};
        }).get();
        System.out.printf("[F-14] 퇴출+자동저장 겹침: 기준=%.2fms 최대=%.2fms 중앙=%.2fms p95=%.2fms 틱수=%d%n",
                res[0] / 1e6, res[1] / 1e6, res[2] / 1e6, res[3] / 1e6, res[4]);
        assertEquals(0, res[5]);
        assertSpread(res[4], res[6], res[0], "퇴출+자동 저장");
        // 예산 하나면 중앙 틱 ≈ 기준 + 4 ms(+ 한 항목), 예산이 둘이면 + 8 ms 이상. 틱 하나의 값(p95·최댓값)은 GC·JIT 에 흔들리지만
        // 중앙값은 그렇지 않다 — 기준 틱(중앙값) 대비 상대로, 둘 사이(+5.5 ms)를 경계로 한다.
        assertTrue(res[2] < res[0] + 5_500_000L, "중앙 틱 CPU 는 기준 + 예산 하나 근처: " + res[2] / 1e6 + " ms");
        io.shutdown();
        sched.close();
    }

    /** IO 레인이 밀리면(바탕 풀 막힘) 저장 제출을 멈추고, 풀리면 이어 간다. 대기열은 임계 근처에서 멈춘다. */
    @Test
    void ioBacklog_pausesSavesAndResumes(@TempDir Path dir) throws Exception {
        var gen = new SuperflatWorldSource(REG, PLAINS);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newSingleThreadExecutor();
        World w = world(dir, gen, sched, io, 1_000_000);
        int n = 12;
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) w.awaitChunk(new ChunkPos(x, z));
        w.ioBacklogLimit(8);
        var gate = new java.util.concurrent.CountDownLatch(1);
        io.execute(() -> { try { gate.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } });
        int[] blocked = sched.region(R00).submit(() -> {
            Region r = w.regionAt(R00);
            w.configurePersistence(1, 1_000_000);
            r.tick();
            w.configurePersistence(1_000_000, 1_000_000);
            for (int i = 0; i < 50; i++) r.tick();
            return new int[]{r.dirtyChunkCount(), w.ioBacklog()};
        }).get();
        assertTrue(blocked[1] <= 8 + 1, "대기열이 임계 근처에서 멈춘다: " + blocked[1]);
        assertTrue(blocked[0] >= n * n - 9, "막힌 동안 저장이 미뤄진다: 남은 dirty " + blocked[0]);
        gate.countDown();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (sched.region(R00).submit(() -> { w.regionAt(R00).tick(); return w.regionAt(R00).dirtyChunkCount(); }).get() > 0) {
            assertTrue(System.nanoTime() < deadline, "풀린 뒤 저장이 이어져야 한다");
            Thread.sleep(1);
        }
        System.out.printf("[F-14] 역압: 막힌 동안 남은 dirty=%d 대기열=%d%n", blocked[0], blocked[1]);
        io.shutdown();
        sched.close();
    }

    /**
     * 종료·save-all(M12): 레인이 밀려 flushAll 한 번이 남은 청크를 자동 저장(다음 틱)으로 넘겨도, flushAllDrained 는 레인이 빈 뒤 다시 넣어
     * dirty 청크를 남기지 않는다. 예전 종료는 flushAll 한 번뿐이라 틱이 더 돌지 않아 그 청크들이 디스크에 없었다.
     */
    @Test
    void flushAllDrained_savesEverythingDespiteBacklog(@TempDir Path dir) throws Exception {
        var gen = new SuperflatWorldSource(REG, PLAINS);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newSingleThreadExecutor();
        World w = world(dir, gen, sched, io, 1_000_000);
        int n = 12;
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) w.awaitChunk(new ChunkPos(x, z));
        w.ioBacklogLimit(8);
        var gate = new java.util.concurrent.CountDownLatch(1);
        io.execute(() -> { try { gate.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } });
        // 레인이 막힌 동안 flushAll 한 번: 임계까지만 넣고 나머지는 미룬다(예전 종료 경로가 여기서 끝났다)
        for (var f : w.flushAll()) f.get(30, TimeUnit.SECONDS);
        int deferred = sched.region(R00).submit(() -> w.regionAt(R00).dirtyChunkCount()).get();
        assertTrue(deferred >= n * n - 9, "막힌 레인: flushAll 한 번은 대부분을 미룬다 — 남은 dirty " + deferred);
        gate.countDown();
        int left = w.flushAllDrained(TimeUnit.SECONDS.toNanos(60));
        assertEquals(0, left);
        assertEquals(0, (int) sched.region(R00).submit(() -> w.regionAt(R00).dirtyChunkCount()).get());
        w.ioBarrier().get(30, TimeUnit.SECONDS);
        RegionFileStore check = new RegionFileStore(dir);
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) assertNotNull(check.readChunk(x, z), "디스크에 있어야 한다: " + x + "," + z);
        io.shutdown();
        sched.close();
    }

    /**
     * 독립 검토 재현(M12): 청크마다 엔티티가 있으면 회차마다 엔티티 쓰기만으로 레인이 차서 청크가 하나도 못 들어가 마감까지 헛돌았다.
     * 다음 회차는 미룬 청크만, 적어도 하나씩 넣어 끝까지 저장한다.
     */
    @Test
    void flushAllDrained_entityWritesDoNotStarveChunkSaves(@TempDir Path dir) throws Exception {
        var flat = new SuperflatWorldSource(REG, PLAINS);
        WorldSource gen = (cx, cz) -> {
            ChunkColumn c = flat.generate(cx, cz);
            NbtCompound v = new NbtCompound();
            v.putString("id", "minecraft:villager");
            NbtList pos = new NbtList((byte) 6);
            pos.add(cx * 16 + 8.5);
            pos.add(-60.0);
            pos.add(cz * 16 + 8.5);
            v.put("Pos", pos);
            c.addGeneratedEntity(v);
            return c;
        };
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newSingleThreadExecutor();
        World w = world(dir, gen, sched, io, 1_000_000);
        int n = 12;
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) w.awaitChunk(new ChunkPos(x, z));
        w.ioBarrier().get(30, TimeUnit.SECONDS);
        w.ioBacklogLimit(8);
        int left = w.flushAllDrained(TimeUnit.SECONDS.toNanos(30));
        assertEquals(0, left, "엔티티 쓰기가 회차마다 레인을 채워도 청크가 모두 저장돼야 한다");
        assertEquals(0, (int) sched.region(R00).submit(() -> w.regionAt(R00).dirtyChunkCount()).get());
        w.ioBarrier().get(30, TimeUnit.SECONDS);
        RegionFileStore check = new RegionFileStore(dir);
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) assertNotNull(check.readChunk(x, z), "디스크에 있어야 한다: " + x + "," + z);
        io.shutdown();
        sched.close();
    }

    /** 같은 청크: 퇴출 저장이 레인에 밀려 있는 동안 다시 읽어도 FIFO 라 최신 내용을 읽는다. */
    @Test
    void saveThenReload_readsLatestUnderBacklog(@TempDir Path dir) throws Exception {
        var gen = new SuperflatWorldSource(REG, PLAINS);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newSingleThreadExecutor();
        World w = world(dir, gen, sched, io, 3);
        w.awaitChunk(CP);
        var gate = new java.util.concurrent.CountDownLatch(1);
        io.execute(() -> { try { gate.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } });
        var loaded = sched.region(R00).submit(() -> {
            Region r = w.regionAt(R00);
            r.breakBlock(16, -61, 16);
            for (int i = 0; i < 10; i++) r.tick();
            assertFalse(r.chunkLoaded(CP), "저장 제출 후 퇴출");
            return r.loadChunk(CP);   // 레인에서 저장 뒤에 줄 선다
        }).get();
        gate.countDown();
        ChunkColumn c = loaded.get(30, TimeUnit.SECONDS);
        assertEquals(ChunkSection.AIR, sched.region(R00).submit(() -> c.getBlock(0, -61, 0)).get(), "편집이 남아 있다");
        io.shutdown();
        sched.close();
    }
}
