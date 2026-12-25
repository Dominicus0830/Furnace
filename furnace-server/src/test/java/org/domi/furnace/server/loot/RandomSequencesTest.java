// 전리품 난수 순서 저장(바닐라 RandomSequences = data/random_sequences.dat): 뽑았을 때만 쓰고, 다시 열면 끊긴 자리부터 이어진다.
package org.domi.furnace.server.loot;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RandomSequencesTest {

    private static final ResourceId SHEEP = ResourceId.parse("minecraft:entities/sheep");
    private static final ResourceId CHEST = ResourceId.parse("minecraft:chests/simple_dungeon");

    private static Path file(Path world) { return world.resolve("data").resolve("random_sequences.dat"); }

    private static NbtCompound read(Path world) throws Exception {
        try (var in = Files.newInputStream(file(world))) {
            return NbtIo.readGzip(in);
        }
    }

    @Test
    void newWorldGetsAnEmptyFileAndLaterWritesNeedADraw(@TempDir Path world) throws Exception {
        RandomSequences s = RandomSequences.open(42L, world);
        s.saveIfDirty();
        assertTrue(Files.exists(file(world)), "새 월드(1.21.3 은 빈 파일을 쓴다)");
        Files.delete(file(world));   // 다음 저장이 다시 쓰는지 본다
        s.get(SHEEP);
        s.reset(CHEST);
        s.setSeedDefaults(3, false, true);
        s.clear();
        s.saveIfDirty();
        assertFalse(Files.exists(file(world)), "만들기·reset·clear 만으로는 dirty 가 아니다");
        s.get(SHEEP).nextInt(5);
        s.saveIfDirty();
        assertTrue(Files.exists(file(world)));
    }

    @Test
    void savedShape(@TempDir Path world) throws Exception {
        RandomSequences s = RandomSequences.open(42L, world);
        s.get(SHEEP).nextLong();
        s.saveIfDirty();
        NbtCompound root = read(world);
        assertEquals(GameVersion.DATA_VERSION, root.getInt("DataVersion"));
        NbtCompound data = root.getCompound("data");
        assertEquals(Integer.valueOf(0), data.tags().get("salt"));
        assertEquals(Byte.valueOf((byte) 1), data.tags().get("include_world_seed"));
        assertEquals(Byte.valueOf((byte) 1), data.tags().get("include_sequence_id"));
        assertEquals(2, data.getCompound("sequences").getCompound("minecraft:entities/sheep").getLongArray("source").length);
    }

    @Test
    void continuesAfterReopen(@TempDir Path world) {
        RandomSequences straight = new RandomSequences(42L);
        RandomSequences first = RandomSequences.open(42L, world);
        for (ResourceId id : new ResourceId[] {SHEEP, CHEST}) {
            NoiseRandom a = straight.get(id), b = first.get(id);
            for (int i = 0; i < 7; i++) assertEquals(a.nextInt(100), b.nextInt(100));
        }
        first.saveIfDirty();
        RandomSequences again = RandomSequences.open(42L, world);
        assertEquals(2, again.ids().size());
        for (ResourceId id : new ResourceId[] {SHEEP, CHEST}) {
            NoiseRandom a = straight.get(id), b = again.get(id);
            for (int i = 0; i < 7; i++) assertEquals(a.nextLong(), b.nextLong(), id.toString());
        }
    }

    @Test
    void keepsSeedDefaults(@TempDir Path world) {
        RandomSequences s = RandomSequences.open(42L, world);
        s.setSeedDefaults(9, false, false);
        s.get(SHEEP).nextBoolean();
        s.saveIfDirty();
        RandomSequences fresh = new RandomSequences(42L);
        fresh.setSeedDefaults(9, false, false);
        NoiseRandom expected = fresh.get(CHEST);
        assertEquals(expected.nextLong(), RandomSequences.open(42L, world).get(CHEST).nextLong(), "다시 연 뒤 만드는 시퀀스도 저장한 기본 규칙을 쓴다");
    }

    @Test
    void skipsBrokenEntry(@TempDir Path world) throws Exception {
        NbtCompound good = new NbtCompound();
        good.putLongArray("source", new long[] {1L, 2L});
        NbtCompound bad = new NbtCompound();
        bad.putLongArray("source", new long[] {1L});
        NbtCompound all = new NbtCompound();
        all.putCompound(SHEEP.toString(), good);
        all.putCompound(CHEST.toString(), bad);
        NbtCompound data = new NbtCompound();
        data.putCompound("sequences", all);
        NbtCompound root = new NbtCompound();
        root.putCompound("data", data);
        root.putInt("DataVersion", GameVersion.DATA_VERSION);
        Files.createDirectories(file(world).getParent());
        try (var os = Files.newOutputStream(file(world))) {
            NbtIo.writeGzip(os, root, "");
        }
        RandomSequences s = RandomSequences.open(42L, world);
        assertEquals(java.util.List.of(SHEEP), s.ids());
    }
}
