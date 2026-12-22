package net.minecraft.core.component;

import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 종류 기본값 위에 패치를 얹은 컴포넌트 지도(Mojang 이름 shim). 두 꼴이 있다.
 * <ul>
 *   <li>플러그인이 생성자·{@code fromPatch} 로 만든 것: 자기 {@code patch} 를 든다.</li>
 *   <li>스택이 쥔 것({@link #furnaceLive}): {@code patch} 가 그 {@code ItemStack} 의 값을 바로 읽고 쓰는 보기
 *       ({@link org.domi.furnace.compat.nms.NmsStackPatchMap})라, 여기 쓰면 스택(과 스택이 묶인 칸)이 바뀐다. 값의 주인은 늘 ItemStack 이다.</li>
 * </ul>
 * 손으로 쓴 것은 값의 주인이 갈리는 곳뿐이다. 나머지(set·remove·applyPatch·setAll·fromPatch·toString)는 전체 껍데기가 Paper 몸통으로 채운다 —
 * 그 몸통은 {@code patch} 를 지도로만 만지므로 두 꼴에 똑같이 돈다.
 */
public final class PatchedDataComponentMap implements DataComponentMap {

    private final DataComponentMap prototype;
    private Reference2ObjectMap<DataComponentType<?>, Optional<?>> patch;
    /** patch 를 다른 지도·패치와 나눠 들고 있다(쓰기 전에 사본을 뜬다). 스택이 쥔 것은 나눠 들지 않아 늘 거짓. */
    private boolean copyOnWrite;

    public PatchedDataComponentMap(DataComponentMap prototype) { this(prototype, new Reference2ObjectArrayMap<>(), false); }

    private PatchedDataComponentMap(DataComponentMap prototype, Reference2ObjectMap<DataComponentType<?>, Optional<?>> patch, boolean copyOnWrite) {
        this.prototype = prototype;
        this.patch = patch;
        this.copyOnWrite = copyOnWrite;
    }

    /** 호환 모듈 전용: 스택이 쥔 지도. */
    public static PatchedDataComponentMap furnaceLive(net.minecraft.world.item.ItemStack stack, DataComponentMap prototype) {
        return new PatchedDataComponentMap(prototype, new org.domi.furnace.compat.nms.NmsStackPatchMap(stack), false);
    }

    private boolean live() { return patch instanceof org.domi.furnace.compat.nms.NmsStackPatchMap; }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(DataComponentType<? extends T> type) {
        Optional<?> changed = patch.get(type);
        return changed == null ? prototype.get(type) : (T) changed.orElse(null);
    }

    @Override
    public Set<DataComponentType<?>> keySet() {
        Set<DataComponentType<?>> keys = new LinkedHashSet<>(prototype.keySet());
        patch.forEach((type, value) -> {
            if (value.isPresent()) keys.add(type);
            else keys.remove(type);
        });
        return keys;
    }

    /** 바뀐 값 먼저, 그다음 손대지 않은 기본값(바닐라와 같은 차례). 부른 순간의 사본을 돈다. */
    @Override
    public Iterator<TypedDataComponent<?>> iterator() {
        List<TypedDataComponent<?>> out = new ArrayList<>();
        patch.forEach((type, value) -> value.ifPresent(v -> out.add(TypedDataComponent.createUnchecked(type, v))));
        for (DataComponentType<?> type : prototype.keySet())
            if (!patch.containsKey(type)) out.add(TypedDataComponent.createUnchecked(type, prototype.get(type)));
        return out.iterator();
    }

    public int size() { return keySet().size(); }

    /** 패치를 통째로 바꾼다. 스택이 쥔 것은 한 번에(중간의 빈 패치가 칸에 보이지 않게). */
    public void restorePatch(DataComponentPatch next) {
        if (patch instanceof org.domi.furnace.compat.nms.NmsStackPatchMap own) {
            own.replaceAll(next);
            return;
        }
        patch = new Reference2ObjectArrayMap<>(next.furnaceMapView());
        copyOnWrite = false;
    }

    /** 지금 패치(불변). 손 {@link DataComponentPatch} 는 값을 옮겨 담아 이 지도와 나눠 들지 않는다. */
    public DataComponentPatch asPatch() {
        if (patch instanceof org.domi.furnace.compat.nms.NmsStackPatchMap own) return own.asPatch();
        return patch.isEmpty() ? DataComponentPatch.EMPTY : new DataComponentPatch(patch);
    }

    /** 떨어진 사본(스택이 쥔 것의 사본도 스택과 이어지지 않는다). */
    public PatchedDataComponentMap copy() {
        if (live()) return new PatchedDataComponentMap(prototype, asPatch().furnaceMapView(), true);
        copyOnWrite = true;
        return new PatchedDataComponentMap(prototype, patch, true);
    }

    private void ensureMapOwnership() {
        if (!copyOnWrite) return;
        patch = new Reference2ObjectArrayMap<>(patch);
        copyOnWrite = false;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PatchedDataComponentMap that && prototype.equals(that.prototype) && patch.equals(that.patch);
    }

    @Override
    public int hashCode() { return prototype.hashCode() + patch.hashCode() * 31; }
}
