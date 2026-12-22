package io.papermc.paper.tag;

import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent;
import io.papermc.paper.registry.PaperRegistries;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagLoader;
import org.domi.furnace.compat.lifecycle.RegistryEventTypes;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * Paper 태그 이벤트 관리자 자리: 태그를 풀기 전·푼 뒤에 플러그인 처리기를 부른다. 서버 태그의 이벤트는 서버가 읽을 때 호환 계층({@code PaperRegistryEditor})이
 * 부른다. 이 클래스는 플러그인이 태그를 따로 읽을 때({@code TagLoader}·{@code TagManager})만 쓰이고, 그 종류에 처리기가 없으면 Paper 처럼 받은 태그를 그대로 준다.
 * 처리기가 있으면 던진다(조용히 건너뛰지 않는다).
 */
public class PaperTagListenerManager {

    public static final String PRE_FLATTEN_EVENT_NAME = "pre-flatten";
    public static final String POST_FLATTEN_EVENT_NAME = "post-flatten";
    public static final PaperTagListenerManager INSTANCE = new PaperTagListenerManager();

    private PaperTagListenerManager() {}

    public <A> Map<ResourceLocation, List<TagLoader.EntryWithSource>> firePreFlattenEvent(final Map<ResourceLocation, List<TagLoader.EntryWithSource>> initial, final TagEventConfig<?, A> config) {
        return untouched(initial, config);
    }

    public <M, A> Map<ResourceLocation, Collection<M>> firePostFlattenEvent(final Map<ResourceLocation, Collection<M>> initial, final TagEventConfig<M, A> config) {
        return untouched(initial, config);
    }

    private static <T> T untouched(final T tags, final TagEventConfig<?, ?> config) {
        if (config == null) return tags;
        throw new UnsupportedNmsCall("PaperTagListenerManager", "tag events run only while the server loads its own tags");
    }

    /** Paper 는 처리기가 없어도 빈 묶음을 주지만 그 묶음은 이벤트를 부르지 않는다 — 여기서는 같은 뜻의 null 을 준다. */
    public <M, B> TagEventConfig<Holder<M>, B> createEventConfig(final Registry<M> registry, final ReloadableRegistrarEvent.Cause cause) {
        final PaperRegistries.Entry<?> entry = PaperRegistries.entryByServerId(registry.key().location().toString());
        if (entry != null && (RegistryEventTypes.hasHandlers(RegistryEventTypes.peekPreFlatten(entry.apiKey())) || RegistryEventTypes.hasHandlers(RegistryEventTypes.peekPostFlatten(entry.apiKey())))) {
            throw new UnsupportedNmsCall("PaperTagListenerManager#createEventConfig", "a plugin handles the tag events of " + entry.serverId() + ", which only the server's own loading can run");
        }
        return null;
    }
}
