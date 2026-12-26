package org.domi.furnace.compat.nms;

import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;

/**
 * {@link RegistryAccess#freeze()} 가 얼지 않은 묶음에 돌려주는 얼린 보기. 바닐라처럼 담긴 레지스트리도 하나씩 얼린다 — 얼릴 때 값이 이름에 묶이므로
 * 접속 패킷을 읽어 만든 묶음은 그 전에 값을 꺼낼 수 없다. 익명 클래스는 전체 껍데기의 {@code RegistryAccess$1} 에 가려져 이름 있는 클래스다.
 */
public record NmsFrozenView(RegistryAccess source) implements RegistryAccess.Frozen {

    public NmsFrozenView {
        source.registries().forEach(e -> e.value().freeze());
    }

    @Override
    public <E> Optional<Registry<E>> registry(ResourceKey<? extends Registry<? extends E>> key) {
        return source.registry(key);
    }

    @Override
    public Stream<RegistryAccess.RegistryEntry<?>> registries() {
        return source.registries();
    }
}
