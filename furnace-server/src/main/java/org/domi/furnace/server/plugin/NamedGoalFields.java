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
 * (하위 클래스가 같은 이름 필드를 가려도 바닐라 선언 클래스의 것을 가리킨다). 쓰기는 바닐라 필드 대입처럼 값만 바꾼다(부수 효과 없음).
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
        int h = key.indexOf('#');
        if (h <= 0 || h == key.length() - 1 || key.indexOf('.') >= 0) throw new IllegalArgumentException("bad field key: " + key);
        String cls = key.substring(0, h);
        String name = key.substring(h + 1);
        return SLOTS.get(c).computeIfAbsent(key, k -> {
            for (Class<?> x = c; x != null && Goal.class.isAssignableFrom(x); x = x.getSuperclass()) {
                if (!x.getSimpleName().equals(cls)) continue;
                Field f;
                try {
                    f = x.getDeclaredField(name);
                } catch (NoSuchFieldException e) {
                    return NONE;
                }
                if (Modifier.isStatic(f.getModifiers()) || !f.getType().isPrimitive()) return NONE;
                try {
                    VarHandle vh = MethodHandles.privateLookupIn(x, MethodHandles.lookup()).unreflectVarHandle(f);
                    return new Slot(vh, f.getType(), MethodType.methodType(f.getType()).wrap().returnType(), !Modifier.isFinal(f.getModifiers()));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            return NONE;
        });
    }
}
