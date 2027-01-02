package net.minecraft.network;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.TypedDataComponent;

/** 컴포넌트 값 대신 해시만 든 패치 shim(Mojang 이름, 1.21.5~). 창 클릭 패킷이 쓴다. */
public record HashedPatchMap(Map<DataComponentType<?>, Integer> addedComponents, Set<DataComponentType<?>> removedComponents) {

    public static HashedPatchMap create(DataComponentPatch patch, HashGenerator hash) {
        Map<DataComponentType<?>, Integer> added = new IdentityHashMap<>();
        Set<DataComponentType<?>> removed = new HashSet<>();
        for (var e : patch.entrySet()) {
            if (e.getValue().isEmpty()) removed.add(e.getKey());
            else added.put(e.getKey(), hash.apply(typed(e.getKey(), e.getValue().get())));
        }
        return new HashedPatchMap(added, removed);
    }

    public boolean matches(DataComponentPatch patch, HashGenerator hash) {
        int n = 0;
        Set<DataComponentType<?>> removed = new HashSet<>();
        for (var e : patch.entrySet()) {
            if (e.getValue().isEmpty()) removed.add(e.getKey());
            else n++;
        }
        if (!removed.equals(removedComponents) || addedComponents.size() != n) return false;
        for (var e : patch.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            Integer want = addedComponents.get(e.getKey());
            if (want == null || !hash.apply(typed(e.getKey(), e.getValue().get())).equals(want)) return false;
        }
        return true;
    }

    private static TypedDataComponent<?> typed(DataComponentType<?> type, Object value) { return TypedDataComponent.createUnchecked(type, value); }

    @FunctionalInterface
    public interface HashGenerator extends Function<TypedDataComponent<?>, Integer> {}
}
