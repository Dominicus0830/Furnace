package org.domi.furnace.server.data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TableProvisionerTest {

    @Test
    void buildWithoutTheGeneratorDoesNothing(@TempDir Path dir) throws IOException {
        TableProvisioner.ensure(dir);
        assertFalse(Files.exists(dir.resolve("cache")));
    }

    @Test
    void failureLeavesNoTableFolder(@TempDir Path dir) throws IOException {
        Path bundle = dir.resolve("bundle/META-INF/furnace/tablegen");
        Files.createDirectories(bundle.resolve("lib"));
        Files.writeString(bundle.resolve("index.txt"), "lib/broken.jar\n");
        Files.writeString(bundle.resolve("lib/broken.jar"), "not a jar");
        Path server = dir.resolve("server");
        try (var loader = new URLClassLoader(new URL[] {dir.resolve("bundle").toUri().toURL()}, null)) {
            assertThrows(IOException.class, () -> TableProvisioner.ensure(loader, server));
        }
        try (var files = Files.list(server.resolve("cache"))) {
            assertFalse(files.anyMatch(p -> p.getFileName().toString().startsWith("tables") && Files.isDirectory(p)));
        }
    }
}
