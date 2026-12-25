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
 * 표지판 면 {@code SignText}(저장 꼴 API NBT 로 — 바닐라 SignText 코덱과 같은 키, 2026-12-20), 칸 위치 {@code Pos}(int[3], 없으면 null),
 * 아이템 {@code ItemStack}(API 아이템으로. 쓸 때 {기대, 다음, boolean[1]} 을 주면 아직 기대한 값일 때만 바꾼다, 2026-12-22).
 * 한 필드로 못 옮기는 값은 {@link BlockEntityValueOps}.
 * key {@code "바닐라단순클래스이름#필드"} — 서버 클래스 이름은 바닐라와 다를 수 있어(화로 셋 → FurnaceBlockEntity) 실제 객체의 클래스에서 위로 같은 이름 필드를 찾는다.
 * 원시형과 불변 UUID 만 잇는다. 쓰기는 바닐라 필드 대입처럼 값만 바꾼다(부수 효과 없음). 스레드 규칙은 부르는 쪽(호환 ChunkAccess — 그 칸의 주인 스레드)이 지킨다.
 */
public final class NamedBlockEntityFields {

    private record Slot(VarHandle handle, Class<?> type, Class<?> boxed, boolean writable) {}

    private static boolean plain(Class<?> t) { return t.isPrimitive() || t == java.util.UUID.class || t == String.class || t == int[].class; }

    private static boolean converted(Class<?> t) {
        return t == org.domi.furnace.server.data.ResourceId.class || t.isEnum() || t == org.domi.furnace.server.item.LockCode.class || t == org.domi.furnace.server.block.entity.SignText.class
                || t == org.domi.furnace.server.block.Pos.class || t == org.domi.furnace.server.entity.ItemStack.class;
    }

    /** 형식을 가리지 않는 자리({@link #raw}·{@link #setRaw} — {@link BlockEntityValueOps} 가 값을 바꿔 준다). */
    private static final ClassValue<ConcurrentHashMap<String, VarHandle>> RAW = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<String, VarHandle> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    static Object raw(BlockEntity be, String field) { return rawHandle(be, field).get(be); }

    static void setRaw(BlockEntity be, String field, Object value) { rawHandle(be, field).set(be, value); }

    private static VarHandle rawHandle(BlockEntity be, String field) {
        return RAW.get(be.getClass()).computeIfAbsent(field, n -> {
            for (Class<?> k = be.getClass(); k != null && BlockEntity.class.isAssignableFrom(k); k = k.getSuperclass()) {
                try {
                    return MethodHandles.privateLookupIn(k, MethodHandles.lookup()).unreflectVarHandle(k.getDeclaredField(n));
                } catch (NoSuchFieldException e) {
                    continue;
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            throw new IllegalArgumentException(be.getClass().getSimpleName() + " has no field " + n);
        });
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
        if (be instanceof org.domi.furnace.server.block.entity.VaultBlockEntity v) {
            return key.startsWith("VaultServerData#") ? v.serverData() : key.startsWith("VaultSharedData#") ? v.sharedData() : null;
        }
        if (key.startsWith("Data#") && be instanceof org.domi.furnace.server.world.gameevent.VibrationSystem s) return s.getVibrationData();
        if (!(be instanceof org.domi.furnace.server.block.entity.TrialSpawnerBlockEntity t)) return null;
        if (key.startsWith("TrialSpawner#")) return t.trialSpawner();
        if (key.startsWith("TrialSpawnerData#")) return t.trialSpawner().getData();
        return null;
    }

    /**
     * 벌집 칸 쓰기(2026-12-20, 호환 NMS 벌집 보기): {@code stored} 는 새 목록(서버 BeeData 또는 {API NBT, 정수, 정수}), {@code savedFlowerPos} 는 int[3]·null,
     * {@code BeeData#ticksInHive}·{@code #exitTickCounter} 는 {서버 BeeData, Integer}, {@code BeeData#read} 는 {서버 BeeData, Object[3] 받을 칸} — 받을 칸에
     * {ticksInHive, exitTickCounter, occupant 저장 꼴 API NBT}를 채운다(벌 객체 하나를 그 칸의 주인 스레드에서 읽는 길). 그런 칸이 아니면 거짓.
     */
    /**
     * 스컬크 촉매의 덩어리(호환 NMS 보기): {@code SculkSpreader#cursors} 는 새 목록, {@code ChargeCursor#read} 는 {서버 덩어리, Object[1] 받을 칸},
     * {@code ChargeCursor#<필드>} 는 {서버 덩어리, 값}.
     */
    private static boolean writeSculk(org.domi.furnace.server.block.entity.SculkCatalystBlockEntity catalyst, String key, Object value) {
        if (key.equals("SculkSpreader#cursors")) {
            catalyst.getSculkSpreader().replaceCursors((java.util.List<?>) value);
            return true;
        }
        if (!key.startsWith("ChargeCursor#")) return false;
        Object[] a = (Object[]) value;
        var cursor = (org.domi.furnace.server.block.types.SculkSpreader.ChargeCursor) a[0];
        if (key.equals("ChargeCursor#read")) ((Object[]) a[1])[0] = cursor.values();
        else cursor.set(key.substring(key.indexOf('#') + 1), a[1]);
        return true;
    }

    private static boolean writeHive(org.domi.furnace.server.block.entity.BeehiveBlockEntity hive, String key, Object value) {
        switch (key) {
            case "BeehiveBlockEntity#stored" -> {
                if (!(value instanceof java.util.List<?> l)) throw new IllegalArgumentException(key + " takes a list: " + value);
                java.util.List<Object> conv = new java.util.ArrayList<>(l.size());
                for (Object e : l) conv.add(e instanceof Object[] a && a.length == 3 && a[0] instanceof org.domi.furnace.api.nbt.NbtCompound t
                        ? new Object[] {ApiNbt.toServer(t), a[1], a[2]} : e);
                hive.replaceStored(conv);
                return true;
            }
            case "BeehiveBlockEntity#savedFlowerPos" -> {
                if (value != null && !(value instanceof int[] a && a.length == 3)) throw new IllegalArgumentException(key + " takes int[3] or null: " + value);
                int[] a = (int[]) value;
                hive.savedFlowerPos(a == null ? null : new org.domi.furnace.server.block.Pos(a[0], a[1], a[2]));
                return true;
            }
            case "BeeData#ticksInHive", "BeeData#exitTickCounter" -> {
                if (!(value instanceof Object[] a && a.length == 2 && a[1] instanceof Integer v)) throw new IllegalArgumentException(key + " takes {bee, int}: " + value);
                org.domi.furnace.server.block.entity.BeehiveBlockEntity.setBeeValue(a[0], key.substring(key.indexOf('#') + 1), v);
                return true;
            }
            case "BeeData#read" -> {
                if (!(value instanceof Object[] a && a.length == 2 && a[1] instanceof Object[] out && out.length == 3)) throw new IllegalArgumentException(key + " takes {bee, Object[3]}: " + value);
                Object[] v = org.domi.furnace.server.block.entity.BeehiveBlockEntity.beeValues(a[0]);
                out[0] = v[0];
                out[1] = v[1];
                out[2] = ApiNbt.toApi((org.domi.furnace.server.net.io.nbt.NbtCompound) v[2]);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** 시련 스포너 데이터의 객체 칸(집합은 UUID 목록, 다음 스폰 데이터는 저장 꼴 API NBT, 배출 전리품 표는 이름) 쓰기. 그런 칸이 아니면 거짓. */
    @SuppressWarnings("unchecked")
    private static boolean writeData(org.domi.furnace.server.block.entity.TrialSpawnerData d, String key, Object value) {
        switch (key) {
            case "TrialSpawnerData#detectedPlayers", "TrialSpawnerData#currentMobs" -> {
                if (!(value instanceof java.util.Collection<?> c) || c.stream().anyMatch(x -> x != null && !(x instanceof java.util.UUID)))
                    throw new IllegalArgumentException(key + " takes a collection of UUID: " + value);
                if (key.endsWith("#detectedPlayers")) d.replaceDetectedPlayers((java.util.Collection<java.util.UUID>) c);
                else d.replaceCurrentMobs((java.util.Collection<java.util.UUID>) c);
                return true;
            }
            case "TrialSpawnerData#nextSpawnData" -> {
                if (value != null && !(value instanceof org.domi.furnace.api.nbt.NbtCompound)) throw new IllegalArgumentException(key + " takes a saved spawn data: " + value);
                d.setNextSpawnDataSaved(value == null ? null : ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) value));
                return true;
            }
            case "TrialSpawnerData#ejectingLootTable" -> {
                if (value != null && !(value instanceof String)) throw new IllegalArgumentException(key + " takes a loot table name: " + value);
                d.setEjectingLootTable((String) value);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** 서버 플레이어 감지 → 바닐라 상수 이름(서버는 이 둘만 둔다). */
    private static String detectorName(org.domi.furnace.server.block.entity.TrialSpawner.PlayerDetector d) {
        if (d == org.domi.furnace.server.block.entity.TrialSpawner.PlayerDetector.PLAYERS) return "NO_CREATIVE_PLAYERS";
        if (d == org.domi.furnace.server.block.entity.TrialSpawner.PlayerDetector.INCLUDING_CREATIVE_PLAYERS) return "INCLUDING_CREATIVE_PLAYERS";
        throw new IllegalStateException("trial spawner player detector without a vanilla name: " + d);
    }

    /** 시련 스포너 설정 칸(저장 꼴 API NBT 로 오간다 — 서버 TrialSpawnerConfig save·load, 바닐라 코덱과 같은 키). */
    private static boolean isConfig(String key) { return key.equals("TrialSpawner#normalConfig") || key.equals("TrialSpawner#ominousConfig"); }

    /** 읽기(그 칸의 주인 스레드에서, 떨어진 것은 아무 스레드). */
    public static Object read(BlockEntity be, String key) {
        Object special = BlockEntityValueOps.read(be, key);
        if (special != BlockEntityValueOps.PASS) return special;
        if (be instanceof org.domi.furnace.server.block.entity.SculkSensorBlockEntity s && key.equals("SculkSensorBlockEntity#rangeOverride")) return s.rangeOverride();
        if (be instanceof org.domi.furnace.server.block.entity.CrafterBlockEntity c && key.equals("CrafterBlockEntity#containerData")) {
            int[] data = new int[10];
            for (int i = 0; i < data.length; i++) data[i] = c.dataValue(i);
            return data;
        }
        if (be instanceof org.domi.furnace.server.block.entity.SculkCatalystBlockEntity catalyst && key.equals("SculkSpreader#cursors")) {
            return new java.util.ArrayList<Object>(catalyst.getSculkSpreader().getCursors());
        }
        if (be instanceof org.domi.furnace.server.block.entity.BeehiveBlockEntity hive) {
            if (key.equals("BeehiveBlockEntity#stored")) return hive.storedTokens();
            if (key.equals("BeehiveBlockEntity#savedFlowerPos")) {
                var p = hive.savedFlowerPos();
                return p == null ? null : new int[] {p.x(), p.y(), p.z()};
            }
        }
        Object in = inner(be, key);
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawner ts && isConfig(key))
            return ApiNbt.toApi((key.endsWith("#normalConfig") ? ts.getNormalConfig() : ts.getOminousConfig()).save());
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawner ts && key.equals("TrialSpawner#playerDetector")) return detectorName(ts.getPlayerDetector());
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawnerData d) {
            switch (key) {
                case "TrialSpawnerData#detectedPlayers": return new java.util.ArrayList<>(d.detectedPlayers());
                case "TrialSpawnerData#currentMobs": return new java.util.ArrayList<>(d.currentMobs());
                case "TrialSpawnerData#nextSpawnData": {
                    var saved = d.nextSpawnDataSaved();
                    return saved == null ? null : ApiNbt.toApi(saved);
                }
                case "TrialSpawnerData#ejectingLootTable": return d.ejectingLootTable().orElse(null);
                default: break;
            }
        }
        if (in != null) return NamedFields.read(in, key);
        Slot s = slot(be, key);
        Object v = s.handle.get(be);
        if (v instanceof int[] a) return a.clone();
        if (v instanceof Enum<?> e) return e.name();
        if (v != null && s.type == org.domi.furnace.server.data.ResourceId.class) return v.toString();
        if (v instanceof org.domi.furnace.server.block.entity.SignText t) return ApiNbt.toApi(t.save());
        if (v instanceof org.domi.furnace.server.block.Pos p) return new int[] {p.x(), p.y(), p.z()};
        if (v instanceof org.domi.furnace.server.item.LockCode l) return ApiNbt.toApi((org.domi.furnace.server.net.io.nbt.NbtCompound) org.domi.furnace.server.item.ItemPredicates.CODEC.toNbt(l.predicate()));
        if (s.type == org.domi.furnace.server.entity.ItemStack.class) return ApiConvert.item((org.domi.furnace.server.entity.ItemStack) v);
        return v;
    }

    /** 쓰기. */
    public static void write(BlockEntity be, String key, Object value) {
        if (BlockEntityValueOps.write(be, key, value)) return;
        if (be instanceof org.domi.furnace.server.block.entity.SculkSensorBlockEntity sensor && key.equals("SculkSensorBlockEntity#rangeOverride")) {
            sensor.setRangeOverride((Integer) value);
            return;
        }
        if (be instanceof org.domi.furnace.server.block.entity.CrafterBlockEntity c && key.equals("CrafterBlockEntity#containerData")) {
            if (!(value instanceof int[] a && a.length == 2)) throw new IllegalArgumentException(key + " takes {index, value}: " + value);
            c.setDataValue(a[0], a[1]);
            return;
        }
        if (be instanceof org.domi.furnace.server.block.entity.BeehiveBlockEntity hive && writeHive(hive, key, value)) return;
        if (be instanceof org.domi.furnace.server.block.entity.SculkCatalystBlockEntity catalyst && writeSculk(catalyst, key, value)) return;
        Object in = inner(be, key);
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawner ts && key.equals("TrialSpawner#load")) {
            if (!(value instanceof org.domi.furnace.api.nbt.NbtCompound tag)) throw new IllegalArgumentException(key + " takes the saved spawner compound: " + value);
            ts.load(ApiNbt.toServer(tag));
            return;
        }
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawner ts && isConfig(key)) {
            if (!(value instanceof org.domi.furnace.api.nbt.NbtCompound tag)) throw new IllegalArgumentException(key + " takes the saved config compound: " + value);
            var c = org.domi.furnace.server.block.entity.TrialSpawnerConfig.load(ApiNbt.toServer(tag));
            if (key.endsWith("#normalConfig")) ts.setNormalConfig(c);
            else ts.setOminousConfig(c);
            return;
        }
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawner ts && key.equals("TrialSpawner#playerDetector")) {
            ts.setPlayerDetector(switch (String.valueOf(value)) {
                case "NO_CREATIVE_PLAYERS" -> org.domi.furnace.server.block.entity.TrialSpawner.PlayerDetector.PLAYERS;
                case "INCLUDING_CREATIVE_PLAYERS" -> org.domi.furnace.server.block.entity.TrialSpawner.PlayerDetector.INCLUDING_CREATIVE_PLAYERS;
                default -> throw new IllegalArgumentException(key + " takes NO_CREATIVE_PLAYERS or INCLUDING_CREATIVE_PLAYERS: " + value);
            });
            return;
        }
        if (in instanceof org.domi.furnace.server.block.entity.TrialSpawnerData d && writeData(d, key, value)) return;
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
        if (s.type == org.domi.furnace.server.item.LockCode.class) {
            if (value != null && !(value instanceof org.domi.furnace.api.nbt.NbtCompound)) throw new IllegalArgumentException(key + " takes a saved item predicate or null: " + value);
            org.domi.furnace.server.item.LockCode lock;
            try {
                lock = value == null ? null : org.domi.furnace.server.item.LockCode.of(ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) value));
            } catch (org.domi.furnace.server.item.CodecException bad) {
                throw new IllegalArgumentException(key + " is not an item predicate: " + value, bad);
            }
            s.handle.set(be, lock);
            return;
        }
        if (s.type == org.domi.furnace.server.block.Pos.class) {
            if (value != null && !(value instanceof int[] a && a.length == 3)) throw new IllegalArgumentException(key + " takes int[3] or null: " + value);
            int[] a = (int[]) value;
            s.handle.set(be, a == null ? null : new org.domi.furnace.server.block.Pos(a[0], a[1], a[2]));
            return;
        }
        if (s.type == org.domi.furnace.server.entity.ItemStack.class) {
            if (value instanceof Object[] a) {
                if (!BlockEntityValueOps.swaps((org.domi.furnace.server.entity.ItemStack) s.handle.get(be), a[0], (boolean[]) a[2])) return;
                value = a[1];
            }
            s.handle.set(be, BlockEntityValueOps.item(key, value));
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
