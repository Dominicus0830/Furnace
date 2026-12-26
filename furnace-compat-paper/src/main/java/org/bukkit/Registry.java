package org.bukkit;

import com.google.common.base.Preconditions;
import com.google.common.base.Predicates;
import com.google.common.collect.ImmutableMap;
import java.util.Arrays;
import java.util.Objects;
import org.bukkit.advancement.Advancement;
import org.bukkit.boss.KeyedBossBar;
import org.bukkit.entity.Frog;
import org.bukkit.entity.Villager;
import org.bukkit.entity.memory.MemoryKey;
import org.bukkit.generator.structure.Structure;
import org.bukkit.generator.structure.StructureType;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.loot.LootTables;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
    Registry<Art> ART = new SimpleRegistry<>(Art.class);
    /** 엔티티 속성. */
    Registry<Attribute> ATTRIBUTE = new SimpleRegistry<>(Attribute.class);

    /** 바닐라 바이옴(CUSTOM 은 없다). */
    Registry<Biome> BIOME = new SimpleRegistry<>(Biome.class, b -> b != Biome.CUSTOM);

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

    /** 개구리 변종(바닐라 고정 목록). */
    Registry<org.bukkit.entity.Frog.Variant> FROG_VARIANT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.entity.Frog.Variant.class, org.domi.furnace.compat.paper.EntityVariantValues.FROG, null, k -> new org.bukkit.craftbukkit.entity.CraftFrog.CraftVariant(k, null)));

    /** 게임 이벤트(플러그인이 RegistryEvents.GAME_EVENT 로 더한 것까지). */
    Registry<GameEvent> GAME_EVENT = org.domi.furnace.compat.paper.CompatRegistries.writable(new org.domi.furnace.compat.paper.LiveRegistry<>(GameEvent.class, GameEvent::values));
    /** 유체. */
    Registry<Fluid> FLUID = new SimpleRegistry<>(Fluid.class);



    /** 구조물(바닐라 1.21.1 worldgen/structure). */
    Registry<org.bukkit.generator.structure.Structure> STRUCTURE = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.generator.structure.Structure.class, org.domi.furnace.compat.paper.StructureNames.STRUCTURES, null,
            k -> new org.bukkit.craftbukkit.generator.structure.CraftStructure(k, null)));
    /** 구조물 종류(바닐라 1.21.1 structure_type). */
    Registry<org.bukkit.generator.structure.StructureType> STRUCTURE_TYPE = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            org.bukkit.generator.structure.StructureType.class, org.domi.furnace.compat.paper.StructureNames.TYPE_NAMES, null,
            k -> new org.bukkit.craftbukkit.generator.structure.CraftStructureType(k, null)));


    /**
     * Potion effect types.
     *
     * @see org.bukkit.potion.PotionEffectType
     */
    Registry<org.bukkit.potion.PotionEffectType> POTION_EFFECT_TYPE = new Registry<org.bukkit.potion.PotionEffectType>() {

        @Nullable
        @Override
        public org.bukkit.potion.PotionEffectType get(@NotNull NamespacedKey key) {
            return org.bukkit.potion.PotionEffectType.getByKey(key);
        }

        @NotNull
        @Override
        public Iterator<org.bukkit.potion.PotionEffectType> iterator() {
            return Arrays.stream(org.bukkit.potion.PotionEffectType.values()).iterator();
        }

        @Override
        public @NotNull Stream<org.bukkit.potion.PotionEffectType> stream() {
            return StreamSupport.stream(this.spliterator(), false);
        }
    };



    /** 염소 뿔 악기(바닐라 instrument). */
    Registry<MusicInstrument> INSTRUMENT = org.domi.furnace.compat.paper.CompatRegistries.craft(new org.domi.furnace.compat.paper.KeyedValueRegistry<>(
            MusicInstrument.class, java.util.List.of("ponder_goat_horn", "sing_goat_horn", "seek_goat_horn", "feel_goat_horn", "admire_goat_horn",
            "call_goat_horn", "yearn_goat_horn", "dream_goat_horn"), null, k -> new org.bukkit.craftbukkit.CraftMusicInstrument(k, null)));

    /** 소리. */
    Registry<Sound> SOUNDS = new SimpleRegistry<>(Sound.class);
    /** 방어구 장식 재료(데이터 팩이 더한 것까지). */
    Registry<org.bukkit.inventory.meta.trim.TrimMaterial> TRIM_MATERIAL = org.domi.furnace.compat.paper.CompatRegistries.craft(org.domi.furnace.compat.paper.TrimRegistry.materials());
    /** 방어구 장식 무늬(데이터 팩이 더한 것까지). */
    Registry<org.bukkit.inventory.meta.trim.TrimPattern> TRIM_PATTERN = org.domi.furnace.compat.paper.CompatRegistries.craft(org.domi.furnace.compat.paper.TrimRegistry.patterns());

    /** 키의 값(없으면 null). */
    T get(NamespacedKey key);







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

    /** 열거형 값의 레지스트리(Bukkit 과 같은 이름 — 플러그인이 직접 만들기도 한다). */
    class SimpleRegistry<T extends Enum<T> & Keyed> implements Registry<T> {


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
        public Stream<T> stream() { return StreamSupport.stream(spliterator(), false); }

        @Override
        public Iterator<T> iterator() { return map.values().iterator(); }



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

    // Paper start
    /**
     * Configured structures.
     * @see io.papermc.paper.world.structure.ConfiguredStructure
     * @deprecated use {@link #STRUCTURE}
     */
    @Deprecated(forRemoval = true)
    Registry<io.papermc.paper.world.structure.ConfiguredStructure> CONFIGURED_STRUCTURE = Bukkit.getRegistry(io.papermc.paper.world.structure.ConfiguredStructure.class);
}
