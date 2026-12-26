package io.papermc.paper.plugin.lifecycle.event.types;

import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent;
import org.bukkit.plugin.Plugin;

/**
 * Paper API: 수명주기 사건 종류 모음. Furnace 는 실제로 부르는 종류만 둔다 — 명령 등록(COMMANDS)과 태그 고치기(TAGS).
 * 레지스트리 사건(항목 추가·고정)은 {@link io.papermc.paper.registry.event.RegistryEvents} 에 있다(docs/roadmap/paper-lifecycle-bridge-2026-12-06.md).
 */
public final class LifecycleEvents {

    /** 명령 등록: 서버가 플러그인을 다 켠 뒤(INITIAL) 부른다. 등록기는 {@link Commands}. */
    public static final LifecycleEventType.Prioritizable<LifecycleEventOwner, ReloadableRegistrarEvent<Commands>> COMMANDS = prioritized("commands", LifecycleEventOwner.class);

    /** 태그 고치기: 레지스트리마다 풀기 전(preFlatten)·푼 뒤(postFlatten) 사건. 부트스트래퍼 주인만 건다. */
    public static final LifecycleEventType.Prioritizable<io.papermc.paper.plugin.bootstrap.BootstrapContext,
            io.papermc.paper.plugin.lifecycle.event.registrar.RegistrarEvent<io.papermc.paper.datapack.DatapackRegistrar>> DATAPACK_DISCOVERY =
            prioritized("datapack_discovery", io.papermc.paper.plugin.bootstrap.BootstrapContext.class);

    public static final TagEventTypeProvider TAGS = org.domi.furnace.compat.lifecycle.RegistryEventTypes.tags();

    static <E extends LifecycleEvent> LifecycleEventType.Monitorable<Plugin, E> plugin(final String name) {
        return monitor(name, Plugin.class);
    }

    static <E extends LifecycleEvent> LifecycleEventType.Prioritizable<Plugin, E> pluginPrioritized(final String name) {
        return prioritized(name, Plugin.class);
    }

    static <O extends LifecycleEventOwner, E extends LifecycleEvent, O2 extends O> LifecycleEventType.Monitorable<O, E> monitor(final String name, final Class<O2> ownerType) {
        return LifecycleEventTypeProvider.provider().monitor(name, ownerType);
    }

    static <O extends LifecycleEventOwner, E extends LifecycleEvent> LifecycleEventType.Prioritizable<O, E> prioritized(final String name, final Class<? extends O> ownerType) {
        return LifecycleEventTypeProvider.provider().prioritized(name, ownerType);
    }

    private LifecycleEvents() {
    }
}
