// Paper/Spigot 설정(bukkit.yml·spigot.yml·config/paper-global.yml·config/paper-world-defaults.yml) 가져오기.
// 서버 폴더에 그 파일이 있고 보고서(furnace-config-import-report.txt)가 아직 없으면 첫 기동 때 한 번 돌아
//  - Furnace 에 같은 뜻의 키가 있는 값은 furnace.properties 끝에 적고(이미 있는 키는 건드리지 않는다),
//  - 못 옮긴 키는 이유와 함께 보고서에 남긴다. 원본 YAML 은 읽기만 한다.
// 기본 원칙: Paper 기본값과 같은 값은 옮기지 않는다 — Furnace 기본은 바닐라이고, 직접 바꾼 값만 뜻이 있다.
package org.domi.furnace.server.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.domi.furnace.api.config.ConfigSection;
import org.domi.furnace.server.config.game.GameSettings;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PaperConfigImport {

    private static final Logger log = LoggerFactory.getLogger(PaperConfigImport.class);

    /** 보고서 파일. 이 파일이 있으면 다시 가져오지 않는다(지우면 다음 기동 때 다시 한다). */
    public static final String REPORT_FILE = "furnace-config-import-report.txt";
    /** -Dfurnace.importConfig=auto(기본: 보고서가 없을 때만)|force(보고서가 있어도 다시)|off(끔). */
    public static final String MODE_PROPERTY = "furnace.importConfig";

    static final String BUKKIT = "bukkit.yml";
    static final String SPIGOT = "spigot.yml";
    static final String PAPER_GLOBAL = "paper-global.yml";
    static final String PAPER_WORLD = "paper-world-defaults.yml";

    /** 서버 폴더 기준 상대 경로. 라벨은 보고서에 보이는 이름이다. */
    private static final Map<String, String> FILES = Map.of(
            BUKKIT, "bukkit.yml",
            SPIGOT, "spigot.yml",
            PAPER_GLOBAL, "config/paper-global.yml",
            PAPER_WORLD, "config/paper-world-defaults.yml");
    private static final List<String> ORDER = List.of(BUKKIT, SPIGOT, PAPER_GLOBAL, PAPER_WORLD);
    /** 1.19 이전 Paper 의 단일 설정. 형식이 달라 읽지 않고 안내만 한다. */
    private static final String LEGACY_PAPER = "paper.yml";

    // Paper 1.21.1 의 기본값(기억 기준 — docs/feature-parity/paper-config-import-2026-11-07.md 에 미확인으로 적었다).
    // 틀려도 결과는 "기본값으로 보고 안 옮김"이 "옮김"으로 바뀔 뿐이라 서버가 깨지지 않는다.
    static final long PAPER_DEFAULT_AUTOSAVE_TICKS = 6000;
    static final long PAPER_DEFAULT_UNLOAD_DELAY_TICKS = 200;   // 10s

    public enum Kind {
        IMPORTED("paperimport.kind-imported"),
        KEPT("paperimport.kind-kept"),
        DEFAULT("paperimport.kind-default"),
        MANUAL("paperimport.kind-manual"),
        UNSUPPORTED("paperimport.kind-unsupported"),
        IGNORED("paperimport.kind-ignored"),
        UNKNOWN("paperimport.kind-unknown");

        private final String titleKey;

        Kind(String titleKey) { this.titleKey = titleKey; }

        /** 보고서 구역 제목(서버 언어). */
        public String title() { return Lang.t(titleKey); }
    }

    /** value 는 원본 값(비밀은 가림), target 은 Furnace 쪽 키=값(또는 안내), note 는 이유. */
    public record Entry(Kind kind, String file, String key, String value, String target, String note) {}

    public record Result(List<String> filesRead, Map<String, String> filesFailed, List<Entry> entries, Map<String, String> toWrite,
                         List<GameImport> game) {

        public long count(Kind k) { return entries.stream().filter(e -> e.kind == k).count(); }
    }

    /** furnace.yml 로 옮길 값 하나와 그 보고 줄의 자리. */
    record GameImport(int entry, GameSettings.Edit edit) {}

    private PaperConfigImport() {}

    // ------------------------------------------------------------------ 기동 진입점

    /** 기동 때 한 번 부른다. 실패해도 서버 기동을 막지 않는다(경고만). */
    public static void runIfNeeded(Path serverDir, Path furnaceProps) {
        String mode = System.getProperty(MODE_PROPERTY, "auto").strip().toLowerCase(Locale.ROOT);
        if (mode.equals("off")) return;
        Path report = serverDir.resolve(REPORT_FILE);
        boolean force = mode.equals("force");
        if (!force && Files.exists(report)) return;
        try {
            Result r = analyzeAndApply(serverDir, furnaceProps, report);
            if (r != null) logSummary(r, report);
        } catch (IOException | RuntimeException e) {
            log.warn(Lang.t("paperimport.import-failed"), e);
        }
    }

    /** 파일이 없으면 null(아무것도 쓰지 않는다). */
    static Result analyzeAndApply(Path serverDir, Path furnaceProps, Path report) throws IOException {
        Map<String, Path> found = detect(serverDir);
        if (found.isEmpty() && !Files.exists(serverDir.resolve(LEGACY_PAPER))) return null;
        Properties existing = new Properties();
        if (Files.isRegularFile(furnaceProps)) {
            try (InputStream in = Files.newInputStream(furnaceProps)) {
                existing.load(in);
            }
        }
        Result r = analyze(found, existing, levelName(serverDir));
        List<String> extra = new ArrayList<>();
        if (Files.exists(serverDir.resolve(LEGACY_PAPER))) {
            extra.add(Lang.t("paperimport.legacy-paper-yml", MODE_PROPERTY));
        }
        // furnace.properties 먼저, 보고서는 나중 — 쓰기에 실패하면 보고서가 없어 다음 기동 때 다시 시도한다.
        if (!r.toWrite().isEmpty()) appendProperties(furnaceProps, r, found.keySet());
        if (!r.game().isEmpty()) writeGame(serverDir.resolve("furnace.yml"), r);
        Files.writeString(report, render(r, extra), StandardCharsets.UTF_8);
        return r;
    }

    /** 게임 값을 furnace.yml 에 쓰고, 못 적은 줄은 보고서에 그렇게 남긴다. */
    private static void writeGame(Path file, Result r) throws IOException {
        List<GameSettings.Edit> edits = new ArrayList<>();
        for (GameImport g : r.game()) edits.add(g.edit());
        GameSettings.Imported done = GameSettings.importInto(file, edits);
        for (GameImport g : r.game()) {
            Entry e = r.entries().get(g.entry());
            String refused = done.refused().get(g.edit());
            if (refused != null) r.entries().set(g.entry(), new Entry(Kind.IGNORED, e.file(), e.key(), e.value(), e.target(), refused));
            else if (done.kept().contains(g.edit()))
                r.entries().set(g.entry(), new Entry(Kind.KEPT, e.file(), e.key(), e.value(), e.target(), Lang.t("paperimport.game-kept")));
        }
    }

    /** server.properties 의 level-name(없거나 못 읽으면 바닐라 기본 world). */
    static String levelName(Path serverDir) {
        Path f = serverDir.resolve("server.properties");
        if (!Files.isRegularFile(f)) return "world";
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
        } catch (IOException | RuntimeException e) {
            return "world";
        }
        String n = p.getProperty("level-name", "world").strip();
        return n.isEmpty() ? "world" : n;
    }

    /** 서버 폴더에서 읽을 수 있는 파일(라벨 → 경로). */
    static Map<String, Path> detect(Path serverDir) {
        Map<String, Path> out = new LinkedHashMap<>();
        for (String label : ORDER) {
            Path p = serverDir.resolve(FILES.get(label));
            if (Files.isRegularFile(p)) out.put(label, p);
        }
        return out;
    }

    private static void logSummary(Result r, Path report) {
        log.info(Lang.t("paperimport.summary", r.count(Kind.IMPORTED), r.count(Kind.KEPT), r.count(Kind.DEFAULT), r.count(Kind.MANUAL),
                r.count(Kind.UNSUPPORTED), r.count(Kind.UNKNOWN), report.toAbsolutePath().normalize()));
        for (Entry e : r.entries()) {
            if (e.kind == Kind.IMPORTED) log.info("  {} {} → {}", e.file, e.key, e.target);
        }
        int shown = 0;
        for (Entry e : r.entries()) {
            if (e.kind != Kind.MANUAL) continue;
            if (shown++ >= 8) {
                log.warn("  {}", Lang.t("paperimport.more-manual"));
                break;
            }
            log.warn("  {}", Lang.t("paperimport.manual-line", e.file, e.key, e.note));
        }
        for (String f : r.filesFailed().keySet()) log.warn("  {}", Lang.t("paperimport.file-unreadable", f, r.filesFailed().get(f)));
    }

    // ------------------------------------------------------------------ 분석 (파일 쓰기 없음)

    /** 읽을 파일들(라벨 → 경로)과 지금의 furnace.properties 내용으로 무엇을 옮길지 정한다. */
    static Result analyze(Map<String, Path> files, Properties existing) { return analyze(files, existing, "world"); }

    /** levelName: server.properties level-name(bukkit.yml worlds.<이름> 중 기본 세 월드를 가린다). */
    static Result analyze(Map<String, Path> files, Properties existing, String levelName) {
        Analyzer a = new Analyzer(existing);
        a.levelName = levelName;
        for (var e : files.entrySet()) a.load(e.getKey(), e.getValue());
        a.rules();
        return a.result();
    }

    static final class Analyzer {
        final Properties existing;
        String levelName = "world";
        final Map<String, ConfigSection> docs = new LinkedHashMap<>();
        final List<String> filesRead = new ArrayList<>();
        final Map<String, String> filesFailed = new LinkedHashMap<>();
        final List<Entry> entries = new ArrayList<>();
        final Map<String, String> toWrite = new LinkedHashMap<>();
        final Map<String, Set<String>> covered = new LinkedHashMap<>();
        final List<GameImport> game = new ArrayList<>();

        Analyzer(Properties existing) { this.existing = existing; }

        void load(String label, Path path) {
            try {
                docs.put(label, org.domi.furnace.api.config.Config.load(path).root());
                filesRead.add(label);
            } catch (IOException | RuntimeException e) {
                // 문법 오류 메시지는 문제 줄 원문을 담는데 그 줄이 비밀키일 수 있다 — 줄·칸 번호와 설명만 남긴다.
                filesFailed.put(label, e instanceof org.domi.furnace.api.config.ConfigParseException pe
                        ? Lang.t("paperimport.yaml-position", pe.detail(), pe.line(), pe.column())
                        : e.getClass().getSimpleName());
            }
        }

        Result result() { return new Result(filesRead, filesFailed, entries, toWrite, game); }

        // ---- 값 읽기 도우미

        boolean has(String file, String key) {
            ConfigSection d = docs.get(file);
            return d != null && d.contains(key, true);
        }

        /** 값을 읽고 "처리했다"고 표시한다(없으면 null). 섹션이면 null. */
        Object val(String file, String key) {
            ConfigSection d = docs.get(file);
            if (d == null || !d.contains(key, true)) return null;
            covered.computeIfAbsent(file, f -> new LinkedHashSet<>()).add(key);
            Object v = d.get(key);
            return v instanceof ConfigSection ? null : v;
        }

        static Long asLong(Object v) {
            if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) return ((Number) v).longValue();
            if ((v instanceof Double || v instanceof Float) && ((Number) v).doubleValue() == Math.rint(((Number) v).doubleValue())
                    && Math.abs(((Number) v).doubleValue()) < 9e18) return ((Number) v).longValue();
            if (v instanceof String s) {
                try {
                    return Long.parseLong(s.strip());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }

        static Boolean asBool(Object v) {
            if (v instanceof Boolean b) return b;
            if (v instanceof String s) {
                if (s.strip().equalsIgnoreCase("true")) return true;
                if (s.strip().equalsIgnoreCase("false")) return false;
            }
            return null;
        }

        // ---- 항목 기록

        void add(Kind kind, String file, String key, Object value, String target, String note) {
            entries.add(new Entry(kind, file, key, fmt(key, value), target, note));
        }

        /** furnaceKey=furnaceValue 를 옮긴다. 이미 furnace.properties 나 앞선 규칙에 있으면 건드리지 않는다. */
        void imp(String file, String key, Object value, String furnaceKey, String furnaceValue, String note) {
            String line = furnaceKey + "=" + (isSecret(furnaceKey) ? "****" : furnaceValue);
            if (existing.containsKey(furnaceKey)) {
                add(Kind.KEPT, file, key, value, furnaceKey, Lang.t("paperimport.kept-existing", furnaceKey));
            } else if (toWrite.containsKey(furnaceKey)) {
                add(Kind.KEPT, file, key, value, furnaceKey, Lang.t("paperimport.kept-earlier", furnaceKey));
            } else {
                toWrite.put(furnaceKey, furnaceValue);
                add(Kind.IMPORTED, file, key, value, line, note);
            }
        }

        void keptDefault(String file, String key, Object value, String furnaceKey, String furnaceValue, String note) {
            add(Kind.DEFAULT, file, key, value, furnaceKey + "=" + furnaceValue, note);
        }

        void manual(String file, String key, Object value, String target, String note) {
            add(Kind.MANUAL, file, key, value, target, note);
        }

        void ignored(String file, String key, Object value, String note) {
            add(Kind.IGNORED, file, key, value, "", note);
        }

        /** 이 접두사 아래의 아직 처리 안 된 키를 한 줄로 묶어 기록한다(없으면 아무것도 안 한다). */
        void group(Kind kind, String file, String prefix, String target, String note) {
            ConfigSection d = docs.get(file);
            if (d == null) return;
            List<String> hit = new ArrayList<>();
            for (String k : leaves(d)) {
                if ((k.equals(prefix) || k.startsWith(prefix + ".")) && !isCovered(file, k)) hit.add(k);
            }
            if (hit.isEmpty()) return;
            for (String k : hit) covered.computeIfAbsent(file, f -> new LinkedHashSet<>()).add(k);
            String key = hit.size() == 1 ? hit.get(0) : prefix + ".*";
            String value = hit.size() == 1 ? fmt(hit.get(0), d.get(hit.get(0))) : Lang.t("paperimport.count-items", hit.size());
            entries.add(new Entry(kind, file, key, value, target, note));
        }

        void unsupported(String file, String prefix, String note) { group(Kind.UNSUPPORTED, file, prefix, "", note); }

        boolean isCovered(String file, String key) {
            Set<String> c = covered.get(file);
            return c != null && c.contains(key);
        }

        static List<String> leaves(ConfigSection d) {
            List<String> out = new ArrayList<>();
            for (String k : d.keys(true)) {
                Object v = d.get(k);
                if (!(v instanceof ConfigSection s) || s.isEmpty()) out.add(k);
            }
            return out;
        }

        // ---- 규칙

        void rules() {
            proxies();
            autosave();
            chunkUnload();
            ioThreads();
            itemValidation();
            permissions();
            PaperGameImport.rules(this);
            activationRange();
            entityHandles();
            worldGenerators();
            paperSettings();
            manualAndUnsupported();
            versionMarkers();
            unknown();
        }

        private void proxies() {
            Boolean bungee = asBool(val(SPIGOT, "settings.bungeecord"));
            Boolean velEnabled = asBool(val(PAPER_GLOBAL, "proxies.velocity.enabled"));
            Object secretRaw = val(PAPER_GLOBAL, "proxies.velocity.secret");
            String secret = secretRaw == null ? "" : String.valueOf(secretRaw).strip();
            val(PAPER_GLOBAL, "proxies.velocity.online-mode");
            Boolean proxyProtocol = asBool(val(PAPER_GLOBAL, "proxies.proxy-protocol"));
            Object bungeeOnline = val(PAPER_GLOBAL, "proxies.bungee-cord.online-mode");

            boolean velocityWanted = Boolean.TRUE.equals(velEnabled) && !secret.isEmpty();
            boolean existingBungee = "true".equalsIgnoreCase(existing.getProperty("bungeecord", "false").strip());
            if (Boolean.TRUE.equals(velEnabled)) {
                if (!secret.isEmpty() && existingBungee) {
                    manual(PAPER_GLOBAL, "proxies.velocity.secret", secretRaw, "velocity-secret",
                            Lang.t("paperimport.bungee-present-blocks-velocity"));
                } else if (secret.isEmpty()) {
                    manual(PAPER_GLOBAL, "proxies.velocity.secret", secretRaw, "velocity-secret",
                            Lang.t("paperimport.velocity-secret-empty"));
                } else {
                    imp(PAPER_GLOBAL, "proxies.velocity.secret", secretRaw, "velocity-secret", secret,
                            Lang.t("paperimport.velocity-modern-forwarding"));
                }
            } else if (velEnabled != null && !secret.isEmpty()) {
                ignored(PAPER_GLOBAL, "proxies.velocity.secret", secretRaw, Lang.t("paperimport.proxies-velocity-secret"));
            }

            if (Boolean.TRUE.equals(bungee)) {
                String curSecret = existing.getProperty("velocity-secret", "").strip();
                boolean velocityActive = !curSecret.isEmpty() || toWrite.containsKey("velocity-secret") || velocityWanted;
                if (velocityActive) {
                    manual(SPIGOT, "settings.bungeecord", true, "bungeecord",
                            Lang.t("paperimport.velocity-and-bungee-conflict"));
                } else {
                    imp(SPIGOT, "settings.bungeecord", true, "bungeecord", "true",
                            Lang.t("paperimport.bungee-legacy-forwarding"));
                }
            } else if (bungee != null) {
                keptDefault(SPIGOT, "settings.bungeecord", bungee, "bungeecord", "false", Lang.t("paperimport.bungee-off-default"));
            }

            if (Boolean.TRUE.equals(proxyProtocol)) {
                imp(PAPER_GLOBAL, "proxies.proxy-protocol", true, "proxy-protocol", "true",
                        Lang.t("paperimport.proxy-protocol-trusted-hint"));
            } else if (proxyProtocol != null) {
                keptDefault(PAPER_GLOBAL, "proxies.proxy-protocol", proxyProtocol, "proxy-protocol", "false", Lang.t("paperimport.proxy-protocol-off-default"));
            }

            if (bungeeOnline != null) {
                boolean behindProxy = toWrite.containsKey("bungeecord") || toWrite.containsKey("velocity-secret") || existingBungee
                        || !existing.getProperty("velocity-secret", "").isBlank();
                if (behindProxy) {
                    manual(PAPER_GLOBAL, "proxies.bungee-cord.online-mode", bungeeOnline, "server.properties online-mode",
                            Lang.t("paperimport.server-properties-online-mode"));
                } else {
                    ignored(PAPER_GLOBAL, "proxies.bungee-cord.online-mode", bungeeOnline, Lang.t("paperimport.proxies-bungee-cord-online-mode"));
                }
            }
        }

        private void autosave() {
            Object pv = val(PAPER_WORLD, "chunks.auto-save-interval");
            Object bv = val(BUKKIT, "ticks-per.autosave");
            Long p = asLong(pv);
            Long b = asLong(bv);
            String key;
            String file;
            Object raw;
            long ticks;
            if (p != null && p > 0) {
                key = "chunks.auto-save-interval"; file = PAPER_WORLD; raw = pv; ticks = p;
                if (bv != null) ignored(BUKKIT, "ticks-per.autosave", bv, Lang.t("paperimport.autosave-world-wins"));
            } else if (b != null && b > 0) {
                key = "ticks-per.autosave"; file = BUKKIT; raw = bv; ticks = b;
                if (pv != null && p == null) ignored(PAPER_WORLD, "chunks.auto-save-interval", pv, Lang.t("paperimport.autosave-follows-bukkit"));
            } else {
                if (pv != null) ignored(PAPER_WORLD, "chunks.auto-save-interval", pv, Lang.t("paperimport.autosave-bad-world-value"));
                if (bv != null) ignored(BUKKIT, "ticks-per.autosave", bv, Lang.t("paperimport.autosave-bad-bukkit-value"));
                return;
            }
            if (ticks > Integer.MAX_VALUE) {
                ignored(file, key, raw, Lang.t("paperimport.too-large"));
            } else if (ticks == PAPER_DEFAULT_AUTOSAVE_TICKS) {
                keptDefault(file, key, raw, "autosave-ticks", "6000", Lang.t("paperimport.autosave-same-default"));
            } else {
                imp(file, key, raw, "autosave-ticks", Long.toString(ticks), Lang.t("paperimport.autosave-label"));
            }
        }

        private void chunkUnload() {
            Object raw = val(PAPER_WORLD, "chunks.delay-chunk-unloads-by");
            if (raw == null) return;
            Long ticks = durationTicks(raw);
            if (ticks == null || ticks < 1 || ticks > Integer.MAX_VALUE) {
                manual(PAPER_WORLD, "chunks.delay-chunk-unloads-by", raw, "chunk-eviction-grace-ticks",
                        Lang.t("paperimport.grace-bad-duration"));
            } else if (ticks == PAPER_DEFAULT_UNLOAD_DELAY_TICKS) {
                keptDefault(PAPER_WORLD, "chunks.delay-chunk-unloads-by", raw, "chunk-eviction-grace-ticks", "200",
                        Lang.t("paperimport.grace-same-default"));
            } else {
                imp(PAPER_WORLD, "chunks.delay-chunk-unloads-by", raw, "chunk-eviction-grace-ticks", Long.toString(ticks),
                        Lang.t("paperimport.grace-label"));
            }
        }

        private void ioThreads() {
            Object raw = val(PAPER_GLOBAL, "chunk-system.io-threads");
            if (raw == null) return;
            Long n = asLong(raw);
            if (n == null) {
                manual(PAPER_GLOBAL, "chunk-system.io-threads", raw, "io-threads", Lang.t("paperimport.io-threads-not-number"));
            } else if (n <= 0) {
                keptDefault(PAPER_GLOBAL, "chunk-system.io-threads", raw, "io-threads", "4", Lang.t("paperimport.io-threads-auto"));
            } else if (n > Integer.MAX_VALUE) {
                ignored(PAPER_GLOBAL, "chunk-system.io-threads", raw, Lang.t("paperimport.io-threads-too-large"));
            } else {
                imp(PAPER_GLOBAL, "chunk-system.io-threads", raw, "io-threads", Long.toString(n), Lang.t("paperimport.io-threads-label"));
            }
        }

        private static final int MAX_ITEM_LIMIT = 1_000_000;

        /** bukkit.yml settings.permissions-file · paper-global misc.load-permissions-yml-before-plugins → 호환 계층 같은 뜻 키. */
        private void permissions() {
            Object file = val(BUKKIT, "settings.permissions-file");
            if (file != null) {
                String f = String.valueOf(file).strip();
                if (f.isEmpty() || f.equals("permissions.yml")) {
                    keptDefault(BUKKIT, "settings.permissions-file", file, "plugins.compat.permissions-file", "permissions.yml", Lang.t("paperimport.same-as-furnace-default"));
                } else {
                    imp(BUKKIT, "settings.permissions-file", file, "plugins.compat.permissions-file", f, Lang.t("paperimport.permissions-file-label"));
                }
            }
            Object update = val(BUKKIT, "settings.update-folder");
            if (update != null) {
                String u = String.valueOf(update).strip();
                if (u.equals("update")) keptDefault(BUKKIT, "settings.update-folder", update, "plugins.update-folder", "update", Lang.t("paperimport.same-as-furnace-default"));
                else imp(BUKKIT, "settings.update-folder", update, "plugins.update-folder", u, Lang.t("paperimport.update-folder-label"));
            }
            Object before = val(PAPER_GLOBAL, "misc.load-permissions-yml-before-plugins");
            if (before != null) {
                Boolean b = asBool(before);
                if (b == null) {
                    manual(PAPER_GLOBAL, "misc.load-permissions-yml-before-plugins", before, "plugins.compat.permissions-before-plugins", Lang.t("paperimport.not-a-bool"));
                } else if (b) {
                    keptDefault(PAPER_GLOBAL, "misc.load-permissions-yml-before-plugins", before, "plugins.compat.permissions-before-plugins", "true", Lang.t("paperimport.same-as-furnace-default"));
                } else {
                    imp(PAPER_GLOBAL, "misc.load-permissions-yml-before-plugins", before, "plugins.compat.permissions-before-plugins", "false", Lang.t("paperimport.permissions-before-plugins-label"));
                }
            }
        }

        private void itemValidation() {
            itemLimit("item-validation.display-name", "limits.item.display-name", 8192, Lang.t("paperimport.limits-item-display-name"));
            itemLimit("item-validation.loc-name", "limits.item.item-name", 8192, Lang.t("paperimport.limits-item-item-name"));
            itemLimit("item-validation.lore-line", "limits.item.lore-line", 8192, Lang.t("paperimport.limits-item-lore-line"));
            itemLimit("item-validation.book.author", "limits.item.book-author", 8192, Lang.t("paperimport.limits-item-book-author"));
            itemLimit("item-validation.book.page", "limits.item.book-page", 16384, Lang.t("paperimport.limits-item-book-page"));
        }

        private void useWindow() {
            String key = "spam-limiter.incoming-packet-threshold", target = "limits.use-window-ms";
            Object raw = val(PAPER_GLOBAL, key);
            if (raw == null) return;
            Long n = asLong(raw);
            if (n == null) {
                manual(PAPER_GLOBAL, key, raw, target, Lang.t("paperimport.not-a-number"));
                return;
            }
            String value = Long.toString(Math.clamp(n, 0, 60_000));   // Paper 는 0 이하면 아무것도 버리지 않는다
            if (value.equals("300")) keptDefault(PAPER_GLOBAL, key, raw, target, value, Lang.t("paperimport.use-window"));
            else imp(PAPER_GLOBAL, key, raw, target, value, Lang.t("paperimport.use-window"));
        }

        /** Paper 의 수 하나를 {@code furnaceKey} 로 옮긴다(0 이하는 끔). {@code scale} 은 Paper 값에 곱하는 수. */
        private void plainLimit(String key, String furnaceKey, double scale, long min, long max, String def, String note) {
            Object raw = val(PAPER_GLOBAL, key);
            if (raw == null) return;
            double n;
            try {
                n = Double.parseDouble(raw.toString().strip());
            } catch (NumberFormatException e) {
                manual(PAPER_GLOBAL, key, raw, furnaceKey, Lang.t("paperimport.not-a-number"));
                return;
            }
            String value = Long.toString(Math.clamp(Math.round(n * scale), min, max));
            if (value.equals(def)) keptDefault(PAPER_GLOBAL, key, raw, furnaceKey, value, note);
            else imp(PAPER_GLOBAL, key, raw, furnaceKey, value, note);
        }

        private void itemLimit(String key, String furnaceKey, long paperDefault, String note) {
            Object raw = val(PAPER_GLOBAL, key);
            if (raw == null) return;
            Long n = asLong(raw);
            if (n == null) {
                manual(PAPER_GLOBAL, key, raw, furnaceKey, Lang.t("paperimport.not-a-number"));
            } else if (n == paperDefault) {
                keptDefault(PAPER_GLOBAL, key, raw, furnaceKey, Long.toString(n),
                        Lang.t("paperimport.item-limit-same-default"));
            } else if (n <= 0 || n > MAX_ITEM_LIMIT) {
                ignored(PAPER_GLOBAL, key, raw, Lang.t("paperimport.item-limit-range", MAX_ITEM_LIMIT));
            } else {
                imp(PAPER_GLOBAL, key, raw, furnaceKey, Long.toString(n), note + " " + Lang.t("paperimport.tighter-than-vanilla"));
            }
        }

        /**
         * spigot.yml world-settings.default.entity-activation-range.* → furnace.properties 같은 이름(D11). 기본과 같은 값은 옮기지 않는다.
         * 다른 월드의 값은 Furnace 에 월드별 키가 없어 수동 안내만.
         */
        private void activationRange() {
            String base = "world-settings.default.entity-activation-range.";
            String ear = EntityActivationSettings.PREFIX;
            for (String[] k : EntityActivationSettings.INT_KEYS) {
                Object v = val(SPIGOT, base + k[0]);
                if (v == null) continue;
                Long n = asLong(v);
                if (n == null || n != (int) (long) n) ignored(SPIGOT, base + k[0], v, Lang.t("paperimport.not-an-integer"));
                else if (String.valueOf(n).equals(k[1])) keptDefault(SPIGOT, base + k[0], v, ear + k[0], k[1], Lang.t("paperimport.same-as-furnace-default"));
                else imp(SPIGOT, base + k[0], v, ear + k[0], String.valueOf(n), Lang.t("paperimport.activation-range-label"));
            }
            // 순수 Spigot 에는 주민·물 동물·나는 적대 몹 종류(villagers·water·flying-monsters 키)가 없다: 주민·물 동물은 animals 범위(PathfinderMob),
            // 가스트·팬텀은 misc 범위(Monster 도 PathfinderMob 도 아님)를 쓴다. Paper 가 만든 파일은 세 키를 늘 적어 두므로 위에서 그대로 옮겨진다.
            Long animals = asLong(val(SPIGOT, base + "animals")), misc = asLong(val(SPIGOT, base + "misc"));
            if (animals != null || misc != null || val(SPIGOT, base + "monsters") != null) {   // Spigot 활성 범위 절이 있는 파일만
                long a = animals != null ? animals : 32, m = misc != null ? misc : 16;   // Spigot 기본
                spigotOnly(base, "villagers", "animals", a, EntityActivationSettings.DEFAULT.villagers(), Lang.t("paperimport.spigot-villagers-by-animals"));
                spigotOnly(base, "water", "animals", a, EntityActivationSettings.DEFAULT.water(), Lang.t("paperimport.spigot-water-by-animals"));
                spigotOnly(base, "flying-monsters", "misc", m, EntityActivationSettings.DEFAULT.flyingMonsters(), Lang.t("paperimport.spigot-flying-by-misc"));
            }
            for (String[] k : EntityActivationSettings.BOOL_KEYS) {
                Object v = val(SPIGOT, base + k[0]);
                if (v == null) continue;
                Boolean b = asBool(v);
                if (b == null) ignored(SPIGOT, base + k[0], v, Lang.t("paperimport.not-a-bool"));
                else if (String.valueOf(b).equals(k[1])) keptDefault(SPIGOT, base + k[0], v, ear + k[0], k[1], Lang.t("paperimport.activation-bool-same-default"));
                else imp(SPIGOT, base + k[0], v, ear + k[0], String.valueOf(b), Lang.t("paperimport.activation-bool-label"));
            }
            ConfigSection ws = docs.get(SPIGOT) == null ? null : docs.get(SPIGOT).getSection("world-settings");
            if (ws == null) return;
            for (String world : ws.keys(false)) {
                if (world.equals("default")) continue;
                group(Kind.MANUAL, SPIGOT, "world-settings." + world + ".entity-activation-range", ear + "*",
                        Lang.t("paperimport.entity-activation-range"));
            }
        }

        /**
         * 엔티티 손잡이(T-122): spigot.yml merge-radius.*·entity-tracking-range.*, paper-world-defaults.yml collisions.max-entity-collisions·allow-player-cramming-damage
         * (없으면 옛 spigot.yml max-entity-collisions — Paper MaxEntityCollisionsInitializer 와 같은 순서) → furnace.properties 같은 이름.
         * Furnace 기본(= Paper 1.20.1 기본)과 같은 값은 옮기지 않는다. 다른 월드의 값은 월드별 키가 없어 수동 안내만.
         */
        private void entityHandles() {
            String base = "world-settings.default.";
            for (String k : new String[]{EntityHandleSettings.ITEM_MERGE, EntityHandleSettings.EXP_MERGE}) {
                Object v = val(SPIGOT, base + k);
                if (v == null) continue;
                Double d = asDouble(v);
                double def = k.equals(EntityHandleSettings.ITEM_MERGE) ? EntityHandleSettings.DEFAULT.itemMerge() : EntityHandleSettings.DEFAULT.expMerge();
                String defText = fmtNum(def);
                if (d == null || (k.equals(EntityHandleSettings.ITEM_MERGE) && d < 0)) ignored(SPIGOT, base + k, v, Lang.t("paperimport.merge-bad-value"));
                else if (d == def) keptDefault(SPIGOT, base + k, v, k, defText, Lang.t("paperimport.merge-same-default"));
                else imp(SPIGOT, base + k, v, k, fmtNum(d), Lang.t("paperimport.merge-label"));
            }
            String col = EntityHandleSettings.MAX_COLLISIONS;
            Object pv = val(PAPER_WORLD, col);
            Object sv = val(SPIGOT, base + "max-entity-collisions");
            String file = pv != null ? PAPER_WORLD : SPIGOT;
            String key = pv != null ? col : base + "max-entity-collisions";
            Object v = pv != null ? pv : sv;
            if (pv == null && sv != null && asLong(sv) != null && asLong(sv) < 0) {
                ignored(SPIGOT, key, sv, Lang.t("paperimport.collisions-old-key-negative"));
            } else if (pv != null && sv != null) {
                ignored(SPIGOT, base + "max-entity-collisions", sv, Lang.t("paperimport.world-defaults-wins", col));
            }
            if (v != null && !(pv == null && sv != null && asLong(sv) != null && asLong(sv) < 0)) {
                Long n = asLong(v);
                if (n == null || n != (int) (long) n) ignored(file, key, v, Lang.t("paperimport.collisions-not-integer"));
                else if (n == EntityHandleSettings.DEFAULT.maxEntityCollisions()) keptDefault(file, key, v, col, String.valueOf(n), Lang.t("paperimport.collisions-same-default"));
                else if (n <= 0) imp(file, key, v, col, "0", Lang.t("paperimport.collisions-zero-means-no-push"));
                else imp(file, key, v, col, String.valueOf(n), Lang.t("paperimport.collisions-label"));
            }
            Object cv = val(PAPER_WORLD, EntityHandleSettings.PLAYER_CRAMMING);
            if (cv != null) {
                Boolean b = asBool(cv);
                if (b == null) ignored(PAPER_WORLD, EntityHandleSettings.PLAYER_CRAMMING, cv, Lang.t("paperimport.cramming-not-bool"));
                else if (!b) keptDefault(PAPER_WORLD, EntityHandleSettings.PLAYER_CRAMMING, cv, EntityHandleSettings.PLAYER_CRAMMING, "false", Lang.t("paperimport.cramming-same-default"));
                else imp(PAPER_WORLD, EntityHandleSettings.PLAYER_CRAMMING, cv, EntityHandleSettings.PLAYER_CRAMMING, "true", Lang.t("paperimport.cramming-label"));
            }
            for (String[] k : EntityHandleSettings.TRACKING_KEYS) {
                String sk = base + "entity-tracking-range." + k[0];
                Object tv = val(SPIGOT, sk);
                if (tv == null) continue;
                Long n = asLong(tv);
                if (n == null || n != (int) (long) n || n < 0) ignored(SPIGOT, sk, tv, Lang.t("paperimport.tracking-bad-value"));
                else if (String.valueOf(n).equals(k[1])) keptDefault(SPIGOT, sk, tv, EntityHandleSettings.TRACKING + k[0], k[1], Lang.t("paperimport.tracking-same-default"));
                else imp(SPIGOT, sk, tv, EntityHandleSettings.TRACKING + k[0], String.valueOf(n), Lang.t("paperimport.tracking-label"));
            }
            ConfigSection ws = docs.get(SPIGOT) == null ? null : docs.get(SPIGOT).getSection("world-settings");
            if (ws == null) return;
            for (String world : ws.keys(false)) {
                if (world.equals("default")) continue;
                for (String g : new String[]{"merge-radius", "entity-tracking-range", "max-entity-collisions"}) {
                    group(Kind.MANUAL, SPIGOT, "world-settings." + world + "." + g, "merge-radius.*·entity-tracking-range.*·" + col,
                            Lang.t("paperimport.merge-radius-entity-tracking-range"));
                }
            }
        }

        static Double asDouble(Object v) {
            if (v instanceof Number n) return Double.isFinite(n.doubleValue()) ? n.doubleValue() : null;
            if (v instanceof String str) {
                try {
                    double d = Double.parseDouble(str.strip());
                    return Double.isFinite(d) ? d : null;
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }

        /** 2.5 → "2.5", 3.0 → "3" (furnace.properties 에 읽기 쉽게). */
        static String fmtNum(double d) {
            return d == Math.rint(d) && Math.abs(d) < 1e15 ? Long.toString((long) d) : Double.toString(d);
        }

        /** 순수 Spigot 파일에 없는 Paper 종류 키를 Spigot 이 실제로 쓰는 범위(from 키 값)로 적는다 — Furnace 기본과 같으면 적지 않는다. */
        private void spigotOnly(String base, String key, String from, long value, int furnaceDefault, String why) {
            if (val(SPIGOT, base + key) != null || value != (int) value || value == furnaceDefault) return;
            imp(SPIGOT, base + from, value, EntityActivationSettings.PREFIX + key, String.valueOf(value),
                    Lang.t("paperimport.spigot-missing-key", key, why));
        }

        /**
         * bukkit.yml worlds.<이름>.generator·biome-provider → 기본 세 월드(level-name·_nether·_the_end)는 world-generator.<차원>·world-biome-provider.<차원>
         * (T-219), 그 밖의 이름은 world-generator.name.<이름>·world-biome-provider.name.<이름>(T-222 — Paper 는 플러그인이 그 이름으로 생성기 없이
         * createWorld 할 때 쓴다). 이름은 Bukkit 설정 경로 그대로라 점이 든 이름은 중첩 칸으로 적혀도 같은 이름이 된다(MemorySection 경로 규칙).
         * 값은 Bukkit getString 처럼 숫자·불리언도 글자로 읽는다.
         */
        private void worldGenerators() {
            ConfigSection d = docs.get(BUKKIT);
            if (d == null) return;
            for (String leaf : leaves(d)) {
                if (!leaf.startsWith("worlds.")) continue;
                String rest = leaf.substring("worlds.".length());
                for (String[] kv : new String[][] {{"generator", "world-generator."}, {"biome-provider", "world-biome-provider."}}) {
                    String suffix = "." + kv[0];
                    if (!rest.endsWith(suffix) || rest.length() == suffix.length()) continue;
                    String world = rest.substring(0, rest.length() - suffix.length());
                    String furnaceKey = null;
                    for (String dim : org.domi.furnace.server.world.WorldSettings.DIMENSIONS) {
                        if (world.equals(org.domi.furnace.server.world.DefaultWorldGenerators.worldName(levelName, "minecraft:" + dim))) furnaceKey = kv[1] + dim;
                    }
                    boolean defaultWorld = furnaceKey != null;
                    if (furnaceKey == null) furnaceKey = kv[1] + "name." + world;
                    Object v = val(BUKKIT, leaf);
                    String spec = v instanceof String || v instanceof Number || v instanceof Boolean ? String.valueOf(v).strip() : null;
                    if (spec != null && !spec.isEmpty()) {
                        imp(BUKKIT, leaf, v, furnaceKey, spec, Lang.t(defaultWorld ? "paperimport.default-world-generator" : "paperimport.named-world-generator"));
                    } else if (v != null) {
                        ignored(BUKKIT, leaf, v, Lang.t("paperimport.default-world-generator-empty"));
                    }
                }
            }
        }

        /** spigot.yml messages·settings.attribute, bukkit.yml settings.shutdown-message·allow-end, paper-global·paper-world-defaults 의 같은 뜻 값 → PaperSettings 키. */
        private void paperSettings() {
            PaperSettings d = PaperSettings.DEFAULT;
            text(SPIGOT, "messages.whitelist", PaperSettings.WHITELIST, d.whitelistMessage());
            text(SPIGOT, "messages.server-full", PaperSettings.SERVER_FULL, d.serverFullMessage());
            text(SPIGOT, "messages.unknown-command", PaperSettings.UNKNOWN_COMMAND, d.unknownCommandMessage());
            text(SPIGOT, "messages.outdated-client", PaperSettings.OUTDATED_CLIENT, d.outdatedClientMessage());
            text(SPIGOT, "messages.outdated-server", PaperSettings.OUTDATED_SERVER, d.outdatedServerMessage());
            text(BUKKIT, "settings.shutdown-message", PaperSettings.SHUTDOWN, d.shutdownMessage());
            flag(BUKKIT, "settings.allow-end", PaperSettings.ALLOW_END, d.allowEnd());
            attributeLimit("settings.attribute.maxHealth.max", PaperSettings.MAX_HEALTH, d.maxHealth());
            attributeLimit("settings.attribute.movementSpeed.max", PaperSettings.MAX_MOVEMENT_SPEED, d.maxMovementSpeed());
            attributeLimit("settings.attribute.attackDamage.max", PaperSettings.MAX_ATTACK_DAMAGE, d.maxAttackDamage());
            flag(PAPER_GLOBAL, PaperSettings.NOTEBLOCK, PaperSettings.NOTEBLOCK, d.disableNoteblockUpdates());
            flag(PAPER_GLOBAL, PaperSettings.TRIPWIRE, PaperSettings.TRIPWIRE, d.disableTripwireUpdates());
            flag(PAPER_GLOBAL, PaperSettings.CHORUS, PaperSettings.CHORUS, d.disableChorusPlantUpdates());
            flag(PAPER_GLOBAL, PaperSettings.MUSHROOM, PaperSettings.MUSHROOM, d.disableMushroomBlockUpdates());
            flag(PAPER_GLOBAL, PaperSettings.PISTON_DUPE, PaperSettings.PISTON_DUPE, d.allowPistonDuplication());
            flag(PAPER_GLOBAL, PaperSettings.BOOK_SELECTORS, PaperSettings.BOOK_SELECTORS, d.resolveBookSelectors());
            flag(PAPER_WORLD, PaperSettings.CURE_DISCOUNT, PaperSettings.CURE_DISCOUNT, d.fixCureDiscount());
            flag(PAPER_WORLD, PaperSettings.PHANTOM_CREATIVE, PaperSettings.PHANTOM_CREATIVE, d.phantomsSkipCreative());
            flag(PAPER_WORLD, PaperSettings.PHANTOM_INSOMNIA, PaperSettings.PHANTOM_INSOMNIA, d.phantomsOnlyInsomniacs());
            number(PAPER_WORLD, PaperSettings.INSOMNIA_TICKS, PaperSettings.INSOMNIA_TICKS, d.insomniaStartTicks(), 0, Integer.MAX_VALUE);
            number(SPIGOT, "settings.moved-too-quickly-multiplier", PaperSettings.MOVED_TOO_QUICKLY, d.movedTooQuicklyMultiplier(), 0, 1.0e9);
            number(SPIGOT, "settings.moved-wrongly-threshold", PaperSettings.MOVED_WRONGLY, d.movedWronglyThreshold(), 0, 1.0e9);
            flag(SPIGOT, "players.disable-saving", PaperSettings.PLAYER_SAVING, d.disablePlayerSaving());
            flag(SPIGOT, "stats.disable-saving", PaperSettings.STAT_SAVING, d.disableStatSaving());
            flag(SPIGOT, "advancements.disable-saving", PaperSettings.ADVANCEMENT_SAVING, d.disableAdvancementSaving());
            number(PAPER_GLOBAL, "misc.max-joins-per-tick", PaperSettings.MAX_JOINS, d.maxJoinsPerTick(), 0, 1.0e9);
            number(SPIGOT, "settings.sample-count", PaperSettings.SAMPLE_COUNT, d.sampleCount(), 0, 1.0e9);
            flag(SPIGOT, "commands.log", PaperSettings.LOG_COMMANDS, d.logCommands());
            commaList(SPIGOT, "commands.spam-exclusions", PaperSettings.SPAM_EXCLUSIONS, d.spamExclusions());
            flag(SPIGOT, "commands.silent-commandblock-console", PaperSettings.SILENT_COMMAND_BLOCKS, d.silentCommandBlockConsole());
            flag(SPIGOT, "settings.log-villager-deaths", PaperSettings.LOG_VILLAGER_DEATHS, d.logVillagerDeaths());
            flag(SPIGOT, "settings.log-named-deaths", PaperSettings.LOG_NAMED_DEATHS, d.logNamedDeaths());

            miniMessage("messages.kick.authentication-servers-down", PaperSettings.AUTH_DOWN, "<lang:multiplayer.disconnect.authservers_down>");
            miniMessage("messages.kick.connection-throttle", PaperSettings.THROTTLED, "Connection throttled! Please wait before reconnecting.");
            miniMessage("messages.kick.flying-player", PaperSettings.FLYING, "<lang:multiplayer.disconnect.flying>");
            miniMessage("messages.kick.flying-vehicle", PaperSettings.FLYING_RIDE, "<lang:multiplayer.disconnect.flying>");
            miniMessage("messages.no-permission", PaperSettings.NO_PERMISSION,
                    "<red>I'm sorry, but you do not have permission to perform this command. Please contact the server administrators if you believe that this is in error.");
            Object overLimit = val(PAPER_GLOBAL, "packet-limiter.kick-message");
            if (overLimit != null) miniMessage("packet-limiter.kick-message", PaperSettings.TOO_MANY_PACKETS, "<red><lang:disconnect.exceeded_packet_rate>");
            flag(PAPER_GLOBAL, PaperSettings.QUIT_DISPLAY_NAME, PaperSettings.QUIT_DISPLAY_NAME, d.displayNameInQuit());
            flag(PAPER_GLOBAL, PaperSettings.TIME_ALL_WORLDS, PaperSettings.TIME_ALL_WORLDS, d.timeAllWorlds());
            flag(PAPER_GLOBAL, PaperSettings.SUGGEST_NAMES, PaperSettings.SUGGEST_NAMES, d.suggestPlayersOnNull());
            flag(PAPER_GLOBAL, PaperSettings.NAME_CHECK, PaperSettings.NAME_CHECK, d.usernameValidation());
            Object compression = val(PAPER_GLOBAL, "misc.compression-level");
            if ("default".equals(String.valueOf(compression))) {
                keptDefault(PAPER_GLOBAL, "misc.compression-level", compression, PaperSettings.COMPRESSION_LEVEL, "-1", Lang.t("paperimport.same-as-furnace-default"));
            } else {
                number(PAPER_GLOBAL, "misc.compression-level", PaperSettings.COMPRESSION_LEVEL, d.compressionLevel(), -1, 9);
            }
            Object netty = val(SPIGOT, "settings.netty-threads");
            if (netty instanceof Number n && n.intValue() == 4) {   // Spigot 이 파일에 적어 두는 기본값: Furnace 는 코어 수에 맞춘다
                keptDefault(SPIGOT, "settings.netty-threads", netty, PaperSettings.NETTY_THREADS, "0", Lang.t("paperimport.netty-default"));
            } else {
                number(SPIGOT, "settings.netty-threads", PaperSettings.NETTY_THREADS, d.nettyThreads(), 0, 1024);
            }
            flag(BUKKIT, "settings.warn-on-overload", PaperSettings.WARN_OVERLOAD, d.warnOnOverload());
            flag(BUKKIT, "settings.query-plugins", PaperSettings.QUERY_PLUGINS, d.queryPlugins());
            text(BUKKIT, "settings.minimum-api", PaperSettings.MINIMUM_API, d.minimumApi());
            number(PAPER_GLOBAL, "player-auto-save.rate", PaperSettings.PLAYER_SAVE_RATE, d.playerSaveRate(), -1, Integer.MAX_VALUE);
            flag(PAPER_GLOBAL, PaperSettings.CONSOLE_ALL, PaperSettings.CONSOLE_ALL, d.consoleAllPermissions());
            number(SPIGOT, "settings.user-cache-size", PaperSettings.USER_CACHE_SIZE, d.userCacheSize(), 0, Integer.MAX_VALUE);
            flag(SPIGOT, "settings.save-user-cache-on-stop-only", PaperSettings.USER_CACHE_ON_STOP, d.userCacheOnStopOnly());
            forcedStats();
            lootables();
            flag(SPIGOT, "commands.send-namespaced", "commands.send-namespaced", true);
            Object tab = val(SPIGOT, "commands.tab-complete");
            if (tab instanceof Number n) {
                if (n.intValue() < 0) imp(SPIGOT, "commands.tab-complete", n, PaperSettings.TAB_COMPLETE, "false", Lang.t("paperimport.same-meaning"));
                else keptDefault(SPIGOT, "commands.tab-complete", n, PaperSettings.TAB_COMPLETE, "true", Lang.t("paperimport.same-as-furnace-default"));
            }
            commaList(SPIGOT, "advancements.disabled", PaperSettings.DISABLED_ADVANCEMENTS, d.disabledAdvancements());
            flag(PAPER_GLOBAL, PaperSettings.ALT_LUCK, PaperSettings.ALT_LUCK, d.alternativeLuck());
        }

        /** paper-world-defaults lootables.*(전리품 상자 다시 채우기) → 같은 이름의 furnace.properties 키. */
        private void lootables() {
            for (String[] row : LootableSettings.KEYS) {
                String key = LootableSettings.PREFIX + row[0];
                switch (row[1]) {
                    case "ON/OFF" -> flag(PAPER_WORLD, key, key, Boolean.parseBoolean(row[2]));
                    case "number" -> number(PAPER_WORLD, key, key, Double.parseDouble(row[2]), -1, Integer.MAX_VALUE);
                    default -> text(PAPER_WORLD, key, key, row[2]);
                }
            }
        }

        /** Paper 의 MiniMessage 문구: 기본값이면 그대로, 색·꾸밈 태그만 있으면 & 코드로 바꾸고, 그 밖의 태그는 직접 확인. */
        private void miniMessage(String key, String furnaceKey, String paperDefault) {
            Object raw = val(PAPER_GLOBAL, key);
            if (raw == null) return;
            String v = String.valueOf(raw);
            if (v.equals(paperDefault)) {
                keptDefault(PAPER_GLOBAL, key, raw, furnaceKey, "", Lang.t("paperimport.same-as-furnace-default"));
                return;
            }
            String converted = legacyColors(v);
            if (converted == null) manual(PAPER_GLOBAL, key, raw, furnaceKey, Lang.t("paperimport.minimessage"));
            else imp(PAPER_GLOBAL, key, raw, furnaceKey, converted, Lang.t("paperimport.same-meaning"));
        }

        private static final List<String> TAG_NAMES = List.of("black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
                "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white",
                "obfuscated", "bold", "strikethrough", "underlined", "italic", "reset");
        private static final String TAG_CODES = "0123456789abcdefklmnor";

        private static String legacyColors(String text) {
            String out = text.replace("<newline>", "\\n").replace("\n", "\\n");
            for (int i = 0; i < TAG_NAMES.size(); i++) {
                out = out.replace("<" + TAG_NAMES.get(i) + ">", "&" + TAG_CODES.charAt(i)).replace("</" + TAG_NAMES.get(i) + ">", "&r");
            }
            return out.indexOf('<') < 0 ? out : null;
        }

        /** paper-global packet-limiter: overrides 의 패킷별 규칙 → limits.packet-overrides. Paper 기본 규칙 둘은 옮기지 않는다. */
        private void packetOverrides() {
            String all = "packet-limiter.all-packets.";
            ConfigSection doc = docs.get(PAPER_GLOBAL);
            if (doc == null) return;
            if (packetRule(all, "KICK", 7.0, 500.0)) {
                for (String leaf : new String[] {"action", "interval", "max-packet-rate"}) {
                    Object v = val(PAPER_GLOBAL, all + leaf);
                    if (v != null) keptDefault(PAPER_GLOBAL, all + leaf, v, "connection.play.packets-per-second", "200", Lang.t("paperimport.same-as-furnace-default"));
                }
            }
            if (!(doc.get("packet-limiter.overrides") instanceof ConfigSection overrides)) return;
            StringBuilder out = new StringBuilder();
            for (String name : overrides.keys(false)) {
                String base = "packet-limiter.overrides." + name + ".";
                if (!(doc.get(base + "interval") instanceof Number interval && doc.get(base + "max-packet-rate") instanceof Number rate)
                        || !(interval.doubleValue() > 0 && rate.doubleValue() > 0)
                        || org.domi.furnace.server.net.ConnectionLimits.packetId(name) < 0) continue;   // 아래 packet-limiter 묶음이 직접 확인으로 남긴다
                String action = "DROP".equalsIgnoreCase(String.valueOf(val(PAPER_GLOBAL, base + "action"))) ? "drop" : "kick";
                val(PAPER_GLOBAL, base + "interval");
                val(PAPER_GLOBAL, base + "max-packet-rate");
                String rule = name + "=" + fmtNum(rate.doubleValue()) + "/" + fmtNum(interval.doubleValue()) + "/" + action;
                if (name.equals("ServerboundPlaceRecipePacket") && packetRule(base, "DROP", 4.0, 5.0)) {
                    keptDefault(PAPER_GLOBAL, base + "max-packet-rate", rate, "limits.packet-overrides", "", Lang.t("paperimport.place-recipe-default"));
                    continue;
                }
                if (!out.isEmpty()) out.append(',');
                out.append(rule);
            }
            if (!out.isEmpty()) imp(PAPER_GLOBAL, "packet-limiter.overrides", out.toString(), "limits.packet-overrides", out.toString(), Lang.t("paperimport.same-meaning"));
        }

        private boolean packetRule(String base, String action, double interval, double rate) {
            ConfigSection doc = docs.get(PAPER_GLOBAL);
            return doc.get(base + "interval") instanceof Number i && doc.get(base + "max-packet-rate") instanceof Number r
                    && i.doubleValue() == interval && r.doubleValue() == rate && action.equalsIgnoreCase(String.valueOf(doc.get(base + "action")));
        }

        /** spigot.yml stats.forced-stats 칸(이름: 값) → "이름=값,…". */
        private void forcedStats() {
            val(SPIGOT, "stats.forced-stats");
            ConfigSection doc = docs.get(SPIGOT);
            if (doc == null || !(doc.get("stats.forced-stats") instanceof ConfigSection section)) return;
            StringBuilder out = new StringBuilder();
            for (String name : section.keys(false)) {
                Object v = val(SPIGOT, "stats.forced-stats." + name);
                if (!(v instanceof Number n)) continue;
                if (!out.isEmpty()) out.append(',');
                out.append(name).append('=').append(n.intValue());
            }
            if (out.isEmpty()) keptDefault(SPIGOT, "stats.forced-stats", "{}", PaperSettings.FORCED_STATS, "", Lang.t("paperimport.same-as-furnace-default"));
            else imp(SPIGOT, "stats.forced-stats", out.toString(), PaperSettings.FORCED_STATS, out.toString(), Lang.t("paperimport.same-meaning"));
        }

        private void text(String file, String key, String furnaceKey, String def) {
            Object raw = val(file, key);
            if (raw == null) return;
            String v = String.valueOf(raw).replace("\n", "\\n");   // 줄바꿈은 글자 \n 으로 적는다(PaperSettings.message 가 되돌린다)
            if (v.equals(def)) keptDefault(file, key, raw, furnaceKey, v, Lang.t("paperimport.same-as-furnace-default"));
            else imp(file, key, raw, furnaceKey, v, Lang.t("paperimport.same-meaning"));
        }

        private void commaList(String file, String key, String furnaceKey, String def) {
            Object raw = val(file, key);
            if (!(raw instanceof java.util.List<?> list)) return;
            String v = list.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
            if (v.equals(def)) keptDefault(file, key, raw, furnaceKey, v, Lang.t("paperimport.same-as-furnace-default"));
            else imp(file, key, raw, furnaceKey, v, Lang.t("paperimport.same-meaning"));
        }

        private void flag(String file, String key, String furnaceKey, boolean def) {
            Object raw = val(file, key);
            if (raw == null) return;
            Boolean b = asBool(raw);
            if (b == null) manual(file, key, raw, furnaceKey, Lang.t("paperimport.not-a-bool"));
            else if (b == def) keptDefault(file, key, raw, furnaceKey, Boolean.toString(b), Lang.t("paperimport.same-as-furnace-default"));
            else imp(file, key, raw, furnaceKey, Boolean.toString(b), Lang.t("paperimport.same-meaning"));
        }

        private void attributeLimit(String key, String furnaceKey, double def) {
            number(SPIGOT, key, furnaceKey, def, 1, 1.0e9);
        }

        private void number(String file, String key, String furnaceKey, double def, double min, double max) {
            Object raw = val(file, key);
            if (raw == null) return;
            if (!(raw instanceof Number n) || !(n.doubleValue() >= min && n.doubleValue() <= max)) {
                manual(file, key, raw, furnaceKey, Lang.t("paperimport.not-a-number"));
                return;
            }
            String v = fmtNum(n.doubleValue());
            if (n.doubleValue() == def) keptDefault(file, key, raw, furnaceKey, v, Lang.t("paperimport.same-as-furnace-default"));
            else imp(file, key, raw, furnaceKey, v, Lang.t("paperimport.same-meaning"));
        }

        private void manualAndUnsupported() {
            // ---- 직접 확인: 비슷한 기능이 있다
            Object ip = val(PAPER_GLOBAL, "logging.log-player-ip-addresses");
            if (ip != null) {
                Boolean b = asBool(ip);
                if (Boolean.FALSE.equals(b)) {
                    manual(PAPER_GLOBAL, "logging.log-player-ip-addresses", ip, "server.properties log-ips=false",
                            Lang.t("paperimport.server-properties-log-ips-false"));
                } else {
                    keptDefault(PAPER_GLOBAL, "logging.log-player-ip-addresses", ip, "log-ips", "true", Lang.t("paperimport.log-ips"));
                }
            }
            Object timeout = val(SPIGOT, "settings.timeout-time");
            if (timeout != null) {
                Long s = asLong(timeout);
                if (s != null && s == 60) {
                    keptDefault(SPIGOT, "settings.timeout-time", timeout, "max-tick-time(server.properties)", "60000", Lang.t("paperimport.max-tick-time-server-properties"));
                } else manual(SPIGOT, "settings.timeout-time", timeout, s == null ? "server.properties max-tick-time" : "server.properties max-tick-time=" + s * 1000,
                        Lang.t("paperimport.server-properties-max-tick-time"));
            }
            group(Kind.MANUAL, PAPER_GLOBAL, "watchdog", "server.properties max-tick-time",
                    Lang.t("paperimport.server-properties-max-tick-time-2"));
            Object sendRate = val(PAPER_GLOBAL, "chunk-loading-basic.player-max-chunk-send-rate");
            if (sendRate != null) {
                Long r = asLong(sendRate);
                if (sendRate instanceof Number nn && nn.doubleValue() == 75.0) {
                    keptDefault(PAPER_GLOBAL, "chunk-loading-basic.player-max-chunk-send-rate", sendRate, "chunks-per-tick", "16", Lang.t("paperimport.chunks-per-tick"));
                } else {
                String hint = r != null && r > 0 ? "chunks-per-tick=" + Math.max(1, Math.round(r / 20.0)) : "chunks-per-tick";
                manual(PAPER_GLOBAL, "chunk-loading-basic.player-max-chunk-send-rate", sendRate, hint,
                        Lang.t("paperimport.chunk-loading-basic-player-max-chunk-send-rate"));
                }
            }
            packetOverrides();
            group(Kind.MANUAL, PAPER_GLOBAL, "packet-limiter", Lang.t("paperimport.packet-limiter"),
                    Lang.t("paperimport.packet-limiter-2"));
            useWindow();
            plainLimit("spam-limiter.tab-spam-limit", "limits.tab-spam", 1, 0, 1_000_000, "500", Lang.t("paperimport.tab-spam"));
            plainLimit("spam-limiter.recipe-spam-limit", "limits.recipe-spam", 1, 0, 1_000_000, "20", Lang.t("paperimport.recipe-spam"));
            plainLimit("item-validation.book-size.page-max", "limits.book.page-bytes", 1, 0, 1_000_000, "2560", Lang.t("paperimport.book-page-bytes"));
            plainLimit("item-validation.book-size.total-multiplier", "limits.book.total-percent", 100, 30, 100, "98", Lang.t("paperimport.book-total-percent"));
            unsupported(PAPER_GLOBAL, "spam-limiter", Lang.t("paperimport.spam-limiter"));
            group(Kind.MANUAL, BUKKIT, "chunk-gc", "chunk-eviction-grace-ticks", Lang.t("paperimport.bukkit-chunk-gc-note"));
            Object container = val(BUKKIT, "settings.world-container");
            if (container != null) {
                manual(BUKKIT, "settings.world-container", container, Lang.t("paperimport.settings-world-container"), Lang.t("paperimport.settings-world-container-2"));
            }
            // spigot world-settings 의 시야·시뮬레이션 거리 → 같은 이름의 월드별 키(default 는 따로 정하지 않은 모든 월드). 시야는 Spigot 처럼 3~32 로 자른다
            ConfigSection ws = docs.get(SPIGOT) == null ? null : docs.get(SPIGOT).getSection("world-settings");
            if (ws != null) {
                for (String world : ws.keys(false)) {
                    for (String k : new String[] {"view-distance", "simulation-distance"}) {
                        String path = "world-settings." + world + "." + k;
                        Object v = val(SPIGOT, path);
                        if (v != null && asLong(v) != null) {
                            long chunks = Math.clamp(asLong(v), k.equals("view-distance") ? 3 : 2, 32);
                            imp(SPIGOT, path, v, k + "." + world, Long.toString(chunks), Lang.t("paperimport.world-distance"));
                        } else if (v != null) {
                            ignored(SPIGOT, path, v, Lang.t("paperimport.defers-to-server-properties"));
                        }
                    }
                }
            }

            // ---- 대응 없음 (구체적인 것 먼저, 뭉뚱그린 접두사 나중)
            Object throttle = val(BUKKIT, "settings.connection-throttle");
            if (throttle instanceof Number n) {
                long ms = Math.clamp(n.longValue(), -1L, 86_400_000L);
                if (ms == 4000) keptDefault(BUKKIT, "settings.connection-throttle", n, "connection.throttle-millis", "4000", Lang.t("paperimport.settings-connection-throttle"));
                else imp(BUKKIT, "settings.connection-throttle", n, "connection.throttle-millis", Long.toString(ms), Lang.t("paperimport.settings-connection-throttle"));
            }
            unsupported(BUKKIT, "settings", Lang.t("paperimport.settings"));
            unsupported(BUKKIT, "spawn-limits", Lang.t("paperimport.spawn-limits"));
            unsupported(BUKKIT, "ticks-per", Lang.t("paperimport.ticks-per"));
            unsupported(BUKKIT, "aliases", Lang.t("paperimport.aliases"));
            unsupported(BUKKIT, "database", Lang.t("paperimport.database"));
            unsupported(BUKKIT, "worlds", Lang.t("paperimport.worlds-other"));   // 위 worldGenerators 가 옮긴 칸은 이미 처리됨 — 남은 칸(다른 설정)만

            unsupported(SPIGOT, "settings.restart-on-crash", Lang.t("paperimport.settings-restart-on-crash"));
            unsupported(SPIGOT, "settings.restart-script", Lang.t("paperimport.settings-restart-script"));
            unsupported(SPIGOT, "settings.player-shuffle", Lang.t("paperimport.settings-player-shuffle"));
            unsupported(SPIGOT, "settings", Lang.t("paperimport.settings-2"));
            unsupported(SPIGOT, "messages", Lang.t("paperimport.messages"));
            unsupported(SPIGOT, "commands", Lang.t("paperimport.commands"));
            unsupported(SPIGOT, "stats", Lang.t("paperimport.stats"));
            unsupported(SPIGOT, "advancements", Lang.t("paperimport.advancements"));
            unsupported(SPIGOT, "players", Lang.t("paperimport.players"));
            unsupported(SPIGOT, "world-settings", Lang.t("paperimport.world-settings"));

            unsupported(PAPER_GLOBAL, "chunk-system.worker-threads", Lang.t("paperimport.chunk-system-worker-threads"));
            unsupported(PAPER_GLOBAL, "chunk-system", Lang.t("paperimport.chunk-system"));
            unsupported(PAPER_GLOBAL, "chunk-loading-basic", Lang.t("paperimport.chunk-loading-basic"));
            unsupported(PAPER_GLOBAL, "chunk-loading-advanced", Lang.t("paperimport.chunk-loading-advanced"));
            unsupported(PAPER_GLOBAL, "item-validation", Lang.t("paperimport.item-validation"));
            unsupported(PAPER_GLOBAL, "unsupported-settings", Lang.t("paperimport.unsupported-settings"));
            unsupported(PAPER_GLOBAL, "anticheat", Lang.t("paperimport.anticheat"));
            unsupported(PAPER_GLOBAL, "timings", Lang.t("paperimport.timings"));
            unsupported(PAPER_GLOBAL, "messages", Lang.t("paperimport.messages-2"));
            unsupported(PAPER_GLOBAL, "console", Lang.t("paperimport.console"));
            unsupported(PAPER_GLOBAL, "commands", Lang.t("paperimport.commands-2"));
            unsupported(PAPER_GLOBAL, "scoreboards", Lang.t("paperimport.scoreboards"));
            unsupported(PAPER_GLOBAL, "player-auto-save", Lang.t("paperimport.player-auto-save"));
            unsupported(PAPER_GLOBAL, "collisions", Lang.t("paperimport.collisions"));
            unsupported(PAPER_GLOBAL, "misc", Lang.t("paperimport.misc-2"));
            unsupported(PAPER_GLOBAL, "logging", Lang.t("paperimport.logging"));
            unsupported(PAPER_GLOBAL, "proxies", Lang.t("paperimport.proxies"));

            unsupported(PAPER_WORLD, "chunks.max-auto-save-chunks-per-tick", Lang.t("paperimport.chunks-max-auto-save-chunks-per-tick"));
            unsupported(PAPER_WORLD, "chunks", Lang.t("paperimport.chunks"));
            unsupported(PAPER_WORLD, "anti-xray", Lang.t("paperimport.anti-xray"));
            unsupported(PAPER_WORLD, "unsupported-settings", Lang.t("paperimport.unsupported-settings-2"));
            unsupported(PAPER_WORLD, "entities", Lang.t("paperimport.entities"));
            unsupported(PAPER_WORLD, "environment", Lang.t("paperimport.environment"));
            unsupported(PAPER_WORLD, "collisions", Lang.t("paperimport.collisions-2"));
            unsupported(PAPER_WORLD, "hopper", Lang.t("paperimport.hopper"));
            unsupported(PAPER_WORLD, "tick-rates", Lang.t("paperimport.tick-rates"));
            unsupported(PAPER_WORLD, "misc", Lang.t("paperimport.misc-3"));
            unsupported(PAPER_WORLD, "fixes", Lang.t("paperimport.fixes"));
            unsupported(PAPER_WORLD, "feature-seeds", Lang.t("paperimport.feature-seeds"));
            unsupported(PAPER_WORLD, "scoreboards", Lang.t("paperimport.scoreboards"));
            unsupported(PAPER_WORLD, "spawn.keep-spawn-loaded-range", Lang.t("paperimport.spawn-range"));
        }

        private void versionMarkers() {
            for (String f : docs.keySet()) {
                for (String k : new String[] {"_version", "config-version", "version"}) {
                    if (has(f, k) && !isCovered(f, k)) {
                        Object v = val(f, k);
                        if (v != null) ignored(f, k, v, Lang.t("paperimport.version-marker"));
                    }
                }
            }
        }

        private void unknown() {
            for (var e : docs.entrySet()) {
                String file = e.getKey();
                ConfigSection d = e.getValue();
                Map<String, List<String>> byTop = new LinkedHashMap<>();
                for (String k : leaves(d)) {
                    if (isCovered(file, k)) continue;
                    String top = k.contains(".") ? k.substring(0, k.indexOf('.')) : k;
                    byTop.computeIfAbsent(top, t -> new ArrayList<>()).add(k);
                }
                for (var g : byTop.entrySet()) {
                    List<String> ks = g.getValue();
                    if (ks.size() == 1) {
                        add(Kind.UNKNOWN, file, ks.get(0), d.get(ks.get(0)), "", Lang.t("paperimport.unknown-key-single"));
                    } else {
                        List<String> sample = ks.subList(0, Math.min(3, ks.size()));
                        add(Kind.UNKNOWN, file, g.getKey() + ".*", Lang.t("paperimport.count-items", ks.size()), "", Lang.t("paperimport.unknown-keys-sample", String.join(", ", sample)));
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ 값 도우미

    private static final Pattern DURATION = Pattern.compile("(\\d{1,12})\\s*([smhd]?)");

    /**
     * Paper 의 시간 표기 중 해석이 확실한 것만 읽는다: 숫자만(초) 또는 숫자 + s·m·h·d 하나("10s", "2m"). 틱(올림)으로.
     * "500ms"·"1m 30s" 같은 복합·밀리초 표기는 Paper 가 다르게 읽는다고 알려져 있어(확실하지 않음) 읽지 않고 null 을 돌려준다.
     */
    static Long durationTicks(Object raw) {
        String t;
        if (raw instanceof Integer || raw instanceof Long) t = String.valueOf(raw);
        else if (raw instanceof String s) t = s.strip().toLowerCase(Locale.ROOT);
        else return null;
        Matcher m = DURATION.matcher(t);
        if (!m.matches()) return null;
        long n = Long.parseLong(m.group(1));
        long sec = switch (m.group(2)) {
            case "m" -> n * 60;
            case "h" -> n * 3600;
            case "d" -> n * 86400;
            default -> n;
        };
        return Math.ceilDiv(sec * 1000, 50);
    }

    private static boolean isSecret(String key) {
        String k = key.toLowerCase(Locale.ROOT);
        return k.contains("secret") || k.contains("password") || k.contains("token");
    }

    private static String fmt(String key, Object v) {
        if (v == null) return Lang.t("paperimport.none");
        if (isSecret(key)) return "****";
        String s = v instanceof ConfigSection ? "{…}" : String.valueOf(v);
        s = s.replace('\n', ' ');
        return s.length() > 80 ? s.substring(0, 77) + "…" : s;
    }

    // ------------------------------------------------------------------ 쓰기

    /** furnace.properties 끝에 가져온 값을 덧붙인다(원본 바이트는 그대로, 임시 파일 후 이동). */
    private static void appendProperties(Path furnaceProps, Result r, Set<String> labels) throws IOException {
        byte[] old = Files.isRegularFile(furnaceProps) ? Files.readAllBytes(furnaceProps) : new byte[0];
        StringBuilder sb = new StringBuilder();
        if (old.length > 0 && old[old.length - 1] != '\n') sb.append('\n');
        if (old.length > 0) sb.append('\n');
        // 새로 만드는 파일이면 지금 형식 버전을 먼저 적는다 — 안 적으면 바로 다음 마이그레이션이 형식 1 로 보고 돌아 가져온 값을 기본값 바꾸기로 뒤집을 수 있다
        if (old.length == 0) sb.append(ConfigMigration.KEY).append('=').append(ConfigMigration.CURRENT).append('\n');
        sb.append(Lang.t("paperimport.header", Instant.now().toString().substring(0, 19) + "Z", String.join(" ", labels))).append('\n');
        sb.append(Lang.t("paperimport.header-report", REPORT_FILE)).append('\n');
        for (var e : r.toWrite().entrySet()) {
            sb.append(escapeKey(e.getKey())).append('=').append(escapeValue(e.getValue())).append('\n');
        }
        // 끝에 덧붙이기만 한다 — 파일 권한·심볼릭 링크·단일 파일 바인드 마운트를 그대로 둔다(임시 파일로 바꾸면 사라진다).
        Files.write(furnaceProps, sb.toString().getBytes(StandardCharsets.UTF_8),
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
    }

    // Properties.load 는 ISO-8859-1 로 읽으므로 ASCII 밖은 \\uXXXX 로 쓴다.
    static String escapeValue(String v) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '=', ':', '#', '!' -> sb.append('\\').append(c);
                case ' ' -> sb.append(i == 0 ? "\\ " : " ");
                default -> {
                    if (c < 0x20 || c > 0x7e) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    /** 키 쓰기: 구분자·역슬래시·줄바꿈과 ASCII 밖(월드 이름 등, Properties.load 가 ISO-8859-1 로 읽는다)은 이스케이프. */
    static String escapeKey(String k) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < k.length(); i++) {
            char c = k.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case ' ', '=', ':' -> sb.append('\\').append(c);
                case '#', '!' -> sb.append(i == 0 ? "\\" : "").append(c);
                default -> {
                    if (c < 0x20 || c > 0x7e) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ 보고서

    static String render(Result r, List<String> notes) {
        StringBuilder sb = new StringBuilder();
        sb.append(Lang.t("paperimport.report-title")).append('\n');
        sb.append(Lang.t("paperimport.report-created", Instant.now().toString().substring(0, 19) + "Z")).append('\n');
        sb.append(Lang.t("paperimport.report-read", r.filesRead().isEmpty() ? Lang.t("paperimport.none") : String.join(", ", r.filesRead()))).append('\n');
        for (var f : r.filesFailed().entrySet()) sb.append(Lang.t("paperimport.report-failed", f.getKey(), f.getValue())).append('\n');
        for (String n : notes) sb.append(Lang.t("paperimport.report-note", n)).append('\n');
        sb.append('\n').append(Lang.t("paperimport.report-intro")).append('\n');
        for (Kind k : Kind.values()) {
            List<Entry> list = r.entries().stream().filter(e -> e.kind == k).toList();
            if (list.isEmpty()) continue;
            sb.append("\n== ").append(k.title()).append(" (").append(list.size()).append(") ==\n");
            for (Entry e : list) {
                sb.append("  ").append(e.file).append("  ").append(e.key).append(" = ").append(e.value);
                if (!e.target.isEmpty()) sb.append("  →  ").append(e.target);
                sb.append('\n');
                if (!e.note.isEmpty()) sb.append("      ").append(e.note).append('\n');
            }
        }
        if (r.entries().isEmpty()) sb.append('\n').append(Lang.t("paperimport.report-empty")).append('\n');
        return sb.toString();
    }
}
