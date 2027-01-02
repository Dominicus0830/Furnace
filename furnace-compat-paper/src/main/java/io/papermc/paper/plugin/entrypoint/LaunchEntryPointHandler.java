package io.papermc.paper.plugin.entrypoint;

import io.papermc.paper.plugin.storage.ProviderStorage;
import io.papermc.paper.plugin.storage.SimpleProviderStorage;

/**
 * Paper LaunchEntryPointHandler: 플러그인 제공자 저장소를 꺼내는 곳. Furnace 는 제공자를 따로 쌓아 두지 않으므로 저장소는 비어 있다 —
 * 플러그인을 내리는 관리자 플러그인은 여기서 지울 것이 없다(목록은 서버 등록소 하나).
 */
public final class LaunchEntryPointHandler {
    public static final LaunchEntryPointHandler INSTANCE = new LaunchEntryPointHandler();

    private final SimpleProviderStorage<?> plugins = new SimpleProviderStorage<>() {};

    private LaunchEntryPointHandler() {}

    @SuppressWarnings("unchecked")
    public <T> ProviderStorage<T> get(Entrypoint<T> entrypoint) { return (ProviderStorage<T>) plugins; }
}
