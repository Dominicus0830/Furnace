package io.papermc.paper.configuration;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import io.papermc.paper.configuration.type.BooleanOrDefault;
import io.papermc.paper.configuration.type.DespawnRange;
import io.papermc.paper.configuration.type.Duration;
import io.papermc.paper.configuration.type.DurationOrDisabled;
import io.papermc.paper.configuration.type.fallback.ArrowDespawnRate;
import io.papermc.paper.configuration.type.fallback.AutosavePeriod;
import io.papermc.paper.configuration.type.number.DoubleOr;
import io.papermc.paper.configuration.type.number.IntOr;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.domi.furnace.compat.nms.NmsShell;

/**
 * Paper 월드별 설정({@code Level#paperConfig()}). Furnace 는 Paper 설정 파일(paper-world 설정)을 읽지 않으므로 모든 값이 Paper 1.21.1 기본값이다
 * (기본값·구역 구조는 Paper jar 의 필드 초기화 그대로 — 바닐라 대조 2026-12-05). 예외: {@code anticheat.antiXray} 는
 * furnace.yml 의 anti-xray 묶음에서 채운다(AntiXrayView).
 * <p>Paper 는 구역(entities·chunks 등) 필드를 설정 읽기(configurate)가 채우지만 여기서는 선언과 함께 만든다 — 결과(기본값 객체)는 같다.
 * Paper 생성자 {@code (SpigotWorldConfig, ResourceLocation)}·{@link Entities.TrackingRangeY} 의 {@code get(Entity, int)}(Spigot 활성 범위 종류가 필요)는
 * 두지 않았다(껍데기 합치기가 "아직 없음" 몸통을 붙인다).
 */
public class WorldConfiguration extends ConfigurationPart {

    static final int CURRENT_VERSION = 31;

    public int version = CURRENT_VERSION;
    public Anticheat anticheat = new Anticheat();
    public Entities entities = new Entities();
    public Lootables lootables = new Lootables();
    public MaxGrowthHeight maxGrowthHeight = new MaxGrowthHeight();
    public Scoreboards scoreboards = new Scoreboards();
    public Environment environment = new Environment();
    public Spawn spawn = new Spawn();
    public Maps maps = new Maps();
    public Fixes fixes = new Fixes();
    public UnsupportedSettings unsupportedSettings = new UnsupportedSettings();
    public Hopper hopper = new Hopper();
    public Collisions collisions = new Collisions();
    public Chunks chunks = new Chunks();
    public FishingTimeRange fishingTimeRange = new FishingTimeRange();
    public TickRates tickRates = new TickRates();
    public FeatureSeeds featureSeeds = new FeatureSeeds();
    public CommandBlocks commandBlocks = new CommandBlocks();
    public Misc misc = new Misc();

    WorldConfiguration() {}

    /** Paper: 기본값 묶음(월드 기본 설정 파일)인가. Furnace 의 월드별 값은 늘 그 월드의 것이다. */
    public boolean isDefault() { return false; }

    /** 서버의 월드 하나에 붙는 값(Furnace — 서버마다 같은 기본값). */
    public static WorldConfiguration furnaceDefaults() {
        WorldConfiguration c = new WorldConfiguration();
        var f = org.domi.furnace.api.Furnace.serverOrNull();
        if (f == null) return c;
        var values = org.domi.furnace.compat.CompatInternals.of(f).paperSettings();   // 서버가 실제로 쓰는 값(지금은 모든 월드가 같다)
        c.entities.behavior.phantomsDoNotSpawnOnCreativePlayers = !"false".equals(values.get("entities.behavior.phantoms-do-not-spawn-on-creative-players"));
        c.entities.behavior.phantomsOnlyAttackInsomniacs = !"false".equals(values.get("entities.behavior.phantoms-only-attack-insomniacs"));
        c.entities.behavior.playerInsomniaStartTicks = Integer.parseInt(values.getOrDefault("entities.behavior.player-insomnia-start-ticks", "72000"));
        return c;
    }

    /** 바닐라 {@code NaturalSpawner.SPAWNING_CATEGORIES}: MISC 를 뺀 몹 분류(같은 식). */
    private static MobCategory[] spawningCategories() {
        return Arrays.stream(MobCategory.values()).filter(c -> c != MobCategory.MISC).toArray(MobCategory[]::new);
    }

    public class Anticheat extends ConfigurationPart {
        public Obfuscation obfuscation = new Obfuscation();
        public AntiXray antiXray = new AntiXray();

        public Anticheat() {}

        public class Obfuscation extends ConfigurationPart {
            public Items items = new Items();

            public Obfuscation() {}

            public class Items extends ConfigurationPart {
                public boolean hideItemmeta = false;
                public boolean hideDurability = false;
                public boolean hideItemmetaWithVisualEffects = false;

                public Items() {}
            }
        }

        public class AntiXray extends ConfigurationPart {
            public boolean enabled = false;
            public io.papermc.paper.configuration.type.EngineMode engineMode = io.papermc.paper.configuration.type.EngineMode.HIDE;
            public int maxBlockHeight = 64;
            public int updateRadius = 2;
            public boolean lavaObscures = false;
            public boolean usePermission = false;
            public List<Block> hiddenBlocks = List.of(Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE, Blocks.RAW_COPPER_BLOCK, Blocks.GOLD_ORE,
                    Blocks.DEEPSLATE_GOLD_ORE, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.RAW_IRON_BLOCK, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE,
                    Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE, Blocks.MOSSY_COBBLESTONE, Blocks.OBSIDIAN, Blocks.CHEST, Blocks.DIAMOND_ORE,
                    Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.CLAY, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
                    Blocks.ENDER_CHEST);
            public List<Block> replacementBlocks = List.of(Blocks.STONE, Blocks.OAK_PLANKS, Blocks.DEEPSLATE);

            public AntiXray() {}
        }
    }

    public class Entities extends ConfigurationPart {
        public boolean entitiesTargetWithFollowRange = false;
        public MobEffects mobEffects = new MobEffects();
        public ArmorStands armorStands = new ArmorStands();
        public Markers markers = new Markers();
        public Sniffer sniffer = new Sniffer();
        public Spawning spawning = new Spawning();
        public Behavior behavior = new Behavior();
        public TrackingRangeY trackingRangeY = new TrackingRangeY();

        public Entities() {}

        public class MobEffects extends ConfigurationPart {
            public boolean spidersImmuneToPoisonEffect = true;
            public ImmuneToWitherEffect immuneToWitherEffect = new ImmuneToWitherEffect();

            public MobEffects() {}

            public class ImmuneToWitherEffect extends ConfigurationPart {
                public boolean wither = true;
                public boolean witherSkeleton = true;

                public ImmuneToWitherEffect() {}
            }
        }

        public class ArmorStands extends ConfigurationPart {
            public boolean doCollisionEntityLookups = true;
            public boolean tick = true;

            public ArmorStands() {}
        }

        public class Markers extends ConfigurationPart {
            public boolean tick = true;

            public Markers() {}
        }

        public class Sniffer extends ConfigurationPart {
            public IntOr.Default hatchTime = IntOr.Default.USE_DEFAULT;
            public IntOr.Default boostedHatchTime = IntOr.Default.USE_DEFAULT;

            public Sniffer() {}
        }

        public class Spawning extends ConfigurationPart {
            public ArrowDespawnRate nonPlayerArrowDespawnRate = ArrowDespawnRate.furnaceDefault();
            public ArrowDespawnRate creativeArrowDespawnRate = ArrowDespawnRate.furnaceDefault();
            public boolean filterBadTileEntityNbtFromFallingBlocks = true;
            /** Paper: NBT 경로 5개를 바닐라 NBT 경로 인자로 풀어 둔다. 그 형식은 전체 껍데기에만 있어 이름으로 부르지 못하므로 실행 때 찾아 부른다. */
            public List<?> filteredEntityTagNbtPaths = nbtPaths(List.of("Pos", "Motion", "SleepingX", "SleepingY", "SleepingZ"));
            public boolean disableMobSpawnerSpawnEggTransformation = false;
            public boolean perPlayerMobSpawns = true;
            public boolean scanForLegacyEnderDragon = true;
            public Reference2IntMap<MobCategory> spawnLimits = Util.make(new Reference2IntOpenHashMap<>(spawningCategories().length),
                    map -> Arrays.stream(spawningCategories()).forEach(category -> map.put(category, -1)));
            public Map<MobCategory, DespawnRangePair> despawnRanges = Arrays.stream(MobCategory.values())
                    .collect(Collectors.toMap(Function.identity(), category -> DespawnRangePair.createDefault()));
            public DespawnRange.Shape despawnRangeShape = DespawnRange.Shape.ELLIPSOID;
            public Reference2IntMap<MobCategory> ticksPerSpawn = Util.make(new Reference2IntOpenHashMap<>(spawningCategories().length),
                    map -> Arrays.stream(spawningCategories()).forEach(category -> map.put(category, -1)));
            public WaterAnimalSpawnHeight wateranimalSpawnHeight = new WaterAnimalSpawnHeight();
            public SlimeSpawnHeight slimeSpawnHeight = new SlimeSpawnHeight();
            public WanderingTrader wanderingTrader = new WanderingTrader();
            public boolean allChunksAreSlimeChunks = false;
            public DoubleOr.Default skeletonHorseThunderSpawnChance = DoubleOr.Default.USE_DEFAULT;
            public boolean ironGolemsCanSpawnInAir = false;
            public boolean countAllMobsForSpawning = false;
            public IntOr.Default monsterSpawnMaxLightLevel = IntOr.Default.USE_DEFAULT;
            public DuplicateUUID duplicateUuid = new DuplicateUUID();
            public AltItemDespawnRate altItemDespawnRate = new AltItemDespawnRate();

            public Spawning() {
                // Paper 생성자 끝: 분류마다 사라짐 거리를 바닐라 거리로 미리 계산한다.
                for (Map.Entry<MobCategory, DespawnRangePair> e : despawnRanges.entrySet()) {
                    MobCategory category = e.getKey();
                    DespawnRangePair range = e.getValue();
                    range.hard().preComputed(category.getDespawnDistance(), category.getSerializedName());
                    range.soft().preComputed(category.getNoDespawnDistance(), category.getSerializedName());
                }
            }

            public class WaterAnimalSpawnHeight extends ConfigurationPart {
                public IntOr.Default maximum = IntOr.Default.USE_DEFAULT;
                public IntOr.Default minimum = IntOr.Default.USE_DEFAULT;

                public WaterAnimalSpawnHeight() {}
            }

            public class SlimeSpawnHeight extends ConfigurationPart {
                public SurfaceSpawnableSlimeBiome surfaceBiome = new SurfaceSpawnableSlimeBiome();
                public SlimeChunk slimeChunk = new SlimeChunk();

                public SlimeSpawnHeight() {}

                public class SurfaceSpawnableSlimeBiome extends ConfigurationPart {
                    public double maximum = 70.0;
                    public double minimum = 50.0;

                    public SurfaceSpawnableSlimeBiome() {}
                }

                public class SlimeChunk extends ConfigurationPart {
                    public double maximum = 40.0;

                    public SlimeChunk() {}
                }
            }

            public class WanderingTrader extends ConfigurationPart {
                public int spawnMinuteLength = 1200;
                public int spawnDayLength = 24000;
                public int spawnChanceFailureIncrement = 25;
                public int spawnChanceMin = 25;
                public int spawnChanceMax = 75;

                public WanderingTrader() {}
            }

            public class DuplicateUUID extends ConfigurationPart {
                public DuplicateUUIDMode mode = DuplicateUUIDMode.SAFE_REGEN;
                public int safeRegenDeleteRange = 32;

                public DuplicateUUID() {}

                public enum DuplicateUUIDMode {
                    SAFE_REGEN, DELETE, NOTHING, WARN
                }
            }

            public class AltItemDespawnRate extends ConfigurationPart {
                public boolean enabled = false;
                public Reference2IntMap<Item> items = new Reference2IntOpenHashMap<>(Map.of(Items.COBBLESTONE, 300));

                public AltItemDespawnRate() {}
            }

            public record DespawnRangePair(DespawnRange hard, DespawnRange soft) {
                public static DespawnRangePair createDefault() {
                    return new DespawnRangePair(new DespawnRange(IntOr.Default.USE_DEFAULT), new DespawnRange(IntOr.Default.USE_DEFAULT));
                }
            }
        }

        public class Behavior extends ConfigurationPart {
            private static final List<EntityType<?>> ZOMBIE_LIKE = List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.ZOMBIE_VILLAGER, EntityType.ZOMBIFIED_PIGLIN);

            public boolean disableChestCatDetection = false;
            public boolean spawnerNerfedMobsShouldJump = false;
            public int experienceMergeMaxValue = -1;
            public boolean shouldRemoveDragon = false;
            public boolean zombiesTargetTurtleEggs = true;
            public boolean piglinsGuardChests = true;
            public double babyZombieMovementModifier = 0.5;
            public boolean allowSpiderWorldBorderClimbing = true;
            /** Paper: 좀비류는 {@code Zombie.DOOR_BREAKING_PREDICATE}(어려움), 변명자는 {@code Vindicator.DOOR_BREAKING_PREDICATE}(보통·어려움) 로 거른 난이도. */
            public Map<EntityType<?>, List<Difficulty>> doorBreakingDifficulty = Util.make(new IdentityHashMap<>(), map -> {
                for (EntityType<?> type : ZOMBIE_LIKE) {
                    map.put(type, Arrays.stream(Difficulty.values()).filter(d -> d == Difficulty.HARD).toList());
                }
                map.put(EntityType.VINDICATOR, Arrays.stream(Difficulty.values()).filter(d -> d == Difficulty.NORMAL || d == Difficulty.HARD).toList());
            });
            public boolean disableCreeperLingeringEffect = false;
            public boolean enderDragonsDeathAlwaysPlacesDragonEgg = false;
            public boolean phantomsDoNotSpawnOnCreativePlayers = true;
            public boolean phantomsOnlyAttackInsomniacs = true;
            public int playerInsomniaStartTicks = 72000;
            public int phantomsSpawnAttemptMinSeconds = 60;
            public int phantomsSpawnAttemptMaxSeconds = 119;
            public boolean parrotsAreUnaffectedByPlayerMovement = false;
            public DoubleOr.Default zombieVillagerInfectionChance = DoubleOr.Default.USE_DEFAULT;
            public MobsCanAlwaysPickUpLoot mobsCanAlwaysPickUpLoot = new MobsCanAlwaysPickUpLoot();
            public boolean disablePlayerCrits = false;
            public boolean nerfPigmenFromNetherPortals = false;
            public boolean onlyMergeItemsHorizontally = false;
            public PillagerPatrols pillagerPatrols = new PillagerPatrols();

            public Behavior() {}

            public class MobsCanAlwaysPickUpLoot extends ConfigurationPart {
                public boolean zombies = false;
                public boolean skeletons = false;

                public MobsCanAlwaysPickUpLoot() {}
            }

            public class PillagerPatrols extends ConfigurationPart {
                public boolean disable = false;
                public double spawnChance = 0.2;
                public SpawnDelay spawnDelay = new SpawnDelay();
                public Start start = new Start();

                public PillagerPatrols() {}

                public class SpawnDelay extends ConfigurationPart {
                    public boolean perPlayer = false;
                    public int ticks = 12000;

                    public SpawnDelay() {}
                }

                public class Start extends ConfigurationPart {
                    public boolean perPlayer = false;
                    public int day = 5;

                    public Start() {}
                }
            }
        }

        public class TrackingRangeY extends ConfigurationPart {
            public boolean enabled = false;
            public IntOr.Default player = IntOr.Default.USE_DEFAULT;
            public IntOr.Default animal = IntOr.Default.USE_DEFAULT;
            public IntOr.Default monster = IntOr.Default.USE_DEFAULT;
            public IntOr.Default misc = IntOr.Default.USE_DEFAULT;
            public IntOr.Default display = IntOr.Default.USE_DEFAULT;
            public IntOr.Default other = IntOr.Default.USE_DEFAULT;

            public TrackingRangeY() {}
        }
    }

    public class Lootables extends ConfigurationPart {
        public boolean autoReplenish = false;
        public boolean restrictPlayerReloot = true;
        public DurationOrDisabled restrictPlayerRelootTime = DurationOrDisabled.USE_DISABLED;
        public boolean resetSeedOnFill = true;
        public int maxRefills = -1;
        public Duration refreshMin = Duration.of("12h");
        public Duration refreshMax = Duration.of("2d");
        public boolean retainUnlootedShulkerBoxLootTableOnNonPlayerBreak = true;

        public Lootables() {}
    }

    public class MaxGrowthHeight extends ConfigurationPart {
        public int cactus = 3;
        public int reeds = 3;
        public Bamboo bamboo = new Bamboo();

        public MaxGrowthHeight() {}

        public class Bamboo extends ConfigurationPart {
            public int max = 16;
            public int min = 11;

            public Bamboo() {}
        }
    }

    public class Scoreboards extends ConfigurationPart {
        public boolean allowNonPlayerEntitiesOnScoreboards = true;
        public boolean useVanillaWorldScoreboardNameColoring = false;

        public Scoreboards() {}
    }

    public class Environment extends ConfigurationPart {
        public boolean disableThunder = false;
        public boolean disableIceAndSnow = false;
        public boolean optimizeExplosions = false;
        public boolean disableExplosionKnockback = false;
        public boolean generateFlatBedrock = false;
        public FrostedIce frostedIce = new FrostedIce();
        public DoubleOr.Disabled voidDamageAmount = new DoubleOr.Disabled(OptionalDouble.of(4.0));
        public double voidDamageMinBuildHeightOffset = -64.0;
        public TreasureMaps treasureMaps = new TreasureMaps();
        public int fireTickDelay = 30;
        public int waterOverLavaFlowSpeed = 5;
        public int portalSearchRadius = 128;
        public int portalCreateRadius = 16;
        public boolean portalSearchVanillaDimensionScaling = true;
        public boolean disableTeleportationSuffocationCheck = false;
        public IntOr.Disabled netherCeilingVoidDamageHeight = IntOr.Disabled.DISABLED;
        public int maxFluidTicks = 65536;
        public int maxBlockTicks = 65536;
        public boolean locateStructuresOutsideWorldBorder = false;

        public Environment() {}

        public class FrostedIce extends ConfigurationPart {
            public boolean enabled = true;
            public Delay delay = new Delay();

            public FrostedIce() {}

            public class Delay extends ConfigurationPart {
                public int min = 20;
                public int max = 40;

                public Delay() {}
            }
        }

        public class TreasureMaps extends ConfigurationPart {
            public boolean enabled = true;
            public boolean findAlreadyDiscoveredVillager = false;
            public BooleanOrDefault findAlreadyDiscoveredLootTable = BooleanOrDefault.USE_DEFAULT;

            public TreasureMaps() {}
        }
    }

    public class Spawn extends ConfigurationPart {
        public boolean allowUsingSignsInsideSpawnProtection = false;

        public Spawn() {}
    }

    public class Maps extends ConfigurationPart {
        public int itemFrameCursorLimit = 128;
        public int itemFrameCursorUpdateInterval = 10;

        public Maps() {}
    }

    public class Fixes extends ConfigurationPart {
        public boolean fixItemsMergingThroughWalls = false;
        public boolean disableUnloadedChunkEnderpearlExploit = true;
        public boolean preventTntFromMovingInWater = false;
        public boolean splitOverstackedLoot = true;
        public IntOr.Disabled fallingBlockHeightNerf = IntOr.Disabled.DISABLED;
        public IntOr.Disabled tntEntityHeightNerf = IntOr.Disabled.DISABLED;

        public Fixes() {}
    }

    public class UnsupportedSettings extends ConfigurationPart {
        public boolean fixInvulnerableEndCrystalExploit = true;
        public boolean disableWorldTickingWhenEmpty = false;

        public UnsupportedSettings() {}
    }

    public class Hopper extends ConfigurationPart {
        public boolean cooldownWhenFull = true;
        public boolean disableMoveEvent = false;
        public boolean ignoreOccludingBlocks = false;

        public Hopper() {}
    }

    public class Collisions extends ConfigurationPart {
        public boolean onlyPlayersCollide = false;
        public boolean allowVehicleCollisions = true;
        public boolean fixClimbingBypassingCrammingRule = false;
        public int maxEntityCollisions = 8;
        public boolean allowPlayerCrammingDamage = false;

        public Collisions() {}
    }

    public class Chunks extends ConfigurationPart {
        public AutosavePeriod autoSaveInterval = AutosavePeriod.def();
        public int maxAutoSaveChunksPerTick = 24;
        public int fixedChunkInhabitedTime = -1;
        public boolean preventMovingIntoUnloadedChunks = false;
        public Duration delayChunkUnloadsBy = Duration.of("10s");
        public Reference2IntMap<EntityType<?>> entityPerChunkSaveLimit = Util.make(new Reference2IntOpenHashMap<>(), map -> {
            map.defaultReturnValue(-1);
            map.put(EntityType.EXPERIENCE_ORB, -1);
            map.put(EntityType.SNOWBALL, -1);
            map.put(EntityType.ENDER_PEARL, -1);
            map.put(EntityType.ARROW, -1);
            map.put(EntityType.FIREBALL, -1);
            map.put(EntityType.SMALL_FIREBALL, -1);
        });
        public boolean flushRegionsOnSave = false;

        public Chunks() {}
    }

    public class FishingTimeRange extends ConfigurationPart {
        public int minimum = 100;
        public int maximum = 600;

        public FishingTimeRange() {}
    }

    public class TickRates extends ConfigurationPart {
        public int grassSpread = 1;
        public int containerUpdate = 1;
        public int mobSpawner = 1;
        public int wetFarmland = 1;
        public int dryFarmland = 1;
        public Table<EntityType<?>, String, Integer> sensor = Util.make(HashBasedTable.create(), table -> table.put(EntityType.VILLAGER, "secondarypoisensor", 40));
        public Table<EntityType<?>, String, Integer> behavior = Util.make(HashBasedTable.create(), table -> table.put(EntityType.VILLAGER, "validatenearbypoi", -1));

        public TickRates() {}
    }

    public class FeatureSeeds extends ConfigurationPart {
        public boolean generateRandomSeedsForAll = false;
        public Reference2LongMap<Object> features = new Reference2LongOpenHashMap<>();

        public FeatureSeeds() {
            // Paper postProcess(설정 읽기 뒤): 없는 지형지물은 -1(시드 따로 안 씀).
            features.defaultReturnValue(-1L);
        }
    }

    public class CommandBlocks extends ConfigurationPart {
        public int permissionsLevel = 2;
        public boolean forceFollowPermLevel = true;

        public CommandBlocks() {}
    }

    public class Misc extends ConfigurationPart {
        public int lightQueueSize = 20;
        public boolean updatePathfindingOnBlockUpdate = true;
        public boolean showSignClickCommandFailureMsgsToPlayer = false;
        public RedstoneImplementation redstoneImplementation = RedstoneImplementation.VANILLA;
        public AlternateCurrentUpdateOrder alternateCurrentUpdateOrder = AlternateCurrentUpdateOrder.HORIZONTAL_FIRST_OUTWARD;
        public boolean disableEndCredits = false;
        public DoubleOr.Default maxLeashDistance = DoubleOr.Default.USE_DEFAULT;
        public boolean disableSprintInterruptionOnAttack = false;
        public int shieldBlockingDelay = 5;
        public boolean disableRelativeProjectileVelocity = false;

        public Misc() {}

        public enum RedstoneImplementation {
            VANILLA, EIGENCRAFT, ALTERNATE_CURRENT
        }

        public enum AlternateCurrentUpdateOrder {
            HORIZONTAL_FIRST_OUTWARD, HORIZONTAL_FIRST_INWARD, VERTICAL_FIRST_OUTWARD, VERTICAL_FIRST_INWARD
        }
    }

    /**
     * Paper {@code NbtPathSerializer.fromString}: 문자열마다 바닐라 {@code NbtPathArgument.nbtPath().parse(...)} 로 푼 목록(바꿀 수 없는 복사본).
     * 그 형식은 전체 껍데기(바닐라 몸통 복사)에만 있어 이름으로 부르지 못하므로 실행 때 찾는다. 껍데기 jar 가 없는 축소 빌드처럼 못 풀면
     * 정적 값 조각과 같이 알리고 필드를 빈 채(null) 둔다.
     */
    private static List<?> nbtPaths(List<String> paths) {
        try {
            Class<?> arg = Class.forName("net.minecraft.commands.arguments.NbtPathArgument", true, WorldConfiguration.class.getClassLoader());
            Object parser = arg.getMethod("nbtPath").invoke(null);
            var parse = arg.getMethod("parse", com.mojang.brigadier.StringReader.class);
            List<Object> out = new ArrayList<>();
            for (String p : paths) out.add(parse.invoke(parser, new com.mojang.brigadier.StringReader(p)));
            return List.copyOf(out);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            NmsShell.staticValueFailed(WorldConfiguration.class, e instanceof java.lang.reflect.InvocationTargetException ite ? ite.getCause() : e);
            return null;
        }
    }
}
