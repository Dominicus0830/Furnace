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

        ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, new ResourceLocation("terra", "test/plains_like"));
        Biome plains = reg.get(new ResourceLocation("plains"));
        assertNotNull(plains);
        assertThrows(IllegalStateException.class, () -> reg.register(key, plains, com.mojang.serialization.Lifecycle.stable()));

        BiomeSpecialEffects.Builder fx = new BiomeSpecialEffects.Builder()
                .fogColor(plains.getFogColor()).waterColor(0x123456).waterFogColor(plains.getWaterFogColor()).skyColor(plains.getSkyColor())
                .grassColorModifier(plains.getSpecialEffects().getGrassColorModifier());
        plains.getAmbientMood().ifPresent(fx::ambientMoodSound);
        Biome made = new Biome.BiomeBuilder().downfall(plains.climateSettings.downfall()).temperature(plains.getBaseTemperature())
                .mobSpawnSettings(plains.getMobSettings()).generationSettings(plains.getGenerationSettings()).specialEffects(fx.build()).build();

        frozen.invoke(mapped, false);
        int before = Furnace().registries().biomes().size();
        Holder.Reference<Biome> h = reg.register(key, made, com.mojang.serialization.Lifecycle.stable());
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
                ResourceKey.create(Registries.BIOME, new ResourceLocation("terra", "test/late")), made, com.mojang.serialization.Lifecycle.stable()));

        // 부모 태그에 넣기(Terra "tag garbage")
        Map<TagKey<Biome>, List<Holder<Biome>>> tags = new HashMap<>();
        reg.getTags().forEach(p -> tags.put(p.getFirst(), new ArrayList<>(p.getSecond().stream().toList())));
        Holder<Biome> vanilla = reg.getHolder(ResourceKey.create(Registries.BIOME, new ResourceLocation("plains"))).orElseThrow();
        vanilla.tags().forEach(t -> tags.computeIfAbsent(t, k -> new ArrayList<>()).add(h));
        reg.resetTags();
        reg.bindTags(Map.copyOf(tags));
        TagKey<Biome> village = TagKey.create(Registries.BIOME, new ResourceLocation("has_structure/village_plains"));
        assertTrue(h.is(village));
        assertTrue(Furnace().registries().biomeTags().get("minecraft:has_structure/village_plains").contains("terra:test/plains_like"));
    }

    /** Terra 6.6: 얼어 있는 채로 필드 byKey 를 읽어 손잡이를 모으고, 태그 묶음의 bind 와 손잡이의 bindTags 로 태그를 다시 묶는다. */
    @SuppressWarnings("unchecked")
    @Test
    void tagsReboundThroughFieldsAndNamedSets() throws Throwable {
        LateBiomeTags.reset();
        Registry<Biome> reg = RegistryAccess.SERVER.registryOrThrow(Registries.BIOME);
        Map<ResourceKey<Biome>, Holder.Reference<Biome>> byKey = (Map<ResourceKey<Biome>, Holder.Reference<Biome>>) field(reg, "byKey");
        assertEquals(reg.size(), byKey.size());
        Map<Holder.Reference<Biome>, List<TagKey<Biome>>> perHolder = new java.util.IdentityHashMap<>();
        byKey.values().forEach(h -> perHolder.put(h, new ArrayList<>()));
        reg.holders().forEach(h -> assertTrue(perHolder.containsKey(h), "byKey 와 목록이 같은 손잡이 객체를 준다"));
        Biome plains = reg.get(new ResourceLocation("plains"));
        Holder.Reference<Biome> h = reg.getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, new ResourceLocation("plains"))).orElseThrow();
        assertSame(h, byKey.get(h.key()));
        assertSame(h, ((Map<Biome, ?>) field(reg, "byValue")).get(plains));
        assertSame(h, ((Map<ResourceLocation, ?>) field(reg, "byLocation")).get(h.key().location()));
        assertSame(h, ((List<?>) field(reg, "byId")).get(reg.getId(plains)));
        assertEquals(reg.getId(plains), ((it.unimi.dsi.fastutil.objects.Reference2IntMap<Biome>) field(reg, "toId")).getInt(plains));
        assertThrows(UnsupportedOperationException.class, () -> byKey.remove(h.key()));

        Map<TagKey<Biome>, List<Holder<Biome>>> tags = new HashMap<>();
        reg.getTags().forEach(p -> tags.put(p.getFirst(), new ArrayList<>(p.getSecond().stream().toList())));
        assertEquals(tags.keySet(), ((Map<?, ?>) field(reg, "tags")).keySet());
        TagKey<Biome> village = TagKey.create(Registries.BIOME, new ResourceLocation("has_structure/village_plains"));
        Holder<Biome> ocean = reg.getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, new ResourceLocation("ocean"))).orElseThrow();
        assertFalse(ocean.is(village));
        tags.get(village).add(ocean);

        var lookup = MethodHandles.privateLookupIn(net.minecraft.core.HolderSet.Named.class, MethodHandles.lookup());
        var bind = lookup.findVirtual(net.minecraft.core.HolderSet.Named.class, "bind", java.lang.invoke.MethodType.methodType(void.class, List.class));
        var bindTags = MethodHandles.privateLookupIn(Holder.Reference.class, MethodHandles.lookup())
                .findVirtual(Holder.Reference.class, "bindTags", java.lang.invoke.MethodType.methodType(void.class, java.util.Collection.class));
        for (var named : reg.getTags().toList()) bind.invoke(named.getSecond(), List.of());
        for (var each : byKey.values()) bindTags.invoke(each, java.util.Set.of());
        assertFalse(h.is(village));
        assertTrue(Furnace().registries().biomeTags().get("minecraft:has_structure/village_plains").isEmpty());

        for (var e : tags.entrySet()) {
            bind.invoke(reg.getTag(e.getKey()).orElseThrow(), e.getValue());
            e.getValue().forEach(x -> perHolder.get(x).add(e.getKey()));
        }
        for (var e : perHolder.entrySet()) bindTags.invoke(e.getKey(), e.getValue());
        assertTrue(h.is(village));
        assertTrue(ocean.is(village));
        assertTrue(Furnace().registries().biomeTags().get("minecraft:has_structure/village_plains").containsAll(List.of("minecraft:plains", "minecraft:ocean")));
        // 서버 태그와 같게 묶인 손잡이는 서버 태그를 계속 본다
        LateBiomeTags.reset();
        assertFalse(ocean.is(village));
        assertTrue(h.is(village));

        // 서버가 바꿀 수 없는 레지스트리의 태그: 같은 내용이면 받고, 바꾸려 하면 조용히 넘기지 않는다
        var item = RegistryAccess.SERVER.registryOrThrow(Registries.ITEM).getTags().map(com.mojang.datafixers.util.Pair::getSecond).filter(t -> t.size() > 0).findFirst().orElseThrow();
        bind.invoke(item, item.stream().toList());
        assertThrows(UnsupportedOperationException.class, () -> bind.invoke(item, List.of()));
    }

    private static Object field(Object registry, String name) throws ReflectiveOperationException {
        var f = MappedRegistry.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(registry);
    }

    private static org.domi.furnace.api.internal.Internals Furnace() { return org.domi.furnace.api.Furnace.server().internals(); }
}
