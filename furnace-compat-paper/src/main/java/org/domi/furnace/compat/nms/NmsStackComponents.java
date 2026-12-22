package org.domi.furnace.compat.nms;

import java.util.Set;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/**
 * 아이템 종류의 기본 컴포넌트({@code Item.components()}, 서버 아이템 기본값 표)와 빈 지도. 스택이 쥔 지도는
 * {@link net.minecraft.core.component.PatchedDataComponentMap}(그 기본값 자리가 이 클래스다). DataComponentMap 은 읽기 전용 형식이라 쓰기 통로는 없다.
 * 나머지 기본 메서드(has·getOrDefault·size·iterator·stream·filter)는 바닐라 몸통 그대로다.
 */
public final class NmsStackComponents implements DataComponentMap {

    /** 빈 지도(값 없음). */
    public static final NmsStackComponents EMPTY = new NmsStackComponents(null);

    private final ItemStack stack;

    private NmsStackComponents(ItemStack stack) { this.stack = stack; }

    /** 바닐라 Item.components()(종류 기본값, 공기 포함): 패치 없는 한 개짜리 스택의 값. */
    public static NmsStackComponents prototype(net.minecraft.world.item.Item item) { return new NmsStackComponents(new ItemStack(item)); }

    private boolean empty() { return stack == null; }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(DataComponentType<? extends T> type) {
        if (empty()) return null;
        if (type instanceof net.minecraft.core.component.DataComponents.Raw r) {   // 값 변환 없는 종류: 저장 꼴 값
            String snbt = stack.furnaceValue().get(org.domi.furnace.api.item.ItemComponent.raw(r.furnaceKey()));
            return snbt == null ? null : (T) new RawComponentValue(snbt);
        }
        return stack.get(type);
    }

    /** 값이 있는 종류(기본값 포함, 지운 것 제외) — 레지스트리 순서. 값 변환 없는 종류(DataComponents.Raw — 서버만 아는 키)는 스택 get 이 못 읽어 뺀다. */
    @Override
    public Set<DataComponentType<?>> keySet() {
        if (empty()) return Set.of();
        java.util.LinkedHashSet<DataComponentType<?>> out = new java.util.LinkedHashSet<>();
        for (DataComponentType<?> t : BuiltInRegistries.DATA_COMPONENT_TYPE) {
            if (t instanceof net.minecraft.core.component.DataComponents.Type<?, ?> && stack.get(t) != null) out.add(t);
        }
        return java.util.Collections.unmodifiableSet(out);
    }

    /** 바닐라 SimpleDataComponentMap·PatchedDataComponentMap 처럼 값으로 같다(같은 종류들에 같은 값). 스택이 달라도 내용이 같으면 같다 — ItemStackLinkedSet 이 해시 키로 쓴다. */
    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof NmsStackComponents that)) return false;
        Set<DataComponentType<?>> keys = keySet();
        if (!keys.equals(that.keySet())) return false;
        for (DataComponentType<?> t : keys) {
            if (!java.util.Objects.equals(get(t), that.get(t))) return false;
        }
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
