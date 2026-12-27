package org.domi.furnace.server.plugin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.entity.Entity;

/**
 * 필드 리다이렉트의 {@code server} 대상: 호환 명세가 고른 바닐라 원시형 인스턴스 필드를 서버 엔티티 클래스의 같은 이름 필드로 읽고 쓴다.
 * key {@code "단순클래스이름#필드"} → {@code org.domi.furnace.server.entity.<단순클래스이름>} 이 선언한 같은 이름 원시형(또는 불변 UUID·String) 인스턴스 필드.
 * String 필드(12-21)는 바닐라 쪽 형식이 다른 값(예: Paper 열거형 → 서버 상수 이름 문자열)을 호환 접근자가 바꿔 오간다.
 * 엔티티를 가리키는 필드({@link org.domi.furnace.server.entity.Targetable}·플레이어·엔티티 형 — 예: {@code LivingEntity#lastHurtByMob})는 그 엔티티의 UUID(없으면 null)로
 * 오간다. 쓰기는 이 region 이 볼 수 있는 엔티티만 받는다 — 못 찾거나 형이 다르면 IllegalArgumentException(조용히 null 로 만들지 않는다). 샌드박스 엔티티(월드 밖)는 다른 엔티티를
 * 찾을 수 없어 쓰기를 건너뛴다: 호환 쪽 객체가 값을 기억하고, 월드에 넣을 때 재생되는 같은 조작이 진짜 값을 넣는다.
 * 위치 필드({@code Pos})는 API {@code BlockPos}, 벡터 필드({@code double[3]})는 새 {@code double[3]} 으로 오간다(12-22).
 * 피해 원인 필드({@code damage.DamageSource})는 {@link ChunkInternalsImpl} 가 {@code EntityOverrides.Hurt} 로 바꿔 오간다. 몹이 쥔 목표 필드는 {@code MobGoals.heldGoal}·{@code holdGoal} 로만.
 * final {@code float[]}·{@code double[]}·{@code double[][]} 필드는 서버 배열 객체 그대로(12-22): 원소 쓰기가 곧 서버 값이고, 쓰기는 내용만 옮긴다.
 * 열거형 필드(12-06)는 상수 이름(String, null 이면 null)으로 오가고, 호환 쪽이 같은 이름의 바닐라 상수로 바꾼다(상수 이름 목록이 같다는 것은 필드 짝 증명기가 본다).
 * 쓰기는 바닐라 필드 대입처럼 값만 바꾼다(부수 효과 없음). 스레드 규칙은 부르는 쪽({@link ChunkInternalsImpl} 의 엔티티 편집 — 주인 스레드)이 지킨다.
 */
public final class NamedEntityFields {

    private static final String PKG = "org.domi.furnace.server.entity.";

    private record Slot(Class<?> owner, VarHandle handle, Class<?> type, Class<?> boxed, boolean writable, boolean ref, boolean live) {}

    private static final ConcurrentHashMap<String, Slot> SLOTS = new ConcurrentHashMap<>();

    private NamedEntityFields() {}

    /** 서버가 같은 이름 필드 하나로 들지 않는 값: {@code Entity#stuckSpeedMultiplier}(서버는 x·y·z 세 칸, {@code double[3]} 으로 오간다). */
    private static final String STUCK = "Entity#stuckSpeedMultiplier";

    /**
     * 상자 수레·상자 배의 칸(바닐라 {@code itemStacks} 필드 — 메서드와 달리 전리품 표를 풀지 않는다): 읽기는 칸 전부의 목록, 쓰기는 {@code #item/번호} 로 한 칸.
     */
    private static final String ITEMS = "ContainerEntity#items", ITEM = "ContainerEntity#item/";
    /** 지금 그 용기의 창을 열고 있는 플레이어의 UUID 목록(Paper {@code transaction}, 읽기만). */
    private static final String VIEWERS = "ContainerEntity#viewers";

    private static org.domi.furnace.server.entity.ContainerEntity container(Entity e, String key) {
        if (e instanceof org.domi.furnace.server.entity.ContainerEntity ce) return ce;
        throw new IllegalArgumentException(key + ": not a container entity: " + e);
    }

    private static java.util.List<java.util.UUID> viewers(org.domi.furnace.server.entity.ContainerEntity ce) {
        var out = new java.util.ArrayList<java.util.UUID>();
        ce.asEntity().level().forEachPlayer(p -> {
            if (p.containerMenu() instanceof org.domi.furnace.server.menu.ContainerBackedMenu m
                    && m.container() instanceof org.domi.furnace.server.world.EntityContainer c && c.entity() == ce) out.add(p.uuid());
        });
        return out;
    }

    /** 읽기(주인 스레드에서). 시험도 쓴다. */
    public static Object read(Entity e, String key) {
        var common = CommonNamedFields.of(key);
        if (common != null) return common.get(e, key);
        if (key.equals(STUCK)) return e.stuckSpeedMultiplier();
        if (key.equals("Entity#moveVector")) return e.moveVector();
        if (key.equals(ITEMS)) {
            var out = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>();
            for (var s : container(e, key).chestVehicleItems()) out.add(ApiConvert.item(s == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : s));
            return out;
        }
        if (key.equals(VIEWERS)) return viewers(container(e, key));
        Slot s = slot(key);
        check(e, s, key);
        Object v = s.handle.get(e);
        if (s.ref) return BrainValues.uuidOf(v);
        if (v instanceof org.domi.furnace.server.block.Pos p) return BrainValues.toApi(p);
        if (s.live) return v;
        if (v instanceof double[] d) return d.clone();
        if (v instanceof org.domi.furnace.server.entity.ai.Goal) throw new IllegalArgumentException(key + " is a goal - read it with MobGoals.heldGoal");
        return s.type.isEnum() && v != null ? ((Enum<?>) v).name() : v;
    }

    /** 몹이 쥔 목표 필드(MobGoals.heldGoal). */
    static org.domi.furnace.server.entity.ai.Goal goal(Entity e, String key) {
        Slot s = goalSlot(e, key);
        return (org.domi.furnace.server.entity.ai.Goal) s.handle.get(e);
    }

    /** 몹이 쥔 목표 필드 쓰기(MobGoals.holdGoal). */
    static void goal(Entity e, String key, org.domi.furnace.server.entity.ai.Goal value) {
        Slot s = goalSlot(e, key);
        if (!s.writable) throw new IllegalArgumentException(key + " is final");
        if (value != null && !s.type.isInstance(value)) throw new IllegalArgumentException(key + " takes a " + s.type.getSimpleName() + ": " + value.getClass().getSimpleName());
        s.handle.set(e, value);
    }

    private static Slot goalSlot(Entity e, String key) {
        Slot s = slot(key);
        check(e, s, key);
        if (!org.domi.furnace.server.entity.ai.Goal.class.isAssignableFrom(s.type)) throw new IllegalArgumentException(key + " is not a goal field");
        return s;
    }

    /** 쓰기(주인 스레드에서). 시험도 쓴다. */
    public static void write(Entity e, String key, Object value) {
        var common = CommonNamedFields.of(key);
        if (common != null) {
            common.set(e, key, value);
            return;
        }
        if (key.equals(STUCK)) {
            e.stuckSpeedMultiplier((double[]) value);
            return;
        }
        if (key.startsWith(ITEM)) {
            if (!(value instanceof org.domi.furnace.api.item.ItemStack item)) throw new IllegalArgumentException(key + " takes an item stack: " + value);
            var items = container(e, key).chestVehicleItems();
            items[java.util.Objects.checkIndex(Integer.parseInt(key.substring(ITEM.length())), items.length)] = ApiConvert.item(item);
            return;
        }
        Slot s = slot(key);
        check(e, s, key);
        if (s.live) {
            copyInto(value, s.handle.get(e), key);
            return;
        }
        if (!s.writable) throw new IllegalArgumentException(key + " is final");
        if (s.type.isEnum()) {
            if (value != null && !(value instanceof String)) throw new IllegalArgumentException(key + " takes a constant name: " + value);
            s.handle.set(e, value == null ? null : enumConstant(s.type, (String) value, key));
            return;
        }
        if (org.domi.furnace.server.entity.ai.Goal.class.isAssignableFrom(s.type)) throw new IllegalArgumentException(key + " is a goal - write it with MobGoals.holdGoal");
        if (s.ref) {
            Object target = null;
            if (value != null) {
                if (!(value instanceof java.util.UUID id)) throw new IllegalArgumentException(key + " takes an entity UUID: " + value);
                if (e.level() instanceof org.domi.furnace.server.entity.SandboxLevel) return;
                target = e.level().getTargetableByUuid(id);
                if (target == null) target = e.level().entities().get(id);
                if (!s.type.isInstance(target)) throw new IllegalArgumentException(key + ": no matching entity " + id + " in this region");
            }
            s.handle.set(e, target);
            return;
        }
        if (s.type == org.domi.furnace.server.block.Pos.class) {
            if (value != null && !(value instanceof org.domi.furnace.api.world.BlockPos)) throw new IllegalArgumentException(key + " takes a block position: " + value);
            var p = (org.domi.furnace.api.world.BlockPos) value;
            s.handle.set(e, p == null ? null : new org.domi.furnace.server.block.Pos(p.x(), p.y(), p.z()));
            return;
        }
        if (s.type == double[].class) {
            if (!(value instanceof double[] d) || d.length != 3) throw new IllegalArgumentException(key + " takes x, y, z");
            s.handle.set(e, d.clone());
            return;
        }
        if (value == null ? s.type.isPrimitive() : s.boxed != value.getClass()) {
            throw new IllegalArgumentException(key + " takes " + s.type + ": " + value);
        }
        s.handle.set(e, value);
    }

    /** 같은 크기 배열의 내용 옮기기(바닐라 final 배열 — 배열 객체는 바뀌지 않는다). */
    private static void copyInto(Object from, Object to, String key) {
        if (from == null || from.getClass() != to.getClass() || java.lang.reflect.Array.getLength(from) != java.lang.reflect.Array.getLength(to)) {
            throw new IllegalArgumentException(key + " takes an array of the same type and length");
        }
        if (from instanceof double[][] rows) {
            for (int i = 0; i < rows.length; i++) copyInto(rows[i], ((double[][]) to)[i], key);
            return;
        }
        System.arraycopy(from, 0, to, 0, java.lang.reflect.Array.getLength(from));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumConstant(Class<?> type, String name, String key) {
        try {
            return Enum.valueOf((Class) type, name);
        } catch (IllegalArgumentException x) {
            throw new IllegalArgumentException(key + " has no constant " + name, x);
        }
    }

    /** key 가 서버 필드로 풀리는지(명세 줄 검사 시험용). 안 풀리면 IllegalArgumentException. */
    public static void resolvable(String key) { if (CommonNamedFields.of(key) == null) slot(key); }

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
            Class<?> t = f.getType();
            boolean ref = t == org.domi.furnace.server.entity.Targetable.class || t == org.domi.furnace.server.entity.Player.class || Entity.class.isAssignableFrom(t);
            boolean value = t == org.domi.furnace.server.block.Pos.class || t == double[].class || t == org.domi.furnace.server.entity.damage.DamageSource.class
                    || org.domi.furnace.server.entity.ai.Goal.class.isAssignableFrom(t);
            // 바닐라에서 final 인 배열 칸(드래곤 자취·위더 머리 각도): 서버 배열 그 자체를 준다 — 원소를 고치면 곧 서버 값이다
            boolean live = Modifier.isFinal(f.getModifiers()) && (t == float[].class || t == double[].class || t == double[][].class);
            if (Modifier.isStatic(f.getModifiers()) || !(f.getType().isPrimitive() || f.getType() == java.util.UUID.class || f.getType() == String.class || ref || value || live || f.getType().isEnum())) {
                throw new IllegalArgumentException("not a primitive, UUID, String, enum, position, vector or entity instance field: " + key);
            }
            VarHandle vh = MethodHandles.privateLookupIn(c, MethodHandles.lookup()).unreflectVarHandle(f);
            return new Slot(c, vh, f.getType(), java.lang.invoke.MethodType.methodType(f.getType()).wrap().returnType(), !Modifier.isFinal(f.getModifiers()), ref, live);
        } catch (ClassNotFoundException | NoSuchFieldException | IllegalAccessException x) {
            throw new IllegalArgumentException("no server field for " + key, x);
        }
    }
}
