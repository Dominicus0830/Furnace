package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
class NmsEntityObjectFieldTest {

    static final String USE = """
            package objf;
            import net.minecraft.world.entity.Entity;
            import net.minecraft.world.entity.EntityType;
            import net.minecraft.world.entity.animal.Animal;
            import net.minecraft.world.entity.player.Player;
            import net.minecraft.world.entity.player.Abilities;
            import net.minecraft.world.entity.projectile.Projectile;
            public final class Use {
                static Object get(Class<?> c, String n, Object o) {
                    try { var f = c.getDeclaredField(n); f.setAccessible(true); return f.get(o); } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
                }
                public static Object type(Entity e) { return get(Entity.class, "type", e); }
                public static Object vehicle(Entity e) { return get(Entity.class, "vehicle", e); }
                public static Object passengers(Entity e) { return get(Entity.class, "passengers", e); }
                public static Object abilities(Player p) { return get(Player.class, "abilities", p); }
                public static java.util.UUID love(Animal a) { return a.loveCause == null ? null : a.loveCause.getUUID(); }
                public static void love(Animal a, java.util.UUID u) { a.loveCause = u == null ? null : new net.minecraft.world.entity.EntityReference<net.minecraft.server.level.ServerPlayer>(u); }
                public static Object owner(Projectile p) { return p.owner; }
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
        tp = server.join("ObjF");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        Path jar = JarCompiler.jar(tmp.resolve("objf.jar"), "name: ObjF\nversion: '1'\nmain: objf.Use\n", Map.of("objf.Use", USE));
        Map<String, byte[]> classes = NmsLinkerTest.read(jar);
        NmsClassTransformer t = new NmsClassTransformer("ObjF", Set.of(), NmsClassTransformer.Options.DEFAULT, NmsSymbols.RUNTIME);
        ClassLoader loader = new ClassLoader(NmsEntityObjectFieldTest.class.getClassLoader()) {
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
        use = loader.loadClass("objf.Use");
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

    @Test
    void typeVehicleAndPassengersFollowTheHandGetters() {
        Entity horse = EntityType.HORSE.create(level, EntitySpawnReason.COMMAND);
        Entity zombie = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        horse.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        zombie.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(horse, SpawnReason.CUSTOM)));
        assertTrue(on(() -> level.addFreshEntity(zombie, SpawnReason.CUSTOM)));
        // 길들이지 않은 말은 바닐라(RunAroundLikeCrazyGoal)처럼 틱마다 약 2% 로 탄 것을 떨군다 — 길들인 말을 탈것으로 쓴다
        assertTrue(on(() -> { ((org.bukkit.entity.AbstractHorse) horse.getBukkitEntity()).setTamed(true); return true; }));
        server.tick(1);
        assertEquals(EntityType.HORSE, onCall("type", horse));
        assertEquals(java.util.List.of(), onCall("passengers", horse));
        assertEquals(null, onCall("vehicle", zombie));
        assertTrue(on(() -> zombie.startRiding(horse, true)));
        server.tick(1);
        assertEquals(horse, onCall("vehicle", zombie));
        assertEquals(java.util.List.of(zombie), onCall("passengers", horse));
        assertTrue(onCall("passengers", horse) instanceof com.google.common.collect.ImmutableList<?>);
        horse.discard();
        zombie.discard();
    }

    @Test
    void detachedEntityReadsTypeAndPassengers() {
        Entity horse = EntityType.HORSE.create(level, EntitySpawnReason.COMMAND);
        assertEquals(EntityType.HORSE, call("type", horse));
        assertEquals(java.util.List.of(), call("passengers", horse));
        assertEquals(null, call("vehicle", horse));
    }

    @Test
    void playerAbilitiesIsTheSameViewAsGetAbilities() {
        var sp = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
        Object a = onCall("abilities", sp);
        assertTrue(a == on(sp::getAbilities), "손 getAbilities 와 같은 보기 객체");
    }

    @Test
    void loveCauseAndProjectileOwnerReachTheServer() {
        Entity cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
        cow.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
        server.tick(1);
        assertEquals(null, onCall("love", cow));
        java.util.UUID id = java.util.UUID.randomUUID();
        onCall("love", cow, id);
        assertEquals(id, onCall("love", cow));
        assertEquals(id, serverField(serverOf(cow), "Animal#loveCause"));
        onCall("love", cow, (Object) null);
        assertEquals(null, onCall("love", cow));
        cow.discard();
        Entity arrow = EntityType.ARROW.create(level, EntitySpawnReason.COMMAND);
        assertEquals(null, call("owner", arrow));
    }
}
