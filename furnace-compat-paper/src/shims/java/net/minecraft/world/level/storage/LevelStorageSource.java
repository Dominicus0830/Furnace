package net.minecraft.world.level.storage;

import java.nio.file.Path;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;

/**
 * 바닐라 월드 폴더 저장소(Mojang 이름, T-203). 플러그인이 읽는 곳은 둘이다 — CraftBukkit 의 {@code MinecraftServer.storageSource}·
 * {@code ServerLevel.convertable}(월드마다 하나, {@link #furnaceAccess}), 그리고 Paper 의 따로 떨어진 레벨({@code ServerLevel} 15 인자 생성자)에 넘기는 손잡이.
 * <p>
 * 경로 읽기(레벨 폴더·차원 폴더·자원 경로·level.dat 있음·디스크 여유)는 Paper 몸통이 그대로 돈다. 월드 폴더 잠금(session.lock)은 Furnace 서버가 쥐고 있어
 * 손잡이는 잠금을 두지 않는다 — 그래서 잠금을 확인하는 쓰기·읽기(level.dat 읽기, 플레이어 저장소, 백업, 지우기, 이름 바꾸기)는 Paper 몸통에서 막히고,
 * 잠금 확인 없이 level.dat 을 바꾸는 둘({@code saveLevelData}·{@link LevelStorageAccess#restoreLevelDataFromOld})은 여기서 거절한다
 * (level.dat 은 서버가 저장 때 쓴다 — 두 곳이 쓰면 서로 덮는다). 폴더를 만들지 않는다.
 */
class LevelStorageSource {

    /** Paper: 월드 컨테이너(레벨 폴더들의 부모). */
    public final Path baseDir;
    /** Paper: 백업 폴더(컨테이너/../backups). */
    private final Path backupDir;

    private LevelStorageSource(Path baseDir) {
        this.baseDir = baseDir;
        this.backupDir = baseDir.resolve("../backups");
    }

    public static LevelStorageSource createDefault(Path path) { return new LevelStorageSource(path); }

    /** Paper createAccess: 컨테이너/레벨 이름 폴더의 손잡이(FAWE 임시 레벨). 폴더를 만들지 않는다. */
    public LevelStorageAccess createAccess(String levelId, ResourceKey<LevelStem> dimensionType) {
        return new LevelStorageAccess(levelId, baseDir.resolve(levelId), dimensionType);
    }

    /**
     * 그 월드의 저장 손잡이(CraftBukkit {@code ServerLevel.convertable} 과 같은 모양): 컨테이너 = 레벨 폴더의 부모, 레벨 이름 = 레벨 폴더 이름,
     * 차원 = 차원 줄기 키. 기본 세 차원은 주 월드 폴더를 같이 쓰므로 네더의 {@code getDimensionPath(NETHER)} 는 서버가 청크를 두는 world/DIM-1 이다.
     */
    public static LevelStorageAccess furnaceAccess(org.domi.furnace.api.world.World world, ResourceKey<LevelStem> stem) {
        Path level = world.levelFolder().toAbsolutePath().normalize();
        Path parent = level.getParent();
        var source = new LevelStorageSource(parent != null ? parent : level);
        return source.new LevelStorageAccess(level.getFileName() != null ? level.getFileName().toString() : level.toString(), level, stem);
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

    /** 바닐라 한 월드 폴더 손잡이. 잠금은 서버가 쥐므로 두지 않는다(위 설명). */
    public class LevelStorageAccess implements AutoCloseable {

        public final LevelDirectory levelDirectory;
        private final String levelId;
        /** 자원 경로 캐시 — Furnace 는 여러 스레드가 부르므로 동시 맵(Paper 는 HashMap). */
        private final java.util.Map<LevelResource, Path> resources = new java.util.concurrent.ConcurrentHashMap<>();
        public final ResourceKey<LevelStem> dimensionType;

        LevelStorageAccess(String levelId, Path levelPath, ResourceKey<LevelStem> dimensionType) {
            this.levelDirectory = new LevelDirectory(levelPath);
            this.levelId = levelId;
            this.dimensionType = dimensionType;
        }

        public LevelStorageSource parent() { return LevelStorageSource.this; }

        /** Paper: 잠금이 살아 있으면 icon.png 경로 — 잠금은 서버가 쥐고 있다. */
        public java.util.Optional<Path> getIconFile() { return java.util.Optional.of(levelDirectory.iconFile()); }

        /** level.dat 쓰기 — 서버가 저장 때 쓴다(위 설명). */
        private void saveLevelData(net.minecraft.nbt.CompoundTag nbt) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelStorageAccess#saveLevelData", "level.dat is written by the server when it saves the world");
        }

        /** level.dat_old 되살리기 — level.dat 을 바꾼다(위 설명). */
        public boolean restoreLevelDataFromOld() {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelStorageAccess#restoreLevelDataFromOld", "level.dat is written by the server when it saves the world");
        }

        /** 잠금을 쥐지 않으므로 놓을 것도 없다. */
        @Override
        public void close() {}
    }
}
