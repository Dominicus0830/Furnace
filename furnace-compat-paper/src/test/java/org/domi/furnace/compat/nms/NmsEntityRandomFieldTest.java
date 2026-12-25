package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.server.block.LegacyRandomSource;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

/**
 * 필드 리다이렉트 {@code Entity.random}(2026-12-05): 플러그인 바이트코드의 {@code e.random} 이 서버 엔티티 난수를 그대로 돌리는지(사본 아님),
 * 월드 밖 엔티티에서 돌린 난수 상태가 넣을 때 이어지는지, 접속한 플레이어의 난수도 되는지 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsEntityRandomFieldTest {

    static final String USE = """
            package named;
            import net.minecraft.util.RandomSource;
            import net.minecraft.world.entity.Entity;
            public final class Use {
                public static RandomSource rnd(Entity e) { return e.random; }
                public static int next(Entity e, int bound) { return e.random.nextInt(bound); }
                public static void seed(Entity e, long s) { e.random.setSeed(s); }
            }
            """;

    @TempDir
    static Path tmp;

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;
    BlockPos at;
    Class<?> use;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Named");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        Path jar = JarCompiler.jar(tmp.resolve("named.jar"), "name: Named\nversion: '1'\nmain: named.Use\n", Map.of("named.Use", USE));
        Map<String, byte[]> classes = NmsLinkerTest.read(jar);
        NmsClassTransformer t = new NmsClassTransformer("Named", Set.of(), NmsClassTransformer.Options.DEFAULT, NmsSymbols.RUNTIME);
        ClassLoader loader = new ClassLoader(NmsEntityRandomFieldTest.class.getClassLoader()) {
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
        use = loader.loadClass("named.Use");
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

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

    Object onCall(String name, Object... args) { return on(() -> call(name, args)); }

    org.domi.furnace.server.entity.Entity serverOf(Entity e) {
        return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) e.getBukkitEntity()).furnaceHandle(),
                org.domi.furnace.server.entity.Entity.class));
    }

    /** 서버 엔티티 난수와 같은 상태의 참고 난수. */
    LegacyRandomSource copyOf(org.domi.furnace.server.entity.Entity s) {
        return on(() -> {
            var l = (LegacyRandomSource) s.random();
            var c = new LegacyRandomSource(0);
            c.restoreState(l.rawState(), l.gaussianPending(), l.pendingGaussian());
            return c;
        });
    }

    long rawOf(org.domi.furnace.server.entity.Entity s) { return on(() -> ((LegacyRandomSource) s.random()).rawState()); }

    @Test
    void liveZombieRandomIsTheServerRandom() {
        Entity z = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        z.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(z, SpawnReason.CUSTOM)));
        var s = serverOf(z);
        assertSame(onCall("rnd", z), onCall("rnd", z), "바닐라처럼 같은 객체");
        LegacyRandomSource ref = copyOf(s);
        for (int i = 0; i < 5; i++) assertEquals(ref.nextInt(1000), onCall("next", z, 1000), "서버 난수 수열 그대로");
        assertEquals(ref.rawState(), rawOf(s), "서버 난수가 그만큼 나아갔다");
        z.discard();
    }

    @Test
    void detachedRandomStateCarriesIntoTheWorld() {
        Entity z = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        z.setPos(new Vec3(at.x() + 1.5, at.y(), at.z() + 0.5));
        call("seed", z, 42L);
        LegacyRandomSource ref = new LegacyRandomSource(42L);
        assertEquals(ref.nextInt(77), call("next", z, 77), "월드 밖: 샌드박스 엔티티 난수");
        assertTrue(on(() -> level.addFreshEntity(z, SpawnReason.CUSTOM)));
        var s = serverOf(z);
        assertEquals(ref.rawState(), rawOf(s), "넣을 때 월드 밖에서 돌린 난수 상태로 이어진다");
        assertEquals(ref.nextInt(77), onCall("next", z, 77));
        z.discard();
    }

    /** 손으로 틱을 넘기는 시험 서버: 기다리는 동안 틱을 돌린다. */
    <T> T ticking(java.util.concurrent.Future<T> f) throws Exception {
        for (int i = 0; i < 200 && !f.isDone(); i++) server.tick(1);
        return f.get(10, java.util.concurrent.TimeUnit.SECONDS);
    }

    @Test
    void connectedPlayerRandomFromAWorkerThread() throws Exception {
        // 작업 스레드(FAWE 꼴)에서 부르면 플레이어 주인에게 맡겨 서버 플레이어 난수를 돌린다
        Entity p = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
        LegacyRandomSource ref = ticking(org.domi.furnace.api.internal.Internals.get().withEntity(tp.player(), org.domi.furnace.server.entity.Player.class, s -> {
            var l = (LegacyRandomSource) s.random();
            var c = new LegacyRandomSource(0);
            c.restoreState(l.rawState(), l.gaussianPending(), l.pendingGaussian());
            return c;
        }));
        var worker = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            int a = ticking(worker.submit(() -> (Integer) call("next", p, 9)));
            int b = ticking(worker.submit(() -> (Integer) call("next", p, 9)));
            assertEquals(ref.nextInt(9), a, "접속한 플레이어도 서버 난수 그대로");
            assertEquals(ref.nextInt(9), b);
        } finally {
            worker.shutdownNow();
        }
    }
}
