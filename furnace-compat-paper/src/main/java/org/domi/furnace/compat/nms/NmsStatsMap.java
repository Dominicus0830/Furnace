package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.AbstractObject2IntMap;
import it.unimi.dsi.fastutil.objects.AbstractObjectSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import org.domi.furnace.compat.CompatInternals;

/**
 * NMS {@code StatsCounter.stats}(통계 → 값 맵)의 서버 보기(12-21): 값은 서버 통계(world/stats/&lt;uuid&gt;.json 의 {@code PlayerStats})가 가진다.
 * 읽기·쓰기는 서버 통계 이름으로 바꿔 그 길로 가고, 전부 훑기는 서버가 가진 통계 전부의 그때그때 사본이다(Paper 의 동기화 맵처럼 훑는 동안 바뀔 수 있다).
 * <p>Paper 와 다른 점: 지우기·항목 제거는 없다(서버 통계는 값 0 으로 되돌리기뿐이라 맵에서 빼는 일이 없다).
 */
public final class NmsStatsMap extends AbstractObject2IntMap<Stat<?>> {

    private final UUID owner;

    public NmsStatsMap(UUID owner) { this.owner = java.util.Objects.requireNonNull(owner, "owner"); }

    /** 서버 안쪽 이름: 사용자 통계(custom)는 {@code minecraft:<이름>}, 나머지는 {@code minecraft:<종류>:<값 키>}. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String serverName(Stat<?> stat) {
        Registry statTypes = RegistryAccess.SERVER.lookupOrThrow(Registries.STAT_TYPE);
        ResourceLocation typeKey = (ResourceLocation) statTypes.getKey(stat.getType());
        ResourceLocation valueKey = (ResourceLocation) ((Registry) stat.getType().getRegistry()).getKey(stat.getValue());
        return "minecraft:custom".equals(typeKey.toString()) ? valueKey.toString() : typeKey + ":" + valueKey;
    }

    /** 통계 종류 레지스트리 이름과 그 값의 레지스트리 이름(패킷 손 코덱의 {type, value}). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String[] typeAndValue(Stat<?> stat) {
        Registry statTypes = RegistryAccess.SERVER.lookupOrThrow(Registries.STAT_TYPE);
        ResourceLocation typeKey = (ResourceLocation) statTypes.getKey(stat.getType());
        ResourceLocation valueKey = (ResourceLocation) ((Registry) stat.getType().getRegistry()).getKey(stat.getValue());
        if (typeKey == null || valueKey == null) throw new IllegalArgumentException("statistic is not in the registries: " + stat);
        return new String[] {typeKey.toString(), valueKey.toString()};
    }

    /** {@link #typeAndValue} 의 거꾸로. 레지스트리에 없으면 null. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Stat<?> statOf(String type, String value) {
        Registry statTypes = RegistryAccess.SERVER.lookupOrThrow(Registries.STAT_TYPE);
        ResourceLocation typeId = ResourceLocation.tryParse(type);
        ResourceLocation valueId = ResourceLocation.tryParse(value);
        if (typeId == null || valueId == null) return null;
        StatType t = (StatType) statTypes.getValue(typeId);
        if (t == null) return null;
        Object v = ((Registry) t.getRegistry()).getValue(valueId);
        return v == null ? null : t.get(v);
    }

    /** {@link #serverName} 의 거꾸로. 레지스트리에 없는 이름이면 null. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Stat<?> statOf(String name) {
        Registry statTypes = RegistryAccess.SERVER.lookupOrThrow(Registries.STAT_TYPE);
        String typeKey = "minecraft:custom";
        String valueKey = name;
        if (name.startsWith("minecraft:")) {
            int c = name.indexOf(':', "minecraft:".length());
            if (c > 0 && !name.startsWith("minecraft:custom:")) {
                typeKey = name.substring(0, c);
                valueKey = name.substring(c + 1);
            }
        }
        ResourceLocation typeId = ResourceLocation.tryParse(typeKey);
        ResourceLocation valueId = ResourceLocation.tryParse(valueKey);
        if (typeId == null || valueId == null) return null;
        StatType type = (StatType) statTypes.getValue(typeId);
        if (type == null) return null;
        Object value = ((Registry) type.getRegistry()).getValue(valueId);
        return value == null ? null : type.get(value);
    }

    @Override
    public int getInt(Object key) {
        return key instanceof Stat<?> stat ? CompatInternals.get().stats().get(owner, serverName(stat)) : defRetValue;
    }

    @Override
    public int put(Stat<?> key, int value) {
        String name = serverName(key);
        int old = CompatInternals.get().stats().get(owner, name);
        CompatInternals.get().stats().setValue(owner, name, value);
        return old;
    }

    @Override
    public boolean containsKey(Object key) {
        if (!(key instanceof Stat<?> stat)) return false;
        return CompatInternals.get().stats().all(owner).containsKey(serverName(stat));
    }

    @Override
    public int size() { return CompatInternals.get().stats().all(owner).size(); }

    @Override
    public ObjectSet<Entry<Stat<?>>> object2IntEntrySet() {
        List<Entry<Stat<?>>> snapshot = new ArrayList<>();
        for (Map.Entry<String, Integer> e : CompatInternals.get().stats().all(owner).entrySet()) {
            Stat<?> stat = statOf(e.getKey());
            if (stat != null) snapshot.add(new BasicEntry<>(stat, e.getValue()));
        }
        return new AbstractObjectSet<>() {
            @Override
            public ObjectIterator<Entry<Stat<?>>> iterator() { return it.unimi.dsi.fastutil.objects.ObjectIterators.asObjectIterator(snapshot.iterator()); }

            @Override
            public int size() { return snapshot.size(); }
        };
    }
}
