package io.papermc.paper.world.flag;

import java.util.Set;
import org.bukkit.FeatureFlag;

/** 호환 계층의 FeatureDependant 답: 이 서버가 다루는 값은 모두 바닐라 기본이라 요구하는 실험 기능이 없다(ServiceLoader 로 등록). */
public final class CompatFeatureFlagProvider implements FeatureFlagProvider {

    @Override
    public Set<FeatureFlag> requiredFeatures(final FeatureDependant dependant) {
        return Set.of(FeatureFlag.VANILLA);
    }
}
