package io.papermc.paper.registry;

import io.papermc.paper.registry.data.util.Conversions;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.compat.lifecycle.RegistryEventTypes;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * Paper 등록표 이벤트 관리자 자리: 등록표에 값을 넣거나 얼릴 때 플러그인 처리기를 부른다. 서버 등록표의 이벤트는 서버가 읽을 때 호환 계층
 * ({@code PaperRegistryEditor})이 한 번 부른다. 이 클래스는 플러그인이 데이터 팩을 자기 등록표로 따로 읽을 때({@code RegistryDataLoader})만 쓰이고,
 * 그 종류에 처리기가 없으면 Paper 처럼 그대로 넣는다. 처리기가 있으면 그 이벤트에 줄 Paper 만들개를 여기서 만들 수 없어 던진다(조용히 건너뛰지 않는다).
 */
public class PaperRegistryListenerManager {

    public static final PaperRegistryListenerManager INSTANCE = new PaperRegistryListenerManager();

    private PaperRegistryListenerManager() {}

    public <M> M registerWithListeners(final Registry<M> registry, final String id, final M nms) {
        return registerWithListeners(registry, ResourceLocation.withDefaultNamespace(id), nms);
    }

    public <M> M registerWithListeners(final Registry<M> registry, final ResourceLocation id, final M nms) {
        return registerWithListeners(registry, ResourceKey.create(registry.key(), id), nms);
    }

    public <M> M registerWithListeners(final Registry<M> registry, final ResourceKey<M> key, final M nms) {
        registerForHolderWithListeners(registry, key, nms);
        return nms;
    }

    public <M> Holder.Reference<M> registerForHolderWithListeners(final Registry<M> registry, final ResourceLocation id, final M nms) {
        return registerForHolderWithListeners(registry, ResourceKey.create(registry.key(), id), nms);
    }

    public <M> Holder.Reference<M> registerForHolderWithListeners(final Registry<M> registry, final ResourceKey<M> key, final M nms) {
        return register(registry, key, nms, RegistrationInfo.BUILT_IN);
    }

    public <M> void registerWithListeners(final Registry<M> registry, final ResourceKey<M> key, final M nms, final RegistrationInfo info, final Conversions conversions) {
        register(registry, key, nms, info);
    }

    public <M> void runFreezeListeners(final ResourceKey<? extends Registry<M>> resourceKey, final Conversions conversions) {
        final RegistryKey<?> key = apiKey(resourceKey);
        if (key != null && RegistryEventTypes.hasHandlers(RegistryEventTypes.peekFreeze(key))) {
            throw new UnsupportedNmsCall("PaperRegistryListenerManager#runFreezeListeners", "a plugin handles the freeze event of " + key.key().asString() + ", which only the server's own loading can run");
        }
    }

    private static <M> Holder.Reference<M> register(final Registry<M> registry, final ResourceKey<M> key, final M nms, final RegistrationInfo info) {
        final RegistryKey<?> api = apiKey(registry.key());
        if (api != null && RegistryEventTypes.hasEntryAddHandlers(api)) {
            throw new UnsupportedNmsCall("PaperRegistryListenerManager#registerWithListeners", "a plugin handles the entry add event of " + api.key().asString() + ", which only the server's own loading can run");
        }
        return ((WritableRegistry<M>) registry).register(key, nms, info);
    }

    private static RegistryKey<?> apiKey(final ResourceKey<?> registry) {
        final PaperRegistries.Entry<?> entry = PaperRegistries.entryByServerId(registry.location().toString());
        return entry == null ? null : entry.apiKey();
    }
}
