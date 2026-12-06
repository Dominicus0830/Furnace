package io.papermc.paper.plugin.lifecycle.event.registrar;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;

/** Paper API: 등록기를 건네는 사건. 등록기는 처리기 안에서만 쓸 수 있다. */
public interface RegistrarEvent<R extends Registrar> extends LifecycleEvent {

    R registrar();
}
