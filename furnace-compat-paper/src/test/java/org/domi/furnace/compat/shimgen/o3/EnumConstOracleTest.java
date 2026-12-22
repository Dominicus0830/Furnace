package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 몸통 복사가 Paper 생성자·인자로 만든 껍데기 열거형 상수를 바닐라 상수와 견준다: 상수마다 같은 이름의 인스턴스 필드 값.
 * 값 견주기는 원시형·문자열·열거형(선언 클래스.이름)·배열·모음까지 정확히, 그 밖의 객체는 null 여부만.
 * shim 쪽 필드가 전부 빈 상수(서버 없이 인자 계산이 던져 비상 생성자로 만든 것)는 다름이 아니라 빈 상수로 센다.
 * CI 로그에는 숫자만, 이름 든 표는 build/ 에만.
 */
@Tag("full-shells")
class EnumConstOracleTest {

    /** 바닐라는 처음 부를 때 채우고 Paper 는 클래스 초기화 때 미리 채우는 캐시(여러 스레드가 함께 쓰므로) — 우리는 Paper 를 따른다. */
    private static final java.util.Set<String> PAPER_EAGER = java.util.Set.of("com.mojang.math.OctahedralGroup#rotatedDirections");

    @Test
    void paperBuiltEnumConstantsMatchVanilla() throws Exception {
        List<String> enums = new ArrayList<>();
        try (ZipFile z = new ZipFile(System.getProperty("furnace.fullShells.jar"))) {
            String idx = new String(z.getInputStream(z.getEntry("META-INF/furnace/full-shells/body-copies.txt")).readAllBytes(), StandardCharsets.UTF_8);
            TreeSet<String> names = new TreeSet<>();
            for (String line : idx.split("\n")) {
                int h = line.indexOf("#<init>(Ljava/lang/String;I");
                if (h > 0) names.add(line.substring(0, h).replace('/', '.'));
            }
            enums.addAll(names);
        }
        Path tmp = Files.createTempDirectory("o3-enum");
        List<URL> vanUrls = new ArrayList<>();
        List<String> vanPaths = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            vanUrls.add(Path.of(line.trim()).toUri().toURL());
            vanPaths.add(line.trim());
        }
        EntityOracleTest.compileVanillaProbe(tmp, vanPaths, "VanillaRegistryProbe");
        vanUrls.add(0, tmp.toUri().toURL());
        int classes = 0, paperConstants = 0, constants = 0, same = 0, emptyConstants = 0, notInVanilla = 0, fieldsCompared = 0;
        List<String> failures = new ArrayList<>();
        StringBuilder table = new StringBuilder("# enum constant oracle (names - build output only)\n\n");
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
                for (String name : enums) {
                    Class<?> vc, sc;
                    try {
                        vc = Class.forName(name, false, van);
                    } catch (ClassNotFoundException e) {
                        notInVanilla++;   // Paper 만의 열거형
                        continue;
                    }
                    sc = Class.forName(name, false, shim);
                    if (!sc.isEnum() || !vc.isEnum()) continue;   // (String,int…) 생성자를 가진 보통 클래스
                    Class.forName(name, true, shim);
                    classes++;
                    Map<String, Object> vk = constants(vc), sk = constants(sc);
                    if (!vk.keySet().equals(sk.keySet())) paperConstants++;   // Paper 가 상수를 더한 열거형(Paper 를 따른다) — 둘 다 있는 상수만 견준다
                    List<Field> vf = instanceFields(vc), sf = instanceFields(sc);
                    for (var e : vk.entrySet()) {
                        Object v = e.getValue(), s = sk.get(e.getKey());
                        if (s == null) continue;
                        constants++;
                        String diff = null;
                        int nonNullShim = 0, compared = 0;
                        for (Field f : vf) {
                            Field g = sf.stream().filter(x -> x.getName().equals(f.getName())).findFirst().orElse(null);
                            if (g == null) continue;
                            Object a = f.get(v), b = g.get(s);
                            if (b != null && !(b instanceof Number n && n.doubleValue() == 0) && !(b instanceof Boolean bo && !bo)) nonNullShim++;
                            compared++;
                            String fa = fmt(a, 0), fb = fmt(b, 0);
                            if (PAPER_EAGER.contains(name + "#" + f.getName())) {
                                assertTrue(a == null && b != null, name + "#" + f.getName() + " must be lazy in vanilla and ready in Paper");
                                continue;
                            }
                            if (!fa.equals(fb) && diff == null) diff = f.getName() + ": vanilla=" + fa + " shim=" + fb;
                        }
                        fieldsCompared += compared;
                        if (diff == null) {
                            same++;
                        } else if (nonNullShim == 0) {
                            emptyConstants++;
                            table.append("- ").append(name).append('.').append(e.getKey()).append(": empty in shim (argument threw without a server)\n");
                        } else {
                            failures.add(name + "." + e.getKey() + " " + diff);
                            table.append("- ").append(name).append('.').append(e.getKey()).append(": DIFFERS ").append(diff).append('\n');
                        }
                    }
                }
            } finally {
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        Path report = Path.of("build/reports/enum-const-oracle.md");
        Files.createDirectories(report.getParent());
        Files.writeString(report, table);
        System.out.printf("[enum oracle] enums=%d (paper-changed constants %d) constants=%d same=%d empty=%d differ=%d fields=%d paperOnly=%d%n", classes, paperConstants, constants, same, emptyConstants,
                failures.size(), fieldsCompared, notInVanilla);
        assertEquals(List.of(), failures, "enum constants differ (see build/reports/enum-const-oracle.md)");
        assertTrue(same > 0, "no Paper-built enum constant was compared");
    }

    private static Map<String, Object> constants(Class<?> c) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Object o : c.getEnumConstants()) m.put(((Enum<?>) o).name(), o);
        return m;
    }

    private static List<Field> instanceFields(Class<?> c) {
        List<Field> out = new ArrayList<>();
        for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) continue;
            f.setAccessible(true);
            out.add(f);
        }
        return out;
    }

    /** 견줄 수 있는 꼴: 원시형·문자열·열거형·배열·모음은 내용, 그 밖의 객체는 "obj". */
    static String fmt(Object v, int depth) {
        if (v == null) return "null";
        if (v instanceof Enum<?> e) return e.getDeclaringClass().getName() + "." + e.name();
        if (v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Character) return v.getClass().getSimpleName() + ":" + v;
        if (depth > 3) return "obj";
        if (v.getClass().isArray()) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < Array.getLength(v); i++) sb.append(i == 0 ? "" : ",").append(fmt(Array.get(v, i), depth + 1));
            return sb.append(']').toString();
        }
        if (v instanceof Collection<?> c) {
            List<String> parts = new ArrayList<>();
            for (Object o : c) parts.add(fmt(o, depth + 1));
            if (v instanceof java.util.Set<?>) java.util.Collections.sort(parts);   // 해시 집합 순서는 로더마다 다르다
            return "(" + String.join(",", parts) + ")";
        }
        return "obj";
    }
}
