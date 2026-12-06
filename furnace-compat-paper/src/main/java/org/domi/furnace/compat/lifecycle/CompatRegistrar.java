// Paper PaperRegistrar 자리: 등록 사건이 건네는 등록기. 처리기를 부르는 동안 그 주인이 문맥으로 걸리고, 사건이 끝나면 무효가 된다.
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import io.papermc.paper.plugin.lifecycle.event.registrar.Registrar;

public interface CompatRegistrar<O extends LifecycleEventOwner> extends Registrar {

    void setCurrentContext(O owner);

    default void invalidate() {}
}
