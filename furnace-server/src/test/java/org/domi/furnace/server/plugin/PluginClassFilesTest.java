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
}
