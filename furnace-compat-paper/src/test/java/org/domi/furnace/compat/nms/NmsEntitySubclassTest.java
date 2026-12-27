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

        @Override protected void handleNetherPortal() { portals++; }

        @Override public void rideTick() { rideTicks++; }

        // 얇은 컴파일 세계의 shim 에는 이 둘이 없다(껍데기 jar 에만) — 실제 플러그인은 Paper 에 대고 컴파일해 재정의다. 걸개는 이름·인자로 찾는다
        protected boolean isAffectedByFluids() { return false; }

        public boolean dismountsUnderwater() { return true; }

        volatile boolean askSuper;

        @Override public boolean canChangeDimensions() { return askSuper && super.canChangeDimensions(); }
    }

    @Test
    void moveHandlePortalAndQueriesGoThroughTheOverrides() throws Exception {
        double y = at.y() + 0.25;
        FullSeat seat = new FullSeat(level, at.x() + 5.5, y, at.z() + 0.5);
        assertEquals(EntityOverrides.TICK | EntityOverrides.MOVE | EntityOverrides.HANDLE_PORTAL | EntityOverrides.RIDE_TICK
                | EntityOverrides.AFFECTED_BY_FLUIDS | EntityOverrides.DISMOUNTS_UNDERWATER | EntityOverrides.CAN_CHANGE_DIMENSIONS,
                NmsEntityOverrides.maskOf(FullSeat.class));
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
            // 차원문 입구는 재정의 값을, super 는 서버 몸통을 본다
            assertFalse(on(s::canUsePortalEntry), "GSit 좌석처럼 거짓이면 차원문에 들지 않는다");
            assertTrue(on(() -> s.canUsePortal(false)), "서버 몸통만 보면 들 수 있다");
            seat.askSuper = true;
            assertTrue(on(s::canUsePortalEntry));
            seat.askSuper = false;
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

    /** 피해 재정의(T-237 HURT): scale 0 이면 거절, 아니면 그 배수로 super.hurt. 받은 출처·양을 남긴다. */
    static class Guarded extends net.minecraft.world.entity.monster.Zombie {
        volatile float scale;
        volatile net.minecraft.world.damagesource.DamageSource last;
        volatile float lastAmount;
        volatile int calls;

        Guarded(Level level) { super(EntityType.ZOMBIE, level); }

        @Override
        public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
            calls++;
            last = source;
            lastAmount = amount;
            return scale != 0 && super.hurt(source, amount * scale);
        }
    }

    float health(net.minecraft.world.entity.Entity e) {
        var s = (org.domi.furnace.server.entity.LivingEntity) serverEntity(e);
        return on(s::health);
    }

    @Test
    void overriddenHurtDecidesEveryServerDamage() {
        assertEquals(EntityOverrides.HURT, NmsEntityOverrides.maskOf(Guarded.class));
        var g = new Guarded(level);
        g.moveTo(at.x() + 6.5, at.y() - 3, at.z() + 0.5, 0.0F, 0.0F);
        assertTrue(on(() -> level.addFreshEntity(g, SpawnReason.CUSTOM)));
        try {
            float h0 = health(g);
            var bukkit = (org.bukkit.entity.LivingEntity) g.getBukkitEntity();
            // 거절하면 피해가 없다(GSit 좌석 꼴)
            on(() -> { bukkit.damage(3.0); return null; });
            assertEquals(1, g.calls);
            assertEquals(3.0F, g.lastAmount);
            assertTrue(g.last.is(net.minecraft.world.damagesource.DamageTypes.GENERIC), g.last.toString());
            assertNull(g.last.getEntity());
            assertEquals(h0, health(g));

            // super.hurt 는 서버 피해 한 번 — 재정의가 바꾼 양으로
            g.scale = 2.0F;
            on(() -> { bukkit.damage(3.0); return null; });
            assertEquals(2, g.calls);
            assertEquals(h0 - 6.0F, health(g), 1e-4);

            // 때린 쪽이 있는 피해: 출처의 원인 엔티티가 그 플레이어 shim, 같은 출처로 super.hurt 하면 원래 서버 값 그대로
            // 기다리는 동안의 주변 피해(햇빛 불 — 언제 붙는지는 난수)는 거절한다. 받으면 새 무적 창이 열려 아래 2.0 피해가 바닐라대로 무시된다
            g.scale = 0;
            server.tick(11);   // 무적 창 지나기
            var player = Bukkit.getPlayer("Seats");
            g.scale = 1.0F;
            float h1 = health(g);
            int c1 = g.calls;   // 틱 동안 다른 피해(햇빛 불 등)도 같은 재정의를 지난다
            on(() -> { bukkit.damage(2.0, player); return null; });
            assertEquals(c1 + 1, g.calls);
            assertNotNull(g.last.getEntity(), "원인 엔티티");
            assertEquals(player.getUniqueId(), g.last.getEntity().getUUID());
            assertNotNull(g.last.furnaceOrigin(), "서버가 만든 출처");
            assertTrue(health(g) < h1, "플레이어 피해가 들어갔다: " + health(g));
        } finally {
            on(() -> { g.getBukkitEntity().remove(); return null; });
        }
    }

    @Test
    void hurtOnAVanillaShimRunsTheServerDamage() {
        var z = EntityType.ZOMBIE.create(level);
        z.moveTo(at.x() + 7.5, at.y() - 3, at.z() + 2.5, 0.0F, 0.0F);
        assertTrue(on(() -> level.addFreshEntity(z, SpawnReason.CUSTOM)));
        try {
            float h0 = health(z);
            assertTrue(on(() -> z.hurt(z.damageSources().generic(), 4.0F)));
            assertEquals(h0 - 4.0F, health(z), 1e-4);
            assertFalse(on(() -> z.hurt(z.damageSources().generic(), 1.0F)), "무적 창 안의 작은 피해는 받지 않는다(바닐라)");
        } finally {
            on(() -> { z.getBukkitEntity().remove(); return null; });
        }
        var detached = EntityType.ZOMBIE.create(level);
        assertThrows(UnsupportedNmsCall.class, () -> detached.hurt(detached.damageSources().generic(), 1.0F));
    }

    /** 좌석 생성자 꼴(GSit): 월드 밖에서 부른 이식 줄 설정자(무적·작게·바닥판 없음)는 넣을 때 재생돼 서버 엔티티에 들어간다(전체 껍데기의 멤버가 부르는 스텁 그대로). */
    @Test
    void portSettersCalledBeforeAddAreReplayed() {
        var stand = new ArmorStand(level, at.x() + 8.5, at.y(), at.z() + 4.5);
        org.domi.furnace.compat.nms.port.gen.EntityCorePorts.Entity$setInvulnerable(stand, true);
        org.domi.furnace.compat.nms.port.gen.EntityCorePorts.ArmorStand$setSmall(stand, true);
        org.domi.furnace.compat.nms.port.gen.EntityCorePorts.ArmorStand$setNoBasePlate(stand, true);
        assertTrue(org.domi.furnace.compat.nms.port.gen.EntityCorePorts.Entity$isInvulnerable(stand), "detached=read 줄은 넣기 전에도 정한 값을 읽는다");
        assertThrows(UnsupportedNmsCall.class, () -> org.domi.furnace.compat.nms.port.gen.EntityCorePorts.Entity$getOnPos(stand), "월드를 보는 읽기(표시 없는 줄)는 정직하게 거절");
        assertTrue(on(() -> level.addFreshEntity(stand, SpawnReason.CUSTOM)));
        try {
            var s = (org.domi.furnace.server.entity.ArmorStand) serverEntity(stand);
            assertTrue(on(s::isInvulnerable));
            assertTrue(on(s::isSmall));
            assertTrue(on(s::noBasePlate));
            assertTrue(on(() -> org.domi.furnace.compat.nms.port.gen.EntityCorePorts.Entity$isInvulnerable(stand)));
            on(() -> { org.domi.furnace.compat.nms.port.gen.EntityCorePorts.Entity$setInvulnerable(stand, false); return null; });
            assertFalse(on(s::isInvulnerable), "넣은 뒤에는 바로 서버로");
        } finally {
            on(() -> { stand.getBukkitEntity().remove(); return null; });
        }
    }

    /** Bukkit getVehicle·isInsideVehicle·getPassengers 를 플레이어에게(서버 플레이어는 탈 뿐 태우지 않는다). */
    @Test
    void playerVehicleReads() {
        var player = Bukkit.getPlayer("Seats");
        var loc = tp.player().location();
        BlockPos p = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        var pig = EntityType.PIG.create(level);
        pig.moveTo(loc.x(), loc.y(), loc.z(), 0.0F, 0.0F);
        assertTrue(server.onRegion(p, () -> level.addFreshEntity(pig, SpawnReason.CUSTOM)));
        try {
            assertNull(player.getVehicle());
            assertFalse(player.isInsideVehicle());
            assertTrue(server.onRegion(p, () -> pig.getBukkitEntity().addPassenger(player)));
            server.tick(1);
            assertNotNull(player.getVehicle());
            assertEquals(pig.getUUID(), player.getVehicle().getUniqueId());
            assertTrue(player.isInsideVehicle());
            assertTrue(player.getPassengers().isEmpty());
            assertTrue(player.isEmpty());
        } finally {
            server.onRegion(p, () -> { pig.getBukkitEntity().eject(); pig.getBukkitEntity().remove(); return null; });
            server.tick(1);
        }
        assertNull(player.getVehicle());
    }

    static void assertNotSame(Object a, Object b) { org.junit.jupiter.api.Assertions.assertNotSame(a, b); }
}
