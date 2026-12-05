package org.domi.furnace.compat.nms;

import com.google.common.collect.ImmutableList;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.ExpirableValue;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.internal.ChunkInternals.ActivityOp;
import org.domi.furnace.api.internal.ChunkInternals.BrainActivities;
import org.domi.furnace.api.internal.ChunkInternals.BrainEdit;
import org.domi.furnace.api.internal.ChunkInternals.BrainSlot;
import org.domi.furnace.api.internal.ChunkInternals.BrainValue;

/**
 * 월드에 있는 몹의 NMS 두뇌(바닐라 {@code LivingEntity.brain}, 2026-12-05): 기억·활동은 서버 몹 두뇌의 같은 이름 메서드로 간다(값은 중립 꼴로 오간다).
 * 껍데기 {@code Brain} 의 진짜 생성자로 빈 두뇌를 만든 뒤, 두뇌 상태를 읽고 쓰는 공개 멤버를 전부 덮는다 — 껍데기의 비공개 몸통은 덮은 멤버에서만 닿으므로
 * 빈 필드를 보지 않는다. 행동 목록·일정·직렬화는 서버가 돌리므로 UnsupportedNmsCall. 스레드 규칙은 다른 엔티티 조작과 같다(주인 region 스레드).
 */
public final class NmsLinkedBrain extends Brain<LivingEntity> {

    private final LivingEntity self;

    public NmsLinkedBrain(LivingEntity self) {
        super(List.of(), List.of(), ImmutableList.of(), () -> { throw behaviors("Brain#serializeStart"); });
        this.self = self;
    }

    /** 몹이 아닌 생물·플레이어: 바닐라 {@code Brain.provider(빈 목록, 빈 목록)} 이 만드는 빈 두뇌(껍데기 몸통 그대로). */
    public static Brain<?> empty() {
        return new Brain<LivingEntity>(List.of(), List.of(), ImmutableList.of(), () -> Brain.codec(List.of(), List.of()));
    }

    private static UnsupportedNmsCall behaviors(String what) {
        return new UnsupportedNmsCall(what, "the server runs this mob's behaviors, schedule and saving - use the Furnace MobAi.brain() API to add behaviors");
    }

    private Object edit(String what, BrainEdit e) { return self.furnaceBrainEdit(what, e); }

    // ------------------------------------------------------------------ 기억

    private BrainSlot slot(String what, MemoryModuleType<?> type) { return (BrainSlot) edit(what, new BrainEdit.GetMemory(type.toString())); }

    @Override
    public boolean hasMemoryValue(MemoryModuleType<?> type) { return checkMemory(type, MemoryStatus.VALUE_PRESENT); }

    @Override
    public boolean checkMemory(MemoryModuleType<?> type, MemoryStatus status) {
        BrainSlot s = slot("Brain#checkMemory", type);
        if (s == null) return false;
        return status == MemoryStatus.REGISTERED || status == MemoryStatus.VALUE_PRESENT && s.present() || status == MemoryStatus.VALUE_ABSENT && !s.present();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <U> Optional<U> getMemory(MemoryModuleType<U> type) {
        BrainSlot s = slot("Brain#getMemory", type);
        if (s == null) throw new IllegalStateException("Unregistered memory fetched: " + type);
        return s.present() ? Optional.ofNullable((U) toNms("Brain#getMemory", s.value())) : Optional.empty();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <U> Optional<U> getMemoryInternal(MemoryModuleType<U> type) {
        BrainSlot s = slot("Brain#getMemoryInternal", type);
        if (s == null) return null;
        return s.present() ? Optional.ofNullable((U) toNms("Brain#getMemoryInternal", s.value())) : Optional.empty();
    }

    @Override
    public <U> void setMemory(MemoryModuleType<U> type, U value) { setMemory(type, Optional.ofNullable(value)); }

    @Override
    public <U> void setMemory(MemoryModuleType<U> type, Optional<? extends U> value) {
        put("Brain#setMemory", type, value.orElse(null), Long.MAX_VALUE);
    }

    @Override
    public <U> void setMemoryWithExpiry(MemoryModuleType<U> type, U value, long ttl) {
        put("Brain#setMemoryWithExpiry", type, value, ttl);
    }

    @Override
    public <U> void eraseMemory(MemoryModuleType<U> type) { setMemory(type, Optional.empty()); }

    private void put(String what, MemoryModuleType<?> type, Object value, long ttl) {
        // 바닐라 setMemoryInternal: 빈 모음은 지우기와 같다(등록 확인은 서버가 한다)
        Object v = value instanceof Collection<?> c && c.isEmpty() ? null : toNeutral(what, value);
        edit(what, new BrainEdit.SetMemory(type.toString(), v, ttl));
    }

    @Override
    public <U> long getTimeUntilExpiry(MemoryModuleType<U> type) {
        BrainSlot s = slot("Brain#getTimeUntilExpiry", type);
        if (s == null) throw new NullPointerException();   // 바닐라: 등록 안 된 기억의 Optional 이 null
        return s.present() ? s.timeToLive() : 0L;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<MemoryModuleType<?>, Optional<? extends ExpirableValue<?>>> getMemories() {
        Map<MemoryModuleType<?>, Optional<? extends ExpirableValue<?>>> out = new LinkedHashMap<>();
        for (String name : (List<String>) edit("Brain#getMemories", new BrainEdit.MemoryNames())) {
            MemoryModuleType<?> type = Names.memory(name);
            if (type == null) continue;   // 이 판 NMS 에 없는 기억(서버 안쪽 이름)
            BrainSlot s = slot("Brain#getMemories", type);
            out.put(type, s == null || !s.present() ? Optional.empty() : Optional.of(ExpirableValue.of(toNms("Brain#getMemories", s.value()), s.timeToLive())));
        }
        return out;
    }

    @Override
    public void clearMemories() { edit("Brain#clearMemories", new BrainEdit.ClearMemories()); }

    // ------------------------------------------------------------------ 활동

    private BrainActivities activities(String what) { return (BrainActivities) edit(what, new BrainEdit.GetActivities()); }

    private void activity(String what, ActivityOp op, List<String> acts, long day, long game) { edit(what, new BrainEdit.SetActivity(op, acts, day, game)); }

    @Override
    public boolean isActive(Activity activity) { return activities("Brain#isActive").active().contains(Names.key(activity)); }

    @Override
    public Set<Activity> getActiveActivities() {
        Set<Activity> out = new LinkedHashSet<>();
        for (String k : activities("Brain#getActiveActivities").active()) out.add(Names.activity(k));
        return out;
    }

    @Override
    public Optional<Activity> getActiveNonCoreActivity() {
        BrainActivities a = activities("Brain#getActiveNonCoreActivity");
        for (String k : a.active()) if (!a.core().contains(k)) return Optional.of(Names.activity(k));
        return Optional.empty();
    }

    @Override
    public void setActiveActivityIfPossible(Activity activity) {
        activity("Brain#setActiveActivityIfPossible", ActivityOp.IF_POSSIBLE, List.of(Names.key(activity)), 0, 0);
    }

    @Override
    public void setActiveActivityToFirstValid(List<Activity> list) {
        List<String> keys = new ArrayList<>(list.size());
        for (Activity a : list) keys.add(Names.key(a));
        activity("Brain#setActiveActivityToFirstValid", ActivityOp.FIRST_VALID, keys, 0, 0);
    }

    @Override
    public void useDefaultActivity() { activity("Brain#useDefaultActivity", ActivityOp.USE_DEFAULT, List.of(), 0, 0); }

    @Override
    public void setDefaultActivity(Activity activity) {
        activity("Brain#setDefaultActivity", ActivityOp.SET_DEFAULT, List.of(Names.key(activity)), 0, 0);
    }

    @Override
    public void setCoreActivities(Set<Activity> set) {
        List<String> keys = new ArrayList<>(set.size());
        for (Activity a : set) keys.add(Names.key(a));
        activity("Brain#setCoreActivities", ActivityOp.SET_CORE, keys, 0, 0);
    }

    @Override
    public void updateActivityFromSchedule(long dayTime, long gameTime) {
        activity("Brain#updateActivityFromSchedule", ActivityOp.FROM_SCHEDULE, List.of(), dayTime, gameTime);
    }

    // ------------------------------------------------------------------ 서버가 돌리는 것

    @Override
    public net.minecraft.world.entity.schedule.Schedule getSchedule() { throw behaviors("Brain#getSchedule"); }

    @Override
    public void setSchedule(net.minecraft.world.entity.schedule.Schedule schedule) { throw behaviors("Brain#setSchedule"); }

    @Override
    public void addActivity(Activity activity, int begin, ImmutableList<? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>> list) {
        throw behaviors("Brain#addActivity");
    }

    @Override
    public void addActivity(Activity activity,
            ImmutableList<? extends com.mojang.datafixers.util.Pair<Integer, ? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> list) {
        throw behaviors("Brain#addActivity");
    }

    @Override
    public void addActivityAndRemoveMemoriesWhenStopped(Activity activity,
            ImmutableList<? extends com.mojang.datafixers.util.Pair<Integer, ? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> list,
            Set<com.mojang.datafixers.util.Pair<MemoryModuleType<?>, MemoryStatus>> requirements, Set<MemoryModuleType<?>> forgetOnStop) {
        throw behaviors("Brain#addActivityAndRemoveMemoriesWhenStopped");
    }

    @Override
    public void addActivityAndRemoveMemoryWhenStopped(Activity activity, int begin,
            ImmutableList<? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>> list, MemoryModuleType<?> memory) {
        throw behaviors("Brain#addActivityAndRemoveMemoryWhenStopped");
    }

    @Override
    public void addActivityWithConditions(Activity activity,
            ImmutableList<? extends com.mojang.datafixers.util.Pair<Integer, ? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> list,
            Set<com.mojang.datafixers.util.Pair<MemoryModuleType<?>, MemoryStatus>> requirements) {
        throw behaviors("Brain#addActivityWithConditions");
    }

    @Override
    public void tick(ServerLevel level, LivingEntity entity) { throw behaviors("Brain#tick"); }

    @Override
    public void stopAll(ServerLevel level, LivingEntity entity) { throw behaviors("Brain#stopAll"); }

    @Override
    public List<net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>> getRunningBehaviors() { throw behaviors("Brain#getRunningBehaviors"); }

    @Override
    public void removeAllBehaviors() { throw behaviors("Brain#removeAllBehaviors"); }

    @Override
    public Brain<LivingEntity> copyWithoutBehaviors() { throw behaviors("Brain#copyWithoutBehaviors"); }

    @Override
    public <T> com.mojang.serialization.DataResult<T> serializeStart(com.mojang.serialization.DynamicOps<T> ops) { throw behaviors("Brain#serializeStart"); }

    // ------------------------------------------------------------------ 값 ↔ 중립 꼴

    private ServerLevel level(String what) {
        if (!(self.level() instanceof ServerLevel l)) throw new UnsupportedNmsCall(what, "the mob is not in a server level");
        return l;
    }

    private Entity entity(String what, UUID id) {
        Entity e = level(what).getEntity(id);
        if (e == null) throw new UnsupportedNmsCall(what, "the remembered entity " + id + " is no longer in this level");
        return e;
    }

    private List<LivingEntity> living(String what, List<UUID> ids) {
        List<LivingEntity> out = new ArrayList<>(ids.size());
        for (UUID id : ids) {
            if (!(entity(what, id) instanceof LivingEntity le)) throw new UnsupportedNmsCall(what, "the remembered entity " + id + " is not a living entity");
            out.add(le);
        }
        return out;
    }

    /** 서버에서 온 중립 값 → 바닐라 값. */
    Object toNms(String what, Object v) {
        return switch (v) {
            case null -> null;
            case BrainValue.Flag f -> net.minecraft.util.Unit.INSTANCE;
            case BrainValue.Opaque o -> throw new UnsupportedNmsCall(what, "this memory holds a server-internal value (" + o.kind() + ") that is not exposed to plugins");
            case BrainValue.EntityRef r -> entity(what, r.id());
            case BrainValue.Entities es when es.visible() == null -> {
                List<Entity> out = new ArrayList<>(es.nearby().size());
                for (UUID id : es.nearby()) out.add(entity(what, id));
                yield out;
            }
            case BrainValue.Entities es -> {
                List<LivingEntity> nearby = living(what, es.nearby());
                Map<UUID, LivingEntity> byId = new HashMap<>();
                for (LivingEntity le : nearby) byId.put(le.getUUID(), le);
                Set<LivingEntity> visible = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                for (UUID id : es.visible()) {
                    LivingEntity le = byId.get(id);
                    if (le != null) visible.add(le);
                }
                yield NearestVisibleLivingEntities.furnaceOf(nearby, visible);
            }
            case BrainValue.Pos p -> new BlockPos(p.x(), p.y(), p.z());
            case BrainValue.GlobalPos g -> globalPos(g);
            case BrainValue.GlobalPositions gs -> {
                Collection<GlobalPos> out = gs.set() ? new LinkedHashSet<>() : new ArrayList<>();
                for (BrainValue.GlobalPos g : gs.positions()) out.add(globalPos(g));
                yield out;
            }
            case BrainValue.Tracker t -> tracker(what, t);
            case BrainValue.Walk w -> new WalkTarget(tracker(what, w.target()), w.speed(), w.closeEnough());
            case List<?> l -> new ArrayList<>(l);   // List<UUID>
            default -> v;   // Boolean·Integer·Long·UUID
        };
    }

    private static GlobalPos globalPos(BrainValue.GlobalPos g) {
        return GlobalPos.fromFurnace(new org.domi.furnace.api.world.GlobalPos(g.dimension(), new org.domi.furnace.api.world.BlockPos(g.x(), g.y(), g.z())));
    }

    private PositionTracker tracker(String what, BrainValue.Tracker t) {
        if (t.entity() == null) return new BlockPosTracker(new Vec3(t.x(), t.y(), t.z()));
        return new EntityTracker(entity(what, t.entity()), t.eyes());
    }

    /** 바닐라 값 → 서버로 보낼 중립 값. 옮길 수 없는 서버 안쪽 값이면 UnsupportedNmsCall. */
    static Object toNeutral(String what, Object v) {
        return switch (v) {
            case null -> null;
            case net.minecraft.util.Unit u -> new BrainValue.Flag();
            case Boolean b -> b;
            case Integer i -> i;
            case Long l -> l;
            case UUID u -> u;
            case Entity e -> new BrainValue.EntityRef(e.getUUID());
            case BlockPos p -> new BrainValue.Pos(p.getX(), p.getY(), p.getZ());
            case GlobalPos g -> globalPos(g);
            case WalkTarget w -> new BrainValue.Walk(tracker(what, w.getTarget()), w.getSpeedModifier(), w.getCloseEnoughDist());
            case PositionTracker t -> tracker(what, t);
            case NearestVisibleLivingEntities n -> {
                List<UUID> nearby = new ArrayList<>(), visible = new ArrayList<>();
                for (LivingEntity le : n.furnaceNearby()) nearby.add(le.getUUID());
                for (LivingEntity le : n.findAll(x -> true)) visible.add(le.getUUID());
                yield new BrainValue.Entities(nearby, visible);
            }
            case Collection<?> c -> collection(what, c);
            default -> throw new UnsupportedNmsCall(what, "a " + v.getClass().getName() + " memory value is server-internal and cannot be written from a plugin");
        };
    }

    private static Object collection(String what, Collection<?> c) {
        Object first = c.iterator().next();
        if (first instanceof UUID) {
            List<UUID> out = new ArrayList<>(c.size());
            for (Object o : c) out.add((UUID) o);
            return out;
        }
        if (first instanceof Entity) {
            List<UUID> out = new ArrayList<>(c.size());
            for (Object o : c) out.add(((Entity) o).getUUID());
            return new BrainValue.Entities(out, null);
        }
        if (first instanceof GlobalPos) {
            List<BrainValue.GlobalPos> out = new ArrayList<>(c.size());
            for (Object o : c) out.add(globalPos((GlobalPos) o));
            return new BrainValue.GlobalPositions(out, c instanceof Set);
        }
        throw new UnsupportedNmsCall(what, "a collection of " + first.getClass().getName() + " is a server-internal memory value");
    }

    private static BrainValue.GlobalPos globalPos(GlobalPos g) {
        return new BrainValue.GlobalPos(g.dimension().location().toString(), g.pos().getX(), g.pos().getY(), g.pos().getZ());
    }

    private static BrainValue.Tracker tracker(String what, PositionTracker t) {
        Vec3 at = t.currentPosition();
        if (t instanceof EntityTracker e) return new BrainValue.Tracker(e.getEntity().getUUID(), Names.eyes(e), at.x, at.y, at.z);
        if (t instanceof BlockPosTracker) return new BrainValue.Tracker(null, false, at.x, at.y, at.z);
        throw new UnsupportedNmsCall(what, "a " + t.getClass().getName() + " position tracker cannot be written from a plugin");
    }

    /** 이름표: 기억·활동의 레지스트리 이름 ↔ NMS 상수(바닐라 상수 필드에서 한 번 모은다), EntityTracker 의 눈높이 표시. */
    static final class Names {
        private Names() {}

        private static volatile Map<String, MemoryModuleType<?>> memories;
        private static volatile Map<String, Activity> activities;
        private static volatile VarHandle eyes;

        static MemoryModuleType<?> memory(String key) {
            Map<String, MemoryModuleType<?>> m = memories;
            if (m == null) {
                Map<String, MemoryModuleType<?>> out = new HashMap<>();
                for (Object o : constants(MemoryModuleType.class)) out.put(o.toString(), (MemoryModuleType<?>) o);
                memories = m = Map.copyOf(out);
            }
            return m.get(key);
        }

        static String key(Activity a) { return "minecraft:" + a.getName(); }

        static Activity activity(String key) {
            Map<String, Activity> m = activities;
            if (m == null) {
                Map<String, Activity> out = new HashMap<>();
                for (Object o : constants(Activity.class)) out.put(key((Activity) o), (Activity) o);
                activities = m = Map.copyOf(out);
            }
            Activity a = m.get(key);
            if (a == null) throw new UnsupportedNmsCall("Brain#getActiveActivities", "the activity " + key + " is not a vanilla activity");
            return a;
        }

        private static List<Object> constants(Class<?> type) {
            List<Object> out = new ArrayList<>();
            for (Field f : type.getFields()) {
                if (!Modifier.isStatic(f.getModifiers()) || f.getType() != type) continue;
                try {
                    Object v = f.get(null);
                    if (v != null) out.add(v);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            return out;
        }

        static boolean eyes(EntityTracker t) {
            VarHandle h = eyes;
            if (h == null) {
                try {
                    eyes = h = MethodHandles.privateLookupIn(EntityTracker.class, MethodHandles.lookup()).findVarHandle(EntityTracker.class, "trackEyeHeight", boolean.class);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("EntityTracker.trackEyeHeight", e);
                }
            }
            return (boolean) h.get(t);
        }
    }
}
