// N-lib-1: 서버 jar 에 통째로 실린 호환 모듈 jar 를 꺼내 서버 제공 라이브러리 로더 아래의 자기 로더에 올린다.
// 로더 순서: 호환 플러그인 로더 → 공유 로더(furnace-server-libraries, 첫 항목이 호환 jar) → 서버 로더.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.domi.furnace.api.plugin.PluginFormat;
import org.domi.furnace.server.plugin.library.LibrarySettings;
import org.domi.furnace.server.plugin.library.ServerLibraries;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CompatJarsTest {

    @TempDir Path tmp;
    private URLClassLoader source;
    private PluginBootstrapper boot;

    @BeforeEach
    void setUp() { PluginFormatsLazyTest.CountingFormat.CONSTRUCTED.set(0); }

    @AfterEach
    void tearDown() throws Exception {
        if (boot != null) boot.prepared().forEach(p -> PluginManagerImpl.closeQuietly(p.loader()));
        if (source != null) source.close();
    }

    /** 서버 jar 흉내: META-INF/furnace/compat/ 에 색인과, 서비스 자원만 든 "호환 모듈" jar. 어댑터 클래스는 시험 클래스패스(부모)에서 온다. */
    private URLClassLoader serverJar(String index, String serviceLine) throws Exception {
        Path res = tmp.resolve("server-res-" + System.nanoTime());
        Path dir = res.resolve("META-INF/furnace/compat");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("index.txt"), index);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(dir.resolve("compat.jar")))) {
            out.putNextEntry(new JarEntry("META-INF/services/" + PluginFormat.class.getName()));
            out.write(serviceLine.getBytes());
            out.closeEntry();
        }
        source = new URLClassLoader(new URL[] {res.toUri().toURL()}, getClass().getClassLoader());
        return source;
    }

    @Test
    void noIndexMeansNotEmbedded() throws Exception {
        try (URLClassLoader empty = new URLClassLoader(new URL[] {tmp.toUri().toURL()}, null)) {
            assertNull(CompatJars.find(empty));
        }
    }

    @Test
    void indexRejectsPathsAndSkipsComments() throws Exception {
        assertEquals(List.of("compat.jar"), CompatJars.find(serverJar("# 주석\n\ncompat.jar\n", "x")).names());
        source.close();
        assertThrows(IllegalStateException.class, () -> CompatJars.find(serverJar("../evil.jar\n", "x")));
    }

    @Test
    void extractIsContentAddressedAndIdempotent() throws Exception {
        CompatJars jars = CompatJars.find(serverJar("compat.jar\n", "a\n"));
        Path out = tmp.resolve("cache");
        Path first = jars.extract(out).get(0);
        long mtime = Files.getLastModifiedTime(first).toMillis();
        Path again = jars.extract(out).get(0);
        assertEquals(first, again, "같은 내용이면 같은 파일");
        assertEquals(mtime, Files.getLastModifiedTime(again).toMillis(), "다시 쓰지 않는다");
        source.close();
        Path changed = CompatJars.find(serverJar("compat.jar\n", "b-다른-내용\n")).extract(out).get(0);
        assertNotEquals(first, changed, "판이 바뀌면 새 파일(열린 옛 파일을 덮어쓰지 않는다)");
        assertFalse(Files.exists(first), "옛 판은 지운다");
        Files.write(changed, new byte[] {1, 2, 3});   // 깨진 파일(내용 해시가 이름과 다름)
        CompatJars.find(source).extract(out);
        assertEquals(CompatJars.find(source).extract(out).get(0), changed);
        assertNotEquals(3L, Files.size(changed), "깨진 파일은 다시 쓴다");
    }

    @Test
    void extractFailureIsRememberedNotHiddenBehindAnEmptyLoader() throws Exception {
        ClassLoader src = serverJar("compat.jar\n", PluginFormatsLazyTest.CountingFormat.class.getName() + "\n");
        Path dir = tmp.resolve("plugins-broken");
        Files.createDirectories(dir.resolve(".libraries"));
        Files.writeString(dir.resolve(".libraries/compat"), "폴더 자리에 파일");
        PluginSystemTest.jar(dir.resolve(PluginBootstrapper.BUKKIT_FOLDER).resolve("b.jar"), "fake.cfg",
                "name=Beta\nmain=org.domi.furnace.server.plugin.TestPlugins$Beta\n", TestPlugins.Beta.class);
        PluginSystemTest.jar(dir.resolve(PluginBootstrapper.BUKKIT_FOLDER).resolve("c.jar"), "fake.cfg",
                "name=Gamma\nmain=org.domi.furnace.server.plugin.TestPlugins$Alpha\n", TestPlugins.Alpha.class);
        try {
            boot = PluginBootstrapper.bootstrap(dir, PluginSettings.DEFAULT, src);
        } catch (RuntimeException e) {
            return;   // 시작이 멈추는 것도 받아들인다 — 빈 로더로 조용히 넘어가지만 않으면 된다
        }
        assertNull(boot.compatJarFiles(), "꺼내지 못했으면 호환 jar 없는 로더를 쓰지 않는다");
        assertNull(boot.sharedLibraryLoader());
        assertEquals(List.of(), boot.prepared().stream().map(p -> p.description().name()).toList());
    }

    @Test
    void compatJarIsTheFirstEntryOfTheSharedLibraryLoader() throws Exception {
        ClassLoader src = serverJar("compat.jar\n", PluginFormatsLazyTest.CountingFormat.class.getName() + "\n");
        Path dir = tmp.resolve("plugins");
        PluginSystemTest.jar(dir.resolve(PluginBootstrapper.BUKKIT_FOLDER).resolve("b.jar"), "fake.cfg",
                "name=Beta\nmain=org.domi.furnace.server.plugin.TestPlugins$Beta\n", TestPlugins.Beta.class);
        boot = PluginBootstrapper.bootstrap(dir, PluginSettings.DEFAULT, src);
        assertEquals(List.of("Beta"), boot.prepared().stream().map(p -> p.description().name()).toList());
        assertEquals(1, PluginFormatsLazyTest.CountingFormat.CONSTRUCTED.get());
        ClassLoader shared = boot.sharedLibraryLoader();
        assertNotNull(shared);
        assertSame(shared, boot.prepared().get(0).loader().getParent(), "호환 플러그인의 부모는 공유 로더");
        URL[] urls = ((URLClassLoader) shared).getURLs();
        assertEquals(boot.compatJarFiles().get(0).toUri().toURL(), urls[0], "호환 jar 가 공유 로더의 첫 항목 — 호환 계층과 라이브러리가 서로 본다");
        assertNotNull(shared.getResource("META-INF/services/" + PluginFormat.class.getName()));
        assertTrue(boot.compatJarFiles().get(0).getFileName().toString().startsWith("compat-"));
        assertEquals(java.util.Set.of(), boot.compatCoreGroups(), "이 흉내 jar 는 라이브러리 표지가 없다");
    }

    @Test
    void shellsNeedMojangLoggingEvenWithoutAMarker() throws Exception {
        ClassLoader src = serverJar("compat.jar\nfurnace-compat-shells.jar\n", PluginFormatsLazyTest.CountingFormat.class.getName() + "\n");
        Path shells = Path.of(source.getResource("META-INF/furnace/compat/index.txt").toURI()).resolveSibling("furnace-compat-shells.jar");
        new JarOutputStream(Files.newOutputStream(shells), new java.util.jar.Manifest()).close();
        Path dir = tmp.resolve("plugins");
        PluginSystemTest.jar(dir.resolve(PluginBootstrapper.BUKKIT_FOLDER).resolve("b.jar"), "fake.cfg",
                "name=Beta\nmain=org.domi.furnace.server.plugin.TestPlugins$Beta\n", TestPlugins.Beta.class);
        var libs = org.domi.furnace.server.plugin.library.LibrarySettings.DEFAULT.withOffline(true).withCache(tmp.resolve("libcache"));
        boot = PluginBootstrapper.bootstrap(dir, PluginSettings.DEFAULT.withLibraries(libs), src);
        assertEquals(java.util.Set.of("mojang-logging"), boot.compatCoreGroups());
    }

    @Test
    void bothPathsAtOnceRefuseToStart() throws Exception {
        Path res = tmp.resolve("both");
        Files.createDirectories(res.resolve("META-INF/services"));
        Files.writeString(res.resolve("META-INF/services/" + PluginFormat.class.getName()), PluginFormatsLazyTest.CountingFormat.class.getName() + "\n");
        ClassLoader embedded = serverJar("compat.jar\n", "x\n");
        try (URLClassLoader both = new URLClassLoader(new URL[] {res.toUri().toURL()}, embedded)) {
            assertThrows(IllegalStateException.class, () -> PluginBootstrapper.bootstrap(tmp.resolve("p"), PluginSettings.DEFAULT, both));
        }
    }

    @Test
    void furnaceOnlyPluginsNeverExtractTheCompatJar() throws Exception {
        ClassLoader src = serverJar("compat.jar\n", PluginFormatsLazyTest.CountingFormat.class.getName() + "\n");
        Path dir = tmp.resolve("plugins");
        PluginSystemTest.jar(dir.resolve("a.jar"), "furnace-plugin.yml",
                "name: Alpha\nversion: 1\nmain: org.domi.furnace.server.plugin.TestPlugins$Alpha\n", TestPlugins.Alpha.class);
        boot = PluginBootstrapper.bootstrap(dir, needed(), src);
        assertNull(boot.compatJarFiles(), "Bukkit 플러그인이 없으면 호환 모듈을 꺼내지도 올리지도 않는다(needed)");
        assertFalse(Files.exists(dir.resolve(".libraries/compat")));
        assertEquals(0, PluginFormatsLazyTest.CountingFormat.CONSTRUCTED.get());
    }

    @Test
    void allModeExtractsOnFirstStartWithoutLoading() throws Exception {
        ClassLoader src = serverJar("compat.jar\n", PluginFormatsLazyTest.CountingFormat.class.getName() + "\n");
        Path dir = tmp.resolve("plugins");
        boot = PluginBootstrapper.bootstrap(dir, PluginSettings.DEFAULT, src, new ServerLibraries(List.of()));
        assertNull(boot.compatJarFiles(), "올리지는 않는다");
        try (var files = Files.list(dir.resolve(".libraries/compat"))) {
            assertTrue(files.anyMatch(f -> f.getFileName().toString().startsWith("compat-")), "첫 시작에 꺼내 둔다");
        }
        assertEquals(0, PluginFormatsLazyTest.CountingFormat.CONSTRUCTED.get());
    }

    private static PluginSettings needed() {
        return PluginSettings.DEFAULT.withLibraries(PluginSettings.DEFAULT.libraries().withCompat(LibrarySettings.CompatMode.NEEDED));
    }
}
