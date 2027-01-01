package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** plugins/update/ 의 같은 이름 jar 가 시작할 때 기존 것을 바꾼다(Paper). */
class PluginUpdatesTest {

    private static Path jar(Path dir, String file, String name, String version) throws IOException {
        Path p = dir.resolve(file);
        try (var out = new JarOutputStream(Files.newOutputStream(p))) {
            out.putNextEntry(new JarEntry("furnace-plugin.yml"));
            out.write(("name: " + name + "\nversion: " + version + "\nmain: none.Main\napi-version: '1'\n").getBytes());
        }
        return p;
    }

    private static String text(Path jar) throws IOException {
        try (var jf = new JarFile(jar.toFile())) {
            return new String(jf.getInputStream(jf.getEntry("furnace-plugin.yml")).readAllBytes());
        }
    }

    @Test
    void sameNameIsReplacedAndRenamed(@TempDir Path dir) throws Exception {
        Path update = Files.createDirectories(dir.resolve("update"));
        jar(dir, "a-1.jar", "Alpha", "1");
        jar(dir, "b.jar", "Beta", "1");
        jar(update, "a-2.jar", "Alpha", "2");
        jar(update, "other.jar", "Gamma", "1");
        PluginBootstrapper.bootstrap(dir, PluginSettings.DEFAULT, java.util.List.of());
        assertFalse(Files.exists(dir.resolve("a-1.jar")));
        assertTrue(text(dir.resolve("a-2.jar")).contains("version: 2"));
        assertTrue(Files.exists(dir.resolve("b.jar")));
        assertFalse(Files.exists(update.resolve("a-2.jar")));
        assertTrue(Files.exists(update.resolve("other.jar")), "없는 플러그인의 파일은 남긴다");
    }

    @Test
    void renameCollisionKeepsTheOtherPlugin(@TempDir Path dir) throws Exception {
        Path update = Files.createDirectories(dir.resolve("update"));
        jar(dir, "a.jar", "Alpha", "1");
        jar(dir, "b.jar", "Beta", "1");
        jar(update, "b.jar", "Alpha", "2");
        PluginBootstrapper.bootstrap(dir, PluginSettings.DEFAULT, java.util.List.of());
        assertTrue(text(dir.resolve("a.jar")).contains("version: 2"));
        assertEquals(true, text(dir.resolve("b.jar")).contains("name: Beta"));
    }
}
