package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsLinkedBrain;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 몹 두뇌 연결(2026-12-05) — shim 쪽. {@link MobBrainShimTest} 가 실행 때와 같은 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다
 * (두뇌 형식과 감지 판정 연결은 껍데기 jar 에만 있다). NMS {@code getBrain()} 으로 읽고 쓴 것이 서버 몹 두뇌의 값과 같은지 본다. 어긋남은 글로 돌려준다.
 */
public final class ShimBrainProbe {
    static FurnaceTestServer server;
    static ServerLevel level;
    static BlockPos at;

    private ShimBrainProbe() {}

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static org.domi.furnace.server.entity.Mob serverMob(net.minecraft.world.entity.Entity e) {
        return Internals.get().entityNow(((CraftEntity) e.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Mob.class);
    }

    /** 기억·활동 상수는 껍데기 jar 에만 값이 있다(컴파일 틀엔 필드가 없다) — 실행 때 읽는다. */
    @SuppressWarnings("unchecked")
    static <U> MemoryModuleType<U> mem(String name) { return (MemoryModuleType<U>) constant(MemoryModuleType.class, name); }

    static Activity act(String name) { return (Activity) constant(Activity.class, name); }

    @SuppressWarnings("unchecked")
    static <T> T constant(Class<T> c, String name) { return (T) field(c, name); }

    static Object field(Class<?> c, String name) {
        try {
            return c.getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(c.getName() + "." + name, e);
        }
    }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("BrainProbe");
            server.tick(3);
            var loc = tp.player().location();
            at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
            level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            Mob villager = (Mob) EntityType.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            Mob pig = (Mob) EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
            villager.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
            pig.setPos(new Vec3(at.x() + 2.5, at.y(), at.z() + 0.5));
            on(() -> level.addFreshEntity(villager, SpawnReason.CUSTOM) && level.addFreshEntity(pig, SpawnReason.CUSTOM));
            server.tick(2);
            List<String> out = new ArrayList<>(on(() -> probe(villager, pig, (LivingEntity) ((CraftEntity) Compat.player(tp.player())).getHandle())));
            behaviors(villager, out);
            boundFields(villager, out);
            detached(out);
            return out;
        } finally {
            server.close();
            server = null;
        }
    }

    /** 아직 월드에 넣지 않은 몹의 기억·막대 가속 상태: 정하면 바로 읽히고, 넣은 뒤 서버 몹에도 있다. 행동은 월드에서만 돈다. */
    static void detached(List<String> out) {
        Mob piglin = (Mob) EntityType.PIGLIN.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND), strider = (Mob) EntityType.STRIDER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        MemoryModuleType<Boolean> hunted = mem("HUNTED_RECENTLY");
        Brain<?> brain = piglin.getBrain();
        check(out, "detached memory at first", false, brain.hasMemoryValue(hunted));
        brain.setMemoryWithExpiry(hunted, true, 6000L);
        check(out, "detached memory", Optional.of(true), brain.getMemory(hunted));
        check(out, "detached memory expiry", 6000L, brain.getTimeUntilExpiry(hunted));
        try {
            piglin.getBrain().getRunningBehaviors();
            out.add("detached getRunningBehaviors did not throw");
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
            // 행동은 월드에서만
        }
        check(out, "detached memory after a refused call", true, brain.hasMemoryValue(hunted));
        var steering = new org.domi.furnace.compat.nms.NmsLinkedSteering(strider);
        check(out, "detached saddle at first", false, steering.hasSaddle());
        steering.setSaddle(true);
        check(out, "detached saddle", true, steering.hasSaddle());
        for (Mob m : List.of(piglin, strider)) m.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 2.5));
        on(() -> {
            check(out, "added", true, level.addFreshEntity(piglin, SpawnReason.CUSTOM) && level.addFreshEntity(strider, SpawnReason.CUSTOM));
            check(out, "expiry after adding", 6000L, serverMob(piglin).getBrain().memoryValue(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.HUNTED_RECENTLY).getTimeToLive());
            check(out, "memory after adding", Optional.of(true), piglin.getBrain().getMemory(hunted));
            check(out, "saddle after adding", true, steering.hasSaddle());
            return null;
        });
    }

    /** 시험용 반사: 서버 객체의 선언 필드. */
    static Object serverField(Object o, Class<?> decl, String name) {
        try {
            var f = decl.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 묶인 두뇌 필드(2026-12-17, => bound): Brain.lastScheduleUpdate·sensors, 감지기 scanRate·timeToTick·NearestBedSensor.lastUpdate, 기억 값 timeToLive 가
     * 서버 객체에 닿고, 몹에 안 붙은 두뇌·플러그인이 만든 값은 제 칸이다. 플러그인 GETFIELD·PUTFIELD 는 링커가 같은 접근자로 바꾸므로 접근자를 부른다.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void boundFields(Mob villager, List<String> out) {
        on(() -> {
            try {
                var FR = org.domi.furnace.compat.nms.gen.FieldRedirects.class;
                Brain b = villager.getBrain();
                var sb = serverMob(villager).getBrain();
                Class<?> sBrain = org.domi.furnace.server.entity.ai.brain.Brain.class;
                // 두뇌 일정 시각
                org.domi.furnace.compat.nms.gen.FieldRedirects.set$Brain$lastScheduleUpdate(b, 1234L);
                check(out, "server lastScheduleUpdate", 1234L, serverField(sb, sBrain, "lastScheduleUpdate"));
                check(out, "lastScheduleUpdate", 1234L, org.domi.furnace.compat.nms.gen.FieldRedirects.get$Brain$lastScheduleUpdate(b));
                check(out, "empty brain lastScheduleUpdate is its own", -9999L,
                        org.domi.furnace.compat.nms.gen.FieldRedirects.get$Brain$lastScheduleUpdate(NmsLinkedBrain.empty()));
                // 감지기 지도
                Map<Object, Object> sensors = (Map<Object, Object>) org.domi.furnace.compat.nms.gen.FieldRedirects.get$Brain$sensors(b);
                check(out, "same sensors map", true, sensors == org.domi.furnace.compat.nms.gen.FieldRedirects.get$Brain$sensors(b));
                check(out, "sensor count", ((List<?>) sb.vanillaSensorKeys()).size(), sensors.size());
                Object bedType = constant(net.minecraft.world.entity.ai.sensing.SensorType.class, "NEAREST_BED");
                Object bed = sensors.get(bedType);
                check(out, "bed sensor class", "net.minecraft.world.entity.ai.sensing.NearestBedSensor", bed == null ? null : bed.getClass().getName());
                if (bed != null) {
                    var serverBed = sb.vanillaSensors().get("minecraft:nearest_bed");
                    Class<?> sSensor = org.domi.furnace.server.entity.ai.brain.Sensor.class;
                    var vb = (net.minecraft.world.entity.ai.sensing.NearestBedSensor) bed;
                    check(out, "bed sensor is bound", true, org.domi.furnace.compat.nms.NmsBoundCalls.bound(bed));
                    check(out, "scanRate", serverField(serverBed, sSensor, "scanRate"), org.domi.furnace.compat.nms.gen.FieldRedirects.get$Sensor$scanRate(vb));
                    check(out, "lastUpdate", serverField(serverBed, serverBed.getClass(), "lastUpdate"),
                            org.domi.furnace.compat.nms.gen.FieldRedirects.get$NearestBedSensor$lastUpdate(vb));
                    org.domi.furnace.compat.nms.gen.FieldRedirects.set$Sensor$timeToTick(vb, 5L);
                    check(out, "server timeToTick after write", 5L, serverField(serverBed, sSensor, "timeToTick"));
                    vb.tick(level, villager);
                    check(out, "server timeToTick after tick", 4L, serverField(serverBed, sSensor, "timeToTick"));
                    check(out, "timeToTick after tick", 4L, org.domi.furnace.compat.nms.gen.FieldRedirects.get$Sensor$timeToTick(vb));
                }
                // 기억 값 남은 틱
                MemoryModuleType<Integer> cd = mem("ITEM_PICKUP_COOLDOWN_TICKS");
                b.setMemoryWithExpiry(cd, 30, 100L);
                var ev = (net.minecraft.world.entity.ai.memory.ExpirableValue<?>) ((Map<Object, Optional<?>>) (Map) b.getMemories()).get(cd).orElseThrow();
                check(out, "ttl", 100L, ev.getTimeToLive());
                org.domi.furnace.compat.nms.gen.FieldRedirects.set$ExpirableValue$timeToLive(ev, 77L);
                var sv = sb.memoryValue(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.ITEM_PICKUP_COOLDOWN_TICKS);
                check(out, "server ttl after write", 77L, sv.getTimeToLive());
                ev.tick();
                check(out, "server ttl after tick", 76L, sv.getTimeToLive());
                var own = net.minecraft.world.entity.ai.memory.ExpirableValue.of("x", 5L);
                own.tick();
                check(out, "own ttl", 4L, org.domi.furnace.compat.nms.gen.FieldRedirects.get$ExpirableValue$timeToLive(own));
                check(out, "server ttl untouched", 76L, sv.getTimeToLive());
            } catch (Throwable t) {
                var w = new java.io.StringWriter();
                t.printStackTrace(new java.io.PrintWriter(w));
                out.add("bound brain fields threw: " + w);
            }
            return null;
        });
    }

    /** 플러그인이 넣는 행동(BehaviorControl 을 직접 구현한 것): 시작하면 멈추지 않고 틱을 센다. */
    static final class Counter implements net.minecraft.world.entity.ai.behavior.BehaviorControl<LivingEntity> {
        volatile boolean running;
        volatile int ticks;

        @Override
        public net.minecraft.world.entity.ai.behavior.Behavior.Status getStatus() {
            return running ? net.minecraft.world.entity.ai.behavior.Behavior.Status.RUNNING : net.minecraft.world.entity.ai.behavior.Behavior.Status.STOPPED;
        }

        @Override
        public boolean tryStart(ServerLevel level, LivingEntity e, long time) {
            running = true;
            return true;
        }

        @Override
        public void tickOrStop(ServerLevel level, LivingEntity e, long time) { ticks++; }

        @Override
        public void doStop(ServerLevel level, LivingEntity e, long time) { running = false; }

        @Override
        public String debugString() { return "Counter"; }
    }

    /** 행동·일정·저장·복사: 플러그인이 넣은 행동이 서버 두뇌에서 바닐라처럼 돈다(Paper 처럼 성공). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void behaviors(Mob villager, List<String> out) {
        Counter counter = new Counter();
        on(() -> {
            Brain b = villager.getBrain();
            b.setMemory(mem("ITEM_PICKUP_COOLDOWN_TICKS"), 50);
            try {
                // 바닐라 행동(Paper 몸통 복사로 사는 Behavior 하위 클래스): 기억 값을 틱마다 하나씩 줄인다
                Object countDown = Class.forName("net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks")
                        .getConstructor(MemoryModuleType.class).newInstance(mem("ITEM_PICKUP_COOLDOWN_TICKS"));
                b.addActivity(act("CORE"), com.google.common.collect.ImmutableList.of(com.mojang.datafixers.util.Pair.of(98, countDown), com.mojang.datafixers.util.Pair.of(99, counter)));
            } catch (ReflectiveOperationException e) {
                out.add("vanilla behavior could not be made: " + e);
            }
            return null;
        });
        server.tick(3);
        on(() -> {
            Brain b = villager.getBrain();
            check(out, "plugin behavior started", true, counter.running);
            if (counter.ticks < 2) out.add("plugin behavior ticked " + counter.ticks + " times in 3 server ticks");
            check(out, "running list has the plugin behavior", true, ((List<Object>) b.getRunningBehaviors()).contains(counter));
            Optional<Integer> left = b.getMemory(mem("ITEM_PICKUP_COOLDOWN_TICKS"));
            if (left.isEmpty() || left.get() >= 50) out.add("vanilla CountDownCooldownTicks did not count down: " + left);
            check(out, "server sees the count down", left.orElse(-1),
                    serverMob(villager).getBrain().getMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.ITEM_PICKUP_COOLDOWN_TICKS).orElse(-2));
            // 서버 행동도 NMS 대역으로 보인다
            boolean serverOne = false;
            for (Object o : (List<Object>) b.getRunningBehaviors()) if (o != counter && !o.getClass().getName().endsWith("CountDownCooldownTicks")) serverOne = true;
            check(out, "running list also shows server behaviors", true, serverOne);
            // 묶인 행동 보기(2026-12-16): 같은 이름 바닐라 행동 클래스 객체 — 상태·필드는 서버 행동, 플러그인이 만든 행동은 묶이지 않음
            List<Object> running = (List<Object>) b.getRunningBehaviors();
            int views = 0;
            for (Object o : running) {
                if (!org.domi.furnace.compat.nms.NmsBoundCalls.bound(o)) continue;
                views++;
                check(out, "bound view is a vanilla class " + o.getClass().getName(), true, o.getClass().getName().startsWith("net.minecraft.world.entity."));
                check(out, "same view object " + o.getClass().getSimpleName(), true, ((List<Object>) b.getRunningBehaviors()).contains(o));
                var ctl = (net.minecraft.world.entity.ai.behavior.BehaviorControl<?>) o;
                check(out, "bound view status " + o.getClass().getSimpleName(), net.minecraft.world.entity.ai.behavior.Behavior.Status.RUNNING, ctl.getStatus());
                if (ctl.debugString() == null) out.add("bound view debugString is null: " + o.getClass().getName());
                if (o instanceof net.minecraft.world.entity.ai.behavior.Behavior<?> beh) {
                    check(out, "status field via server " + o.getClass().getSimpleName(), net.minecraft.world.entity.ai.behavior.Behavior.Status.RUNNING,
                            org.domi.furnace.compat.nms.gen.FieldRedirects.get$Behavior$status(beh));
                    int min = org.domi.furnace.compat.nms.gen.FieldRedirects.get$Behavior$minDuration(beh);
                    if (min <= 0) out.add("bound view minDuration from the server should be positive: " + o.getClass().getName() + " " + min);
                }
            }
            if (views == 0) out.add("no running server behavior came back as a bound vanilla view: " + running);
            check(out, "plugin behavior is not bound", false, org.domi.furnace.compat.nms.NmsBoundCalls.bound(counter));
            for (Object o : running) {
                if (o.getClass().getName().endsWith("CountDownCooldownTicks") && !org.domi.furnace.compat.nms.NmsBoundCalls.bound(o)) {
                    check(out, "plugin-made vanilla behavior runs its own body", net.minecraft.world.entity.ai.behavior.Behavior.Status.RUNNING,
                            ((net.minecraft.world.entity.ai.behavior.BehaviorControl<?>) o).getStatus());
                }
            }
            // 일정: 바닐라 등록 일정은 그 상수, 플러그인 일정은 서버 일정에 같은 시각표로
            check(out, "villager schedule", constant(net.minecraft.world.entity.schedule.Schedule.class, "VILLAGER_DEFAULT"), b.getSchedule());
            var custom = new net.minecraft.world.entity.schedule.ScheduleBuilder(new net.minecraft.world.entity.schedule.Schedule())
                    .changeActivityAt(0, act("REST")).changeActivityAt(6000, act("WORK")).build();
            b.setSchedule(custom);
            check(out, "custom schedule comes back", custom, b.getSchedule());
            check(out, "server schedule at 100", org.domi.furnace.server.entity.ai.brain.Activity.REST, serverMob(villager).getBrain().getSchedule().getActivityAt(100));
            check(out, "server schedule at 7000", org.domi.furnace.server.entity.ai.brain.Activity.WORK, serverMob(villager).getBrain().getSchedule().getActivityAt(7000));
            b.setSchedule(constant(net.minecraft.world.entity.schedule.Schedule.class, "VILLAGER_DEFAULT"));
            check(out, "server schedule back", org.domi.furnace.server.entity.ai.brain.Schedule.VILLAGER_DEFAULT, serverMob(villager).getBrain().getSchedule());
            // 저장 꼴과 복사
            b.setMemory(mem("LAST_SLEPT"), 77L);
            Object saved = b.serializeStart(net.minecraft.nbt.NbtOps.INSTANCE).result().orElse(null);
            check(out, "serializeStart has memories", true, saved instanceof net.minecraft.nbt.CompoundTag t && t.getCompound("memories").contains("minecraft:last_slept"));
            // 서버 안쪽 값(길 PATH·다친 원인 HURT_BY)은 아직 NMS 값으로 못 옮긴다 — 이 순간 비워 두고 복사한다(같은 주인 스레드 호출이라 사이에 틱 없음)
            b.eraseMemory(mem("PATH"));
            b.eraseMemory(mem("HURT_BY"));
            Brain copy = b.copyWithoutBehaviors();
            check(out, "copy is not linked", false, copy instanceof NmsLinkedBrain);
            check(out, "copy keeps memories", Optional.of(77L), copy.getMemory(mem("LAST_SLEPT")));
            // removeAllBehaviors: 행동 목록을 비운다(바닐라: 돌던 행동을 멈추지 않는다)
            b.removeAllBehaviors();
            return null;
        });
        int before = counter.ticks;
        server.tick(2);
        if (counter.ticks != before) out.add("plugin behavior still ticked after removeAllBehaviors: " + before + " -> " + counter.ticks);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static List<String> probe(Mob villager, Mob pig, LivingEntity player) {
        List<String> out = new ArrayList<>();
        Brain<?> b = villager.getBrain();
        check(out, "villager brain is linked", true, b instanceof NmsLinkedBrain);
        check(out, "same brain object", true, b == villager.getBrain());
        var sv = serverMob(villager);
        var sb = sv.getBrain();
        // 등록 여부: 주민은 LAST_SLEPT 를 등록하고 피글린의 ADMIRING_ITEM 은 아니다
        check(out, "registered LAST_SLEPT", true, b.checkMemory(mem("LAST_SLEPT"), MemoryStatus.REGISTERED));
        check(out, "unregistered ADMIRING_ITEM", false, b.checkMemory(mem("ADMIRING_ITEM"), MemoryStatus.REGISTERED));
        check(out, "unregistered getMemoryInternal is null like vanilla", null, b.getMemoryInternal(mem("ADMIRING_ITEM")));
        try {
            b.getMemory(mem("ADMIRING_ITEM"));
            out.add("getMemory of an unregistered memory must throw like vanilla");
        } catch (IllegalStateException expected) {
            // 바닐라: "Unregistered memory fetched: …"
        }
        // 값 쓰기·읽기(긴 정수): NMS → 서버
        ((Brain) b).setMemory(mem("LAST_SLEPT"), 123L);
        check(out, "NMS read LAST_SLEPT", Optional.of(123L), b.getMemory(mem("LAST_SLEPT")));
        check(out, "server LAST_SLEPT", Optional.of(123L), sb.getMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.LAST_SLEPT));
        check(out, "isMemoryValue", true, ((Brain) b).isMemoryValue(mem("LAST_SLEPT"), 123L));
        b.eraseMemory(mem("LAST_SLEPT"));
        check(out, "erased", false, b.hasMemoryValue(mem("LAST_SLEPT")));
        check(out, "server erased", Optional.empty(), sb.getMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.LAST_SLEPT));
        // 만료: 서버 → NMS 남은 틱
        ((Brain) b).setMemoryWithExpiry(mem("GOLEM_DETECTED_RECENTLY"), true, 600L);
        check(out, "expiry", 600L, b.getTimeUntilExpiry(mem("GOLEM_DETECTED_RECENTLY")));
        check(out, "server expiry", 600L, sb.memoryValue(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.GOLEM_DETECTED_RECENTLY).getTimeToLive());
        // 엔티티 값: 같은 엔티티로 돌아온다
        ((Brain) b).setMemory(mem("INTERACTION_TARGET"), pig);
        Optional<LivingEntity> it = (Optional<LivingEntity>) (Optional) b.getMemory(mem("INTERACTION_TARGET"));
        check(out, "entity memory", pig.getUUID(), it.map(LivingEntity::getUUID).orElse(null));
        b.eraseMemory(mem("INTERACTION_TARGET"));
        // 활동: 서버 두뇌와 같은 뜻
        check(out, "core active", sb.isActive(org.domi.furnace.server.entity.ai.brain.Activity.CORE), b.isActive(act("CORE")));
        b.setActiveActivityIfPossible(act("PANIC"));
        check(out, "panic active (NMS)", true, b.isActive(act("PANIC")));
        check(out, "panic active (server)", true, sb.isActive(org.domi.furnace.server.entity.ai.brain.Activity.PANIC));
        check(out, "non-core activity", Optional.of(act("PANIC")), b.getActiveNonCoreActivity());
        b.useDefaultActivity();
        check(out, "panic gone after default", false, b.isActive(act("PANIC")));
        // 감지 판정 연결(서버 Sensor 와 같은 답)
        check(out, "Sensor.isEntityTargetable", org.domi.furnace.server.entity.ai.brain.Sensor.isEntityTargetable(sv, serverMob(pig)), Sensor.isEntityTargetable((net.minecraft.server.level.ServerLevel) villager.level(), villager, pig));
        check(out, "Sensor.isEntityAttackable", org.domi.furnace.server.entity.ai.brain.Sensor.isEntityAttackable(sv, serverMob(pig)), Sensor.isEntityAttackable((net.minecraft.server.level.ServerLevel) villager.level(), villager, pig));
        // 몹이 아닌 생물: 빈 두뇌(껍데기 몸통)
        Brain<?> pb = player.getBrain();
        check(out, "player brain is not linked", false, pb instanceof NmsLinkedBrain);
        check(out, "player brain empty", false, pb.checkMemory(mem("LAST_SLEPT"), MemoryStatus.REGISTERED));
        return out;
    }
}
