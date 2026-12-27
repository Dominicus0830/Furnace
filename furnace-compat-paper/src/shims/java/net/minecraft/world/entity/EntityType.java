package net.minecraft.world.entity;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/**
 * 엔티티 종류 shim(Mojang 이름): 키로 구별되는 값 객체. 패킷 shim 의 필드 타입으로 쓰이고, 패킷 라이브러리가
 * {@code byString}·{@code getKey} 로 Bukkit {@link org.bukkit.entity.EntityType} 과 잇는다. 상수는 바닐라 130개 전부(종류 표에서).
 */
@SuppressWarnings({"unchecked", "rawtypes"})   // 상수: of 가 EntityType<?> 를 준다
class EntityType {

    private static final Map<ResourceLocation, EntityType<?>> BY_KEY = new ConcurrentHashMap<>();

    private final ResourceLocation key;

    /** 바닐라 기본 레지스트리(ENTITY_TYPE)의 기본 키. 키 없이 만들어진 객체(패킷 라이브러리가 필드를 빈 값으로 채울 때)가 이 값이 된다. */
    private static final ResourceLocation DEFAULT_KEY = new ResourceLocation("minecraft:pig");

    private EntityType(ResourceLocation key) { this.key = key == null ? DEFAULT_KEY : key; }

    /**
     * 바닐라·Paper 생성자. 서버가 뜬 뒤에는 ENTITY_TYPE 레지스트리가 얼어 있어 Paper 도 {@code createIntrusiveHolder} 에서
     * "This registry can't create intrusive holders" 로 던진다 — 같은 레지스트리 호출로 같은 예외. 새 종류는 Furnace API 의 사용자 엔티티로 만든다.
     */
    public EntityType(EntityFactory<T> factory, MobCategory category, boolean serialize, boolean summon, boolean fireImmune, boolean canSpawnFarFromPlayer,
            com.google.common.collect.ImmutableSet<net.minecraft.world.level.block.Block> immuneTo, EntityDimensions dimensions, int clientTrackingRange, int updateInterval,
            net.minecraft.world.flag.FeatureFlagSet requiredFeatures, String id) {
        this(DEFAULT_KEY);
        net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.createIntrusiveHolder(this);
        throw new IllegalStateException("entity types come from the server entity type table; a new entity type cannot be made");
    }

    // Paper 시간 측정 칸(이름이 "tick" 등): 꺼진 시간 측정에서는 재지 않는다.
    public final co.aikar.timings.Timing tickTimer = co.aikar.timings.NullTimingHandler.NULL;
    public final co.aikar.timings.Timing inactiveTickTimer = co.aikar.timings.NullTimingHandler.NULL;
    public final co.aikar.timings.Timing passengerTickTimer = co.aikar.timings.NullTimingHandler.NULL;
    public final co.aikar.timings.Timing passengerInactiveTickTimer = co.aikar.timings.NullTimingHandler.NULL;

    /** 바닐라 {@code EntityType.EntityFactory}: 그 종류의 새 엔티티(만들 수 없는 종류는 null). */
    @FunctionalInterface
    public interface EntityFactory<T extends net.minecraft.world.entity.Entity> {
        T create(EntityType<T> type, net.minecraft.world.level.Level level);
    }

    /** 바닐라 {@code factory} 필드(같은 이름) — 플러그인이 반사로 읽어 엔티티를 만든다(FancyNpcs 의 플레이어 아닌 NPC). */
    private final EntityFactory<T> factory = (type, level) -> (T) type.create(level);

    /** 바닐라 상수 PLAYER(종류 표에 없다 — 플레이어는 EntityType#create 로 만들지 않는다). */
    public static final EntityType<net.minecraft.world.entity.player.Player> PLAYER = (EntityType) of(new ResourceLocation("player"));

    // 나머지 바닐라 상수: 종류 표(src/shimspec/kind-classes-1.20.1.txt 의 E 줄) 그대로 — 형식 인자는 바닐라 상수의 것. NmsEntitySettersTest#entityTypeConstantsMatchTheKindTable 이 표와 견준다
    public static final EntityType<net.minecraft.world.entity.animal.allay.Allay> ALLAY = (EntityType) of(new ResourceLocation("allay"));
    public static final EntityType<net.minecraft.world.entity.AreaEffectCloud> AREA_EFFECT_CLOUD = (EntityType) of(new ResourceLocation("area_effect_cloud"));
    public static final EntityType<net.minecraft.world.entity.decoration.ArmorStand> ARMOR_STAND = (EntityType) of(new ResourceLocation("armor_stand"));
    public static final EntityType<net.minecraft.world.entity.projectile.Arrow> ARROW = (EntityType) of(new ResourceLocation("arrow"));
    public static final EntityType<net.minecraft.world.entity.animal.axolotl.Axolotl> AXOLOTL = (EntityType) of(new ResourceLocation("axolotl"));
    public static final EntityType<net.minecraft.world.entity.ambient.Bat> BAT = (EntityType) of(new ResourceLocation("bat"));
    public static final EntityType<net.minecraft.world.entity.animal.Bee> BEE = (EntityType) of(new ResourceLocation("bee"));
    public static final EntityType<net.minecraft.world.entity.monster.Blaze> BLAZE = (EntityType) of(new ResourceLocation("blaze"));
    public static final EntityType<net.minecraft.world.entity.Display.BlockDisplay> BLOCK_DISPLAY = (EntityType) of(new ResourceLocation("block_display"));
    public static final EntityType<net.minecraft.world.entity.vehicle.Boat> BOAT = (EntityType) of(new ResourceLocation("boat"));
    public static final EntityType<net.minecraft.world.entity.animal.camel.Camel> CAMEL = (EntityType) of(new ResourceLocation("camel"));
    public static final EntityType<net.minecraft.world.entity.animal.Cat> CAT = (EntityType) of(new ResourceLocation("cat"));
    public static final EntityType<net.minecraft.world.entity.monster.CaveSpider> CAVE_SPIDER = (EntityType) of(new ResourceLocation("cave_spider"));
    public static final EntityType<net.minecraft.world.entity.vehicle.ChestBoat> CHEST_BOAT = (EntityType) of(new ResourceLocation("chest_boat"));
    public static final EntityType<net.minecraft.world.entity.vehicle.MinecartChest> CHEST_MINECART = (EntityType) of(new ResourceLocation("chest_minecart"));
    public static final EntityType<net.minecraft.world.entity.animal.Chicken> CHICKEN = (EntityType) of(new ResourceLocation("chicken"));
    public static final EntityType<net.minecraft.world.entity.animal.Cod> COD = (EntityType) of(new ResourceLocation("cod"));
    public static final EntityType<net.minecraft.world.entity.vehicle.MinecartCommandBlock> COMMAND_BLOCK_MINECART = (EntityType) of(new ResourceLocation("command_block_minecart"));
    public static final EntityType<net.minecraft.world.entity.animal.Cow> COW = (EntityType) of(new ResourceLocation("cow"));
    public static final EntityType<net.minecraft.world.entity.monster.Creeper> CREEPER = (EntityType) of(new ResourceLocation("creeper"));
    public static final EntityType<net.minecraft.world.entity.animal.Dolphin> DOLPHIN = (EntityType) of(new ResourceLocation("dolphin"));
    public static final EntityType<net.minecraft.world.entity.animal.horse.Donkey> DONKEY = (EntityType) of(new ResourceLocation("donkey"));
    public static final EntityType<net.minecraft.world.entity.projectile.DragonFireball> DRAGON_FIREBALL = (EntityType) of(new ResourceLocation("dragon_fireball"));
    public static final EntityType<net.minecraft.world.entity.monster.Drowned> DROWNED = (EntityType) of(new ResourceLocation("drowned"));
    public static final EntityType<net.minecraft.world.entity.projectile.ThrownEgg> EGG = (EntityType) of(new ResourceLocation("egg"));
    public static final EntityType<net.minecraft.world.entity.monster.ElderGuardian> ELDER_GUARDIAN = (EntityType) of(new ResourceLocation("elder_guardian"));
    public static final EntityType<net.minecraft.world.entity.boss.enderdragon.EndCrystal> END_CRYSTAL = (EntityType) of(new ResourceLocation("end_crystal"));
    public static final EntityType<net.minecraft.world.entity.boss.enderdragon.EnderDragon> ENDER_DRAGON = (EntityType) of(new ResourceLocation("ender_dragon"));
    public static final EntityType<net.minecraft.world.entity.projectile.ThrownEnderpearl> ENDER_PEARL = (EntityType) of(new ResourceLocation("ender_pearl"));
    public static final EntityType<net.minecraft.world.entity.monster.EnderMan> ENDERMAN = (EntityType) of(new ResourceLocation("enderman"));
    public static final EntityType<net.minecraft.world.entity.monster.Endermite> ENDERMITE = (EntityType) of(new ResourceLocation("endermite"));
    public static final EntityType<net.minecraft.world.entity.monster.Evoker> EVOKER = (EntityType) of(new ResourceLocation("evoker"));
    public static final EntityType<net.minecraft.world.entity.projectile.EvokerFangs> EVOKER_FANGS = (EntityType) of(new ResourceLocation("evoker_fangs"));
    public static final EntityType<net.minecraft.world.entity.projectile.ThrownExperienceBottle> EXPERIENCE_BOTTLE = (EntityType) of(new ResourceLocation("experience_bottle"));
    public static final EntityType<net.minecraft.world.entity.ExperienceOrb> EXPERIENCE_ORB = (EntityType) of(new ResourceLocation("experience_orb"));
    public static final EntityType<net.minecraft.world.entity.projectile.EyeOfEnder> EYE_OF_ENDER = (EntityType) of(new ResourceLocation("eye_of_ender"));
    public static final EntityType<net.minecraft.world.entity.item.FallingBlockEntity> FALLING_BLOCK = (EntityType) of(new ResourceLocation("falling_block"));
    public static final EntityType<net.minecraft.world.entity.projectile.FireworkRocketEntity> FIREWORK_ROCKET = (EntityType) of(new ResourceLocation("firework_rocket"));
    public static final EntityType<net.minecraft.world.entity.animal.Fox> FOX = (EntityType) of(new ResourceLocation("fox"));
    public static final EntityType<net.minecraft.world.entity.animal.frog.Frog> FROG = (EntityType) of(new ResourceLocation("frog"));
    public static final EntityType<net.minecraft.world.entity.vehicle.MinecartFurnace> FURNACE_MINECART = (EntityType) of(new ResourceLocation("furnace_minecart"));
    public static final EntityType<net.minecraft.world.entity.monster.Ghast> GHAST = (EntityType) of(new ResourceLocation("ghast"));
    public static final EntityType<net.minecraft.world.entity.monster.Giant> GIANT = (EntityType) of(new ResourceLocation("giant"));
    public static final EntityType<net.minecraft.world.entity.decoration.GlowItemFrame> GLOW_ITEM_FRAME = (EntityType) of(new ResourceLocation("glow_item_frame"));
    public static final EntityType<net.minecraft.world.entity.GlowSquid> GLOW_SQUID = (EntityType) of(new ResourceLocation("glow_squid"));
    public static final EntityType<net.minecraft.world.entity.animal.goat.Goat> GOAT = (EntityType) of(new ResourceLocation("goat"));
    public static final EntityType<net.minecraft.world.entity.monster.Guardian> GUARDIAN = (EntityType) of(new ResourceLocation("guardian"));
    public static final EntityType<net.minecraft.world.entity.monster.hoglin.Hoglin> HOGLIN = (EntityType) of(new ResourceLocation("hoglin"));
    public static final EntityType<net.minecraft.world.entity.vehicle.MinecartHopper> HOPPER_MINECART = (EntityType) of(new ResourceLocation("hopper_minecart"));
    public static final EntityType<net.minecraft.world.entity.animal.horse.Horse> HORSE = (EntityType) of(new ResourceLocation("horse"));
    public static final EntityType<net.minecraft.world.entity.monster.Husk> HUSK = (EntityType) of(new ResourceLocation("husk"));
    public static final EntityType<net.minecraft.world.entity.monster.Illusioner> ILLUSIONER = (EntityType) of(new ResourceLocation("illusioner"));
    public static final EntityType<net.minecraft.world.entity.Interaction> INTERACTION = (EntityType) of(new ResourceLocation("interaction"));
    public static final EntityType<net.minecraft.world.entity.animal.IronGolem> IRON_GOLEM = (EntityType) of(new ResourceLocation("iron_golem"));
    public static final EntityType<net.minecraft.world.entity.item.ItemEntity> ITEM = (EntityType) of(new ResourceLocation("item"));
    public static final EntityType<net.minecraft.world.entity.Display.ItemDisplay> ITEM_DISPLAY = (EntityType) of(new ResourceLocation("item_display"));
    public static final EntityType<net.minecraft.world.entity.decoration.ItemFrame> ITEM_FRAME = (EntityType) of(new ResourceLocation("item_frame"));
    public static final EntityType<net.minecraft.world.entity.projectile.LargeFireball> FIREBALL = (EntityType) of(new ResourceLocation("fireball"));
    public static final EntityType<net.minecraft.world.entity.decoration.LeashFenceKnotEntity> LEASH_KNOT = (EntityType) of(new ResourceLocation("leash_knot"));
    public static final EntityType<net.minecraft.world.entity.LightningBolt> LIGHTNING_BOLT = (EntityType) of(new ResourceLocation("lightning_bolt"));
    public static final EntityType<net.minecraft.world.entity.animal.horse.Llama> LLAMA = (EntityType) of(new ResourceLocation("llama"));
    public static final EntityType<net.minecraft.world.entity.projectile.LlamaSpit> LLAMA_SPIT = (EntityType) of(new ResourceLocation("llama_spit"));
    public static final EntityType<net.minecraft.world.entity.monster.MagmaCube> MAGMA_CUBE = (EntityType) of(new ResourceLocation("magma_cube"));
    public static final EntityType<net.minecraft.world.entity.Marker> MARKER = (EntityType) of(new ResourceLocation("marker"));
    public static final EntityType<net.minecraft.world.entity.vehicle.Minecart> MINECART = (EntityType) of(new ResourceLocation("minecart"));
    public static final EntityType<net.minecraft.world.entity.animal.MushroomCow> MOOSHROOM = (EntityType) of(new ResourceLocation("mooshroom"));
    public static final EntityType<net.minecraft.world.entity.animal.horse.Mule> MULE = (EntityType) of(new ResourceLocation("mule"));
    public static final EntityType<net.minecraft.world.entity.animal.Ocelot> OCELOT = (EntityType) of(new ResourceLocation("ocelot"));
    public static final EntityType<net.minecraft.world.entity.decoration.Painting> PAINTING = (EntityType) of(new ResourceLocation("painting"));
    public static final EntityType<net.minecraft.world.entity.animal.Panda> PANDA = (EntityType) of(new ResourceLocation("panda"));
    public static final EntityType<net.minecraft.world.entity.animal.Parrot> PARROT = (EntityType) of(new ResourceLocation("parrot"));
    public static final EntityType<net.minecraft.world.entity.monster.Phantom> PHANTOM = (EntityType) of(new ResourceLocation("phantom"));
    public static final EntityType<net.minecraft.world.entity.animal.Pig> PIG = (EntityType) of(new ResourceLocation("pig"));
    public static final EntityType<net.minecraft.world.entity.monster.piglin.Piglin> PIGLIN = (EntityType) of(new ResourceLocation("piglin"));
    public static final EntityType<net.minecraft.world.entity.monster.piglin.PiglinBrute> PIGLIN_BRUTE = (EntityType) of(new ResourceLocation("piglin_brute"));
    public static final EntityType<net.minecraft.world.entity.monster.Pillager> PILLAGER = (EntityType) of(new ResourceLocation("pillager"));
    public static final EntityType<net.minecraft.world.entity.animal.PolarBear> POLAR_BEAR = (EntityType) of(new ResourceLocation("polar_bear"));
    public static final EntityType<net.minecraft.world.entity.projectile.ThrownPotion> POTION = (EntityType) of(new ResourceLocation("potion"));
    public static final EntityType<net.minecraft.world.entity.animal.Pufferfish> PUFFERFISH = (EntityType) of(new ResourceLocation("pufferfish"));
    public static final EntityType<net.minecraft.world.entity.animal.Rabbit> RABBIT = (EntityType) of(new ResourceLocation("rabbit"));
    public static final EntityType<net.minecraft.world.entity.monster.Ravager> RAVAGER = (EntityType) of(new ResourceLocation("ravager"));
    public static final EntityType<net.minecraft.world.entity.animal.Salmon> SALMON = (EntityType) of(new ResourceLocation("salmon"));
    public static final EntityType<net.minecraft.world.entity.animal.Sheep> SHEEP = (EntityType) of(new ResourceLocation("sheep"));
    public static final EntityType<net.minecraft.world.entity.monster.Shulker> SHULKER = (EntityType) of(new ResourceLocation("shulker"));
    public static final EntityType<net.minecraft.world.entity.projectile.ShulkerBullet> SHULKER_BULLET = (EntityType) of(new ResourceLocation("shulker_bullet"));
    public static final EntityType<net.minecraft.world.entity.monster.Silverfish> SILVERFISH = (EntityType) of(new ResourceLocation("silverfish"));
    public static final EntityType<net.minecraft.world.entity.monster.Skeleton> SKELETON = (EntityType) of(new ResourceLocation("skeleton"));
    public static final EntityType<net.minecraft.world.entity.animal.horse.SkeletonHorse> SKELETON_HORSE = (EntityType) of(new ResourceLocation("skeleton_horse"));
    public static final EntityType<net.minecraft.world.entity.monster.Slime> SLIME = (EntityType) of(new ResourceLocation("slime"));
    public static final EntityType<net.minecraft.world.entity.projectile.SmallFireball> SMALL_FIREBALL = (EntityType) of(new ResourceLocation("small_fireball"));
    public static final EntityType<net.minecraft.world.entity.animal.sniffer.Sniffer> SNIFFER = (EntityType) of(new ResourceLocation("sniffer"));
    public static final EntityType<net.minecraft.world.entity.animal.SnowGolem> SNOW_GOLEM = (EntityType) of(new ResourceLocation("snow_golem"));
    public static final EntityType<net.minecraft.world.entity.projectile.Snowball> SNOWBALL = (EntityType) of(new ResourceLocation("snowball"));
    public static final EntityType<net.minecraft.world.entity.vehicle.MinecartSpawner> SPAWNER_MINECART = (EntityType) of(new ResourceLocation("spawner_minecart"));
    public static final EntityType<net.minecraft.world.entity.projectile.SpectralArrow> SPECTRAL_ARROW = (EntityType) of(new ResourceLocation("spectral_arrow"));
    public static final EntityType<net.minecraft.world.entity.monster.Spider> SPIDER = (EntityType) of(new ResourceLocation("spider"));
    public static final EntityType<net.minecraft.world.entity.animal.Squid> SQUID = (EntityType) of(new ResourceLocation("squid"));
    public static final EntityType<net.minecraft.world.entity.monster.Stray> STRAY = (EntityType) of(new ResourceLocation("stray"));
    public static final EntityType<net.minecraft.world.entity.monster.Strider> STRIDER = (EntityType) of(new ResourceLocation("strider"));
    public static final EntityType<net.minecraft.world.entity.animal.frog.Tadpole> TADPOLE = (EntityType) of(new ResourceLocation("tadpole"));
    public static final EntityType<net.minecraft.world.entity.Display.TextDisplay> TEXT_DISPLAY = (EntityType) of(new ResourceLocation("text_display"));
    public static final EntityType<net.minecraft.world.entity.item.PrimedTnt> TNT = (EntityType) of(new ResourceLocation("tnt"));
    public static final EntityType<net.minecraft.world.entity.vehicle.MinecartTNT> TNT_MINECART = (EntityType) of(new ResourceLocation("tnt_minecart"));
    public static final EntityType<net.minecraft.world.entity.animal.horse.TraderLlama> TRADER_LLAMA = (EntityType) of(new ResourceLocation("trader_llama"));
    public static final EntityType<net.minecraft.world.entity.projectile.ThrownTrident> TRIDENT = (EntityType) of(new ResourceLocation("trident"));
    public static final EntityType<net.minecraft.world.entity.animal.TropicalFish> TROPICAL_FISH = (EntityType) of(new ResourceLocation("tropical_fish"));
    public static final EntityType<net.minecraft.world.entity.animal.Turtle> TURTLE = (EntityType) of(new ResourceLocation("turtle"));
    public static final EntityType<net.minecraft.world.entity.monster.Vex> VEX = (EntityType) of(new ResourceLocation("vex"));
    public static final EntityType<net.minecraft.world.entity.npc.Villager> VILLAGER = (EntityType) of(new ResourceLocation("villager"));
    public static final EntityType<net.minecraft.world.entity.monster.Vindicator> VINDICATOR = (EntityType) of(new ResourceLocation("vindicator"));
    public static final EntityType<net.minecraft.world.entity.npc.WanderingTrader> WANDERING_TRADER = (EntityType) of(new ResourceLocation("wandering_trader"));
    public static final EntityType<net.minecraft.world.entity.monster.warden.Warden> WARDEN = (EntityType) of(new ResourceLocation("warden"));
    public static final EntityType<net.minecraft.world.entity.monster.Witch> WITCH = (EntityType) of(new ResourceLocation("witch"));
    public static final EntityType<net.minecraft.world.entity.boss.wither.WitherBoss> WITHER = (EntityType) of(new ResourceLocation("wither"));
    public static final EntityType<net.minecraft.world.entity.monster.WitherSkeleton> WITHER_SKELETON = (EntityType) of(new ResourceLocation("wither_skeleton"));
    public static final EntityType<net.minecraft.world.entity.projectile.WitherSkull> WITHER_SKULL = (EntityType) of(new ResourceLocation("wither_skull"));
    public static final EntityType<net.minecraft.world.entity.animal.Wolf> WOLF = (EntityType) of(new ResourceLocation("wolf"));
    public static final EntityType<net.minecraft.world.entity.monster.Zoglin> ZOGLIN = (EntityType) of(new ResourceLocation("zoglin"));
    public static final EntityType<net.minecraft.world.entity.monster.Zombie> ZOMBIE = (EntityType) of(new ResourceLocation("zombie"));
    public static final EntityType<net.minecraft.world.entity.animal.horse.ZombieHorse> ZOMBIE_HORSE = (EntityType) of(new ResourceLocation("zombie_horse"));
    public static final EntityType<net.minecraft.world.entity.monster.ZombieVillager> ZOMBIE_VILLAGER = (EntityType) of(new ResourceLocation("zombie_villager"));
    public static final EntityType<net.minecraft.world.entity.monster.ZombifiedPiglin> ZOMBIFIED_PIGLIN = (EntityType) of(new ResourceLocation("zombified_piglin"));
    public static final EntityType<net.minecraft.world.entity.projectile.FishingHook> FISHING_BOBBER = (EntityType) of(new ResourceLocation("fishing_bobber"));

    /** 바닐라 noSave 종류(저장하지 않는다): 1.21.1 바닐라 EntityType 의 noSave 넷. */
    private static final java.util.Set<String> NO_SAVE = java.util.Set.of("leash_knot", "lightning_bolt", "player", "fishing_bobber");

    /** 바닐라 canSerialize: 청크에 저장되는 종류인가(플레이어·번개·낚시찌·끈 매듭은 거짓). */
    public boolean canSerialize() { return !("minecraft".equals(key.getNamespace()) && NO_SAVE.contains(key.getPath())); }

    /** 바닐라 {@code EntityType.byString}: "zombie"·"minecraft:zombie". 모르는 종류는 빈 값. */
    public static Optional<EntityType<?>> byString(String name) {
        ResourceLocation k = name == null ? null : ResourceLocation.tryParse(name);
        if (k == null || !"minecraft".equals(k.getNamespace())) return Optional.empty();
        org.bukkit.entity.EntityType t = org.bukkit.entity.EntityType.fromName(k.getPath());
        return t == null ? Optional.empty() : Optional.of(of(k));
    }

    /** 바닐라 {@code EntityType.by(nbt)}: "id" 의 종류(모르면 빈 값). 바닐라처럼 id 를 {@code ResourceLocation.parse} 로 읽어 잘못된 id 는 ResourceLocationException. */
    public static Optional<EntityType<?>> by(net.minecraft.nbt.CompoundTag nbt) {
        ResourceLocation k = new ResourceLocation(nbt.getString("id"));
        if (!"minecraft".equals(k.getNamespace()) || org.bukkit.entity.EntityType.fromName(k.getPath()) == null) return Optional.empty();
        return Optional.of(of(k));
    }

    /** 바닐라 {@code EntityType.create(nbt, level)}: 종류를 만들어 nbt 를 싣는다. 모르는 종류·만들 수 없는 종류는 경고를 남기고 빈 값. */
    public static Optional<Entity> create(net.minecraft.nbt.CompoundTag nbt, net.minecraft.world.level.Level level) {
        Optional<Entity> e = by(nbt).map(t -> t.create(level));
        if (e.isPresent()) e.get().load(nbt);
        else org.slf4j.LoggerFactory.getLogger(EntityType.class).warn("Skipping Entity with id {}", nbt.getString("id"));
        return e;
    }

    /**
     * 바닐라 {@code EntityType.loadEntityRecursive}(NMS shim 5e-3 — Axiom 엔티티 놓기): nbt 로 엔티티를 만들어 싣고 처리 함수를 적용한 뒤(null 이면 null),
     * "Passengers" 의 승객마다 같은 방법으로 만들어 강제로 태운다. 읽다 실패하면 경고를 남기고 null. 돌려준 묶음은 아직 월드에 없고
     * {@code ServerLevel#tryAddFreshEntityWithPassengers}·{@code addFreshEntityWithPassengers} 로 넣는다(태우기는 그때 서버가 한다).
     */
    public static Entity loadEntityRecursive(net.minecraft.nbt.CompoundTag nbt, net.minecraft.world.level.Level level, java.util.function.Function<Entity, Entity> fn) {
        Optional<Entity> made;
        try {
            made = create(nbt, level);
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(EntityType.class).warn("Exception loading entity: ", e);
            return null;
        }
        Entity e = made.map(fn).orElse(null);
        if (e == null) return null;
        if (nbt.contains("Passengers", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag list = nbt.getList("Passengers", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                Entity p = loadEntityRecursive(list.getCompound(i), level, fn);
                if (p != null) p.furnaceRideDetached(e);
            }
        }
        return e;
    }

    /** 바닐라 {@code is(tag)}(내장 등록 손잡이의 태그): 서버 엔티티 종류 태그(데이터 팩 그대로, 다시 불러오면 새 값). */
    public boolean is(net.minecraft.tags.TagKey<EntityType<?>> tag) {
        return org.domi.furnace.api.Furnace.server().gameRegistries().isTagged("minecraft:entity_type", tag.location().toString(), key.toString());
    }

    /** 바닐라 {@code EntityType.getKey}. */
    public static ResourceLocation getKey(EntityType<?> type) { return type.key; }

    /** 호환 모듈 전용: 키로 같은 객체를 돌려준다. */
    public static EntityType<?> of(ResourceLocation key) { return BY_KEY.computeIfAbsent(key == null ? DEFAULT_KEY : key, EntityType::new); }

    public ResourceLocation furnaceKey() { return key; }

    /** 서버의 이 종류 고정 정보(바닐라 EntityType 의 category·canSummon·canSpawnFarFromPlayer·fireImmune 필드 값). 처음 물을 때 한 번. */
    private volatile org.domi.furnace.api.internal.Internals.EntityTypeMeta furnaceMeta;

    private org.domi.furnace.api.internal.Internals.EntityTypeMeta furnaceMeta() {
        var m = furnaceMeta;
        if (m == null) furnaceMeta = m = org.domi.furnace.compat.CompatInternals.get().entityTypeMeta(key.toString());
        return m;
    }

    /** 바닐라 getCategory: 이 종류의 몹 분류(자연 스폰 한도·사라짐 거리). */
    public MobCategory getCategory() {
        String c = furnaceMeta().category();
        for (MobCategory m : MobCategory.values()) if (m.getSerializedName().equals(c)) return m;
        throw new IllegalStateException("unknown mob category from the server: " + c);
    }

    /** 바닐라 canSummon: /summon 으로 만들 수 있는가. */
    public boolean canSummon() { return furnaceMeta().canSummon(); }

    /** 바닐라 fireImmune: 불·용암 피해를 받지 않는가. */
    public boolean fireImmune() { return furnaceMeta().fireImmune(); }

    /** 바닐라 canSpawnFarFromPlayer: 플레이어에게서 먼 곳(사라짐 거리 밖)에도 자연 스폰되는가. */
    public boolean canSpawnFarFromPlayer() { return furnaceMeta().canSpawnFarFromPlayer(); }

    /**
     * 바닐라 {@code EntityType#create(Level)}(T-212): 아직 월드에 없는 새 엔티티. 플레이어·낚시찌처럼 따로 만들 수 없는 종류는 null(바닐라 공장이 null).
     * 돌려준 엔티티는 {@code load}·{@code absMoveTo}·{@code setUUID} 를 기록했다가 {@code ServerLevel#addFreshEntity} 때 서버 엔티티로 만든다
     * (Furnace 엔티티는 넣을 region 의 레벨에 묶여 만들어지기 때문). 객체는 그 종류의 바닐라 클래스다(좀비는 Zombie — 그 Bukkit 객체의 getHandle 과 같은 클래스, T-232).
     * 1.20.1 엔티티 종류는 모두 기본 기능 플래그라 {@code isEnabled} 로 거르는 종류는 없다.
     */
    public Entity create(net.minecraft.world.level.Level level) {
        org.bukkit.entity.EntityType bt = "minecraft".equals(key.getNamespace()) ? org.bukkit.entity.EntityType.fromName(key.getPath()) : null;
        // Bukkit 의 isSpawnable 은 아이템·떨어지는 블록·폭죽도 거짓이라 쓰지 않는다 — 바닐라 공장이 null 인 것은 둘뿐
        if (bt == null || bt == org.bukkit.entity.EntityType.PLAYER || bt == org.bukkit.entity.EntityType.FISHING_HOOK) return null;
        return org.domi.furnace.compat.nms.NmsEntityKinds.createFresh(this, level);   // 그 종류의 바닐라 클래스(T-232)
    }

    @Override
    public String toString() { return "entity." + key.getNamespace() + "." + key.getPath(); }
    /** 바닐라 getDescriptionId: "entity.minecraft.zombie"(바닐라는 처음 물을 때 만들어 둔다 — 값이 같아 매번 만든다). */
    public String getDescriptionId() { return net.minecraft.Util.makeDescriptionId("entity", key); }
    private volatile net.minecraft.network.chat.Component furnaceDescription;
    /** 바닐라 getDescription: 번역 문구(처음 물을 때 한 번 만들어 같은 객체). */
    public net.minecraft.network.chat.Component getDescription() {
        var d = furnaceDescription;
        if (d == null) furnaceDescription = d = net.minecraft.network.chat.Component.translatable(getDescriptionId());
        return d;
    }
    private volatile ResourceLocation furnaceLootTable;
    /** 바닐라 getDefaultLootTable: "minecraft:entities/zombie"(처음 물을 때 한 번 만들어 같은 객체). */
    public ResourceLocation getDefaultLootTable() {
        var t = furnaceLootTable;
        if (t == null) furnaceLootTable = t = key.withPrefix("entities/");
        return t;
    }
}
