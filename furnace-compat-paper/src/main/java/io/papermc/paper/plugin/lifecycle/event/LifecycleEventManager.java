package io.papermc.paper.plugin.lifecycle.event;

import io.papermc.paper.plugin.lifecycle.event.handler.LifecycleEventHandler;
import io.papermc.paper.plugin.lifecycle.event.handler.configuration.LifecycleEventHandlerConfiguration;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;

/** Paper API: 주인 하나의 수명주기 처리기 등록 창구. 플러그인은 onEnable 이 끝나기 전까지만 걸 수 있다. */
public interface LifecycleEventManager<O extends LifecycleEventOwner> {

    default <E extends LifecycleEvent> void registerEventHandler(final LifecycleEventType<? super O, ? extends E, ?> eventType,
                                                                 final LifecycleEventHandler<? super E> eventHandler) {
        this.registerEventHandler(eventType.newHandler(eventHandler));
    }

    void registerEventHandler(LifecycleEventHandlerConfiguration<? super O> handlerConfiguration);
}
