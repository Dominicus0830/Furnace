package org.domi.furnace.compat.nms;

import com.mojang.serialization.Lifecycle;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.NoiseData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouterData;

/**
 * 바닐라 월드젠 노이즈 레지스트리 셋 — 노이즈 매개변수({@code worldgen/noise})·밀도 함수({@code worldgen/density_function})·노이즈 설정({@code worldgen/noise_settings}).
 * 값은 Paper 의 내장 부트스트랩 코드({@code NoiseData}·{@code NoiseRouterData}·{@code NoiseGeneratorSettings#bootstrap}, 전체 껍데기가 몸통을 옮겨 온 것)를 그 차례대로 돌려 만든다 —
 * 바닐라 서버가 내장 데이터 팩을 만드는 코드와 같고, Furnace 서버가 읽는 추출 JSON 도 이 코드가 낸 것이다. 데이터 팩 덮어쓰기는 서버도 읽지 않는다.
 * 전체 껍데기에서만 산다(껍데기 없으면 부트스트랩 틀이 던진다). JVM 마다 한 번 만든다(시드·서버와 상관없는 값).
 */
public final class NmsNoiseData {

    private NmsNoiseData() {}

    private static final ResourceKey<Registry<Object>> NOISE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/noise"));
    private static final ResourceKey<Registry<Object>> DENSITY_FUNCTION = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/density_function"));
    private static final ResourceKey<Registry<Object>> NOISE_SETTINGS = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/noise_settings"));

    private record Built(Lookup noises, Lookup densityFunctions, Lookup settings) {}

    private static volatile Built built;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Built built() {
        Built b = built;
        if (b != null) return b;
        synchronized (NmsNoiseData.class) {
            b = built;
            if (b != null) return b;
            Map<ResourceKey<?>, Lookup> lookups = new HashMap<>();
            Lookup noise = new Lookup(NOISE), df = new Lookup(DENSITY_FUNCTION), settings = new Lookup(NOISE_SETTINGS);
            lookups.put(NOISE, noise);
            lookups.put(DENSITY_FUNCTION, df);
            lookups.put(NOISE_SETTINGS, settings);
            // 바닐라 RegistryDataLoader·VanillaRegistries 와 같은 차례: 노이즈 → 밀도 함수 → 노이즈 설정(뒤가 앞을 찾는다)
            NoiseData.bootstrap((BootstrapContext) new Ctx(noise, lookups));
            NoiseRouterData.bootstrap((BootstrapContext) new Ctx(df, lookups));
            NoiseGeneratorSettings.bootstrap((BootstrapContext) new Ctx(settings, lookups));
            built = b = new Built(noise, df, settings);
            return b;
        }
    }

    /** 노이즈 매개변수 조회기(바닐라 {@code registryAccess().lookupOrThrow(Registries.NOISE)} 자리). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T> HolderGetter<T> noises() { return (HolderGetter) built().noises; }

    /** 밀도 함수 조회기(바닐라 {@code Registries.DENSITY_FUNCTION}). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T> HolderGetter<T> densityFunctions() { return (HolderGetter) built().densityFunctions; }

    /**
     * 노이즈 설정 id 의 값. null 이면 바닐라 {@code NoiseGeneratorSettings.dummy()}(평지·디버그 생성기 — 바닐라 ChunkMap 과 같다).
     *
     * @throws IllegalArgumentException 바닐라에 없는 id
     */
    public static NoiseGeneratorSettings settings(String id) {
        if (id == null) return NoiseGeneratorSettings.dummy();
        Holder.Reference<Object> h = built().settings.values.get(ResourceKey.create(NOISE_SETTINGS, ResourceLocation.parse(id)));
        if (h == null) throw new IllegalArgumentException("unknown noise settings: " + id);
        return (NoiseGeneratorSettings) h.value();
    }

    /**
     * 그 월드가 쓰는 노이즈 설정의 손잡이(바닐라 {@code NoiseBasedChunkGenerator.generatorSettings()}) — 노이즈 생성기가 아니면 dummy 를 담은 이름 없는 손잡이.
     * 전체 껍데기가 없으면 null.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Holder<NoiseGeneratorSettings> worldSettings(org.domi.furnace.api.world.World world) {
        String id = org.domi.furnace.api.Furnace.server().internals().scratchWorlds().noiseSettings(world);
        try {
            if (id == null) return Holder.direct(NoiseGeneratorSettings.dummy());
            return (Holder) built().settings.values.get(ResourceKey.create(NOISE_SETTINGS, ResourceLocation.parse(id)));
        } catch (UnsupportedNmsCall e) {
            return null;
        }
    }

    /** 부트스트랩이 값을 넣는 레지스트리(이름 순서 = 넣은 차례). 바닐라처럼 같은 키를 두 번 넣으면 던진다. */
    private static final class Lookup implements HolderGetter<Object> {
        final ResourceKey<Registry<Object>> registry;
        final Map<ResourceKey<Object>, Holder.Reference<Object>> values = new LinkedHashMap<>();

        Lookup(ResourceKey<Registry<Object>> registry) { this.registry = registry; }

        @Override
        public Optional<Holder.Reference<Object>> get(ResourceKey<Object> key) { return Optional.ofNullable(values.get(key)); }

        @Override
        public Optional<HolderSet.Named<Object>> get(TagKey<Object> tag) { return Optional.empty(); }   // 이 셋에는 태그가 없다

        @Override
        public String toString() { return "NmsNoiseData.Lookup[" + registry.location() + "]"; }
    }

    /** 바닐라 {@code RegistrySetBuilder} 의 부트스트랩 맥락 자리 — 넣은 값은 바로 묶인 손잡이가 된다(뒤 레지스트리는 앞 것을 다 넣은 뒤 찾는다). */
    private static final class Ctx implements BootstrapContext<Object> {
        private final Lookup into;
        private final Map<ResourceKey<?>, Lookup> lookups;

        Ctx(Lookup into, Map<ResourceKey<?>, Lookup> lookups) {
            this.into = into;
            this.lookups = lookups;
        }

        @Override
        public Holder.Reference<Object> register(ResourceKey<Object> key, Object value, Lifecycle lifecycle) {
            Holder.Reference<Object> h = new Holder.Reference<>(key, value);
            if (into.values.putIfAbsent(key, h) != null) throw new IllegalStateException("Duplicate registration for " + key);
            return h;
        }

        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        public <S> HolderGetter<S> lookup(ResourceKey<? extends Registry<? extends S>> registry) {
            Lookup l = lookups.get(registry);
            if (l == null) throw new IllegalStateException("Missing registry: " + registry);
            return (HolderGetter) l;
        }
    }
}
