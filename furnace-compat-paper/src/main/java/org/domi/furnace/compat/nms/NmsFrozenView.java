package org.domi.furnace.compat.nms;

import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;

/** {@link RegistryAccess#freeze()} 가 얼지 않은 묶음에 돌려주는 얼린 보기. 익명 클래스는 전체 껍데기의 {@code RegistryAccess$1} 에 가려져 이름 있는 클래스다. */
public record NmsFrozenView(RegistryAccess source) implements RegistryAccess.Frozen {

    @Override
    public <E> Optional<Registry<E>> registry(ResourceKey<? extends Registry<? extends E>> key) {
        return source.registry(key);
    }

    @Override
    public Stream<RegistryAccess.RegistryEntry<?>> registries() {
        return source.registries();
    }
}
