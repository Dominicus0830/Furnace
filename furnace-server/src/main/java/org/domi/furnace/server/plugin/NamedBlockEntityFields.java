package org.domi.furnace.server.plugin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.block.entity.BlockEntity;

/**
 * 필드 리다이렉트의 {@code server} 대상(블록 엔티티): 호환 명세가 고른 바닐라 블록 엔티티 원시형 인스턴스 필드를 서버 블록 엔티티의 같은 이름 필드로 읽고 쓴다.
 * 손 대상(구조 블록 등, 2026-12-19)은 원시형 밖의 값도 읽는다: 문자열, 정수 배열(사본으로 오간다), 서버 {@code ResourceId}(문자열로, 비었으면 null), 열거형(상수 이름 문자열로),
 * 표지판 면 {@code SignText}(저장 꼴 API NBT 로 — 바닐라 SignText 코덱과 같은 키, 2026-12-20).
 * key {@code "바닐라단순클래스이름#필드"} — 서버 클래스 이름은 바닐라와 다를 수 있어(화로 셋 → FurnaceBlockEntity) 실제 객체의 클래스에서 위로 같은 이름 필드를 찾는다.
 * 원시형과 불변 UUID 만 잇는다. 쓰기는 바닐라 필드 대입처럼 값만 바꾼다(부수 효과 없음). 스레드 규칙은 부르는 쪽(호환 ChunkAccess — 그 칸의 주인 스레드)이 지킨다.
 */
public final class NamedBlockEntityFields {

    private record Slot(VarHandle handle, Class<?> type, Class<?> boxed, boolean writable) {}

    private static boolean plain(Class<?> t) { return t.isPrimitive() || t == java.util.UUID.class || t == String.class || t == int[].class; }

    private static boolean converted(Class<?> t) {
        return t == org.domi.furnace.server.data.ResourceId.class || t.isEnum() || t == org.domi.furnace.server.block.entity.SignText.class;
    }

    /** (서버 클래스, 필드 이름) → 자리. 없는 필드는 {@link #NONE}. */
    private static final ClassValue<ConcurrentHashMap<String, Slot>> SLOTS = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<String, Slot> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    private static final Slot NONE = new Slot(null, null, null, false);

    private NamedBlockEntityFields() {}

    /**
     * 블록 엔티티가 품은 바닐라 객체의 필드(2026-12-20): key 가 {@code TrialSpawner#…} 면 시련 스포너 블록 엔티티의 TrialSpawner 객체에서
     * 같은 이름 필드를 읽고 쓴다({@link NamedFields} — 그 클래스에 선언된 원시형·열거형 필드). 아니면 null.
     */
    private static Object inner(BlockEntity be, String key) {
        if (key.startsWith("TrialSpawner#") && be instanceof org.domi.furnace.server.block.entity.TrialSpawnerBlockEntity t) return t.trialSpawner();
        return null;
    }

    /** 시련 스포너 설정 칸(저장 꼴 API NBT 로 오간다 — 서버 TrialSpawnerConfig save·load, 바닐라 코덱과 같은 키). */
    private static boolean isConfig(String key) { return key.equals("TrialSpawner#normalConfig") || key.equals("TrialSpawner#ominousConfig"); }

    /** 읽기(그 칸의 주인 스레드에서, 떨어진 것은 아무 스레드). */
    public static Object read(BlockEntity be, String key) {
        Object in = inner(be, key);
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawner ts && isConfig(key))
            return ApiNbt.toApi((key.endsWith("#normalConfig") ? ts.getNormalConfig() : ts.getOminousConfig()).save());
        if (in != null) return NamedFields.read(in, key);
        Slot s = slot(be, key);
        Object v = s.handle.get(be);
        if (v instanceof int[] a) return a.clone();
        if (v instanceof Enum<?> e) return e.name();
        if (v != null && s.type == org.domi.furnace.server.data.ResourceId.class) return v.toString();
        if (v instanceof org.domi.furnace.server.block.entity.SignText t) return ApiNbt.toApi(t.save());
        return v;
    }

    /** 쓰기. */
    public static void write(BlockEntity be, String key, Object value) {
        Object in = inner(be, key);
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawner ts && isConfig(key)) {
            if (!(value instanceof org.domi.furnace.api.nbt.NbtCompound tag)) throw new IllegalArgumentException(key + " takes the saved config compound: " + value);
            var c = org.domi.furnace.server.block.entity.TrialSpawnerConfig.load(ApiNbt.toServer(tag));
            if (key.endsWith("#normalConfig")) ts.setNormalConfig(c);
            else ts.setOminousConfig(c);
            return;
        }
        if (in != null) {
            NamedFields.write(in, key, value);
            return;
        }
        Slot s = slot(be, key);
        if (!s.writable) throw new IllegalArgumentException(key + " is final");
        if (s.type.isEnum()) {
            if (!(value instanceof String n)) throw new IllegalArgumentException(key + " takes the constant name of " + s.type + ": " + value);
            @SuppressWarnings({"unchecked", "rawtypes"}) Object c = Enum.valueOf((Class) s.type, n);
            s.handle.set(be, c);
            return;
        }
        if (s.type == org.domi.furnace.server.data.ResourceId.class) {
            if (value != null && !(value instanceof String)) throw new IllegalArgumentException(key + " takes a resource name string: " + value);
            Object id = value == null ? null : org.domi.furnace.server.data.ResourceId.tryParse((String) value);
            if (value != null && id == null) throw new IllegalArgumentException(key + " is not a resource name: " + value);
            s.handle.set(be, id);
            return;
        }
        if (s.type == org.domi.furnace.server.block.entity.SignText.class) {
            if (!(value instanceof org.domi.furnace.api.nbt.NbtCompound tag)) throw new IllegalArgumentException(key + " takes a sign text compound: " + value);
            var text = org.domi.furnace.server.block.entity.SignText.load(ApiNbt.toServer(tag));
            if (text == null) throw new IllegalArgumentException(key + " is not a sign text: " + tag);
            s.handle.set(be, text);
            return;
        }
        if (s.type == int[].class) {
            if (!(value instanceof int[] a)) throw new IllegalArgumentException(key + " takes int[]: " + value);
            s.handle.set(be, a.clone());
            return;
        }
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
                if (Modifier.isStatic(f.getModifiers()) || !(plain(f.getType()) || converted(f.getType()))) return NONE;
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
