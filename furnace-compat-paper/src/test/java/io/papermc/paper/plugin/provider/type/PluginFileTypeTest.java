package io.papermc.paper.plugin.provider.type;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper 처럼 paper-plugin.yml 을 먼저 보고, 서버가 불러올 때와 같은 설명을 읽는다. */
class PluginFileTypeTest {

    @TempDir
    Path dir;

    private Path jar(String name, String... entries) throws IOException {
        Path file = dir.resolve(name);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(file))) {
            for (int i = 0; i < entries.length; i += 2) {
                out.putNextEntry(new JarEntry(entries[i]));
                out.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return file;
    }

    @Test
    void guessesTypeAndReadsDescription() throws Exception {
        String spigot = "name: Old\nversion: '1'\nmain: a.Main\ndepend: [Vault]\n";
        String paper = "name: New\nversion: '2'\nmain: b.Main\napi-version: '1.20'\n";
        try (JarFile file = new JarFile(jar("a.jar", "plugin.yml", spigot).toFile())) {
            assertSame(PluginFileType.SPIGOT, PluginFileType.guessType(file));
            var meta = PluginFileType.SPIGOT.getConfig(file);
            assertEquals("Old", meta.getName());
            assertEquals(List.of("Vault"), meta.getPluginDependencies());
        }
        try (JarFile file = new JarFile(jar("b.jar", "plugin.yml", spigot, "paper-plugin.yml", paper).toFile())) {
            assertSame(PluginFileType.PAPER, PluginFileType.guessType(file));
            assertEquals("New", PluginFileType.PAPER.getConfig(file).getName());
        }
        try (JarFile file = new JarFile(jar("c.jar", "readme.txt", "x").toFile())) {
            assertNull(PluginFileType.guessType(file));
        }
    }
}
