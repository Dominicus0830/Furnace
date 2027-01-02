package io.papermc.paper.registry;

import io.papermc.paper.util.Holderable;
import net.minecraft.core.Holder;
import org.bukkit.NamespacedKey;

/**
 * Paper HolderableBase: 레지스트리 Holder 로 감싼 Craft 값의 상위 클래스. Furnace 는 서버 값이 아직 없는 값을 키만으로도 만든다
 * (그때 {@link #getHolder()} 는 지원 안 함).
 */
public abstract class HolderableBase<M> implements Holderable<M> {

    protected final Holder<M> holder;
    private final NamespacedKey key;

    protected HolderableBase(Holder<M> holder) {
        this.holder = holder;
        this.key = holder.unwrapKey().map(k -> new NamespacedKey(k.location().getNamespace(), k.location().getPath())).orElse(null);
    }

    protected HolderableBase(NamespacedKey key) {
        this.holder = null;
        this.key = key;
    }

    @Override
    public final Holder<M> getHolder() {
        if (holder == null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall(getClass().getSimpleName() + "#getHolder", "not linked to the server registry value yet");
        return holder;
    }

    @Override
    public final M getHandle() { return getHolder().value(); }

    public final NamespacedKey getKey() { return key; }

    @Override
    public final boolean equals(Object o) { return this == o || o != null && o.getClass() == getClass() && java.util.Objects.equals(key, ((HolderableBase<?>) o).key); }

    @Override
    public final int hashCode() { return java.util.Objects.hashCode(key); }

    @Override
    public String toString() { return String.valueOf(key); }
}
