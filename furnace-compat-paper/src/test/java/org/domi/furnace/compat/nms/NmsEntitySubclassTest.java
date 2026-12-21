package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.internal.EntityOverrides;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 플러그인 NMS 엔티티 하위 클래스(T-237 1단계): 서버 틱 고리가 플러그인의 {@code tick()} 재정의를 부르고, 그 안의 {@code super.tick()} 은 서버 기본 틱을
 * 한 번 돈다. GSit 좌석 꼴(갑옷 거치대를 상속해 {@code super.tick()} 없이 자기 일만) — 공중에 넣어도 떨어지지 않는다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsEntitySubclassTest {

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Seats");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 4, (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
    }

    @AfterAll
    void stop() { if (server != null) server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    /** 좌석 꼴: tick 을 재정의해 센다. withSuper 면 super.tick() 도 부른다. */
    static class Seat extends ArmorStand {
        volatile int ticks;
        volatile boolean withSuper;
        volatile Thread lastThread;

        Seat(Level level, double x, double y, double z) { super(level, x, y, z); }

        @Override
        public void tick() {
            ticks++;
            lastThread = Thread.currentThread();
            if (withSuper) super.tick();
        }
    }

    /** 재정의 없는 하위 클래스 — 걸개를 달지 않는다. */
    static class Plain extends ArmorStand {
        Plain(Level level, double x, double y, double z) { super(level, x, y, z); }
    }

    org.domi.furnace.server.entity.Entity serverEntity(net.minecraft.world.entity.Entity e) {
        return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) e.getBukkitEntity()).furnaceHandle(),
                org.domi.furnace.server.entity.Entity.class));
    }

    @Test
    void entityShimsArePluginInheritable() {
        for (String n : new String[] {"net/minecraft/world/entity/Entity", "net/minecraft/world/entity/LivingEntity", "net/minecraft/world/entity/Mob",
                "net/minecraft/world/entity/decoration/ArmorStand", "net/minecraft/world/entity/AreaEffectCloud", "net/minecraft/world/entity/monster/Shulker",
                "net/minecraft/world/entity/vehicle/ChestBoat"}) {
            assertTrue(NmsLinker.inheritable(NmsSymbols.RUNTIME, n), n);
        }
    }

    @Test
    void overriddenTickRunsOnTheServerTickAndSkipsTheDefaultTick() {
        double x = at.x() + 0.5, y = at.y() + 0.25, z = at.z() + 0.5;
        Seat seat = new Seat(level, x, y, z);
        assertEquals(EntityOverrides.TICK, NmsEntityOverrides.maskOf(Seat.class));
        assertTrue(on(() -> level.addFreshEntity(seat, SpawnReason.CUSTOM)));
        try {
            var s = serverEntity(seat);
            assertNotNull(on(() -> s.overrides), "넣을 때 걸개가 달린다");
            server.tick(5);
            assertTrue(seat.ticks >= 5, "서버 틱마다 플러그인 tick: " + seat.ticks);
            assertNotSame(Thread.currentThread(), seat.lastThread);
            // super.tick() 을 안 부르면 기본 틱(중력)이 없다 — 공중에 그대로
            assertEquals(y, (double) on(() -> s.y()), 1e-9);
            assertTrue(seat.getBukkitEntity().isValid());

            // super.tick() 을 부르면 서버 기본 틱이 한 번씩 돈다 — 떨어진다
            seat.withSuper = true;
            int before = seat.ticks;
            server.tick(5);
            assertTrue(seat.ticks >= before + 5);
            assertTrue(on(() -> s.y()) < y, "기본 틱의 중력: " + on(() -> s.y()));
            assertSame(seat, on(() -> level.getEntity(seat.getId())), "같은 shim 객체");
        } finally {
            on(() -> { seat.getBukkitEntity().remove(); return null; });
        }
    }

    @Test
    void vanillaShimsAndSubclassesWithoutOverridesGetNoHook() {
        assertEquals(0, NmsEntityOverrides.maskOf(ArmorStand.class));
        assertEquals(0, NmsEntityOverrides.maskOf(Plain.class));
        Plain plain = new Plain(level, at.x() + 1.5, at.y() + 0.25, at.z() + 0.5);
        assertTrue(on(() -> level.addFreshEntity(plain, SpawnReason.CUSTOM)));
        try {
            var s = serverEntity(plain);
            assertNull(on(() -> s.overrides));
            double y0 = on(() -> s.y());
            server.tick(5);
            assertTrue(on(() -> s.y()) < y0, "서버 기본 틱 그대로(중력)");
        } finally {
            on(() -> { plain.getBukkitEntity().remove(); return null; });
        }
        var vanilla = EntityType.ARMOR_STAND.create(level);
        assertNull(NmsEntityOverrides.of(vanilla));
    }

    @Test
    void tickOnAWorldEntityIsOneDefaultTickAndADetachedEntityRefuses() {
        var stand = EntityType.ARMOR_STAND.create(level);
        assertThrows(UnsupportedNmsCall.class, stand::tick, "월드 밖 엔티티는 틱할 레벨이 없다");
        stand.moveTo(at.x() + 2.5, at.y() + 0.25, at.z() + 0.5, 0.0F, 0.0F);
        assertTrue(on(() -> level.addFreshEntity(stand, SpawnReason.CUSTOM)));
        try {
            var s = serverEntity(stand);
            double y0 = on(() -> s.y());
            // 바닐라처럼 직접 부른 tick — 서버 기본 틱(첫 틱은 속도 0 이라 이동은 둘째부터: 이동 뒤 중력)
            on(() -> { stand.tick(); stand.tick(); return null; });
            assertTrue(on(() -> s.y()) < y0);
            assertFalse(on(() -> s.isRemoved()));
        } finally {
            on(() -> { stand.getBukkitEntity().remove(); return null; });
        }
    }

    @Test
    void aThrowingOverrideRemovesTheEntityLikePaper() {
        Seat seat = new Seat(level, at.x() + 3.5, at.y() + 0.25, at.z() + 0.5) {
            @Override
            public void tick() { throw new IllegalStateException("plugin bug"); }
        };
        assertTrue(on(() -> level.addFreshEntity(seat, SpawnReason.CUSTOM)));
        var s = serverEntity(seat);
        server.tick(2);
        assertTrue(on(() -> s.isRemoved()), "Paper guardEntityTick 처럼 틱에서 던진 엔티티를 지운다");
    }

    @org.junit.jupiter.api.io.TempDir
    java.nio.file.Path tmp;

    /** 플러그인 jar 의 좌석 클래스(GSit SeatEntity 꼴): 연결기가 껍데기가 아니라 그대로 정의하고, 넣으면 그 tick 이 서버 틱마다 돈다. */
    @Test
    void aPluginJarSubclassIsDefinedAndItsTickRuns() throws Exception {
        String src = """
                package seats;
                public class Seat extends net.minecraft.world.entity.decoration.ArmorStand {
                    public static int ticks;
                    public Seat(net.minecraft.world.level.Level level, double x, double y, double z) { super(level, x, y, z); }
                    @Override public void tick() { ticks++; }
                }
                """;
        var jar = org.domi.furnace.compat.paper.fixtures.JarCompiler.jar(tmp.resolve("seats.jar"), "name: Seats\nversion: '1'\nmain: seats.Seat\n",
                java.util.Map.of("seats.Seat", src));
        byte[] raw;
        try (var jf = new java.util.jar.JarFile(jar.toFile())) {
            raw = jf.getInputStream(jf.getEntry("seats/Seat.class")).readAllBytes();
        }
        var t = new NmsClassTransformer("Seats", java.util.Set.of("seats/Seat"), NmsClassTransformer.Options.DEFAULT, NmsSymbols.RUNTIME);
        byte[] linked = t.transform("seats.Seat", raw);
        byte[] def = linked != null ? linked : raw;
        Class<?> c = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() { return defineClass("seats.Seat", def, 0, def.length); }
        }.define();
        assertSame(ArmorStand.class, c.getSuperclass());
        assertEquals(EntityOverrides.TICK, NmsEntityOverrides.maskOf(c), "재정의가 남는다(껍데기면 인스턴스 메서드가 지워진다)");
        var seat = (net.minecraft.world.entity.Entity) c.getConstructor(Level.class, double.class, double.class, double.class)
                .newInstance(level, at.x() + 4.5, at.y() + 0.25, at.z() + 0.5);
        assertTrue(on(() -> level.addFreshEntity(seat, SpawnReason.CUSTOM)));
        try {
            server.tick(3);
            assertTrue(c.getField("ticks").getInt(null) >= 3);
        } finally {
            on(() -> { seat.getBukkitEntity().remove(); return null; });
        }
    }

    /** GSit 좌석의 나머지 재정의 꼴: 이동·포털·승객 틱·참거짓 질의(2단계). */
    static class FullSeat extends ArmorStand {
        volatile int moves, portals, rideTicks, ticks;
        volatile boolean blockMoves = true;

        FullSeat(Level level, double x, double y, double z) { super(level, x, y, z); }

        @Override public void tick() { ticks++; super.tick(); }

        @Override
        public void move(net.minecraft.world.entity.MoverType type, net.minecraft.world.phys.Vec3 movement) {
            moves++;
            if (!blockMoves) super.move(type, movement);
        }

        @Override protected void handlePortal() { portals++; }

        @Override public void rideTick() { rideTicks++; }

        // 얇은 컴파일 세계의 shim 에는 이 둘이 없다(껍데기 jar 에만) — 실제 플러그인은 Paper 에 대고 컴파일해 재정의다. 걸개는 이름·인자로 찾는다
        protected boolean isAffectedByFluids() { return false; }

        public boolean dismountsUnderwater() { return true; }
    }

    @Test
    void moveHandlePortalAndQueriesGoThroughTheOverrides() throws Exception {
        double y = at.y() + 0.25;
        FullSeat seat = new FullSeat(level, at.x() + 5.5, y, at.z() + 0.5);
        assertEquals(EntityOverrides.TICK | EntityOverrides.MOVE | EntityOverrides.HANDLE_PORTAL | EntityOverrides.RIDE_TICK
                | EntityOverrides.AFFECTED_BY_FLUIDS | EntityOverrides.DISMOUNTS_UNDERWATER, NmsEntityOverrides.maskOf(FullSeat.class));
        assertTrue(on(() -> level.addFreshEntity(seat, SpawnReason.CUSTOM)));
        try {
            var s = (org.domi.furnace.server.entity.LivingEntity) serverEntity(seat);
            server.tick(5);
            assertTrue(seat.ticks >= 5);
            // 기본 틱(super.tick)의 자기 이동이 재정의된 move 로 온다 — 막았으니 공중에 그대로
            assertTrue(seat.moves >= 4, "moves " + seat.moves);
            assertEquals(y, (double) on(() -> s.y()), 1e-9);
            // 기본 틱의 baseTick 이 포털 처리를 재정의로 부른다
            assertTrue(seat.portals >= 5, "portals " + seat.portals);
            // 질의: 서버 입구가 재정의 값을 본다
            var fluids = org.domi.furnace.server.entity.LivingEntity.class.getDeclaredMethod("isAffectedByFluidsEntry");
            fluids.setAccessible(true);
            assertEquals(false, on(() -> invoke(fluids, s)));
            assertTrue(on(s::dismountsUnderwaterEntry));
            assertFalse(on(s::dismountsUnderwater), "서버 몸통은 갑옷 거치대 태그 값");
            // super.move 는 서버 기본 이동(중력으로 떨어진다)
            seat.blockMoves = false;
            server.tick(5);
            assertTrue(on(() -> s.y()) < y);
        } finally {
            on(() -> { seat.getBukkitEntity().remove(); return null; });
        }
    }

    static Object invoke(java.lang.reflect.Method m, Object self) {
        try {
            return m.invoke(self);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void aRidingSubclassGetsItsRideTickInsteadOfTick() {
        var pig = EntityType.PIG.create(level);
        pig.moveTo(at.x() + 6.5, at.y() - 3, at.z() + 0.5, 0.0F, 0.0F);
        assertTrue(on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        FullSeat seat = new FullSeat(level, at.x() + 6.5, at.y() - 2, at.z() + 0.5);
        assertTrue(on(() -> level.addFreshEntity(seat, SpawnReason.CUSTOM)));
        try {
            assertTrue(on(() -> seat.startRiding(pig, true)));
            int ticks = seat.ticks;
            server.tick(4);
            assertTrue(seat.rideTicks >= 4, "승객 틱은 재정의된 rideTick: " + seat.rideTicks);
            assertEquals(ticks, seat.ticks, "재정의가 super.rideTick 을 안 부르면 tick 도 안 돈다(바닐라 rideTick 이 tick 을 부른다)");
        } finally {
            on(() -> { seat.getBukkitEntity().remove(); pig.getBukkitEntity().remove(); return null; });
        }
    }

    /** 돼지를 상속해 물속에서도 승객을 안 내리는 탈것. */
    static class DryPig extends net.minecraft.world.entity.animal.Pig {
        DryPig(Level level) { super(EntityType.PIG, level); }

        public boolean dismountsUnderwater() { return false; }   // 얇은 세계에는 없다(위와 같음)
    }

    /** 바닐라 LivingEntity.baseTick: 눈이 물에 잠긴 승객은 탈것이 dismounts_underwater(돼지)면 내린다 — 재정의가 거짓이면 그대로 탄다. */
    @Test
    void submergedRidersDismountUnlessTheVehicleSaysNo() {
        int bx = at.x() + 10, bz = at.z() + 10, by = at.y() - 4;
        on(() -> {
            var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 0; dy < 8; dy++) {
                level.setBlock(new net.minecraft.core.BlockPos(bx + dx, by + dy, bz + dz), water, 2);
            }
            return null;
        });
        var pig = EntityType.PIG.create(level);
        pig.moveTo(bx + 0.5, by + 1, bz + 0.5, 0.0F, 0.0F);
        var dry = new DryPig(level);
        dry.moveTo(bx + 1.5, by + 1, bz + 0.5, 0.0F, 0.0F);
        var z1 = EntityType.ZOMBIE.create(level);
        z1.moveTo(bx + 0.5, by + 2, bz + 0.5, 0.0F, 0.0F);
        var z2 = EntityType.ZOMBIE.create(level);
        z2.moveTo(bx + 1.5, by + 2, bz + 0.5, 0.0F, 0.0F);
        for (var e : java.util.List.of(pig, dry, z1, z2)) assertTrue(on(() -> level.addFreshEntity(e, SpawnReason.CUSTOM)));
        try {
            assertTrue(on(() -> z1.startRiding(pig, true)));
            assertTrue(on(() -> z2.startRiding(dry, true)));
            server.tick(3);
            assertFalse(on(z1::isPassenger), "돼지는 dismounts_underwater — 물에 잠긴 좀비가 내린다");
            assertTrue(on(z2::isPassenger), "재정의가 거짓이면 그대로");
        } finally {
            on(() -> {
                for (var e : java.util.List.of(pig, dry, z1, z2)) e.getBukkitEntity().remove();
                return null;
            });
        }
    }

    static void assertNotSame(Object a, Object b) { org.junit.jupiter.api.Assertions.assertNotSame(a, b); }
}
