package io.papermc.paper.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.Keyed;
import org.bukkit.Registry;

/**
 * Paper PaperRegistries 자리: API 의 RegistryKey ↔ 서버 레지스트리 id(Furnace 문자열 "minecraft:block") ↔ Bukkit 레지스트리 표.
 * 호환 계층에 값 형식이 있는 레지스트리만 든다(RegistryKey 상수와 같은 목록).
 */
public final class PaperRegistries {

    /** 표 한 줄. */
    public record Entry<T extends Keyed>(RegistryKey<T> apiKey, String serverId, Class<T> type, Supplier<Registry<T>> registry) {}

    private static final Map<RegistryKey<?>, Entry<?>> BY_KEY = new IdentityHashMap<>();
    private static final List<Entry<?>> ALL = new ArrayList<>();

    private static <T extends Keyed> void add(final RegistryKey<T> key, final Class<T> type, final Supplier<Registry<T>> registry) {
        final Entry<T> e = new Entry<>(key, key.key().asString(), type, registry);
        BY_KEY.put(key, e);
        ALL.add(e);
    }

    static {
        add(RegistryKey.GAME_EVENT, org.bukkit.GameEvent.class, () -> Registry.GAME_EVENT);
        add(RegistryKey.MOB_EFFECT, org.bukkit.potion.PotionEffectType.class, () -> Registry.EFFECT);
        add(RegistryKey.BLOCK, org.bukkit.block.BlockType.class, () -> Registry.BLOCK);
        add(RegistryKey.ITEM, org.bukkit.inventory.ItemType.class, () -> Registry.ITEM);
        add(RegistryKey.CAT_VARIANT, org.bukkit.entity.Cat.Type.class, () -> Registry.CAT_VARIANT);
        add(RegistryKey.VILLAGER_PROFESSION, org.bukkit.entity.Villager.Profession.class, () -> Registry.VILLAGER_PROFESSION);
        add(RegistryKey.VILLAGER_TYPE, org.bukkit.entity.Villager.Type.class, () -> Registry.VILLAGER_TYPE);
        add(RegistryKey.BIOME, org.bukkit.block.Biome.class, () -> Registry.BIOME);
        add(RegistryKey.TRIM_MATERIAL, org.bukkit.inventory.meta.trim.TrimMaterial.class, () -> Registry.TRIM_MATERIAL);
        add(RegistryKey.TRIM_PATTERN, org.bukkit.inventory.meta.trim.TrimPattern.class, () -> Registry.TRIM_PATTERN);
        add(RegistryKey.PIG_VARIANT, org.bukkit.entity.Pig.Variant.class, () -> Registry.PIG_VARIANT);
        add(RegistryKey.COW_VARIANT, org.bukkit.entity.Cow.Variant.class, () -> Registry.COW_VARIANT);
        add(RegistryKey.CHICKEN_VARIANT, org.bukkit.entity.Chicken.Variant.class, () -> Registry.CHICKEN_VARIANT);
        add(RegistryKey.WOLF_SOUND_VARIANT, org.bukkit.entity.Wolf.SoundVariant.class, () -> Registry.WOLF_SOUND_VARIANT);
        add(RegistryKey.WOLF_VARIANT, org.bukkit.entity.Wolf.Variant.class, () -> Registry.WOLF_VARIANT);
        add(RegistryKey.STRUCTURE, org.bukkit.generator.structure.Structure.class, () -> Registry.STRUCTURE);
        add(RegistryKey.STRUCTURE_TYPE, org.bukkit.generator.structure.StructureType.class, () -> Registry.STRUCTURE_TYPE);
        add(RegistryKey.ENCHANTMENT, org.bukkit.enchantments.Enchantment.class, () -> Registry.ENCHANTMENT);
        add(RegistryKey.BANNER_PATTERN, org.bukkit.block.banner.PatternType.class, () -> Registry.BANNER_PATTERN);
        add(RegistryKey.PAINTING_VARIANT, org.bukkit.Art.class, () -> Registry.ART);
        add(RegistryKey.ATTRIBUTE, org.bukkit.attribute.Attribute.class, () -> Registry.ATTRIBUTE);
        add(RegistryKey.ENTITY_TYPE, org.bukkit.entity.EntityType.class, () -> Registry.ENTITY_TYPE);
        add(RegistryKey.PARTICLE_TYPE, org.bukkit.Particle.class, () -> Registry.PARTICLE_TYPE);
        add(RegistryKey.POTION, org.bukkit.potion.PotionType.class, () -> Registry.POTION);
        add(RegistryKey.SOUND_EVENT, org.bukkit.Sound.class, () -> Registry.SOUNDS);
        add(RegistryKey.FLUID, org.bukkit.Fluid.class, () -> Registry.FLUID);
        add(RegistryKey.DAMAGE_TYPE, org.bukkit.damage.DamageType.class, () -> Registry.DAMAGE_TYPE);
        add(RegistryKey.INSTRUMENT, org.bukkit.MusicInstrument.class, () -> Registry.INSTRUMENT);
        add(RegistryKey.JUKEBOX_SONG, org.bukkit.JukeboxSong.class, () -> Registry.JUKEBOX_SONG);
        add(RegistryKey.DATA_COMPONENT_TYPE, io.papermc.paper.datacomponent.DataComponentType.class, () -> Registry.DATA_COMPONENT_TYPE);
        add(RegistryKey.MENU, org.bukkit.inventory.MenuType.class, () -> Registry.MENU);
        add(RegistryKey.DIALOG, io.papermc.paper.dialog.Dialog.class, () -> Registry.DIALOG);
        addMemory();
        add(RegistryKey.FROG_VARIANT, org.bukkit.entity.Frog.Variant.class, () -> Registry.FROG_VARIANT);
        add(RegistryKey.MAP_DECORATION_TYPE, org.bukkit.map.MapCursor.Type.class, () -> Registry.MAP_DECORATION_TYPE);
    }

    /** MemoryKey 는 제네릭 형식이라 형식 확인 없이 더한다(Paper 의 Registry.MEMORY_MODULE_TYPE 도 원시 형식이다). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addMemory() {
        add((RegistryKey) RegistryKey.MEMORY_MODULE_TYPE, (Class) org.bukkit.entity.memory.MemoryKey.class, () -> (Registry) Registry.MEMORY_MODULE_TYPE);
    }

    private PaperRegistries() {}

    /** 표 전체(RegistryKey 상수 순서). */
    public static List<Entry<?>> all() { return Collections.unmodifiableList(ALL); }

    /** 키의 표 줄(상수가 아닌 키면 null). */
    @SuppressWarnings("unchecked")
    public static <T extends Keyed> Entry<T> entry(final RegistryKey<T> key) { return (Entry<T>) BY_KEY.get(key); }

    /** 키의 표 줄(형식 검사 없이 — 와일드카드 키용). 상수가 아닌 키면 null. */
    public static Entry<?> entryOrNull(final RegistryKey<?> key) { return BY_KEY.get(key); }

    /** 서버 레지스트리 id("minecraft:block")의 표 줄(없으면 null). */
    public static Entry<?> entryByServerId(final String serverId) {
        for (final Entry<?> e : ALL) if (e.serverId().equals(serverId)) return e;
        return null;
    }

    /** 키 → 서버 레지스트리 id. 표에 없으면 IllegalArgumentException. */
    public static String serverId(final RegistryKey<?> key) {
        final Entry<?> e = BY_KEY.get(key);
        if (e == null) throw new IllegalArgumentException(key + " doesn't have an mc registry ResourceKey");
        return e.serverId();
    }

    private static final RegistryAccess ACCESS = new RegistryAccess() {
        @Override
        public <T extends Keyed> Registry<T> getRegistry(final Class<T> type) {
            for (final Entry<?> e : ALL) {
                if (e.type() == type) {
                    @SuppressWarnings("unchecked") final Registry<T> r = (Registry<T>) e.registry().get();
                    return r;
                }
            }
            throw new IllegalArgumentException(type + " is not a valid registry type");
        }

        @Override
        public <T extends Keyed> Registry<T> getRegistry(final RegistryKey<T> key) {
            final Entry<T> e = entry(key);
            if (e == null) throw new IllegalArgumentException(key + " is not a valid registry key");
            return e.registry().get();
        }
    };

    static RegistryAccess access() { return ACCESS; }
}
