package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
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
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.packet.PacketTypes;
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
 * 필드 리다이렉트 실제 줄(설계 shell-refs-and-field-redirect-2026-11-27 4장, PR E1): 플러그인이 {@code e.hurtTime = 5}·{@code e.hurtMarked = true} 처럼
 * Paper 필드를 곧바로 읽고 쓰는 바이트코드가 변환 뒤 서버 엔티티의 같은 필드에 닿는가.
 * <ul>
 *   <li>월드 안 좀비: 쓰면 서버 값이 바뀌고, 서버가 바꾼 값을 읽는다. 주인 밖 비동기 스레드도 주인에게 맡겨 같은 값.</li>
 *   <li>hurtMarked: 바닐라처럼 다음 추적 때 속도 패킷 한 번(서버가 아는 속도), 표시는 꺼진다.</li>
 *   <li>월드 밖(EntityType.create) 좀비: 쓴 값을 곧바로 읽고, 월드에 넣으면 서버 엔티티가 그 값.</li>
 *   <li>접속한 플레이어: 서버 속도 그림자(PlayerMotion)·hurtMarked 로 이어진다.</li>
 * </ul>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsEntityFieldRedirectTest {

    static final String USE = """
            package hurty;
            import net.minecraft.world.entity.Entity;
            import net.minecraft.world.entity.LivingEntity;
            public final class Use {
                public static int hurtTime(LivingEntity e) { return e.hurtTime; }
                public static void hurtTime(LivingEntity e, int v) { e.hurtTime = v; }
                public static void bumpHurtTime(LivingEntity e) { e.hurtTime++; }
                public static int hurtDuration(LivingEntity e) { return e.hurtDuration; }
                public static void hurtDuration(LivingEntity e, int v) { e.hurtDuration = v; }
                public static boolean marked(Entity e) { return e.hurtMarked; }
                public static void knock(Entity e, double x, double y, double z) {
                    e.setDeltaMovement(x, y, z);
                    e.hurtMarked = true;
                }
                public static double[] motion(Entity e) {
                    var v = e.getDeltaMovement();
                    return new double[] {v.x, v.y, v.z};
                }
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
        tp = server.join("Hurty");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        // 밤으로: 낮이면 하늘 아래 좀비가 가끔(바닐라 isSunBurnTick 난수) 불붙어 불 피해의 markHurt 가 hurtMarked 를 다시 세운다 —
        // 시험이 보는 표시가 플러그인·서버 쓰기의 것만 되게 한다(60번 중 4번 실패하던 원인).
        level.setDayTime(18_000L);
        server.tick(1);
        Path jar = JarCompiler.jar(tmp.resolve("hurty.jar"), "name: Hurty\nversion: '1'\nmain: hurty.Use\n", Map.of("hurty.Use", USE));
        Map<String, byte[]> classes = NmsLinkerTest.read(jar);
        NmsClassTransformer t = new NmsClassTransformer("Hurty", Set.of(), NmsClassTransformer.Options.DEFAULT, NmsSymbols.RUNTIME);
        ClassLoader loader = new ClassLoader(NmsEntityFieldRedirectTest.class.getClassLoader()) {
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
        use = loader.loadClass("hurty.Use");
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

    Entity spawnZombie() {
        Entity e = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        e.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(e, SpawnReason.CUSTOM)));
        server.tick(1);
        return e;
    }

    org.domi.furnace.server.entity.LivingEntity serverOf(Entity e) {
        return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) e.getBukkitEntity()).furnaceHandle(),
                org.domi.furnace.server.entity.LivingEntity.class));
    }

    @Test
    void transformedBytecodeCallsTheAccessors() throws Exception {
        // 변환이 실제로 일어났는지: 필드 명령이 남아 있으면 shim 의 거울 필드(값 없음)만 바뀌어 아래 시험이 다른 이유로 통과할 수 있다.
        Entity z = spawnZombie();
        var s = serverOf(z);
        on(() -> { s.hurtTime = 0; return null; });
        onCall("hurtTime", z, 7);
        assertEquals(0, ((net.minecraft.world.entity.LivingEntity) z).hurtTime, "shim 의 거울 필드는 값을 갖지 않는다");
        assertEquals(7, (int) on(() -> s.hurtTime));
        z.discard();
    }

    @Test
    void liveZombieFieldsReachTheServer() {
        Entity z = spawnZombie();
        var s = serverOf(z);
        onCall("hurtTime", z, 5);
        onCall("hurtDuration", z, 12);
        assertEquals(5, (int) on(() -> s.hurtTime));
        assertEquals(12, (int) on(() -> s.hurtDuration));

        on(() -> { s.hurtTime = 3; s.hurtDuration = 9; return null; });
        assertEquals(3, onCall("hurtTime", z));
        assertEquals(9, onCall("hurtDuration", z));
        onCall("bumpHurtTime", z);
        assertEquals(4, (int) on(() -> s.hurtTime), "e.hurtTime++ 은 읽고 한 번 쓰기");

        on(() -> { s.setDeltaMovement(0.25, 0.5, -0.125); return null; });
        assertArrayEquals(new double[] {0.25, 0.5, -0.125}, (double[]) onCall("motion", z));
        z.discard();
    }

    @Test
    void asyncThreadGoesThroughTheOwner() throws Exception {
        // 주인 밖 비동기 스레드(틱 스레드 아님): 주인에게 맡겨 같은 값을 읽고 쓴다(바닐라는 경쟁 — 결과가 같도록 주인에서 한 번에).
        Entity z = spawnZombie();
        var s = serverOf(z);
        CompletableFuture.runAsync(() -> call("hurtTime", z, 8)).get();
        assertEquals(8, (int) on(() -> s.hurtTime));
        assertEquals(8, CompletableFuture.supplyAsync(() -> call("hurtTime", z)).get());
        z.discard();
    }

    @Test
    void hurtMarkedSendsTheSamePacketsAsTheServerItself() {
        // 같은 틱에 넣은 좀비 둘: a 는 플러그인 바이트코드(e.setDeltaMovement·e.hurtMarked = true), b 는 서버가 직접 같은 일을 한다.
        // 정기 속도 추적(갱신 주기마다)까지 같은 박자라 두 좀비가 받는 속도 패킷이 같아야 한다 — 표시 몫은 다음 추적 때 한 번.
        Entity a = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        Entity b = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        a.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        b.setPos(new Vec3(at.x() + 2.5, at.y(), at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(a, SpawnReason.CUSTOM) && level.addFreshEntity(b, SpawnReason.CUSTOM)));
        var sa = serverOf(a);
        var sb = serverOf(b);
        server.tick(3);
        tp.flushReceived();
        tp.clearReceived();
        on(() -> {
            call("knock", a, 0.0, 0.4, 0.0);
            assertTrue((boolean) call("marked", a));
            sb.setDeltaMovement(0.0, 0.4, 0.0);
            sb.hurtMarked = true;
            return null;
        });
        server.tick(1);
        tp.flushReceived();
        var motions = tp.received(PacketTypes.Clientbound.SET_ENTITY_MOTION);
        var ofA = motions.stream().filter(m -> m.entityId() == a.getId()).map(m -> m.velocityY()).toList();
        var ofB = motions.stream().filter(m -> m.entityId() == b.getId()).map(m -> m.velocityY()).toList();
        assertFalse(ofA.isEmpty(), "표시하면 다음 추적 때 속도 패킷");
        assertEquals(ofB, ofA);
        assertFalse(on(() -> sa.hurtMarked), "추적이 표시를 끈다");
        assertFalse((boolean) onCall("marked", a));
        a.discard();
        b.discard();
    }

    @Test
    void detachedZombieKeepsWritesAndHandsThemToTheWorld() {
        Entity z = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        z.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        call("hurtTime", z, 6);
        call("hurtDuration", z, 14);
        assertEquals(6, call("hurtTime", z));
        assertEquals(14, call("hurtDuration", z));
        assertTrue(on(() -> level.addFreshEntity(z, SpawnReason.CUSTOM)));
        var s = serverOf(z);
        assertEquals(14, (int) on(() -> s.hurtDuration));
        // hurtTime 은 월드에 들어간 뒤 틱마다 줄어든다(바닐라 LivingEntity.baseTick) — 넣은 직후, 틱 전에 본다.
        assertEquals(6, (int) on(() -> s.hurtTime));
        z.discard();
    }

    @Test
    void connectedPlayerHurtTimeAndDurationAreTheServerValues() {
        // 바닐라 LivingEntity.hurt: 새로 맞으면 hurtDuration = 10, hurtTime = hurtDuration. 플레이어는 어느 스레드에서든(서버 플레이어가 스스로 잠근다)
        var handle = ((CraftPlayer) Compat.player(tp.player())).getHandle();
        var vitals = ((org.domi.furnace.server.plugin.PlayerHandle) tp.player()).handle().vitals();
        server.tick(70);   // 접속 무적 60틱(바닐라 spawnInvulnerableTime)이 끝나게
        assertTrue(on(() -> vitals.hurt(org.domi.furnace.server.entity.damage.DamageType.GENERIC, 1.0F)), "서바이벌 시험 플레이어가 맞는다");
        assertEquals(10, vitals.hurtDuration());
        assertEquals(vitals.hurtTime(), (int) call("hurtTime", handle), "읽기는 서버 값(맞은 뒤 틱이 지났으면 줄어든 값)");
        assertEquals(10, call("hurtDuration", handle));
        call("hurtTime", handle, 4);
        call("hurtDuration", handle, 6);
        assertEquals(4, vitals.hurtTime());
        assertEquals(6, vitals.hurtDuration());
        server.tick(1);
        assertEquals(3, vitals.hurtTime(), "틱마다 준다(바닐라 LivingEntity.baseTick)");
        // 속도·hurtMarked: 서버 플레이어의 물리 그림자·표시와 이어진다
        var sp = ((org.domi.furnace.server.plugin.PlayerHandle) tp.player()).handle();
        assertEquals(false, call("marked", handle));
        onCall("knock", handle, 0.25, 0.5, -0.125);   // setDeltaMovement + hurtMarked = true (주인 region 스레드에서 — 다른 스레드면 주인 큐로 가 틱 머리에 적용)
        assertEquals(true, call("marked", handle));
        assertTrue(sp.isHurtMarked());
        assertArrayEquals(new double[] {0.25, 0.5, -0.125}, sp.motion().velocity(), 1e-12);
        assertArrayEquals(new double[] {0.25, 0.5, -0.125}, (double[]) call("motion", handle), 1e-12);
    }

    @Test
    void bukkitPlayerVelocityIsTheServerVelocityAndSetVelocityMarksHurt() {
        var bp = Compat.player(tp.player());
        var sp = ((org.domi.furnace.server.plugin.PlayerHandle) tp.player()).handle();
        on(() -> { bp.setVelocity(new org.bukkit.util.Vector(0.5, 0.25, -0.5)); return null; });   // Paper CraftEntity#setVelocity: 속도 + hurtMarked
        assertTrue(sp.isHurtMarked());
        assertArrayEquals(new double[] {0.5, 0.25, -0.5}, sp.motion().velocity(), 1e-12);
        var v = on(bp::getVelocity);
        assertEquals(0.5, v.getX(), 1e-12);
        assertEquals(0.25, v.getY(), 1e-12);
        assertEquals(-0.5, v.getZ(), 1e-12);
        assertThrows(IllegalArgumentException.class, () -> bp.setVelocity(new org.bukkit.util.Vector(Double.NaN, 0, 0)));
    }

    @Test
    void fakePlayerHurtFieldsWork() {
        // FAWE·NPC 꼴: 월드·접속자 목록에 없는 ServerPlayer
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("hurty-npc".getBytes()), "HurtyNpc");
        var info = new net.minecraft.server.level.ClientInformation("en_US", 16, net.minecraft.world.entity.player.ChatVisiblity.FULL, true, 0,
                net.minecraft.world.entity.HumanoidArm.RIGHT, false, false, net.minecraft.server.level.ParticleStatus.ALL);
        var npc = new net.minecraft.server.level.ServerPlayer(level.getServer(), level, profile, info);
        assertEquals(0, call("hurtTime", npc));
        call("hurtTime", npc, 7);
        call("hurtDuration", npc, 9);
        assertEquals(7, call("hurtTime", npc));
        assertEquals(9, call("hurtDuration", npc));
        assertEquals(false, call("marked", npc));
        call("knock", npc, 1.0, 2.0, 3.0);
        assertEquals(true, call("marked", npc));
        assertArrayEquals(new double[] {1.0, 2.0, 3.0}, (double[]) call("motion", npc), 1e-12);
    }
}
