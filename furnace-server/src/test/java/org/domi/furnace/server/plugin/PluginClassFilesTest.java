package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.domi.furnace.api.plugin.ClassTransformer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 변환기가 받는 클래스 파일 읽기(ClassTransformer.ClassFiles): 플러그인 jar → libraries jar 순으로 바이트만 주고(클래스를 정의하지 않는다),
 * 부모(서버·JDK) 클래스는 주지 않는다. 필드 리다이렉트가 libraries 상위 클래스를 따라가는 길(PR 680 검토 필수 1).
 */
class PluginClassFilesTest {
    @TempDir Path dir;

    private Path jar(String name, String cls, String source) throws Exception {
        Path src = dir.resolve("src-" + name);
        Path file = src.resolve(cls + ".java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, source);
        Path out = dir.resolve("out-" + name);
        Files.createDirectories(out);
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, jc.run(null, null, null, "-d", out.toString(), file.toString()));
        Path jar = dir.resolve(name + ".jar");
        try (JarOutputStream jo = new JarOutputStream(Files.newOutputStream(jar))) {
            jo.putNextEntry(new JarEntry(cls + ".class"));
            jo.write(Files.readAllBytes(out.resolve(cls + ".class")));
            jo.closeEntry();
        }
        return jar;
    }

    @Test
    void transformerSeesPluginAndLibraryClassFilesButNotTheServers() throws Exception {
        Path plugin = jar("plugin", "rev/A", "package rev; public class A {}");
        Path lib = jar("lib", "lib/L", "package lib; public class L { public int hurtTime; }");
        Map<String, Boolean> seen = new HashMap<>();
        ClassTransformer t = new ClassTransformer() {
            @Override
            public byte[] transform(String className, byte[] bytes) { throw new AssertionError("서버는 파일 읽기가 있는 쪽을 불러야 한다"); }

            @Override
            public byte[] transform(ClassFiles files, String className, byte[] bytes) {
                for (String n : List.of("rev/A", "lib/L", "java/lang/Object", "org/domi/furnace/server/plugin/PluginManagerImpl", "nope/Gone")) {
                    seen.put(n, files.find(n) != null);
                }
                return null;
            }
        };
        try (var loader = new PluginManagerImpl.PluginClassLoader(plugin, null, false, List.of(lib), t)) {
            assertEquals("rev.A", loader.loadClass("rev.A").getName());
        }
        assertEquals(Map.of("rev/A", true, "lib/L", true, "java/lang/Object", false,
                "org/domi/furnace/server/plugin/PluginManagerImpl", false, "nope/Gone", false), seen);
    }

    /**
     * libraries jar 의 클래스도 같은 변환기를 거친다(PR 690 검토 조건 1). 바꾼 바이트는 라이브러리 jar 를 코드 출처로 정의하고, 바꿀 것이 없으면
     * URLClassLoader 가 그대로 정의한다 — 어느 쪽이든 코드 출처는 그 라이브러리 jar 다.
     */
    @Test
    void libraryClassesGoThroughTheTransformerToo() throws Exception {
        Path plugin = jar("plugin2", "rev/A", "package rev; public class A {}");
        Path lib = jar("lib2", "lib/L", "package lib; public class L { public int hurtTime; }");
        Path lib3 = jar("lib3", "lib/M", "package lib; public class M {}");
        List<String> seen = new java.util.ArrayList<>();
        ClassTransformer t = new ClassTransformer() {
            @Override
            public byte[] transform(String className, byte[] bytes) { throw new AssertionError(); }

            @Override
            public byte[] transform(ClassFiles files, String className, byte[] bytes) {
                synchronized (seen) { seen.add(className); }
                return className.equals("lib.L") ? bytes.clone() : null;   // L 은 "바꿨다"(같은 바이트), M 은 그대로
            }
        };
        try (var loader = new PluginManagerImpl.PluginClassLoader(plugin, null, false, List.of(lib, lib3), t)) {
            Class<?> l = loader.loadClass("lib.L");
            Class<?> m = loader.loadClass("lib.M");
            assertSame(loader, l.getClassLoader());
            assertSame(loader, m.getClassLoader());
            assertEquals(lib.toUri().toURL(), l.getProtectionDomain().getCodeSource().getLocation());
            assertEquals(lib3.toUri().toURL(), m.getProtectionDomain().getCodeSource().getLocation());
            assertNotNull(l.getField("hurtTime"));
        }
        assertEquals(List.of("lib.L", "lib.M"), seen);
    }
}
