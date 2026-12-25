package net.minecraft.commands;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;

/**
 * 명령을 만들 때 쓰는 레지스트리 문맥(Mojang 이름 shim). 바닐라 {@code simple} 은 레지스트리 조회기를 기능 플래그로 거르는데, 이 shim 은
 * {@code provider} 의 조회기를 그대로 건넨다. 켠 기능은 받은 그대로 답한다({@code gamerule} 명령이 실험 규칙을 뺄 때 읽는다).
 */
interface CommandBuildContext {

    static CommandBuildContext simple(HolderLookup.Provider provider, FeatureFlagSet enabledFeatures) {
        java.util.Objects.requireNonNull(provider, "provider");
        java.util.Objects.requireNonNull(enabledFeatures, "enabledFeatures");
        class FurnaceContext implements CommandBuildContext {
            @Override
            public FeatureFlagSet enabledFeatures() { return enabledFeatures; }

            @Override
            public java.util.stream.Stream<net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<?>>> listRegistryKeys() { return provider.listRegistryKeys(); }

            @Override
            public <T> java.util.Optional<HolderLookup.RegistryLookup<T>> lookup(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<? extends T>> registry) {
                return provider.<T>lookup(registry).map(l -> l);
            }
        }
        return new FurnaceContext();
    }
}
