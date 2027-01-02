// 이 파일은 tools/compat/gen-bukkit-registries.py 가 만든다 — 손으로 고치지 않는다.
// 엔티티 종류 레지스트리 1.21.3. 상수 이름은 키를 대문자로 한 것이다(Bukkit 의 옛 별칭은 두지 않았다).
package org.bukkit.entity;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.minecart.*;

public enum EntityType implements Keyed, org.bukkit.Translatable, net.kyori.adventure.translation.Translatable {
    ACACIA_BOAT("acacia_boat", org.bukkit.entity.boat.AcaciaBoat.class, -1),
    ACACIA_CHEST_BOAT("acacia_chest_boat", org.bukkit.entity.boat.AcaciaChestBoat.class, -1),
    ALLAY("allay", Allay.class, -1),
    AREA_EFFECT_CLOUD("area_effect_cloud", AreaEffectCloud.class, 3),
    ARMADILLO("armadillo", Armadillo.class, -1),
    ARMOR_STAND("armor_stand", ArmorStand.class, 30),
    ARROW("arrow", Arrow.class, 10),
    AXOLOTL("axolotl", Axolotl.class, -1),
    BAMBOO_CHEST_RAFT("bamboo_chest_raft", org.bukkit.entity.boat.BambooChestRaft.class, -1),
    BAMBOO_RAFT("bamboo_raft", org.bukkit.entity.boat.BambooRaft.class, -1),
    BAT("bat", Bat.class, 65),
    BEE("bee", Bee.class, -1),
    BIRCH_BOAT("birch_boat", org.bukkit.entity.boat.BirchBoat.class, -1),
    BIRCH_CHEST_BOAT("birch_chest_boat", org.bukkit.entity.boat.BirchChestBoat.class, -1),
    BLAZE("blaze", Blaze.class, 61),
    BLOCK_DISPLAY("block_display", BlockDisplay.class, -1),
    BOGGED("bogged", Bogged.class, -1),
    BREEZE("breeze", Breeze.class, -1),
    BREEZE_WIND_CHARGE("breeze_wind_charge", BreezeWindCharge.class, -1),
    CAMEL("camel", Camel.class, -1),
    CAT("cat", Cat.class, -1),
    CAVE_SPIDER("cave_spider", CaveSpider.class, 59),
    CHERRY_BOAT("cherry_boat", org.bukkit.entity.boat.CherryBoat.class, -1),
    CHERRY_CHEST_BOAT("cherry_chest_boat", org.bukkit.entity.boat.CherryChestBoat.class, -1),
    CHEST_MINECART("chest_minecart", org.bukkit.entity.minecart.StorageMinecart.class, 43),
    CHICKEN("chicken", Chicken.class, 93),
    COD("cod", Cod.class, -1),
    COMMAND_BLOCK_MINECART("command_block_minecart", org.bukkit.entity.minecart.CommandMinecart.class, 40),
    COW("cow", Cow.class, 92),
    CREAKING("creaking", Creaking.class, -1),
    CREEPER("creeper", Creeper.class, 50),
    DARK_OAK_BOAT("dark_oak_boat", org.bukkit.entity.boat.DarkOakBoat.class, -1),
    DARK_OAK_CHEST_BOAT("dark_oak_chest_boat", org.bukkit.entity.boat.DarkOakChestBoat.class, -1),
    DOLPHIN("dolphin", Dolphin.class, -1),
    DONKEY("donkey", Donkey.class, 31),
    DRAGON_FIREBALL("dragon_fireball", DragonFireball.class, 26),
    DROWNED("drowned", Drowned.class, -1),
    EGG("egg", Egg.class, 7),
    ELDER_GUARDIAN("elder_guardian", ElderGuardian.class, 4),
    END_CRYSTAL("end_crystal", EnderCrystal.class, 200),
    ENDER_DRAGON("ender_dragon", EnderDragon.class, 63),
    ENDER_PEARL("ender_pearl", EnderPearl.class, 14),
    ENDERMAN("enderman", Enderman.class, 58),
    ENDERMITE("endermite", Endermite.class, 67),
    EVOKER("evoker", Evoker.class, 34),
    EVOKER_FANGS("evoker_fangs", EvokerFangs.class, 33),
    EXPERIENCE_BOTTLE("experience_bottle", ThrownExpBottle.class, 17),
    EXPERIENCE_ORB("experience_orb", ExperienceOrb.class, 2),
    EYE_OF_ENDER("eye_of_ender", EnderSignal.class, 15),
    FALLING_BLOCK("falling_block", FallingBlock.class, 21),
    FIREBALL("fireball", Fireball.class, 12),
    FIREWORK_ROCKET("firework_rocket", Firework.class, 22),
    FISHING_BOBBER("fishing_bobber", FishHook.class, -1, false),
    FOX("fox", Fox.class, -1),
    FROG("frog", Frog.class, -1),
    FURNACE_MINECART("furnace_minecart", org.bukkit.entity.minecart.PoweredMinecart.class, 44),
    GHAST("ghast", Ghast.class, 56),
    GIANT("giant", Giant.class, 53),
    GLOW_ITEM_FRAME("glow_item_frame", GlowItemFrame.class, -1),
    GLOW_SQUID("glow_squid", GlowSquid.class, -1),
    GOAT("goat", Goat.class, -1),
    GUARDIAN("guardian", Guardian.class, 68),
    HAPPY_GHAST("happy_ghast", HappyGhast.class, -1),
    HOGLIN("hoglin", Hoglin.class, -1),
    HOPPER_MINECART("hopper_minecart", org.bukkit.entity.minecart.HopperMinecart.class, 46),
    HORSE("horse", Horse.class, 100),
    HUSK("husk", Husk.class, 23),
    ILLUSIONER("illusioner", Illusioner.class, 37),
    INTERACTION("interaction", Interaction.class, -1),
    IRON_GOLEM("iron_golem", IronGolem.class, 99),
    ITEM("item", Item.class, 1),
    ITEM_DISPLAY("item_display", ItemDisplay.class, -1),
    ITEM_FRAME("item_frame", ItemFrame.class, 18),
    JUNGLE_BOAT("jungle_boat", org.bukkit.entity.boat.JungleBoat.class, -1),
    JUNGLE_CHEST_BOAT("jungle_chest_boat", org.bukkit.entity.boat.JungleChestBoat.class, -1),
    LEASH_KNOT("leash_knot", LeashHitch.class, 8),
    LIGHTNING_BOLT("lightning_bolt", LightningStrike.class, -1),
    LINGERING_POTION("lingering_potion", LingeringPotion.class, -1),
    LLAMA("llama", Llama.class, 103),
    LLAMA_SPIT("llama_spit", LlamaSpit.class, 104),
    MAGMA_CUBE("magma_cube", MagmaCube.class, 62),
    MANGROVE_BOAT("mangrove_boat", org.bukkit.entity.boat.MangroveBoat.class, -1),
    MANGROVE_CHEST_BOAT("mangrove_chest_boat", org.bukkit.entity.boat.MangroveChestBoat.class, -1),
    MARKER("marker", Marker.class, -1),
    MINECART("minecart", org.bukkit.entity.minecart.RideableMinecart.class, 42),
    MOOSHROOM("mooshroom", MushroomCow.class, 96),
    MULE("mule", Mule.class, 32),
    OAK_BOAT("oak_boat", org.bukkit.entity.boat.OakBoat.class, -1),
    OAK_CHEST_BOAT("oak_chest_boat", org.bukkit.entity.boat.OakChestBoat.class, -1),
    OCELOT("ocelot", Ocelot.class, 98),
    OMINOUS_ITEM_SPAWNER("ominous_item_spawner", OminousItemSpawner.class, -1),
    PAINTING("painting", Painting.class, 9),
    PALE_OAK_BOAT("pale_oak_boat", org.bukkit.entity.boat.PaleOakBoat.class, -1),
    PALE_OAK_CHEST_BOAT("pale_oak_chest_boat", org.bukkit.entity.boat.PaleOakChestBoat.class, -1),
    PANDA("panda", Panda.class, -1),
    PARROT("parrot", Parrot.class, 105),
    PHANTOM("phantom", Phantom.class, -1),
    PIG("pig", Pig.class, 90),
    PIGLIN("piglin", Piglin.class, -1),
    PIGLIN_BRUTE("piglin_brute", PiglinBrute.class, -1),
    PILLAGER("pillager", Pillager.class, -1),
    PLAYER("player", Player.class, -1, false),
    POLAR_BEAR("polar_bear", PolarBear.class, 102),
    PUFFERFISH("pufferfish", PufferFish.class, -1),
    RABBIT("rabbit", Rabbit.class, 101),
    RAVAGER("ravager", Ravager.class, -1),
    SALMON("salmon", Salmon.class, -1),
    SHEEP("sheep", Sheep.class, 91),
    SHULKER("shulker", Shulker.class, 69),
    SHULKER_BULLET("shulker_bullet", ShulkerBullet.class, 25),
    SILVERFISH("silverfish", Silverfish.class, 60),
    SKELETON("skeleton", Skeleton.class, 51),
    SKELETON_HORSE("skeleton_horse", SkeletonHorse.class, 28),
    SLIME("slime", Slime.class, 55),
    SMALL_FIREBALL("small_fireball", SmallFireball.class, 13),
    SNIFFER("sniffer", Sniffer.class, -1),
    SNOW_GOLEM("snow_golem", Snowman.class, 97),
    SNOWBALL("snowball", Snowball.class, 11),
    SPAWNER_MINECART("spawner_minecart", org.bukkit.entity.minecart.SpawnerMinecart.class, 47),
    SPECTRAL_ARROW("spectral_arrow", SpectralArrow.class, 24),
    SPIDER("spider", Spider.class, 52),
    SPLASH_POTION("splash_potion", SplashPotion.class, 16),
    SPRUCE_BOAT("spruce_boat", org.bukkit.entity.boat.SpruceBoat.class, -1),
    SPRUCE_CHEST_BOAT("spruce_chest_boat", org.bukkit.entity.boat.SpruceChestBoat.class, -1),
    SQUID("squid", Squid.class, 94),
    STRAY("stray", Stray.class, 6),
    STRIDER("strider", Strider.class, -1),
    TADPOLE("tadpole", Tadpole.class, -1),
    TEXT_DISPLAY("text_display", TextDisplay.class, -1),
    TNT("tnt", TNTPrimed.class, 20),
    TNT_MINECART("tnt_minecart", org.bukkit.entity.minecart.ExplosiveMinecart.class, 45),
    TRADER_LLAMA("trader_llama", TraderLlama.class, -1),
    TRIDENT("trident", Trident.class, -1),
    TROPICAL_FISH("tropical_fish", TropicalFish.class, -1),
    TURTLE("turtle", Turtle.class, -1),
    VEX("vex", Vex.class, 35),
    VILLAGER("villager", Villager.class, 120),
    VINDICATOR("vindicator", Vindicator.class, 36),
    WANDERING_TRADER("wandering_trader", WanderingTrader.class, -1),
    WARDEN("warden", Warden.class, -1),
    WIND_CHARGE("wind_charge", WindCharge.class, -1),
    WITCH("witch", Witch.class, 66),
    WITHER("wither", Wither.class, 64),
    WITHER_SKELETON("wither_skeleton", WitherSkeleton.class, 5),
    WITHER_SKULL("wither_skull", WitherSkull.class, 19),
    WOLF("wolf", Wolf.class, 95),
    ZOGLIN("zoglin", Zoglin.class, -1),
    ZOMBIE("zombie", Zombie.class, 54),
    ZOMBIE_HORSE("zombie_horse", ZombieHorse.class, 29),
    ZOMBIE_VILLAGER("zombie_villager", ZombieVillager.class, 27),
    ZOMBIFIED_PIGLIN("zombified_piglin", PigZombie.class, 57),
    /** 알 수 없는 종류(Bukkit 과 같은 자리). 키는 없다. */
    UNKNOWN(null, null, -1, false);

    private static final Map<String, EntityType> BY_KEY = new HashMap<>();
    private static final Map<Short, EntityType> BY_ID = new HashMap<>();

    private final Class<? extends Entity> clazz;
    private final short typeId;
    private final boolean living, spawnable;

    EntityType(String name, Class<? extends Entity> clazz, int typeId) {
        this(name, clazz, typeId, true);
    }

    EntityType(String name, Class<? extends Entity> clazz, int typeId, boolean spawnable) {
        this.clazz = clazz;
        this.typeId = (short) typeId;
        this.spawnable = spawnable;
        this.living = clazz != null && LivingEntity.class.isAssignableFrom(clazz);
    }

    /** 이 종류의 Bukkit 엔티티 인터페이스(UNKNOWN 은 null). */
    public Class<? extends Entity> getEntityClass() { return clazz; }

    /** 옛 숫자 번호(Paper 표 그대로, 없으면 -1). */
    @Deprecated
    public short getTypeId() { return typeId; }

    /** 옛 숫자 번호로 찾는다. 없으면 null. */
    @Deprecated
    public static EntityType fromId(int id) {
        if (id > Short.MAX_VALUE) return null;
        return BY_ID.get((short) id);
    }

    @Override
    public String translationKey() {
        if (this == UNKNOWN) throw new IllegalArgumentException("UNKNOWN entities do not have translation keys");
        return Bukkit.getUnsafe().getTranslationKey(this);
    }

    @Override
    @Deprecated(forRemoval = true)
    public String getTranslationKey() { return Bukkit.getUnsafe().getTranslationKey(this); }

    /** 살아 있는 엔티티(LivingEntity) 종류인가. UNKNOWN 은 false. */
    public boolean isAlive() { return living; }

    /** 서버가 따로 만들어 낼 수 있는 종류인가(Paper: 낚시찌·플레이어·UNKNOWN 만 false). */
    public boolean isSpawnable() { return spawnable; }

    static {
        for (EntityType t : values()) {
            if (t != UNKNOWN) BY_KEY.put(t.name().toLowerCase(Locale.ROOT), t);
            if (t.typeId > 0) BY_ID.put(t.typeId, t);
        }
    }

    /** 키가 없는 UNKNOWN 은 NullPointerException 이 아니라 IllegalArgumentException(Bukkit 과 같다). */
    @Override
    public NamespacedKey getKey() {
        if (this == UNKNOWN) throw new IllegalArgumentException("UNKNOWN has no key");
        return NamespacedKey.minecraft(name().toLowerCase(Locale.ROOT));
    }

    /** Paper 1.21.1: Bukkit.getUnsafe().hasDefaultEntityAttributes(key) 로 넘긴다(UNKNOWN 은 키가 없어 null — Paper 도 그 값을 그대로 넘긴다). */
    public boolean hasDefaultAttributes() {
        return org.bukkit.Bukkit.getUnsafe().hasDefaultEntityAttributes(this == UNKNOWN ? null : getKey());
    }

    /** Paper 1.21.1: Bukkit.getUnsafe().getDefaultEntityAttributes(key) — 기본 속성이 없으면 IllegalArgumentException. */
    public org.bukkit.attribute.Attributable getDefaultAttributes() {
        return org.bukkit.Bukkit.getUnsafe().getDefaultEntityAttributes(this == UNKNOWN ? null : getKey());
    }

    /** Paper 1.21.1: Bukkit.getDataPackManager().isEnabledByFeature(this, world). */
    public boolean isEnabledByFeature(org.bukkit.World world) {
        return org.bukkit.Bukkit.getDataPackManager().isEnabledByFeature(this, world);
    }

    /** Bukkit 옛 이름(키의 경로 부분, 예 "zombie"). UNKNOWN 은 null. 패킷 라이브러리가 NMS 종류와 잇는 데 쓴다. */
    @Deprecated
    public String getName() { return this == UNKNOWN ? null : name().toLowerCase(Locale.ROOT); }

    /** 옛 이름("zombie")으로 찾는다. 없으면 null. */
    @Deprecated
    public static EntityType fromName(String name) { return name == null ? null : BY_KEY.get(name.toLowerCase(Locale.ROOT)); }

    /** "minecraft:zombie"·"zombie"·"ZOMBIE" 로 찾는다. 없으면 null. */
    public static EntityType fromKey(String key) {
        if (key == null) return null;
        String k = key.strip().toLowerCase(Locale.ROOT);
        if (k.startsWith("minecraft:")) k = k.substring("minecraft:".length());
        return BY_KEY.get(k);
    }
}
