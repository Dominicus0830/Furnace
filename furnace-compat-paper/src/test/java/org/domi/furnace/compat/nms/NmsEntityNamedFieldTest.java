package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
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
import org.domi.furnace.server.plugin.NamedEntityFields;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

/**
 * 필드 리다이렉트 {@code => server} 줄(2026-12-05): 서버 엔티티 클래스의 같은 이름 원시형 필드로 잇는다. 플러그인 바이트코드의
 * {@code e.tickCount}·{@code living.yBodyRot = …}·{@code e.fallDistance} 가 변환 뒤 서버 엔티티 필드에 닿는지, 월드 밖 엔티티는 쓴 값을 넣을 때 재생하는지,
 * 명세의 모든 {@code => server} 줄이 서버 필드로 풀리는지 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsEntityNamedFieldTest {

    static final String USE = """
            package named;
            import net.minecraft.world.entity.Entity;
            import net.minecraft.world.entity.LivingEntity;
            public final class Use {
                public static int ticks(Entity e) { return e.tickCount; }
                public static void ticks(Entity e, int v) { e.tickCount = v; }
                public static float body(LivingEntity e) { return e.yBodyRot; }
                public static void body(LivingEntity e, float v) { e.yBodyRot = v; }
                public static float fall(Entity e) { return e.fallDistance; }
                public static void fall(Entity e, float v) { e.fallDistance = v; }
                public static boolean fixed(Entity e) { return e.fixedPose; }
                public static void fixed(Entity e, boolean v) { e.fixedPose = v; }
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
        ClassLoader loader = new ClassLoader(NmsEntityNamedFieldTest.class.getClassLoader()) {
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

    Object serverField(org.domi.furnace.server.entity.Entity s, String key) { return on(() -> NamedEntityFields.read(s, key)); }

    /** Paper {@code fixedPose}(서버 같은 이름 필드): 플러그인이 켜면 setPose 가 자세를 못 바꾼다. */
    @Test
    void fixedPoseReachesTheServerAndPinsThePose() {
        Entity z = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        z.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(z, SpawnReason.CUSTOM)));
        var s = serverOf(z);
        assertEquals(false, onCall("fixed", z));
        onCall("fixed", z, true);
        assertEquals(true, serverField(s, "Entity#fixedPose"));
        assertEquals(true, onCall("fixed", z));
        on(() -> { z.setPose(net.minecraft.world.entity.Pose.SITTING); return null; });
        assertEquals(net.minecraft.world.entity.Pose.STANDING, on(() -> NmsEntityLookTest.poseOf(z)), "고정된 동안 setPose 는 그대로");
        onCall("fixed", z, false);
        on(() -> { z.setPose(net.minecraft.world.entity.Pose.SITTING); return null; });
        assertEquals(net.minecraft.world.entity.Pose.SITTING, on(() -> NmsEntityLookTest.poseOf(z)));
        on(() -> { z.discard(); return null; });
    }

    @Test
    void liveZombieFieldsReachTheServer() {
        Entity z = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        z.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(z, SpawnReason.CUSTOM)));
        server.tick(1);
        var s = serverOf(z);
        assertEquals(serverField(s, "Entity#tickCount"), onCall("ticks", z), "서버가 센 틱 수를 읽는다");
        onCall("ticks", z, 1234);
        assertEquals(1234, serverField(s, "Entity#tickCount"));
        onCall("body", z, 42.5f);
        assertEquals(42.5f, serverField(s, "LivingEntity#yBodyRot"));
        on(() -> { NamedEntityFields.write(s, "Entity#fallDistance", 3.25f); return null; });
        assertEquals(3.25f, onCall("fall", z));
        z.discard();
    }

    /**
     * 열거형 필드(12-06): 서버 쪽은 상수 이름(String)으로 오간다(null 은 null) — 호환 접근자가 같은 이름의 바닐라 상수로 바꾼다.
     * 바닐라 열거형은 여기(껍데기 없는 일반 시험)서는 컴파일용 틀이라 상수가 없다 — 접근자 모양은 ShimSpecBuildTest 가 본다.
     */
    @Test
    void enumFieldGoesByConstantName() {
        Entity boat = EntityType.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
        boat.setPos(new Vec3(at.x() + 2.5, at.y(), at.z() + 2.5));
        assertTrue(on(() -> level.addFreshEntity(boat, SpawnReason.CUSTOM)));
        var s = serverOf(boat);
        on(() -> { NamedEntityFields.write(s, "Boat#status", "UNDER_WATER"); return null; });
        assertEquals("UNDER_WATER", serverField(s, "Boat#status"));
        on(() -> { NamedEntityFields.write(s, "Boat#status", null); return null; });
        assertEquals(null, serverField(s, "Boat#status"));
        assertThrows(IllegalArgumentException.class, () -> on(() -> { NamedEntityFields.write(s, "Boat#status", "NOT_A_STATUS"); return null; }));
        on(() -> { boat.discard(); return null; });
    }

    @Test
    void detachedWritesReplayWhenAdded() {
        Entity z = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        z.setPos(new Vec3(at.x() + 1.5, at.y(), at.z() + 0.5));
        call("fall", z, 2.5f);
        assertEquals(2.5f, call("fall", z), "월드 밖: 쓴 값을 곧바로 읽는다");
        assertTrue(on(() -> level.addFreshEntity(z, SpawnReason.CUSTOM)));
        var s = serverOf(z);
        assertEquals(2.5f, serverField(s, "Entity#fallDistance"), "넣을 때 재생");
        z.discard();
    }

    /** 바닐라 블록 엔티티 단순 이름 → 그것을 @VanillaPort 로 적은 서버 클래스(서버 소스에서 찾는다, 없으면 null). */
    @SuppressWarnings("unchecked")
    static Class<? extends org.domi.furnace.server.block.entity.BlockEntity> serverBlockEntity(String vanillaSimple) throws IOException {
        Path root = Path.of(System.getProperty("furnace.serverSrc", "../furnace-server/src/main/java"));
        String needle = "\"net.minecraft.world.level.block.entity." + vanillaSimple + "\"";
        try (Stream<Path> files = Files.walk(root)) {
            for (Path f : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                String src = Files.readString(f);
                if (!src.contains(needle) || !src.contains("@VanillaPort")) continue;
                String fq = root.relativize(f).toString().replace('/', '.').replace('\\', '.');
                fq = fq.substring(0, fq.length() - ".java".length());
                try {
                    Class<?> c = Class.forName(fq, false, NmsEntityNamedFieldTest.class.getClassLoader());
                    if (org.domi.furnace.server.block.entity.BlockEntity.class.isAssignableFrom(c)) return (Class<? extends org.domi.furnace.server.block.entity.BlockEntity>) c;
                } catch (ClassNotFoundException e) {
                    throw new AssertionError(e);
                }
            }
        }
        return null;
    }

    @Test
    void everyServerLineResolvesToAServerField() throws IOException {
        // 명세의 => server 줄 전부: 단순클래스이름#필드 가 서버 엔티티 클래스의 원시형 인스턴스 필드로 풀린다(없으면 실행 때 UnsupportedNmsCall 이 된다).
        List<String> bad = new ArrayList<>();
        int n = 0;
        try (Stream<Path> specs = Files.list(Path.of(System.getProperty("furnace.vdiff.specDir", "src/shimspec")))) {
            for (Path p : specs.filter(x -> x.toString().endsWith(".spec")).toList()) {
                String cls = null;
                boolean blockEntity = false;
                for (String l : Files.readAllLines(p)) {
                    String t = l.strip();
                    if (l.startsWith("class ")) {
                        String c = t.split("\\s+")[1];
                        cls = c.substring(c.lastIndexOf('.') + 1);
                        blockEntity = c.startsWith("net.minecraft.world.level.block.entity.");   // 생성기와 같은 판정(FallingBlockEntity 는 엔티티)
                        continue;
                    }
                    int a = t.indexOf("=> server");
                    if (a < 0 || t.startsWith("#")) continue;
                    String name = t.substring(0, a).strip();
                    if (name.indexOf(':') > 0) name = name.substring(0, name.indexOf(':'));
                    n++;
                    if (blockEntity) {   // 블록 엔티티: 그 바닐라 클래스를 이식한 서버 클래스(@VanillaPort)가 같은 이름 필드를 가진다
                        Class<? extends org.domi.furnace.server.block.entity.BlockEntity> sc = serverBlockEntity(cls);
                        if (sc == null || !org.domi.furnace.server.plugin.NamedBlockEntityFields.resolvable(sc, cls + "#" + name)) {
                            bad.add(p.getFileName() + ": " + cls + "#" + name + " - no server block entity field (server class " + sc + ")");
                        }
                        continue;
                    }
                    String rest = t.substring(a + "=> server".length());
                    String sc = rest.startsWith("=") ? rest.substring(1).split("\\s+")[0] : cls;   // server=<서버 단순 이름> 별칭
                    try {
                        NamedEntityFields.resolvable(sc + "#" + name);
                    } catch (IllegalArgumentException e) {
                        bad.add(p.getFileName() + ": " + sc + "#" + name + " - " + e.getMessage());
                    }
                }
            }
        }
        assertTrue(n > 100, "=> server 줄 " + n);
        assertEquals(List.of(), bad);
    }

    /** 증명기가 못 하는 칸의 손 접근자(NmsEntityServerFields): 열쇠마다 서버 칸으로 풀리고, 접근자마다 명세 줄이 있다. */
    @Test
    void everyHandCheckedFieldResolvesToAServerField() throws IOException {
        String src = Files.readString(Path.of("src/main/java/org/domi/furnace/compat/nms/NmsEntityServerFields.java"));
        StringBuilder spec = new StringBuilder();
        try (Stream<Path> specs = Files.list(Path.of(System.getProperty("furnace.vdiff.specDir", "src/shimspec")))) {
            for (Path p : specs.filter(x -> x.toString().endsWith(".spec")).toList()) spec.append(Files.readString(p));
        }
        List<String> bad = new ArrayList<>();
        int n = 0;
        var m = java.util.regex.Pattern.compile("public static \\S+ (\\w+)\\(\\S+ self\\) \\{ return .*?\"(\\w+#\\w+)\"").matcher(src);
        while (m.find()) {
            n++;
            if (!spec.toString().contains("NmsEntityServerFields." + m.group(1) + " ")) bad.add(m.group(1) + " - no spec line");
            if (org.domi.furnace.server.plugin.PlayerNamedFields.has(m.group(2))) continue;   // 접속한 플레이어의 칸
            try {
                NamedEntityFields.resolvable(m.group(2));
            } catch (IllegalArgumentException e) {
                bad.add(m.group(2) + " - " + e.getMessage());
            }
        }
        assertTrue(n > 50, "손 접근자 " + n);
        assertEquals(List.of(), bad);
    }
}
