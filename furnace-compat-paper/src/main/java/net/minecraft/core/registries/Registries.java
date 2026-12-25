package net.minecraft.core.registries;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * 레지스트리 키(Mojang 이름 shim, N0). 키만 있다 — 레지스트리 자체는 {@link BuiltInRegistries} 가 가진 것(블록·아이템)만 꺼낼 수 있다.
 * 값 타입 shim 이 아직 없는 레지스트리는 값 타입을 {@code Object} 로 두었다(바이트코드 설명자는 ResourceKey 하나라 바닐라로 컴파일한 플러그인과 링크된다).
 * 키 이름은 Furnace 내장·동기화 레지스트리 목록(registries/*.txt)에 있는 것, dimension(바닐라 DIMENSION·LEVEL_STEM, 같은 키), 월드젠(CONFIGURED_FEATURE·PLACED_FEATURE·STRUCTURE·CONFIGURED_CARVER)만 두었다.
 */
public final class Registries {

    private Registries() {}

    public static final ResourceKey<Registry<Block>> BLOCK = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("block"));
    public static final ResourceKey<Registry<Item>> ITEM = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("item"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.EntityType<?>>> ENTITY_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("entity_type"));
    public static final ResourceKey<Registry<net.minecraft.world.level.material.Fluid>> FLUID = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("fluid"));
    public static final ResourceKey<Registry<Object>> GAME_EVENT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("game_event"));
    public static final ResourceKey<Registry<Object>> INSTRUMENT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("instrument"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.animal.CatVariant>> CAT_VARIANT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("cat_variant"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.animal.FrogVariant>> FROG_VARIANT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("frog_variant"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.npc.VillagerType>> VILLAGER_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("villager_type"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.npc.VillagerProfession>> VILLAGER_PROFESSION = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("villager_profession"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.ai.village.poi.PoiType>> POINT_OF_INTEREST_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("point_of_interest_type"));
    public static final ResourceKey<Registry<net.minecraft.core.component.DataComponentType<?>>> DATA_COMPONENT_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("data_component_type"));
    public static final ResourceKey<Registry<Object>> POTION = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("potion"));
    public static final ResourceKey<Registry<net.minecraft.world.effect.MobEffect>> MOB_EFFECT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("mob_effect"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.ai.attributes.Attribute>> ATTRIBUTE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("attribute"));
    public static final ResourceKey<Registry<net.minecraft.sounds.SoundEvent>> SOUND_EVENT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("sound_event"));
    public static final ResourceKey<Registry<net.minecraft.world.level.block.entity.BlockEntityType<?>>> BLOCK_ENTITY_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("block_entity_type"));
    public static final ResourceKey<Registry<net.minecraft.world.level.saveddata.maps.MapDecorationType>> MAP_DECORATION_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("map_decoration_type"));
    public static final ResourceKey<Registry<Object>> ARMOR_MATERIAL = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("armor_material"));
    public static final ResourceKey<Registry<net.minecraft.world.inventory.MenuType<?>>> MENU = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("menu"));
    public static final ResourceKey<Registry<Object>> STAT_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("stat_type"));
    public static final ResourceKey<Registry<Object>> CUSTOM_STAT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("custom_stat"));
    public static final ResourceKey<Registry<Object>> BANNER_PATTERN = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("banner_pattern"));
    public static final ResourceKey<Registry<Object>> CHAT_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("chat_type"));
    public static final ResourceKey<Registry<net.minecraft.world.damagesource.DamageType>> DAMAGE_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("damage_type"));
    public static final ResourceKey<Registry<net.minecraft.world.level.dimension.DimensionType>> DIMENSION_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("dimension_type"));
    public static final ResourceKey<Registry<net.minecraft.world.item.enchantment.Enchantment>> ENCHANTMENT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("enchantment"));
    public static final ResourceKey<Registry<Object>> JUKEBOX_SONG = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("jukebox_song"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.decoration.PaintingVariant>> PAINTING_VARIANT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("painting_variant"));
    public static final ResourceKey<Registry<Object>> TRIM_MATERIAL = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("trim_material"));
    public static final ResourceKey<Registry<Object>> TRIM_PATTERN = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("trim_pattern"));
    public static final ResourceKey<Registry<net.minecraft.world.entity.animal.WolfVariant>> WOLF_VARIANT = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("wolf_variant"));
    public static final ResourceKey<Registry<net.minecraft.world.level.biome.Biome>> BIOME = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/biome"));
    public static final ResourceKey<Registry<net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver<?>>> CONFIGURED_CARVER = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/configured_carver"));
    public static final ResourceKey<Registry<net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?, ?>>> CONFIGURED_FEATURE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/configured_feature"));
    public static final ResourceKey<Registry<net.minecraft.world.level.levelgen.placement.PlacedFeature>> PLACED_FEATURE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/placed_feature"));
    public static final ResourceKey<Registry<net.minecraft.world.level.levelgen.structure.Structure>> STRUCTURE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/structure"));
    public static final ResourceKey<Registry<net.minecraft.world.level.Level>> DIMENSION = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("dimension"));
    public static final ResourceKey<Registry<net.minecraft.core.particles.ParticleType<?>>> PARTICLE_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("particle_type"));
    public static final ResourceKey<Registry<net.minecraft.world.item.crafting.Recipe<?>>> RECIPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("recipe"));
    public static final ResourceKey<Registry<net.minecraft.world.level.storage.loot.LootTable>> LOOT_TABLE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("loot_table"));
    public static final ResourceKey<Registry<Object>> COMMAND_ARGUMENT_TYPE = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("command_argument_type"));
    public static final ResourceKey<Registry<net.minecraft.world.level.chunk.status.ChunkStatus>> CHUNK_STATUS = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("chunk_status"));
    public static final ResourceKey<Registry<Object>> LEVEL_STEM = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("dimension"));
}
