package org.domi.furnace.server.plugin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.block.entity.BlockEntity;

/**
 * 필드 리다이렉트의 {@code server} 대상(블록 엔티티): 호환 명세가 고른 바닐라 블록 엔티티 원시형 인스턴스 필드를 서버 블록 엔티티의 같은 이름 필드로 읽고 쓴다.
 * key {@code "바닐라단순클래스이름#필드"} — 서버 클래스 이름은 바닐라와 다를 수 있어(화로 셋 → FurnaceBlockEntity) 실제 객체의 클래스에서 위로 같은 이름 필드를 찾는다.
 * 원시형과 불변 UUID 만 잇는다. 쓰기는 바닐라 필드 대입처럼 값만 바꾼다(부수 효과 없음). 스레드 규칙은 부르는 쪽(호환 ChunkAccess — 그 칸의 주인 스레드)이 지킨다.
 */
public final class NamedBlockEntityFields {

    private record Slot(VarHandle handle, Class<?> type, Class<?> boxed, boolean writable) {}

    /** (서버 클래스, 필드 이름) → 자리. 없는 필드는 {@link #NONE}. */
    private static final ClassValue<ConcurrentHashMap<String, Slot>> SLOTS = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<String, Slot> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    private static final Slot NONE = new Slot(null, null, null, false);

    private NamedBlockEntityFields() {}

    /** 읽기(그 칸의 주인 스레드에서, 떨어진 것은 아무 스레드). */
    public static Object read(BlockEntity be, String key) { return slot(be, key).handle.get(be); }

    /** 쓰기. */
    public static void write(BlockEntity be, String key, Object value) {
        Slot s = slot(be, key);
        if (!s.writable) throw new IllegalArgumentException(key + " is final");
        if (value == null ? s.type.isPrimitive() : s.boxed != value.getClass()) throw new IllegalArgumentException(key + " takes " + s.type + ": " + value);
        s.handle.set(be, value);
    }

    /** 서버 클래스 c(또는 그 위)가 key 의 필드를 원시형·UUID 인스턴스 필드로 가지는가(명세 줄 검사 시험용). */
    public static boolean resolvable(Class<? extends BlockEntity> c, String key) { return find(c, field(key)) != NONE; }

    private static Slot slot(BlockEntity be, String key) {
        Slot s = find(be.getClass(), field(key));
        if (s == NONE) throw new IllegalArgumentException(be.getClass().getSimpleName() + " has no primitive or UUID field for " + key);
        return s;
    }

    private static String field(String key) {
        int h = key.indexOf('#');
        if (h <= 0 || h == key.length() - 1 || key.indexOf('.') >= 0) throw new IllegalArgumentException("bad field key: " + key);
        return key.substring(h + 1);
    }

    private static Slot find(Class<?> c, String name) {
        return SLOTS.get(c).computeIfAbsent(name, n -> {
            for (Class<?> k = c; k != null && BlockEntity.class.isAssignableFrom(k); k = k.getSuperclass()) {
                Field f;
                try {
                    f = k.getDeclaredField(n);
                } catch (NoSuchFieldException e) {
                    continue;
                }
                if (Modifier.isStatic(f.getModifiers()) || !(f.getType().isPrimitive() || f.getType() == java.util.UUID.class)) return NONE;
                try {
                    VarHandle vh = MethodHandles.privateLookupIn(k, MethodHandles.lookup()).unreflectVarHandle(f);
                    return new Slot(vh, f.getType(), java.lang.invoke.MethodType.methodType(f.getType()).wrap().returnType(), !Modifier.isFinal(f.getModifiers()));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            return NONE;
        });
    }
}
