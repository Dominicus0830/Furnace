package io.papermc.paper.registry;

import net.kyori.adventure.key.Keyed;
import org.jetbrains.annotations.ApiStatus;

/**
 * Paper API: 레지스트리의 키. 호환 계층에 값 형식이 있는 레지스트리만 상수로 둔다(Paper 1.21.1 상수 29개를 모두 둔다 — 값 형식이 없는 것은 표 없이 상수만) — 없는 것(구조물·피해 형식·악기·메뉴 …)은 상수 자체가 없어
 * 그 필드를 읽는 플러그인은 NoSuchFieldError 로 그 자리에서 멈춘다(엉뚱한 키를 주지 않는다).
 */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public sealed interface RegistryKey<T> extends Keyed permits RegistryKeyImpl {

    RegistryKey<org.bukkit.GameEvent> GAME_EVENT = RegistryKeyImpl.create("game_event");
    RegistryKey<org.bukkit.potion.PotionEffectType> MOB_EFFECT = RegistryKeyImpl.create("mob_effect");
    RegistryKey<org.bukkit.block.BlockType> BLOCK = RegistryKeyImpl.create("block");
    RegistryKey<org.bukkit.inventory.ItemType> ITEM = RegistryKeyImpl.create("item");
    RegistryKey<org.bukkit.entity.Cat.Type> CAT_VARIANT = RegistryKeyImpl.create("cat_variant");
    RegistryKey<org.bukkit.entity.Villager.Profession> VILLAGER_PROFESSION = RegistryKeyImpl.create("villager_profession");
    RegistryKey<org.bukkit.entity.Villager.Type> VILLAGER_TYPE = RegistryKeyImpl.create("villager_type");
    RegistryKey<org.bukkit.block.Biome> BIOME = RegistryKeyImpl.create("worldgen/biome");
    RegistryKey<org.bukkit.inventory.meta.trim.TrimMaterial> TRIM_MATERIAL = RegistryKeyImpl.create("trim_material");
    RegistryKey<org.bukkit.inventory.meta.trim.TrimPattern> TRIM_PATTERN = RegistryKeyImpl.create("trim_pattern");
    RegistryKey<org.bukkit.entity.Wolf.Variant> WOLF_VARIANT = RegistryKeyImpl.create("wolf_variant");
    RegistryKey<org.bukkit.generator.structure.Structure> STRUCTURE = RegistryKeyImpl.create("worldgen/structure");
    RegistryKey<org.bukkit.generator.structure.StructureType> STRUCTURE_TYPE = RegistryKeyImpl.create("worldgen/structure_type");
    RegistryKey<org.bukkit.enchantments.Enchantment> ENCHANTMENT = RegistryKeyImpl.create("enchantment");
    RegistryKey<org.bukkit.block.banner.PatternType> BANNER_PATTERN = RegistryKeyImpl.create("banner_pattern");
    RegistryKey<org.bukkit.Art> PAINTING_VARIANT = RegistryKeyImpl.create("painting_variant");
    RegistryKey<org.bukkit.attribute.Attribute> ATTRIBUTE = RegistryKeyImpl.create("attribute");
    RegistryKey<org.bukkit.entity.EntityType> ENTITY_TYPE = RegistryKeyImpl.create("entity_type");
    RegistryKey<org.bukkit.Particle> PARTICLE_TYPE = RegistryKeyImpl.create("particle_type");
    RegistryKey<org.bukkit.potion.PotionType> POTION = RegistryKeyImpl.create("potion");
    RegistryKey<org.bukkit.Sound> SOUND_EVENT = RegistryKeyImpl.create("sound_event");
    RegistryKey<org.bukkit.Fluid> FLUID = RegistryKeyImpl.create("fluid");
    RegistryKey<org.bukkit.damage.DamageType> DAMAGE_TYPE = RegistryKeyImpl.create("damage_type");
    RegistryKey<org.bukkit.MusicInstrument> INSTRUMENT = RegistryKeyImpl.create("instrument");
    RegistryKey<org.bukkit.JukeboxSong> JUKEBOX_SONG = RegistryKeyImpl.create("jukebox_song");
    RegistryKey<org.bukkit.entity.Frog.Variant> FROG_VARIANT = RegistryKeyImpl.create("frog_variant");
    RegistryKey<org.bukkit.map.MapCursor.Type> MAP_DECORATION_TYPE = RegistryKeyImpl.create("map_decoration_type");
    /** 값 형식(MemoryKey)의 레지스트리 표는 아직 없다 — 상수만 있어 필드를 읽는 플러그인이 NoSuchFieldError 로 멈추지 않는다. */
    RegistryKey<org.bukkit.entity.memory.MemoryKey<?>> MEMORY_MODULE_TYPE = RegistryKeyImpl.create("memory_module_type");
    /** Paper 는 org.bukkit.inventory.MenuType 값이다. 이 계층엔 그 형식이 없어 값 형식을 Keyed 로 둔다(상수만 — 레지스트리 표 없음). */
    RegistryKey<org.bukkit.Keyed> MENU = RegistryKeyImpl.create("menu");
}
