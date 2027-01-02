package org.bukkit;

import org.jspecify.annotations.NullMarked; // api-copy:import
import org.jspecify.annotations.Nullable; // api-copy:import
import com.google.common.base.Preconditions; // api-copy:import
import com.google.common.base.Predicates; // api-copy:import
import com.google.common.collect.ImmutableMap; // api-copy:import
import com.google.common.collect.Iterables; // api-copy:import
import io.papermc.paper.datacomponent.DataComponentType; // api-copy:import
import io.papermc.paper.registry.RegistryAccess; // api-copy:import
import io.papermc.paper.registry.RegistryKey; // api-copy:import
import io.papermc.paper.registry.TypedKey; // api-copy:import
import io.papermc.paper.registry.tag.Tag; // api-copy:import
import io.papermc.paper.registry.tag.TagKey; // api-copy:import
import java.util.Collection; // api-copy:import
import java.util.Objects; // api-copy:import
import net.kyori.adventure.key.Key; // api-copy:import
import org.bukkit.advancement.Advancement; // api-copy:import
import org.bukkit.block.BlockType; // api-copy:import
import org.bukkit.block.banner.PatternType; // api-copy:import
import org.bukkit.boss.KeyedBossBar; // api-copy:import
import org.bukkit.damage.DamageType; // api-copy:import
import org.bukkit.entity.Cat; // api-copy:import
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
import org.bukkit.loot.LootTables; // api-copy:import
import org.bukkit.map.MapCursor; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Biome;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

/**
 * 키로 찾는 값 목록(1.21.1 Bukkit·Paper 의 Registry). 이 호환 계층에 값 타입이 있는 레지스트리만 상수로 둔다 — 없는 것(구조물·변종 등)은
 * 상수 자체가 없어 그 필드를 읽는 플러그인은 NoSuchFieldError 로 그 자리에서 멈춘다(엉뚱한 빈 목록을 주지 않는다).
 */
public interface Registry<T extends Keyed> extends Iterable<T> {

    /** 전리품 표(바닐라 이름 목록). */
    Registry<org.bukkit.loot.LootTables> LOOT_TABLES = new SimpleRegistry<>(org.bukkit.loot.LootTables.class);

    /** 통계. */
    Registry<Statistic> STATISTIC = new SimpleRegistry<>(Statistic.class);

    default T get(net.kyori.adventure.key.Key key) {
        return key instanceof NamespacedKey k ? get(k) : get(new NamespacedKey(key.namespace(), key.value()));
    }

    default T get(io.papermc.paper.registry.TypedKey<T> key) { return get(key.key()); }

    default T getOrThrow(net.kyori.adventure.key.Key key) {
        T value = get(key);
        if (value == null) throw new java.util.NoSuchElementException("No value for " + key + " in " + this);
        return value;
    }

    default T getOrThrow(io.papermc.paper.registry.TypedKey<T> key) { return getOrThrow(key.key()); }

    /** 그림 변종. */
    Registry<Art> ART = org.domi.furnace.compat.paper.CompatRegistries.fixed(Art.class, java.util.List.of(Art.values()));
    /** 엔티티 속성. */
    Registry<Attribute> ATTRIBUTE = org.domi.furnace.compat.paper.CompatRegistries.fixed(Attribute.class, java.util.List.of(Attribute.values()));
    /** 현수막 무늬 종류(데이터 팩이 더한 것까지). */
    Registry<org.bukkit.block.banner.PatternType> BANNER_PATTERN = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.BannerPatternRegistry());
    /** 바닐라 바이옴(CUSTOM 은 없다). */
    Registry<Biome> BIOME = org.domi.furnace.compat.paper.CompatRegistries.fixed(Biome.class,
            java.util.Arrays.stream(Biome.values()).filter(b -> b != Biome.CUSTOM).toList());
    /** 고양이 무늬 종류(바닐라 고정 목록). */
    Registry<org.bukkit.entity.Cat.Type> CAT_VARIANT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Cat.Type.class, org.domi.furnace.compat.paper.EntityVariantValues.CAT, null, k -> new org.bukkit.craftbukkit.entity.CraftCat.CraftType(k, null)));
    /** 마법부여. */
    Registry<Enchantment> ENCHANTMENT = org.domi.furnace.compat.paper.CompatRegistries.fixedWritable(Enchantment.class, Enchantment.all());
    /** 엔티티 종류(UNKNOWN 은 없다). */
    Registry<EntityType> ENTITY_TYPE = new SimpleRegistry<>(EntityType.class, t -> t != EntityType.UNKNOWN);
    /** 재료(블록·아이템). */
    Registry<Material> MATERIAL = new SimpleRegistry<>(Material.class, m -> !m.isLegacy());
    /** 주민 직업(바닐라 고정 목록). */
    Registry<org.bukkit.entity.Villager.Profession> VILLAGER_PROFESSION = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Villager.Profession.class, org.domi.furnace.compat.paper.EntityVariantValues.VILLAGER_PROFESSION, null,
            k -> new org.bukkit.craftbukkit.entity.CraftVillager.CraftProfession(k, null)));
    /** 주민 종류(바닐라 고정 목록). */
    Registry<org.bukkit.entity.Villager.Type> VILLAGER_TYPE = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Villager.Type.class, org.domi.furnace.compat.paper.EntityVariantValues.VILLAGER_TYPE, null,
            k -> new org.bukkit.craftbukkit.entity.CraftVillager.CraftType(k, null)));
    /** 서버 발전 과제(Paper 와 같이 Bukkit 호출을 그대로 부르는 이름 없는 구현 — Paper 는 Registry$1). */
    Registry<org.bukkit.advancement.Advancement> ADVANCEMENT = new Registry<org.bukkit.advancement.Advancement>() {
        @Override
        public org.bukkit.advancement.Advancement get(NamespacedKey key) { return Bukkit.getAdvancement(key); }

        @Override
        public org.bukkit.advancement.Advancement getOrThrow(NamespacedKey key) {
            org.bukkit.advancement.Advancement advancement = get(key);
            if (advancement == null) throw new IllegalArgumentException("No Advancement registry entry found for key " + key + ".");
            return advancement;
        }

        @Override
        public Stream<org.bukkit.advancement.Advancement> stream() { return StreamSupport.stream(spliterator(), false); }

        @Override
        public Iterator<org.bukkit.advancement.Advancement> iterator() { return Bukkit.advancementIterator(); }
    };
    /** 사용자 보스바(Paper 는 Registry$2). */
    Registry<org.bukkit.boss.KeyedBossBar> BOSS_BARS = new Registry<org.bukkit.boss.KeyedBossBar>() {
        @Override
        public org.bukkit.boss.KeyedBossBar get(NamespacedKey key) { return Bukkit.getBossBar(key); }

        @Override
        public org.bukkit.boss.KeyedBossBar getOrThrow(NamespacedKey key) {
            org.bukkit.boss.KeyedBossBar bar = get(key);
            if (bar == null) throw new IllegalArgumentException("No KeyedBossBar registry entry found for key " + key + ".");
            return bar;
        }

        @Override
        public Stream<org.bukkit.boss.KeyedBossBar> stream() { return StreamSupport.stream(spliterator(), false); }

        @Override
        public Iterator<org.bukkit.boss.KeyedBossBar> iterator() { return Bukkit.getBossBars(); }
    };
    /** 몹 기억 종류(Paper 의 원시 형식·이름 없는 구현 그대로 — Registry$3). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    Registry<org.bukkit.entity.memory.MemoryKey> MEMORY_MODULE_TYPE = new Registry<org.bukkit.entity.memory.MemoryKey>() {
        @Override
        public Iterator iterator() { return org.bukkit.entity.memory.MemoryKey.values().iterator(); }

        @Override
        public org.bukkit.entity.memory.MemoryKey get(NamespacedKey key) { return org.bukkit.entity.memory.MemoryKey.getByKey(key); }

        @Override
        public org.bukkit.entity.memory.MemoryKey getOrThrow(NamespacedKey key) {
            org.bukkit.entity.memory.MemoryKey memoryKey = get(key);
            if (memoryKey == null) throw new IllegalArgumentException("No MemoryKey registry entry found for key " + key + ".");
            return memoryKey;
        }

        @Override
        public Stream<org.bukkit.entity.memory.MemoryKey> stream() { return StreamSupport.stream(spliterator(), false); }
    };
    /** 창(메뉴) 종류(Paper 1.21.1 MenuType 25개). */
    Registry<org.bukkit.inventory.MenuType> MENU = org.domi.furnace.compat.paper.CompatRegistries.fixed(org.bukkit.inventory.MenuType.class, org.domi.furnace.compat.paper.CompatMenuType.all());
    /** 데이터 구성 요소 종류(Paper 1.21.3 가 내놓는 것만). */
    Registry<io.papermc.paper.datacomponent.DataComponentType> DATA_COMPONENT_TYPE = org.domi.furnace.compat.paper.CompatRegistries.craft(
            new org.domi.furnace.compat.paper.datacomponent.DataComponentTypeRegistry());
    /** 개구리 변종(바닐라 고정 목록). */
    Registry<org.bukkit.entity.Frog.Variant> FROG_VARIANT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Frog.Variant.class, org.domi.furnace.compat.paper.EntityVariantValues.FROG, null, k -> new org.bukkit.craftbukkit.entity.CraftFrog.CraftVariant(k, null)));
    /** 늑대 변종(데이터 팩이 더한 것까지). */
    Registry<org.bukkit.entity.Wolf.Variant> WOLF_VARIANT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Wolf.Variant.class, org.domi.furnace.compat.paper.EntityVariantValues.WOLF, org.domi.furnace.api.registry.GameRegistries.WOLF_VARIANT,
            k -> new org.bukkit.craftbukkit.entity.CraftWolf.CraftVariant(k, null)));
    /** 돼지 변종. */
    Registry<org.bukkit.entity.Pig.Variant> PIG_VARIANT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Pig.Variant.class, org.domi.furnace.compat.paper.EntityVariantValues.FARM_ANIMAL, null, org.bukkit.craftbukkit.entity.CraftPig.CraftVariant::new));
    /** 소 변종. */
    Registry<org.bukkit.entity.Cow.Variant> COW_VARIANT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Cow.Variant.class, org.domi.furnace.compat.paper.EntityVariantValues.FARM_ANIMAL, null, org.bukkit.craftbukkit.entity.CraftCow.CraftVariant::new));
    /** 닭 변종. */
    Registry<org.bukkit.entity.Chicken.Variant> CHICKEN_VARIANT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Chicken.Variant.class, org.domi.furnace.compat.paper.EntityVariantValues.FARM_ANIMAL, null, org.bukkit.craftbukkit.entity.CraftChicken.CraftVariant::new));
    /** 늑대 소리 변종. */
    Registry<org.bukkit.entity.Wolf.SoundVariant> WOLF_SOUND_VARIANT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Wolf.SoundVariant.class, org.domi.furnace.compat.paper.EntityVariantValues.WOLF_SOUND, null, org.bukkit.craftbukkit.entity.CraftWolf.CraftSoundVariant::new));
    /** 게임 이벤트(플러그인이 RegistryEvents.GAME_EVENT 로 더한 것까지). */
    Registry<GameEvent> GAME_EVENT = org.domi.furnace.compat.paper.CompatRegistries.writable(new org.domi.furnace.compat.paper.LiveRegistry<>(GameEvent.class, GameEvent::values));
    /** 유체. */
    Registry<Fluid> FLUID = org.domi.furnace.compat.paper.CompatRegistries.fixed(Fluid.class, java.util.List.of(Fluid.values()));
    /** 아이템 종류(재료 중 아이템인 것). */
    Registry<org.bukkit.inventory.ItemType> ITEM = org.domi.furnace.compat.paper.CompatRegistries.fixed(org.bukkit.inventory.ItemType.class,
            java.util.Arrays.stream(Material.values()).filter(Material::isItem).filter(m -> !m.isLegacy()).<org.bukkit.inventory.ItemType>map(org.domi.furnace.compat.paper.CraftTypes::item).toList());
    /** 블록 종류(재료 중 블록인 것). */
    Registry<org.bukkit.block.BlockType> BLOCK = org.domi.furnace.compat.paper.CompatRegistries.fixed(org.bukkit.block.BlockType.class,
            java.util.Arrays.stream(Material.values()).filter(Material::isBlock).filter(m -> !m.isLegacy()).<org.bukkit.block.BlockType>map(org.domi.furnace.compat.paper.CraftTypes::block).toList());
    /** 지도 표식 종류(바닐라 고정 목록). */
    Registry<org.bukkit.map.MapCursor.Type> MAP_DECORATION_TYPE = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.map.MapCursor.Type.class, org.bukkit.craftbukkit.map.CraftMapCursor.NAMES, null,
            k -> new org.bukkit.craftbukkit.map.CraftMapCursor.CraftType(k, null)));
    /** 구조물(바닐라 1.21.1 worldgen/structure). */
    Registry<org.bukkit.generator.structure.Structure> STRUCTURE = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.generator.structure.Structure.class, org.domi.furnace.compat.paper.StructureNames.STRUCTURES, null,
            k -> new org.bukkit.craftbukkit.generator.structure.CraftStructure(k, null)));
    /** 구조물 종류(바닐라 1.21.1 structure_type). */
    Registry<org.bukkit.generator.structure.StructureType> STRUCTURE_TYPE = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.generator.structure.StructureType.class, org.domi.furnace.compat.paper.StructureNames.TYPE_NAMES, null,
            k -> new org.bukkit.craftbukkit.generator.structure.CraftStructureType(k, null)));
    /** 상태 효과 종류. */
    Registry<PotionEffectType> EFFECT = org.domi.furnace.compat.paper.CompatRegistries.fixed(PotionEffectType.class, PotionEffectType.all());

    /** {@link #EFFECT} 의 Paper 이름. */
    Registry<PotionEffectType> POTION_EFFECT_TYPE = EFFECT;

    /** {@link #EFFECT} 의 1.21.4 이름. */
    Registry<PotionEffectType> MOB_EFFECT = EFFECT;
    /** 입자 종류. */
    Registry<Particle> PARTICLE_TYPE = new SimpleRegistry<>(Particle.class);
    /** 물약 종류. */
    Registry<PotionType> POTION = new SimpleRegistry<>(PotionType.class);
    /** 피해 유형(바닐라 damage_type 고정 목록). */
    Registry<org.bukkit.damage.DamageType> DAMAGE_TYPE = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.damage.DamageType.class, org.domi.furnace.compat.paper.DamageTypeTable.keys(), null, org.bukkit.craftbukkit.damage.CraftDamageType::of));
    /** 염소 뿔 악기(바닐라 instrument). */
    Registry<MusicInstrument> INSTRUMENT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            MusicInstrument.class, java.util.List.of("ponder_goat_horn", "sing_goat_horn", "seek_goat_horn", "feel_goat_horn", "admire_goat_horn",
            "call_goat_horn", "yearn_goat_horn", "dream_goat_horn"), null, k -> new org.bukkit.craftbukkit.CraftMusicInstrument(k, null)));
    /** 음반 곡(바닐라 jukebox_song). */
    Registry<JukeboxSong> JUKEBOX_SONG = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            JukeboxSong.class, java.util.List.of("13", "cat", "blocks", "chirp", "far", "mall", "mellohi", "stal", "strad", "ward", "11", "wait",
            "pigstep", "otherside", "5", "relic", "precipice", "creator", "creator_music_box", "tears", "lava_chicken"), null, k -> new org.bukkit.craftbukkit.CraftJukeboxSong(k, null)));
    /** 소리. */
    Registry<Sound> SOUNDS = org.domi.furnace.compat.paper.CompatRegistries.fixed(Sound.class, java.util.List.of(Sound.values()));

    /** {@link #SOUNDS} 의 1.21.4 이름. */
    Registry<Sound> SOUND_EVENT = SOUNDS;
    /** 방어구 장식 재료(데이터 팩이 더한 것까지). */
    Registry<org.bukkit.inventory.meta.trim.TrimMaterial> TRIM_MATERIAL = org.domi.furnace.compat.paper.CompatRegistries.craft(org.domi.furnace.compat.paper.TrimRegistry.materials());
    /** 방어구 장식 무늬(데이터 팩이 더한 것까지). */
    Registry<org.bukkit.inventory.meta.trim.TrimPattern> TRIM_PATTERN = org.domi.furnace.compat.paper.CompatRegistries.craft(org.domi.furnace.compat.paper.TrimRegistry.patterns());

    /** 키의 값(없으면 null). */
    T get(NamespacedKey key);

    /** 키의 값 — 없으면 IllegalArgumentException(Bukkit 과 같다). */
    default T getOrThrow(NamespacedKey key) {
        T value = get(key);
        if (value == null) throw new IllegalArgumentException("No registry entry found for key " + key + ".");
        return value;
    }

    /** 값의 키(Paper). 레지스트리 밖 값이면 null. */
    default NamespacedKey getKey(T value) {
        if (value == null) throw new IllegalArgumentException("value cannot be null");
        return value.getKey();
    }

    /** 값의 키(Paper) — 없으면 NoSuchElementException. */
    default NamespacedKey getKeyOrThrow(T value) {
        if (value == null) throw new IllegalArgumentException("value cannot be null");
        NamespacedKey key = getKey(value);
        if (key == null) throw new NoSuchElementException(value + " has no key in " + this);
        return key;
    }

    Stream<T> stream();

    /** Paper: 그 이름의 태그가 있는가. 태그가 없는 레지스트리는 UnsupportedOperationException. */
    default boolean hasTag(io.papermc.paper.registry.tag.TagKey<T> key) { throw new UnsupportedOperationException(this + " doesn't have tags"); }

    /** Paper: 이름 붙은 태그. 없으면 NoSuchElementException, 태그가 없는 레지스트리면 UnsupportedOperationException. */
    default io.papermc.paper.registry.tag.Tag<T> getTag(io.papermc.paper.registry.tag.TagKey<T> key) {
        throw new UnsupportedOperationException(this + " doesn't have tags");
    }

    /** 사람이 쓴 이름("Diamond Sword"·"minecraft:stone")으로 찾기: 소문자로, 공백 묶음은 '_' 로 바꿔 키로 읽는다. 없으면 null. */
    default T match(String input) {
        if (input == null) throw new IllegalArgumentException("input must not be null");
        NamespacedKey key = NamespacedKey.fromString(input.toLowerCase(Locale.ROOT).replaceAll("\\s+", "_"));
        return key == null ? null : get(key);
    }

    /** 대화 창(바닐라에 든 셋. 데이터팩이 더한 것은 아직 보이지 않는다). */
    Registry<io.papermc.paper.dialog.Dialog> DIALOG = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            io.papermc.paper.dialog.Dialog.class, java.util.List.of("custom_options", "quick_actions", "server_links"), null,
            org.bukkit.craftbukkit.CraftDialog::new));

    /** 열거형 값의 레지스트리(Bukkit 과 같은 이름 — 플러그인이 직접 만들기도 한다). */
    class SimpleRegistry<T extends Enum<T> & Keyed> implements Registry<T> {

        private final Class<T> type;
        private final Map<NamespacedKey, T> map;

        public SimpleRegistry(Class<T> type) { this(type, t -> true); }

        public SimpleRegistry(Class<T> type, Predicate<T> predicate) {
            Map<NamespacedKey, T> m = new LinkedHashMap<>();
            for (T t : type.getEnumConstants()) if (predicate.test(t)) m.put(t.getKey(), t);
            this.type = type;
            this.map = Collections.unmodifiableMap(m);
        }

        @Override
        public T get(NamespacedKey key) { return map.get(key); }

        @Override
        public NamespacedKey getKey(T value) { return value.getKey(); }

        @Override
        public Stream<T> stream() { return StreamSupport.stream(spliterator(), false); }

        @Override
        public Iterator<T> iterator() { return map.values().iterator(); }

        public Class<T> getType() { return type; }

        @Override
        @SuppressWarnings("deprecation")
        public boolean hasTag(io.papermc.paper.registry.tag.TagKey<T> key) { return Bukkit.getUnsafe().getTag(key) != null; }

        @Override
        @SuppressWarnings("deprecation")
        public io.papermc.paper.registry.tag.Tag<T> getTag(io.papermc.paper.registry.tag.TagKey<T> key) {
            io.papermc.paper.registry.tag.Tag<T> tag = Bukkit.getUnsafe().getTag(key);
            if (tag == null) throw new java.util.NoSuchElementException("No tag " + key + " found");
            return tag;
        }
    }

    @ApiStatus.Internal
    abstract class NotARegistry<A extends Keyed> implements Registry<A> {

        @Override
        public Stream<A> stream() {
            return StreamSupport.stream(this.spliterator(), false);
        }

        @Override
        public int size() {
            return Iterables.size(this);
        }

        @Override
        public NamespacedKey getKey(final A value) {
            return value.getKey();
        }

        @Override
        public boolean hasTag(final TagKey<A> key) {
            throw new UnsupportedOperationException("This is not a real registry and therefore cannot support tags");
        }

        @Override
        public Tag<A> getTag(final TagKey<A> key) {
            throw new UnsupportedOperationException("This is not a real registry and therefore cannot support tags");
        }

        @Override
        public Collection<Tag<A>> getTags() {
            throw new UnsupportedOperationException("This is not a real registry and therefore cannot support tags");
        }
    }

    /** 레지스트리에 든 값의 수. */
    default int size() { return (int) stream().count(); }

    /** 태그가 있는 레지스트리의 태그 모두. */
    default java.util.Collection<io.papermc.paper.registry.tag.Tag<T>> getTags() { throw new UnsupportedOperationException(this + " doesn't have tags"); }

    // api-copy:begin m22
    /**
     * Gets the named registry set (tag) for the given key and resolves it with this registry.
     *
     * @param key the key to get the tag for
     * @return the resolved values
     * @throws NoSuchElementException        if no tag with the given key is found
     * @throws UnsupportedOperationException if this registry doesn't have or support tags
     * @see #getTag(TagKey)
     * @see Tag#resolve(Registry)
     */
    @ApiStatus.Experimental
    default Collection<T> getTagValues(final TagKey<T> key) {
        Tag<T> tag = this.getTag(key);
        return tag.resolve(this);
    }
    // api-copy:end m22
}
