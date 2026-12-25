// 운영 유지보수 옵션(furnace.properties): 빈 서버 일시정지와 주기 백업. 둘 다 기본 꺼짐(1.21.1 바닐라에 없는 동작).
package org.domi.furnace.server.maintenance;

import org.domi.furnace.server.i18n.Lang;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.function.Consumer;

/**
 * idlePauseSeconds: 접속자가 없는 채로 이만큼(초) 지나면 게임 틱을 멈춘다(바닐라 1.21.2+ pause-when-empty-seconds). 0 = 끔.
 * idlePauseFlush: 멈출 때 모든 것을 저장하고 지역 파일 핸들을 닫고 GC 를 권한다(Paper #13864). 일시정지가 켜졌을 때만 뜻이 있다.
 * backupIntervalMinutes: 주기 백업 간격(분). 0 = 끔. backupDirectory: 백업을 둘 폴더(서버 폴더 기준).
 * backupKeep: 남길 백업 수(넘으면 오래된 것부터 지운다, 0 = 지우지 않음). backupFormat: zip 또는 folder.
 * backupSkipIdle: 지난 백업 뒤 아무도 접속하지 않았으면 주기 백업을 건너뛴다. backupHoldTimeoutSeconds: 기준점을 잡는 동안 틱을
 *   붙잡는 최대 시간 — 넘으면 이번 백업을 포기한다.
 * backupCompression: zip 안의 파일 압축. STORED = 다시 압축하지 않는다(지역 파일은 이미 압축돼 있어 CPU 가 크게 줄고 zip 은 커진다), FAST = 빠른 단계로 다시 압축.
 */
public record MaintenanceOptions(int idlePauseSeconds, boolean idlePauseFlush,
                                 int backupIntervalMinutes, Path backupDirectory, int backupKeep, BackupFormat backupFormat,
                                 boolean backupSkipIdle, int backupHoldTimeoutSeconds, BackupCompression backupCompression) {

    public enum BackupFormat { ZIP, FOLDER }

    /** zip 안의 파일 압축 방식(결정 D3 — 기본 STORED). */
    public enum BackupCompression { STORED, FAST }

    /** 압축 방식을 기본(STORED)으로 두는 생성자. */
    public MaintenanceOptions(int idlePauseSeconds, boolean idlePauseFlush, int backupIntervalMinutes, Path backupDirectory, int backupKeep,
                              BackupFormat backupFormat, boolean backupSkipIdle, int backupHoldTimeoutSeconds) {
        this(idlePauseSeconds, idlePauseFlush, backupIntervalMinutes, backupDirectory, backupKeep, backupFormat, backupSkipIdle,
                backupHoldTimeoutSeconds, BackupCompression.STORED);
    }

    public static final MaintenanceOptions DEFAULT = new MaintenanceOptions(0, true, 0, Path.of("backups"), 10, BackupFormat.ZIP, true, 10, BackupCompression.STORED);

    public boolean idlePauseEnabled() { return idlePauseSeconds > 0; }

    public boolean backupEnabled() { return backupIntervalMinutes > 0; }

    public static MaintenanceOptions load(Path path, Consumer<String> warn) {
        if (!Files.exists(path)) return DEFAULT;
        return from(org.domi.furnace.server.config.FurnaceProps.read(path), warn);
    }

    public static MaintenanceOptions from(Properties props, Consumer<String> warn) {
        int pause = integer(props, "idle-pause.empty-seconds", DEFAULT.idlePauseSeconds, 0, 86_400);
        boolean flush = bool(props, "idle-pause.flush-caches", DEFAULT.idlePauseFlush);
        int interval = integer(props, "backup.interval-minutes", DEFAULT.backupIntervalMinutes, 0, 525_600);
        String dir = props.getProperty("backup.directory", "").strip();
        Path directory = dir.isEmpty() ? DEFAULT.backupDirectory : Path.of(dir);
        int keep = integer(props, "backup.keep", DEFAULT.backupKeep, 0, 100_000);
        String fmt = props.getProperty("backup.format", "zip").strip().toLowerCase(java.util.Locale.ROOT);
        BackupFormat format = switch (fmt) {
            case "zip" -> BackupFormat.ZIP;
            case "folder" -> BackupFormat.FOLDER;
            default -> throw new IllegalArgumentException(Lang.t("cfg.invalid-choice", "backup.format", fmt, "zip, folder"));
        };
        boolean skipIdle = bool(props, "backup.skip-if-no-players", DEFAULT.backupSkipIdle);
        int hold = integer(props, "backup.hold-timeout-seconds", DEFAULT.backupHoldTimeoutSeconds, 1, 600);
        String comp = props.getProperty("backup.compression", "stored").strip().toLowerCase(java.util.Locale.ROOT);
        BackupCompression compression = switch (comp) {
            case "stored" -> BackupCompression.STORED;
            case "fast" -> BackupCompression.FAST;
            default -> throw new IllegalArgumentException(Lang.t("cfg.invalid-choice", "backup.compression", comp, "stored, fast"));
        };
        var o = new MaintenanceOptions(pause, flush, interval, directory, keep, format, skipIdle, hold, compression);
        o.warnings(warn);
        return o;
    }

    /**
     * 빈 서버를 멈출 때까지의 초. server.properties 의 pause-when-empty-seconds 가 켜져 있으면(1 이상) 그 값이고, 꺼져 있으면(Paper 기본 -1)
     * furnace.properties 의 idle-pause.empty-seconds 를 쓴다. 둘 다 꺼져 있으면 server.properties 값 그대로(Paper getPauseWhenEmptyTime).
     */
    public int pauseSeconds(int serverProperty) { return serverProperty > 0 || !idlePauseEnabled() ? serverProperty : idlePauseSeconds; }

    /** 위험하거나 바닐라와 다른 설정이면 시작 로그에 경고한다. */
    void warnings(Consumer<String> warn) {
        if (idlePauseEnabled()) {
            warn.accept(Lang.t("cfg.idle-pause", idlePauseSeconds));
        }
        if (backupEnabled()) {
            if (backupIntervalMinutes < 5) warn.accept(Lang.t("cfg.backup-frequent", backupIntervalMinutes));
            if (backupKeep == 0) warn.accept(Lang.t("cfg.backup-keep-all"));
        }
    }

    private static int integer(Properties props, String key, int def, int min, int max) {
        String raw = props.getProperty(key);
        if (raw == null || raw.isBlank()) return def;
        int v;
        try {
            v = Integer.parseInt(raw.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Lang.t("cfg.not-number", key, raw), e);
        }
        if (v < min || v > max) throw new IllegalArgumentException(Lang.t("cfg.out-of-range", key, v, min, max));
        return v;
    }

    private static boolean bool(Properties props, String key, boolean def) {
        String v = props.getProperty(key);
        if (v == null || v.isBlank()) return def;
        v = v.strip();
        if (!v.equalsIgnoreCase("true") && !v.equalsIgnoreCase("false")) {
            throw new IllegalArgumentException(Lang.t("cfg.invalid-bool", key, v));
        }
        return Boolean.parseBoolean(v);
    }
}
