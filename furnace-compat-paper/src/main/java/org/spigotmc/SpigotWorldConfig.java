// Spigot 월드별 설정(spigot.yml world-settings)의 자리. Paper 1.21.1 SpigotWorldConfig 의 공개 필드를 같은 이름·같은 기본값으로 둔다
// (Level#spigotConfig 가 돌려준다). Furnace 는 spigot.yml 을 읽지 않으므로 모든 값이 Paper 기본 설정의 값이다(2026-12-06, Paper 소스 필드 초기화·getInt 기본 인자 대조).
// Paper 는 init 에서 yml 을 읽어 채우지만 여기서는 선언과 함께 채운다 — 기본 설정이면 결과가 같다.
package org.spigotmc;

public class SpigotWorldConfig {

    private final String worldName;

    // 작물 성장 배율(growth.*-modifier, 기본 100)
    public int cactusModifier = 100;
    public int caneModifier = 100;
    public int melonModifier = 100;
    public int mushroomModifier = 100;
    public int pumpkinModifier = 100;
    public int saplingModifier = 100;
    public int beetrootModifier = 100;
    public int carrotModifier = 100;
    public int potatoModifier = 100;
    public int torchFlowerModifier = 100;
    public int wheatModifier = 100;
    public int wartModifier = 100;
    public int vineModifier = 100;
    public int cocoaModifier = 100;
    public int bambooModifier = 100;
    public int sweetBerryModifier = 100;
    public int kelpModifier = 100;
    public int twistingVinesModifier = 100;
    public int weepingVinesModifier = 100;
    public int caveVinesModifier = 100;
    public int glowBerryModifier = 100;
    public int pitcherPlantModifier = 100;

    public double itemMerge = 0.5;
    public double expMerge = -1;
    /** 그 월드의 시야 거리(3~32 로 자름). 따로 정하지 않았으면 서버 값. */
    public int viewDistance;
    public int simulationDistance;
    public byte mobSpawnRange = 8;
    public int itemDespawnRate = 6000;

    public int animalActivationRange = 32;
    public int monsterActivationRange = 32;
    public int raiderActivationRange = 64;
    public int miscActivationRange = 16;
    public int flyingMonsterActivationRange = 32;
    public int waterActivationRange = 16;
    public int villagerActivationRange = 32;
    public int wakeUpInactiveAnimals = 4;
    public int wakeUpInactiveAnimalsEvery = 60 * 20;
    public int wakeUpInactiveAnimalsFor = 5 * 20;
    public int wakeUpInactiveMonsters = 8;
    public int wakeUpInactiveMonstersEvery = 20 * 20;
    public int wakeUpInactiveMonstersFor = 5 * 20;
    public int wakeUpInactiveVillagers = 4;
    public int wakeUpInactiveVillagersEvery = 30 * 20;
    public int wakeUpInactiveVillagersFor = 5 * 20;
    public int wakeUpInactiveFlying = 8;
    public int wakeUpInactiveFlyingEvery = 10 * 20;
    public int wakeUpInactiveFlyingFor = 5 * 20;
    public int villagersWorkImmunityAfter = 5 * 20;
    public int villagersWorkImmunityFor = 20;
    public boolean villagersActiveForPanic = true;
    public boolean tickInactiveVillagers = true;
    public boolean ignoreSpectatorActivation = false;

    public int playerTrackingRange = 128;
    public int animalTrackingRange = 96;
    public int monsterTrackingRange = 96;
    public int miscTrackingRange = 96;
    public int displayTrackingRange = 128;
    public int otherTrackingRange = 64;

    public int hopperTransfer = 8;
    public int hopperCheck = 1;
    public int hopperAmount = 1;
    public boolean hopperCanLoadChunks = false;

    public int arrowDespawnRate = 1200;
    public int tridentDespawnRate = 1200;
    public boolean zombieAggressiveTowardsVillager = true;
    public boolean nerfSpawnerMobs = false;
    public boolean enableZombiePigmenPortalSpawns = true;
    public int dragonDeathSoundRadius = 0;
    public int witherSpawnSoundRadius = 0;
    public int endPortalSoundRadius = 0;

    public int villageSeed = 10387312;
    public int desertSeed = 14357617;
    public int iglooSeed = 14357618;
    public int jungleSeed = 14357619;
    public int swampSeed = 14357620;
    public int monumentSeed = 10387313;
    public int oceanSeed = 14357621;
    public int outpostSeed = 165745296;
    public int shipwreckSeed = 165745295;
    public int slimeSeed = 987234911;
    public int endCitySeed = 10387313;
    public int netherSeed = 30084232;
    public int mansionSeed = 10387319;
    public int fossilSeed = 14357921;
    public int portalSeed = 34222645;
    public int ancientCitySeed = 20083232;
    public int trailRuinsSeed = 83469867;
    public int trialChambersSeed = 94251327;
    public int buriedTreasureSeed = 10387320;
    /** seed-mineshaft·seed-stronghold 는 "default" 면 null. */
    public Integer mineshaftSeed = null;
    public Long strongholdSeed = null;

    public float jumpWalkExhaustion = 0.05F;
    public float jumpSprintExhaustion = 0.2F;
    public float combatExhaustion = 0.1F;
    public float regenExhaustion = 6.0F;
    public float swimMultiplier = 0.01F;
    public float sprintMultiplier = 0.1F;
    public float otherMultiplier = 0.0F;

    public int currentPrimedTnt = 0;
    public int maxTntTicksPerTick = 100;
    public int hangingTickFrequency = 100;
    public int tileMaxTickTime = 50;
    public int entityMaxTickTime = 50;
    public int thunderChance = 100000;
    public boolean belowZeroGenerationInExistingChunks = true;
    public boolean unloadFrozenChunks = false;

    public SpigotWorldConfig(String worldName) {
        this.worldName = worldName;
        int vd = -1, sd = -1;
        try {
            org.bukkit.World world = org.bukkit.Bukkit.getWorld(worldName);   // 월드별로 정한 값(furnace.properties view-distance.<이름>)
            vd = world != null ? world.getViewDistance() : org.bukkit.Bukkit.getViewDistance();
            sd = world != null ? world.getSimulationDistance() : org.bukkit.Bukkit.getSimulationDistance();
        } catch (RuntimeException | LinkageError e) {
            // 서버가 아직 없는 시험·초기화 — 아래 기본값
        }
        this.viewDistance = Math.max(Math.min(vd <= 0 ? 10 : vd, 32), 3);
        this.simulationDistance = sd <= 0 ? 10 : sd;
    }

    /** 서버 월드의 설정: 구조물 시드와 슬라임 청크 시드는 그 월드의 furnace.yml seeds.* 값이다. 정하지 않은 것(-1)은 Spigot 기본값(= 바닐라). */
    public SpigotWorldConfig(String worldName, org.domi.furnace.api.world.World world) {
        this(worldName);
        var s = world.settings();
        if (s == null) return;   // 서버 없이 만든 월드(시험)
        villageSeed = seed(s, "village", villageSeed);
        desertSeed = seed(s, "desert", desertSeed);
        iglooSeed = seed(s, "igloo", iglooSeed);
        jungleSeed = seed(s, "jungle", jungleSeed);
        swampSeed = seed(s, "swamp", swampSeed);
        monumentSeed = seed(s, "monument", monumentSeed);
        oceanSeed = seed(s, "ocean", oceanSeed);
        outpostSeed = seed(s, "outpost", outpostSeed);
        shipwreckSeed = seed(s, "shipwreck", shipwreckSeed);
        slimeSeed = seed(s, "slime", slimeSeed);
        endCitySeed = seed(s, "endcity", endCitySeed);
        netherSeed = seed(s, "nether", netherSeed);
        mansionSeed = seed(s, "mansion", mansionSeed);
        fossilSeed = seed(s, "fossil", fossilSeed);
        portalSeed = seed(s, "portal", portalSeed);
        ancientCitySeed = seed(s, "ancientcity", ancientCitySeed);
        trailRuinsSeed = seed(s, "trailruins", trailRuinsSeed);
        buriedTreasureSeed = seed(s, "buriedtreasure", buriedTreasureSeed);
        int mineshaft = seed(s, "mineshaft", -1), stronghold = seed(s, "stronghold", -1);
        if (mineshaft >= 0) mineshaftSeed = mineshaft;
        if (stronghold >= 0) strongholdSeed = (long) stronghold;
    }

    private static int seed(org.domi.furnace.api.world.WorldSettings s, String name, int def) {
        int v = s.getInt("seeds." + name);
        return v < 0 ? def : v;
    }

    /** 이 설정의 월드 이름. */
    public String worldName() { return worldName; }

    /** Paper 가 설정 옮기기에서 쓰는 읽기: spigot.yml 을 읽지 않으므로 늘 기본값(이 클래스의 다른 값과 같은 원칙). */
    public int getInt(String path, int def, boolean dummy) { return def; }
}
