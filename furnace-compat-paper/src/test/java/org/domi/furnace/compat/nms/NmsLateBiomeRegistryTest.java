package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.server.world.gen.LateBiomeTags;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * Paper 에서 바이옴 레지스트리 얼림을 풀고 바이옴을 늦게 넣는 길(Terra AwfulBukkitHacks 와 같은 순서): MappedRegistry 로 캐스팅 → frozen 필드 풀기 →
 * 바닐라 부모를 본뜬 BiomeBuilder → register → bindValue(리플렉션) → 다시 얼리기 → 부모 태그를 더해 resetTags·bindTags.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsLateBiomeRegistryTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(2);
    }

    @AfterAll
    void stop() {
        LateBiomeTags.reset();
        server.close();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Test
    void terraStyleRegistration() throws Throwable {
        WritableRegistry<Biome> reg = (WritableRegistry<Biome>) RegistryAccess.SERVER.registryOrThrow(Registries.BIOME);
        MappedRegistry<?> mapped = (MappedRegistry<?>) reg;
        var frozen = MethodHandles.privateLookupIn(MappedRegistry.class, MethodHandles.lookup()).findSetter(MappedRegistry.class, "frozen", boolean.class);

        ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("terra", "test/plains_like"));
        Biome plains = reg.get(ResourceLocation.withDefaultNamespace("plains"));
        assertNotNull(plains);
        assertThrows(IllegalStateException.class, () -> reg.register(key, plains, net.minecraft.core.RegistrationInfo.BUILT_IN));

        BiomeSpecialEffects.Builder fx = new BiomeSpecialEffects.Builder()
                .fogColor(plains.getFogColor()).waterColor(0x123456).waterFogColor(plains.getWaterFogColor()).skyColor(plains.getSkyColor())
                .grassColorModifier(plains.getSpecialEffects().getGrassColorModifier());
        plains.getAmbientMood().ifPresent(fx::ambientMoodSound);
        Biome made = new Biome.BiomeBuilder().downfall(plains.climateSettings.downfall()).temperature(plains.getBaseTemperature())
                .mobSpawnSettings(plains.getMobSettings()).generationSettings(plains.getGenerationSettings()).specialEffects(fx.build()).build();

        frozen.invoke(mapped, false);
        int before = Furnace().registries().biomes().size();
        Holder.Reference<Biome> h = reg.register(key, made, net.minecraft.core.RegistrationInfo.BUILT_IN);
        var bind = MethodHandles.privateLookupIn(Holder.Reference.class, MethodHandles.lookup())
                .findVirtual(Holder.Reference.class, "bindValue", java.lang.invoke.MethodType.methodType(void.class, Object.class));
        bind.invoke(h, made);
        frozen.invoke(mapped, true);

        // 서버 목록 끝에 붙었고, 같은 레지스트리·새로 꺼낸 레지스트리·청크 표가 같은 손잡이를 준다
        assertEquals(before, Furnace().registries().biomes().indexOf("terra:test/plains_like"));
        assertSame(h, reg.getHolder(key).orElseThrow());
        assertSame(h, NmsChunks.biome("terra:test/plains_like"));
        assertSame(h.value(), RegistryAccess.SERVER.registryOrThrow(Registries.BIOME).get(key));
        assertEquals(0x123456, Furnace().registries().biomeDefinition("terra:test/plains_like").waterColor());
        // 부모의 스폰을 물려받았다
        assertFalse(Furnace().registries().biomeDefinition("terra:test/plains_like").spawners().isEmpty());
        assertThrows(IllegalStateException.class, () -> reg.register(
                ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("terra", "test/late")), made, net.minecraft.core.RegistrationInfo.BUILT_IN));

        // 부모 태그에 넣기(Terra "tag garbage")
        Map<TagKey<Biome>, List<Holder<Biome>>> tags = new HashMap<>();
        reg.getTags().forEach(p -> tags.put(p.getFirst(), new ArrayList<>(p.getSecond().stream().toList())));
        Holder<Biome> vanilla = reg.getHolder(ResourceKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace("plains"))).orElseThrow();
        vanilla.tags().forEach(t -> tags.computeIfAbsent(t, k -> new ArrayList<>()).add(h));
        reg.resetTags();
        reg.bindTags(Map.copyOf(tags));
        TagKey<Biome> village = TagKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace("has_structure/village_plains"));
        assertTrue(h.is(village));
        assertTrue(Furnace().registries().biomeTags().get("minecraft:has_structure/village_plains").contains("terra:test/plains_like"));
    }

    private static org.domi.furnace.api.internal.Internals Furnace() { return org.domi.furnace.api.Furnace.server().internals(); }
}
