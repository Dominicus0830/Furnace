package org.domi.furnace.compat.nms;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 바닐라 {@code BlockEntity#components()} 의 값: 블록 엔티티가 아이템에서 받아 둔(그 종류가 읽지 않은) 컴포넌트의 읽기 전용 지도.
 * 아이템 기본값이 섞이지 않고 받아 둔 종류만 있다. 월드의 보기는 부를 때마다 서버 블록 엔티티에서 읽는다.
 */
public final class NmsBlockEntityComponents implements DataComponentMap {

    private final BlockEntity owner;

    private NmsBlockEntityComponents(BlockEntity owner) { this.owner = owner; }

    public static NmsBlockEntityComponents of(BlockEntity be) { return new NmsBlockEntityComponents(be); }

    /** DataComponentMap → 이름 → SNBT(받아 둔 종류만 — 값이 없는 종류는 뺀다). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Map<String, String> snbtOf(DataComponentMap map) {
        Map<String, String> out = new LinkedHashMap<>();
        for (DataComponentType<?> t : map.keySet()) {
            Object v = map.get(t);
            if (v == null) continue;
            if (!(t instanceof DataComponents.Type k)) throw new IllegalArgumentException("unsupported component type: " + t);
            out.put(k.furnaceKey(), k.toSnbt(v));
        }
        return out;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(DataComponentType<? extends T> type) {
        if (!(type instanceof DataComponents.Type<?, ?> k)) return null;
        String snbt = owner.furnaceComponentSnbt().get(k.furnaceKey());
        return snbt == null ? null : (T) k.fromSnbt(snbt);
    }

    @Override
    public Set<DataComponentType<?>> keySet() {
        Map<String, String> m = owner.furnaceComponentSnbt();
        LinkedHashSet<DataComponentType<?>> out = new LinkedHashSet<>();
        for (DataComponentType<?> t : BuiltInRegistries.DATA_COMPONENT_TYPE) {
            if (t instanceof DataComponents.Type<?, ?> k && m.containsKey(k.furnaceKey())) out.add(t);
        }
        return java.util.Collections.unmodifiableSet(out);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof DataComponentMap that)) return false;
        Set<DataComponentType<?>> keys = keySet();
        if (!keys.equals(that.keySet())) return false;
        for (DataComponentType<?> t : keys) if (!java.util.Objects.equals(get(t), that.get(t))) return false;
        return true;
    }

    @Override
    public int hashCode() {
        int h = 0;
        for (DataComponentType<?> t : keySet()) h += t.hashCode() ^ java.util.Objects.hashCode(get(t));
        return h;
    }

    @Override
    public String toString() { return keySet().toString(); }
}
