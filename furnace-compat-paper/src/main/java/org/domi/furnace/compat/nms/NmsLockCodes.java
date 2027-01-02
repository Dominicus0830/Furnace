package org.domi.furnace.compat.nms;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.advancements.critereon.DataComponentMatchers;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.LockCode;
import net.minecraft.world.item.Item;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;

/**
 * 잠금 조건(1.21.2~ {@code LockCode(ItemPredicate)}) ↔ 저장 꼴. 종류·개수·컴포넌트를 옮긴다.
 * 하위 술어({@code predicates})가 든 조건은 Paper 코덱({@link NmsBlockEntityCodecs})으로 옮긴다(전체 껍데기에서만 된다).
 */
final class NmsLockCodes {

    private NmsLockCodes() {}

    static LockCode decode(String key, NbtCompound tag) {
        if (tag.contains("predicates") && !tag.getCompound("predicates").keys().isEmpty()) return NmsBlockEntityCodecs.lock(tag);
        Optional<HolderSet<Item>> items = tag.contains("items") ? Optional.of(NmsEnchantments.holderSet(BuiltInRegistries.ITEM, Registries.ITEM, names(tag.get("items")))) : Optional.empty();
        DataComponentExactPredicate components = tag.contains("components")
                ? NmsComponentCodecs.decode(componentCodec(key), key, Snbt.write(tag.get("components"))) : DataComponentExactPredicate.EMPTY;
        return new LockCode(new ItemPredicate(items, bounds(tag.get("count")), new DataComponentMatchers(components, Map.of())));
    }

    static NbtCompound encode(String key, LockCode code) {
        ItemPredicate p = code.predicate();
        DataComponentMatchers matchers = p.components();
        if (matchers != null && !matchers.partial().isEmpty()) return NmsBlockEntityCodecs.save(code);
        NbtCompound out = new NbtCompound();
        p.items().ifPresent(set -> {
            if (set.unwrapKey().isPresent()) {
                out.putString("items", "#" + set.unwrapKey().get().location());
                return;
            }
            NbtList l = new NbtList();
            set.forEach(h -> l.add(BuiltInRegistries.ITEM.getKey(h.value()).toString()));
            out.putList("items", l);
        });
        // 껍데기 몸통이 없는 실행(라이브러리만)에서는 ANY·EMPTY 상수가 null 이다 — 조건 없음으로 본다
        Optional<Integer> min = p.count() == null ? Optional.empty() : p.count().bounds().min(), max = p.count() == null ? Optional.empty() : p.count().bounds().max();
        if (min.isPresent() || max.isPresent()) {
            NbtCompound c = new NbtCompound();
            min.ifPresent(v -> c.putInt("min", v));
            max.ifPresent(v -> c.putInt("max", v));
            out.putCompound("count", c);
        }
        if (matchers != null && matchers.exact() != null && !matchers.exact().equals(DataComponentExactPredicate.EMPTY))
            out.put("components", Snbt.parse(NmsComponentCodecs.encode(componentCodec(key), key, matchers.exact())));
        return out;
    }

    private static List<String> names(Object items) {
        if (items instanceof String one) return List.of(one);
        List<String> out = new ArrayList<>();
        if (items instanceof NbtList l) for (Object o : l.values()) out.add((String) o);
        return out;
    }

    private static MinMaxBounds.Ints bounds(Object count) {
        if (count instanceof Number n) return ints(Optional.of(n.intValue()), Optional.of(n.intValue()));
        if (!(count instanceof NbtCompound c)) return MinMaxBounds.Ints.ANY;
        return ints(c.contains("min") ? Optional.of(c.getInt("min")) : Optional.empty(), c.contains("max") ? Optional.of(c.getInt("max")) : Optional.empty());
    }

    private static MinMaxBounds.Ints ints(Optional<Integer> min, Optional<Integer> max) {
        return new MinMaxBounds.Ints(new MinMaxBounds.Bounds<>(min, max), new MinMaxBounds.Bounds<Long>(min.map(v -> (long) v * v), max.map(v -> (long) v * v)));
    }

    /** 컴포넌트 조건의 코덱은 껍데기 몸통에 있다(손 코드가 껍데기 멤버를 이름으로 못 불러 반사로 읽는다). */
    @SuppressWarnings("unchecked")
    private static Codec<DataComponentExactPredicate> componentCodec(String key) {
        try {
            return (Codec<DataComponentExactPredicate>) DataComponentExactPredicate.class.getField("CODEC").get(null);
        } catch (ReflectiveOperationException e) {
            throw refused(key);
        }
    }

    private static UnsupportedNmsCall refused(String key) {
        return new UnsupportedNmsCall(key, "this container lock is an item predicate that cannot be converted to a Mojang object here");
    }
}
