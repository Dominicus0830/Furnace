package net.minecraft.world.level.storage;

import java.nio.file.Path;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;

/**
 * 바닐라 월드 폴더 저장소(Mojang 이름, T-203). 손잡이({@link LevelStorageAccess})는 두 가지다(12-23, 설계 docs/compat/registries-and-storage-2026-12-23.md).
 * <ul>
 * <li>플러그인이 {@link #createAccess} 로 따로 연 폴더: Paper 와 똑같다 — 폴더를 만들고 session.lock 을 쥐며, level.dat 읽기·쓰기, 백업, 이름 바꾸기, 지우기가 그 폴더에 된다.</li>
 * <li>서버 월드의 것({@code MinecraftServer.storageSource}·{@code ServerLevel.convertable}, {@link #furnaceAccess}): 잠금은 서버가 쥐고 있어 여기에 두지 않는다.
 * 읽기(level.dat·요약·백업·플레이어 저장소)는 되고, level.dat 을 바꾸거나 폴더를 지우는 것은 거절한다 — level.dat 은 서버가 저장 때 쓴다(두 곳이 쓰면 서로 덮는다).</li>
 * </ul>
 */
class LevelStorageSource {

    /** Paper: 월드 컨테이너(레벨 폴더들의 부모). */
    public final Path baseDir;
    /** Paper: 백업 폴더(컨테이너/../backups). */
    private final Path backupDir;

    final com.mojang.datafixers.DataFixer fixerUpper;
    private final net.minecraft.world.level.validation.DirectoryValidator worldDirValidator;

    /** Paper 생성자: 컨테이너 폴더를 만든다. */
    public LevelStorageSource(Path savesDirectory, Path backupsDirectory, net.minecraft.world.level.validation.DirectoryValidator symlinkFinder,
                              com.mojang.datafixers.DataFixer dataFixer) {
        try {
            java.nio.file.Files.createDirectories(java.nio.file.Files.exists(savesDirectory) ? savesDirectory.toRealPath() : savesDirectory);   // Paper FileUtil.createDirectoriesSafe
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        this.baseDir = savesDirectory;
        this.backupDir = backupsDirectory;
        this.worldDirValidator = symlinkFinder;
        this.fixerUpper = dataFixer;
    }

    public static LevelStorageSource createDefault(Path path) {
        return new LevelStorageSource(path, path.resolve("../backups"), parseValidator(path.resolve("allowed_symlinks.txt")),
                net.minecraft.util.datafix.DataFixers.getDataFixer());
    }

    /** 링크 허용 목록(allowed_symlinks.txt)을 읽은 검사기. 파일이 없거나 못 읽으면 어떤 링크도 허용하지 않는다. */
    public static net.minecraft.world.level.validation.DirectoryValidator parseValidator(Path allowed) {
        if (java.nio.file.Files.exists(allowed)) {
            try (var reader = java.nio.file.Files.newBufferedReader(allowed)) {
                return new net.minecraft.world.level.validation.DirectoryValidator(net.minecraft.world.level.validation.PathAllowList.readPlain(reader));
            } catch (Exception e) {
                FURNACE_LOG.error("Failed to parse {}, disallowing all symbolic links", "allowed_symlinks.txt", e);
            }
        }
        return new net.minecraft.world.level.validation.DirectoryValidator(new net.minecraft.world.level.validation.PathAllowList(java.util.List.of()));
    }

    /**
     * 바닐라 readLevelDataTagFixed: level.dat 의 Data 를 읽어 지금 판으로 올린다(플레이어와 월드 생성 설정은 따로). Paper 는 플레이어 부분만 자기 변환기로
     * 올리는데 여기서는 나머지와 같은 데이터 픽서로 올린다.
     */
    static com.mojang.serialization.Dynamic<?> readLevelDataTagFixed(Path path, com.mojang.datafixers.DataFixer dataFixer) throws java.io.IOException {
        var data = net.minecraft.nbt.NbtIo.readCompressed(path.toFile()).getCompound("Data");
        return org.domi.furnace.compat.nms.NmsLevelCodecs.fixLevelData(data, dataFixer);   // DFU 를 쓰는 몸은 불릴 때만 올라간다
    }

    public Path getLevelPath(String name) { return baseDir.resolve(name); }

    /** Paper createAccess: 컨테이너/레벨 이름 폴더의 손잡이(FAWE 임시 레벨). 폴더를 만들고 잠근다 — 이미 잠긴 폴더(서버 월드)면 Paper 와 같은 예외. */
    public LevelStorageAccess createAccess(String levelId, ResourceKey<LevelStem> dimensionType) throws java.io.IOException {
        return new LevelStorageAccess(levelId, getLevelPath(levelId), dimensionType);
    }

    /**
     * 그 월드의 저장 손잡이(CraftBukkit {@code ServerLevel.convertable} 과 같은 모양): 컨테이너 = 레벨 폴더의 부모, 레벨 이름 = 레벨 폴더 이름,
     * 차원 = 차원 줄기 키. 네더의 {@code getDimensionPath(NETHER)} 는 서버가 청크를 두는 world_nether/DIM-1 이다.
     */
    public static LevelStorageAccess furnaceAccess(org.domi.furnace.api.world.World world, ResourceKey<LevelStem> stem) {
        Path level = world.levelFolder().toAbsolutePath().normalize();
        Path parent = level.getParent();
        var source = createDefault(parent != null ? parent : level);
        return source.new LevelStorageAccess(level.getFileName() != null ? level.getFileName().toString() : level.toString(), level, stem, null);
    }

    /**
     * 바닐라(CraftBukkit) 차원 줄기 키의 저장 폴더: 오버월드 = 월드 폴더, 네더 = DIM-1, 엔드 = DIM1, 그 밖은 dimensions/<이름공간>/<경로>.
     * 키는 같은 값이 같은 객체라 바닐라처럼 {@code ==} 로 비교한다.
     */
    public static Path getStorageFolder(Path path, ResourceKey<LevelStem> dimensionType) {
        if (dimensionType == LevelStem.OVERWORLD) return path;
        if (dimensionType == LevelStem.NETHER) return path.resolve("DIM-1");
        if (dimensionType == LevelStem.END) return path.resolve("DIM1");
        return path.resolve("dimensions").resolve(dimensionType.location().getNamespace()).resolve(dimensionType.location().getPath());
    }

    /** 바닐라 한 월드 폴더 손잡이. 서버 월드의 것이면 {@code lock} 이 null 이다(위 설명). */
    public class LevelStorageAccess implements AutoCloseable {

        final net.minecraft.util.DirectoryLock lock;
        public final LevelDirectory levelDirectory;
        private final String levelId;
        /** 자원 경로 캐시 — Furnace 는 여러 스레드가 부르므로 동시 맵(Paper 는 HashMap). */
        private final java.util.Map<LevelResource, Path> resources = new java.util.concurrent.ConcurrentHashMap<>();
        public final ResourceKey<LevelStem> dimensionType;

        LevelStorageAccess(String levelId, Path levelPath, ResourceKey<LevelStem> dimensionType) throws java.io.IOException {
            this(levelId, levelPath, dimensionType, net.minecraft.util.DirectoryLock.create(levelPath));
        }

        private LevelStorageAccess(String levelId, Path levelPath, ResourceKey<LevelStem> dimensionType, net.minecraft.util.DirectoryLock lock) {
            this.levelDirectory = new LevelDirectory(levelPath);
            this.levelId = levelId;
            this.dimensionType = dimensionType;
            this.lock = lock;
        }

        /** 호환 모듈 전용: 서버 월드의 손잡이인가. */
        public boolean furnaceServerWorld() { return lock == null; }

        /** 이 폴더의 자원 경로(level.dat·playerdata·datapacks …). */
        public Path getLevelPath(LevelResource savePath) { return resources.computeIfAbsent(savePath, levelDirectory::resourcePath); }

        public LevelStorageSource parent() { return LevelStorageSource.this; }

        /** Paper: 이 손잡이의 잠금이 살아 있어야 한다. 서버 월드의 잠금은 서버가 도는 내내 살아 있다. */
        private void checkLock() {
            if (lock != null && !lock.isValid()) throw new IllegalStateException("Lock is no longer valid");
        }

        /** Paper: 잠금이 살아 있으면 icon.png 경로. */
        public java.util.Optional<Path> getIconFile() {
            return lock == null || lock.isValid() ? java.util.Optional.of(levelDirectory.iconFile()) : java.util.Optional.empty();
        }

        private void refuseServerWorld(String what, String why) {
            if (lock == null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelStorageAccess#" + what, why);
        }

        private static final String SERVER_WRITES = "level.dat is written by the server when it saves the world";

        /** 플레이어 저장소. 서버 월드의 것이면 서버 저장소 그 자체({@code PlayerList.playerIo}). */
        public PlayerDataStorage createPlayerStorage() {
            checkLock();
            return lock == null ? org.domi.furnace.compat.nms.NmsPlayerFiles.playerIo(null) : new PlayerDataStorage(this, fixerUpper);
        }

        /** 바닐라 renameLevel: level.dat 이 있으면 LevelName 만 바꿔 그 파일에 다시 쓴다. 서버 월드면 거절한다. */
        public void renameLevel(String name) throws java.io.IOException {
            checkLock();
            refuseServerWorld("renameLevel", SERVER_WRITES);
            Path file = levelDirectory.dataFile();
            if (!java.nio.file.Files.exists(file)) return;
            var tag = net.minecraft.nbt.NbtIo.readCompressed(file.toFile());
            tag.getCompound("Data").putString("LevelName", name);
            net.minecraft.nbt.NbtIo.writeCompressed(tag, file.toFile());
        }

        /** 바닐라 saveDataTag: 플레이어 자료 없이. */
        public void saveDataTag(net.minecraft.core.RegistryAccess registryManager, WorldData saveProperties) { saveDataTag(registryManager, saveProperties, null); }

        /** 바닐라 saveDataTag: level.dat 을 새 파일로 쓴 뒤 바꿔치기한다(전 것은 level.dat_old). 서버 월드면 거절한다 — 서버가 쓰는 파일과 겹친다. */
        public void saveDataTag(net.minecraft.core.RegistryAccess registryManager, WorldData saveProperties, net.minecraft.nbt.CompoundTag nbt) {
            refuseServerWorld("saveDataTag", SERVER_WRITES);
            Path dir = levelDirectory.path();
            var root = new net.minecraft.nbt.CompoundTag();
            root.put("Data", saveProperties.createTag(registryManager, nbt));
            try {
                Path temp = java.nio.file.Files.createTempFile(dir, "level", ".dat");
                net.minecraft.nbt.NbtIo.writeCompressed(root, temp.toFile());
                org.domi.furnace.compat.nms.NmsFileSwap.replace(levelDirectory.dataFile(), temp, levelDirectory.oldDataFile(), false);
            } catch (Exception e) {
                FURNACE_LOG.error("Failed to save level {}", dir, e);
            }
        }

        /** 폴더 지우기: 잠금 파일은 끝까지 쥐고 있다가 마지막에 놓고 지운다. 실패하면 0.5초 뒤 다시, 다섯 번까지. */
        public void deleteLevel() throws java.io.IOException {
            refuseServerWorld("deleteLevel", "the server is running this world");
            checkLock();
            FURNACE_LOG.info("Deleting level {}", levelId);
            for (int attempt = 1; ; attempt++) {
                FURNACE_LOG.info("Attempt {}...", attempt);
                try {
                    deleteFolder();
                    return;
                } catch (java.io.IOException | java.io.UncheckedIOException e) {
                    java.io.IOException io = e instanceof java.io.UncheckedIOException u ? u.getCause() : (java.io.IOException) e;
                    if (attempt >= 5) throw io;
                    FURNACE_LOG.warn("Failed to delete {}", levelDirectory.path(), io);
                    try {
                        Thread.sleep(500L);
                    } catch (InterruptedException ignored) {
                        // Paper 도 곧바로 다시 해 본다
                    }
                }
            }
        }

        private void deleteFolder() throws java.io.IOException {
            Path root = levelDirectory.path(), lockFile = levelDirectory.lockFile();
            java.util.List<Path> all;
            try (var walk = java.nio.file.Files.walk(root)) {
                all = new java.util.ArrayList<>(walk.toList());
            }
            java.util.Collections.reverse(all);   // 안쪽부터
            for (Path p : all) {
                if (p.equals(lockFile)) continue;
                if (p.equals(root)) {
                    lock.close();
                    java.nio.file.Files.deleteIfExists(lockFile);
                }
                java.nio.file.Files.delete(p);
            }
        }

        /** 잠금을 놓는다. 서버 월드의 것이면 놓을 것이 없다. */
        @Override
        public void close() throws java.io.IOException {
            if (lock != null) lock.close();
        }
    }

    private static final org.slf4j.Logger FURNACE_LOG = org.slf4j.LoggerFactory.getLogger(LevelStorageSource.class);
}
