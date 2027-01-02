package org.domi.furnace.compat.nms;

import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;

/**
 * 서버의 레지스트리 묶음 shim({@link RegistryAccess#SERVER}, N2b-6). 키 이름으로 {@link Registry} 를 꺼낸다 —
 * 블록·아이템·유체·소리·상태 효과·지도 표시 종류·주민 종류·직업·고양이/개구리 무늬(내장), 늑대·그림 무늬(데이터 팩, {@link NmsVariants}), 피해 형식(데이터 팩, {@link NmsDamageTypes}), 마법 부여(데이터 팩, {@link NmsEnchantments}), 차원 타입({@link NmsDimensionTypes}), 바이옴({@link NmsBiomes}), 설정된/배치된 지형지물·구조물·설정된 카버({@link NmsWorldgen}),
 * 그 밖의 내장 레지스트리(속성·데이터 성분·블록 엔티티 종류·청크 단계·관심 지점 — 바닐라처럼 내장 레지스트리 전부가 보인다),
 * 다시 읽히는 전리품 표·조건·아이템 수정자({@link NmsLootRegistries}), 값 클래스가 Paper 몸통에만 있는 데이터 팩 레지스트리({@link NmsDataDrivenRegistries}).
 * 그 밖의 키는 비어 있다({@code lookupOrThrow} 는 바닐라 문구 {@code Missing registry: …} 로 던진다).
 */
public final class NmsRegistryAccess implements RegistryAccess.Frozen {

    private static final java.util.List<ResourceKey<? extends Registry<?>>> KEYS = java.util.List.of(
            Registries.BLOCK, Registries.ITEM, Registries.ENTITY_TYPE, Registries.FLUID, Registries.SOUND_EVENT, Registries.MOB_EFFECT, Registries.MAP_DECORATION_TYPE,
            Registries.VILLAGER_TYPE, Registries.VILLAGER_PROFESSION, Registries.CAT_VARIANT, Registries.FROG_VARIANT, Registries.WOLF_VARIANT, Registries.PAINTING_VARIANT, Registries.DAMAGE_TYPE, Registries.ENCHANTMENT,
            Registries.DIMENSION_TYPE, Registries.BIOME, Registries.CONFIGURED_FEATURE, Registries.PLACED_FEATURE, Registries.STRUCTURE, Registries.CONFIGURED_CARVER, NmsWorldgen.PROCESSOR_LIST,
            Registries.ATTRIBUTE, Registries.DATA_COMPONENT_TYPE, Registries.BLOCK_ENTITY_TYPE, Registries.CHUNK_STATUS, Registries.POINT_OF_INTEREST_TYPE);

    /** 다시 읽히는 층(바닐라 RegistryLayer.RELOADABLE — 서버 registryAccess 에 함께 보인다, {@link NmsLootRegistries}). */
    private static final java.util.List<ResourceKey<? extends Registry<?>>> RELOADABLE = java.util.List.of(
            ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace("loot_table")),
            ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace("predicate")),
            ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace("item_modifier")));

    @SuppressWarnings("unchecked")
    @Override
    public <E> Optional<Registry<E>> lookup(ResourceKey<? extends Registry<? extends E>> key) {
        if (key == null) return Optional.empty();
        Registry<?> r = switch (key.location().toString()) {
            case "minecraft:block" -> BuiltInRegistries.BLOCK;
            case "minecraft:item" -> BuiltInRegistries.ITEM;
            case "minecraft:entity_type" -> BuiltInRegistries.ENTITY_TYPE;
            case "minecraft:fluid" -> BuiltInRegistries.FLUID;
            case "minecraft:sound_event" -> BuiltInRegistries.SOUND_EVENT;
            case "minecraft:mob_effect" -> BuiltInRegistries.MOB_EFFECT;
            case "minecraft:map_decoration_type" -> BuiltInRegistries.MAP_DECORATION_TYPE;
            case "minecraft:villager_type" -> BuiltInRegistries.VILLAGER_TYPE;
            case "minecraft:villager_profession" -> BuiltInRegistries.VILLAGER_PROFESSION;
            case "minecraft:cat_variant" -> NmsVariants.cats();
            case "minecraft:frog_variant" -> NmsVariants.frogs();
            case "minecraft:wolf_variant" -> NmsVariants.wolves();
            case "minecraft:painting_variant" -> NmsVariants.paintings();
            case "minecraft:damage_type" -> NmsDamageTypes.registry();
            case "minecraft:enchantment" -> NmsEnchantments.registry();
            case "minecraft:dimension_type" -> NmsDimensionTypes.registry();
            case "minecraft:worldgen/biome" -> NmsBiomes.registry();
            case "minecraft:worldgen/configured_feature" -> NmsWorldgen.configuredFeatures();
            case "minecraft:worldgen/placed_feature" -> NmsWorldgen.placedFeatures();
            case "minecraft:worldgen/structure" -> NmsWorldgen.structures();
            case "minecraft:worldgen/configured_carver" -> NmsWorldgen.configuredCarvers();
            case "minecraft:worldgen/processor_list" -> NmsWorldgen.processorLists();
            // 바닐라 서버 묶음의 STATIC 층은 내장 레지스트리 전부다 — 호환 계층에 있는 내장 레지스트리는 모두 여기서도 보인다(T-264 P4)
            case "minecraft:attribute" -> BuiltInRegistries.ATTRIBUTE;
            case "minecraft:data_component_type" -> BuiltInRegistries.DATA_COMPONENT_TYPE;
            case "minecraft:block_entity_type" -> BuiltInRegistries.BLOCK_ENTITY_TYPE;
            case "minecraft:chunk_status" -> BuiltInRegistries.CHUNK_STATUS;
            case "minecraft:point_of_interest_type" -> BuiltInRegistries.POINT_OF_INTEREST_TYPE;
            case "minecraft:loot_table", "minecraft:predicate", "minecraft:item_modifier" -> NmsLootRegistries.registry(key.location().toString());
            case "minecraft:chat_type", "minecraft:banner_pattern", "minecraft:trim_material", "minecraft:trim_pattern", "minecraft:wolf_sound_variant", "minecraft:pig_variant",
                    "minecraft:cow_variant", "minecraft:chicken_variant", "minecraft:dialog", "minecraft:trial_spawner", "minecraft:jukebox_song", "minecraft:instrument", "minecraft:worldgen/structure_set",
                    "minecraft:worldgen/template_pool", "minecraft:worldgen/noise_settings", "minecraft:worldgen/noise", "minecraft:worldgen/density_function",
                    "minecraft:worldgen/multi_noise_biome_source_parameter_list" ->
                    NmsDataDrivenRegistries.registry(key.location().toString()).orElse(null);
            case "minecraft:worldgen/world_preset", "minecraft:worldgen/flat_level_generator_preset", "minecraft:enchantment_provider", "minecraft:dimension" ->
                    NmsBootstrapRegistries.registry(key.location().toString()).orElse(null);
            default -> builtIn().get(key.location().toString());
        };
        return Optional.ofNullable((Registry<E>) r);
    }

    private static volatile java.util.Map<String, Registry<?>> builtIn;

    /**
     * 위에 없는 내장 레지스트리(바닐라 서버 묶음의 STATIC 층 = BuiltInRegistries 전부): BuiltInRegistries 의 레지스트리 정적 필드를 이름으로.
     * 손 shim 에 없는 필드(게임 이벤트 등)는 전체 껍데기가 Paper 부트스트랩으로 채운 것이라 이름으로 찾는다. 값이 빈 필드는 건너뛴다.
     */
    private static java.util.Map<String, Registry<?>> builtIn() {
        var m = builtIn;
        if (m != null) return m;
        java.util.Map<String, Registry<?>> out = new java.util.HashMap<>();
        for (java.lang.reflect.Field f : net.minecraft.core.registries.BuiltInRegistries.class.getFields()) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) || !Registry.class.isAssignableFrom(f.getType())) continue;
            try {
                Registry<?> r = (Registry<?>) f.get(null);
                if (r != null) out.putIfAbsent(r.key().location().toString(), r);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                // 필드 값이 없거나(조각이 던짐) 읽기 실패 — 그 레지스트리는 없는 것으로
            }
        }
        builtIn = m = java.util.Map.copyOf(out);
        return m;
    }

    @Override
    public Stream<RegistryEntry<?>> registries() {
        // 값 클래스가 Paper 몸통에만 있는 데이터 팩 레지스트리는 전체 껍데기에서만 있다(NmsDataDrivenRegistries)
        Stream<ResourceKey<? extends Registry<?>>> dataDriven = Stream.concat(NmsDataDrivenRegistries.ORDER.stream().filter(n -> NmsDataDrivenRegistries.registry(n).isPresent()),
                        NmsBootstrapRegistries.LISTED.stream().filter(n -> NmsBootstrapRegistries.registry(n).isPresent()))
                .map(n -> ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.parse(n)));
        return Stream.of(KEYS.stream(), dataDriven, RELOADABLE.stream()).flatMap(x -> x).<RegistryEntry<?>>map(this::entry);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private RegistryEntry<?> entry(ResourceKey<? extends Registry<?>> k) {
        Registry r = (Registry) ((Optional) this.lookup((ResourceKey) k)).orElseThrow();
        return new RegistryEntry(k, r);
    }

    @Override
    public String toString() { return "RegistryAccess[Furnace]"; }
}
