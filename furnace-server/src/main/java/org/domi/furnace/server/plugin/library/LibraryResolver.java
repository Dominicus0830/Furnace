// 플러그인 설명 파일의 libraries(Maven 좌표)를 받아 로컬 캐시에 두고 jar 경로 목록을 돌려 준다.
//  - Maven Central 만 쓴다(주소는 코드에 고정). plugins.libraries.enabled=true 일 때만 부른다.
//  - 체크섬: 설명 파일의 sha256 > 잠금 파일(libraries.lock, 처음 받을 때 서버가 기록) > Central 이 주는 .sha1.
//    둘 중 하나와 다르면 그 플러그인은 불러오지 않는다. plugins.libraries.require-checksum=true 면 처음 받는 jar 도 위 두 가지 기록이 없으면 거부한다.
//  - 전이 의존(plugins.libraries.transitive): pom 의 compile/runtime 의존을 가까운 쪽 버전 우선으로 따라간다.
//  - 캐시는 Maven 저장소 모양(<그룹/>/<아티팩트>/<버전>/)이고 매번 해시를 다시 확인한다. offline=true 면 네트워크에 나가지 않는다.
package org.domi.furnace.server.plugin.library;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.domi.furnace.api.plugin.PluginDescription.Library;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;

public final class LibraryResolver {

    /** 라이브러리를 받아 오는 유일한 저장소. */
    public static final URI CENTRAL = URI.create("https://repo.maven.apache.org/maven2/");
    /** Google 의 Maven Central 거울(Paper 도 쓴다). 고정 sha256 이 있는 서버 제공 라이브러리만 Central 이 거절하면 여기서 받는다. */
    public static final URI CENTRAL_MIRROR = URI.create("https://maven-central.storage-download.googleapis.com/maven2/");
    public static final String LOCK_FILE = "libraries.lock";
    private static final int MAX_POM_DEPTH = 10;
    private static final long MAX_POM_BYTES = 4L * 1024 * 1024;

    /** 바이트를 가져온다. 없는 파일(404)은 null. */
    public interface Fetcher {
        byte[] get(URI uri, long maxBytes) throws IOException;
    }

    /** 라이브러리를 풀지 못했다 — 그 플러그인은 불러오지 않는다. */
    public static class LibraryException extends Exception {
        public LibraryException(String message) { super(message); }

        public LibraryException(String message, Throwable cause) { super(message, cause); }
    }

    private static final class NotFound extends LibraryException {
        NotFound(String message) { super(message); }
    }

    /** 이번 시작에서 이미 연결이 안 된 저장소라 다시 시도하지 않았다(응답 없는 네트워크에서 묶음마다 제한 시간을 기다리지 않게). */
    public static final class Unreachable extends LibraryException {
        Unreachable(String message) { super(message); }
    }

    /** HTTP 응답은 왔지만 쓸 수 없다(상태 코드·크기 상한) — 저장소에 닿기는 했다. */
    static class HttpStatusException extends IOException {
        HttpStatusException(String message) { super(message); }
    }

    /** 429·5xx 를 정해진 횟수만큼 쉬며 다시 시도했는데도 계속 같았다 — 응답은 왔지만 한참 기다린 뒤라, 시작마다 되풀이하지 않게 호출자가 기억할 수 있다. */
    static final class RetriesExhausted extends HttpStatusException {
        RetriesExhausted(String message) { super(message); }
    }

    /** 이번 시작에서 연결(전송)에 실패한 저장소 호스트 → 그 이유. 같은 호스트는 다시 시도하지 않는다. */
    private final Map<String, String> unreachable = new java.util.concurrent.ConcurrentHashMap<>();

    private final LibrarySettings settings;
    private final Path cache;
    private final URI repo;
    /** Central 이 한 번 안 되면 그 뒤로는 거울부터 — 묶음마다 다시 시도하는 시간을 들이지 않는다. */
    private volatile boolean mirrorFirst;
    /** Mojang 라이브러리 저장소(서버 제공 라이브러리 중 Brigadier·authlib·DataFixerUpper 만 쓴다). */
    private final URI mojangRepo;
    private final Fetcher fetcher;
    /** 서버 jar 에 실린 라이브러리(ServerLibraries.BUNDLE_DIR)를 찾는 로더. 자원이 없으면(개발 실행·시험) 내려받는다. */
    private final ClassLoader bundleSource;
    private final Logger log;
    private final Path lockFile;
    private final Map<String, String> lock = new TreeMap<>();
    private final Map<String, Effective> poms = new HashMap<>();

    public LibraryResolver(LibrarySettings settings, Path cache, Logger log) {
        this(settings, cache, CENTRAL, ServerLibraries.MOJANG, new HttpFetcher(settings.timeoutSeconds(), 1000), log);
    }

    /** 시험용: 다른 저장소·가져오기 구현. */
    LibraryResolver(LibrarySettings settings, Path cache, URI repo, Fetcher fetcher, Logger log) {
        this(settings, cache, repo, ServerLibraries.MOJANG, fetcher, log);
    }

    /** 시험용: Maven Central·Mojang 저장소 둘 다 바꾼다. */
    LibraryResolver(LibrarySettings settings, Path cache, URI repo, URI mojangRepo, Fetcher fetcher, Logger log) {
        this(settings, cache, repo, mojangRepo, fetcher, LibraryResolver.class.getClassLoader(), log);
    }

    /** 시험용: 서버 jar 대신 다른 로더에서 실린 라이브러리를 찾는다. */
    LibraryResolver(LibrarySettings settings, Path cache, URI repo, URI mojangRepo, Fetcher fetcher, ClassLoader bundleSource, Logger log) {
        this.bundleSource = bundleSource;
        this.settings = settings;
        this.cache = cache;
        this.repo = slash(repo);
        this.mojangRepo = slash(mojangRepo);
        this.fetcher = fetcher;
        this.log = log;
        this.lockFile = cache.resolve(LOCK_FILE);
        loadLock();
    }

    /**
     * 플러그인 하나의 라이브러리를 풀어 jar 경로를 돌려 준다(선언 순서, 전이 의존은 그 뒤). 하나라도 못 풀면 LibraryException.
     */
    public List<Path> resolve(String plugin, List<Library> declared) throws LibraryException {
        return resolve(plugin, declared, List.of());
    }

    /**
     * 위와 같고, 플러그인이 더한 저장소(Paper loader 의 MavenLibraryResolver.addRepository)를 Maven Central 다음에 차례로 시도한다.
     * http(s) 주소만 받는다. 이 호출이 도는 동안만 쓴다(호출은 한 번에 하나 — 서버 시작 때 주 스레드).
     */
    public synchronized List<Path> resolve(String plugin, List<Library> declared, List<URI> extraRepos) throws LibraryException {
        this.extraRepos = extraRepos.stream().filter(u -> u.getScheme() != null && (u.getScheme().equals("https") || u.getScheme().equals("http"))).map(LibraryResolver::slash).toList();
        try {
            return resolveAll(plugin, declared);
        } finally {
            this.extraRepos = List.of();
        }
    }

    /** 이번 resolve 호출에서 Central 뒤에 시도할 저장소. */
    private volatile List<URI> extraRepos = List.of();

    private List<Path> resolveAll(String plugin, List<Library> declared) throws LibraryException {
        if (declared.isEmpty()) return List.of();
        record Item(Library lib, List<String> excludes, boolean direct) {}
        ArrayDeque<Item> queue = new ArrayDeque<>();
        for (Library l : declared) queue.add(new Item(l, List.of(), true));
        Set<String> seen = new HashSet<>();
        List<Path> jars = new ArrayList<>();
        while (!queue.isEmpty()) {
            Item it = queue.poll();
            Library lib = it.lib();
            if (!seen.add(lib.group() + ":" + lib.artifact() + ":" + (lib.classifier() == null ? "" : lib.classifier()))) continue;   // 가까운 쪽 우선
            Effective eff = null;
            if (settings.transitive()) {
                try {
                    eff = load(new MavenPom.Coord(lib.group(), lib.artifact(), lib.version()), 0);
                } catch (NotFound e) {
                    log.warn(Lang.t("lib.pom-missing-skip", plugin, lib.coordinate()));
                }
            }
            boolean hasJar = eff == null || !eff.packaging.equals("pom");
            if (hasJar) {
                try {
                    jars.add(ensureJar(plugin, lib));
                } catch (NotFound e) {
                    if (it.direct()) throw e;
                    log.warn(Lang.t("lib.transitive-missing-skip", plugin, lib.coordinate()));
                    continue;
                }
            }
            if (eff != null) {
                for (Next n : dependenciesOf(plugin, lib, eff, it.excludes())) queue.add(new Item(n.lib(), n.excludes(), false));
            }
        }
        return jars;
    }

    private static URI slash(URI u) { return u.toString().endsWith("/") ? u : URI.create(u + "/"); }

    // ------------------------------------------------------------------ 서버 제공 라이브러리(고정 sha256)

    /**
     * 서버 제공 라이브러리 jar 하나를 캐시에 두고 경로를 돌려 준다. 코드에 고정된 sha256 과 같은 바이트만 쓴다(잠금 파일은 보지도 쓰지도 않는다 —
     * 고정값이 기준이다). 캐시 파일이 다르면 지우고 다시 받는다. offline 이면 네트워크에 나가지 않는다. 전이 의존은 따라가지 않는다(목록이 이미 닫혀 있다).
     * 서버 jar 에 실린 것(bundled)은 내려받지 않고 서버 jar 에서 꺼낸다 — offline 이어도 된다. 실린 바이트가 고정값과 다르면 쓰지 않고 내려받기로 넘어간다.
     */
    public Path ensurePinned(ServerLibraries.Artifact a) throws LibraryException {
        Library lib = a.library();
        String coord = lib.coordinate();
        String pin = lib.sha256();
        if (pin == null) throw new LibraryException(Lang.t("lib.no-pin", coord));
        Path file = fileOf(lib, "jar");
        if (Files.isRegularFile(file)) {
            if (pin.equals(sha256(file))) return file;
            log.warn(Lang.t("lib.cached-server-lib-hash", coord));
            deleteQuietly(file);
        }
        if (a.bundled()) {
            byte[] body = readBundled(a);
            if (body != null) {
                String got = sha256(body);
                if (pin.equals(got)) {
                    store(file, body);
                    log.info(Lang.t("lib.server-lib-from-jar", coord));
                    return file;
                }
                log.warn(Lang.t("lib.server-jar-hash", coord, pin, got));
            }
        }
        if (settings.offline()) throw new LibraryException(Lang.t("lib.offline-not-cached"));
        URI base = a.repo() == ServerLibraries.Repo.MOJANG ? mojangRepo : repo;
        List<URI> bases = List.of(base);
        if (a.repo() != ServerLibraries.Repo.MOJANG && base.equals(CENTRAL)) {
            bases = mirrorFirst ? List.of(CENTRAL_MIRROR, CENTRAL) : List.of(CENTRAL, CENTRAL_MIRROR);
        }
        LibraryException first = null;
        for (URI from : bases) {
            URI uri = from.resolve(relative(lib, "jar"));
            log.info(Lang.t("lib.server-lib-download", coord, from.equals(CENTRAL_MIRROR) ? from.getHost() : a.repo().label));
            try {
                byte[] body = fetch(uri, settings.maxSizeMb() * 1024L * 1024L, coord);
                if (body == null) throw new NotFound(Lang.t("lib.not-found-in", a.repo().label, uri));
                String got = sha256(body);
                if (!pin.equals(got)) throw new LibraryException(Lang.t("lib.sha256-mismatch-pinned", pin, got, uri));
                store(file, body);
                return file;
            } catch (LibraryException e) {
                if (first == null) first = e;
                if (from.equals(CENTRAL) && bases.size() > 1) mirrorFirst = true;
            }
        }
        throw first;
    }

    /** 서버 jar 에 실린 jar 의 바이트(없으면 null). 읽다 실패하면 경고하고 null — 내려받기로 넘어간다. */
    private byte[] readBundled(ServerLibraries.Artifact a) {
        if (bundleSource == null) return null;
        try (InputStream in = bundleSource.getResourceAsStream(a.bundleResource())) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            log.warn(Lang.t("lib.server-jar-read-failed", a.coordinate(), e.getMessage()));
            return null;
        }
    }

    /** 서버 제공 라이브러리 jar 가 놓일 캐시 경로(오프라인 서버에 손으로 둘 자리 안내용). */
    public Path cachedPath(ServerLibraries.Artifact a) { return fileOf(a.library(), "jar"); }

    /** 캐시 폴더(Maven 저장소 모양). */
    public Path cacheRoot() { return cache; }

    /** 그 jar 를 받는 주소(안내용). */
    public URI sourceOf(ServerLibraries.Artifact a) {
        return (a.repo() == ServerLibraries.Repo.MOJANG ? mojangRepo : repo).resolve(relative(a.library(), "jar"));
    }

    // ------------------------------------------------------------------ 전이 의존

    private record Next(Library lib, List<String> excludes) {}

    // ------------------------------------------------------------------ jar

    private Path ensureJar(String plugin, Library lib) throws LibraryException {
        String coord = lib.coordinate();
        Path file = fileOf(lib, "jar");
        String locked = lock.get(coord);
        String pin = lib.sha256();
        if (pin != null && locked != null && !pin.equals(locked)) {
            throw new LibraryException(Lang.t("lib.lock-mismatch", coord, lockFile));
        }
        String expected = pin != null ? pin : locked;
        if (Files.isRegularFile(file)) {
            String have = sha256(file);
            if (expected == null || expected.equals(have)) {
                if (expected == null) {
                    requireRecorded(coord);
                    record(coord, have);
                } else if (locked == null) {
                    record(coord, have);
                }
                return file;
            }
            log.warn(Lang.t("lib.cached-hash", plugin, coord));
            deleteQuietly(file);
        }
        if (settings.offline()) throw new LibraryException(Lang.t("lib.offline-coord-missing", coord, file));
        if (expected == null) requireRecorded(coord);
        log.info(Lang.t("lib.download", plugin, coord));
        Fetched got0 = fetchFromRepos(relative(lib, "jar"), settings.maxSizeMb() * 1024L * 1024L, coord);
        URI uri = got0 == null ? repo.resolve(relative(lib, "jar")) : got0.uri();
        byte[] body = got0 == null ? null : got0.body();
        if (body == null) throw new NotFound(Lang.t("lib.not-on-central", coord, uri));
        String got = sha256(body);
        if (expected != null) {
            if (!expected.equals(got)) {
                throw new LibraryException(Lang.t(pin != null ? "lib.sha256-mismatch-descriptor" : "lib.sha256-mismatch-lock", coord, expected, got));
            }
        } else {
            verifySha1(coord, uri, body);
        }
        store(file, body);
        record(coord, got);
        return file;
    }

    private void requireRecorded(String coord) throws LibraryException {
        if (settings.requireChecksum()) {
            throw new LibraryException(Lang.t("lib.checksum-required", coord, lockFile));
        }
    }

    private void verifySha1(String coord, URI jarUri, byte[] body) throws LibraryException {
        byte[] sum = fetch(URI.create(jarUri + ".sha1"), 4096, coord + ".sha1");
        if (sum == null && !jarUri.toString().startsWith(repo.toString())) {
            log.warn(Lang.t("lib.no-sha1", coord));   // 플러그인이 더한 저장소는 sha1 이 없을 수 있다(Paper 의 Maven Resolver 도 경고만 한다)
            return;
        }
        if (sum == null) throw new LibraryException(Lang.t("lib.no-sha1", coord));
        String want = new String(sum, StandardCharsets.UTF_8).strip().split("\\s+")[0].toLowerCase(Locale.ROOT);
        String got = hex(digest("SHA-1").digest(body));
        if (!want.equals(got)) throw new LibraryException(Lang.t("lib.sha1-mismatch", coord, want, got));
    }

    private record Fetched(URI uri, byte[] body) {}

    /** Maven Central 에서 먼저, 없으면(또는 닿지 않으면) 플러그인이 더한 저장소를 차례로. 모두 없으면 null, Central 만 있는데 닿지 않으면 그 예외. */
    private Fetched fetchFromRepos(String relativePath, long max, String what) throws LibraryException {
        List<URI> all = new ArrayList<>();
        all.add(repo);
        all.addAll(extraRepos);
        LibraryException first = null;
        for (URI base : all) {
            URI uri = base.resolve(relativePath);
            try {
                byte[] body = fetch(uri, max, what);
                if (body != null) return new Fetched(uri, body);
            } catch (LibraryException e) {
                if (all.size() == 1) throw e;
                if (first == null) first = e;
            }
        }
        if (first != null) throw first;
        return null;
    }

    private byte[] fetch(URI uri, long max, String what) throws LibraryException {
        String host = String.valueOf(uri.getHost());
        String down = unreachable.get(host);
        if (down != null) throw new Unreachable(Lang.t("lib.host-unreachable", host, down));
        try {
            return fetcher.get(uri, max);
        } catch (HttpStatusException e) {
            throw new LibraryException(Lang.t("lib.download-failed", what, e.getMessage()), e);
        } catch (IOException e) {
            // 연결·제한 시간·이름 풀이 실패 — 같은 호스트의 남은 받기는 이번 시작에서 건너뛴다
            unreachable.putIfAbsent(host, String.valueOf(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
            throw new LibraryException(Lang.t("lib.download-failed", what, e), e);
        }
    }

    // ------------------------------------------------------------------ pom

    /** 부모 pom·BOM 을 합친 pom 한 개. props·managed·deps 는 ${} 가 풀리기 전 값이다. */
    private static final class Effective {
        String packaging = "jar";
        final Map<String, String> props = new LinkedHashMap<>();
        final Map<String, MavenPom.Dep> managed = new LinkedHashMap<>();
        final List<MavenPom.Dep> deps = new ArrayList<>();
    }

    private Effective load(MavenPom.Coord c, int depth) throws LibraryException {
        if (depth > MAX_POM_DEPTH) throw new LibraryException(Lang.t("lib.pom-too-deep", c));
        String key = c.group() + ":" + c.artifact() + ":" + c.version();
        Effective cached = poms.get(key);
        if (cached != null) return cached;
        byte[] xml = pomBytes(c);
        MavenPom pom;
        try {
            pom = MavenPom.parse(xml);
        } catch (Exception e) {
            throw new LibraryException(Lang.t("lib.pom-read-failed", key, e.getMessage()), e);
        }
        Effective parent = pom.parent == null ? null : load(pom.parent, depth + 1);
        Effective eff = new Effective();
        eff.packaging = pom.packaging;
        if (parent != null) {
            eff.props.putAll(parent.props);
            eff.managed.putAll(parent.managed);
            eff.deps.addAll(parent.deps);
        }
        eff.props.putAll(pom.properties);
        String g = pom.group != null ? pom.group : c.group();
        String v = pom.version != null ? pom.version : c.version();
        for (String p : new String[]{"project.", "pom."}) {
            eff.props.put(p + "groupId", g);
            eff.props.put(p + "artifactId", pom.artifact != null ? pom.artifact : c.artifact());
            eff.props.put(p + "version", v);
        }
        if (pom.parent != null) {
            eff.props.put("project.parent.version", pom.parent.version());
            eff.props.put("parent.version", pom.parent.version());
            eff.props.put("project.parent.groupId", pom.parent.group());
        }
        for (MavenPom.Dep d : pom.managed) {
            String dg = interpolate(d.group(), eff.props);
            String da = interpolate(d.artifact(), eff.props);
            if (dg == null || da == null) continue;
            if ("import".equals(d.scope()) && "pom".equals(d.type())) {
                String dv = interpolate(d.version(), eff.props);
                if (dv == null || dv.contains("${")) continue;
                Effective bom = load(new MavenPom.Coord(dg, da, dv), depth + 1);
                bom.managed.forEach((k, m) -> eff.managed.putIfAbsent(k, resolved(m, bom.props)));
            } else {
                eff.managed.put(dg + ":" + da, d);
            }
        }
        for (MavenPom.Dep d : pom.dependencies) {
            String dg = interpolate(d.group(), eff.props);
            String da = interpolate(d.artifact(), eff.props);
            if (dg == null || da == null) continue;
            eff.deps.removeIf(o -> dg.equals(interpolate(o.group(), eff.props)) && da.equals(interpolate(o.artifact(), eff.props))
                    && java.util.Objects.equals(d.classifier(), o.classifier()));
            eff.deps.add(d);
        }
        poms.put(key, eff);
        return eff;
    }

    private static MavenPom.Dep resolved(MavenPom.Dep d, Map<String, String> props) {
        return new MavenPom.Dep(interpolate(d.group(), props), interpolate(d.artifact(), props), interpolate(d.version(), props), d.scope(),
                d.optional(), d.classifier(), d.type(), d.exclusions());
    }

    private byte[] pomBytes(MavenPom.Coord c) throws LibraryException {
        Path file = cache.resolve(c.group().replace('.', '/')).resolve(c.artifact()).resolve(c.version())
                .resolve(c.artifact() + "-" + c.version() + ".pom");
        try {
            if (Files.isRegularFile(file)) return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new LibraryException(Lang.t("lib.read-failed", file, e.getMessage()), e);
        }
        String coord = c.group() + ":" + c.artifact() + ":" + c.version();
        for (String part : new String[]{c.group(), c.artifact(), c.version()}) {
            if (part == null || !part.matches("[A-Za-z0-9_.+-]+") || part.contains("..")) throw new LibraryException(Lang.t("lib.pom-coord-invalid", coord));
        }
        if (settings.offline()) throw new NotFound(Lang.t("lib.offline-pom-missing", coord));
        String pomPath = c.group().replace('.', '/') + "/" + c.artifact() + "/" + c.version() + "/" + c.artifact() + "-" + c.version() + ".pom";
        Fetched f = fetchFromRepos(pomPath, MAX_POM_BYTES, coord + " pom");
        if (f == null) throw new NotFound(Lang.t("lib.pom-not-on-central", coord));
        URI uri = f.uri();
        byte[] body = f.body();
        verifySha1(coord + " pom", uri, body);
        store(file, body);
        return body;
    }

    /** 의존 하나씩 Library 로 바꿔 돌려 준다(건너뛴 것은 로그). */
    private List<Next> dependenciesOf(String plugin, Library from, Effective eff, List<String> inherited) {
        List<Next> out = new ArrayList<>();
        for (MavenPom.Dep d : eff.deps) {
            String g = interpolate(d.group(), eff.props);
            String a = interpolate(d.artifact(), eff.props);
            if (g == null || a == null) continue;
            MavenPom.Dep m = eff.managed.get(g + ":" + a);
            String scope = interpolate(d.scope(), eff.props);
            if (scope == null && m != null) scope = interpolate(m.scope(), eff.props);
            if (scope != null && !scope.equals("compile") && !scope.equals("runtime")) continue;
            if (d.optional()) continue;
            String type = interpolate(d.type(), eff.props);
            if (type != null && !type.equals("jar") && !type.equals("bundle")) continue;
            String version = interpolate(d.version(), eff.props);
            if (version == null && m != null) version = interpolate(m.version(), eff.props);
            if (version == null || version.contains("${")) {
                log.warn(Lang.t("lib.dep-version-unknown", plugin, from.coordinate(), g, a));
                continue;
            }
            version = lowerBound(version);
            if (version == null) {
                log.warn(Lang.t("lib.dep-range-unresolved", plugin, from.coordinate(), g, a));
                continue;
            }
            if (excluded(inherited, g, a)) continue;
            String classifier = interpolate(d.classifier(), eff.props);
            Library lib;
            try {
                lib = new Library(g + ":" + a + ":" + version + (classifier == null ? "" : ":" + classifier));
            } catch (IllegalArgumentException e) {
                log.warn(Lang.t("lib.dep-coord-invalid", plugin, from.coordinate(), g, a, version));
                continue;
            }
            List<String> ex = new ArrayList<>(inherited);
            ex.addAll(d.exclusions());
            out.add(new Next(lib, ex));
        }
        return out;
    }

    private static boolean excluded(List<String> patterns, String g, String a) {
        for (String p : patterns) {
            int i = p.indexOf(':');
            String pg = p.substring(0, i);
            String pa = p.substring(i + 1);
            if ((pg.equals("*") || pg.equals(g)) && (pa.equals("*") || pa.equals(a))) return true;
        }
        return false;
    }

    /** "1.0" → 1.0, "[1.0]" → 1.0, "[1.0,2.0)" → 1.0, "(,2.0]" 처럼 하한이 없으면 null. */
    static String lowerBound(String v) {
        v = v.strip();
        if (!v.startsWith("[") && !v.startsWith("(")) return v;
        String inner = v.substring(1, v.length() - 1);
        String first = inner.split(",", -1)[0].strip();
        return first.isEmpty() || v.startsWith("(") ? null : first;
    }

    private static final Pattern PROP = Pattern.compile("\\$\\{([^}]+)}");

    /** ${이름} 을 props 로 푼다(풀리지 않은 것은 그대로 남긴다). null 은 null. */
    static String interpolate(String s, Map<String, String> props) {
        if (s == null) return null;
        for (int pass = 0; pass < 10 && s.contains("${"); pass++) {
            Matcher m = PROP.matcher(s);
            StringBuilder sb = new StringBuilder();
            boolean changed = false;
            while (m.find()) {
                String v = props.get(m.group(1));
                if (v == null) {
                    m.appendReplacement(sb, Matcher.quoteReplacement(m.group()));
                } else {
                    m.appendReplacement(sb, Matcher.quoteReplacement(v));
                    changed = true;
                }
            }
            m.appendTail(sb);
            s = sb.toString();
            if (!changed) break;
        }
        return s;
    }

    // ------------------------------------------------------------------ 캐시·잠금 파일

    private Path fileOf(Library lib, String ext) { return cache.resolve(relative(lib, ext)); }

    private static String relative(Library lib, String ext) {
        String base = lib.artifact() + "-" + lib.version() + (lib.classifier() == null ? "" : "-" + lib.classifier());
        return lib.group().replace('.', '/') + "/" + lib.artifact() + "/" + lib.version() + "/" + base + "." + ext;
    }

    private void loadLock() {
        if (!Files.isRegularFile(lockFile)) return;
        try {
            for (String line : Files.readAllLines(lockFile, StandardCharsets.UTF_8)) {
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int i = line.lastIndexOf('=');
                if (i <= 0) continue;
                lock.put(line.substring(0, i).strip(), line.substring(i + 1).strip().toLowerCase(Locale.ROOT));
            }
        } catch (IOException e) {
            log.warn(Lang.t("lib.records-read-failed", lockFile, e.getMessage()));
        }
    }

    private synchronized void record(String coord, String sha) throws LibraryException {
        if (sha.equals(lock.get(coord))) return;
        lock.put(coord, sha);
        StringBuilder sb = new StringBuilder("# sha256 of the jars downloaded by automatic library loading - a different file is neither downloaded nor used. If the update is intended, delete the line.\n");
        lock.forEach((k, v) -> sb.append(k).append('=').append(v).append('\n'));
        try {
            store(lockFile, sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (LibraryException e) {
            lock.remove(coord);
            throw e;
        }
    }

    private static void store(Path target, byte[] body) throws LibraryException {
        Path tmp = null;
        try {
            Files.createDirectories(target.getParent());
            tmp = Files.createTempFile(target.getParent(), "dl-", ".tmp");
            Files.write(tmp, body, StandardOpenOption.TRUNCATE_EXISTING);
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            if (tmp != null) deleteQuietly(tmp);
            throw new LibraryException(Lang.t("lib.write-failed", target, e.getMessage()), e);
        }
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // 다음에 덮어쓴다
        }
    }

    // ------------------------------------------------------------------ 해시

    private static MessageDigest digest(String alg) {
        try {
            return MessageDigest.getInstance(alg);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256(byte[] data) { return hex(digest("SHA-256").digest(data)); }

    private String sha256(Path file) throws LibraryException {
        MessageDigest md = digest("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[64 * 1024];
            for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
        } catch (IOException e) {
            throw new LibraryException(Lang.t("lib.read-failed", file, e.getMessage()), e);
        }
        return hex(md.digest());
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
        return sb.toString();
    }

    // ------------------------------------------------------------------ HTTP

    /** java.net.http 로 가져온다. https 만(리다이렉트도 https→http 는 따르지 않는다), 429/5xx 와 연결 실패는 몇 번 다시 시도한다(인터넷이 잠깐 끊긴 것). */
    static final class HttpFetcher implements Fetcher {
        private final HttpClient client;
        private final int timeoutSeconds;
        private final long retryDelayMillis;

        HttpFetcher(int timeoutSeconds, long retryDelayMillis) {
            this.timeoutSeconds = timeoutSeconds;
            this.retryDelayMillis = retryDelayMillis;
            this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(timeoutSeconds)).followRedirects(HttpClient.Redirect.NORMAL).build();
        }

        @Override
        public byte[] get(URI uri, long maxBytes) throws IOException {
            IOException last = null;
            long start = System.nanoTime();
            // 429·5xx 는 4번(거울이 있으면 넘어간다). 연결이 잠깐 끊긴 것은 두 번 더(1·2·4·8·16초) — 첫 실행에 받는 것이 많아 한 번은 겪는다.
            // 응답 없는 네트워크에서 제한 시간이 쌓이지 않게, 그 두 번은 여기까지 30초(기본 지연에서)를 넘지 않았을 때만.
            for (int attempt = 0; attempt < 4 || attempt < 6 && !(last instanceof HttpStatusException)
                    && System.nanoTime() - start < retryDelayMillis * 30_000_000L; attempt++) {
                if (attempt > 0) {
                    try {
                        Thread.sleep(retryDelayMillis << (attempt - 1));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IOException("interrupted");
                    }
                }
                try {
                    HttpResponse<InputStream> r = client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(timeoutSeconds))
                            .header("User-Agent", "Furnace-Libraries").GET().build(), HttpResponse.BodyHandlers.ofInputStream());
                    try (InputStream in = r.body()) {
                        int code = r.statusCode();
                        if (code == 404) return null;
                        if (code == 429 || code >= 500) {
                            last = new RetriesExhausted("HTTP " + code + " (" + uri + ")");
                            continue;
                        }
                        if (code != 200) throw new HttpStatusException("HTTP " + code + " (" + uri + ")");
                        long len = r.headers().firstValueAsLong("Content-Length").orElse(-1);
                        if (len > maxBytes) throw new HttpStatusException(Lang.t("lib.too-big", maxBytes, uri));
                        byte[] data = in.readNBytes((int) Math.min(maxBytes + 1, Integer.MAX_VALUE - 8));
                        if (data.length > maxBytes) throw new HttpStatusException(Lang.t("lib.too-big", maxBytes, uri));
                        return data;
                    }
                } catch (HttpStatusException e) {
                    throw e;
                } catch (IOException e) {
                    last = e;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("interrupted");
                }
            }
            throw last != null ? last : new IOException("download failed: " + uri);
        }
    }
}
