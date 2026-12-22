// 실행 중 월드 백업(주기·명령). 핵심은 region 스레드마다 따로 도는 월드에서 "한 시점" 을 뜨는 것:
//   1) 기준점 잡기(짧게 틱을 붙잡는다): 전역·모든 차원 region 게임 틱을 붙잡고 지금 도는 틱이 끝나기를 기다린다 → 그 순간의 상태를
//      저장(dirty 청크·엔티티·POI·플레이어·level.dat 등)하고 → IO 레인마다 기준점 marker 를 넣고 → 작은 파일(level.dat, data/ …)을 복사한 뒤 놓는다.
//      붙잡은 동안 엔티티·플레이어 넘겨주기(틱에서만 생긴다)가 없으므로 region 사이에서 엔티티가 둘이 되거나 사라지지 않는다.
//   2) 복사(틱은 다시 돈다): 지역 파일(.mca/.mcc)은 쓰기 전 복사(RegionFileStore.Snapshot) — 기준점 뒤 첫 쓰기가 오면 그 파일만 먼저 뜨고,
//      나머지는 복사기가 하나씩 뜬다. 플레이어 데이터는 그 실행기(직렬) 차례에서 복사한다(기준점 저장 뒤·이후 저장 앞).
//   3) 묶기: zip 또는 폴더로 옮기고 오래된 백업을 지운다.
// 설계 문서: docs/feature-parity/backup-idle-pause-o4-2026-11-07.md
package org.domi.furnace.server.maintenance;

import org.domi.furnace.server.i18n.Lang;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.anvil.RegionFileStore;

public final class WorldBackup {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorldBackup.class);
    static final String STAGING_PREFIX = ".staging-";
    private static final java.time.format.DateTimeFormatter STAMP = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", java.util.Locale.ROOT);

    /** 서버가 채우는 입구. */
    public interface Hooks {
        /** 지금 살아 있는 차원·월드(오버월드 먼저). */
        List<World> worlds();

        /** 전역 게임 틱을 붙잡는다 / 놓는다. */
        void holdGlobal(boolean on);

        /** 전역 스레드가 지금 도는 틱을 끝내면 완료. */
        CompletableFuture<Void> quiesceGlobal();

        /** 접속자 저장 요청(각 future 는 저장이 플레이어 데이터 실행기에 들어가면 완료). */
        List<CompletableFuture<Void>> requestPlayerSaves();

        /** level.dat(주 월드·추가 월드) 저장 — 그 자리에서 끝낸다. */
        void saveLevelData();

        /** 플레이어 데이터 직렬 실행기. */
        java.util.concurrent.Executor playerIo();

        /** 플레이어 데이터(playerdata·stats·advancements)가 있는 주 월드 폴더. */
        Path mainWorldDir();

        /** 지금 접속자가 있는가. */
        boolean anyoneOnline();

        /** 지금까지의 접속 횟수(늘었으면 그 사이 누가 들어왔다). */
        long joinCount();
    }

    /** 백업 한 번의 결과. */
    public record Result(boolean ok, String message, Path output, int files, long bytes, long holdMillis, int copiedOnWrite, long totalMillis) {}

    private final MaintenanceOptions options;
    private final Hooks hooks;
    private final java.util.concurrent.atomic.AtomicBoolean running = new java.util.concurrent.atomic.AtomicBoolean();
    /** 지난 백업 때의 접속 횟수(backup.skip-if-no-players). -1 = 아직 없음(기동 뒤 첫 주기는 백업한다). */
    private volatile long joinsAtLast = -1;
    private volatile Result last;
    /** 시험용: 기준점을 놓은 직후(복사 전)에 부른다. */
    private volatile Runnable afterRelease;

    /** 시험용: 기준점을 놓은 직후·복사 전에 돌 일(기준점 뒤 쓰기 흉내). */
    public void afterReleaseForTest(Runnable r) { this.afterRelease = r; }

    private final java.util.concurrent.Executor executor;

    /** executor: 백업을 돌릴 스레드(유지보수 스레드 — 전역·region 스레드가 아니어야 한다). */
    public WorldBackup(MaintenanceOptions options, Hooks hooks, java.util.concurrent.Executor executor) {
        this.options = options;
        this.hooks = hooks;
        this.executor = executor;
    }

    /** 유지보수 스레드에서 백업한다(명령용 — 부르는 스레드는 기다리지 않는다). */
    public CompletableFuture<Result> runAsync(String reason) {
        if (running.get()) return CompletableFuture.completedFuture(new Result(false, Lang.t("backup.already-running"), null, 0, 0, 0, 0, 0));
        return CompletableFuture.supplyAsync(() -> run(reason), executor);
    }

    public MaintenanceOptions options() { return options; }

    public boolean running() { return running.get(); }

    public Result last() { return last; }

    /** 남은 임시 폴더(지난번에 백업 도중 꺼졌을 때)를 지운다. */
    public void cleanStaleStaging() {
        Path dir = options.backupDirectory();
        if (!Files.isDirectory(dir)) return;
        try (var ds = Files.newDirectoryStream(dir, STAGING_PREFIX + "*")) {
            for (Path p : ds) {
                log.info(Lang.t("backup.removing-temp", p));
                deleteTree(p);
            }
        } catch (IOException e) {
            log.warn(Lang.t("backup.temp-cleanup-failed"), e);
        }
    }

    /** 주기 백업(유지보수 스레드에서). 접속자가 없었으면(설정) 건너뛴다. */
    public void runScheduled() {
        if (options.backupSkipIdle() && joinsAtLast >= 0 && joinsAtLast == hooks.joinCount() && !hooks.anyoneOnline()) {
            log.debug("[BACKUP] 지난 백업 뒤 접속자가 없어 건너뛴다");
            return;
        }
        run("scheduled");
    }

    /** 지금 백업한다(이 스레드에서 끝까지 — 전역·region 스레드에서 부르지 않는다). 이미 도는 중이면 실패 결과. */
    public Result run(String reason) {
        if (!running.compareAndSet(false, true)) return new Result(false, Lang.t("backup.already-running"), null, 0, 0, 0, 0, 0);
        long t0 = System.nanoTime();
        Result r;
        long joins = hooks.joinCount();
        try {
            r = runLocked(reason, t0);
            joinsAtLast = joins;
        } catch (Exception e) {
            log.error(Lang.t("backup.failed"), e);
            r = new Result(false, e.toString(), null, 0, 0, 0, 0, (System.nanoTime() - t0) / 1_000_000L);
        } finally {
            running.set(false);
        }
        last = r;
        return r;
    }

    private Result runLocked(String reason, long t0) throws Exception {
        Path root = options.backupDirectory();
        Files.createDirectories(root);
        String name = STAMP.format(java.time.LocalDateTime.now());
        Path staging = root.resolve(STAGING_PREFIX + name);
        if (Files.exists(staging)) throw new IOException(Lang.t("backup.staging-exists", staging));
        log.info(Lang.t("backup.started", reason, name));
        List<World> worlds = hooks.worlds();
        // 백업할 월드 폴더(주 월드 + 추가 월드). 네더·엔드는 자기 폴더(<level>_nether, <level>_the_end)다.
        java.util.LinkedHashSet<Path> roots = new java.util.LinkedHashSet<>();
        roots.add(hooks.mainWorldDir().toAbsolutePath().normalize());
        for (World w : worlds) roots.add(w.levelRoot().toAbsolutePath().normalize());
        Path absRoot = root.toAbsolutePath().normalize();
        for (Path r : roots) {
            if (absRoot.startsWith(r)) throw new IOException(Lang.t("backup.directory-inside-world", absRoot));
        }
        java.util.Map<Path, Path> destOf = new java.util.HashMap<>();
        for (Path r : roots) destOf.put(r, staging.resolve(r.getFileName().toString()));
        java.util.function.Function<Path, Path> dest = p -> {
            Path a = p.toAbsolutePath().normalize();
            for (Path r : roots) if (a.startsWith(r)) return destOf.get(r).resolve(r.relativize(a).toString());
            throw new IllegalStateException(Lang.t("backup.outside-world", a));
        };
        // 지역 파일 폴더(복사기가 따로 뜬다)와 플레이어 데이터 폴더(그 실행기 차례에 뜬다)는 작은 파일 복사에서 뺀다
        java.util.Set<Path> skip = new java.util.HashSet<>();
        for (World w : worlds) for (RegionFileStore s : w.regionFileStores()) skip.add(s.regionDir().toAbsolutePath().normalize());
        Path main = hooks.mainWorldDir().toAbsolutePath().normalize();
        List<Path> playerDirs = List.of(main.resolve("playerdata"), main.resolve("stats"), main.resolve("advancements"));
        skip.addAll(playerDirs);

        List<BackendCopy> backendCopies = new ArrayList<>();
        List<RegionFileStore.Snapshot> snapshots = new ArrayList<>();
        List<CompletableFuture<Void>> markers = new ArrayList<>();
        CompletableFuture<Void> playerCopy;
        long holdStart = System.nanoTime(), holdMillis;
        long timeout = TimeUnit.SECONDS.toNanos(options.backupHoldTimeoutSeconds());
        long deadline = holdStart + timeout;
        int smallFiles;
        long[] smallBytes = new long[1];
        // ---- 1) 기준점(틱 붙잡기)
        hooks.holdGlobal(true);
        for (World w : worlds) w.holdTicks(true);
        try {
            List<CompletableFuture<Void>> quiet = new ArrayList<>();
            quiet.add(hooks.quiesceGlobal());
            for (World w : worlds) quiet.add(w.quiesce());
            await(quiet, deadline, Lang.t("backup.what-tick-stop"));
            for (World w : worlds) w.snapshotSaving(true);
            try {
                List<CompletableFuture<Void>> saves = new ArrayList<>(hooks.requestPlayerSaves());
                for (World w : worlds) saves.addAll(w.flushAll());
                await(saves, deadline, Lang.t("backup.what-baseline-save"));
            } finally {
                for (World w : worlds) w.snapshotSaving(false);
            }
            hooks.saveLevelData();
            // 레인 기준점: 위 저장이 모두 레인에 들어간 뒤, 틱을 놓기 전에(이후 저장은 marker 뒤로 간다)
            for (World w : worlds) markers.add(w.beginSnapshot(dest, snapshots));
            // 플러그인 저장 백엔드: 기준점 저장이 백엔드에 다 쓰인 뒤(레인 marker), 틱을 놓기 전에 기준점을 잡는다
            java.util.Map<org.domi.furnace.server.world.anvil.PluginChunkStorage, Path> backends = new java.util.LinkedHashMap<>();
            for (World w : worlds) for (RegionFileStore s : w.regionFileStores()) {
                if (s.backend() != null) backends.putIfAbsent(s.backend(), dest.apply(s.regionDir().resolveSibling("plugin-storage")));
            }
            if (!backends.isEmpty()) {
                await(markers, deadline, Lang.t("backup.what-baseline-save"));
                for (var e : backends.entrySet()) {
                    var snap = e.getKey().beginBackup();
                    if (snap == null) log.warn(Lang.t("backup.backend-not-included", e.getKey().key()));
                    else backendCopies.add(new BackendCopy(snap, e.getValue()));
                }
            }
            // 플레이어 데이터: 기준점 저장(위에서 넣었다) 뒤, 놓은 뒤의 저장 앞 — 같은 직렬 실행기 차례
            var playerBackend = org.domi.furnace.server.entity.PlayerStorages.of(main);
            Path playerBackendDir = playerBackend == null ? null : dest.apply(main.resolve("plugin-player-storage"));
            playerCopy = CompletableFuture.runAsync(() -> {
                if (playerBackend != null) {
                    try {
                        var snap = playerBackend.beginBackup();
                        if (snap == null) log.warn(Lang.t("backup.backend-not-included", playerBackend.key()));
                        else new BackendCopy(snap, playerBackendDir).write(smallBytes);
                    } catch (IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                }
                for (Path d : playerDirs) {
                    try {
                        copyTree(d, dest.apply(d), java.util.Set.of(), smallBytes);
                    } catch (IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                }
            }, hooks.playerIo());
            // 작은 파일(level.dat, data/, 데이터 팩 …) — 붙잡은 동안 쓰는 곳이 없다
            smallFiles = 0;
            for (Path r : roots) smallFiles += copyTree(r, destOf.get(r), skip, smallBytes);
        } catch (Exception e) {
            for (var s : snapshots) s.end();
            for (var c : backendCopies) c.close();
            throw e;
        } finally {
            for (World w : worlds) w.holdTicks(false);
            hooks.holdGlobal(false);
            holdMillis = (System.nanoTime() - holdStart) / 1_000_000L;
        }
        Runnable hook = afterRelease;
        if (hook != null) hook.run();
        // ---- 2) 복사(틱은 돈다)
        int files = smallFiles, cow = 0;
        long bytes = 0;
        try {
            CompletableFuture.allOf(markers.toArray(new CompletableFuture[0])).get(10, TimeUnit.MINUTES);
            for (var s : snapshots) s.copyRemaining();
            for (var c : backendCopies) files += c.write(smallBytes);
            playerCopy.get(10, TimeUnit.MINUTES);
        } catch (Exception e) {
            deleteQuietly(staging);
            throw e;
        } finally {
            for (var c : backendCopies) c.close();
            for (var s : snapshots) {
                s.end();
                files += s.files();
                bytes += s.bytes();
                cow += s.copiedOnWrite();
            }
        }
        for (var s : snapshots) {
            if (s.failure() != null) {
                deleteQuietly(staging);
                throw s.failure();
            }
        }
        bytes += smallBytes[0];
        // ---- 3) 묶기
        Path out;
        if (options.backupFormat() == MaintenanceOptions.BackupFormat.ZIP) {
            out = root.resolve(name + ".zip");
            Path part = root.resolve("." + name + ".zip.part");
            zip(staging, part, options.backupCompression());
            Files.move(part, out, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            deleteTree(staging);
        } else {
            out = root.resolve(name);
            Files.move(staging, out, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        }
        prune(root);
        long total = (System.nanoTime() - t0) / 1_000_000L;
        String msg = Lang.t("backup.summary", out.getFileName(), files, String.format(java.util.Locale.ROOT, "%.1f", bytes / 1048576.0),
                holdMillis, cow, String.format(java.util.Locale.ROOT, "%.1f", total / 1000.0));
        log.info(Lang.t("backup.finished", msg));
        return new Result(true, msg, out, files, bytes, holdMillis, cow, total);
    }

    /** 플러그인 백엔드의 기준점 하나와 그 데이터를 둘 스테이징 폴더. */
    private static final class BackendCopy {
        private final org.domi.furnace.api.storage.StorageSnapshot snapshot;
        private final Path dir;
        private boolean closed;

        BackendCopy(org.domi.furnace.api.storage.StorageSnapshot snapshot, Path dir) {
            this.snapshot = snapshot;
            this.dir = dir;
        }

        /** 백엔드가 쓰게 한 뒤 닫는다. 쓴 파일 수(크기는 bytes 에 더한다). */
        int write(long[] bytes) throws IOException {
            try {
                Files.createDirectories(dir);
                snapshot.writeTo(dir);
                List<Path> written;
                try (var st = Files.walk(dir)) {
                    written = st.filter(Files::isRegularFile).toList();
                }
                for (Path p : written) {
                    long size = Files.size(p);
                    synchronized (bytes) { bytes[0] += size; }
                }
                return written.size();
            } catch (RuntimeException e) {
                throw new IOException("storage backend backup failed", e);
            } finally {
                close();
            }
        }

        synchronized void close() {
            if (closed) return;
            closed = true;
            try {
                snapshot.close();
            } catch (IOException | RuntimeException e) {
                log.warn(Lang.t("backup.backend-close-failed"), e);
            }
        }
    }

    private static void await(List<CompletableFuture<Void>> fs, long deadline, String what) throws Exception {
        try {
            CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).get(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IOException(Lang.t("backup.hold-timeout", what));
        }
    }

    /** from 아래 파일을 to 로 복사(skip 폴더·session.lock·*.tmp 는 뺀다). 복사한 파일 수. 도중에 사라진 파일은 건너뛴다. */
    static int copyTree(Path from, Path to, java.util.Set<Path> skip, long[] bytes) throws IOException {
        if (!Files.isDirectory(from)) return 0;
        int[] n = new int[1];
        Files.walkFileTree(from, new java.nio.file.SimpleFileVisitor<>() {
            @Override
            public java.nio.file.FileVisitResult preVisitDirectory(Path dir, java.nio.file.attribute.BasicFileAttributes attrs) throws IOException {
                if (skip.contains(dir.toAbsolutePath().normalize())) return java.nio.file.FileVisitResult.SKIP_SUBTREE;
                Files.createDirectories(to.resolve(from.relativize(dir).toString()));
                return java.nio.file.FileVisitResult.CONTINUE;
            }

            @Override
            public java.nio.file.FileVisitResult visitFile(Path file, java.nio.file.attribute.BasicFileAttributes attrs) throws IOException {
                String fn = file.getFileName().toString();
                if (fn.equals("session.lock") || fn.endsWith(".tmp")) return java.nio.file.FileVisitResult.CONTINUE;
                try {
                    Path target = to.resolve(from.relativize(file).toString());
                    Files.copy(file, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    bytes[0] += attrs.size();
                    n[0]++;
                } catch (java.nio.file.NoSuchFileException gone) {
                    // 원자적 교체 도중의 임시 파일 등
                }
                return java.nio.file.FileVisitResult.CONTINUE;
            }

            @Override
            public java.nio.file.FileVisitResult visitFileFailed(Path file, IOException exc) throws IOException {
                if (exc instanceof java.nio.file.NoSuchFileException) return java.nio.file.FileVisitResult.CONTINUE;
                throw exc;
            }
        });
        return n[0];
    }

    /**
     * dir 내용을 zip 으로(경로 구분자 '/'). 지역 파일은 이미 압축돼 있어 STORED 면 다시 압축하지 않는다(CPU 절약, 크기 증가).
     * FAST 는 빠른 단계 deflate. STORED 항목은 zip 규격상 크기·CRC 를 먼저 알아야 해서 파일을 한 번 더 읽어 CRC 를 센다.
     */
    static void zip(Path dir, Path zipFile, MaintenanceOptions.BackupCompression compression) throws IOException {
        boolean stored = compression == MaintenanceOptions.BackupCompression.STORED;
        try (var out = new java.util.zip.ZipOutputStream(new java.io.BufferedOutputStream(Files.newOutputStream(zipFile), 1 << 16))) {
            out.setLevel(java.util.zip.Deflater.BEST_SPEED);
            List<Path> all = new ArrayList<>();
            try (var st = Files.walk(dir)) {
                st.filter(Files::isRegularFile).sorted().forEach(all::add);
            }
            byte[] buf = stored ? new byte[1 << 16] : null;
            for (Path p : all) {
                String entry = dir.relativize(p).toString().replace(java.io.File.separatorChar, '/');
                var ze = new java.util.zip.ZipEntry(entry);
                if (stored) {
                    ze.setMethod(java.util.zip.ZipEntry.STORED);
                    var crc = new java.util.zip.CRC32();
                    long size = 0;
                    try (var in = Files.newInputStream(p)) {
                        for (int n; (n = in.read(buf)) > 0; ) {
                            crc.update(buf, 0, n);
                            size += n;
                        }
                    }
                    ze.setSize(size);
                    ze.setCompressedSize(size);
                    ze.setCrc(crc.getValue());
                }
                out.putNextEntry(ze);
                long written = Files.copy(p, out);
                if (stored && written != ze.getSize()) {
                    // 스테이징 폴더는 복사가 끝난 뒤라 바뀌지 않아야 한다
                    throw new IOException("File changed while zipping: " + p);
                }
                out.closeEntry();
            }
        }
    }

    /** 이름(시각)순으로 오래된 백업을 지워 keep 개만 남긴다. */
    void prune(Path root) throws IOException {
        int keep = options.backupKeep();
        if (keep <= 0) return;
        List<Path> backups = new ArrayList<>();
        try (var ds = Files.newDirectoryStream(root)) {
            for (Path p : ds) {
                String n = p.getFileName().toString();
                String base = n.endsWith(".zip") ? n.substring(0, n.length() - 4) : n;
                if (isStamp(base) && (n.endsWith(".zip") ? Files.isRegularFile(p) : Files.isDirectory(p))) backups.add(p);
            }
        }
        backups.sort(java.util.Comparator.comparing(p -> p.getFileName().toString()));
        for (int i = 0; i < backups.size() - keep; i++) {
            log.info(Lang.t("backup.pruned", backups.get(i).getFileName()));
            deleteTree(backups.get(i));
        }
    }

    static boolean isStamp(String s) {
        if (s.length() != 15 || s.charAt(8) != '-') return false;
        for (int i = 0; i < s.length(); i++) if (i != 8 && !Character.isDigit(s.charAt(i))) return false;
        return true;
    }

    static void deleteTree(Path p) throws IOException {
        if (!Files.exists(p)) return;
        try (var st = Files.walk(p)) {
            for (Path q : st.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(q);
        }
    }

    private static void deleteQuietly(Path p) {
        try {
            deleteTree(p);
        } catch (IOException e) {
            log.warn(Lang.t("backup.temp-delete-failed", p), e);
        }
    }
}
