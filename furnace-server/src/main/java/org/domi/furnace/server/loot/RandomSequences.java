// 바닐라 RandomSequences — 전리품 표의 random_sequence 마다 영속 Xoroshiro 난수 하나(서버 전체가 공유).
// 시드: (월드 시드 ^ salt) 를 128비트로 늘린 값(섞기 전) ^ MD5(id 문자열), 그다음 Stafford13 섞기.
// 저장: 주 월드 data/random_sequences.dat(gzip {data:{salt, include_world_seed, include_sequence_id, sequences:{<id>:{source:long[2]}}}, DataVersion}).
// 바닐라처럼 난수를 실제로 뽑았을 때만 dirty — 만들기·reset·clear 만으로는 파일을 쓰지 않는다.
package org.domi.furnace.server.loot;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;
import org.domi.furnace.server.world.gen.noise.PositionalRandom;
import org.domi.furnace.server.world.gen.noise.RandomSupport;
import org.domi.furnace.server.world.gen.noise.XoroshiroRandomSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort("net.minecraft.world.RandomSequences")
public final class RandomSequences {
    private static final Logger LOG = LoggerFactory.getLogger(RandomSequences.class);

    private final long worldSeed;
    private final Path file;   // null = 메모리에서만
    private int salt;
    private boolean includeWorldSeed = true;
    private boolean includeSequenceId = true;
    private final Map<ResourceId, Sequence> sequences = new HashMap<>();
    private volatile boolean dirty;
    private final Object writeLock = new Object();

    public RandomSequences(long worldSeed) { this(worldSeed, null); }

    private RandomSequences(long worldSeed, Path file) {
        this.worldSeed = worldSeed;
        this.file = file;
    }

    /** <월드>/data/random_sequences.dat 을 읽는다(없거나 깨졌으면 빈 것). worldDir 이 null 이면 메모리에서만. */
    public static RandomSequences open(long worldSeed, Path worldDir) {
        RandomSequences s = new RandomSequences(worldSeed, worldDir == null ? null : worldDir.resolve("data").resolve("random_sequences.dat"));
        s.load();
        return s;
    }

    private synchronized void load() {
        if (file == null) return;
        if (!Files.isRegularFile(file)) {
            dirty = true;   // 1.21.3 은 새 월드에도 빈 파일을 쓴다
            return;
        }
        try (InputStream in = Files.newInputStream(file)) {
            NbtCompound root = org.domi.furnace.server.datafix.DataUpgrade.upgrade(
                    org.domi.furnace.server.datafix.DataUpgrade.Kind.RANDOM_SEQUENCES, NbtIo.readGzip(in), "random_sequences");
            loadData(root.getCompound("data"));
        } catch (org.domi.furnace.server.world.anvil.UnsupportedDataVersionException e) {
            throw e;   // 옛 판 올림 실패 — 빈 값으로 시작해 덮지 않는다
        } catch (IOException | RuntimeException e) {
            LOG.error("Error loading saved data: {}", "random_sequences", e);
        }
    }

    private void loadData(NbtCompound data) {
        salt = data.getInt("salt");
        includeWorldSeed = !(data.tags().get("include_world_seed") instanceof Byte b) || b != 0;
        includeSequenceId = !(data.tags().get("include_sequence_id") instanceof Byte b) || b != 0;
        for (Map.Entry<String, Object> e : data.getCompound("sequences").tags().entrySet()) {
            try {
                long[] state = ((NbtCompound) e.getValue()).getLongArray("source");
                if (state.length != 2) throw new IllegalArgumentException("Input is not a list of 2 longs");
                sequences.put(ResourceId.parse(e.getKey()), new Sequence(new XoroshiroRandomSource(state[0], state[1])));
            } catch (RuntimeException ex) {
                LOG.error("Failed to load random sequence {}", e.getKey(), ex);
            }
        }
    }

    private synchronized NbtCompound saveData() {
        NbtCompound data = new NbtCompound();
        data.putInt("salt", salt);
        data.putBoolean("include_world_seed", includeWorldSeed);
        data.putBoolean("include_sequence_id", includeSequenceId);
        NbtCompound all = new NbtCompound();
        sequences.forEach((id, seq) -> {
            NbtCompound one = new NbtCompound();
            one.putLongArray("source", seq.state());
            all.putCompound(id.toString(), one);
        });
        data.putCompound("sequences", all);
        return data;
    }

    /** 난수를 뽑은 적이 있으면 random_sequences.dat 을 쓴다. 어느 스레드에서든. */
    public void saveIfDirty() {
        if (file == null || !dirty) return;
        synchronized (writeLock) {
            dirty = false;   // 내용을 뜨기 전에 — 그 뒤에 뽑은 것은 다음 저장에 들어간다
            NbtCompound root = new NbtCompound();
            root.putCompound("data", saveData());
            root.putInt("DataVersion", GameVersion.DATA_VERSION);
            try {
                Files.createDirectories(file.getParent());
                Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
                try (OutputStream os = Files.newOutputStream(tmp)) {
                    NbtIo.writeGzip(os, root, "");
                }
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                dirty = true;
                LOG.error("Could not save data {}", "random_sequences", e);
            }
        }
    }

    public synchronized NoiseRandom get(ResourceId id) { return sequences.computeIfAbsent(id, this::create); }

    private Sequence create(ResourceId id) { return create(id, salt, includeWorldSeed, includeSequenceId); }

    private Sequence create(ResourceId id, int salt, boolean includeWorldSeed, boolean includeSequenceId) {
        long seed = (includeWorldSeed ? worldSeed : 0L) ^ (long) salt;
        RandomSupport.Seed128bit s = RandomSupport.upgradeSeedTo128bitUnmixed(seed);
        if (includeSequenceId) {
            RandomSupport.Seed128bit h = RandomSupport.seedFromHashOf(id.toString());
            s = s.xor(h.seedLo(), h.seedHi());
        }
        return new Sequence(new XoroshiroRandomSource(s.mixed()));
    }

    /** /random reset * — 지운 시퀀스 수를 돌려준다. */
    public synchronized int clear() {
        int n = sequences.size();
        sequences.clear();
        return n;
    }

    /** /random reset * <seed> [includeWorldSeed] [includeSequenceId] — 앞으로 만들 시퀀스의 기본 시드 규칙(지우는 일은 clear). */
    public synchronized void setSeedDefaults(int salt, boolean includeWorldSeed, boolean includeSequenceId) {
        this.salt = salt;
        this.includeWorldSeed = includeWorldSeed;
        this.includeSequenceId = includeSequenceId;
    }

    /** /random reset <id> <seed> [includeWorldSeed] [includeSequenceId]. */
    public synchronized void reset(ResourceId id, int salt, boolean includeWorldSeed, boolean includeSequenceId) {
        sequences.put(id, create(id, salt, includeWorldSeed, includeSequenceId));
    }

    /** 지금 만들어져 있는 시퀀스 이름(자동완성용). */
    public synchronized java.util.List<ResourceId> ids() { return new java.util.ArrayList<>(sequences.keySet()); }

    /** /random reset <id> */
    public synchronized void reset(ResourceId id) { sequences.put(id, create(id)); }

    /**
     * 바닐라 DirtyMarkingRandomSource: 뽑으면 dirty. 여러 region 이 같은 시퀀스를 함께 뽑을 수 있어 잠그고,
     * dirty 는 상태를 바꾼 뒤 잠금 안에서 세운다(저장이 옛 상태만 뜨고 표시를 지우지 않게).
     */
    private final class Sequence implements NoiseRandom {
        private final XoroshiroRandomSource source;

        private Sequence(XoroshiroRandomSource source) { this.source = source; }

        synchronized long[] state() { return source.state(); }

        @Override public synchronized int nextInt() { int v = source.nextInt(); dirty = true; return v; }

        @Override public synchronized int nextInt(int bound) { int v = source.nextInt(bound); dirty = true; return v; }

        @Override public synchronized long nextLong() { long v = source.nextLong(); dirty = true; return v; }

        @Override public synchronized float nextFloat() { float v = source.nextFloat(); dirty = true; return v; }

        @Override public synchronized double nextDouble() { double v = source.nextDouble(); dirty = true; return v; }

        @Override public synchronized boolean nextBoolean() { boolean v = source.nextBoolean(); dirty = true; return v; }

        @Override public synchronized void consumeCount(int count) {
            source.consumeCount(count);
            if (count > 0) dirty = true;
        }

        @Override public synchronized PositionalRandom forkPositional() {
            PositionalRandom f = source.forkPositional();
            dirty = true;
            return f;
        }
    }
}
