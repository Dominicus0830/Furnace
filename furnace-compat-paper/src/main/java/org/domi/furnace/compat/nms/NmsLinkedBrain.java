package org.domi.furnace.compat.nms;

import com.google.common.collect.ImmutableList;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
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
import org.domi.furnace.api.internal.ChunkInternals.BehaviorEntry;
import org.domi.furnace.api.internal.ChunkInternals.BehaviorOp;
import org.domi.furnace.api.internal.ChunkInternals.BrainActivities;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.internal.ChunkInternals.BrainEdit;
import org.domi.furnace.api.internal.ChunkInternals.BrainSlot;
import org.domi.furnace.api.internal.ChunkInternals.BrainValue;
import org.domi.furnace.api.internal.ChunkInternals.ForeignBehavior;
import org.domi.furnace.api.internal.ChunkInternals.ScheduleChange;
import org.domi.furnace.api.internal.ChunkInternals.ScheduleValue;
import org.domi.furnace.api.internal.ChunkInternals.ServerBehavior;

/**
 * 월드에 있는 몹의 NMS 두뇌(바닐라 {@code LivingEntity.brain}, 2026-12-05): 기억·활동은 서버 몹 두뇌의 같은 이름 메서드로 간다(값은 중립 꼴로 오간다).
 * 껍데기 {@code Brain} 의 진짜 생성자로 빈 두뇌를 만든 뒤, 두뇌 상태를 읽고 쓰는 공개 멤버를 전부 덮는다 — 껍데기의 비공개 몸통은 덮은 멤버에서만 닿으므로
 * 빈 필드를 보지 않는다. 플러그인이 넣은 행동(바닐라 BehaviorControl)은 서버 두뇌가 바닐라 행동과 같은 자리·순서로 돌린다. 일정·직렬화도 서버 두뇌.
 * 스레드 규칙은 다른 엔티티 조작과 같다(주인 region 스레드).
 */
public final class NmsLinkedBrain extends Brain<LivingEntity> implements NmsBoundView {

    private final LivingEntity self;

    public NmsLinkedBrain(LivingEntity self) {
        super(List.of(), List.of(), ImmutableList.of(), () -> Brain.codec(List.of(), List.of()));
        this.self = self;
    }

    /** 몹이 아닌 생물·플레이어: 바닐라 {@code Brain.provider(빈 목록, 빈 목록)} 이 만드는 빈 두뇌(껍데기 몸통 그대로). */
    public static Brain<?> empty() {
        return new Brain<LivingEntity>(List.of(), List.of(), ImmutableList.of(), () -> Brain.codec(List.of(), List.of()));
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
            out.put(type, s == null || !s.present() ? Optional.empty() : Optional.of(memoryValue(s)));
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

    // ------------------------------------------------------------------ 행동·일정: 서버 두뇌가 돌린다

    /** 넣은 행동 객체마다 하나(같은 객체를 여러 활동에 넣으면 같은 행동 — 바닐라처럼 상태를 함께 쓴다). 주인 스레드에서만 만진다. */
    private final Map<net.minecraft.world.entity.ai.behavior.BehaviorControl<?>, Foreign> foreign = new IdentityHashMap<>();
    /** 서버 행동을 NMS 로 보이는 대역(getRunningBehaviors) — 같은 서버 행동은 같은 대역. */
    private final Map<Object, ServerSide> serverSide = new WeakHashMap<>();
    /** 플러그인이 마지막으로 넣은 바닐라 밖 일정(getSchedule 이 같은 일정이면 그 객체를 돌려준다). */
    private net.minecraft.world.entity.schedule.Schedule customSchedule;
    private List<ScheduleChange> customChanges;

    /** 플러그인 행동을 서버 두뇌 자리로: 서버가 두뇌 틱 안에서(주인 스레드) 바닐라 순서로 부른다. */
    private final class Foreign implements ForeignBehavior {
        final net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity> behavior;

        Foreign(net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity> behavior) { this.behavior = behavior; }

        @Override
        public boolean running() { return behavior.getStatus() == net.minecraft.world.entity.ai.behavior.Behavior.Status.RUNNING; }

        @Override
        public boolean tryStart(long gameTime) { return behavior.tryStart(level("BehaviorControl#tryStart"), self, gameTime); }

        @Override
        public void tickOrStop(long gameTime) { behavior.tickOrStop(level("BehaviorControl#tickOrStop"), self, gameTime); }

        @Override
        public void doStop(long gameTime) { behavior.doStop(level("BehaviorControl#doStop"), self, gameTime); }

        @Override
        public String debugString() { return behavior.debugString(); }
    }

    /** 서버가 돌리는 행동의 NMS 대역: 상태·시작·틱·멈춤은 서버 행동 그대로(받은 레벨·엔티티 대신 이 몹). */
    private final class ServerSide implements net.minecraft.world.entity.ai.behavior.BehaviorControl<LivingEntity> {
        final Object token;
        final String name;

        ServerSide(Object token, String name) {
            this.token = token;
            this.name = name;
        }

        private Object op(String what, BehaviorOp op, long time) { return edit(what, new BrainEdit.OnServerBehavior(token, op, time)); }

        @Override
        public net.minecraft.world.entity.ai.behavior.Behavior.Status getStatus() {
            return (Boolean) op("BehaviorControl#getStatus", BehaviorOp.STATUS, 0L)
                    ? net.minecraft.world.entity.ai.behavior.Behavior.Status.RUNNING : net.minecraft.world.entity.ai.behavior.Behavior.Status.STOPPED;
        }

        @Override
        public boolean tryStart(ServerLevel level, LivingEntity entity, long time) { return (Boolean) op("BehaviorControl#tryStart", BehaviorOp.TRY_START, time); }

        @Override
        public void tickOrStop(ServerLevel level, LivingEntity entity, long time) { op("BehaviorControl#tickOrStop", BehaviorOp.TICK_OR_STOP, time); }

        @Override
        public void doStop(ServerLevel level, LivingEntity entity, long time) { op("BehaviorControl#doStop", BehaviorOp.DO_STOP, time); }

        @Override
        public String debugString() { return name; }
    }

    /** 서버 행동의 바닐라 보기(2026-12-16): 같은 단순 이름 바닐라 행동 객체를 생성자 없이 만들어 묶는다(없으면 대역). 같은 서버 행동은 같은 객체. */
    private final Map<Object, Object> boundBehaviors = new WeakHashMap<>();

    @SuppressWarnings("unchecked")
    private net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity> serverBehavior(ServerBehavior sb) {
        Object v = boundBehaviors.get(sb.token());
        if (v == null) {
            Class<?> c = NmsBoundBehaviors.vanillaClass(sb.token().getClass());
            if (c == null) return serverSide.computeIfAbsent(sb.token(), t -> new ServerSide(t, sb.debugString()));
            v = NmsBoundBehaviors.allocate(c);
            NmsBoundCalls.bind(v, new BoundServerObject(sb.token()));
            boundBehaviors.put(sb.token(), v);
        }
        return (net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>) v;
    }

    /**
     * 이 두뇌가 준 서버 객체(행동·감지기·기억 값)의 묶인 보기 손잡이: 필드는 서버 객체의 같은 이름 필드, -> @bound 메서드는 서버 객체가 돌린다
     * (받은 레벨·엔티티 대신 이 몹).
     */
    private final class BoundServerObject implements NmsBoundView {
        /** 서버 객체(약하게 — 두뇌가 버린 것을 보기가 붙잡지 않는다). */
        private final java.lang.ref.WeakReference<Object> token;

        BoundServerObject(Object token) { this.token = new java.lang.ref.WeakReference<>(token); }

        private Object token() {
            Object t = token.get();
            if (t == null) throw new IllegalStateException("the server object is gone");
            return t;
        }

        @Override
        public boolean furnaceBound() { return true; }

        @Override
        public Object furnaceBoundField(String key) { return edit(key, new BrainEdit.GetServerField(token(), key)); }

        @Override
        public void furnaceSetBoundField(String key, Object value) { edit(key, new BrainEdit.SetServerField(token(), key, value)); }

        @Override
        public Object furnaceBoundCall(String key, Object[] args) {
            return switch (key.substring(key.indexOf('#') + 1)) {
                case "getStatus" -> (Boolean) edit(key, new BrainEdit.OnServerBehavior(token(), BehaviorOp.STATUS, 0L))
                        ? net.minecraft.world.entity.ai.behavior.Behavior.Status.RUNNING : net.minecraft.world.entity.ai.behavior.Behavior.Status.STOPPED;
                case "tryStart" -> edit(key, new BrainEdit.OnServerBehavior(token(), BehaviorOp.TRY_START, (Long) args[2]));
                case "tickOrStop" -> edit(key, new BrainEdit.OnServerBehavior(token(), BehaviorOp.TICK_OR_STOP, (Long) args[2]));
                case "doStop" -> edit(key, new BrainEdit.OnServerBehavior(token(), BehaviorOp.DO_STOP, (Long) args[2]));
                case "debugString" -> edit(key, new BrainEdit.OnServerBehavior(token(), BehaviorOp.DEBUG_STRING, 0L));
                case "tick" -> edit(key, new BrainEdit.TickServerSensor(token()));   // Sensor.tick(level, entity)
                default -> throw new UnsupportedOperationException(key);
            };
        }
    }

    // ------------------------------------------------------------------ 묶인 보기(2026-12-17): 두뇌 자신의 필드, 감지기 지도

    /** 몹에 붙은 뒤에만 묶인다 — 상위(껍데기 Brain) 생성자가 도는 동안은 자기 필드로 간다. */
    @Override
    public boolean furnaceBound() { return self != null; }

    /** 바닐라 sensors 칸: 서버 감지기마다 바닐라 SensorType.create() 로 만든 감지기를 묶어 둔 지도(같은 서버 감지기면 같은 객체). 그 밖은 서버 두뇌의 같은 이름 필드. */
    @Override
    public Object furnaceBoundField(String key) {
        if (key.equals("Brain#sensors")) return sensorsView();
        return edit(key, new BrainEdit.GetBrainField(key));
    }

    @Override
    public void furnaceSetBoundField(String key, Object value) { edit(key, new BrainEdit.SetBrainField(key, value)); }

    /** 서버 감지기 → 묶인 바닐라 감지기(서버 두뇌가 바뀌면 새 감지기만 새로 만든다). */
    private final Map<Object, net.minecraft.world.entity.ai.sensing.Sensor<?>> boundSensors = new WeakHashMap<>();
    private List<Object> sensorTokens = List.of();
    private Map<net.minecraft.world.entity.ai.sensing.SensorType<?>, net.minecraft.world.entity.ai.sensing.Sensor<?>> sensorsView;

    @SuppressWarnings("unchecked")
    private synchronized Map<net.minecraft.world.entity.ai.sensing.SensorType<?>, net.minecraft.world.entity.ai.sensing.Sensor<?>> sensorsView() {
        List<ChunkInternals.ServerSensor> list = (List<ChunkInternals.ServerSensor>) edit("Brain#sensors", new BrainEdit.Sensors());
        List<Object> tokens = new ArrayList<>(list.size());
        for (var ss : list) tokens.add(ss.token());
        if (sensorsView != null && sameObjects(tokens, sensorTokens)) return sensorsView;
        Map<net.minecraft.world.entity.ai.sensing.SensorType<?>, net.minecraft.world.entity.ai.sensing.Sensor<?>> out = new LinkedHashMap<>();
        for (var ss : list) {
            Object t = Names.constant(net.minecraft.world.entity.ai.sensing.SensorType.class, ss.type());
            if (!(t instanceof net.minecraft.world.entity.ai.sensing.SensorType<?> type)) continue;
            var view = boundSensors.get(ss.token());
            if (view == null) {
                // 바닐라 감지기 종류가 만드는 바로 그 클래스(바닐라 생성자 — 자기 칸은 생성자 값, 묶인 뒤 => bound 필드는 서버 값)
                view = type.create();
                NmsBoundCalls.bind(view, new BoundServerObject(ss.token()));
                boundSensors.put(ss.token(), view);
            }
            out.put(type, view);
        }
        sensorTokens = tokens;
        return sensorsView = out;
    }

    private static boolean sameObjects(List<Object> a, List<Object> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (a.get(i) != b.get(i)) return false;
        return true;
    }

    /** 기억 값 하나: 남은 틱(=> bound)은 서버 기억 값 객체에 묶는다 — 바닐라 getMemories 의 값처럼 tick·남은 틱 쓰기가 두뇌에 닿는다. */
    private ExpirableValue<?> memoryValue(BrainSlot s) {
        ExpirableValue<?> v = ExpirableValue.of(toNms("Brain#getMemories", s.value()), s.timeToLive());
        if (s.token() != null) NmsBoundCalls.bind(v, new BoundServerObject(s.token()));
        return v;
    }

    private Foreign foreign(net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity> b) {
        return foreign.computeIfAbsent(java.util.Objects.requireNonNull(b, "behavior"), k -> new Foreign(b));
    }

    /** 바닐라 addActivityAndRemoveMemoriesWhenStopped 와 같은 뜻으로 서버 두뇌에(다른 addActivity* 도 바닐라처럼 이리 모인다). */
    private void addActivity(String what, Activity activity,
            List<? extends com.mojang.datafixers.util.Pair<Integer, ? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> list,
            Set<com.mojang.datafixers.util.Pair<MemoryModuleType<?>, MemoryStatus>> requirements, Set<MemoryModuleType<?>> forgetOnStop) {
        List<BehaviorEntry> entries = new ArrayList<>(list.size());
        for (var p : list) entries.add(new BehaviorEntry(p.getFirst(), foreign(p.getSecond())));
        Map<String, String> cond = new LinkedHashMap<>();
        for (var p : requirements) cond.put(p.getFirst().toString(), p.getSecond().name());
        List<String> erase = new ArrayList<>();
        for (MemoryModuleType<?> m : forgetOnStop) erase.add(m.toString());
        edit(what, new BrainEdit.AddActivity(Names.key(activity), entries, cond, erase));
    }

    /** 바닐라 createPriorityPairs: begin 부터 하나씩 늘린 우선순위. */
    private static List<com.mojang.datafixers.util.Pair<Integer, net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> pairs(int begin,
            List<? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>> list) {
        List<com.mojang.datafixers.util.Pair<Integer, net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> out = new ArrayList<>();
        int i = begin;
        for (var b : list) out.add(com.mojang.datafixers.util.Pair.of(i++, b));
        return out;
    }

    @Override
    public void addActivity(Activity activity, int begin, ImmutableList<? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>> list) {
        addActivity("Brain#addActivity", activity, pairs(begin, list), Set.of(), Set.of());
    }

    @Override
    public void addActivity(Activity activity,
            ImmutableList<? extends com.mojang.datafixers.util.Pair<Integer, ? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> list) {
        addActivity("Brain#addActivity", activity, list, Set.of(), Set.of());
    }

    @Override
    public void addActivityAndRemoveMemoriesWhenStopped(Activity activity,
            ImmutableList<? extends com.mojang.datafixers.util.Pair<Integer, ? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> list,
            Set<com.mojang.datafixers.util.Pair<MemoryModuleType<?>, MemoryStatus>> requirements, Set<MemoryModuleType<?>> forgetOnStop) {
        addActivity("Brain#addActivityAndRemoveMemoriesWhenStopped", activity, list, requirements, forgetOnStop);
    }

    @Override
    public void addActivityAndRemoveMemoryWhenStopped(Activity activity, int begin,
            ImmutableList<? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>> list, MemoryModuleType<?> memory) {
        addActivity("Brain#addActivityAndRemoveMemoryWhenStopped", activity, pairs(begin, list),
                Set.of(com.mojang.datafixers.util.Pair.of(memory, MemoryStatus.VALUE_PRESENT)), Set.of(memory));
    }

    @Override
    public void addActivityWithConditions(Activity activity,
            ImmutableList<? extends com.mojang.datafixers.util.Pair<Integer, ? extends net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>>> list,
            Set<com.mojang.datafixers.util.Pair<MemoryModuleType<?>, MemoryStatus>> requirements) {
        addActivity("Brain#addActivityWithConditions", activity, list, requirements, Set.of());
    }

    /** 바닐라 tick(level, entity): 서버 두뇌를 한 번 더 돌린다(받은 레벨·엔티티 대신 이 몹의 것). */
    @Override
    public void tick(ServerLevel level, LivingEntity entity) { edit("Brain#tick", new BrainEdit.Tick()); }

    @Override
    public void stopAll(ServerLevel level, LivingEntity entity) { edit("Brain#stopAll", new BrainEdit.StopAll()); }

    @Override
    @SuppressWarnings("unchecked")
    public List<net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>> getRunningBehaviors() {
        List<net.minecraft.world.entity.ai.behavior.BehaviorControl<? super LivingEntity>> out = new ArrayList<>();
        for (Object o : (List<Object>) edit("Brain#getRunningBehaviors", new BrainEdit.RunningBehaviors())) {
            if (o instanceof Foreign f) out.add(f.behavior);
            else if (o instanceof ServerBehavior sb) out.add(serverBehavior(sb));
        }
        return out;
    }

    @Override
    public void removeAllBehaviors() { edit("Brain#removeAllBehaviors", new BrainEdit.RemoveAllBehaviors()); }

    @Override
    public net.minecraft.world.entity.schedule.Schedule getSchedule() {
        ScheduleValue v = (ScheduleValue) edit("Brain#getSchedule", new BrainEdit.GetSchedule());
        if (v.key() != null) return (net.minecraft.world.entity.schedule.Schedule) Names.constant(net.minecraft.world.entity.schedule.Schedule.class, v.key());
        if (customSchedule != null && v.changes().equals(customChanges)) return customSchedule;
        var b = new net.minecraft.world.entity.schedule.ScheduleBuilder(new net.minecraft.world.entity.schedule.Schedule());
        for (ScheduleChange c : v.changes()) b.changeActivityAt(c.tick(), Names.activity(c.activity()));
        return b.build();
    }

    /** 바닐라 등록 일정은 이름으로, 아니면 하루 24000 틱의 활동이 바뀌는 자리로(서버 일정의 getActivityAt 이 틱마다 같다). */
    @Override
    public void setSchedule(net.minecraft.world.entity.schedule.Schedule schedule) {
        String key = Names.constantKey(net.minecraft.world.entity.schedule.Schedule.class, schedule);
        if (key != null) {
            edit("Brain#setSchedule", new BrainEdit.SetSchedule(new ScheduleValue(key, null)));
            return;
        }
        List<ScheduleChange> changes = new ArrayList<>();
        Activity last = null;
        for (int t = 0; t < 24000; t++) {
            Activity a = schedule.getActivityAt(t);
            if (a != last) changes.add(new ScheduleChange(t, Names.key(a)));
            last = a;
        }
        edit("Brain#setSchedule", new BrainEdit.SetSchedule(new ScheduleValue(null, changes)));
        customSchedule = schedule;
        customChanges = List.copyOf(changes);
    }

    /**
     * 바닐라 copyWithoutBehaviors: 같은 기억·감지기 종류로 새 두뇌를 만들고 기억 값을 옮긴다(행동 없음). 새 두뇌는 몹에 붙지 않은 바닐라 두뇌다
     * (껍데기 Brain 몸통 — 바닐라처럼 따로 돈다).
     */
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Brain<LivingEntity> copyWithoutBehaviors() {
        Map<MemoryModuleType<?>, Optional<? extends ExpirableValue<?>>> mems = getMemories();
        List<net.minecraft.world.entity.ai.sensing.SensorType<? extends net.minecraft.world.entity.ai.sensing.Sensor<? super LivingEntity>>> sensors = new ArrayList<>();
        for (String k : (List<String>) edit("Brain#copyWithoutBehaviors", new BrainEdit.SensorNames())) {
            Object t = Names.constant(net.minecraft.world.entity.ai.sensing.SensorType.class, k);
            if (t != null) sensors.add((net.minecraft.world.entity.ai.sensing.SensorType) t);
        }
        List<MemoryModuleType<?>> types = List.copyOf(mems.keySet());
        Brain<LivingEntity> copy = new Brain<>(types, sensors, ImmutableList.of(), () -> Brain.codec(types, sensors));
        for (var e : mems.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            ExpirableValue<?> v = e.getValue().get();
            if (v.canExpire()) ((Brain) copy).setMemoryWithExpiry(e.getKey(), v.getValue(), v.getTimeToLive());
            else ((Brain) copy).setMemory(e.getKey(), v.getValue());
        }
        return copy;
    }

    /** 바닐라 serializeStart: 두뇌 코덱이 내는 꼴(기억 "memories")을 받은 ops 로 — 서버 두뇌 저장 NBT 를 바꿔 낸다. */
    @Override
    public <T> com.mojang.serialization.DataResult<T> serializeStart(com.mojang.serialization.DynamicOps<T> ops) {
        var saved = (org.domi.furnace.api.nbt.NbtCompound) edit("Brain#serializeStart", new BrainEdit.Save());
        return com.mojang.serialization.DataResult.success(net.minecraft.nbt.NbtOps.INSTANCE.convertTo(ops, net.minecraft.nbt.CompoundTag.fromFurnace(saved)));
    }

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

        /** 등록 이름(minecraft:a_b 또는 a_b) → 같은 이름의 바닐라 상수 필드(A_B). 없으면 null. */
        static Object constant(Class<?> type, String key) {
            String n = (key.startsWith("minecraft:") ? key.substring("minecraft:".length()) : key).toUpperCase(java.util.Locale.ROOT);
            try {
                Field f = type.getField(n);
                return Modifier.isStatic(f.getModifiers()) && f.getType() == type ? f.get(null) : null;
            } catch (NoSuchFieldException e) {
                return null;
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        /** 바닐라 상수 필드면 그 등록 이름(a_b), 아니면 null. */
        static String constantKey(Class<?> type, Object value) {
            for (Field f : type.getFields()) {
                if (!Modifier.isStatic(f.getModifiers()) || f.getType() != type) continue;
                try {
                    if (f.get(null) == value) return f.getName().toLowerCase(java.util.Locale.ROOT);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            return null;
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
