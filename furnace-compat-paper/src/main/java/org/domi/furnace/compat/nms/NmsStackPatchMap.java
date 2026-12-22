package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.AbstractReference2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import java.util.Optional;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;

/**
 * NMS 스택이 쥔 컴포넌트 패치의 살아 있는 지도({@code PatchedDataComponentMap.patch} 자리). 값은 여기 두지 않는다 — 읽기는 스택의 지금 값,
 * 쓰기는 스택을 바꾸고 스택이 묶인 칸(손·갑옷·컨테이너)에도 되쓴다. 스레드 규칙은 그 스택과 같다.
 * 있는 값은 채운 Optional, 지운 종류는 빈 Optional, 기본값 그대로면 열쇠가 없다. {@link #reference2ObjectEntrySet} 은 부른 순간의 사본이다(쓰면서 돌아도 된다).
 */
public final class NmsStackPatchMap extends AbstractReference2ObjectMap<DataComponentType<?>, Optional<?>> {

    private final transient ItemStack stack;

    public NmsStackPatchMap(ItemStack stack) { this.stack = stack; }

    /** 지금 패치. */
    public DataComponentPatch asPatch() { return stack.furnaceComponentsAsPatch(); }

    /** 패치를 통째로 바꾼다(되쓰기 한 번). */
    public void replaceAll(DataComponentPatch next) { stack.furnaceRestorePatch(next); }

    @Override
    public Optional<?> get(Object type) { return type instanceof DataComponentType<?> t ? stack.furnacePatched(t) : null; }

    @Override
    public boolean containsKey(Object type) { return get(type) != null; }

    @Override
    public Optional<?> put(DataComponentType<?> type, Optional<?> value) {
        Optional<?> old = get(type);
        stack.furnacePatch(type, value);
        return old;
    }

    @Override
    public Optional<?> remove(Object type) {
        Optional<?> old = get(type);
        if (old != null) stack.furnacePatch((DataComponentType<?>) type, null);
        return old;
    }

    @Override
    public void clear() { replaceAll(DataComponentPatch.EMPTY); }

    @Override
    public boolean isEmpty() { return asPatch().isEmpty(); }

    @Override
    public int size() { return asPatch().size(); }

    @Override
    public ObjectSet<Reference2ObjectMap.Entry<DataComponentType<?>, Optional<?>>> reference2ObjectEntrySet() {
        return asPatch().furnaceMapView().reference2ObjectEntrySet();
    }
}
