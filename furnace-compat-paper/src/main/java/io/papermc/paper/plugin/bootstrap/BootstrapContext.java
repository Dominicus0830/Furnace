package io.papermc.paper.plugin.bootstrap;

import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;

/** Paper API: {@link PluginBootstrap#bootstrap} 에 건네는 문맥. 수명주기 처리기의 주인이기도 하다. */
public interface BootstrapContext extends PluginProviderContext, LifecycleEventOwner {

    @Override
    PluginMeta getPluginMeta();

    /** 부트스트랩이 끝나기 전까지만 처리기를 걸 수 있다. */
    LifecycleEventManager<BootstrapContext> getLifecycleManager();
}
