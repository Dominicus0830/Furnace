package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import org.domi.furnace.compat.paper.fixtures.DeprecatedListenerPlugin;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper PaperEventManager.registerEvents: @Deprecated 이벤트의 처리기를 달면 경고 한 번(기본 상태는 @Warning(value=true) 인 것만). */
class DeprecatedEventWarningTest {

    private static final class Tee extends java.io.OutputStream {
        private final java.io.OutputStream a, b;
        Tee(java.io.OutputStream a, java.io.OutputStream b) { this.a = a; this.b = b; }
        @Override public void write(int x) throws java.io.IOException { a.write(x); b.write(x); }
        @Override public void write(byte[] buf, int off, int len) throws java.io.IOException { a.write(buf, off, len); b.write(buf, off, len); }
    }

    @TempDir
    Path tmp;

    @Test
    void registeringAListenerForADeprecatedEventWarns() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("dep.jar"), """
                name: Dep
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.DeprecatedListenerPlugin
                api-version: '1.21'
                authors: [Nag]
                """, Map.of(), DeprecatedListenerPlugin.class);
        java.io.PrintStream oldOut = System.out;
        java.io.ByteArrayOutputStream captured = new java.io.ByteArrayOutputStream();
        System.setOut(new java.io.PrintStream(new Tee(oldOut, captured), true));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            String log = captured.toString();
            assertTrue(log.contains("has registered a listener for com.destroystokyo.paper.event.brigadier.CommandRegisteredEvent")
                    && log.contains("but the event is Deprecated.") && log.contains("[Nag]"), log);
            // 기본 상태에서 @Warning(value=false) 인 낡은 이벤트(PlayerChatEvent)는 경고하지 않는다(Paper 와 같다)
            assertTrue(!log.contains("registered a listener for org.bukkit.event.player.PlayerChatEvent"), log);
        } finally {
            System.setOut(oldOut);
        }
    }
}
