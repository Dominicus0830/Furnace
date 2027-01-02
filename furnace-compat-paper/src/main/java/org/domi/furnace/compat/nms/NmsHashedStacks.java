package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.HashedPatchMap;
import net.minecraft.network.HashedStack;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.api.packet.PacketStruct;

/** HashedStack shim ↔ 범용 패킷 값(Optional&lt;{item, count, added[{component, hash}], removed[이름]}&gt;, 빈 칸은 Optional.empty). */
final class NmsHashedStacks {

    private NmsHashedStacks() {}

    static Object toFurnace(Object v, String at) {
        if (!(v instanceof HashedStack)) throw new IllegalArgumentException(at + " must be a HashedStack: " + v);
        if (!(v instanceof HashedStack.ActualItem a)) return Optional.empty();
        List<Object> added = new ArrayList<>();
        a.components().addedComponents().forEach((type, hash) -> {
            LinkedHashMap<String, Object> e = new LinkedHashMap<>();
            e.put("component", name(type));
            e.put("hash", hash);
            added.add(PacketStruct.of(e));
        });
        List<Object> removed = new ArrayList<>();
        for (DataComponentType<?> t : a.components().removedComponents()) removed.add(name(t));
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("item", NmsItems.registry().getKey(a.item().value()).toString());
        m.put("count", a.count());
        m.put("added", added);
        m.put("removed", removed);
        return Optional.of(PacketStruct.of(m));
    }

    static HashedStack fromFurnace(Object v, String at) {
        if (!(v instanceof Optional<?> o)) throw new IllegalArgumentException(at + " must be an Optional: " + v);
        if (o.isEmpty()) return HashedStack.EMPTY;
        PacketStruct s = (PacketStruct) o.get();
        Map<DataComponentType<?>, Integer> added = new IdentityHashMap<>();
        for (Object e : (List<?>) s.get("added")) {
            PacketStruct p = (PacketStruct) e;
            added.put(DataComponents.furnaceType((String) p.get("component")), ((Number) p.get("hash")).intValue());
        }
        Set<DataComponentType<?>> removed = new HashSet<>();
        for (Object e : (Iterable<?>) s.get("removed")) removed.add(DataComponents.furnaceType((String) e));
        var item = NmsItems.registry().get(ResourceLocation.parse((String) s.get("item")))
                .orElseThrow(() -> new IllegalArgumentException(at + ".item is not a registered item: " + s.get("item")));
        return new HashedStack.ActualItem(item, ((Number) s.get("count")).intValue(), new HashedPatchMap(added, removed));
    }

    private static String name(DataComponentType<?> type) { return NmsDataComponentTypes.registry().getKey(type).toString(); }
}
