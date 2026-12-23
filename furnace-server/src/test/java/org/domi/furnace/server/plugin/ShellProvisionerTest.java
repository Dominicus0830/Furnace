package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 첫 기동 껍데기 생성이 실패했을 때 반쯤 만든 결과가 남지 않는다. */
class ShellProvisionerTest {

    @Test
    void failedGenerationLeavesNothingBehind(@TempDir Path tmp) throws IOException {
        Path res = tmp.resolve("res");
        Path gen = res.resolve(ShellProvisioner.DIR);
        Files.createDirectories(gen.resolve("lib"));
        Files.writeString(gen.resolve("index.txt"), "lib/empty.jar\n");
        Files.write(gen.resolve("lib/empty.jar"), new byte[0]);   // 생성기 클래스가 없다 — 자식 JVM 이 바로 실패한다
        Path dir = Files.createDirectories(tmp.resolve("compat"));
        Path module = Files.writeString(dir.resolve("furnace-compat-paper-0000000000000000.jar"), "x");
        try (URLClassLoader loader = new URLClassLoader(new URL[] {res.toUri().toURL()}, null)) {
            ShellProvisioner p = new ShellProvisioner(loader, tmp);
            assertTrue(p.available());
            assertThrows(IOException.class, () -> p.provide(dir, module));
        }
        try (var files = Files.list(dir)) {
            assertFalse(files.anyMatch(f -> f.getFileName().toString().startsWith("furnace-compat-shells") || f.getFileName().toString().equals("shellgen-work")));
        }
    }
}
