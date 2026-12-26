package io.papermc.paper.plugin.bootstrap;

import org.jetbrains.annotations.ApiStatus;

import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;

/** Paper API: {@link PluginBootstrap#bootstrap} 에 건네는 문맥. 수명주기 처리기의 주인이기도 하다. */
public interface BootstrapContext extends PluginProviderContext, LifecycleEventOwner {

    @Override
    PluginMeta getPluginMeta();


}
