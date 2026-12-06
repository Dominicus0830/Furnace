package io.papermc.paper.plugin.lifecycle.event.handler.configuration;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;

/** Paper API: 감시 처리기로 둘 수 있는 설정(감시 처리기는 다른 처리기가 모두 돈 뒤에 돈다). */
public interface MonitorLifecycleEventHandlerConfiguration<O extends LifecycleEventOwner> extends LifecycleEventHandlerConfiguration<O> {

    MonitorLifecycleEventHandlerConfiguration<O> monitor();
}
