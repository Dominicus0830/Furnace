// Furnace 아이템의 컴포넌트 읽기·쓰기(Paper CraftItemStack 의 데이터 메서드 자리). 값 규칙·기본값은 서버(ItemSupport)가 안다.
package org.domi.furnace.compat.paper.datacomponent;

import io.papermc.paper.datacomponent.DataComponentType;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemSupport;
import org.domi.furnace.api.nbt.Snbt;

public final class ComponentAccess {

    private ComponentAccess() {}

    private static String id(DataComponentType type) { return ((DataComponentTypeImpl) Objects.requireNonNull(type, "type")).id(); }

    /** 실제 값의 SNBT(패치, 없으면 기본값). 없거나 지웠으면 null. */
    private static String snbt(ItemStack stack, DataComponentType type) {
        String id = id(type);
        if (!type.isPersistent()) return stack.removedComponents().contains(id) ? null : stack.components().get(id);
        return ItemSupport.get().get(stack, ItemComponent.raw(id));
    }

    public static boolean has(ItemStack stack, DataComponentType type) { return !stack.isEmpty() && snbt(stack, type) != null; }

    @SuppressWarnings("unchecked")
    public static <T> T get(ItemStack stack, DataComponentType.Valued<T> type) {
        if (stack.isEmpty()) return null;
        String s = snbt(stack, type);
        return s == null ? null : (T) ComponentCodecTable.codec(id(type)).read().apply(Snbt.parse(s));
    }

    /** 값을 넣은 새 스택(기본값과 같으면 패치에서 뗀다). 빈 스택은 그대로. */
    public static <T> ItemStack set(ItemStack stack, DataComponentType.Valued<T> type, T value) {
        if (value == null) throw new IllegalArgumentException("value cannot be null");
        if (stack.isEmpty()) return stack;
        return put(stack, type, ComponentCodecTable.<T>codec(id(type)).write().apply(value));
    }

    public static ItemStack set(ItemStack stack, DataComponentType.NonValued type) {
        if (stack.isEmpty()) return stack;
        return put(stack, type, new org.domi.furnace.api.nbt.NbtCompound());
    }

    private static ItemStack put(ItemStack stack, DataComponentType type, Object nbt) {
        if (!type.isPersistent()) return stack.withComponent(id(type), Snbt.write(nbt));
        return ItemSupport.get().set(stack, ItemComponent.raw(id(type)), Snbt.write(nbt));
    }

    /** 컴포넌트를 없앤다(기본값이 있으면 "지움" 표시). */
    public static ItemStack unset(ItemStack stack, DataComponentType type) {
        if (stack.isEmpty()) return stack;
        return ItemSupport.get().remove(stack, ItemComponent.raw(id(type)));
    }

    /** 아이템 기본값으로 되돌린다 = 패치의 값·지움 표시를 모두 뗀다. */
    public static ItemStack reset(ItemStack stack, DataComponentType type) {
        if (stack.isEmpty()) return stack;
        return without(stack, Set.of(id(type)));
    }

    private static ItemStack without(ItemStack s, Set<String> ids) {
        var values = new TreeMap<>(s.components());
        var removed = new TreeSet<>(s.removedComponents());
        boolean changed = values.keySet().removeAll(ids) | removed.removeAll(ids);
        return changed ? new ItemStack(s.type(), s.amount(), values, removed) : s;
    }

    public static boolean isOverridden(ItemStack stack, DataComponentType type) {
        if (stack.isEmpty()) return false;
        ItemStack prototype = without(stack, Set.of(id(type)));
        return prototype != stack && !Objects.equals(snbt(stack, type), snbt(prototype, type));
    }

    /** 지금 가진 컴포넌트 종류(기본값 − 지운 것 + 패치). API 가 내놓지 않는 종류(custom_data 등)는 뺀다. */
    public static Set<DataComponentType> types(ItemStack stack) {
        if (stack.isEmpty()) return Collections.emptySet();
        Set<String> ids = new LinkedHashSet<>(ItemSupport.get().defaultComponentIds(stack.type()));
        ids.removeAll(stack.removedComponents());
        ids.addAll(stack.components().keySet());
        return typesOf(ids);
    }

    /** 그 아이템의 기본 컴포넌트 종류. */
    public static Set<DataComponentType> defaultTypes(String itemType) { return typesOf(ItemSupport.get().defaultComponentIds(itemType)); }

    private static Set<DataComponentType> typesOf(Set<String> ids) {
        Set<DataComponentType> out = new LinkedHashSet<>();
        for (String id : ids) {
            DataComponentType t = DataComponentTypeRegistry.byId(id);
            if (t != null) out.add(t);
        }
        return Collections.unmodifiableSet(out);
    }

    public static <T> T defaultValue(String itemType, DataComponentType.Valued<T> type) {
        return get(new ItemStack(itemType, 1, java.util.Map.of(), Set.of()), type);
    }

    public static boolean hasDefault(String itemType, DataComponentType type) {
        return ItemSupport.get().defaultComponentIds(itemType).contains(id(type));
    }

    /** 두 스택의 패치가 exclude 종류를 빼고 같은가. */
    public static boolean samePatch(ItemStack a, ItemStack b, Set<DataComponentType> exclude) {
        Set<String> ids = new java.util.HashSet<>();
        for (DataComponentType t : exclude) ids.add(id(t));
        ItemStack x = without(a, ids), y = without(b, ids);
        return x.components().equals(y.components()) && x.removedComponents().equals(y.removedComponents());
    }

    /** Paper ItemStack#copyFrom: from 의 패치(넣은 값·지움 표시) 가운데 filter 에 맞는 종류만 to 에 덮는다. 기본값은 옮기지 않는다. */
    public static ItemStack copyFrom(ItemStack to, ItemStack from, java.util.function.Predicate<DataComponentType> filter) {
        var values = new TreeMap<>(to.components());
        var removed = new TreeSet<>(to.removedComponents());
        boolean changed = false;
        for (var e : from.components().entrySet()) {
            DataComponentType t = DataComponentTypeRegistry.byId(e.getKey());
            if (t == null || !filter.test(t)) continue;
            removed.remove(e.getKey());
            changed |= !e.getValue().equals(values.put(e.getKey(), e.getValue()));
        }
        for (String id : from.removedComponents()) {
            DataComponentType t = DataComponentTypeRegistry.byId(id);
            if (t == null || !filter.test(t)) continue;
            values.remove(id);
            changed |= removed.add(id);
        }
        return changed ? new ItemStack(to.type(), to.amount(), values, removed) : to;
    }
}
