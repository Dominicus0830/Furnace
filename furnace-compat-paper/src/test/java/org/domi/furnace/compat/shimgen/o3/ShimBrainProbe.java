package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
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

    static Object constant(Class<?> c, String name) {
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
            Mob villager = (Mob) EntityType.VILLAGER.create(level);
            Mob pig = (Mob) EntityType.PIG.create(level);
            villager.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
            pig.setPos(new Vec3(at.x() + 2.5, at.y(), at.z() + 0.5));
            on(() -> level.addFreshEntity(villager, SpawnReason.CUSTOM) && level.addFreshEntity(pig, SpawnReason.CUSTOM));
            server.tick(2);
            return on(() -> probe(villager, pig, (LivingEntity) ((CraftEntity) Compat.player(tp.player())).getHandle()));
        } finally {
            server.close();
            server = null;
        }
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
        check(out, "Sensor.isEntityTargetable", org.domi.furnace.server.entity.ai.brain.Sensor.isEntityTargetable(sv, serverMob(pig)), Sensor.isEntityTargetable(villager, pig));
        check(out, "Sensor.isEntityAttackable", org.domi.furnace.server.entity.ai.brain.Sensor.isEntityAttackable(sv, serverMob(pig)), Sensor.isEntityAttackable(villager, pig));
        // 몹이 아닌 생물: 빈 두뇌(껍데기 몸통)
        Brain<?> pb = player.getBrain();
        check(out, "player brain is not linked", false, pb instanceof NmsLinkedBrain);
        check(out, "player brain empty", false, pb.checkMemory(mem("LAST_SLEPT"), MemoryStatus.REGISTERED));
        return out;
    }
}
