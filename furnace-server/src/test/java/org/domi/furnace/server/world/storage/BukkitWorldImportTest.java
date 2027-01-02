// 네더·엔드 폴더를 Paper 배치(<level>_nether/DIM-1, <level>_the_end/DIM1)로 두기: 주 월드 폴더 안에서 옮기기, Paper 폴더 이어 쓰기,
// 두 자리에 다 있을 때 아무것도 지우지 않기, 못 옮길 때 옛 자리 쓰기.
package org.domi.furnace.server.world.storage;

import static org.domi.furnace.server.world.storage.BukkitWorldImport.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BukkitWorldImportTest {

    @TempDir Path universe;
    Path main;

    @BeforeEach
    void main() { main = universe.resolve("world"); }

    private static LevelData newLevel() {
        return LevelData.create("world", 7L, true, false, GameMode.SURVIVAL, false, Difficulty.NORMAL, List.of("vanilla"), List.of());
    }

    private Path write(String path, String content) throws Exception {
        Path p = universe.resolve(path);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        return p;
    }

    private String read(String path) throws Exception { return Files.readString(universe.resolve(path)); }

    private void levelDat(String world, NbtCompound data) throws Exception {
        NbtCompound root = new NbtCompound();
        root.putCompound("Data", data);
        Files.createDirectories(universe.resolve(world));
        try (OutputStream out = Files.newOutputStream(universe.resolve(world).resolve("level.dat"))) {
            NbtIo.writeGzip(out, root, "");
        }
    }

    private static NbtCompound fight() {
        NbtCompound f = new NbtCompound();
        f.putBoolean("DragonKilled", true);
        NbtCompound data = new NbtCompound();
        data.putCompound("DragonFight", f);
        return data;
    }

    private BukkitWorldImport.Result run(LevelData level, boolean usedByFurnace) throws Exception {
        return BukkitWorldImport.run(universe, "world", main, level, usedByFurnace);
    }

    /** 치워 둔 폴더(<이름>.replaced-…). */
    private List<Path> aside(String world) throws Exception {
        try (var s = Files.list(universe)) {
            return s.filter(p -> p.getFileName().toString().startsWith(world + ".replaced-")).toList();
        }
    }

    @Test
    void movesDimensionsOutOfTheMainWorldOnce() throws Exception {
        write("world/region/r.0.0.mca", "overworld");
        write("world/DIM-1/region/r.0.0.mca", "nether");
        write("world/DIM-1/entities/r.0.0.mca", "nether-entities");
        write("world/DIM-1/data/raids.dat", "raids");
        write("world/DIM1/region/r.0.0.mca", "end");

        var r = run(newLevel(), true);

        assertEquals(MOVED, r.nether());
        assertEquals(MOVED, r.end());
        assertEquals(universe.resolve("world_nether"), r.root("minecraft:the_nether"));
        assertEquals("nether", read("world_nether/DIM-1/region/r.0.0.mca"));
        assertEquals("nether-entities", read("world_nether/DIM-1/entities/r.0.0.mca"));
        assertEquals("raids", read("world_nether/DIM-1/data/raids.dat"));
        assertEquals("end", read("world_the_end/DIM1/region/r.0.0.mca"));
        assertEquals("overworld", read("world/region/r.0.0.mca"));
        assertFalse(Files.exists(main.resolve("DIM-1")));

        r = run(newLevel(), true);
        assertEquals(NONE, r.nether());
        assertEquals("nether", read("world_nether/DIM-1/region/r.0.0.mca"));
        assertTrue(aside("world_nether").isEmpty());
    }

    @Test
    void newWorldUsesPaperFolders() throws Exception {
        Files.createDirectories(main.resolve("DIM-1/data"));   // 파일 없는 폴더(아무도 안 간 네더)

        var r = run(newLevel(), true);

        assertEquals(NONE, r.nether());
        assertEquals(universe.resolve("world_the_end"), r.root("minecraft:the_end"));
        assertFalse(Files.exists(main.resolve("DIM-1")));
    }

    @Test
    void paperFoldersAreUsedInPlaceWithTheirState() throws Exception {
        write("world_nether/DIM-1/region/r.0.0.mca", "nether");
        write("world_the_end/DIM1/region/r.0.0.mca", "end");
        NbtCompound nether = new NbtCompound();
        nether.putBoolean("raining", true);
        levelDat("world_nether", nether);
        levelDat("world_the_end", fight());
        LevelData level = newLevel();

        var r = run(level, false);

        assertEquals(IMPORTED, r.nether());
        assertEquals(IMPORTED, r.end());
        assertTrue(r.dragonFightImported());
        assertTrue(level.dragonFightData().getBoolean("DragonKilled"));
        assertTrue(level.dimensionState.get("minecraft:the_nether").getBoolean("raining"));
        assertEquals("nether", read("world_nether/DIM-1/region/r.0.0.mca"));
        assertFalse(Files.exists(main.resolve("DIM-1")), "복사하지 않는다");
    }

    /** 옛 Furnace 가 Paper 폴더를 복사해 쓰던 서버: 쓰던 것은 주 월드 폴더 안의 것이고 Paper 원본은 옛것이다. */
    @Test
    void furnaceCopyWinsAndTheOldPaperFolderIsSetAside() throws Exception {
        write("world/DIM1/region/r.0.0.mca", "played-on-furnace");
        write("world_the_end/DIM1/region/r.0.0.mca", "old-paper");
        levelDat("world_the_end", fight());
        LevelData level = newLevel();

        var r = run(level, true);

        assertEquals(MOVED, r.end());
        assertFalse(r.dragonFightImported(), "치운 폴더의 옛 드래곤 상태를 가져오지 않는다");
        assertNull(level.dragonFight);
        assertEquals("played-on-furnace", read("world_the_end/DIM1/region/r.0.0.mca"));
        assertFalse(Files.exists(universe.resolve("world_the_end/level.dat")));
        var aside = aside("world_the_end");
        assertEquals(1, aside.size());
        assertEquals("old-paper", Files.readString(aside.get(0).resolve("DIM1/region/r.0.0.mca")));
        assertTrue(Files.exists(aside.get(0).resolve("level.dat")));
    }

    /** Paper 에서 처음 넘어왔는데 바닐라 시절 폴더가 남아 있으면 Paper 것이 쓰던 것이다. 다음 기동에도 뒤집히지 않는다. */
    @Test
    void firstRunAfterPaperKeepsPaperFolder() throws Exception {
        write("world/DIM-1/region/r.0.0.mca", "vanilla-leftover");
        write("world_nether/DIM-1/region/r.0.0.mca", "paper");
        levelDat("world_nether", new NbtCompound());

        assertEquals(IMPORTED, run(newLevel(), false).nether());
        assertEquals("paper", read("world_nether/DIM-1/region/r.0.0.mca"));
        assertEquals("vanilla-leftover", Files.readString(aside("world_nether").get(0).resolve("DIM-1/region/r.0.0.mca")));
        run(newLevel(), true);
        assertEquals("paper", read("world_nether/DIM-1/region/r.0.0.mca"));
    }

    @Test
    void strayFileInTheOldPlaceDoesNotReplaceTheNether() throws Exception {
        write("world_nether/DIM-1/region/r.0.0.mca", "nether");
        write("world/DIM-1/some-plugin.yml", "x");

        assertEquals(universe.resolve("world_nether"), run(newLevel(), true).root("minecraft:the_nether"));
        assertEquals("nether", read("world_nether/DIM-1/region/r.0.0.mca"));
        assertTrue(Files.exists(main.resolve("DIM-1/some-plugin.yml")));
        assertTrue(aside("world_nether").isEmpty());
    }

    /** 운영자가 네더를 다른 디스크로 이어 둔 서버는 옮기지 않고 그대로 쓴다. */
    @Test
    void linkedDimensionStaysWhereItIs() throws Exception {
        write("ssd/region/r.0.0.mca", "nether");
        Files.createDirectories(main);
        try {
            Files.createSymbolicLink(main.resolve("DIM-1"), Path.of("../ssd"));
        } catch (java.io.IOException | UnsupportedOperationException e) {
            org.junit.jupiter.api.Assumptions.abort("no symbolic links here");
        }

        var r = run(newLevel(), true);

        assertEquals(KEPT, r.nether());
        assertEquals(main, r.root("minecraft:the_nether"));
        assertEquals("nether", read("world/DIM-1/region/r.0.0.mca"));
        assertFalse(Files.exists(universe.resolve("world_nether")));
    }

    /** 옮기기가 실패하면 치운 폴더까지 되돌리고 옛 자리를 쓴다(그 자리에 링크가 있으면 손대지 않는다). */
    @Test
    void linkedTargetIsNotTouched() throws Exception {
        write("world/DIM-1/region/r.0.0.mca", "nether");
        Files.createDirectories(universe.resolve("disk"));
        try {
            Files.createSymbolicLink(universe.resolve("world_nether"), Path.of("disk"));
        } catch (java.io.IOException | UnsupportedOperationException e) {
            org.junit.jupiter.api.Assumptions.abort("no symbolic links here");
        }

        assertEquals(KEPT, run(newLevel(), true).nether());
        assertEquals("nether", read("world/DIM-1/region/r.0.0.mca"));
        assertTrue(Files.isSymbolicLink(universe.resolve("world_nether")));
    }

    @Test
    void leftoverTempFromAnOldInterruptedCopyIsDeleted() throws Exception {
        write("world/DIM-1" + BukkitWorldImport.TMP_SUFFIX + "/region/r.0.0.mca", "half");
        write("world_nether/DIM-1/region/r.0.0.mca", "nether");

        run(newLevel(), true);

        assertFalse(Files.exists(main.resolve("DIM-1" + BukkitWorldImport.TMP_SUFFIX)));
        assertEquals("nether", read("world_nether/DIM-1/region/r.0.0.mca"));
    }

    @Test
    void usesLevelNameForFolders() throws Exception {
        write("survival/DIM-1/region/r.0.0.mca", "n");
        write("world_nether/DIM-1/region/r.0.0.mca", "other");

        var r = BukkitWorldImport.run(universe, "survival", universe.resolve("survival"), newLevel(), true);

        assertEquals(MOVED, r.nether());
        assertEquals("n", read("survival_nether/DIM-1/region/r.0.0.mca"));
        assertEquals("other", read("world_nether/DIM-1/region/r.0.0.mca"));
    }

    /** 차원 폴더의 level.dat: 주 파일의 사본에 갈라진 값을 얹고, Furnace 가 안 읽는 Paper 값은 남기고, 다음 기동에 다시 가져오지 않는다. */
    @Test
    void dimensionLevelDatIsADerivedCopy() throws Exception {
        NbtCompound paper = new NbtCompound();
        paper.putDouble("BorderSize", 500.0);
        paper.putInt("DataVersion", 4440);
        NbtCompound pdc = new NbtCompound();
        pdc.putString("plugin:key", "nether-only");
        paper.putCompound("BukkitValues", pdc);
        levelDat("world_nether", paper);
        LevelData level = newLevel();
        assertEquals(IMPORTED, run(level, false).nether());
        NbtCompound rules = new NbtCompound();
        rules.putString("keepInventory", "true");
        NbtCompound state = new NbtCompound();
        state.putCompound("GameRules", rules);
        state.putLong("DayTime", 777L);
        level.dimensionState.put("minecraft:the_nether", state);

        for (int boot = 0; boot < 2; boot++) {   // 두 번째는 사본을 다시 읽고 쓴다
            try (var dat = DimensionLevelDat.open(universe.resolve("world_nether"), "world_nether", "minecraft:the_nether")) {
                assertThrows(DirectoryLock.LockException.class, () -> DimensionLevelDat.open(universe.resolve("world_nether"), "world_nether", "minecraft:the_nether"));
                if (boot == 0) assertEquals(500.0, dat.legacyBorder().size(), "옛 level.dat 의 보더는 차원의 world_border.dat 로 옮길 값");
                dat.save(level);
            }
            NbtCompound d = BukkitWorldReport.readData(universe.resolve("world_nether/level.dat"));
            assertEquals("world_nether", d.getString("LevelName"));
            assertEquals("true", d.getCompound("GameRules").getString("keepInventory"));
            assertEquals("false", d.getCompound("GameRules").getString("disableRaids"), "나머지는 주 월드 값");
            assertEquals(777L, d.getLong("DayTime"));
            assertFalse(d.contains("BorderSize"));
            assertFalse(d.contains("world_border"), "옮긴 보더는 level.dat 에 남기지 않는다");
            assertEquals("nether-only", d.getCompound("BukkitValues").getString("plugin:key"));
            assertTrue(d.contains("WorldGenSettings"), "월드를 직접 읽는 플러그인이 본다");
            assertFalse(d.contains("furnace:dimension_state"));
            assertEquals(NONE, run(newLevel(), true).nether(), "Furnace 가 쓴 사본은 가져오지 않는다");
        }
        assertFalse(BukkitWorldReport.hasBukkitTraces(universe, universe, "world"));
    }
}
