// 기본 네더·엔드·데이터 팩 차원 폴더의 level.dat. Paper 는 차원마다 level.dat 을 따로 두고, 월드 폴더를 직접 읽는 플러그인(BlueMap)도
// 폴더마다 하나를 바란다. Furnace 의 원본은 주 level.dat 이고 이 파일은 저장할 때마다 다시 쓰는 사본이다(그 차원의 갈라진 값을 얹는다).
// Paper 로 돌아가면 Paper 가 이 파일을 이어 쓰고 표시(furnace:derived)를 버리므로, 다시 Furnace 로 오면 그 값을 가져온다(BukkitWorldImport).
package org.domi.furnace.server.world.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.WorldBorder;

public final class DimensionLevelDat implements AutoCloseable {

    /** 사본 표시. 값은 Furnace 가 읽지 않아 그대로 지켜 두는 Paper 값. */
    static final String DERIVED = "furnace:derived";
    /** 이 차원 것이 따로 있으면 주 월드 값으로 덮지 않는다 — Paper 로 돌아갔을 때 그대로 남게. */
    private static final List<String> KEEP = List.of("BukkitValues");

    private final LevelStorage storage;
    private final String worldName;
    private final String levelKey;
    private final NbtCompound kept;
    private final WorldBorder.Settings legacyBorder;

    private DimensionLevelDat(LevelStorage storage, String worldName, String levelKey, NbtCompound kept, WorldBorder.Settings legacyBorder) {
        this.storage = storage;
        this.worldName = worldName;
        this.levelKey = levelKey;
        this.kept = kept;
        this.legacyBorder = legacyBorder;
    }

    /** 열 때 이 폴더의 level.dat 에 있던 옛 보더(Paper 가 차원마다 둔 것). 없으면 null. */
    public WorldBorder.Settings legacyBorder() { return legacyBorder; }

    public String levelKey() { return levelKey; }

    /** 폴더를 만들고 잠근다(Paper 도 차원 폴더마다 session.lock 을 쥔다). 잠겨 있으면 DirectoryLock.LockException. */
    public static DimensionLevelDat open(Path root, String worldName, String levelKey) throws IOException {
        LevelStorage storage = LevelStorage.open(root);
        Path dat = root.resolve(LevelStorage.LEVEL_DAT);
        NbtCompound data = Files.isRegularFile(dat) ? BukkitWorldReport.readData(dat) : null;
        NbtCompound kept = new NbtCompound();
        WorldBorder.Settings border = null;
        if (data != null) {
            NbtCompound from = writtenByFurnace(data) ? data.getCompound(DERIVED) : data;
            for (String k : KEEP) if (from.contains(k)) kept.put(k, from.tags().get(k));
            if (data.contains("world_border")) border = WorldBorder.Settings.read(data.getCompound("world_border"));
        }
        return new DimensionLevelDat(storage, worldName, levelKey, kept, border);
    }

    static boolean writtenByFurnace(NbtCompound data) { return data.contains(DERIVED); }

    /** 주 level.dat 을 저장한 뒤에 부른다(가져온 값이 주 파일에 남기 전에 원본을 덮지 않게). */
    public void save(LevelData main) throws IOException { storage.saveData(data(main)); }

    NbtCompound data(LevelData main) {
        NbtCompound d = main.toNbt(System.currentTimeMillis());
        NbtCompound state = main.dimensionState.get(levelKey);
        if (state != null) {
            for (var e : state.tags().entrySet()) {
                if (!e.getKey().equals("GameRules")) d.put(e.getKey(), e.getValue());
            }
            NbtCompound rules = d.getCompound("GameRules").copy();
            for (var e : state.getCompound("GameRules").tags().entrySet()) rules.put(e.getKey(), e.getValue());
            d.putCompound("GameRules", rules);
        }
        var difficulty = main.dimensionDifficulty.get(levelKey);
        if (difficulty != null) {
            d.put("Difficulty", (byte) difficulty.id());
            d.put("DifficultyLocked", (byte) 0);
        }
        Boolean hardcore = main.dimensionHardcore.get(levelKey);
        if (hardcore != null) d.putBoolean("hardcore", hardcore);
        d.tags().keySet().removeIf(k -> k.startsWith("furnace:"));   // 주 파일에만 뜻이 있는 칸
        d.putString("LevelName", worldName);   // CraftBukkit checkName
        for (var e : kept.tags().entrySet()) d.put(e.getKey(), e.getValue());
        d.putCompound(DERIVED, kept.copy());
        return d;
    }

    @Override
    public void close() throws IOException { storage.close(); }
}
