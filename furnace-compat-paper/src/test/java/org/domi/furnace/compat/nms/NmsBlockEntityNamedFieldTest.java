package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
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
 * 필드 리다이렉트 {@code => server} 의 블록 엔티티 틀(2026-12-06): 플러그인 바이트코드의 {@code furnace.litTime}·{@code shrieker.warningLevel = …} 가
 * 변환 뒤 그 칸 서버 블록 엔티티의 같은 이름 필드에 닿는지(주인 스레드·다른 스레드), 월드 밖 블록 엔티티는 UnsupportedNmsCall 인지 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsBlockEntityNamedFieldTest {

    static final String USE = """
            package benamed;
            import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
            import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;
            public final class Use {
                public static int lit(AbstractFurnaceBlockEntity f) { return f.litTime; }
                public static void lit(AbstractFurnaceBlockEntity f, int v) { f.litTime = v; }
                public static int total(AbstractFurnaceBlockEntity f) { return f.cookingTotalTime; }
                public static int warning(SculkShriekerBlockEntity s) { return s.warningLevel; }
                public static void warning(SculkShriekerBlockEntity s, int v) { s.warningLevel = v; }
            }
            """;

    @TempDir
    static Path tmp;

    FurnaceTestServer server;
    ServerLevel level;
    org.domi.furnace.api.world.BlockPos at;
    Class<?> use;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("BeNamed");
        server.tick(3);
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()) + 5, (int) Math.floor(loc.z()));
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        Path jar = JarCompiler.jar(tmp.resolve("benamed.jar"), "name: BeNamed\nversion: '1'\nmain: benamed.Use\n", Map.of("benamed.Use", USE));
        Map<String, byte[]> classes = NmsLinkerTest.read(jar);
        NmsClassTransformer t = new NmsClassTransformer("BeNamed", Set.of(), NmsClassTransformer.Options.DEFAULT, NmsSymbols.RUNTIME);
        ClassLoader loader = new ClassLoader(NmsBlockEntityNamedFieldTest.class.getClassLoader()) {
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
        use = loader.loadClass("benamed.Use");
    }

    @AfterAll
    void stop() { server.close(); }

    Object call(String name, Object... args) {
        for (Method m : use.getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            try {
                return m.invoke(null, args);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException r) throw r;
                throw new AssertionError(e.getCause());
            } catch (IllegalAccessException e) {
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("no method " + name + "/" + args.length);
    }

    @Test
    void liveFurnaceFieldsReachTheServer() throws Exception {
        BlockPos pos = new BlockPos(at.x(), at.y(), at.z());
        BlockEntity be = server.onRegion(at, () -> {
            level.setBlock(pos, Blocks.FURNACE.defaultBlockState(), 3);
            return level.getBlockEntity(pos);
        });
        int[] r = server.onRegion(at, () -> {
            int before = (Integer) call("lit", be);
            call("lit", be, 77);
            // 서버 객체의 값: 저장 꼴의 BurnTime 이 그 필드다
            return new int[] {before, (Integer) call("lit", be), be.saveWithId(MinecraftServer.getServer().registryAccess()).getShort("BurnTime"),
                    (Integer) call("total", be)};
        });
        assertEquals(0, r[0]);
        assertEquals(77, r[1]);
        assertEquals(77, r[2]);
        assertEquals(0, r[3]);
        // 다른 스레드(시험 스레드가 아닌 일반 스레드): 주인 region 왕복
        AtomicReference<Object> other = new AtomicReference<>();
        Thread th = new Thread(() -> other.set(call("lit", be)));
        th.start();
        for (int i = 0; i < 200 && th.isAlive(); i++) { server.tick(1); th.join(50); }
        // 타는 동안 서버가 틱마다 1씩 줄인다 — 다른 스레드는 그 사이 값
        assertTrue(other.get() instanceof Integer v && v > 0 && v <= 77, "다른 스레드도 서버 값: " + other.get());
        server.onRegion(at, () -> { level.removeBlock(pos, false); return null; });
    }

    @Test
    void shriekerWarningLevel() {
        BlockPos pos = new BlockPos(at.x() + 2, at.y(), at.z());
        BlockEntity be = server.onRegion(at, () -> {
            level.setBlock(pos, Blocks.SCULK_SHRIEKER.defaultBlockState(), 3);
            return level.getBlockEntity(pos);
        });
        int[] r = server.onRegion(at, () -> {
            call("warning", be, 3);
            return new int[] {(Integer) call("warning", be), be.saveWithId(MinecraftServer.getServer().registryAccess()).getInt("warning_level")};
        });
        assertEquals(3, r[0]);
        assertEquals(3, r[1]);
        server.onRegion(at, () -> { level.removeBlock(pos, false); return null; });
    }

    @Test
    void detachedBlockEntityIsNotLinkedYet() {
        var be = new net.minecraft.world.level.block.entity.FurnaceBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState());
        assertThrows(UnsupportedNmsCall.class, () -> call("lit", be));
    }
}
