// 기본 네더·엔드·데이터 팩 차원의 폴더를 Paper(CraftBukkit) 배치로 둔다: <level>_nether/DIM-1, <level>_the_end/DIM1,
// <level>_<이름공간>_<경로>/dimensions/<이름공간>/<경로>. 바닐라와 옛 Furnace 는 같은 폴더를 <level>/ 아래에 두므로 기동 때 옮긴다.
// 옮기기는 이름 바꾸기 한 번이다(복사하지 않는다 — 중간에 꺼져도 청크는 두 자리 중 한 곳에 온전히 있다). 못 옮기면(다른 디스크, 열린 파일)
// 이번 실행은 옛 자리를 그대로 쓰고 다음 기동 때 다시 해 본다. 두 자리에 다 청크가 있으면 안 쓰는 쪽을 지우지 않고 .replaced-<시각> 폴더로 치운다.
package org.domi.furnace.server.world.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.domi.furnace.api.world.WorldCreator;
import org.domi.furnace.api.world.WorldEnvironment;
import org.domi.furnace.api.world.WorldGenerator;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BukkitWorldImport {

    private static final Logger log = LoggerFactory.getLogger(BukkitWorldImport.class);
    /** 옛 Furnace 가 Paper 폴더를 복사하다 중단되면 남기던 임시 폴더 접미사 — 있으면 지운다. */
    static final String TMP_SUFFIX = ".furnace-import";
    /** 안 쓰는 옛 폴더를 치우지 못했을 때 그 안에 두는 표시. 있으면 다음 기동도 그 폴더를 보지 않는다. */
    static final String IGNORED = "furnace-not-used.txt";

    /** Bukkit 월드 폴더 접미사와 그 안의 바닐라 차원 폴더. */
    enum Dim {
        NETHER("_nether", "DIM-1", "minecraft:the_nether"),
        END("_the_end", "DIM1", "minecraft:the_end");

        final String worldSuffix;
        final String folder;
        final String levelKey;

        Dim(String worldSuffix, String folder, String levelKey) {
            this.worldSuffix = worldSuffix;
            this.folder = folder;
            this.levelKey = levelKey;
        }
    }

    /**
     * NONE: 이미 Paper 배치이거나 새 차원. IMPORTED: Paper 가 쓰던 폴더를 그 자리에서 이어 쓴다(규칙·시간 등도 가져온다).
     * MOVED: 주 월드 폴더 안에서 옮겨 왔다. KEPT: 옮기지 못해 주 월드 폴더 안의 것을 쓴다.
     */
    public enum Outcome { NONE, IMPORTED, MOVED, KEPT }

    /** 차원 하나를 둘 자리. root 아래 DIM-1·DIM1·dimensions/… 에 청크가 있다(KEPT 면 주 월드 폴더). */
    public record Placement(Path root, Outcome outcome) {}

    /** 차원별 결과. dragonFightImported 는 엔드에서 level.dat DragonFight 를 가져왔는지. */
    public record Result(Placement netherAt, Placement endAt, boolean dragonFightImported) {
        public Outcome nether() { return netherAt.outcome(); }

        public Outcome end() { return endAt.outcome(); }

        public boolean anyImported() { return nether() == Outcome.IMPORTED || end() == Outcome.IMPORTED; }

        /** 그 기본 차원의 월드 폴더. */
        public Path root(String levelKey) {
            if (levelKey.equals(Dim.NETHER.levelKey)) return netherAt.root();
            if (levelKey.equals(Dim.END.levelKey)) return endAt.root();
            throw new IllegalArgumentException(levelKey);
        }
    }

    private BukkitWorldImport() {}

    /** 이 level.dat 을 Furnace 가 연 적이 있는가(ServerBrands). 브랜드를 더하기 전에 물을 것. */
    public static boolean usedByFurnace(LevelData levelData, String currentBrand) {
        return levelData.serverBrands.contains("Furnace") || levelData.serverBrands.contains(currentBrand);
    }

    /**
     * @param universe    월드 컨테이너(--universe)
     * @param levelName   level-name(또는 --world)
     * @param worldDir    universe/levelName — 잠근 월드 폴더
     * @param levelData   이미 읽은(또는 새로 만든) level.dat — Paper 폴더를 이어 쓰면 갈라진 상태·DragonFight 를 채운다
     * @param usedByFurnace {@link #usedByFurnace} — 두 자리에 다 청크가 있을 때 어느 쪽이 쓰던 것인지 가른다
     */
    public static Result run(Path universe, String levelName, Path worldDir, LevelData levelData, boolean usedByFurnace) throws IOException {
        Placement nether = place(universe.resolve(levelName + Dim.NETHER.worldSuffix), worldDir, Dim.NETHER.folder, Dim.NETHER.levelKey, levelData, usedByFurnace);
        Placement end = place(universe.resolve(levelName + Dim.END.worldSuffix), worldDir, Dim.END.folder, Dim.END.levelKey, levelData, usedByFurnace);
        boolean fight = false;
        if (end.outcome() == Outcome.IMPORTED) {
            // CraftBukkit 은 엔드 월드의 PrimaryLevelData(<level>_the_end/level.dat)에 드래곤 전투를 저장한다.
            // 주 level.dat 의 DragonFight 는 기본값이라 그대로 두면 드래곤·관문 상태를 잃는다.
            Path dat = end.root().resolve(LevelStorage.LEVEL_DAT);
            NbtCompound df = readDragonFight(dat);
            if (df != null) {
                levelData.dragonFight = df;
                fight = true;
                log.info(Lang.t("import.dragon-fight", dat));
            }
        }
        return new Result(nether, end, fight);
    }

    /** 데이터 팩이 더한 차원: {@code <level>_<이름공간>_<경로>/dimensions/<이름공간>/<경로>}. */
    public static Placement runPack(Path universe, String levelName, Path worldDir, org.domi.furnace.server.world.DimensionType type, LevelData levelData,
                                    boolean usedByFurnace) throws IOException {
        Path bukkitWorld = universe.resolve(org.domi.furnace.server.world.PackDimensions.worldName(levelName, type.levelKey())).normalize();
        return place(bukkitWorld, worldDir, type.folder(), type.levelKey(), levelData, usedByFurnace);
    }

    private static Placement place(Path bukkitWorld, Path worldDir, String folder, String levelKey, LevelData levelData, boolean usedByFurnace) throws IOException {
        Path tmp = worldDir.resolve(folder + TMP_SUFFIX);
        if (Files.isDirectory(tmp, LinkOption.NOFOLLOW_LINKS)) {
            log.info(Lang.t("import.stale-temp", tmp));
            deleteTree(tmp);
        }
        Path old = worldDir.resolve(folder);
        if (oldFolderInUse(old, bukkitWorld.resolve(folder), usedByFurnace)) {
            return moveFromMainWorld(old, bukkitWorld, folder) ? new Placement(bukkitWorld, Outcome.MOVED) : new Placement(worldDir, Outcome.KEPT);
        }
        Path dat = bukkitWorld.resolve(LevelStorage.LEVEL_DAT);
        if (!Files.isRegularFile(dat)) return new Placement(bukkitWorld, Outcome.NONE);
        NbtCompound data = BukkitWorldReport.readData(dat);
        if (data != null && DimensionLevelDat.writtenByFurnace(data)) return new Placement(bukkitWorld, Outcome.NONE);
        log.info(Lang.t("import.in-place", bukkitWorld));
        // CraftBukkit 은 차원마다 level.dat 이 따로다: 주 월드와 다른 규칙·시간·날씨·스폰을 그 차원의 갈라진 상태로 가져온다
        NbtCompound state = data == null ? null : org.domi.furnace.server.world.DimensionState.ofLevelDat(data, levelData);
        if (state != null) {
            levelData.dimensionState.put(levelKey, state);
            log.info(Lang.t("import.dimension-state", dat, state.getCompound("GameRules").tags()));
        }
        return new Placement(bukkitWorld, Outcome.IMPORTED);
    }

    /** 주 월드 폴더 안의 옛 자리에 있는 것이 쓰던 데이터인가. 안 쓰는 것은 여기서 치운다. */
    private static boolean oldFolderInUse(Path old, Path dest, boolean usedByFurnace) throws IOException {
        if (!Files.exists(old, LinkOption.NOFOLLOW_LINKS)) return false;
        if (Files.isDirectory(old, LinkOption.NOFOLLOW_LINKS) && !containsFile(old)) {
            deleteTree(old);   // 파일이 없는 빈 폴더
            return false;
        }
        if (Files.exists(old.resolve(IGNORED))) return false;
        if (!hasChunks(old) && Files.isDirectory(dest) && containsFile(dest)) return false;   // 플러그인이 옛 경로에 쓴 파일 따위 — 그대로 둔다
        if (usedByFurnace || !hasChunks(dest)) return true;
        // Paper 에서 처음 넘어온 서버: Paper 는 자기 폴더만 쓰고 주 월드 폴더 안의 것은 옛 바닐라 시절 것이다
        Path world = dest;
        for (int i = old.getFileName().toString().startsWith("DIM") ? 1 : 3; i > 0; i--) world = world.getParent();
        Path aside = asideName(world);
        Path to = aside.resolve(world.relativize(dest).toString());
        try {
            Files.createDirectories(to.getParent());
            Files.move(old, to, StandardCopyOption.ATOMIC_MOVE);
            log.warn(Lang.t("import.unused-set-aside", dest, old, to));
        } catch (IOException e) {
            Files.writeString(old.resolve(IGNORED), dest.toAbsolutePath().normalize() + System.lineSeparator());
            log.warn(Lang.t("import.unused-left", dest, old));
        }
        return false;
    }

    /** 옛 자리의 차원 폴더를 Paper 자리로 이름만 바꿔 옮긴다. 못 옮기면 모두 되돌리고 false. */
    private static boolean moveFromMainWorld(Path old, Path bukkitWorld, String folder) {
        Path dest = bukkitWorld.resolve(folder), aside = null;
        for (Path p : new Path[] {old, bukkitWorld}) {
            if (Files.exists(p, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS)) {   // 운영자가 다른 디스크로 이어 둔 링크 등
                log.warn(Lang.t("import.move-link", p, old));
                return false;
            }
        }
        try {
            if (Files.exists(bukkitWorld, LinkOption.NOFOLLOW_LINKS) && containsFile(bukkitWorld)) {
                // 그 자리에 다른 월드가 있다(전에 복사해 온 Paper 원본, 옛 백업을 되돌린 뒤 등). 통째로 치운다 — level.dat 만 남으면 그 상태를 잘못 가져온다
                aside = asideName(bukkitWorld);
                Files.move(bukkitWorld, aside, StandardCopyOption.ATOMIC_MOVE);
            } else if (Files.exists(dest, LinkOption.NOFOLLOW_LINKS)) {
                deleteTree(dest);   // 파일이 없는 빈 폴더
            }
            Files.createDirectories(dest.getParent());
            Files.move(old, dest, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            log.warn(Lang.t("import.move-failed", old, dest), e);
            if (aside != null && Files.exists(aside)) {
                try {
                    if (Files.exists(bukkitWorld)) deleteTree(bukkitWorld);   // 방금 만든 빈 폴더뿐
                    Files.move(aside, bukkitWorld, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException e2) {
                    log.warn(Lang.t("import.aside-not-restored", aside, bukkitWorld), e2);
                }
            }
            return false;
        }
        log.info(Lang.t("import.moved", old, dest));
        if (aside != null) log.warn(Lang.t("import.replaced-set-aside", bukkitWorld, aside));
        return true;
    }

    /** 치워 둘 새 폴더 이름(없는 이름). */
    private static Path asideName(Path world) {
        String base = world.getFileName() + ".replaced-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path p = world.resolveSibling(base);
        for (int i = 2; Files.exists(p, LinkOption.NOFOLLOW_LINKS); i++) p = world.resolveSibling(base + "-" + i);
        return p;
    }

    /** 차원 폴더에 지역 파일이 하나라도 있는가. */
    private static boolean hasChunks(Path dim) throws IOException {
        for (String sub : new String[] {"region", "entities", "poi"}) {
            Path d = dim.resolve(sub);
            if (!Files.isDirectory(d)) continue;
            try (var ds = Files.newDirectoryStream(d, "*.mca")) {
                if (ds.iterator().hasNext()) return true;
            }
        }
        return false;
    }

    /** <level>_the_end/level.dat 의 Data.DragonFight. 없거나 읽지 못하면 null(경고만). */
    static NbtCompound readDragonFight(Path levelDat) {
        if (!Files.isRegularFile(levelDat)) return null;
        try (InputStream in = Files.newInputStream(levelDat)) {
            NbtCompound root = NbtIo.readGzip(in);
            if (!root.contains("Data")) return null;
            NbtCompound data = root.getCompound("Data");
            return data.contains("DragonFight") ? data.getCompound("DragonFight").copy() : null;
        } catch (IOException | RuntimeException e) {
            log.warn(Lang.t("import.dragon-fight-unreadable", levelDat), e);
            return null;
        }
    }

    /**
     * 월드 폴더의 폴더 배치로 본 환경(Bukkit·Furnace 공통): region/ 이 있으면 NORMAL, 없고 DIM-1/region 이 있으면 NETHER,
     * DIM1/region 이면 THE_END. 청크 폴더가 하나도 없으면 null.
     */
    public static WorldEnvironment layoutEnvironment(Path worldFolder) {
        if (Files.isDirectory(worldFolder.resolve("region"))) return WorldEnvironment.NORMAL;
        if (Files.isDirectory(worldFolder.resolve("DIM-1").resolve("region"))) return WorldEnvironment.NETHER;
        if (Files.isDirectory(worldFolder.resolve("DIM1").resolve("region"))) return WorldEnvironment.THE_END;
        return null;
    }

    /**
     * Furnace 설명서(furnace:world)가 없는 월드 폴더(Paper/Spigot/Multiverse 가 만든 것)를 올릴 때의 설명서를 폴더 배치와 level.dat 에서 추론한다.
     * 환경은 폴더 배치로, 생성기는 WorldGenSettings 의 그 차원 생성기(flat · noise large_biomes/amplified)로, 구조물은 generate_features 로 정한다.
     * 플러그인 생성기(ChunkGenerator)는 level.dat 에 남지 않으므로 알 수 없어 기본 생성기가 된다. 시드는 level.dat 의 것이 쓰이므로 비운다.
     *
     * @param data level.dat 의 Data compound(없으면 빈 compound)
     * @throws IllegalArgumentException 이름이 월드 이름 규칙에 안 맞거나 level.dat 생성기 설정을 읽지 못할 때(기본 생성기로 조용히 대신하지 않는다)
     */
    public static WorldCreator inferCreator(Path worldFolder, String name, NbtCompound data) {
        WorldEnvironment env = layoutEnvironment(worldFolder);
        if (env == null) env = WorldEnvironment.NORMAL;
        var b = WorldCreator.named(name).environment(env);
        b.build();   // 이름 규칙 위반은 여기서 IllegalArgumentException 으로 먼저 걸러낸다(부르는 쪽은 WorldCreator.isValidName 으로 미리 본다)
        try {
            NbtCompound wgs = data.contains("WorldGenSettings") ? data.getCompound("WorldGenSettings") : new NbtCompound();
            if (wgs.contains("generate_features")) b.generateStructures(wgs.getBoolean("generate_features"));
            String dimKey = switch (env) {
                case NORMAL -> "minecraft:overworld";
                case NETHER -> "minecraft:the_nether";
                case THE_END -> "minecraft:the_end";
                case CUSTOM -> throw new IllegalArgumentException("no such folder layout");   // layoutEnvironment 는 돌려주지 않는다
            };
            NbtCompound dims = wgs.contains("dimensions") ? wgs.getCompound("dimensions") : new NbtCompound();
            NbtCompound gen = dims.contains(dimKey) && dims.getCompound(dimKey).contains("generator")
                    ? dims.getCompound(dimKey).getCompound("generator") : null;
            if (gen != null) {
                String type = gen.getString("type");
                if (type.equals("minecraft:flat")) {
                    b.generator(WorldGenerator.FLAT);
                    NbtCompound s = gen.getCompound("settings");
                    if (!s.getString("biome").isEmpty()) b.flatBiome(s.getString("biome"));
                    List<WorldCreator.FlatLayer> layers = new ArrayList<>();
                    for (Object o : s.getList("layers").items()) {
                        // 바닐라는 높이 0 층을 허용한다(아무것도 안 깔림) — Furnace 는 1 이상만 받으므로 건너뛴다
                        if (o instanceof NbtCompound l && l.getInt("height") >= 1) {
                            layers.add(new WorldCreator.FlatLayer(l.getString("block"), l.getInt("height")));
                        }
                    }
                    b.flatLayers(layers);
                } else if (env == WorldEnvironment.NORMAL && type.equals("minecraft:noise")) {
                    String settings = gen.tags().get("settings") instanceof String id ? id : "";
                    if (settings.equals("minecraft:large_biomes") || settings.equals("large_biomes")) b.generator(WorldGenerator.LARGE_BIOMES);
                    else if (settings.equals("minecraft:amplified") || settings.equals("amplified")) b.generator(WorldGenerator.AMPLIFIED);
                }
            }
            return b.build();
        } catch (IllegalArgumentException e) {
            // 평지 설정을 읽지 못했는데 기본(노이즈) 생성기로 올리면 level.dat 에 설명서가 남아 지형이 영구히 섞인다 — 올리지 않는다.
            throw new IllegalArgumentException(name + " is not loaded because its level.dat generator settings cannot be read: " + e.getMessage(), e);
        }
    }

    /** 폴더 안(하위 포함)에 일반 파일이 하나라도 있는지. */
    static boolean containsFile(Path dir) throws IOException {
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) return true;   // 같은 이름의 파일·링크 — 건드리지 않는다
        try (Stream<Path> s = Files.walk(dir)) {
            return s.anyMatch(p -> !Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS));
        }
    }

    private static void deleteTree(Path root) throws IOException {
        List<Path> all = new ArrayList<>();
        try (Stream<Path> s = Files.walk(root)) {
            s.forEach(all::add);
        }
        for (int i = all.size() - 1; i >= 0; i--) Files.delete(all.get(i));
    }
}
