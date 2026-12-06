package io.papermc.paper.plugin.lifecycle.event.registrar;

/** Paper API: 다시 불러올 때도 다시 오는 등록 사건. */
public interface ReloadableRegistrarEvent<R extends Registrar> extends RegistrarEvent<R> {

    Cause cause();

    enum Cause {
        INITIAL,
        RELOAD
    }
}
