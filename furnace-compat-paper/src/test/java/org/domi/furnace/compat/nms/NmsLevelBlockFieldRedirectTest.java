package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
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
 * 레벨·블록 필드 리다이렉트(12-05): 플러그인 바이트코드의 {@code level.levelData}·{@code level.threadSafeRandom}·{@code block.hasCollision}·
 * {@code state.ignitedByLava} 등 GETFIELD 가 변환 뒤 서버 값에 닿는가.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsLevelBlockFieldRedirectTest {

    static final String USE = """
            package lvl;
            import net.minecraft.server.level.ServerLevel;
            import net.minecraft.world.level.block.Block;
            import net.minecraft.world.level.block.state.BlockState;
            public final class Use {
                public static Object levelData(ServerLevel l) { return l.serverLevelData == null ? null : ((net.minecraft.world.level.Level) l).levelData; }
                public static Object threadSafeRandom(ServerLevel l) { return l.threadSafeRandom; }
                public static boolean hasCollision(Block b) { return b.hasCollision; }
            }
            """;

    @TempDir
    static Path tmp;

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;
    Class<?> use;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Lvl");
        server.tick(3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        Path jar = JarCompiler.jar(tmp.resolve("lvl.jar"), "name: Lvl\nversion: '1'\nmain: lvl.Use\n", Map.of("lvl.Use", USE));
        Map<String, byte[]> classes = NmsLinkerTest.read(jar);
        NmsClassTransformer t = new NmsClassTransformer("Lvl", Set.of(), NmsClassTransformer.Options.DEFAULT, NmsSymbols.RUNTIME);
        ClassLoader loader = new ClassLoader(NmsLevelBlockFieldRedirectTest.class.getClassLoader()) {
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
        use = loader.loadClass("lvl.Use");
    }

    @AfterAll
    void stop() { server.close(); }

    Object call(String name, Object arg) throws Exception {
        for (Method m : use.getMethods()) if (m.getName().equals(name)) return m.invoke(null, arg);
        throw new AssertionError("no method " + name);
    }

    @Test
    void levelDataIsTheServerLevelData() throws Exception {
        assertSame(level.serverLevelData, call("levelData", level));
    }

    @Test
    void threadSafeRandomIsOnePerLevel() throws Exception {
        Object r = call("threadSafeRandom", level);
        assertNotNull(r);
        assertSame(r, call("threadSafeRandom", level));
        assertTrue(r instanceof net.minecraft.world.level.levelgen.ThreadSafeLegacyRandomSource);
    }

    @Test
    void blockPropertiesMatchTheServerTables() throws Exception {
        var info = org.domi.furnace.server.block.BlockInfo.get();
        var blocks = org.domi.furnace.server.block.Blocks.get();
        for (Block b : new Block[] {Blocks.STONE, Blocks.AIR, Blocks.COBWEB, Blocks.SOUL_SAND, Blocks.HONEY_BLOCK, Blocks.OAK_SAPLING, Blocks.NETHERRACK}) {
            int id = b.defaultBlockState().furnaceStateId();
            int blk = blocks.blockOf(id);
            assertEquals(info.hasCollision(blk), call("hasCollision", b), b.toString());
            // 보호·비공개 필드는 플러그인 소스로 못 읽으니 접근자를 바로 본다(연결기가 부르는 것과 같은 메서드)
            assertEquals(info.speedFactor(blk), NmsBlockFields.speedFactor(b), b.toString());
            assertEquals(info.jumpFactor(blk), NmsBlockFields.jumpFactor(b), b.toString());
            assertEquals(info.dynamicShape(blk), NmsBlockFields.dynamicShape(b), b.toString());
            assertEquals(info.randomlyTicking(blk), NmsBlockFields.isRandomlyTicking(b), b.toString());
            BlockState s = b.defaultBlockState();
            assertEquals(info.ignitedByLava(blk), NmsBlockFields.ignitedByLava(s), b.toString());
            assertEquals(s.isRandomlyTicking(), NmsBlockFields.stateRandomlyTicking(s), b.toString());
        }
        assertEquals(false, call("hasCollision", Blocks.AIR));
        assertEquals(true, call("hasCollision", Blocks.STONE));
        assertEquals(0.4f, NmsBlockFields.speedFactor(Blocks.SOUL_SAND), 0f);
    }
}
