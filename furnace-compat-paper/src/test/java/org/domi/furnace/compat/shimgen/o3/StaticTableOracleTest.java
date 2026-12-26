package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 몸통 복사가 Paper 정적 초기화에서 옮긴 표(배열·모음·지도·비트)를 바닐라 값과 견준다(2026-12-22). 표를 만드는 문장만 옮기고 채우는 문장을 빠뜨리면 값은 있는데
 * 덜 찬 표가 되어 조용히 틀린 답을 준다. 견줄 수 있는 값(원시형·문자열·열거형)은 내용까지, 그 밖의 객체는 null 여부만. 서버 없이 못 만든 빈 필드는 건너뛴다.
 * CI 로그에는 숫자만, 이름 든 표는 build/ 에만.
 */
@Tag("full-shells")
class StaticTableOracleTest {

    /** 바닐라 리소스 폴더(assets·data 뿌리)의 경로 표 — 껍데기 jar 에는 Mojang 리소스가 없어 바닐라 몸통도 빈 표를 만든다. */
    private static final java.util.Set<String> NEEDS_VANILLA_RESOURCES = java.util.Set.of("net.minecraft.server.packs.VanillaPackResourcesBuilder#ROOT_DIR_BY_TYPE");

    /** 정적 초기화가 아니라 실행 중 클래스가 올라올 때 채우는 모음 — 어느 클래스를 먼저 올렸는지에 따라 달라 견줄 값이 아니다(1.20.1 엔티티 데이터 번호표). */
    private static final java.util.Set<String> FILLED_AT_RUNTIME = java.util.Set.of("net.minecraft.network.syncher.SynchedEntityData#ENTITY_ID_POOL");

    @Test
    void copiedStaticTablesHoldVanillaContents() throws Exception {
        TreeSet<String> fields = new TreeSet<>();
        try (ZipFile z = new ZipFile(System.getProperty("furnace.fullShells.jar"))) {
            String idx = new String(z.getInputStream(z.getEntry("META-INF/furnace/full-shells/body-copies.txt")).readAllBytes(), StandardCharsets.UTF_8);
            for (String line : idx.split("\n")) {
                int c = line.indexOf(':'), d = c < 0 ? -1 : line.lastIndexOf('.', c);
                if (line.indexOf('#') < 0 && d > 0) fields.add(line.substring(0, d).replace('/', '.') + "#" + line.substring(d + 1, c));
            }
        }
        Path tmp = Files.createTempDirectory("o3-table");
        List<URL> vanUrls = new ArrayList<>();
        List<String> vanPaths = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            vanUrls.add(Path.of(line.trim()).toUri().toURL());
            vanPaths.add(line.trim());
        }
        EntityOracleTest.compileVanillaProbe(tmp, vanPaths, "VanillaRegistryProbe");
        vanUrls.add(0, tmp.toUri().toURL());
        int same = 0, empty = 0, notInVanilla = 0;
        List<String> failures = new ArrayList<>();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader van = new URLClassLoader("vanilla", vanUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
             URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> vp = Class.forName("furnaceo3.VanillaRegistryProbe", true, van);
            Class<?> sp = Class.forName(ShimRegistryProbe.class.getName(), true, shim);
            java.io.PrintStream out = System.out, err = System.err;
            Thread.currentThread().setContextClassLoader(van);
            try {
                vp.getMethod("init").invoke(null);
            } finally {
                System.setOut(out);
                System.setErr(err);
            }
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init").invoke(null);
            try {
                for (String f : fields) {
                    if (NEEDS_VANILLA_RESOURCES.contains(f) || FILLED_AT_RUNTIME.contains(f)) continue;
                    int h = f.indexOf('#');
                    Object v, s;
                    try {
                        v = value(van, f.substring(0, h), f.substring(h + 1));
                    } catch (ReflectiveOperationException | LinkageError e) {
                        notInVanilla++;   // Paper 만의 필드
                        continue;
                    }
                    if (!table(v)) continue;
                    try {
                        s = value(shim, f.substring(0, h), f.substring(h + 1));
                    } catch (ReflectiveOperationException | LinkageError e) {
                        s = null;
                    }
                    if (s == null) empty++;
                    else if (fmt(v, 0).equals(fmt(s, 0))) same++;
                    else failures.add(f + " vanilla=" + cut(fmt(v, 0)) + " shim=" + cut(fmt(s, 0)));
                }
            } finally {
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        Path report = Path.of("build/reports/static-table-oracle.md");
        Files.createDirectories(report.getParent());
        Files.writeString(report, "# static table oracle (names - build output only)\n\n" + String.join("\n", failures) + "\n");
        System.out.printf("[table oracle] same=%d empty=%d differ=%d paperOnly=%d%n", same, empty, failures.size(), notInVanilla);
        assertEquals(0, failures.size(), "static tables differ (see build/reports/static-table-oracle.md)");
        assertTrue(same > 100, "too few static tables were compared: " + same);
    }

    private static Object value(ClassLoader l, String type, String field) throws ReflectiveOperationException {
        Field f = Class.forName(type, true, l).getDeclaredField(field);
        if (!Modifier.isStatic(f.getModifiers())) return null;
        f.setAccessible(true);
        return f.get(null);
    }

    private static boolean table(Object v) { return v != null && (v.getClass().isArray() || v instanceof Collection || v instanceof Map || v instanceof BitSet); }

    private static String cut(String s) { return s.length() > 300 ? s.substring(0, 300) + "…(" + s.length() + ")" : s; }

    /** 순서 없는 모음은 정렬해 견준다. */
    private static String fmt(Object v, int depth) {
        if (v == null) return "null";
        if (v instanceof Enum<?> e) return e.name();
        if (v instanceof Number || v instanceof String || v instanceof Boolean || v instanceof Character || v instanceof BitSet) return v.toString();
        if (depth > 4) return "deep";
        List<String> out = new ArrayList<>();
        if (v.getClass().isArray()) {
            for (int i = 0; i < java.lang.reflect.Array.getLength(v); i++) out.add(fmt(java.lang.reflect.Array.get(v, i), depth + 1));
        } else if (v instanceof Map<?, ?> m) {
            for (var e : m.entrySet()) out.add(fmt(e.getKey(), depth + 1) + "=" + fmt(e.getValue(), depth + 1));
            java.util.Collections.sort(out);
        } else if (v instanceof Collection<?> c) {
            for (Object o : c) out.add(fmt(o, depth + 1));
            if (!(v instanceof List)) java.util.Collections.sort(out);
        } else {
            return "obj";
        }
        return out.toString();
    }
}
