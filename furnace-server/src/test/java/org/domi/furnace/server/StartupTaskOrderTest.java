package org.domi.furnace.server;

import org.domi.furnace.api.event.server.ServerLoadEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 진짜 서버를 따로 띄워 시작 순서를 본다: 플러그인이 켜지기 전에 건 전역 지연 작업은 Paper 처럼 플러그인을 다 켜고 ServerLoadEvent 가 간 뒤 첫 서버 틱에 돈다
 * (예전에는 벽시계 50ms 로 세어 월드 준비보다 먼저 돌았다 — squaremap 이 아직 없는 폴더에 쓰다 실패).
 */
class StartupTaskOrderTest {

    @TempDir
    Path dir;

    public static final class OrderPlugin extends FurnacePlugin {
        static void note(String line) {
            try {
                Files.writeString(Path.of("order.txt"), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public void onLoad() {
            note("load");
            server().scheduler().global().executeDelayed(() -> {
                note("task");
                Runtime.getRuntime().halt(0);   // 볼 것은 다 봤다
            }, 1);
        }

        @Override
        public void onEnable() {
            note("enable");
            server().events().subscribe(this, ServerLoadEvent.class, e -> note("server-load"));
        }
    }

    @Test
    void delayedTasksWaitForTheFirstServerTick() throws Exception {
        Files.writeString(dir.resolve("eula.txt"), "eula=true\n");
        int port;
        try (ServerSocket s = new ServerSocket(0)) { port = s.getLocalPort(); }
        Files.writeString(dir.resolve("server.properties"), "level-type=minecraft\\:flat\nonline-mode=false\nallow-nether=false\nserver-ip=127.0.0.1\nserver-port=" + port + "\n");
        Path jar = Files.createDirectories(dir.resolve("plugins")).resolve("order.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            out.putNextEntry(new JarEntry("furnace-plugin.yml"));
            out.write(("name: Order\nversion: 1\nmain: " + OrderPlugin.class.getName() + "\n").getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
            String path = OrderPlugin.class.getName().replace('.', '/') + ".class";
            try (InputStream in = OrderPlugin.class.getClassLoader().getResourceAsStream(path)) {
                out.putNextEntry(new JarEntry(path));
                out.write(in.readAllBytes());
                out.closeEntry();
            }
        }
        Path log = dir.resolve("out.log");
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Xmx1g",
                "-cp", System.getProperty("java.class.path"), FurnaceMain.class.getName(), "--nogui")
                .directory(dir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(p.waitFor(120, TimeUnit.SECONDS), () -> "서버가 첫 틱까지 가지 않았다:\n" + read(log));
        } finally {
            p.destroyForcibly();
        }
        assertTrue(Files.exists(dir.resolve("order.txt")), () -> read(log));
        assertEquals(List.of("load", "enable", "server-load", "task"), Files.readAllLines(dir.resolve("order.txt")), () -> read(log));
    }

    private static String read(Path f) {
        try {
            return Files.readString(f);
        } catch (IOException e) {
            return e.toString();
        }
    }
}
