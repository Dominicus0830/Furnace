// 옛 판 데이터 올림(M6): 올려 읽는 것과, 못 올릴 때 원본을 덮거나 새로 생성하지 않는 것.
package org.domi.furnace.server.datafix;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.DataUpgradeException;
import org.domi.furnace.server.world.anvil.OlderDataVersionException;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.domi.furnace.server.world.storage.LevelStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataUpgradeTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final int V1_20_4 = 3700;

    @AfterEach
    void restore() {
        DataUpgradeLoader.replaceForTest(null);
    }

    /** 늘 실패하는 변환기 — 변환기 버그를 흉내 낸다. */
    private static void breakConverter() {
        DataUpgradeLoader.replaceForTest(new DataUpgrade.Converter() {
            @Override
            public NbtCompound convert(DataUpgrade.Kind kind, NbtCompound data, int from, int to) {
                data.tags().clear();   // 반쯤 고친 채 죽는 것까지
                throw new IllegalStateException("broken converter");
            }

            @Override
            public JsonObject convert(DataUpgrade.Kind kind, JsonObject data, int from, int to) {
                throw new IllegalStateException("broken converter");
            }
        });
    }

    @Test
    void furnaceTimersFrom1213KeepTheirValues() {
        NbtCompound be = new NbtCompound();
        be.putString("id", "minecraft:furnace");
        be.putShort("BurnTime", (short) 1500);
        be.putShort("CookTime", (short) 100);
        be.putShort("CookTimeTotal", (short) 200);
        NbtList entities = new NbtList(NbtIo.TAG_COMPOUND);
        entities.add(be);
        NbtCompound root = new NbtCompound();
        root.putInt("DataVersion", 4082);
        root.putString("Status", "minecraft:full");
        root.putList("block_entities", entities);
        NbtCompound out = (NbtCompound) DataUpgrade.upgrade(DataUpgrade.Kind.CHUNK, root, "test").getList("block_entities").get(0);
        assertEquals(1500, out.getShort("lit_time_remaining"));
        assertEquals(100, out.getShort("cooking_time_spent"));
        assertEquals(200, out.getShort("cooking_total_time"));
    }

    private static NbtCompound oldSword() {
        NbtCompound enchant = new NbtCompound();
        enchant.putString("id", "minecraft:sharpness");
        enchant.putShort("lvl", (short) 3);
        NbtList enchants = new NbtList(NbtIo.TAG_COMPOUND);
        enchants.add(enchant);
        NbtCompound tag = new NbtCompound();
        tag.putInt("Damage", 5);
        tag.putList("Enchantments", enchants);
        NbtCompound item = new NbtCompound();
        item.putString("id", "minecraft:diamond_sword");
        item.putByte("Count", (byte) 1);
        item.putCompound("tag", tag);
        return item;
    }

    private static void assertUpgradedSword(NbtCompound item) {
        assertFalse(item.contains("tag"), "옛 tag 가 남았다: " + item.tags());
        assertEquals(1, item.getInt("count"));
        NbtCompound components = item.getCompound("components");
        assertEquals(5, components.getInt("minecraft:damage"));
        assertEquals(3, components.getCompound("minecraft:enchantments").getCompound("levels").getInt("minecraft:sharpness"));
    }

    @Test
    void converterComesFromItsOwnJar() {
        DataUpgrade.Converter c = DataUpgradeLoader.converter();
        assertNotNull(c, String.valueOf(DataUpgradeLoader.failure()));
        assertEquals("furnace-datafix", c.getClass().getClassLoader().getName());
    }

    @Test
    void oldPlayerData_isUpgradedAndFileKept(@TempDir Path world) throws Exception {
        UUID id = UUID.randomUUID();
        PlayerData.save(world, id, 100, 64, 0, 0f, 0f, true, new ItemStack[46]);
        Path dat = world.resolve("playerdata").resolve(id + ".dat");
        NbtCompound root;
        try (var in = Files.newInputStream(dat)) { root = NbtIo.readGzip(in); }
        NbtCompound sword = oldSword();
        sword.putByte("Slot", (byte) 0);
        NbtList inventory = new NbtList(NbtIo.TAG_COMPOUND);
        inventory.add(sword);
        root.putList("Inventory", inventory);
        root.putInt("DataVersion", V1_20_4);
        try (var out = Files.newOutputStream(dat)) { NbtIo.writeGzip(out, root, ""); }
        byte[] before = Files.readAllBytes(dat);

        PlayerData.Snapshot snapshot = PlayerData.load(world, id);
        assertUpgradedSword((NbtCompound) snapshot.root().getList("Inventory").get(0));
        assertEquals(DataUpgrade.CURRENT, snapshot.root().getInt("DataVersion"));
        assertArrayEquals(before, Files.readAllBytes(dat), "읽기만으로는 파일을 바꾸지 않는다");

        breakConverter();
        assertThrows(DataUpgradeException.class, () -> PlayerData.load(world, id));
        assertArrayEquals(before, Files.readAllBytes(dat));
        assertFalse(Files.exists(dat.resolveSibling(id + ".dat.corrupt")), "깨진 파일로 다루지 않는다");
    }

    @Test
    void oldEntities_areUpgraded(@TempDir Path dir) throws Exception {
        NbtCompound entity = new NbtCompound();
        entity.putString("id", "minecraft:item");
        entity.putCompound("Item", oldSword());
        NbtList entities = new NbtList(NbtIo.TAG_COMPOUND);
        entities.add(entity);
        NbtCompound root = new NbtCompound();
        root.putInt("DataVersion", V1_20_4);
        root.putIntArray("Position", new int[] {0, 0});
        root.putList("Entities", entities);
        RegionFileStore chunks = new RegionFileStore(dir);
        RegionFileStore es = new RegionFileStore(dir.resolve("entities-store"));
        try {
            es.writeChunk(0, 0, NbtIo.toBytes(root, ""));
            AnvilWorldSource src = new AnvilWorldSource(dir, chunks, new AnvilChunkCodec(REG, 0), new SuperflatWorldSource(REG, 0));
            src.entityStore(es);
            NbtCompound read = src.readEntities(0, 0);
            assertUpgradedSword(((NbtCompound) read.getList("Entities").get(0)).getCompound("Item"));

            byte[] before = es.readChunk(0, 0);
            breakConverter();
            assertThrows(DataUpgradeException.class, () -> src.readEntities(0, 0));
            assertThrows(DataUpgradeException.class, () -> src.appendEntities(0, 0, java.util.List.of(new NbtCompound())));
            assertArrayEquals(before, es.readChunk(0, 0), "덧붙이기가 옛 묶음을 덮지 않는다");
        } finally {
            es.closeAll();
            chunks.closeAll();
        }
    }

    // ---- 청크 ----

    /** 평지 청크에 표식 블록(0, 10, 0 에 다이아몬드 블록)을 놓고 {@code version} 판으로 적어 저장한 바이트. */
    private static byte[] writeChunk(Path dir, int version, java.util.function.Consumer<NbtCompound> edit) throws Exception {
        AnvilChunkCodec codec = new AnvilChunkCodec(REG, 0);
        ChunkColumn col = new SuperflatWorldSource(REG, 0).generate(0, 0);
        col.setBlock(0, 10, 0, REG.defaultStateId("minecraft:diamond_block"));
        NbtCompound root = codec.toNbt(col, 0, 0);
        root.putInt("DataVersion", version);
        edit.accept(root);
        byte[] bytes = NbtIo.toBytes(root, "");
        RegionFileStore store = new RegionFileStore(dir);
        store.writeChunk(0, 0, bytes);
        store.closeAll();
        return bytes;
    }

    /** 월드를 올려 청크 (0,0) 을 두 번 부르고, 실패면 둘 다 {@code expected} 인지, 파일이 그대로인지 본다. */
    private static void assertRefused(Path dir, byte[] bytes, Class<? extends Throwable> expected) throws Exception {
        RegionFileStore store = new RegionFileStore(dir);
        AnvilWorldSource src = new AnvilWorldSource(dir, store, new AnvilChunkCodec(REG, 0), new SuperflatWorldSource(REG, 0));
        var io = Executors.newFixedThreadPool(2);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        World w = new World(src, new ChunkWorkerPool(1), sched, 1, 16, 5, 5, REG.directBits(), 7, io);
        try {
            for (int i = 0; i < 2; i++) {
                CompletableFuture<CompletableFuture<ChunkColumn>> f = new CompletableFuture<>();
                RegionPos rp = new RegionPos(0, 0);
                sched.region(rp).execute(() -> f.complete(w.regionAt(rp).loadChunk(new ChunkPos(0, 0)))).get();
                var failed = assertThrows(java.util.concurrent.ExecutionException.class, () -> f.get().get(30, TimeUnit.SECONDS));
                Throwable t = failed.getCause();
                while (t != null && !expected.isInstance(t)) t = t.getCause();
                assertNotNull(t, "거부 사유: " + failed.getCause());
            }
            assertFalse(w.isChunkLoaded(0, 0));
            assertThrows(expected, () -> src.generate(0, 0));
            w.flushAll();
            assertArrayEquals(bytes, store.readChunk(0, 0), "디스크의 옛 청크는 그대로");
            assertFalse(Files.exists(dir.resolve("region_corrupt")), "깨진 청크로 다루지 않는다");
        } finally {
            io.shutdown();
            sched.close();
            store.closeAll();
        }
    }

    @Test
    void oldChunk_isUpgradedNotRegenerated(@TempDir Path dir) throws Exception {
        byte[] bytes = writeChunk(dir, V1_20_4, root -> {});
        RegionFileStore store = new RegionFileStore(dir);
        try {
            AnvilWorldSource src = new AnvilWorldSource(dir, store, new AnvilChunkCodec(REG, 0), new SuperflatWorldSource(REG, 0));
            ChunkColumn col = src.generate(0, 0);
            assertEquals("minecraft:diamond_block", REG.nameOf(col.getBlock(0, 10, 0)));
            assertFalse(col.dirty(), "올려 읽은 것만으로는 다시 쓰지 않는다");
            assertArrayEquals(bytes, store.readChunk(0, 0));
        } finally {
            store.closeAll();
        }
    }

    @Test
    void failedUpgrade_chunkIsNeverRegeneratedOrOverwritten(@TempDir Path dir) throws Exception {
        byte[] bytes = writeChunk(dir, V1_20_4, root -> {});
        breakConverter();
        assertRefused(dir, bytes, DataUpgradeException.class);
    }

    @Test
    void unreadableUpgradedChunk_isNotTreatedAsCorrupt(@TempDir Path dir) throws Exception {
        byte[] bytes = writeChunk(dir, V1_20_4, root -> {
            NbtCompound section = (NbtCompound) root.getList("sections").get(0);
            NbtCompound states = new NbtCompound();
            NbtList palette = new NbtList(NbtIo.TAG_COMPOUND);
            for (String name : new String[] {"minecraft:stone", "minecraft:dirt"}) {
                NbtCompound entry = new NbtCompound();
                entry.putString("Name", name);
                palette.add(entry);
            }
            states.putList("palette", palette);
            long[] data = new long[256];
            java.util.Arrays.fill(data, -1L);   // 팔레트 범위 밖
            states.putLongArray("data", data);
            section.putCompound("block_states", states);
        });
        assertRefused(dir, bytes, DataUpgradeException.class);
    }

    @Test
    void halfRetrogenChunk_isRefused(@TempDir Path dir) throws Exception {
        byte[] bytes = writeChunk(dir, 2975, root -> {   // 1.18.2
            NbtCompound retrogen = new NbtCompound();
            retrogen.putString("target_status", "minecraft:full");
            root.putCompound("below_zero_retrogen", retrogen);
            root.putString("Status", "minecraft:empty");
        });
        assertRefused(dir, bytes, DataUpgradeException.class);
    }

    @Test
    void chunkFromBefore118_isRefused(@TempDir Path dir) throws Exception {
        byte[] bytes = writeChunk(dir, DataUpgrade.TERRAIN_FLOOR - 1, root -> {});
        assertRefused(dir, bytes, OlderDataVersionException.class);
    }

    // ---- level.dat ----

    @Test
    void oldLevelDat_isUpgradedAndKept(@TempDir Path dir) throws Exception {
        NbtCompound data = new NbtCompound();
        data.putInt("DataVersion", V1_20_4);
        data.putString("LevelName", "old");
        NbtList inventory = new NbtList(NbtIo.TAG_COMPOUND);
        inventory.add(oldSword());
        NbtCompound player = new NbtCompound();
        player.putInt("DataVersion", V1_20_4);
        player.putList("Inventory", inventory);
        data.putCompound("Player", player);
        NbtCompound root = new NbtCompound();
        root.putCompound("Data", data);
        Path file = dir.resolve("level.dat");
        try (var out = Files.newOutputStream(file)) { NbtIo.writeGzip(out, root, ""); }
        byte[] before = Files.readAllBytes(file);
        try (LevelStorage storage = LevelStorage.open(dir)) {
            assertNotNull(storage.loadLevelData());
            assertArrayEquals(before, Files.readAllBytes(file));
            breakConverter();
            assertThrows(LevelStorage.IncompatibleWorldException.class, storage::loadLevelData);
        }
        assertArrayEquals(before, Files.readAllBytes(file));
        assertFalse(Files.exists(dir.resolve("level.dat_old")), "깨진 파일로 다뤄 level.dat_old 로 되돌리지 않는다");
    }

    // ---- JSON ----

    /** 원본 DataConverter 는 영웅 UUID 를 습격 번호로 골라 읽었다(vendor patch). 목록이 없는 지도도 함께 본다. */
    @Test
    void oldRaidsAndSparseMap_areUpgraded() {
        NbtList raids = new NbtList((byte) 10);
        for (long raid = 0; raid < 2; raid++) {
            NbtList heroes = new NbtList((byte) 10);
            for (long hero = 0; hero < 2 - raid; hero++) {
                NbtCompound uuid = new NbtCompound();
                uuid.putLong("UUIDMost", raid * 10 + hero);
                uuid.putLong("UUIDLeast", 7);
                heroes.add(uuid);
            }
            NbtCompound r = new NbtCompound();
            r.putList("HeroesOfTheVillage", heroes);
            raids.add(r);
        }
        NbtCompound data = new NbtCompound();
        data.putList("Raids", raids);
        NbtCompound root = new NbtCompound();
        root.putCompound("data", data);
        NbtCompound out = DataUpgrade.upgrade(DataUpgrade.Kind.RAIDS, root, "raids");
        NbtList outRaids = (NbtList) out.getCompound("data").tags().get("Raids");
        NbtList first = (NbtList) ((NbtCompound) outRaids.items().get(0)).tags().get("HeroesOfTheVillage");
        assertArrayEquals(new int[] {0, 1, 0, 7}, (int[]) first.items().get(1));

        NbtCompound map = new NbtCompound();
        map.putCompound("data", new NbtCompound());
        assertEquals(DataUpgrade.CURRENT, DataUpgrade.upgrade(DataUpgrade.Kind.MAP_DATA, map, "map_0").tags().get("DataVersion"));
    }

    @Test
    void oldStats_areUpgraded() {
        JsonObject old = JsonParser.parseString("{\"stats\":{\"minecraft:custom\":{\"minecraft:jump\":7}}}").getAsJsonObject();
        JsonObject upgraded = DataUpgrade.upgrade(DataUpgrade.Kind.STATS, old, 1976, "test");
        assertEquals(7, upgraded.getAsJsonObject("stats").getAsJsonObject("minecraft:custom").get("minecraft:jump").getAsInt());
        assertEquals(DataUpgrade.CURRENT, upgraded.get("DataVersion").getAsInt());
    }
}
