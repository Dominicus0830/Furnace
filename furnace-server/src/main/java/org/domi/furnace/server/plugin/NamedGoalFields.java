package org.domi.furnace.server.plugin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.entity.ai.Goal;

/**
 * 필드 리다이렉트의 {@code goal} 대상: 호환 명세가 고른 바닐라 몹 목표 클래스의 원시형 인스턴스 필드를 서버 목표의 같은 이름 필드로 읽고 쓴다.
 * key {@code "바닐라단순클래스이름#필드"} — 실제 객체의 클래스 사슬에서 단순 이름이 그 이름인 서버 클래스를 찾아 <b>그 클래스에 선언된</b> 필드만 본다
 * (하위 클래스가 같은 이름 필드를 가려도 바닐라 선언 클래스의 것을 가리킨다). 객체 필드는 엔티티와 위치만 {@link #readObject} 로 읽는다. 쓰기는 바닐라 필드 대입처럼 값만 바꾼다(부수 효과 없음).
 * 스레드 규칙은 부르는 쪽(MobGoalsImpl — 몹의 주인 스레드)이 지킨다.
 */
public final class NamedGoalFields {

    private record Slot(VarHandle handle, Class<?> type, Class<?> boxed, boolean writable) {}

    /** (서버 목표 클래스, 키) → 자리. 없는 필드는 {@link #NONE}. */
    private static final ClassValue<ConcurrentHashMap<String, Slot>> SLOTS = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<String, Slot> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    private static final Slot NONE = new Slot(null, null, null, false);

    private NamedGoalFields() {}

    /** 읽기(몹의 주인 스레드에서). */
    public static Object read(Goal goal, String key) { return slot(goal.getClass(), key).handle.get(goal); }

    /**
     * 객체 필드 읽기(명세 {@code goal-own}, 2026-12-22): 값이 엔티티면 그 서버 엔티티, {@link org.domi.furnace.server.block.Pos} 면 그 값, 비었으면 null.
     * 원시형이면 {@link #read} 와 같다. 같은 이름의 필드가 없거나 값이 그 밖의 서버 전용 형이면 IllegalArgumentException — 빈 값으로 답하지 않는다.
     */
    public static Object readObject(Goal goal, String key) {
        Slot s = find(goal.getClass(), key);
        if (s != NONE) return s.handle.get(goal);
        VarHandle h = objectHandle(goal.getClass(), key);
        if (h == null) throw new IllegalArgumentException(goal.getClass().getSimpleName() + " has no instance field for " + key);
        Object v = h.get(goal);
        if (v == null || v instanceof org.domi.furnace.server.entity.Entity || v instanceof org.domi.furnace.server.block.Pos) return v;
        if (v instanceof java.util.List<?> l && l.stream().allMatch(org.domi.furnace.server.block.Pos.class::isInstance)) return v;   // 위치 목록(벌의 못 가는 벌집)
        throw new IllegalArgumentException(key + " holds a server value that has no vanilla counterpart: " + v.getClass().getSimpleName());
    }

    private static final ClassValue<ConcurrentHashMap<String, java.util.Optional<VarHandle>>> OBJECTS = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<String, java.util.Optional<VarHandle>> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    private static VarHandle objectHandle(Class<?> c, String key) {
        return OBJECTS.get(c).computeIfAbsent(key, k -> {
            Field f = field(c, k);
            if (f == null || Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) return java.util.Optional.empty();
            return java.util.Optional.of(handle(f));
        }).orElse(null);
    }

    /** 쓰기. */
    public static void write(Goal goal, String key, Object value) {
        Slot s = slot(goal.getClass(), key);
        if (!s.writable) throw new IllegalArgumentException(key + " is final");
        if (value == null ? s.type.isPrimitive() : s.boxed != value.getClass()) throw new IllegalArgumentException(key + " takes " + s.type + ": " + value);
        s.handle.set(goal, value);
    }

    /** 서버 목표 클래스 c(또는 그 위)에 key 의 필드가 원시형 인스턴스 필드로 있는가(명세 줄 검사 시험용). */
    public static boolean resolvable(Class<? extends Goal> c, String key) { return find(c, key) != NONE; }

    private static Slot slot(Class<?> c, String key) {
        Slot s = find(c, key);
        if (s == NONE) throw new IllegalArgumentException(c.getSimpleName() + " has no primitive instance field for " + key);
        return s;
    }

    private static Slot find(Class<?> c, String key) {
        return SLOTS.get(c).computeIfAbsent(key, k -> {
            Field f = field(c, k);
            if (f == null || Modifier.isStatic(f.getModifiers()) || !f.getType().isPrimitive()) return NONE;
            return new Slot(handle(f), f.getType(), MethodType.methodType(f.getType()).wrap().returnType(), !Modifier.isFinal(f.getModifiers()));
        });
    }

    /** key 의 클래스 이름인 서버 목표 클래스가 선언한 필드(없으면 null). */
    private static Field field(Class<?> c, String key) {
        int h = key.indexOf('#');
        if (h <= 0 || h == key.length() - 1 || key.indexOf('.') >= 0) throw new IllegalArgumentException("bad field key: " + key);
        String cls = key.substring(0, h);
        for (Class<?> x = c; x != null && Goal.class.isAssignableFrom(x); x = x.getSuperclass()) {
            // 몹 안쪽 목표("Bee$BeePollinateGoal")는 바깥 이름까지, 그 밖은 단순 이름
            if (!(cls.indexOf('$') < 0 ? x.getSimpleName() : GoalClasses.exactName(x)).equals(cls)) continue;
            try {
                return x.getDeclaredField(key.substring(h + 1));
            } catch (NoSuchFieldException e) {
                return null;
            }
        }
        return null;
    }

    private static VarHandle handle(Field f) {
        try {
            return MethodHandles.privateLookupIn(f.getDeclaringClass(), MethodHandles.lookup()).unreflectVarHandle(f);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
