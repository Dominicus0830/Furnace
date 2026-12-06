package io.papermc.paper.plugin.lifecycle.event.handler.configuration;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;

/** Paper API: 우선순위(작은 수 먼저, 기본 0)를 줄 수 있는 설정. monitor() 는 맨 뒤. */
public interface PrioritizedLifecycleEventHandlerConfiguration<O extends LifecycleEventOwner> extends LifecycleEventHandlerConfiguration<O> {

    PrioritizedLifecycleEventHandlerConfiguration<O> priority(int priority);

    PrioritizedLifecycleEventHandlerConfiguration<O> monitor();
}
