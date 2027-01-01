package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.CommandMap;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.SimplePluginManager;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.compat.paper.fixtures.WiringProbe;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Bukkit {@link SimplePluginManager}: helper 처럼 리플렉션으로 commandMap·knownCommands 를 만지는 플러그인, 플러그인 찾기·켜기·끄기,
 * 권한 API(plugin.yml 권한·실행 중 추가·자식 고치기·구독·권한 방송). 플러그인은 시험 안에서 컴파일한 진짜 jar 다.
 */
@SuppressWarnings("removal")
class SimplePluginManagerTest {

    private static final String YML = """
            name: Spm
            version: '1'
            main: spm.SpmPlugin
            api-version: '1.21'
            provides: [SpmAlias]
            permissions:
              spm.use:
                default: true
                children:
                  spm.child: true
              spm.admin:
                default: op
            """;

    /** helper 의 CommandMapUtil.registerCommand 와 같은 순서: 리플렉션 생성자 → register → knownCommands 에 "플러그인:별칭"·"별칭" 넣기. */
    private static final String PLUGIN = """
            package spm;
            import java.lang.reflect.*;
            import java.util.Map;
            import org.bukkit.Bukkit;
import org.bukkit.Server;
            import org.bukkit.command.*;
            import org.bukkit.plugin.*;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.WiringProbe;
            public final class SpmPlugin extends JavaPlugin implements CommandExecutor {
                @Override public void onEnable() {
                    WiringProbe.plugin = this;
                    try {
                        Constructor<PluginCommand> ctor = PluginCommand.class.getDeclaredConstructor(String.class, Plugin.class);
                        ctor.setAccessible(true);
                        Field cmField = SimplePluginManager.class.getDeclaredField("commandMap");
                        cmField.setAccessible(true);
                        Field kcField = SimpleCommandMap.class.getDeclaredField("knownCommands");
                        kcField.setAccessible(true);
                        CommandMap map = (CommandMap) cmField.get(Bukkit.getServer().getPluginManager());
                        @SuppressWarnings("unchecked") Map<String, Command> known = (Map<String, Command>) kcField.get(map);
                        String[] aliases = {"hcmd", "hcmd2"};
                        PluginCommand c = ctor.newInstance(aliases[0], this);
                        map.register(getDescription().getName(), c);
                        for (String a : aliases) {
                            known.put(getName().toLowerCase() + ":" + a.toLowerCase(), c);
                            known.put(a.toLowerCase(), c);
                        }
                        c.setLabel(aliases[0].toLowerCase());
                        c.setExecutor(this);
                        WiringProbe.LOG.add("map=" + (map == Bukkit.getCommandMap()));
                        getServer().getPluginManager().registerEvents(new BrokenListener(), this);
                        WiringProbe.LOG.add("broken-listener-skipped");
                    } catch (Throwable t) { WiringProbe.failure = t; }
                }
                @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
                    WiringProbe.LOG.add("cmd:" + command.getName() + "|" + label);
                    return true;
                }
            }
            """;

    /** 처리기 인자가 jar 에 없는 클래스(호환 어댑터에 없는 이벤트를 흉내 낸다) — getMethods 가 NoClassDefFoundError. */
    private static final String BROKEN = """
            package spm;
            import org.bukkit.event.*;
            public final class BrokenListener implements Listener {
                @EventHandler public void on(spm.gone.GoneEvent e) {}
            }
            """;

    private static final String GONE = """
            package spm.gone;
            import org.bukkit.event.*;
            public class GoneEvent extends Event {
                private static final HandlerList H = new HandlerList();
                @Override public HandlerList getHandlers() { return H; }
                public static HandlerList getHandlerList() { return H; }
            }
            """;

    private static final String QUIT_YML = """
            name: Quitter
            version: '1'
            main: quit.QuitPlugin
            api-version: '1.21'
            commands:
              quitcmd: {}
            """;

    /** 의존이 없을 때 흔히 하는 것처럼 처음 켤 때 스스로 끈다. */
    private static final String QUIT = """
            package quit;
            import org.bukkit.command.*;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.WiringProbe;
            public final class QuitPlugin extends JavaPlugin {
                static int enables;
                @Override public void onEnable() {
                    enables++;
                    WiringProbe.LOG.add("quit-enable:" + enables + ",cmd=" + (getCommand("quitcmd") != null));
                    if (enables == 1) getServer().getPluginManager().disablePlugin(this);
                }
                @Override public void onDisable() { WiringProbe.LOG.add("quit-disable"); }
                @Override public boolean onCommand(CommandSender s, Command c, String l, String[] a) { WiringProbe.LOG.add("quitcmd"); return true; }
            }
            """;

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { WiringProbe.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path spm = JarCompiler.jar(tmp.resolve("spm.jar"), YML, Map.of("spm.SpmPlugin", PLUGIN, "spm.BrokenListener", BROKEN, "spm.gone.GoneEvent", GONE),
                Set.of("spm.gone."));
        Path quit = JarCompiler.jar(tmp.resolve("quit.jar"), QUIT_YML, Map.of("quit.QuitPlugin", QUIT));
        return FurnaceTestServer.builder().failFast(false).pluginJar(spm).pluginJar(quit).start();
    }

    private static boolean got(TestPlayer tp, String text) {
        for (Text t : tp.messages()) if (t.plainText().contains(text)) return true;
        return false;
    }

    // ------------------------------------------------------------------ helper 의 리플렉션 경로

    @Test
    void helperStyleReflectionFindsTheCommandMapAndKnownCommandsPutAddsWorkingAliases() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertNull(WiringProbe.failure, () -> "onEnable 이 던졌다: " + WiringProbe.failure);
            assertInstanceOf(SimplePluginManager.class, Bukkit.getPluginManager());
            assertTrue(WiringProbe.LOG.contains("map=true"), "SimplePluginManager.commandMap 은 서버의 명령 지도");
            CommandMap map = Bukkit.getCommandMap();
            assertNotNull(map.getCommand("hcmd"));
            assertSame(map.getCommand("hcmd"), map.getCommand("hcmd2"), "knownCommands.put 으로 넣은 별칭");
            assertSame(map.getCommand("hcmd"), map.getCommand("spm:hcmd2"));
            server.execute("hcmd");
            server.execute("hcmd2");
            server.execute("spm:hcmd2");
            server.tick();
            assertEquals(List.of("cmd:hcmd|hcmd", "cmd:hcmd|hcmd2", "cmd:hcmd|spm:hcmd2"),
                    WiringProbe.LOG.stream().filter(l -> l.startsWith("cmd:")).toList());
            // 지우면 트리에서도 빠진다(H4A 그대로)
            Map<String, ?> known = map.getKnownCommands();
            known.remove("hcmd2");
            assertNull(map.getCommand("hcmd2"));
            assertNotNull(map.getCommand("hcmd"));
        }
    }

    @Test
    void knownCommandsPutAcceptsAnyPrefix() throws Exception {
        try (FurnaceTestServer server = start()) {
            var c = Bukkit.getCommandMap().getCommand("hcmd");
            Bukkit.getCommandMap().getKnownCommands().put("other:x", c);   // Paper 의 knownCommands 는 보통 지도다
            assertSame(c, Bukkit.getCommandMap().getCommand("other:x"));
        }
    }

    @Test
    void knownCommandsPutOfAVanillaNameOverridesVanillaLikePaper() throws Exception {
        try (FurnaceTestServer server = start()) {
            var map = Bukkit.getCommandMap();
            var c = map.getCommand("hcmd");
            assertNull(map.getKnownCommands().put("give", c));
            assertSame(c, map.getCommand("spm:give"), "접두어 형태는 붙는다");
            assertSame(c, map.getCommand("give"), "Paper 처럼 플러그인 명령이 바닐라 /give 를 덮는다");
            map.getKnownCommands().remove("give");
            assertNull(map.getCommand("give"), "빼면 바닐라 명령으로 돌아간다");
        }
    }

    @Test
    void listenerWithMissingEventClassIsSkippedLikePaperAndThePluginStaysEnabled() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertNull(WiringProbe.failure, () -> "registerEvents 가 던졌다: " + WiringProbe.failure);
            assertTrue(WiringProbe.LOG.contains("broken-listener-skipped"));
            assertTrue(WiringProbe.plugin.isEnabled());
        }
    }

    // ------------------------------------------------------------------ 찾기·켜기·끄기

    @Test
    void getPluginIsCaseInsensitiveAndKnowsProvides() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            Plugin p = WiringProbe.plugin;
            assertSame(p, pm.getPlugin("Spm"));
            assertSame(p, pm.getPlugin("SPM"));
            assertSame(p, pm.getPlugin("spmalias"), "plugin.yml 의 provides");
            assertNull(pm.getPlugin("nope"));
            assertTrue(pm.isPluginEnabled("spm"));
            assertTrue(pm.isPluginEnabled(p));
            assertFalse(pm.isPluginEnabled((Plugin) null));
            assertEquals(2, pm.getPlugins().length);
        }
    }

    @Test
    void pluginDisablingItselfInOnEnableStaysOffAndEnablePluginTurnsItBackOn() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            Plugin q = pm.getPlugin("Quitter");
            assertNotNull(q);
            assertFalse(q.isEnabled());
            assertFalse(pm.isPluginEnabled("Quitter"));
            assertEquals(List.of("quit-enable:1,cmd=true", "quit-disable"), WiringProbe.LOG.stream().filter(l -> l.startsWith("quit")).toList());
            assertNull(Bukkit.getCommandMap().getCommand("quitcmd"), "끈 플러그인의 명령은 빠진다");

            pm.enablePlugin(q);
            assertTrue(q.isEnabled());
            assertTrue(WiringProbe.LOG.contains("quit-enable:2,cmd=true"), "다시 켤 때 plugin.yml 명령을 다시 올린다");
            server.execute("quitcmd");
            server.tick();
            assertTrue(WiringProbe.LOG.contains("quitcmd"));
            pm.enablePlugin(q);   // 이미 켜져 있으면 아무 일도 없다
            assertEquals(1, WiringProbe.LOG.stream().filter(l -> l.startsWith("quit-enable:2")).count());

            assertThrows(org.bukkit.plugin.InvalidPluginException.class, () -> pm.loadPlugin(tmp.resolve("quit.jar").toFile()));
            assertEquals(0, pm.loadPlugins(tmp.toFile()).length);
        }
    }

    // ------------------------------------------------------------------ 이벤트 스레드 검사

    static final class AsyncPing extends Event {
        private static final HandlerList H = new HandlerList();

        AsyncPing() { super(true); }

        @Override
        public HandlerList getHandlers() { return H; }

        public static HandlerList getHandlerList() { return H; }
    }

    @Test
    void asyncEventOnThePrimaryThreadIsRejectedLikePaper() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            pm.callEvent(new AsyncPing());   // 시험 스레드는 주 스레드가 아니다
            try (PrimaryThread.Scope ignored = PrimaryThread.enter()) {
                IllegalStateException e = assertThrows(IllegalStateException.class, () -> pm.callEvent(new AsyncPing()));
                assertEquals("AsyncPing may only be triggered asynchronously.", e.getMessage());
            }
        }
    }

    static final class SyncPing extends Event {
        static final HandlerList H = new HandlerList();
        volatile Thread ranOn;
        volatile boolean primary;
        volatile boolean onGlobal;

        @Override
        public HandlerList getHandlers() { return H; }

        public static HandlerList getHandlerList() { return H; }
    }

    /**
     * 결정 2026-12-04-sync-event-off-tick-thread(도미니코 12-05 "성공, 주 스레드로 넘겨 처리"): 동기 이벤트를 틱 스레드 밖(플러그인 비동기 작업 등)에서
     * 부르면 Paper 는 거절하지만 Furnace 는 처리기를 전역 스레드(주 스레드 표시)에서 돌리고 끝날 때까지 기다린다 — 부른 쪽은 처리기가 바꾼 값을 본다.
     * 틱 스레드·주 스레드 표시에서는 그 자리에서 돈다.
     */
    @Test
    void syncEventOffTheTickThreadsRunsItsHandlersOnTheMainThreadAndWaits() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            var global = org.domi.furnace.api.Furnace.server().scheduler().global();
            var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
                var ping = (SyncPing) e;
                ping.ranOn = Thread.currentThread();
                ping.primary = Bukkit.isPrimaryThread();
                ping.onGlobal = global instanceof org.domi.furnace.api.concurrent.ThreadOwner o && o.isOwnerThread();
            }, org.bukkit.event.EventPriority.NORMAL, WiringProbe.plugin, false);
            SyncPing.H.register(rl);
            try {
                SyncPing fromTest = new SyncPing();
                pm.callEvent(fromTest);   // 시험 스레드는 틱 스레드가 아니다
                assertTrue(fromTest.onGlobal && fromTest.primary, "처리기는 전역(주) 스레드에서 돈다: " + fromTest.ranOn);
                assertTrue(fromTest.ranOn != Thread.currentThread());

                SyncPing fromAsync = new SyncPing();
                java.util.concurrent.atomic.AtomicReference<Throwable> failed = new java.util.concurrent.atomic.AtomicReference<>();
                Thread async = new Thread(() -> pm.callEvent(fromAsync), "plugin-async");
                async.setUncaughtExceptionHandler((t, x) -> failed.set(x));
                async.start();
                async.join();
                assertNull(failed.get(), "예외 없이 성공");
                assertTrue(fromAsync.onGlobal, "비동기 스레드에서 불러도 처리기는 전역에서: " + fromAsync.ranOn);

                SyncPing onGlobal = server.onGlobal(() -> { SyncPing x = new SyncPing(); pm.callEvent(x); return x; });
                assertTrue(onGlobal.onGlobal, "전역 틱 스레드는 그 자리에서");
                Thread regionThread = server.onRegion(new org.domi.furnace.api.world.BlockPos(0, 64, 0), () -> {
                    SyncPing x = new SyncPing();
                    pm.callEvent(x);
                    return x.ranOn == Thread.currentThread() ? x.ranOn : null;
                });
                assertNotNull(regionThread, "region 스레드는 그 자리에서");
                try (var main = PrimaryThread.enter()) {
                    SyncPing x = new SyncPing();
                    pm.callEvent(x);
                    assertSame(Thread.currentThread(), x.ranOn, "호환 계층이 주 스레드로 표시한 곳은 그 자리에서");
                }
                try (var main = PrimaryThread.enter()) {
                    IllegalStateException a = assertThrows(IllegalStateException.class, () -> pm.callEvent(new AsyncPing()));   // 주 스레드에서 비동기 이벤트는 Paper 도 거절
                    assertEquals("AsyncPing may only be triggered asynchronously.", a.getMessage());
                }
                pm.callEvent(new AsyncPing());   // 표시 없는 스레드의 비동기 이벤트는 그대로
            } finally {
                SyncPing.H.unregister(rl);
            }
        }
    }

    /** 잠금을 쥔 스레드는 넘기지 않는다 — 처리기가 그 잠금을 기다려 전역이 멈출 수 있어서. Paper 와 같은 예외로 끝나고 처리기는 돌지 않는다(PR 706 재검토 필수 1). */
    @Test
    void aThreadHoldingALockIsRefusedLikePaperInsteadOfHandingOver() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            java.util.concurrent.atomic.AtomicInteger ran = new java.util.concurrent.atomic.AtomicInteger();
            Object manager = new Object();
            var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
                synchronized (manager) { ran.incrementAndGet(); }   // 처리기가 부른 쪽 잠금을 원한다
            }, org.bukkit.event.EventPriority.NORMAL, WiringProbe.plugin, false);
            SyncPing.H.register(rl);
            try {
                for (Runnable holding : List.<Runnable>of(
                        () -> { synchronized (manager) { pm.callEvent(new SyncPing()); } },
                        () -> {
                            var lock = new java.util.concurrent.locks.ReentrantLock();
                            lock.lock();
                            try {
                                pm.callEvent(new SyncPing());
                            } finally {
                                lock.unlock();
                            }
                        })) {
                    java.util.concurrent.CompletableFuture<Throwable> outcome = new java.util.concurrent.CompletableFuture<>();
                    Thread async = new Thread(() -> {
                        try {
                            holding.run();
                            outcome.complete(null);
                        } catch (Throwable t) {
                            outcome.complete(t);
                        }
                    }, "plugin-async");
                    async.start();
                    Throwable t = outcome.get(10, java.util.concurrent.TimeUnit.SECONDS);
                    assertInstanceOf(IllegalStateException.class, t);
                    assertEquals("SyncPing may only be triggered synchronously.", t.getMessage());
                }
                server.onGlobal(() -> null);
                assertEquals(0, ran.get(), "넘기지 않았다");
            } finally {
                SyncPing.H.unregister(rl);
            }
        }
    }

    /** 전역 스레드가 부른 쪽을 기다리고 있으면(막다른 길) 한도 뒤 일을 거둬들이고 Paper 와 같은 예외로 끝낸다 — 처리기는 돌지 않는다. */
    @Test
    void aHopTheMainThreadCannotTakeEndsLikePaperAfterTheLimit() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            java.util.concurrent.atomic.AtomicInteger ran = new java.util.concurrent.atomic.AtomicInteger();
            var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> ran.incrementAndGet(),
                    org.bukkit.event.EventPriority.NORMAL, WiringProbe.plugin, false);
            SyncPing.H.register(rl);
            System.setProperty("furnace.compat.syncHopWaitMillis", "300");
            try {
                java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
                java.util.concurrent.CompletableFuture<Throwable> outcome = new java.util.concurrent.CompletableFuture<>();
                Thread async = new Thread(() -> {
                    try {
                        pm.callEvent(new SyncPing());
                        outcome.complete(null);
                    } catch (Throwable t) {
                        outcome.complete(t);
                    } finally {
                        release.countDown();
                    }
                }, "plugin-async");
                // 전역 작업이 그 비동기 스레드를 막고 기다린다
                var blocked = org.domi.furnace.api.Furnace.server().scheduler().global().execute(() -> {
                    async.start();
                    try {
                        release.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
                Throwable t = outcome.get(10, java.util.concurrent.TimeUnit.SECONDS);
                blocked.get(10, java.util.concurrent.TimeUnit.SECONDS);
                assertInstanceOf(IllegalStateException.class, t);
                assertEquals("SyncPing may only be triggered synchronously.", t.getMessage());
                server.onGlobal(() -> null);   // 거둬들인 일이 전역 큐에서 빠질 때까지 한 번 돈다
                assertEquals(0, ran.get(), "거둬들인 일은 돌지 않는다");
            } finally {
                System.clearProperty("furnace.compat.syncHopWaitMillis");
                SyncPing.H.unregister(rl);
            }
        }
    }

    /** 플러그인의 실제 비동기 작업(Paper AsyncScheduler·BukkitScheduler 풀)은 실행기 일꾼의 자기 잠금만 쥐고 있다 — 거절하지 않고 넘긴다. */
    @Test
    void syncEventsFromThePluginAsyncSchedulersAreHandedOver() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> ((SyncPing) e).primary = Bukkit.isPrimaryThread(),
                    org.bukkit.event.EventPriority.NORMAL, WiringProbe.plugin, false);
            SyncPing.H.register(rl);
            try {
                var folia = new java.util.concurrent.CompletableFuture<Boolean>();
                Bukkit.getAsyncScheduler().runNow(WiringProbe.plugin, task -> fireInto(pm, folia));
                assertTrue(folia.get(10, java.util.concurrent.TimeUnit.SECONDS), "AsyncScheduler");
                var bukkit = new java.util.concurrent.CompletableFuture<Boolean>();
                Bukkit.getScheduler().runTaskAsynchronously(WiringProbe.plugin, () -> fireInto(pm, bukkit));
                for (int i = 0; i < 200 && !bukkit.isDone(); i++) server.tick();   // BukkitScheduler 는 서버 틱에 작업을 내보낸다
                assertTrue(bukkit.get(10, java.util.concurrent.TimeUnit.SECONDS), "BukkitScheduler");
            } finally {
                SyncPing.H.unregister(rl);
            }
        }
    }

    private static void fireInto(PluginManager pm, java.util.concurrent.CompletableFuture<Boolean> out) {
        try {
            SyncPing x = new SyncPing();
            pm.callEvent(x);
            out.complete(x.primary);
        } catch (Throwable t) {
            out.completeExceptionally(t);
        }
    }

    /**
     * 서로 기다리는 가장 까다로운 꼴: region 스레드가 비동기 결과를 막고 기다리는데, 그 비동기 스레드가 낸 동기 이벤트의 처리기가 그 region 을 만진다.
     * 빌림 장치는 Future 기다림을 알아챌 수 없다 — 넘긴 일의 빌림 한도(넘기기 한도)에서 포기해 처리기가 끝나고, 서버는 멈추지 않는다.
     */
    @Test
    void aHandlerTouchingARegionThatWaitsForTheCallerGivesUpInsteadOfStalling() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            var block = Bukkit.getWorlds().get(0).getBlockAt(0, 64, 0);
            java.util.concurrent.atomic.AtomicReference<Object> seen = new java.util.concurrent.atomic.AtomicReference<>();
            var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
                try {
                    block.setType(org.bukkit.Material.STONE);
                    seen.set("wrote");
                } catch (RuntimeException x) {
                    seen.set(x);
                }
            }, org.bukkit.event.EventPriority.NORMAL, WiringProbe.plugin, false);
            SyncPing.H.register(rl);
            System.setProperty("furnace.compat.syncHopWaitMillis", "1500");
            try {
                long t0 = System.nanoTime();
                boolean returned = server.onRegion(new org.domi.furnace.api.world.BlockPos(0, 64, 0), () -> {
                    var done = new java.util.concurrent.CompletableFuture<Boolean>();
                    new Thread(() -> fireInto(pm, done), "plugin-async").start();
                    try {
                        done.get(20, java.util.concurrent.TimeUnit.SECONDS);   // region 스레드가 비동기 결과를 막고 기다린다
                        return true;
                    } catch (Exception x) {
                        throw new IllegalStateException(x);
                    }
                });
                assertTrue(returned);
                assertTrue(System.nanoTime() - t0 < java.util.concurrent.TimeUnit.SECONDS.toNanos(15), "보통 빌림 한도(60초)를 기다리지 않는다");
                assertNotNull(seen.get(), "처리기는 끝까지 돌았다(빌리기를 포기한 뒤의 쓰기는 평소의 뒤로 미루기·예외 길)");
                assertTrue(System.nanoTime() - t0 >= java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(1400), "빌리기를 넘기기 한도까지는 기다렸다(이 길을 실제로 탔다)");
                server.onGlobal(() -> null);
            } finally {
                System.clearProperty("furnace.compat.syncHopWaitMillis");
                SyncPing.H.unregister(rl);
            }
        }
    }

    // ------------------------------------------------------------------ 권한

    @Test
    void pluginYmlPermissionsAreVisibleAsStableBukkitObjects() throws Exception {
        try (FurnaceTestServer server = start(); TestPlayer tp = server.join("Dana")) {
            PluginManager pm = Bukkit.getPluginManager();
            Permission use = pm.getPermission("SPM.USE");
            assertNotNull(use);
            assertSame(use, pm.getPermission("spm.use"), "같은 노드는 같은 객체");
            assertEquals(PermissionDefault.TRUE, use.getDefault());
            assertEquals(Map.of("spm.child", true), use.getChildren());
            assertEquals(PermissionDefault.OP, pm.getPermission("spm.admin").getDefault());
            assertTrue(pm.getDefaultPermissions(false).contains(use));
            assertFalse(pm.getDefaultPermissions(false).contains(pm.getPermission("spm.admin")));
            assertTrue(pm.getDefaultPermissions(true).contains(pm.getPermission("spm.admin")));
            assertTrue(pm.getPermissions().contains(use));

            Player dana = Bukkit.getPlayerExact("Dana");
            assertTrue(dana.hasPermission("spm.use"));
            assertTrue(dana.hasPermission("spm.child"), "자식");
            assertFalse(dana.hasPermission("spm.admin"));

            // Paper 처럼 public 필드로도 보인다
            Field f = SimplePluginManager.class.getField("permissions");
            assertSame(use, ((Map<?, ?>) f.get(pm)).get("spm.use"));
        }
    }

    @Test
    void runtimePermissionsReachFurnaceAndFollowRecalculation() throws Exception {
        try (FurnaceTestServer server = start(); TestPlayer tp = server.join("Dana")) {
            PluginManager pm = Bukkit.getPluginManager();
            Player dana = Bukkit.getPlayerExact("Dana");
            Permission rt = new Permission("Spm.Runtime", PermissionDefault.TRUE);
            assertFalse(dana.hasPermission("spm.runtime"), "올리기 전에는 미등록 → OP 만");
            pm.addPermission(rt);
            assertSame(rt, pm.getPermission("spm.runtime"));
            assertEquals("Spm.Runtime", pm.getPermission("spm.runtime").getName(), "Bukkit 처럼 이름 대소문자는 그대로");
            assertNotNull(server.api().permissions().permission("spm.runtime"), "Furnace 등록소에도 있다");
            assertTrue(dana.hasPermission("spm.runtime"));
            assertThrows(IllegalArgumentException.class, () -> pm.addPermission(new Permission("spm.runtime")));
            assertEquals(PermissionDefault.TRUE, pm.getPermission("spm.runtime").getDefault(), "같은 이름의 새 객체는 등록된 것을 건드리지 않는다");

            rt.getChildren().put("spm.extra", false);
            assertFalse(dana.isPermissionSet("spm.extra"), "recalculatePermissibles 전에는 반영되지 않는다");
            rt.recalculatePermissibles();
            assertTrue(dana.isPermissionSet("spm.extra"));
            assertFalse(dana.hasPermission("spm.extra"));

            rt.setDefault(PermissionDefault.FALSE);
            assertFalse(dana.hasPermission("spm.runtime"));

            Permission parent = rt.addParent("spm.parent", true);
            assertSame(parent, pm.getPermission("spm.parent"));
            assertEquals(Map.of("Spm.Runtime", true), parent.getChildren());

            pm.removePermission("SPM.RUNTIME");
            assertNull(pm.getPermission("spm.runtime"));
            assertNull(server.api().permissions().permission("spm.runtime"));
            assertFalse(dana.hasPermission("spm.runtime"));
        }
    }

    @Test
    void disablingKeepsAPluginYmlNodeThatAnotherPluginReplaced() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginManager pm = Bukkit.getPluginManager();
            pm.removePermission("spm.admin");
            Permission mine = new Permission("spm.admin", PermissionDefault.TRUE);
            pm.addPermission(mine);
            pm.disablePlugin(WiringProbe.plugin);
            assertSame(mine, pm.getPermission("spm.admin"), "갈아 끼운 노드는 원래 plugin.yml 주인이 꺼져도 남는다");
            assertNull(pm.getPermission("spm.use"), "주인이 올린 그대로의 노드는 빠진다(Furnace 동작)");
        }
    }

    @Test
    void hasPermissionWithAnObjectUsesThatObjectsDefaultWhenUnset() throws Exception {
        try (FurnaceTestServer server = start(); TestPlayer tp = server.join("Dana")) {
            Player dana = Bukkit.getPlayerExact("Dana");
            Permission loose = new Permission("not.registered", PermissionDefault.TRUE);
            assertTrue(dana.hasPermission(loose));
            assertFalse(dana.hasPermission("not.registered"));
            assertTrue(dana.hasPermission(Bukkit.getPluginManager().getPermission("spm.use")));
        }
    }

    @Test
    void subscriptionsAndPermissionBroadcastFollowBukkit() throws Exception {
        try (FurnaceTestServer server = start(); TestPlayer tp = server.join("Dana")) {
            PluginManager pm = Bukkit.getPluginManager();
            Player dana = Bukkit.getPlayerExact("Dana");
            Set<Permissible> subs = pm.getPermissionSubscriptions("spm.use");
            assertTrue(subs.contains(dana));
            assertTrue(subs.contains(Bukkit.getConsoleSender()));
            assertTrue(pm.getPermissionSubscriptions("no.such.node").isEmpty(), "등록되지 않은 권한은 아무도 구독하지 않는다");
            assertTrue(pm.getDefaultPermSubscriptions(false).contains(dana));
            assertFalse(pm.getDefaultPermSubscriptions(true).contains(dana));
            assertTrue(pm.getDefaultPermSubscriptions(true).contains(Bukkit.getConsoleSender()));

            Permissible extra = Bukkit.getConsoleSender();
            pm.subscribeToPermission("spm.custom", extra);
            assertEquals(Set.of(extra), pm.getPermissionSubscriptions("spm.custom"));
            pm.unsubscribeFromPermission("spm.custom", extra);
            assertTrue(pm.getPermissionSubscriptions("spm.custom").isEmpty());

            assertEquals(2, Bukkit.broadcast("hello-use", "spm.use"), "Dana + 콘솔");
            assertEquals(1, Bukkit.broadcast("hello-admin", "spm.admin"), "콘솔만");
            assertEquals(0, Bukkit.broadcast("hello-none", "no.such.node"), "등록되지 않은 권한이면 OP·콘솔도 받지 않는다(Bukkit 과 같다)");
            server.tick();
            // 봇이 받기까지 시간이 걸린다 — 마지막 표시 메시지가 올 때까지 기다린 뒤 본다(같은 연결이라 순서가 지켜진다)
            dana.sendMessage("spm-broadcast-end");
            tp.awaitMessage(m -> m.contains("spm-broadcast-end"));
            assertTrue(got(tp, "hello-use"));
            assertFalse(got(tp, "hello-admin"));
            assertFalse(got(tp, "hello-none"));
        }
    }
    /** Paper CraftServer.enablePlugins(POSTWORLD): 플러그인을 다 켠 뒤 bukkit.*·minecraft.* 기본 권한을 같은 이름·기본값·자식으로 올리고, broadcastMessage 는 bukkit.broadcast.user 로 간다. */
    @Test
    void corePermissionsFollowPaper() throws Exception {
        try (FurnaceTestServer server = start(); TestPlayer tp = server.join("Dana")) {
            PluginManager pm = Bukkit.getPluginManager();
            Permission craft = pm.getPermission("craftbukkit");
            assertNotNull(craft);
            assertEquals(PermissionDefault.OP, craft.getDefault());
            assertEquals(Set.of("bukkit.command", "bukkit.broadcast"), craft.getChildren().keySet());
            assertEquals(Set.of("bukkit.broadcast.admin", "bukkit.broadcast.user"), pm.getPermission("bukkit.broadcast").getChildren().keySet());
            assertEquals(PermissionDefault.TRUE, pm.getPermission("bukkit.broadcast.user").getDefault());
            assertEquals(PermissionDefault.OP, pm.getPermission("bukkit.command.reload").getDefault());
            assertNull(pm.getPermission("craftcraftbukkit"), "Bukkit 은 legacy 권한을 만들기만 하고 올리지 않는다");
            Permission mc = pm.getPermission("minecraft");
            assertEquals(Set.of("minecraft.command", "minecraft.nbt.place", "minecraft.nbt.copy", "minecraft.debugstick", "minecraft.commandblock"),
                    mc.getChildren().keySet(), "debugstick.always 는 부모 없이 올린다");
            Map<String, Boolean> cmds = pm.getPermission("minecraft.command").getChildren();
            assertEquals(79, cmds.size());
            assertTrue(cmds.containsKey("minecraft.admin.command_feedback"));
            assertEquals(PermissionDefault.TRUE, pm.getPermission("minecraft.command.me").getDefault());
            assertEquals(PermissionDefault.FALSE, pm.getPermission("minecraft.debugstick.always").getDefault());

            Player dana = Bukkit.getPlayerExact("Dana");
            assertFalse(dana.isOp());
            assertTrue(dana.hasPermission("bukkit.command.version"));
            assertTrue(dana.hasPermission("minecraft.command.trigger"));
            assertFalse(dana.hasPermission("minecraft.command.gamemode"));
            var console = Bukkit.getConsoleSender();
            assertTrue(console.hasPermission("minecraft.command.gamemode"));
            assertTrue(console.hasPermission("bukkit.broadcast.admin"));
            assertFalse(console.hasPermission("minecraft.debugstick.always"));

            assertEquals(2, Bukkit.broadcastMessage("hello-everyone"), "Dana + 콘솔(bukkit.broadcast.user 기본값 참)");
            assertEquals(1, Bukkit.broadcast("hello-admins", Server.BROADCAST_CHANNEL_ADMINISTRATIVE), "콘솔만");
            dana.sendMessage("core-perm-end");
            tp.awaitMessage(m -> m.contains("core-perm-end"));
            assertTrue(got(tp, "hello-everyone"));
            assertFalse(got(tp, "hello-admins"));
        }
    }

    /** MCCoroutine(Typewriter)은 Paper 의 private getEventListeners 를 리플렉션으로 불러 처리기를 단다. */
    @Test
    void privateEventListenerLookupLikePaper() throws Exception {
        var m = SimplePluginManager.class.getDeclaredMethod("getEventListeners", Class.class);
        m.setAccessible(true);
        assertSame(org.bukkit.event.player.PlayerJoinEvent.getHandlerList(),
                m.invoke(new SimplePluginManager(null, null), org.bukkit.event.player.PlayerJoinEvent.class));
    }
}
