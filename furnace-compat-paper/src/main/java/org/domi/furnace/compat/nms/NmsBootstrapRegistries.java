package org.domi.furnace.compat.nms;

import com.mojang.serialization.Lifecycle;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.LevelStem;
import org.domi.furnace.api.Furnace;

/**
 * 서버가 정의를 들고 있지 않은 데이터 팩 레지스트리(2026-12-23): 월드 프리셋·평지 프리셋·마법 부여 공급자는 바닐라 내장 데이터 팩을 만드는 Paper 코드
 * ({@code bootstrap}, 전체 껍데기가 몸통을 옮겨 온 것)로 채운다. 데이터 팩이 바꾼 것은 보이지 않는다 — 서버도 이 셋을 읽지 않는다.
 * 채팅 종류는 서버 정의가 먼저고({@link NmsDataDrivenRegistries}), 정의 없이 뜬 서버에서만 이 코드로 채운다.
 * 차원 줄기({@code dimension})는 서버의 월드에서 만든다. Paper 몸통이 없는 축소 빌드에는 없다.
 */
final class NmsBootstrapRegistries {

    private NmsBootstrapRegistries() {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Furnace");

    static final String CHAT_TYPE = "minecraft:chat_type";
    static final String DIMENSION = "minecraft:dimension";

    /** 레지스트리 이름 → {@code bootstrap(BootstrapContext)} 이 있는 클래스. */
    private static final Map<String, String> CODE = Map.of(
            CHAT_TYPE, "net.minecraft.network.chat.ChatType",
            "minecraft:worldgen/world_preset", "net.minecraft.world.level.levelgen.presets.WorldPresets",
            "minecraft:worldgen/flat_level_generator_preset", "net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorPresets",
            "minecraft:enchantment_provider", "net.minecraft.world.item.enchantment.providers.VanillaEnchantmentProviders");

    /** {@code registries()} 에 보이는 것(채팅 종류는 {@link NmsDataDrivenRegistries} 쪽에서 센다). */
    static final List<String> LISTED = List.of("minecraft:worldgen/world_preset", "minecraft:worldgen/flat_level_generator_preset", "minecraft:enchantment_provider", DIMENSION);

    private record Built(Furnace server, Registry<Object> registry) {}

    private static final Map<String, Built> CACHE = new ConcurrentHashMap<>();

    static Optional<Registry<Object>> registry(String name) {
        if (!NmsRandomStates.paperBodies() || !NmsDfu.visible()) return Optional.empty();
        if (name.equals(DIMENSION)) return stems();
        Furnace server = Furnace.server();
        Built b = CACHE.get(name);
        if (b == null || b.server() != server) {
            synchronized (NmsWorldgen.class) {   // 지형지물·구조물 레지스트리를 읽으며 만든다 — 그쪽과 같은 자물쇠
                b = CACHE.get(name);
                if (b == null || b.server() != server) CACHE.put(name, b = new Built(server, build(name)));
            }
        }
        return Optional.ofNullable(b.registry());
    }

    private static NmsMappedRegistry<Object> empty(String name) {
        ResourceKey<Registry<Object>> key = ResourceKey.createRegistryKey(ResourceLocation.parse(name));
        return new NmsMappedRegistry<>(key);
    }

    private static Registry<Object> build(String name) {
        NmsMappedRegistry<Object> r = empty(name);
        try {
            Class.forName(CODE.get(name), true, NmsBootstrapRegistries.class.getClassLoader()).getMethod("bootstrap", BootstrapContext.class).invoke(null, new Context(r));
            return r;
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.debug("{}: the vanilla bootstrap code is not usable, leaving the registry out", name, e);
            return null;
        }
    }

    private record Stems(List<ServerLevel> levels, Registry<Object> registry) {}

    private static volatile Stems stems;

    /** 차원 줄기: 월드 환경마다 처음 만든 월드의 차원 종류와 생성기(바닐라는 level.dat 의 {@code WorldGenSettings.dimensions}). */
    private static Optional<Registry<Object>> stems() {
        List<ServerLevel> levels = new java.util.ArrayList<>();
        MinecraftServer.getServer().getAllLevels().forEach(levels::add);
        Stems s = stems;
        if (s == null || !s.levels().equals(levels)) {
            NmsMappedRegistry<Object> r = empty(DIMENSION);
            for (ServerLevel level : levels) {
                ResourceLocation id = level.getTypeKey().location();
                if (!r.containsKey(id)) r.add(id, new LevelStem(level.dimensionTypeRegistration(), level.getChunkSource().getGenerator()));
            }
            stems = s = new Stems(levels, r);
        }
        return Optional.of(s.registry());
    }

    /** 바닐라 {@code RegistrySetBuilder} 의 부트스트랩 맥락 자리: 넣은 값은 곧 레지스트리의 항목이고, 다른 레지스트리는 서버 것에서 찾는다. */
    private record Context(NmsMappedRegistry<Object> into) implements BootstrapContext<Object> {

        @Override
        public Holder.Reference<Object> register(ResourceKey<Object> key, Object value, Lifecycle lifecycle) { return into.add(key.location(), value); }

        @Override
        public <S> HolderGetter<S> lookup(ResourceKey<? extends Registry<? extends S>> registry) {
            return RegistryAccess.SERVER.<S>registryOrThrow(registry).asLookup();
        }
    }
}
