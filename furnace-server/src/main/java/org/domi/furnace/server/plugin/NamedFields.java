package org.domi.furnace.server.plugin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 필드 리다이렉트 {@code => bound}(2026-12-16)의 서버 쪽: 몹 길찾기·제어 같은 서버 객체의 바닐라와 같은 이름 원시형 인스턴스 필드를 읽고 쓴다.
 * key {@code "바닐라단순클래스이름#필드"} — 객체의 클래스 사슬에서 단순 이름이 그 이름인 클래스를 찾아 <b>그 클래스에 선언된</b> 필드만 본다
 * (하위 클래스가 같은 이름 필드를 가려도 섞이지 않는다). 쓰기는 바닐라 필드 대입처럼 값만 바꾼다. 스레드 규칙은 부르는 쪽(몹의 주인 스레드)이 지킨다.
 */
final class NamedFields {

    private record Slot(VarHandle handle, Class<?> type, Class<?> boxed, boolean writable) {}

    private static final ClassValue<ConcurrentHashMap<String, Slot>> SLOTS = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<String, Slot> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    private static final Slot NONE = new Slot(null, null, null, false);

    private NamedFields() {}

    static Object read(Object o, String key) { return slot(o.getClass(), key).handle.get(o); }

    static void write(Object o, String key, Object value) {
        Slot s = slot(o.getClass(), key);
        if (!s.writable) throw new IllegalArgumentException(key + " is final");
        if (value == null ? s.type.isPrimitive() : s.boxed != value.getClass()) throw new IllegalArgumentException(key + " takes " + s.type + ": " + value);
        s.handle.set(o, value);
    }

    /** 시험용: c(또는 그 위)에 key 의 원시형 인스턴스 필드가 있는가. */
    static boolean resolvable(Class<?> c, String key) { return find(c, key) != NONE; }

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
            for (Class<?> x = c; x != null && x != Object.class; x = x.getSuperclass()) {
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
