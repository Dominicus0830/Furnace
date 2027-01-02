package io.papermc.paper.registry;

import io.papermc.paper.datacomponent.DataComponentType; // api-copy:import
import io.papermc.paper.registry.tag.TagKey; // api-copy:import
import net.kyori.adventure.key.Key; // api-copy:import
import net.kyori.adventure.key.KeyPattern; // api-copy:import
import org.bukkit.Art; // api-copy:import
import org.bukkit.Fluid; // api-copy:import
import org.bukkit.GameEvent; // api-copy:import
import org.bukkit.JukeboxSong; // api-copy:import
import org.bukkit.MusicInstrument; // api-copy:import
import org.bukkit.Particle; // api-copy:import
import org.bukkit.Sound; // api-copy:import
import org.bukkit.attribute.Attribute; // api-copy:import
import org.bukkit.block.Biome; // api-copy:import
import org.bukkit.block.BlockType; // api-copy:import
import org.bukkit.block.banner.PatternType; // api-copy:import
import org.bukkit.damage.DamageType; // api-copy:import
import org.bukkit.enchantments.Enchantment; // api-copy:import
import org.bukkit.entity.Cat; // api-copy:import
import org.bukkit.entity.EntityType; // api-copy:import
import org.bukkit.entity.Frog; // api-copy:import
import org.bukkit.entity.Villager; // api-copy:import
import org.bukkit.entity.Wolf; // api-copy:import
import org.bukkit.entity.memory.MemoryKey; // api-copy:import
import org.bukkit.generator.structure.Structure; // api-copy:import
import org.bukkit.generator.structure.StructureType; // api-copy:import
import org.bukkit.inventory.ItemType; // api-copy:import
import org.bukkit.inventory.MenuType; // api-copy:import
import org.bukkit.inventory.meta.trim.TrimMaterial; // api-copy:import
import org.bukkit.inventory.meta.trim.TrimPattern; // api-copy:import
import org.bukkit.map.MapCursor; // api-copy:import
import org.bukkit.potion.PotionEffectType; // api-copy:import
import org.bukkit.potion.PotionType; // api-copy:import
import static io.papermc.paper.registry.RegistryKeyImpl.create; // api-copy:import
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
    RegistryKey<org.bukkit.entity.Pig.Variant> PIG_VARIANT = RegistryKeyImpl.create("pig_variant");
    RegistryKey<org.bukkit.entity.Cow.Variant> COW_VARIANT = RegistryKeyImpl.create("cow_variant");
    RegistryKey<org.bukkit.entity.Chicken.Variant> CHICKEN_VARIANT = RegistryKeyImpl.create("chicken_variant");
    RegistryKey<org.bukkit.entity.Wolf.SoundVariant> WOLF_SOUND_VARIANT = RegistryKeyImpl.create("wolf_sound_variant");
    RegistryKey<io.papermc.paper.dialog.Dialog> DIALOG = RegistryKeyImpl.create("dialog");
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
    RegistryKey<org.bukkit.entity.memory.MemoryKey<?>> MEMORY_MODULE_TYPE = RegistryKeyImpl.create("memory_module_type");
    RegistryKey<org.bukkit.inventory.MenuType> MENU = RegistryKeyImpl.create("menu");
    RegistryKey<io.papermc.paper.datacomponent.DataComponentType> DATA_COMPONENT_TYPE = RegistryKeyImpl.create("data_component_type");

    /**
     * Constructs a new {@link TypedKey} for this registry given the typed key's key.
     *
     * @param key the key of the typed key.
     * @return the constructed typed key.
     */
    default TypedKey<T> typedKey(final Key key) {
        return TypedKey.create(this, key);
    }

    /**
     * Constructs a new {@link TypedKey} for this registry given the typed key's key.
     *
     * @param key the string representation of the key that will be passed to {@link Key#key(String)}.
     * @return the constructed typed key.
     */
    default TypedKey<T> typedKey(@KeyPattern final String key) {
        return TypedKey.create(this, key);
    }

    /**
     * Constructs a new {@link TagKey} for this registry given the tag key's key.
     *
     * @param key the key of the typed key.
     * @return the constructed tag key.
     */
    @ApiStatus.Experimental
    default TagKey<T> tagKey(final Key key) {
        return TagKey.create(this, key);
    }

    /**
     * Constructs a new {@link TagKey} for this registry given the tag key's key.
     *
     * @param key the string representation of the key that will be passed to {@link Key#key(String)}.
     * @return the constructed tag key.
     */
    @ApiStatus.Experimental
    default TagKey<T> tagKey(@KeyPattern final String key) {
        return TagKey.create(this, key);
    }
}
