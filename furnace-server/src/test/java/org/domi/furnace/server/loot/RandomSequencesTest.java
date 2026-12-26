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
    void writesOnlyAfterADraw(@TempDir Path world) {
        RandomSequences s = RandomSequences.open(42L, world);
        s.saveIfDirty();
        assertFalse(Files.exists(file(world)), "새 월드(바닐라는 파일을 만들지 않는다)");
        s.get(SHEEP);
        s.saveIfDirty();
        assertFalse(Files.exists(file(world)), "만들기만으로는 dirty 가 아니다");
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
        assertEquals(java.util.Set.of("minecraft:entities/sheep"), data.tags().keySet(), "1.20.1 은 이름이 바로 data 아래에 있다");
        assertEquals(2, data.getCompound("minecraft:entities/sheep").getLongArray("source").length);
    }

    /** 시드 1234 바닐라 1.20.1 서버가 blocks/comparator 를 쓰고 저장한 값. */
    @Test
    void sequenceMatchesVanillaServer(@TempDir Path world) throws Exception {
        ResourceId id = ResourceId.parse("minecraft:blocks/comparator");
        RandomSequences s = RandomSequences.open(1234L, world);
        s.get(id);              // 이 전리품 표는 난수를 뽑지 않아 처음 상태가 그대로 저장된다
        s.get(SHEEP).nextInt();   // 저장하게 만든다
        s.saveIfDirty();
        assertArrayEquals(new long[] {-8658445696450841706L, -4221657205721961322L}, read(world).getCompound("data").getCompound(id.toString()).getLongArray("source"));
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
    void skipsBrokenEntry(@TempDir Path world) throws Exception {
        NbtCompound good = new NbtCompound();
        good.putLongArray("source", new long[] {1L, 2L});
        NbtCompound bad = new NbtCompound();
        bad.putLongArray("source", new long[] {1L});
        NbtCompound data = new NbtCompound();
        data.putCompound(SHEEP.toString(), good);
        data.putCompound(CHEST.toString(), bad);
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
