package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 첫 기동 껍데기 생성: 실패해도 반쯤 만든 결과가 남지 않고, 함께 켜져도 한 번만 만든다. */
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

    @Test
    void serversSharingTheFolderBuildOnce(@TempDir Path tmp) throws Exception {
        Path res = tmp.resolve("res");
        Path gen = res.resolve(ShellProvisioner.DIR);
        Files.createDirectories(gen.resolve("lib"));
        Files.writeString(gen.resolve("index.txt"), "lib/fake.jar\n");
        fakeGenerator(gen.resolve("lib/fake.jar"));
        Path dir = Files.createDirectories(tmp.resolve("compat"));
        Path module = Files.writeString(dir.resolve("furnace-compat-paper-0000000000000000.jar"), "x");
        var pool = Executors.newFixedThreadPool(2);
        try (URLClassLoader loader = new URLClassLoader(new URL[] {res.toUri().toURL()}, null)) {
            Callable<Path> start = () -> new ShellProvisioner(loader, tmp).provide(dir, module);
            var results = pool.invokeAll(List.of(start, start));
            assertEquals(results.get(0).get(), results.get(1).get());
            assertEquals("1", Files.readString(results.get(0).get()), "생성기가 두 번 돌았다");
        } finally {
            pool.shutdownNow();
        }
    }

    private static void fakeGenerator(Path jar) throws IOException {
        Manifest m = new Manifest();
        m.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        m.getMainAttributes().put(Attributes.Name.MAIN_CLASS, FakeGenerator.class.getName());
        String entry = FakeGenerator.class.getName().replace('.', '/') + ".class";
        try (var out = new JarOutputStream(Files.newOutputStream(jar), m);
             var in = ShellProvisionerTest.class.getClassLoader().getResourceAsStream(entry)) {
            out.putNextEntry(new JarEntry(entry));
            in.transferTo(out);
        }
    }

    /** 자식 JVM 에서 도는 가짜 생성기: 돈 횟수를 적고, 도는 동안 작업 폴더가 지워지지 않았는지 본다. */
    public static final class FakeGenerator {
        public static void main(String[] args) throws Exception {
            Path work = Path.of(args[0]).getParent();
            Path out = Path.of(args[4]);
            Path count = out.resolveSibling("runs");
            Files.writeString(count, "1", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            Thread.sleep(500);
            if (!Files.isDirectory(work.resolve("bundle"))) System.exit(3);
            Files.writeString(out, Files.readString(count));
        }
    }
}
