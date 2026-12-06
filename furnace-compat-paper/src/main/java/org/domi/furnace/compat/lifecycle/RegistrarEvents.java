// Paper RegistrarEventImpl(·ReloadableImpl) 자리.
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import io.papermc.paper.plugin.lifecycle.event.registrar.RegistrarEvent;
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent;

final class RegistrarEvents {

    private RegistrarEvents() {}

    static class Base<R extends CompatRegistrar<? super O>, O extends LifecycleEventOwner> implements RegistrarEvent<R> {
        private final R registrar;
        private final Class<? extends O> ownerClass;

        Base(R registrar, Class<? extends O> ownerClass) {
            this.registrar = registrar;
            this.ownerClass = ownerClass;
        }

        @Override
        public R registrar() { return registrar; }

        /** 처리기 하나를 부르기 전·후(null). 주인 형이 맞지 않으면 Paper 처럼 IllegalStateException. */
        final void enter(LifecycleEventOwner owner) {
            if (owner == null) {
                registrar.setCurrentContext(null);
                return;
            }
            if (!ownerClass.isInstance(owner)) throw new IllegalStateException("Found invalid owner " + owner + " for event " + this);
            registrar.setCurrentContext(ownerClass.cast(owner));
        }

        final void invalidate() { registrar.invalidate(); }

        @Override
        public String toString() { return "RegistrarEventImpl{registrar=" + registrar + ", ownerClass=" + ownerClass + '}'; }
    }

    static final class Reloadable<R extends CompatRegistrar<? super O>, O extends LifecycleEventOwner> extends Base<R, O> implements ReloadableRegistrarEvent<R> {
        private final Cause cause;

        Reloadable(R registrar, Class<? extends O> ownerClass, Cause cause) {
            super(registrar, ownerClass);
            this.cause = cause;
        }

        @Override
        public Cause cause() { return cause; }

        @Override
        public String toString() { return "ReloadableImpl{cause=" + cause + "} " + super.toString(); }
    }
}
