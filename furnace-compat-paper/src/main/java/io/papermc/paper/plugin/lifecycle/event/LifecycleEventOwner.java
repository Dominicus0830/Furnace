package io.papermc.paper.plugin.lifecycle.event;

import io.papermc.paper.plugin.configuration.PluginMeta;

/** Paper API: 수명주기 처리기를 거는 주인(플러그인 또는 부트스트랩 문맥). */
public interface LifecycleEventOwner {

    PluginMeta getPluginMeta();
}
