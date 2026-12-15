package io.papermc.paper.plugin.lifecycle.event.types;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.tag.PostFlattenTagRegistrar;
import io.papermc.paper.tag.PreFlattenTagRegistrar;
import org.jetbrains.annotations.ApiStatus;

/**
 * Paper API: 태그 사건 종류(레지스트리마다). 부트스트래퍼의 수명주기 관리자로 건다.
 * 태그를 읽은 뒤 풀기 전(preFlatten)과 푼 뒤(postFlatten)에 한 번씩 — 서버 시작 때(INITIAL)와 데이터 팩 /reload 때(RELOAD).
 */
@ApiStatus.Experimental
public interface TagEventTypeProvider {

    <T> LifecycleEventType.Prioritizable<BootstrapContext, ReloadableRegistrarEvent<PreFlattenTagRegistrar<T>>> preFlatten(RegistryKey<T> registryKey);

    <T> LifecycleEventType.Prioritizable<BootstrapContext, ReloadableRegistrarEvent<PostFlattenTagRegistrar<T>>> postFlatten(RegistryKey<T> registryKey);
}
