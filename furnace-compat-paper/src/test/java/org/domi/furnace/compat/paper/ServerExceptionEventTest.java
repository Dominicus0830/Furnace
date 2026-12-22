package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.server.ServerExceptionEvent;
import com.destroystokyo.paper.exception.ServerCommandException;
import com.destroystokyo.paper.exception.ServerEventException;
import com.destroystokyo.paper.exception.ServerException;
import com.destroystokyo.paper.exception.ServerSchedulerException;
import com.destroystokyo.paper.exception.ServerTabCompleteException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandException;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** ServerExceptionEvent: 이벤트 처리기·명령·자동완성·스케줄러 작업이 던지면 Paper 와 같은 내용으로 불린다. */
class ServerExceptionEventTest {

    @TempDir
    Path tmp;

    @Test
    void pluginFailuresAreReportedWhereTheyHappen() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            Plugin plugin = Bukkit.getPluginManager().getPlugin("Recorder");
            var seen = new LinkedBlockingQueue<ServerException>();
            var async = new LinkedBlockingQueue<Boolean>();
            Bukkit.getPluginManager().registerEvents(new Listener() {
                @EventHandler
                public void on(ServerExceptionEvent e) {
                    seen.add(e.getException());
                    async.add(e.isAsynchronous());
                    throw new IllegalStateException("오류 처리기의 오류는 다시 알리지 않는다");
                }
            }, plugin);

            // 이벤트 처리기
            Listener bad = new Listener() {
                @EventHandler
                public void on(ServerLoadEvent e) { throw new IllegalStateException("handler"); }
            };
            Bukkit.getPluginManager().registerEvents(bad, plugin);
            var event = new ServerLoadEvent(ServerLoadEvent.LoadType.RELOAD);
            try (var main = PrimaryThread.enter()) {
                Bukkit.getPluginManager().callEvent(event);
            }
            var fromEvent = assertInstanceOf(ServerEventException.class, seen.poll());
            assertEquals("Could not pass event ServerLoadEvent to Recorder v1", fromEvent.getMessage());
            assertSame(plugin, fromEvent.getResponsiblePlugin());
            assertSame(bad, fromEvent.getListener());
            assertSame(event, fromEvent.getEvent());
            assertFalse(async.poll());

            // 명령과 자동완성
            Command boom = new Boom(plugin);
            try (var main = PrimaryThread.enter()) {
                Bukkit.getCommandMap().register("recorder", boom);
                assertThrows(CommandException.class, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "boom a b"));
                var fromCommand = assertInstanceOf(ServerCommandException.class, seen.poll());
                assertEquals("command", fromCommand.getCause().getMessage());
                assertSame(boom, fromCommand.getCommand());
                assertSame(Bukkit.getConsoleSender(), fromCommand.getCommandSender());
                assertEquals(List.of("boom", "a", "b"), List.of(fromCommand.getArguments()));
                assertThrows(CommandException.class, () -> Bukkit.getCommandMap().tabComplete(Bukkit.getConsoleSender(), "boom x"));
                var fromTab = assertInstanceOf(ServerTabCompleteException.class, seen.poll());
                assertEquals("tab", fromTab.getCause().getMessage());
                assertTrue(fromTab.getMessage().startsWith("Unhandled exception executing tab-completer for 'boom x' in "), fromTab.getMessage());
            }
            async.clear();

            // 스케줄러: 주 스레드 작업은 문구와 함께, 비동기 작업은 오류만
            var task = Bukkit.getScheduler().runTask(plugin, () -> { throw new IllegalStateException("sync task"); });
            server.tick(2);
            var fromTask = assertInstanceOf(ServerSchedulerException.class, seen.poll(5, TimeUnit.SECONDS));
            assertEquals("Task #" + task.getTaskId() + " for Recorder v1 generated an exception", fromTask.getMessage());
            assertEquals(task, fromTask.getTask());
            assertFalse(async.poll(5, TimeUnit.SECONDS));
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> { throw new IllegalStateException("async task"); });
            server.tick(2);
            var fromAsync = assertInstanceOf(ServerSchedulerException.class, seen.poll(5, TimeUnit.SECONDS));
            assertEquals("java.lang.IllegalStateException: async task", fromAsync.getMessage());
            assertTrue(async.poll(5, TimeUnit.SECONDS));
            assertTrue(seen.isEmpty(), seen.toString());
        }
    }

    /** 실행도 자동완성도 던지는 명령. */
    private static final class Boom extends Command implements org.bukkit.command.PluginIdentifiableCommand {
        private final Plugin owner;

        Boom(Plugin owner) {
            super("boom");
            this.owner = owner;
        }

        @Override
        public Plugin getPlugin() { return owner; }

        @Override
        public boolean execute(CommandSender sender, String label, String[] args) { throw new IllegalStateException("command"); }

        @Override
        public List<String> tabComplete(CommandSender sender, String alias, String[] args) { throw new IllegalStateException("tab"); }
    }
}
