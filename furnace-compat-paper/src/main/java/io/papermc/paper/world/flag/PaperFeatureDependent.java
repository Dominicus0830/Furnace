package io.papermc.paper.world.flag;

import net.minecraft.world.flag.FeatureElement;

/** NMS 값을 감싸는 기능 플래그 값(Paper 와 같은 이름). 요구하는 실험 기능은 {@link FeatureDependant} 의 답을 그대로 쓴다. */
public interface PaperFeatureDependent extends FeatureDependant {

    /** 감싼 NMS 값. */
    <M extends FeatureElement> M getHandle();
}
