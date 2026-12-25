package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

/**
 * 필드 리다이렉트(서버·명령 영역, 2026-12-05): {@code CommandSourceStack.source}·{@code MinecraftServer.console}·{@code ServerPlayerGameMode.level} 을 플러그인 바이트코드가
 * 바로 읽으면 서버 값이 나오고, 접근자({@link NmsServerFields})가 숨은 필드(server·silent·permissionLevel·textName·isDemo)도 서버 값으로 내는지 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsServerFieldTest {

    static final String USE = """
            package srvf;
            import net.minecraft.commands.CommandSource;
            import net.minecraft.commands.CommandSourceStack;
            import net.minecraft.server.MinecraftServer;
            import net.minecraft.server.level.ServerLevel;
            import net.minecraft.server.level.ServerPlayerGameMode;
            public final class Use {
                public static CommandSource source(CommandSourceStack s) { return s.source; }
                public static Object console(MinecraftServer s) { return s.console; }
                public static ServerLevel level(ServerPlayerGameMode g) { return g.level; }
            }
            """;

    @TempDir
    static Path tmp;

    FurnaceTestServer server;
    TestPlayer tp;
    Class<?> use;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Srv");
        server.tick(3);
        Path jar = JarCompiler.jar(tmp.resolve("srvf.jar"), "name: Srvf\nversion: '1'\nmain: srvf.Use\n", Map.of("srvf.Use", USE));
        Map<String, byte[]> classes = NmsLinkerTest.read(jar);
        NmsClassTransformer t = new NmsClassTransformer("Srvf", Set.of(), NmsClassTransformer.Options.DEFAULT, NmsSymbols.RUNTIME);
        ClassLoader loader = new ClassLoader(NmsServerFieldTest.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                synchronized (getClassLoadingLock(name)) {
                    Class<?> c = findLoadedClass(name);
                    if (c == null && classes.containsKey(name)) {
                        byte[] b = classes.get(name);
                        byte[] x = t.transform(name, b);
                        if (x != null) b = x;
                        c = defineClass(name, b, 0, b.length);
                    }
                    return c != null ? c : super.loadClass(name, resolve);
                }
            }
        };
        use = loader.loadClass("srvf.Use");
    }

    @AfterAll
    void stop() { server.close(); }

    Object call(String name, Object arg) throws Exception {
        for (Method m : use.getMethods()) {
            if (!m.getName().equals(name)) continue;
            try {
                return m.invoke(null, arg);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException r) throw r;
                throw new AssertionError(e.getCause());
            }
        }
        throw new AssertionError("no method " + name);
    }

    @Test
    void sourceIsTheEntityForPlayersAndTheServerForConsole() throws Exception {
        var player = (net.minecraft.server.level.ServerPlayer) ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
        var stack = CommandSourceStack.furnaceOf(Compat.player(tp.player()));
        assertSame(player.commandSource(), call("source", stack), "1.21.2: 플레이어 명령의 source 는 ServerPlayer 가 든 CommandSource");
        assertSame(player, stack.getEntity());
        var console = CommandSourceStack.furnaceOf(CraftServer.INSTANCE.getConsoleSender());
        assertSame(MinecraftServer.getServer(), call("source", console), "바닐라: 콘솔 명령의 source 는 서버");
    }

    @Test
    void stackHiddenFieldsComeFromTheServerSide() {
        var player = Compat.player(tp.player());
        var stack = CommandSourceStack.furnaceOf(player);
        var console = CommandSourceStack.furnaceOf(CraftServer.INSTANCE.getConsoleSender());
        assertSame(MinecraftServer.getServer(), NmsServerFields.stackServer(stack));
        assertFalse(NmsServerFields.stackSilent(stack));
        assertEquals(4, NmsServerFields.stackPermissionLevel(console));
        assertEquals("Server", NmsServerFields.stackTextName(console));
        assertEquals(player.getName(), NmsServerFields.stackTextName(stack));
        Compat.furnace().offlinePlayer(player.getUniqueId()).setOpLevel(3);
        assertEquals(3, NmsServerFields.stackPermissionLevel(stack), "서버 op 목록의 단계");
        Compat.furnace().offlinePlayer(player.getUniqueId()).setOpLevel(0);
        assertEquals(0, NmsServerFields.stackPermissionLevel(stack));
    }

    @Test
    void serverConsoleAndGameModeLevel() throws Exception {
        var mc = MinecraftServer.getServer();
        assertSame(CraftServer.INSTANCE.getConsoleSender(), call("console", mc));
        assertFalse(NmsServerFields.isDemo(mc));
        var handle = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
        assertSame(handle.serverLevel(), call("level", handle.gameMode));
        assertSame(mc, NmsServerFields.packetListenerServer(handle.connection));
    }

    @Test
    void autosaveCountdownAndSavingFlagAreTheServers() throws Exception {
        var mc = MinecraftServer.getServer();
        int before = NmsServerFields.ticksUntilAutosave(mc);
        server.tick(5);
        int after = NmsServerFields.ticksUntilAutosave(mc);
        assertEquals(before - 5, after, "Paper 처럼 틱마다 1씩 준다");
        assertFalse(NmsServerFields.isSaving(mc), "저장이 없는 동안은 거짓");
    }

    @Test
    void playerCreditsFieldsFollowTheServerPlayer() {
        var handle = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
        assertFalse(NmsServerFields.seenCredits(handle));
        assertFalse(NmsServerFields.wonGame(handle));
        NmsServerFields.seenCredits(handle, true);
        assertTrue(NmsServerFields.seenCredits(handle));
        assertTrue(Compat.player(tp.player()).hasSeenWinScreen(), "Bukkit 쪽도 같은 서버 값");
        NmsServerFields.seenCredits(handle, false);
        assertFalse(NmsServerFields.seenCredits(handle));
    }

    @Test
    void tickRateManagerIsTheServersTickState() {
        var m = MinecraftServer.getServer().tickRateManager();
        assertSame(m, MinecraftServer.getServer().tickRateManager(), "서버 안에 하나");
        var ts = org.domi.furnace.api.internal.Internals.get();
        assertEquals(20.0F, m.tickrate());
        assertEquals(50_000_000L, m.nanosecondsPerTick());
        assertTrue(m.runsNormally());
        assertFalse(m.stepGameIfPaused(3), "바닐라: 정지 중이 아니면 step 은 거짓");
        try {
            m.setFrozen(true);
            assertTrue(m.isFrozen());
            assertTrue(ts.tickFrozen(), "/tick freeze 와 같은 서버 상태");
            assertFalse(m.runsNormally());
            assertTrue(m.stepGameIfPaused(5));
            assertEquals(5, m.frozenTicksToRun());
            assertTrue(m.isSteppingForward());
            assertTrue(m.stopStepping());
            assertEquals(0, m.frozenTicksToRun());
            assertFalse(m.stopStepping());
        } finally {
            m.setFrozen(false);
        }
        assertFalse(m.isFrozen());
        m.setTickRate(10.0F);
        try {
            assertEquals(10.0F, ts.tickRate());
            assertEquals(100_000_000L, m.nanosecondsPerTick());
            assertEquals(100.0F, m.millisecondsPerTick());
        } finally {
            m.setTickRate(20.0F);
        }
        assertFalse(m.isSprinting());
        assertFalse(m.stopSprinting());
    }

    @Test
    void stackPositionLevelEntityAndConsoleDisplayName() {
        var player = Compat.player(tp.player());
        var stack = CommandSourceStack.furnaceOf(player);
        var console = CommandSourceStack.furnaceOf(CraftServer.INSTANCE.getConsoleSender());
        assertSame(stack.getEntity(), NmsServerFields.stackEntity(stack));
        assertSame(stack.getLevel(), NmsServerFields.stackLevel(stack));
        assertEquals(stack.getPosition().x, NmsServerFields.stackWorldPosition(stack).x);
        assertEquals(null, NmsServerFields.stackEntity(console));
        assertEquals("Server", NmsServerFields.stackDisplayName(console).getString(), "바닐라 콘솔 출처의 표시 이름");
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedNmsCall.class, () -> NmsServerFields.stackDisplayName(stack));
    }

    @Test
    void spigotConfigDefaults() {
        // spigot.yml 기본값(Paper 1.21.1 SpigotConfig 기본값 인자)
        assertFalse(org.spigotmc.SpigotConfig.silentCommandBlocks);
        assertEquals(true, org.spigotmc.SpigotConfig.logCommands);
        assertEquals(12, org.spigotmc.SpigotConfig.playerSample);
        assertEquals("Server is restarting", org.spigotmc.SpigotConfig.restartMessage);
        assertEquals(java.util.List.of("/skill"), org.spigotmc.SpigotConfig.spamExclusions);
    }
}
