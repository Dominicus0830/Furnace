package org.domi.furnace.server.plugin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.entity.Entity;

/**
 * 필드 리다이렉트의 {@code server} 대상: 호환 명세가 고른 바닐라 원시형 인스턴스 필드를 서버 엔티티 클래스의 같은 이름 필드로 읽고 쓴다.
 * key {@code "단순클래스이름#필드"} → {@code org.domi.furnace.server.entity.<단순클래스이름>} 이 선언한 같은 이름 원시형(또는 불변 UUID) 인스턴스 필드.
 * 엔티티를 가리키는 필드({@link org.domi.furnace.server.entity.Targetable} 형 — 예: {@code LivingEntity#lastHurtByMob})는 읽기만 되고, 그 엔티티의 UUID(없으면 null)를 돌려준다.
 * 쓰기는 바닐라 필드 대입처럼 값만 바꾼다(부수 효과 없음). 스레드 규칙은 부르는 쪽({@link ChunkInternalsImpl} 의 엔티티 편집 — 주인 스레드)이 지킨다.
 */
public final class NamedEntityFields {

    private static final String PKG = "org.domi.furnace.server.entity.";

    private record Slot(Class<?> owner, VarHandle handle, Class<?> type, Class<?> boxed, boolean writable) {}

    private static final ConcurrentHashMap<String, Slot> SLOTS = new ConcurrentHashMap<>();

    private NamedEntityFields() {}

    /** 읽기(주인 스레드에서). 시험도 쓴다. */
    public static Object read(Entity e, String key) {
        Slot s = slot(key);
        check(e, s, key);
        Object v = s.handle.get(e);
        return s.type == org.domi.furnace.server.entity.Targetable.class ? BrainValues.uuidOf(v) : v;
    }

    /** 쓰기(주인 스레드에서). 시험도 쓴다. */
    public static void write(Entity e, String key, Object value) {
        Slot s = slot(key);
        check(e, s, key);
        if (!s.writable) throw new IllegalArgumentException(key + " is final");
        if (value == null ? s.type.isPrimitive() : s.boxed != value.getClass()) {
            throw new IllegalArgumentException(key + " takes " + s.type + ": " + value);
        }
        s.handle.set(e, value);
    }

    /** key 가 서버 필드로 풀리는지(명세 줄 검사 시험용). 안 풀리면 IllegalArgumentException. */
    public static void resolvable(String key) { slot(key); }

    private static void check(Entity e, Slot s, String key) {
        if (!s.owner.isInstance(e)) throw new IllegalArgumentException(e.type().name() + " has no field " + key);
    }

    private static Slot slot(String key) {
        Slot s = SLOTS.get(key);
        if (s != null) return s;
        return SLOTS.computeIfAbsent(key, NamedEntityFields::resolve);
    }

    private static Slot resolve(String key) {
        int h = key.indexOf('#');
        if (h <= 0 || h == key.length() - 1 || key.indexOf('.') >= 0 || key.indexOf('$') >= 0) throw new IllegalArgumentException("bad field key: " + key);
        try {
            Class<?> c = Class.forName(PKG + key.substring(0, h), false, NamedEntityFields.class.getClassLoader());
            if (!Entity.class.isAssignableFrom(c)) throw new IllegalArgumentException("not a server entity class: " + key);
            Field f = c.getDeclaredField(key.substring(h + 1));
            boolean ref = f.getType() == org.domi.furnace.server.entity.Targetable.class;
            if (Modifier.isStatic(f.getModifiers()) || !(f.getType().isPrimitive() || f.getType() == java.util.UUID.class || ref)) throw new IllegalArgumentException("not a primitive, UUID or entity instance field: " + key);
            VarHandle vh = MethodHandles.privateLookupIn(c, MethodHandles.lookup()).unreflectVarHandle(f);
            return new Slot(c, vh, f.getType(), java.lang.invoke.MethodType.methodType(f.getType()).wrap().returnType(), !ref && !Modifier.isFinal(f.getModifiers()));
        } catch (ClassNotFoundException | NoSuchFieldException | IllegalAccessException x) {
            throw new IllegalArgumentException("no server field for " + key, x);
        }
    }
}
