// 바닐라 LevelStorageSource.LevelStorageAccess 의 서버 몫 — session.lock 을 쥐고 level.dat 을 읽고(실패 시 level.dat_old)
// 임시 파일에 쓴 뒤 level.dat_old 백업과 함께 교체한다(Util.safeReplaceFile).
package org.domi.furnace.server.world.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.domi.furnace.server.datafix.DataUpgrade;
import org.domi.furnace.server.world.anvil.UnsupportedDataVersionException;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.storage.LevelStorageSource")
public final class LevelStorage implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(LevelStorage.class);
    public static final String LEVEL_DAT = "level.dat";
    public static final String LEVEL_DAT_OLD = "level.dat_old";

    private final Path dir;
    private final DirectoryLock lock;

    private LevelStorage(Path dir, DirectoryLock lock) {
        this.dir = dir;
        this.lock = lock;
    }

    /** 월드 폴더를 만들고 잠근다. 이미 잠겨 있으면 DirectoryLock.LockException, 허락하지 않은 심볼릭 링크가 있으면 ForbiddenSymlinksException. */
    public static LevelStorage open(Path dir) throws IOException {
        SymlinkCheck.requireValid(dir);
        return new LevelStorage(dir, DirectoryLock.create(dir));
    }

    public Path dir() { return dir; }

    public boolean hasWorldData() {
        return Files.exists(dir.resolve(LEVEL_DAT)) || Files.exists(dir.resolve(LEVEL_DAT_OLD));
    }

    /**
     * level.dat → 없거나 깨졌으면 level.dat_old. 둘 다 없으면 null. 둘 다 깨졌으면 예외.
     * 이 서버와 맞지 않는 판(더 새 DataVersion, 다른 판 계열)의 월드면 {@link IncompatibleWorldException} — 월드는 건드리지 않는다(A05-03).
     */
    public LevelData loadLevelData() throws IOException {
        Path main = dir.resolve(LEVEL_DAT);
        Path old = dir.resolve(LEVEL_DAT_OLD);
        if (!Files.exists(main) && !Files.exists(old)) return null;
        try {
            return read(main);
        } catch (IncompatibleWorldException e) {
            throw e;   // 판이 맞지 않는 것은 깨진 것이 아니다 — level.dat_old 로 되돌리지 않는다
        } catch (IOException | RuntimeException e) {
            log.warn("Failed to load world data from {}", main, e);
            log.info("Attempting to use fallback");
            try {
                LevelData d = read(old);
                restoreFromOld(main, old);
                return d;
            } catch (IncompatibleWorldException e2) {
                throw e2;
            } catch (IOException | RuntimeException e2) {
                log.error("Failed to load world data from {}", old, e2);
                log.error("Failed to load world data from {} and {}. World files may be corrupted. Shutting down.", main, old);
                throw new IOException("failed to read both level.dat and level.dat_old", e2);
            }
        }
    }

    private static LevelData read(Path p) throws IOException {
        try (InputStream in = Files.newInputStream(p)) {
            NbtCompound root = NbtIo.readGzip(in);
            if (!root.contains("Data")) throw new IOException("missing Data tag: " + p);
            NbtCompound data = root.getCompound("Data");
            checkVersion(p, data);
            return LevelData.fromNbt(upgrade(p, data));
        }
    }

    /** 판이 맞지 않아 열지 않는 월드. 로그는 던지기 전에 남긴다. */
    public static final class IncompatibleWorldException extends IOException {
        IncompatibleWorldException(String message) { super(message); }
    }

    /**
     * 바닐라 1.21.1 Main: {@code LevelSummary.isCompatible()}(판 계열 Version.Series 가 "main" 과 같은가)이 거짓이면
     * "This world was created by an incompatible version." 를 남기고 기동하지 않는다.
     * 바닐라는 계열만 보고 더 새 판 월드를 그대로 열어 모르는 블록을 공기로 지운다 — Paper 는 그런 청크를 만나면 서버를 멈추므로
     * (Do-not-let-the-server-load-chunks-from-newer-version.patch) Furnace 는 그 결과를 기동 때 level.dat 판으로 미리 낸다.
     * 탈출구도 Paper 와 같다(-DPaper.ignoreWorldDataVersion=true, 계열 검사는 바닐라처럼 끌 수 없다).
     */
    static void checkVersion(Path p, NbtCompound data) throws IncompatibleWorldException {
        NbtCompound version = data.tags().get("Version") instanceof NbtCompound v ? v : null;
        String series = version != null && version.tags().get("Series") instanceof String s ? s : "main";
        String name = version != null && version.tags().get("Name") instanceof String n ? n : "?";
        if (!"main".equals(series)) {
            log.info("This world was created by an incompatible version.");
            log.error(Lang.t("level.series-mismatch", p, series, name));
            throw new IncompatibleWorldException("world from a different version series: " + series + " (" + name + ")");
        }
        int dataVersion = dataVersionOf(data);
        int current = org.domi.furnace.server.world.anvil.NewerDataVersionException.CURRENT;
        if (dataVersion > current && !org.domi.furnace.server.world.anvil.NewerDataVersionException.ignored()) {
            log.info("This world was created by an incompatible version.");
            log.error(Lang.t("level.newer-version", p, name, dataVersion, current, org.domi.furnace.server.world.anvil.NewerDataVersionException.IGNORE_PROPERTY));
            throw new IncompatibleWorldException("world from a newer version: data version " + dataVersion + " > " + current + " (" + name + ")");
        }
        // A05-04: 1.18 앞의 월드는 올려 읽지 못한다(DataUpgrade.TERRAIN_FLOOR). 그 위의 옛 판은 읽으면서 올린다
        int minReadable = DataUpgrade.TERRAIN_FLOOR;
        if (dataVersion < minReadable && !org.domi.furnace.server.world.anvil.OlderDataVersionException.ignored()) {
            log.info("This world was created by an incompatible version.");
            log.error(Lang.t("level.older-version", p, name, dataVersion, current, org.domi.furnace.server.world.anvil.OlderDataVersionException.IGNORE_PROPERTY));
            throw new IncompatibleWorldException("world from an older version: data version " + dataVersion + " < " + minReadable + " (" + name + ")");
        }
    }

    /** Data.DataVersion, 없으면 Data.Version.Id, 둘 다 없으면 -1. */
    private static int dataVersionOf(NbtCompound data) {
        if (data.tags().get("DataVersion") instanceof Number n) return n.intValue();
        return data.tags().get("Version") instanceof NbtCompound v && v.tags().get("Id") instanceof Number id ? id.intValue() : -1;
    }

    /**
     * 바닐라 LevelStorageSource.readLevelDataTagFixed: 옛 판이면 Data 는 LEVEL, 그 안의 Player·WorldGenSettings 는 따로 올린다.
     * 올리지 못하면 IncompatibleWorldException — 깨진 파일로 다뤄 level.dat_old 로 되돌리지 않는다.
     */
    private static NbtCompound upgrade(Path p, NbtCompound data) throws IncompatibleWorldException {
        int version = dataVersionOf(data);
        if (!DataUpgrade.needsUpgrade(version)) return data;
        try {
            NbtCompound out = DataUpgrade.upgrade(DataUpgrade.Kind.LEVEL, data, version, p.toString());
            if (dataVersionOf(out) == version) return out;   // 올리지 않고 열기(탈출구)
            if (out.tags().get("Player") instanceof NbtCompound player) {
                out.putCompound("Player", DataUpgrade.upgrade(DataUpgrade.Kind.PLAYER, player, version, p + " Player"));
            }
            if (out.tags().get("WorldGenSettings") instanceof NbtCompound gen) {
                NbtCompound upgraded = DataUpgrade.upgrade(DataUpgrade.Kind.WORLD_GEN_SETTINGS, gen, version, p + " WorldGenSettings");
                upgraded.tags().remove("DataVersion");
                out.putCompound("WorldGenSettings", upgraded);
            }
            return out;
        } catch (UnsupportedDataVersionException e) {
            log.error(e.getMessage(), e.getCause());
            throw new IncompatibleWorldException(e.getMessage());
        }
    }

    /** 바닐라 restoreLevelDataFromOld: level.dat_old 를 level.dat 으로 되돌린다. */
    private static void restoreFromOld(Path main, Path old) {
        try {
            Path broken = main.resolveSibling(LEVEL_DAT + "_corrupted_" + java.time.LocalDateTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")));
            if (Files.exists(main)) Files.move(main, broken, StandardCopyOption.REPLACE_EXISTING);
            Files.copy(old, main, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.warn(Lang.t("level.dat-old-restore-failed"), e);
        }
    }

    public void saveLevelData(LevelData data) throws IOException { saveData(data.toNbt(System.currentTimeMillis())); }

    synchronized void saveData(NbtCompound data) throws IOException {
        NbtCompound root = new NbtCompound();
        root.putCompound("Data", data);
        Path tmp = Files.createTempFile(dir, "level", ".dat");
        try (OutputStream out = Files.newOutputStream(tmp)) {
            NbtIo.writeGzip(out, root, "");
        }
        safeReplaceFile(dir.resolve(LEVEL_DAT), tmp, dir.resolve(LEVEL_DAT_OLD));
    }

    /** Util.safeReplaceFile: 기존 파일을 백업으로 옮기고 새 파일을 제자리에. */
    static void safeReplaceFile(Path target, Path source, Path backup) throws IOException {
        if (Files.exists(target)) Files.move(target, backup, StandardCopyOption.REPLACE_EXISTING);
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public boolean checkLock() { return lock.isValid(); }

    @Override
    public void close() throws IOException {
        lock.close();
    }
}
