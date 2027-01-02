// Furnace 서버 진입점. 설정 로드 → 스케줄러 기동 → 셧다운 훅 배선.
package org.domi.furnace.server;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.config.Config;
import org.domi.furnace.server.config.ConfigLoader;
import org.domi.furnace.server.config.Eula;
import org.domi.furnace.server.config.ServerProperties;
import org.domi.furnace.server.config.ServerPropertiesFile;
import org.domi.furnace.server.players.GameProfileCache;
import org.domi.furnace.server.players.PlayerLists;
import org.domi.furnace.server.players.ProfileLookup;
import org.domi.furnace.server.net.NetworkServer;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ItemRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.server.world.storage.DirectoryLock;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.server.world.storage.LevelStorage;
import java.util.concurrent.CountDownLatch;

public final class FurnaceMain {

    private static final Logger log = LoggerFactory.getLogger(FurnaceMain.class);
    /** 클라이언트 F3·level.dat ServerBrands 에 쓰이는 서버 브랜드. */
    public static final String SERVER_BRAND = "Furnace";

    public static void main(String[] args) throws InterruptedException {
        CrashReport.install(java.nio.file.Path.of("crash-reports"));
        org.domi.furnace.server.log.JulBridge.install();
        try {
            run(Options.parse(args));
        } catch (InterruptedException e) {
            throw e;
        } catch (Throwable t) {
            // 기동 실패 시 비데몬 스케줄러/Netty 스레드가 JVM을 붙잡아 좀비 프로세스가 되지 않게 비정상 종료한다.
            // (종료 훅이 이미 등록됐다면 exit가 훅을 돌려 flush한다.)
            log.error(Lang.t("boot.failed"), t);
            CrashReport.write(java.nio.file.Path.of("crash-reports"), "Failed to start server", t, Thread.currentThread());
            System.exit(1);
        }
    }

    /** 바닐라 Main 의 명령줄 옵션 중 서버가 쓰는 것. */
    record Options(boolean help, boolean initSettings, int port, String world, String universe) {
        static Options parse(String[] args) {
            boolean help = false, init = false;
            int port = -1;
            String world = null, universe = ".";
            for (int i = 0; i < args.length; i++) {
                String a = args[i].startsWith("--") ? args[i].substring(2) : args[i];
                switch (a) {
                    case "help" -> help = true;
                    case "initSettings" -> init = true;
                    case "nogui" -> { }
                    case "port" -> port = Integer.parseInt(args[++i]);
                    case "world" -> world = args[++i];
                    case "universe" -> universe = args[++i];
                    default -> throw new IllegalArgumentException(args[i] + " is not a recognized option");
                }
            }
            return new Options(help, init, port, world, universe);
        }
    }

    private static void run(Options options) throws Exception {
        if (options.help()) {
            System.err.println("Options: --help --initSettings --nogui --port <int> --universe <dir> --world <name>");
            return;
        }
        // 바닐라 Main 순서: server.properties 를 읽어 기본값을 채워 다시 쓰고 → eula.txt 확인.
        if (org.domi.furnace.server.block.RandomSeeds.SEEDED)
            log.warn(Lang.t("boot.seeded-test"));
        Path propertiesPath = Path.of("server.properties");
        ServerPropertiesFile settings = new ServerPropertiesFile(propertiesPath);
        settings.forceSave();
        Path eulaPath = Path.of("eula.txt");
        Eula eula = new Eula(eulaPath);
        if (options.initSettings()) {
            log.info("Initialized '{}' and '{}'", propertiesPath.toAbsolutePath(), eulaPath.toAbsolutePath());
            return;
        }
        if (!eula.hasAgreedToEULA()) {
            log.info("You need to agree to the EULA in order to run the server. Go to eula.txt for more info.");
            return;
        }
        org.domi.furnace.server.mem.HugePages.start();   // 힙을 많이 쓰기 전에
        // 구조물·데이터 팩 기본값·영어 언어 파일은 jar 에 없고 Mojang 서버 jar 에서 푼다 — 무엇이든 읽기 전에(EULA 동의 뒤).
        try {
            org.domi.furnace.server.data.VanillaData.ensure(Path.of("."));
        } catch (java.io.IOException e) {
            if (!org.domi.furnace.server.data.BuiltinResources.bundled()) {   // 배포 jar: 없이는 월드를 만들 수 없다
                log.error(Lang.t("data.vanilla-required", e.getMessage(), org.domi.furnace.server.data.VanillaData.expectedJar(Path.of("."))));
                log.debug("Preparing the vanilla data failed", e);
                System.exit(1);
            }
        }
        // 블록·아이템·엔티티 표도 배포 jar 에 없다 — 첫 기동 때 바닐라 jar 에서 만든다.
        try {
            org.domi.furnace.server.data.TableProvisioner.ensure(Path.of("."));
        } catch (java.io.IOException e) {
            log.error("{}", e.getMessage());
            log.debug("Building the block and item tables failed", e);
            System.exit(1);
        }
        // 콘솔 편집기 설정(console.jline, console.history-size)은 콘솔을 여는 지금 읽는다 — 틀린 값이면 여기서 멈춘다.
        java.util.Properties consoleProps = org.domi.furnace.server.config.FurnaceProps.read(Path.of("furnace.properties"));
        // 서버 메시지 언어(language): 이 줄부터 그 언어로 찍는다. 이전 줄은 실행 환경 언어를 따른다.
        String unknownLanguage = Lang.select(consoleProps.getProperty(Lang.KEY));
        if (unknownLanguage != null) log.warn(Lang.t("config.language-unknown", unknownLanguage, String.join(", ", Lang.available())));
        ConsoleInput console = ConsoleInput.startEarly(   // 월드를 불러오기 전에 연다 — stop 은 바로, 나머지는 서버가 준비된 뒤 실행
                org.domi.furnace.server.config.OptionKeys.strictBool(consoleProps, "console.jline", true),
                org.domi.furnace.server.config.OptionKeys.strictInt(consoleProps, "console.history-size", ConsoleInput.DEFAULT_HISTORY_SIZE, 0, 100_000));
        ServerProperties props = settings.get();
        // Paper/Spigot 에서 넘어온 서버: bukkit.yml·spigot.yml·config/paper-*.yml 의 대응 키를 furnace.properties 로 옮긴다(첫 기동 한 번).
        // furnace.properties 를 읽는 모든 곳보다 먼저여야 한다.
        org.domi.furnace.server.config.PaperConfigImport.runIfNeeded(Path.of("."), Path.of("furnace.properties"));
        // 설정 형식 버전이 옛것이면 키 이름을 옮긴다(원본은 .bak 으로 남는다). 모든 로더보다 먼저여야 한다.
        var migration = org.domi.furnace.server.config.ConfigMigration.run(Path.of("furnace.properties"), log::warn);
        if (migration != null) {
            log.info(Lang.t("config.migrated", migration.from(), migration.to(), migration.backup()));
            for (String c : migration.changes()) {
                if (c.startsWith(org.domi.furnace.server.config.ConfigMigration.defaultChangeMark())) log.warn("  {}", c);
                else log.info("  {}", c);
            }
        }
        // furnace.properties: Paper 가져오기 뒤에(먼저 만들면 모든 키가 "이미 있음"이 되어 Paper 값을 못 옮긴다). 없으면 모든 옵션(기본값·설명)으로 만들고, 새 버전에서 생긴 옵션만 끝에 덧붙인다
        try {
            var r = org.domi.furnace.server.config.FurnacePropertiesFile.ensure(Path.of("furnace.properties"));
            if (r == org.domi.furnace.server.config.FurnacePropertiesFile.Result.CREATED) log.info(Lang.t("config.created"));
            else if (r == org.domi.furnace.server.config.FurnacePropertiesFile.Result.APPENDED) log.info(Lang.t("config.appended"));
            else if (r == org.domi.furnace.server.config.FurnacePropertiesFile.Result.TRANSLATED) log.info(Lang.t("config.translated"));
        } catch (java.io.IOException e) {
            log.warn(Lang.t("config.write-failed", e.toString()));
        }
        org.domi.furnace.server.config.OperatorOptions.install(org.domi.furnace.server.config.OperatorOptions.load(Path.of("furnace.properties")));
        org.domi.furnace.server.config.PaperSettings.install(org.domi.furnace.server.config.PaperSettings.load(Path.of("furnace.properties")));
        org.domi.furnace.server.config.ConfigDump.capture(Path.of("furnace.properties"));   // /furnace config 가 보여 줄 '시작 때 적용된 값'
        if (org.domi.furnace.server.config.OptionKeys.strictBool(
                org.domi.furnace.server.config.FurnaceProps.read(Path.of("furnace.properties")), org.domi.furnace.server.config.JvmCheck.KEY, true)) {
            org.domi.furnace.server.config.JvmCheck.run(log::warn);
        }
        org.domi.furnace.server.entity.spawn.SpawnConfig.check(org.domi.furnace.server.config.FurnaceProps.read(Path.of("furnace.properties")), log::warn);   // spawn.limit.* / spawn.player-limit.*
        if (!org.domi.furnace.server.world.anvil.Compression.configure(props.regionFileCompression)) {
            log.error("Invalid `region-file-compression` value `{}` in server.properties. Please use one of: deflate, gzip, lz4, none, zstd",
                    props.regionFileCompression);
        }
        if (org.domi.furnace.server.compress.NativeDeflate.available()) {
            log.info(Lang.t("compress.native", org.domi.furnace.server.compress.NativeDeflate.platform()));
        } else {
            log.info(Lang.t("compress.java", org.domi.furnace.server.compress.NativeDeflate.failure()));
        }
        if (org.domi.furnace.server.world.anvil.Compression.writeType() == org.domi.furnace.server.world.anvil.Compression.ZSTD) {
            log.warn(Lang.t("config.zstd"));
        }
        if (!props.textFilteringConfig.isEmpty()) {
            log.warn(Lang.t("config.text-filtering-ignored"));
        }
        Path universe = Path.of(options.universe());
        var profileCache = new GameProfileCache(ProfileLookup.NONE, universe.resolve("usercache.json"));
        profileCache.setUsesAuthentication(props.onlineMode);
        // 바닐라 Main: 월드 폴더를 잠그고 level.dat 을 읽는다. 없으면 server.properties 로 새 월드 설정을 만든다
        // (빈 level-seed 면 임의 시드 — level.dat 에 저장돼 이후 재시작에도 유지된다).
        String levelName = options.world() != null ? options.world() : props.levelName;
        Path worldDir = universe.resolve(levelName);
        LevelStorage storage;
        try {
            storage = LevelStorage.open(worldDir);
        } catch (DirectoryLock.LockException e) {
            log.error("Failed to start the minecraft server", e);
            return;
        }
        LevelData levelData;
        try {
            levelData = storage.loadLevelData();
        } catch (java.io.IOException e) {
            storage.close();
            return;
        }
        boolean newWorld = levelData == null;
        if (levelData == null) {
            log.info("No existing world data, creating new world");
            levelData = LevelData.create(props.levelName, props.levelSeed.orElseGet(() -> new java.util.Random().nextLong()),
                    props.generateStructures, false, props.gameMode, props.hardcore, props.difficulty,
                    props.initialEnabledPacks, List.of("minecart_improvements", "redstone_experiments", "trade_rebalance"));
            applyLevelType(levelData, props);
        }
        // Paper MinecraftServer.loadWorld0: 기본 게임 모드는 켤 때마다 server.properties 의 gamemode 다(level.dat 값·/defaultgamemode 를 덮는다).
        // 난이도·하드코어는 Paper 처럼 새 월드를 만들 때만 읽는다.
        levelData.gameType = props.gameMode;
        String brand = org.domi.furnace.server.config.OperatorOptions.current().serverBrand();
        boolean usedByFurnace = org.domi.furnace.server.world.storage.BukkitWorldImport.usedByFurnace(levelData, brand);
        levelData.setModdedInfo(brand, true);
        // 네더·엔드 폴더는 Paper 배치(<level>_nether/DIM-1, <level>_the_end/DIM1). 바닐라·옛 Furnace 자리에 있으면 여기서 옮긴다.
        org.domi.furnace.server.world.storage.BukkitWorldImport.Result imported;
        // 그 폴더들의 level.dat(주 level.dat 의 사본)과 잠금 — 주 level.dat 을 저장할 때 함께 쓴다
        java.util.List<org.domi.furnace.server.world.storage.DimensionLevelDat> dimensionDats = new java.util.concurrent.CopyOnWriteArrayList<>();
        try {
            imported = org.domi.furnace.server.world.storage.BukkitWorldImport.run(universe, levelName, worldDir, levelData, usedByFurnace);
            // Paper 폴더에서 가져온 상태는 바로 주 level.dat 에 남긴다 — 그 폴더의 level.dat 은 곧 사본으로 바뀐다.
            if (imported.anyImported()) storage.saveLevelData(levelData);
            // 못 가져온 것·서버 폴더의 추가 Bukkit 월드를 첫 기동 때 한 번 보고한다(실패해도 기동을 막지 않는다).
            org.domi.furnace.server.world.storage.BukkitWorldReport.runIfNeeded(Path.of("."), universe, levelName, levelData, imported);
            for (String key : java.util.List.of("minecraft:the_nether", "minecraft:the_end")) {
                if (!imported.root(key).equals(worldDir)) dimensionDats.add(org.domi.furnace.server.world.storage.DimensionLevelDat.open(imported.root(key),
                        org.domi.furnace.server.world.DefaultWorldGenerators.worldName(levelName, key), key));
            }
        } catch (DirectoryLock.LockException e) {
            log.error("Failed to start the minecraft server", e);
            closeLevelFiles(dimensionDats, storage);
            return;
        } catch (java.io.IOException e) {
            log.error(Lang.t("world.import-failed"), e);
            closeLevelFiles(dimensionDats, storage);
            return;
        }
        long seed = levelData.seed;
        Path furnaceProps = Path.of("furnace.properties");
        for (String k : ConfigLoader.ignoredVanillaKeys(furnaceProps)) {
            log.warn(Lang.t("config.vanilla-key-ignored", k));
        }
        org.domi.furnace.server.config.OptionKeys.audit(furnaceProps, log::warn);   // 오타 키·위험한 값 경고
        Config config = ConfigLoader.load(furnaceProps)
                .withServerProperties(props, options.port(), options.world(), seed);
        long startNanos = System.nanoTime();
        log.info("Starting minecraft server version " + GameVersion.MINECRAFT);
        log.info("Loading properties");
        String furnaceVersion = FurnaceMain.class.getPackage().getImplementationVersion();
        log.info("This server is running {} {} (Minecraft " + GameVersion.MINECRAFT + ")", SERVER_BRAND, furnaceVersion != null ? furnaceVersion : "dev");
        log.info("Default game type: {}", props.gameMode.name());
        log.info("Generating keypair");
        java.security.KeyPair serverKeys = org.domi.furnace.server.net.auth.Crypt.generateKeyPair();
        log.debug("Boot settings: motd='{}', tickNanos={}", config.serverName(), config.tickNanos());
        log.info("Starting Minecraft server on {}:{}", props.serverIp.isEmpty() ? "*" : props.serverIp, config.port());
        if (!props.onlineMode) {
            log.warn("**** SERVER IS RUNNING IN OFFLINE/INSECURE MODE!");
            log.warn("The server will make no attempt to authenticate usernames. Beware.");
            // Spigot DedicatedServer: BungeeCord 포워딩이면 방화벽 안내로 바꾼다.
            if (config.bungeecord()) {
                log.warn("Whilst this makes it possible to use BungeeCord, unless access to your server is properly restricted, it also opens up the ability for hackers to connect with any username they choose.");
                log.warn("Please see http://www.spigotmc.org/wiki/firewall-guide/ for further information.");
            } else {
                log.warn("While this makes the game possible to play without internet access, it also opens up the ability for hackers to connect with any username they choose.");
                log.warn("To change this, set \"online-mode\" to \"true\" in the server.properties file.");
            }
        } else if (config.bungeecord()) {
            // Furnace 안내: BungeeCord 는 서버와 암호화하지 않으므로 online-mode=true 면 모든 접속이 세션 인증에서 막힌다.
            log.warn(Lang.t("config.bungee-online-mode"));
        }
        log.info("Preparing level \"{}\"", config.levelName());
        var playerLists = new PlayerLists(Path.of("."), settings);
        profileCache.save();
        profileCache.setProfileLookups(props.onlineMode || config.bungeecord() || !config.velocitySecret().isEmpty());
        var loginContext = org.domi.furnace.server.net.ServerLoginContext.fromProperties(props, serverKeys, playerLists,
                profileCache, Path.of("server-icon.png")).velocitySecret(config.velocitySecret()).bungeecord(config.bungeecord())
                .proxyRequiredMessage(ConfigLoader.proxyRequiredMessage(furnaceProps))
                .limits(org.domi.furnace.server.net.ConnectionLimits.load(furnaceProps, log::warn)
                        .withVanillaRateLimit(props.rateLimitPacketsPerSecond));

        // 위험하거나 막힐 수 있는 RCON·프록시 설정은 기동 로그에 한 번 경고한다(값은 그대로 둔다).
        org.domi.furnace.server.remote.RconLimits rconLimits = org.domi.furnace.server.remote.RconLimits.load(furnaceProps);
        org.domi.furnace.server.config.StartupWarnings.rcon(props.enableRcon, props.rconPassword, rconLimits).forEach(log::warn);
        org.domi.furnace.server.config.StartupWarnings.proxy(props.onlineMode, config.bungeecord(), config.velocitySecret(),
                loginContext.limits().proxyProtocol(), loginContext.limits().proxyTrusted().isEmpty()).forEach(log::warn);

        final var threadPlan = org.domi.furnace.server.sched.ThreadPlan.load(furnaceProps, Runtime.getRuntime().availableProcessors(), config.regionThreads(), config.ioThreads());
        org.domi.furnace.server.sched.ThreadPlan.install(threadPlan);   // 아래의 모든 풀보다 먼저

        // region 은 동적(Folia 방식): 가까운 청크끼리 한 region, 떨어진 무리끼리는 작업 스레드 풀에서 병렬.
        FurnaceSchedulerImpl scheduler = new FurnaceSchedulerImpl(config.tickNanos(), config.regionThreads());
        // 전역 지연 작업(플러그인 runDelayed·Bukkit 스케줄러·자동 저장)은 처음부터 서버 틱으로만 센다 — 건너뛴 틱은 스케줄러도 건너뛴다(A14-04).
        // 플러그인이 켜지며 건 작업은 Paper 처럼 시작이 끝난 뒤 첫 서버 틱부터 돈다(월드 준비·다른 플러그인 켜기·ServerLoadEvent 가 먼저)
        ((org.domi.furnace.server.sched.GlobalThread) scheduler.global()).driveByServerTicks();
        // 공유 region 풀(S4, 기본 켬): 모든 차원·추가 월드가 워커 풀 하나를 쓰고 region-threads 는 서버 전체 워커 수다.
        // furnace.properties 'shared-region-pool=false'(또는 -Dfurnace.sharedRegionPool=false)면 차원마다 따로(이전 방식).
        var regionPoolSettings = org.domi.furnace.server.config.RegionPoolSettings.load(furnaceProps, log::warn);
        // 빛 계산 풀(T-064, 기본 꺼짐): light.async=true 면 빛을 빛 스레드에서 계산한다
        org.domi.furnace.server.config.LightSettings.install(org.domi.furnace.server.config.LightSettings.load(furnaceProps, log::warn));
        org.domi.furnace.server.config.EntityActivationSettings.install(org.domi.furnace.server.config.EntityActivationSettings.load(furnaceProps, log::info));   // "바닐라와 다르다" 알림 — 경고가 아니라 한 줄 안내
        org.domi.furnace.server.config.EntityHandleSettings.install(org.domi.furnace.server.config.EntityHandleSettings.load(furnaceProps, log::info));   // T-122 — 위와 같은 안내
        org.domi.furnace.server.config.LootableSettings.install(org.domi.furnace.server.config.LootableSettings.load(furnaceProps, log::info));   // Paper lootables.* — 켜면 한 줄 안내
        org.domi.furnace.server.world.SharedScheduler regionPool = regionPoolSettings.shared()
                ? org.domi.furnace.server.world.SharedScheduler.startShared(config.regionThreads(), "furnace-region-",
                        regionPoolSettings.dimCap(), regionPoolSettings.starveTicks()) : null;
        // 플러그인 부트스트랩: 레지스트리·데이터 팩·월드보다 먼저(Paper 부트스트랩과 같은 자리). onLoad 는 월드 준비 뒤.
        org.domi.furnace.server.plugin.PluginSettings pluginSettings = org.domi.furnace.server.plugin.PluginSettings.load(furnaceProps);
        org.domi.furnace.server.plugin.PluginBootstrapper pluginBoot =
                org.domi.furnace.server.plugin.PluginBootstrapper.bootstrap(Path.of("plugins"), pluginSettings);
        BlockRegistry blockRegistry = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        ItemRegistry itemRegistry = ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt");
        org.domi.furnace.server.entity.PlayerData.itemRegistry(itemRegistry);
        // 게임 레지스트리 훅: 플러그인 바이옴·차원 타입을 바닐라 항목 뒤에 붙인 세트(바닐라 인덱스는 그대로)
        RegistrySet bootRegistries = pluginBoot.collectGameRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
        RegistrySet.install(bootRegistries);   // 데이터 팩을 읽으면 그쪽(동기화 레지스트리를 다시 만든 것)으로 바뀐다
        pluginBoot.collectGenerationHooks();   // 월드젠 단계 훅(W3) — 월드를 만들기 전에
        pluginBoot.collectStorage();   // 저장 백엔드(점검 묶음 마) — 월드를 만들기 전에
        openPlayerStorage(pluginBoot, furnaceProps, worldDir);   // 플레이어 데이터 백엔드(2부) — 첫 접속 전에
        var worldSettings = org.domi.furnace.server.world.WorldSettings.load(furnaceProps);
        // 데이터 팩: 바닐라 내장 데이터(첫 실행 때 공식 서버 jar 에서 추출) + 기능 팩 + <월드>/datapacks.
        // 생성기보다 먼저 읽는다 — 팩의 구조물·조각 풀·태그가 오버월드 첫 청크(스폰 찾기)부터 쓰인다(바닐라도 레지스트리가 월드보다 먼저다).
        org.domi.furnace.server.data.DataPackManager dataPacks = null;
        try {
            Path vanillaRoot = org.domi.furnace.server.data.VanillaData.ensure(Path.of("."));
            dataPacks = org.domi.furnace.server.data.DataPackManager.start(vanillaRoot, worldDir, levelData,
                    bootRegistries, newWorld,
                    props.initialEnabledPacks, props.initialDisabledPacks, pluginBoot.dataPackHooks());
        } catch (java.io.IOException e) {   // 공식 jar 를 못 구함 — 예상된 실패: 메시지에 원인과 할 일이 다 들어 있다
            log.error(Lang.t("data.vanilla-failed", e.getMessage()));
            log.error(Lang.t("data.vanilla-hint", org.domi.furnace.server.data.VanillaData.expectedJar(Path.of("."))));
            log.debug("Preparing the vanilla data failed", e);
        } catch (Exception e) {   // 데이터 팩을 읽다가 난 예기치 못한 오류는 스택을 남긴다
            log.error(Lang.t("data.packs-failed"), e);
        }
        // 데이터 팩 없이 시작해도 블록 동작 표(가마솥·퇴비통 등 아이템 번호를 읽는 정적 초기화)가 처음 만들어질 때 아이템 번호표가 있어야 한다.
        // 없으면 첫 청크 로드마다 CauldronInteraction 정적 초기화 실패가 청크 수만큼 찍히고 청크가 하나도 열리지 않는다(진짜 서버는 데이터 팩이 먼저 깔려 해당 없음).
        if (!org.domi.furnace.server.item.ItemContext.installed()) {
            org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(bootRegistries));
        }
        // 게임 규칙 설정(furnace.yml): 아이템·블록·몹 이름을 확인하므로 레지스트리 뒤, 월드를 만들기 전.
        org.domi.furnace.server.config.game.GameSettings.install(org.domi.furnace.server.config.game.GameSettings.load(Path.of("furnace.yml"),
                org.domi.furnace.server.config.FurnaceProps.read(furnaceProps), log::info, log::warn));
        // 이 아래는 모두 팩까지 넣은 레지스트리를 쓴다 — 팩 바이옴이 청크 저장·전송과 생성기에서 같은 번호여야 한다.
        final RegistrySet registries = dataPacks != null ? dataPacks.dynamicRegistries().registries() : bootRegistries;
        // 데이터 팩이 더한 차원(팩에 없으면 level.dat 에 적힌 것) — 기본 차원 뒤에 띄운다
        var packDimensions = org.domi.furnace.server.world.PackDimensions.load(levelData, registries);
        // 생성기·바이옴 공급자 플러그인을 정한 기본 차원(T-219, world-generator.*·world-biome-provider.*) — 월드 전 플러그인을 켠 뒤 붙인다
        java.util.List<String> pluginGenerated = org.domi.furnace.server.world.DefaultWorldGenerators.pending(worldSettings, levelName);
        int plainsBiome = Math.max(0,
                registries.indexOf("minecraft:worldgen/biome", "minecraft:plains"));
        int biomeCount = registries.entries("minecraft:worldgen/biome").size();
        int biomeDirectBits = Math.max(1, 32 - Integer.numberOfLeadingZeros(biomeCount - 1));
        ChunkWorkerPool chunkPool = new ChunkWorkerPool(threadPlan.chunkPrepare());
        var dimension = org.domi.furnace.server.world.DimensionType.byLevelKey("minecraft:overworld");   // 높이는 데이터 팩이 바꿨을 수 있다
        var regionStore = new org.domi.furnace.server.world.anvil.RegionFileStore(dimension.storageDir(worldDir), "region", props.syncChunkWrites);
        var chunkCodec = new org.domi.furnace.server.world.anvil.AnvilChunkCodec(blockRegistry, itemRegistry,
                registries.entries("minecraft:worldgen/biome"), plainsBiome, dimension.minY(), dimension.sectionCount());
        // 오버월드 생성기: level.dat 의 생성기가 minecraft:flat 이면 평지(바닐라 FlatLevelSource 층), 아니면 노이즈
        var generator = levelData.overworldGenerator();
        // 평지는 바닐라 FlatLevelSource 처럼 같은 생성 경로(지형지물·호수·빈 공간 발판)를 쓰는 평지 모드 생성기
        NoiseWorldSource flatSource = null;
        if (generator != null && "minecraft:flat".equals(generator.tags().get("type"))) {
            var flatSettings = generator.contains("settings") ? generator.getCompound("settings") : null;
            var spec = org.domi.furnace.server.world.gen.SuperflatWorldSource.flatSpecOf(flatSettings);
            if (registries.indexOf("minecraft:worldgen/biome", spec.biome()) < 0) {
                // 바닐라 FlatLevelGeneratorSettings: "Unknown biome, defaulting to plains"
                log.error("Unknown biome, defaulting to plains");
                spec = new NoiseWorldSource.FlatSpec(spec.layers(), "minecraft:plains", spec.features(), spec.lakes(), spec.structureOverrides());
            }
            flatSource = NoiseWorldSource.flat(config.levelSeed(), blockRegistry, registries, spec);
            applyWorldGenOptions(levelData, flatSource);
        }
        // 노이즈 생성기는 평지가 아닐 때만 만든다(평지에서는 쓰지 않는다)
        NoiseWorldSource noiseSource = null;
        if (flatSource == null) {
            noiseSource = overworldSource(levelData, config.levelSeed(), blockRegistry, registries);
            applyWorldGenOptions(levelData, noiseSource);
        }
        // 데이터 팩의 dimension/overworld.json 이 level.dat 보다 먼저라 평지·노이즈가 서로 바뀔 수 있다(바닐라 WorldDimensions.bake)
        if (flatSource != null && !flatSource.isFlat()) {
            noiseSource = flatSource;
            flatSource = null;
        } else if (noiseSource != null && noiseSource.isFlat()) {
            flatSource = noiseSource;
            noiseSource = null;
        }
        boolean flatWorld = flatSource != null;
        // 디버그 월드: 오버월드 생성기가 minecraft:debug 면 모든 블록 상태 격자(바닐라 DebugLevelSource, 바이옴 plains)
        boolean debugWorld = levelData.isDebugWorld() && !org.domi.furnace.server.world.gen.GeneratorSpec.definedByPack(NoiseWorldSource.Dimension.OVERWORLD);
        org.domi.furnace.server.world.gen.DebugWorldSource debugSource = debugWorld
                ? new org.domi.furnace.server.world.gen.DebugWorldSource(blockRegistry, plainsBiome, dimension.minY(), dimension.sectionCount()) : null;
        // 월드젠 단계 훅(furnace.properties worldgen-hooks.overworld, 기본 없음) — 스폰 계산·첫 청크보다 먼저 건다
        org.domi.furnace.server.world.gen.GenHooks.attach(flatSource != null ? flatSource : noiseSource,
                worldSettings.generationHooks("minecraft:overworld"), pluginBoot.generationHooks()::get, "minecraft:overworld",
                config.levelSeed(), blockRegistry, registries);
        org.domi.furnace.server.world.gen.ChunkDecorators.bind(flatSource != null ? flatSource : noiseSource, "minecraft:overworld",
                config.levelSeed(), blockRegistry, registries);   // 월드 장식(T-217 — Bukkit BlockPopulator)
        var anvilSource = new org.domi.furnace.server.world.gen.AnvilWorldSource(
                worldDir, regionStore, chunkCodec, debugSource != null ? debugSource : flatSource != null ? flatSource : noiseSource);
        var entityStore = new org.domi.furnace.server.world.anvil.RegionFileStore(dimension.storageDir(worldDir), "entities", props.syncChunkWrites);
        anvilSource.entityStore(entityStore);
        var poiStore = new org.domi.furnace.server.world.anvil.RegionFileStore(dimension.storageDir(worldDir), "poi", props.syncChunkWrites);
        anvilSource.poiStore(poiStore);
        var overworldBackend = openDefaultStorage(pluginBoot, worldSettings, "minecraft:overworld", levelName, config.levelSeed(),
                dimension.storageDir(worldDir));
        if (overworldBackend != null) overworldBackend.bind(regionStore, entityStore, poiStore);   // 첫 청크(스폰 찾기)보다 앞
        org.domi.furnace.server.sched.BackgroundPriority.enable();   // 뒤에서 도는 스레드가 뜨기 전에
        var ioFactory = java.util.concurrent.Executors.defaultThreadFactory();
        var ioPool = (java.util.concurrent.ThreadPoolExecutor) java.util.concurrent.Executors.newFixedThreadPool(config.ioThreads(),
                r -> ioFactory.newThread(org.domi.furnace.server.sched.BackgroundPriority.support(r)));
        ioPool.prestartAllCoreThreads();   // 새 스레드는 띄운 스레드의 나이스 값을 물려받는다 — 생성 스레드(더 낮음)가 첫 일을 맡겨도 여기 값 그대로
        // 생성 호출자 스레드 — 실제 계산은 ChunkPipeline 의 ForkJoin 풀(코어 수)에서 하고 여기서는 대부분 기다린다.
        // 동시에 진행하는 청크 수를 코어 수만큼 둬야 장식(청크마다 직렬 구간)이 겹쳐 돌며 풀이 놀지 않는다.
        int genThreads = threadPlan.generateAhead();
        // 대기열은 넣은 순이 아니라 플레이어와 가까운 순 + 시야 밖 미리 불러오기 취소 + 플레이어당 생성 칸(T-170, GenQueue 머리말)
        var genSettings = org.domi.furnace.server.world.GenQueue.Settings.fromSystem(genThreads, World.defaultMaxChunkSendsInFlight());
        // 생성 조절기(T-172, worldgen.tick-guard, 기본 꺼짐 — 결정 W-2): 켜면 region 틱이 밀릴 때 동시 생성 수를 줄인다
        boolean genTickGuard = org.domi.furnace.server.config.WorldgenGuardSettings.load(furnaceProps, log::warn).tickGuard();
        java.util.concurrent.ExecutorService genPool = new org.domi.furnace.server.world.GenQueue(genThreads, genSettings, genTickGuard);
        log.debug("Generation queue: {} (threads {}, global budget {}, player slots {}, tick guard {})", genSettings.distanceOrder() ? "distance order" : "fifo",
                genThreads, genSettings.budget(), genSettings.fixedPlayerCap() > 0 ? genSettings.fixedPlayerCap() + " (fixed)"
                        : genSettings.turns() ? "turns " + genSettings.turnOwners() + " x " + genSettings.turnQuota() : "budget / exploring players",
                genTickGuard ? "on" : "off");
        World world = regionPool != null
                ? new World(dimension, anvilSource, chunkPool, scheduler, regionPool,
                        config.regionSectionShift(), config.regionMergeRadius(), config.viewDistance(),
                        config.entityViewDistance(), blockRegistry.directBits(), biomeDirectBits, ioPool, genPool)
                : new World(dimension, anvilSource, chunkPool,
                        scheduler, config.regionThreads(), config.regionSectionShift(), config.regionMergeRadius(), config.viewDistance(),
                        config.entityViewDistance(), blockRegistry.directBits(), biomeDirectBits, ioPool, genPool);
        world.worldDir(worldDir);
        world.levelKind(flatWorld, debugWorld);   // 클라이언트 login/respawn 의 is_flat·is_debug
        world.generatesStructures(levelData.generateFeatures);
        // 생성기 플러그인을 기다리는 새 오버월드는 스폰을 그 생성기를 붙인 뒤 정한다(Paper: STARTUP 플러그인 → 월드 만들기 → setInitialSpawn)
        boolean spawnDeferred = !levelData.initialized && debugSource == null && pluginGenerated.contains("minecraft:overworld");
        if (!levelData.initialized && !spawnDeferred) {
            // 새 월드: 바닐라 setInitialSpawn 에 해당하는 생성기 기본 스폰을 정해 level.dat 에 남긴다.
            if (debugSource != null) {
                // 바닐라 MinecraftServer.setInitialSpawn(debug): BlockPos.ZERO.above(80)
                levelData.spawnX = 0;
                levelData.spawnY = org.domi.furnace.server.world.gen.DebugWorldSource.SPAWN_Y;
                levelData.spawnZ = 0;
                levelData.spawnAngle = 0f;
            } else if (flatSource != null) {
                // 평지: 바닐라 setInitialSpawn 은 청크 (0,0) 에서 첫 서 있을 수 있는 칸 — 맨 위 층 바로 위
                levelData.spawnX = 0;
                levelData.spawnY = flatSource.flatSurfaceY();
                levelData.spawnZ = 0;
                levelData.spawnAngle = 0f;
            } else {
                var spawn = noiseSource.defaultSpawn();
                levelData.spawnX = spawn.x();
                levelData.spawnY = spawn.y();
                levelData.spawnZ = spawn.z();
                levelData.spawnAngle = spawn.yaw();
            }
            levelData.initialized = true;
        }
        var defaultSpawn = new org.domi.furnace.server.world.SpawnPoint(
                levelData.spawnX, levelData.spawnY, levelData.spawnZ, levelData.spawnAngle);
        world.defaultSpawn(defaultSpawn);
        world.clock().restore(levelData.gameTime, levelData.dayTime, levelData.clearWeatherTime, levelData.rainTime,
                levelData.thunderTime, levelData.raining, levelData.thundering);
        final java.util.concurrent.atomic.AtomicReference<ServerCore> coreRef = new java.util.concurrent.atomic.AtomicReference<>();
        chunkCodec.gameTime(world::gameTime);
        final LevelData level = levelData;
        // level.dat: 런타임 값 옮기기(전역 상태를 읽는다 — 전역 스레드에서)와 파일 쓰기를 나눠 둔다(/save-all 은 쓰기만 저장 스레드에서).
        Runnable snapshotLevelData = () -> {
            synchronized (level) {
                ServerCore c = coreRef.get();
                if (c != null) {
                    c.writeLevelData();
                } else {
                    level.gameTime = world.gameTime();
                    level.dayTime = world.dayTime();
                }
            }
        };
        Runnable writeLevelFile = () -> {
            synchronized (level) {
                try {
                    storage.saveLevelData(level);
                    for (var d : dimensionDats) d.save(level);
                } catch (java.io.IOException e) {
                    log.error(Lang.t("world.level-save-failed"), e);
                }
            }
        };
        Runnable saveLevelData = () -> {
            synchronized (level) {
                snapshotLevelData.run();
                writeLevelFile.run();
            }
        };
        // 엔티티 충돌 상태 표(블록 동작 표 뒤에 만든다)를 시작 때 만들어 둔다 — 첫 충돌 질의가 region 틱 하나에 표 만들기를 떠안지 않게(T-018 R2)
        org.domi.furnace.server.block.ChunkLevel.warmCollisionTable();
        // 마법부여 끄기(운영 설정, 기본 없음) — 레지스트리를 읽은 뒤라 데이터 팩·플러그인 마법부여도 끌 수 있다
        org.domi.furnace.server.loot.EnchantmentToggles.load(furnaceProps,
                id -> org.domi.furnace.server.net.registry.RegistrySet.current().indexOf("minecraft:enchantment", id) >= 0, log::warn);
        saveLevelData.run();
        log.debug("World seed={}, default spawn=({}, {}, {})",
                config.levelSeed(), defaultSpawn.x(), defaultSpawn.y(), defaultSpawn.z());
        world.configurePersistence(config.autosaveTicks(), config.chunkEvictionGraceTicks());
        world.configureStreaming(config.spawnChunkRadius(), config.chunksPerTick());
        world.setRegistries(blockRegistry, itemRegistry);
        // 방랑 상인 타이머는 오버월드만 가진다(level.dat). 예전엔 네더·엔드 반복문 안에서 OVERWORLD 를 검사해 한 번도 붙지 않았다
        world.wanderingTraderState(levelData.wanderingTrader);
        EntityIdAllocator idAllocator = new EntityIdAllocator();
        world.entityIds(idAllocator);   // 플레이어와 다른 엔티티가 같은 id 공간을 쓴다
        world.seed(seed);
        // 다른 차원(바닐라 createLevels: 오버월드 → 네더 → 엔드). 차원마다 저장 폴더(<level>_nether/DIM-1, <level>_the_end/DIM1)·생성기·region 이 따로이고,
        // 접속자·시계·엔티티 id 는 오버월드와 공유한다(Dimensions.register). 조립은 추가 월드(W1)와 같은 WorldManager.build 로.
        org.domi.furnace.server.world.Dimensions dimensions = new org.domi.furnace.server.world.Dimensions();
        dimensions.register(world);
        var worldManager = new org.domi.furnace.server.world.WorldManager(new org.domi.furnace.server.world.WorldManager.Parts(
                universe, blockRegistry, itemRegistry, registries, plainsBiome, biomeDirectBits, chunkPool, scheduler, regionPool, config,
                props.syncChunkWrites, ioPool, genPool), dimensions, levelData, levelName);
        java.util.List<org.domi.furnace.server.world.anvil.RegionFileStore> extraStores = new java.util.ArrayList<>();
        for (var type : java.util.List.of(org.domi.furnace.server.world.DimensionType.byLevelKey("minecraft:the_nether"), org.domi.furnace.server.world.DimensionType.byLevelKey("minecraft:the_end"))) {
            // 차원별 시드(furnace.properties dimension-seed.*, 기본 없음 = 주 월드 시드 — 바닐라)
            long dimSeed = worldSettings.seedFor(type.levelKey(), config.levelSeed());
            if (dimSeed != config.levelSeed()) log.info(Lang.t("world.dimension-seed", type.levelKey(), dimSeed));
            var gen = NoiseWorldSource.create(type.gen(), dimSeed, blockRegistry, registries);
            applyWorldGenOptions(levelData, gen);
            org.domi.furnace.server.world.gen.GenHooks.attach(gen, worldSettings.generationHooks(type.levelKey()),
                    pluginBoot.generationHooks()::get, type.levelKey(), dimSeed, blockRegistry, registries);
            org.domi.furnace.server.world.gen.ChunkDecorators.bind(gen, type.levelKey(), dimSeed, blockRegistry, registries);
            Path root = imported.root(type.levelKey());
            var built = worldManager.build(type, root, gen, openDefaultStorage(pluginBoot, worldSettings, type.levelKey(),
                    org.domi.furnace.server.world.DefaultWorldGenerators.worldName(levelName, type.levelKey()), dimSeed, type.storageDir(root)));
            extraStores.addAll(built.stores());
            World w = built.world();
            w.levelRoot(root);
            w.worldDir(worldDir);   // 플레이어 데이터 등 서버 공용은 주 월드 폴더
            w.levelKind(flatWorld, debugWorld);   // 바닐라: 월드 하나의 모든 차원이 같은 값
            w.generatesStructures(levelData.generateFeatures);
            w.seed(dimSeed);
            w.defaultSpawn(defaultSpawn);
            if (type.sameLevel(org.domi.furnace.server.world.DimensionType.END)) {   // ServerLevel: 엔드는 드래곤 전투를 가진다(level.dat DragonFight)
                w.enableDragonFight(level.dragonFightData());
                w.dragonFightSaver(d -> level.dragonFight = d);
            }
            dimensions.register(w);
        }
        for (var stem : packDimensions) {
            var type = stem.type();
            String name = org.domi.furnace.server.world.DefaultWorldGenerators.worldName(levelName, type.levelKey());
            Path root;
            try {
                var at = org.domi.furnace.server.world.storage.BukkitWorldImport.runPack(universe, levelName, worldDir, type, levelData, usedByFurnace);
                if (at.outcome() == org.domi.furnace.server.world.storage.BukkitWorldImport.Outcome.IMPORTED) storage.saveLevelData(levelData);
                root = at.root();
                if (!root.equals(worldDir)) dimensionDats.add(org.domi.furnace.server.world.storage.DimensionLevelDat.open(root, name, type.levelKey()));
            } catch (java.io.IOException e) {
                log.error(Lang.t("world.import-failed"), e);
                continue;   // 청크가 어느 자리에 있는지 모르는 채로 새로 만들지 않는다
            }
            org.domi.furnace.server.world.gen.WorldSource gen;
            if (stem.generator() == null) {
                gen = new org.domi.furnace.server.world.gen.DebugWorldSource(blockRegistry, plainsBiome, type.minY(), type.sectionCount());
            } else {
                var noise = NoiseWorldSource.of(stem.generator(), config.levelSeed(), blockRegistry, registries, type.levelHeight());
                applyWorldGenOptions(levelData, noise);
                org.domi.furnace.server.world.gen.ChunkDecorators.bind(noise, type.levelKey(), config.levelSeed(), blockRegistry, registries);
                gen = noise;
            }
            var built = worldManager.build(type, root, gen);
            extraStores.addAll(built.stores());
            World w = built.world();
            w.levelRoot(root);
            w.worldDir(worldDir);
            w.levelKind(flatWorld, debugWorld);
            w.generatesStructures(levelData.generateFeatures);
            w.seed(config.levelSeed());
            w.defaultSpawn(defaultSpawn);
            dimensions.register(w);
            log.info(Lang.t("world.pack-dimension", type.levelKey(), name));
        }
        boolean allowEnd = org.domi.furnace.server.config.PaperSettings.current().allowEnd();   // bukkit.yml settings.allow-end
        dimensions.levelEnabled(k -> k.equals(org.domi.furnace.server.world.DimensionType.NETHER.levelKey()) ? props.allowNether
                : allowEnd || !k.equals(org.domi.furnace.server.world.DimensionType.END.levelKey()));
        // 생성기 플러그인을 기다리는 차원은 붙인 뒤에 틱을 켠다(강제 로드 청크가 바닐라 생성기로 만들어지지 않게)
        dimensions.holdForStartup(true);   // 게임 틱은 플러그인을 다 켠 뒤부터(아래 ServerLoadEvent 뒤에 놓는다)
        java.util.List<java.util.concurrent.CompletableFuture<?>> startLoads = new java.util.ArrayList<>();   // 플러그인을 켜기 전에 다 올릴 청크
        for (World w : dimensions.all()) if (!pluginGenerated.contains(w.dimension())) startLoads.addAll(w.startTicking());
        // 종료 훅은 등록 순: 월드들(자기 큐 분리) → 공유 풀 → fallback → global
        if (regionPool != null) scheduler.addCloseHook(regionPool::close);
        log.info(Lang.t("sched.threads", threadPlan.cores(), threadPlan.region(),
                Lang.t(regionPool != null ? "sched.pool-shared" : "sched.pool-per-dimension"), dimensions.all().size(),
                threadPlan.network(), threadPlan.generate(), threadPlan.chunkPrepare(), threadPlan.disk()));
        regionPoolSettings.warnOversubscription(config.regionThreads(), dimensions.all().size(),
                Runtime.getRuntime().availableProcessors(), log::warn);
        // 명령·서버 상태 핸들. /stop 은 종료 훅을 도는 별도 스레드에서 끝낸다(스케줄러 스레드에서 exit 하면 훅과 교착).
        ServerCore core = new ServerCore(settings, playerLists, profileCache, world, levelData, scheduler);
        core.dimensions(dimensions);
        core.worldManager(worldManager);
        core.bungeeCordForwarding(config.bungeecord());
        core.port(config.port());
        core.proxyAndLimits(config.velocitySecret(), loginContext.limits());
        core.hideHashedSeed(ConfigLoader.hideHashedSeed(furnaceProps));
        core.pluginUpdateFolder(pluginSettings.updateFolder());
        core.worldSettings(worldSettings);   // 이름별 생성기 설정(T-222) — 플러그인 호환 계층의 createWorld 가 묻는다
        core.followGameSettings();
        // 클라에 보내는 세트: 데이터 팩을 읽었으면 데이터 주도 레지스트리(변종·마법부여 등)를 다시 만든 것, 아니면 플러그인 바이옴·차원 타입까지
        core.registries(registries);
        if (dataPacks != null) core.dataPacks(dataPacks);
        coreRef.set(core);
        loginContext.core(core);
        core.servicesKeys().fetchAsync();
        // /stop 은 종료 단계(플러그인 끄기·저장)를 다 돈 뒤에 JVM 을 끝낸다(ServerCore.halt) — Paper 처럼 onDisable 이 JVM 종료 훅보다 먼저 돈다.
        core.onHalt(System::exit);
        // 플러그인: 불러오기(onLoad) — 월드 준비 뒤·접속을 받기 전에 켠다(Bukkit POSTWORLD 와 같은 시점).
        org.domi.furnace.api.Furnace.setServer(core.plugins());
        core.plugins().pluginsImpl().settings(pluginSettings);
        // onLoad·onEnable 은 전역 스레드에서 부른다(N2b-6): Bukkit 의 주 스레드에 가장 가까운 곳이 전역 스레드이고(동기 작업·Bukkit 스케줄러가 도는 곳),
        // Paper 처럼 켜는 스레드 = 동기 작업 스레드여야 켤 때 Thread.currentThread() 를 주 스레드로 적어 두는 플러그인(FAWE 등)이 맞게 돈다.
        // 개발 모드 다시 읽기(reloadNow)도 이미 전역 스레드에서 켠다. 틱 박동은 아직 시작 전이라 전역 스레드는 비어 있다.
        onGlobal(scheduler, () -> core.plugins().pluginsImpl().loadAll(pluginBoot));
        // 추가 월드 자동 불러오기(furnace.properties worlds.autoload, 기본 없음) — 플러그인 onLoad 뒤·onEnable 앞(onLoad 에서 단 WorldLoadEvent 처리기가 받는다)
        for (String name : worldSettings.autoload()) {
            try {
                worldManager.load(name).get(5, java.util.concurrent.TimeUnit.MINUTES);
            } catch (Exception e) {
                Throwable cause = e instanceof java.util.concurrent.ExecutionException ? e.getCause() : e;
                if (cause instanceof org.domi.furnace.server.world.WorldManager.NeedsBiomeProviderException n) {
                    log.warn(Lang.t("world.autoload-needs-provider", name, n.provider()));   // 공급자를 가진 플러그인이 onEnable 에서 다시 만든다(T-210)
                    continue;
                }
                if (cause instanceof org.domi.furnace.server.world.WorldManager.NeedsStorageException n) {
                    log.error(Lang.t("storage.autoload-missing", name, n.storage()));   // 백엔드를 등록하는 플러그인이 없다 — 디스크로 열지 않는다
                    continue;
                }
                if (cause instanceof org.domi.furnace.server.world.WorldManager.NeedsGenerationHooksException n) {
                    log.warn(Lang.t("world.autoload-needs-generator", name, n.hooks()));   // 생성기를 가진 플러그인이 다시 만든다(T-217)
                    continue;
                }
                log.error(Lang.t("world.autoload-failed", name), cause);
            }
        }
        for (String w : org.domi.furnace.server.config.game.GameSettings.current().unknownWorlds(core.worlds().stream().map(core::worldName).toList())) log.warn(Lang.t("game.warn.unknown-world", w));
        // 바닐라에 없는 명령 — 바닐라 트리 대조 대상(BuiltinCommands)과 따로 등록한다
        org.domi.furnace.server.command.builtin.FurnaceCommands.register(core.commands().getDispatcher(), core.plugins());
        org.domi.furnace.server.command.builtin.FurnaceAdminCommands.register(core.commands().getDispatcher());
        org.domi.furnace.server.command.builtin.ReloadCommands.register(core.commands().getDispatcher(), core, Path.of("furnace.properties"));
        org.domi.furnace.server.command.builtin.WorldsCommands.register(core.commands().getDispatcher());
        org.domi.furnace.server.command.builtin.TpsCommands.register(core.commands().getDispatcher());
        org.domi.furnace.server.command.builtin.TimingsCommands.register(core.commands().getDispatcher());
        org.domi.furnace.server.command.builtin.BackupCommands.register(core.commands().getDispatcher());
        org.domi.furnace.server.command.builtin.PregenCommands.register(core.commands().getDispatcher());
        // /save-all·빈 서버 일시정지 저장(바닐라 saveEverything). 기다림은 전용 저장 스레드에서 — 전역 스레드를 막지 않는다(P-O14-10).
        org.domi.furnace.server.maintenance.ServerSave serverSave = new org.domi.furnace.server.maintenance.ServerSave(
                new org.domi.furnace.server.maintenance.ServerSave.Hooks() {
                    @Override public java.util.List<World> worlds() { return dimensions.all(); }
                    @Override public java.util.List<java.util.concurrent.CompletableFuture<Void>> requestPlayerSaves() {
                        java.util.List<java.util.concurrent.CompletableFuture<Void>> out = new java.util.ArrayList<>();
                        for (var p : core.players()) out.add(p.requestSave());
                        out.add(org.domi.furnace.server.entity.PlayerData.pendingSaves());   // 방금 나가 인벤토리 줄에서 기다리는 퇴장 저장(A04)
                        return out;
                    }
                    @Override public java.util.concurrent.Executor playerIo() { return world.playerIo(); }
                    @Override public void snapshotLevelData() { snapshotLevelData.run(); }
                    @Override public void writeLevelData() {
                        writeLevelFile.run();
                        worldManager.saveLevelData();
                    }
                });
        core.onSaveAll(serverSave::save);
        core.onSaveWorld(serverSave::saveWorld);
        core.onSavingState(serverSave::isSaving);
        worldManager.saveBarrier(serverSave::barrier);   // 추가 월드 내리기는 진행 중 save-all 이 끝난 뒤 저장소를 닫는다
        NetworkServer network = new NetworkServer(
                config.port(), config.compressionThreshold(), loginContext, scheduler,
                world, idAllocator);
        core.onPlaceDriven(network::placeDriven);
        network.useNativeTransport(props.useNativeTransport);
        network.useIoUring(org.domi.furnace.server.net.TransportOptions.load(furnaceProps).ioUring());
        CountDownLatch shutdown = new CountDownLatch(1);
        // 운영·관측 서비스(RCON·Query·워치독): 전용 IO/데몬 스레드. 종료 훅이 가장 먼저 닫는다.
        java.util.List<AutoCloseable> remoteServices = new java.util.concurrent.CopyOnWriteArrayList<>();
        // 빈 서버 일시정지·주기 백업(server.properties pause-when-empty-seconds, furnace.properties idle-pause.*, backup.*, 기본 꺼짐). 저장·복사는 유지보수 스레드에서.
        remoteServices.add(installMaintenance(furnaceProps, core, dimensions, worldManager, world, worldDir, saveLevelData,
                props.pauseWhenEmptySeconds));

        // 서버 관리 프로토콜(management-server-enabled). 바닐라처럼 월드를 만들기 전에 연다 — 준비 전에 온 요청은 기다린다.
        org.domi.furnace.server.management.ManagementServer management = null;
        if (props.managementServerEnabled) {
            management = org.domi.furnace.server.management.ManagementServer.start(core,
                    new org.domi.furnace.server.management.ManagementConfig(props.managementServerHost, props.managementServerPort,
                            props.managementServerSecret, props.managementServerTlsEnabled, props.managementServerTlsKeystore,
                            props.managementServerTlsKeystorePassword));
            core.notifications(management);
        }
        final var managementServer = management;

        // 종료 순서 계약(ShutdownSequence.Step 순서, docs/api/lifecycle.md): 종료 이벤트 → 플러그인 끄기(접속자·region 살아 있음)
        // → 원격 서비스 → 네트워크 → region 저장 → 저장소 → 스케줄러 → 플러그인 클래스로더. region 정지는 onDisable 이 다 끝난 뒤다.
        var chunksLost = new java.util.concurrent.atomic.AtomicBoolean();   // 종료 저장이 못 쓴 청크가 있다
        ShutdownSequence stop = new ShutdownSequence()
                .on(ShutdownSequence.Step.SHUTDOWN_EVENT, () -> {
                    log.info("Stopping server");
                    core.notifications().serverShuttingDown();
                    core.plugins().beginShutdown();
                    var pregen = core.pregenIfStarted();   // 미리 생성은 진행 위치를 남기고 멈춘다(/furnace pregen resume 으로 이어 함)
                    if (pregen != null) pregen.shutdown();
                })
                // CraftBukkit 처럼 플러그인을 먼저 끈다(플레이어가 아직 접속해 있을 때 onDisable 이 돈다).
                .on(ShutdownSequence.Step.DISABLE_PLUGINS, () -> core.plugins().pluginsImpl().disableAll())
                .on(ShutdownSequence.Step.CLOSE_REMOTE_SERVICES, () -> {
                    for (AutoCloseable c : remoteServices) {
                        try {
                            c.close();
                        } catch (Exception e) {
                            log.warn(Lang.t("stop.remote-close-failed"), e);
                        }
                    }
                })
                .on(ShutdownSequence.Step.STOP_NETWORK, network::stop)
                .on(ShutdownSequence.Step.FLUSH_WORLDS, () -> {
                    log.info("Saving players");
                    log.info("Saving worlds");
                    core.notifications().serverSaveStarted();
                    // 돌고 있는 /save-all 이 있으면 region·IO 레인이 살아 있을 때 끝낸다(새 저장은 받지 않는다 — 아래 종료 저장이 모두 저장한다)
                    try {
                        if (!serverSave.shutdown(30, java.util.concurrent.TimeUnit.SECONDS)) log.warn(Lang.t("stop.save-all-timeout"));
                    } catch (InterruptedException e) {
                        log.error(Lang.t("stop.save-all-interrupted"), e);
                    }
                    // 각 region 스레드서 dirty 청크 + 접속 플레이어 flush(scheduler 살아있을 때). 레인이 밀려도 남은 청크를 다음 틱으로
                    // 넘기지 않고 비울 때까지 되풀이한다(종료 때는 다음 틱이 없다 — 예전엔 그 청크가 사라졌다).
                    // region 스레드가 멈춰 있어도 종료가 영원히 안 끝나지 않게 마감을 둔다: 1분 동안 하나도 저장하지 못하거나 모두 합쳐 10분을
                    // 넘기면 그만둔다(나아가는 동안은 끊지 않는다 — 청크가 많거나 메모리가 빠듯하면 1분을 넘긴다). 하나가 실패/지연돼도 나머지 정리는 계속한다.
                    long flushDeadline = System.nanoTime() + java.util.concurrent.TimeUnit.MINUTES.toNanos(10);
                    // 저장 기준점(A03-01): 틱을 붙잡고 날아가는 차원 이동을 다 도착시킨 뒤 저장한다 — 차원마다 차례로 저장하는 사이에 엔티티가
                    // 건너가 복제(먼저 저장된 차원에서 나감)되거나 소실(나중 차원에서 들어옴)되지 않게. 백업 기준점과 같다. 종료라 놓지 않는다.
                    try {
                        if (!World.holdForShutdown(dimensions.all(), () -> core.holdGlobalTicks(true), core::quiesceGlobal,
                                // 짧게: 워치독 종료(멈춘 스레드가 답하지 않는다)는 exit 10초 뒤 halt 한다 — 기준점이 저장 시간을 다 먹지 않게
                                System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(3))) {
                            log.error(Lang.t("stop.barrier-timeout"));
                        }
                    } catch (InterruptedException e) {
                        log.error(Lang.t("stop.barrier-interrupted"), e);
                    }
                    for (World w : dimensions.all()) w.relight().shutdown();   // 빛 다시 계산의 붙잡기를 풀어 저장 전 빛 계산이 마저 하게(T-197 검토 R1)
                    for (World w : dimensions.all()) {
                        try {
                            int left = w.flushForShutdown(java.util.concurrent.TimeUnit.SECONDS.toNanos(60), Math.max(1, flushDeadline - System.nanoTime()));
                            if (left != 0) {
                                chunksLost.set(true);
                                log.error(Lang.t("stop.flush-deadline", w.dimension(), left));
                            }
                        } catch (OutOfMemoryError e) {
                            chunksLost.set(true);
                            log.error(Lang.t("stop.flush-deadline", w.dimension(), -1), e);
                        } catch (InterruptedException e) {
                            chunksLost.set(true);
                            log.error(Lang.t("stop.flush-interrupted"), e);   // 인터럽트 표시는 다시 세우지 않는다 — 뒤 단계(저장소 닫기)가 대기를 건너뛰지 않게
                        }
                    }
                    // 플레이어 데이터(퇴장 저장·통계·발전 과제)는 전용 직렬 실행기에서 돈다 — 데몬 스레드라 여기서 비운다
                    try {
                        if (!org.domi.furnace.server.entity.PlayerData.awaitIo(30, java.util.concurrent.TimeUnit.SECONDS)) {
                            log.error(Lang.t("stop.player-data-timeout"));
                        }
                    } catch (InterruptedException e) {
                        log.error(Lang.t("stop.player-data-interrupted"), e);
                    }
                })
                .on(ShutdownSequence.Step.CLOSE_STORAGE, () -> {
                    // 관리 접속은 종료 저장의 알림까지 보내고 닫는다(바닐라 stopServer 끝)
                    core.notifications().serverSaveCompleted();
                    if (managementServer != null) managementServer.close();
                    try {
                        ioPool.shutdown();
                        genPool.shutdown();
                        World.lightPre().shutdown();
                        ioPool.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS);
                        genPool.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS);
                        World.lightPre().awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS);
                        long failed = 0;
                        for (World w : dimensions.all()) failed += w.saveFailures();
                        if (failed > 0) log.error(Lang.t("stop.save-failures", failed));
                        regionStore.closeAll();
                        entityStore.closeAll();
                        poiStore.closeAll();
                        for (var st : extraStores) st.closeAll();
                        worldManager.closeAllForShutdown();   // 추가 월드 저장소·level.dat·폴더 잠금
                        saveLevelData.run();
                        closeLevelFiles(dimensionDats, storage);
                        org.domi.furnace.server.entity.PlayerStorages.closeAndUnbind();   // 플레이어 저장이 다 끝난 뒤(위 PLAYER 단계)
                        if (failed == 0 && !chunksLost.get()) log.info("All dimensions are saved");   // 저장소를 다 닫은 뒤(Paper 도 저장이 끝난 뒤에 찍는다)
                    } catch (Exception e) {
                        log.error(Lang.t("stop.flush-failed"), e);
                    }
                })
                .on(ShutdownSequence.Step.STOP_SCHEDULER, () -> {
                    chunkPool.shutdown();
                    scheduler.close();
                })
                .on(ShutdownSequence.Step.CLOSE_PLUGINS, () -> {
                    // 로더를 닫기 전에. Paper 가 비동기 작업을 기다리는 시간(5초)만큼
                    var busy = org.domi.furnace.server.plugin.PluginThreads.awaitBusy(5_000);
                    if (!busy.isEmpty()) log.warn(Lang.t("stop.plugin-threads", String.join(", ", busy)));
                    core.closeProfileLookups();
                    profileCache.saveOnStop();
                    core.plugins().pluginsImpl().closeAll();
                    core.plugins().close();
                });
        core.shutdownSequence(stop);
        // start() 전에 훅 등록 — start()가 던져도 non-daemon 스케줄러 스레드가 JVM을 붙잡지 않게. /stop 이 아닌 JVM 종료(Ctrl+C·kill·
        // System.exit)도 여기서 단계를 돈다(/stop 이 이미 돌고 있으면 그 끝을 기다린다) — Paper ServerShutdownThread 와 같은 자리.
        Runtime.getRuntime().addShutdownHook(ShutdownSequence.jvmHook(stop, shutdown::countDown));

        // 바닐라 prepareLevels → overworld.setDefaultSpawnPos: 게임 규칙 spawnChunkRadius 의 START 티켓 — 플레이어가 없어도 스폰 청크가 올라와 돈다
        // Paper 순서: 월드 전 플러그인(load: STARTUP) 켜기 → 기본 월드 생성기 고르기 → WorldInitEvent → 스폰 → 스폰 청크 → WorldLoadEvent → 나머지 플러그인
        onGlobal(scheduler, () -> core.plugins().pluginsImpl().enableBeforeWorlds());   // 위 loadAll 과 같은 까닭으로 전역 스레드에서
        org.domi.furnace.server.world.SpawnPoint startSpawn = defaultSpawn;
        if (!pluginGenerated.isEmpty()) {
            java.util.List<org.domi.furnace.server.world.DefaultWorldGenerators.Target> targets = new java.util.ArrayList<>();
            for (String key : pluginGenerated) {
                World w = dimensions.get(key);
                if (w == null) continue;
                var type = org.domi.furnace.server.world.DimensionType.byLevelKey(key);
                targets.add(new org.domi.furnace.server.world.DefaultWorldGenerators.Target(w, key,
                        org.domi.furnace.server.world.DefaultWorldGenerators.worldName(levelName, key),
                        org.domi.furnace.server.world.DefaultWorldGenerators.environmentOf(key), w.seed(),
                        type.minY(), type.maxY()));
            }
            // 플러그인 코드(생성기 고르기·기본 BlockPopulator·고정 스폰)는 플러그인을 켜는 스레드에서 — Paper 의 주 스레드 자리
            final var spawnRef = new java.util.concurrent.atomic.AtomicReference<org.domi.furnace.server.world.SpawnPoint>(defaultSpawn);
            onGlobal(scheduler, () -> {
                var hooks = org.domi.furnace.server.world.DefaultWorldGenerators.attach(targets, worldSettings,
                        core.plugins().pluginsImpl()::defaultWorldGeneration, blockRegistry, registries);
                core.plugins().pluginsImpl().initWorlds();   // Paper initWorld: 기본 populator → WorldInitEvent → 처음 스폰(처리기가 바꾼 생성기로 찾는다)
                if (spawnDeferred) {
                    var sp = org.domi.furnace.server.world.DefaultWorldGenerators.initialSpawn(world, levelName, hooks.get("minecraft:overworld"));
                    synchronized (level) {
                        level.spawnX = sp.x();
                        level.spawnY = sp.y();
                        level.spawnZ = sp.z();
                        level.spawnAngle = sp.yaw();
                        level.initialized = true;
                    }
                    spawnRef.set(sp);
                }
            });
            startSpawn = spawnRef.get();
            if (spawnDeferred) {
                for (World w : dimensions.all()) if (!w.isExtraWorld() && !w.hasOwnSpawn()) w.defaultSpawn(startSpawn);
                saveLevelData.run();
            }
            for (String key : pluginGenerated) {
                World w = dimensions.get(key);
                if (w != null) startLoads.addAll(w.startTicking());
            }
        }
        onGlobal(scheduler, () -> core.plugins().pluginsImpl().initWorlds());   // 생성기 월드가 없으면 여기서(한 번만) — 스폰 청크보다 앞
        startLoads.addAll(world.enableSpawnChunks());
        prepareSpawnArea(world, startSpawn, config.spawnChunkRadius(), startLoads);
        onGlobal(scheduler, () -> core.plugins().pluginsImpl().enableAfterWorlds());
        core.plugins().pluginsImpl().startWatcher();   // plugins.dev-mode.auto-reload 일 때만
        core.loadFunctions();   // 플러그인(onLoad·onEnable)·Furnace 명령이 모두 등록된 뒤 함수를 파싱한다 — 그 명령을 쓰는 함수가 시작 때 빠지지 않게
        core.events().call(new org.domi.furnace.api.event.server.ServerLoadEvent());   // Paper loadWorld0 끝: 플러그인을 다 켠 뒤, 접속을 받기 전, 첫 서버 틱 전
        dimensions.holdForStartup(false);
        network.start();

        // 바닐라 자동 저장 주기마다 level.dat 도 저장한다(/save-off 면 건너뜀).
        core.nextAutosaveTick(core.serverTickCount() + config.autosaveTicks());
        scheduler.global().executeDelayed(new Repeating(scheduler, () -> {
            core.nextAutosaveTick(core.serverTickCount() + config.autosaveTicks());
            if (world.autosaveEnabled()) {
                core.notifications().serverSaveStarted();
                for (var w : core.worlds()) w.fireWorldSave();   // Paper 자동 저장 = 차원마다 ServerLevel.save
                saveLevelData.run();
                worldManager.saveLevelData();
                core.notifications().serverSaveCompleted();
            }
        }, config.autosaveTicks()), config.autosaveTicks());
        console.attach(core);
        InterruptConfirm.installIfEnabled(org.domi.furnace.server.config.OperatorOptions.current());
        // 전역 틱: 시간·날씨(바닐라 ServerLevel.tick 의 전역 부분). 고정 박자 — /tps 의 전역 값이 이 박동이다.
        org.domi.furnace.server.maintenance.MemoryWatch.start(World::releaseCaches);
        var beat = new FixedRateBeat(scheduler, core::scheduledTick, 50_000_000L);
        core.tickDeadline(() -> beat.next);   // 바닐라 nextTickTimeNanos(호환 MinecraftServer 필드)
        beat.start();

        startRemoteServices(core, props, config, rconLimits, remoteServices);
        core.notifications().serverStarted();

        // TPS 하트비트: 5초마다 측정 TPS 로그(M0 가시성).
        scheduler.global().executeDelayed(new TpsHeartbeat(scheduler, world), 100);

        log.info("Done ({})! For help, type \"help\"",
                String.format(java.util.Locale.ROOT, "%.3fs", (System.nanoTime() - startNanos) / 1.0E9));
        shutdown.await();
    }

    /** 전역 스레드에서 돌리고 끝날 때까지 기다린다. 던진 예외는 감싸지 않고 그대로 다시 던진다. */
    private static void onGlobal(FurnaceSchedulerImpl scheduler, Runnable task) {
        try {
            scheduler.global().submit(() -> {
                task.run();
                return null;
            }).join();
        } catch (java.util.concurrent.CompletionException e) {
            Throwable c = e.getCause();
            if (c instanceof RuntimeException r) throw r;
            if (c instanceof Error err) throw err;
            throw e;
        }
    }

    /** 빈 서버 일시정지와 주기 백업을 건다. 닫으면 유지보수 스레드를 멈춘다(종료 훅). */
    private static AutoCloseable installMaintenance(Path furnaceProps, ServerCore core, org.domi.furnace.server.world.Dimensions dimensions,
                                                    org.domi.furnace.server.world.WorldManager worldManager, World world, Path worldDir,
                                                    Runnable saveLevelData, int pauseWhenEmptySeconds) {
        var opts = org.domi.furnace.server.maintenance.MaintenanceOptions.load(furnaceProps, log::warn);
        var maintenance = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "furnace-maintenance");
            t.setDaemon(true);
            return t;
        });
        var backup = new org.domi.furnace.server.maintenance.WorldBackup(opts, new org.domi.furnace.server.maintenance.WorldBackup.Hooks() {
            @Override public java.util.List<World> worlds() { return dimensions.all(); }
            @Override public void holdGlobal(boolean on) { core.holdGlobalTicks(on); }
            @Override public java.util.concurrent.CompletableFuture<Void> quiesceGlobal() { return core.quiesceGlobal(); }
            @Override public java.util.List<java.util.concurrent.CompletableFuture<Void>> requestPlayerSaves() {
                java.util.List<java.util.concurrent.CompletableFuture<Void>> out = new java.util.ArrayList<>();
                for (var p : core.players()) out.add(p.requestSave());
                out.add(org.domi.furnace.server.entity.PlayerData.pendingSaves());   // 잡힌 퇴장 저장(A04)
                return out;
            }
            @Override public void saveLevelData() {
                saveLevelData.run();
                worldManager.saveLevelData();
            }
            @Override public java.util.concurrent.Executor playerIo() { return world.playerIo(); }
            @Override public Path mainWorldDir() { return worldDir; }
            @Override public boolean anyoneOnline() { return !core.players().isEmpty(); }
            @Override public long joinCount() { return world.joinCount(); }
        }, maintenance);
        core.backup(backup);
        backup.cleanStaleStaging();
        if (opts.backupEnabled()) {
            long period = opts.backupIntervalMinutes();
            maintenance.scheduleWithFixedDelay(backup::runScheduled, period, period, java.util.concurrent.TimeUnit.MINUTES);
            log.info(Lang.t("backup.schedule", period, opts.backupDirectory().toAbsolutePath(),
                    opts.backupFormat().name().toLowerCase(java.util.Locale.ROOT), opts.backupKeep() == 0 ? Lang.t("backup.keep-all") : opts.backupKeep()));
        }
        {   // 꺼져 있어도(0 이하) 만든다 — 플러그인이 실행 중에 켤 수 있다(Paper setPauseWhenEmptyTime)
            int pauseSeconds = opts.pauseSeconds(pauseWhenEmptySeconds);
            core.idlePause(new org.domi.furnace.server.maintenance.IdlePause(pauseSeconds, opts.idlePauseFlush(),
                    new org.domi.furnace.server.maintenance.IdlePause.Hooks() {
                        @Override public void holdWorlds(boolean on) { for (World w : dimensions.all()) w.holdTicks(on); }
                        @Override public void saveAll() { core.saveAll(); }
                        @Override public void flushCaches() {
                            // 레인에 남은 저장이 끝난 뒤 지역 파일 핸들을 닫는다(다음 읽기·쓰기가 다시 연다) — 쉬는 동안 fd·버퍼 반납
                            int closed = 0;
                            for (World w : dimensions.all()) {
                                w.ioBarrier().join();
                                for (var st : w.regionFileStores()) {
                                    try {
                                        st.closeAll();
                                        closed++;
                                    } catch (java.io.IOException e) {
                                        log.warn(Lang.t("pause.close-failed", st.regionDir()), e);
                                    }
                                }
                            }
                            System.gc();
                            log.info(Lang.t("pause.paused", closed));
                        }
                    }, maintenance));
            if (pauseSeconds > 0) log.info(Lang.t("pause.armed", pauseSeconds, pauseWhenEmptySeconds > 0 ? "pause-when-empty-seconds" : "idle-pause.empty-seconds"));
        }
        return maintenance::shutdownNow;
    }

    /** 바닐라 DedicatedServer.initServer 끝: enable-query → enable-rcon → 워치독(max-tick-time &gt; 0). */
    private static void startRemoteServices(ServerCore core, ServerProperties props, Config config,
                                       org.domi.furnace.server.remote.RconLimits rconLimits, java.util.List<AutoCloseable> out) {
        if (props.enableQuery) {
            log.info("Starting GS4 status listener");
            var q = org.domi.furnace.server.remote.QueryServer.create(props.serverIp, props.queryPort, new QueryInfo(core, props, config, hostIp(props)));
            if (q != null) out.add(q);
        }
        if (props.enableRcon) {
            log.info("Starting remote control listener");
            var r = org.domi.furnace.server.remote.RconServer.create(props.serverIp, props.rconPort, props.rconPassword, core::runRconCommand, rconLimits);
            if (r != null) out.add(r);
        }
        // 바닐라 DedicatedServer.initServer: enable-jmx-monitoring 이면 net.minecraft.server:type=Server MBean(tickTimes·averageTickTime)을 등록한다
        if (props.enableJmxMonitoring) {
            var jmx = org.domi.furnace.server.profiling.JmxMonitoring.register(() ->
                    new org.domi.furnace.server.profiling.JmxMonitoring.Snapshot(core.recentGlobalTickTimes(org.domi.furnace.server.profiling.JmxMonitoring.SAMPLES), core.globalTickCount()));
            if (jmx != null) out.add(jmx);
        }
        var metricsOpts = org.domi.furnace.server.metrics.MetricsOptions.load(Path.of("furnace.properties"), log::warn);
        if (metricsOpts.prometheus() || metricsOpts.jmx()) {
            var source = new org.domi.furnace.server.metrics.ServerMetrics(core);
            if (metricsOpts.prometheus()) {
                var p = org.domi.furnace.server.metrics.PrometheusServer.create(metricsOpts.bind(), metricsOpts.port(), metricsOpts.token(), source);
                if (p != null) out.add(p);
            }
            if (metricsOpts.jmx()) {
                var j = org.domi.furnace.server.metrics.JmxMetrics.register(source);
                if (j != null) out.add(j);
            }
        }
        if (ServerWatchdog.enabled(props.maxTickTime)) {
            var w = new ServerWatchdog(props.maxTickTime, System::nanoTime, core::watchdogProbes,
                    ServerWatchdog.crashHandler(Path.of("crash-reports"), ServerWatchdog::exitOrHalt));
            w.start();
            core.watchdog(w);
            out.add(w);
        }
    }

    /** 기동 때 한 번만 계산한다(질의마다 DNS 조회를 하지 않게). */
    private static String hostIp(ServerProperties props) {
        if (!props.serverIp.isEmpty()) return props.serverIp;
        try {
            return java.net.InetAddress.getLocalHost().getHostAddress();
        } catch (java.net.UnknownHostException e) {
            return "0.0.0.0";
        }
    }

    /** Query 응답이 읽는 서버 정보(기동 때 값 + 접속자 수·이름은 매번). */
    private record QueryInfo(ServerCore core, ServerProperties props, Config config, String hostIp) implements org.domi.furnace.server.remote.QueryHandler.Info {
        @Override public String motd() {
            // Query 는 § 코드 문자열 — 마크업·& 형식이면 해석해 § 로 다시 쓴다(plain 은 바닐라처럼 원문 그대로)
            return org.domi.furnace.server.net.Motd.isRich()
                    ? org.domi.furnace.api.text.serializer.LegacyTextSerializer.section().serialize(org.domi.furnace.server.net.Motd.parse(core.motdRaw()))
                    : core.motdRaw();
        }
        @Override public String levelName() { return config.levelName(); }
        @Override public String version() { return GameVersion.MINECRAFT; }
        @Override public String serverVersion() { return "Furnace on " + GameVersion.MINECRAFT + "-R0.1-SNAPSHOT"; }   // Paper 의 "이름 on Bukkit 버전" 꼴
        @Override public java.util.List<org.domi.furnace.api.event.server.ServerQueryEvent.PluginInfo> plugins() {
            if (!org.domi.furnace.server.config.PaperSettings.current().queryPlugins()) return java.util.List.of();
            return core.plugins().plugins().plugins().stream().map(p -> new org.domi.furnace.api.event.server.ServerQueryEvent.PluginInfo(
                    p.description().name(), p.description().version())).toList();
        }
        @Override public void answering(org.domi.furnace.api.event.server.ServerQueryEvent event) {
            if (core.events().hasSubscribers(org.domi.furnace.api.event.server.ServerQueryEvent.class)) core.events().call(event);
        }
        @Override public int playerCount() { return core.players().size(); }
        @Override public int maxPlayers() { return core.maxPlayers(); }
        @Override public int hostPort() { return config.port(); }
        @Override public String hostIp() { return hostIp; }
        @Override public String[] playerNames() { return core.players().stream().map(p -> p.name()).toArray(String[]::new); }
    }

    /** period 틱마다 task 를 돌리고 자신을 재예약한다. */
    private record Repeating(FurnaceSchedulerImpl scheduler, Runnable task, int period) implements Runnable {
        @Override
        public void run() {
            try {
                task.run();
            } catch (Throwable t) {
                GLOBAL_ERRORS.report(Lang.t("error.label.autosave-level-dat"), t);
            } finally {
                scheduler.global().executeDelayed(this, period);
            }
        }
    }

    /**
     * 전역 스레드 반복 작업의 예외 기록(A03-05): GlobalThread.execute 는 예외를 버려지는 future 에만 담아, 예전엔 전역 틱(시간·날씨·#tick 함수)
     * 예외가 로그 없이 사라졌다. 처음 한 번은 바로, 이후 같은 곳의 예외는 10초에 한 번 묶어서(그 사이 건수와 함께) 남긴다. 바닐라는 tickServer
     * 예외에 크래시 리포트를 남기고 멈추지만, 여기서는 region 틱 실패("[TICK] region 실패")처럼 기록하고 다음 박동을 계속 돈다.
     */
    static final class ErrorThrottle {
        static final long INTERVAL_NANOS = 10_000_000_000L;
        private final java.util.concurrent.ConcurrentHashMap<String, long[]> last = new java.util.concurrent.ConcurrentHashMap<>();   // [마지막 기록 시각, 그 뒤 건수]

        void report(String where, Throwable t) {
            long now = System.nanoTime();
            long[] st = last.computeIfAbsent(where, k -> new long[] {now - INTERVAL_NANOS, 0});
            long suppressed;
            synchronized (st) {
                if (now - st[0] < INTERVAL_NANOS) {
                    st[1]++;
                    return;
                }
                suppressed = st[1];
                st[0] = now;
                st[1] = 0;
            }
            if (suppressed > 0) log.error(Lang.t("tick.global-failed", where, suppressed), t);
            else log.error(Lang.t("tick.global-failed-once", where), t);
        }
    }

    static final ErrorThrottle GLOBAL_ERRORS = new ErrorThrottle();

    /**
     * 고정 박자 반복(전역 틱) — 바닐라 MinecraftServer.runServer 의 박자: 마감을 주기만큼 앞으로 옮겨(nextTickTimeNanos += nanosPerTick)
     * 작업 시간·스케줄 지연이 다음 박동을 미루지 않게 하고, 밀리면 따라잡는다. Repeating(끝난 뒤 50ms)으로 돌리면 박동이 50ms + 작업 시간마다라
     * 초당 약 19.8회로 늘 처지고 게임 시간이 1% 남짓 느리게 갔다(/tps 로 발견).
     * 과부하: 바닐라처럼 1초 + 20틱 넘게 밀렸고 지난 경고 뒤 10초 + 100틱이 지났으면 "Can't keep up!" 을 찍고 밀린 틱을 건너뛴다.
     */
    static final class FixedRateBeat implements Runnable {
        static {   // catch 의 예외 종류를 미리 찾아 둔다(SafeLog.probe)
            try { throw SafeLog.probe(); } catch (Throwable ignored) { }
            try { throw SafeLog.probe(); } catch (OutOfMemoryError ignored) { }
        }

        /** 바닐라 OVERLOADED_THRESHOLD_NANOS(1초)·OVERLOADED_TICKS_THRESHOLD(20)·OVERLOADED_WARNING_INTERVAL_NANOS(10초)·…_TICKS(100). */
        static final long OVERLOADED_THRESHOLD_NANOS = 1_000_000_000L;
        static final long OVERLOADED_WARNING_INTERVAL_NANOS = 10_000_000_000L;
        private final FurnaceSchedulerImpl scheduler;
        private final Runnable task;
        private final ErrorThrottle errors = new ErrorThrottle();
        final long period;
        /** 이번 박동의 마감(바닐라 nextTickTimeNanos)과 마지막 과부하 경고 때의 마감(lastOverloadWarningNanos). */
        volatile long next;
        long lastWarning;

        FixedRateBeat(FurnaceSchedulerImpl scheduler, Runnable task, long periodNanos) {
            this.scheduler = scheduler;
            this.task = task;
            this.period = periodNanos;
        }

        void start() {
            next = System.nanoTime() + period;
            lastWarning = next;
            schedule();
        }

        @Override
        public void run() {
            try {
                long now = System.nanoTime(), behind = now - next;
                long skipped = checkOverload(now);
                if (skipped > 0 && org.domi.furnace.server.config.PaperSettings.current().warnOnOverload()) log.warn("Can't keep up! Is the server overloaded? Running {}ms or {} ticks behind", behind / 1_000_000L, skipped);
                next += period;
                task.run();
            } catch (Throwable t) {
                try {
                    errors.report(Lang.t("error.label.global-tick"), t);   // 예전엔 future 에 담겨 사라졌다
                } catch (OutOfMemoryError ignored) {
                    // 적을 메모리도 없다
                }
            } finally {
                while (true) {
                    try {
                        schedule();
                        break;
                    } catch (OutOfMemoryError e) {   // 다음 박동을 못 걸면 서버가 멈춘다 — 자리가 날 때까지
                        java.util.concurrent.locks.LockSupport.parkNanos(10_000_000L);
                    }
                }
            }
        }

        /** 박동 머리(바닐라와 같은 조건): 크게 밀렸고 경고 간격이 지났으면 밀린 틱 수만큼 마감을 건너뛰고 그 수를 돌려준다. 아니면 0. */
        long checkOverload(long now) {
            long behind = now - next;
            if (behind > OVERLOADED_THRESHOLD_NANOS + 20L * period && next - lastWarning >= OVERLOADED_WARNING_INTERVAL_NANOS + 100L * period) {
                long ticks = behind / period;
                next += ticks * period;
                lastWarning = next;
                return ticks;
            }
            return 0;
        }

        private void schedule() {
            long delay = Math.max(0L, next - System.nanoTime());
            // 전역 스레드 자신의 예약으로(벽시계) — JDK 지연 실행기 스레드를 쓰지 않는다(A14-09)
            ((org.domi.furnace.server.sched.GlobalThread) scheduler.global()).executeAfterNanos(this, delay);
        }
    }

    /** 5초(100틱)마다 region 수를 로그하고 자신을 재예약하는 하트비트. */
    private record TpsHeartbeat(FurnaceSchedulerImpl scheduler, World world) implements Runnable {
        @Override
        public void run() {
            log.debug("regions = {}", world.regionCount());
            scheduler.global().executeDelayed(this, 100);
        }
    }

    /**
     * 바닐라 MinecraftServer.prepareLevels — "Done" 전에 스폰 청크를 만들어 둔다. 첫 접속자가 빈 하늘에서 생성을 기다리지 않고,
     * 생성기 캐시(구조물 시작점·지형)도 미리 데워진다. 진행률 로그는 바닐라 LoggerChunkProgressListener 처럼 0.5초마다.
     * loads(스폰 티켓·강제 로드 청크)도 다 기다린다 — 플러그인이 켜지는 동안 청크가 올라오면, 켜질 때 getLoadedChunks 를 훑고 그 뒤로
     * ChunkLoadEvent 를 듣는 플러그인이 그 사이에 올라온 청크를 놓친다. Paper 는 이 사이에 청크를 올리지 않는다.
     */
    private static void prepareSpawnArea(World world, org.domi.furnace.server.world.SpawnPoint spawn, int radius,
                                         java.util.List<java.util.concurrent.CompletableFuture<?>> loads) {
        log.info("Preparing start region for dimension minecraft:overworld");
        long t0 = System.nanoTime();
        org.domi.furnace.server.world.ChunkPos c = org.domi.furnace.server.world.ChunkPos.ofBlock(spawn.x(), spawn.z());
        java.util.List<java.util.concurrent.CompletableFuture<?>> fs = new java.util.ArrayList<>(loads);
        for (int dz = -radius; dz <= radius; dz++)
            for (int dx = -radius; dx <= radius; dx++)
                fs.add(world.serializedChunkBody(new org.domi.furnace.server.world.ChunkPos(c.x() + dx, c.z() + dz)));
        java.util.concurrent.CompletableFuture<Void> all = java.util.concurrent.CompletableFuture.allOf(fs.toArray(new java.util.concurrent.CompletableFuture[0]));
        long lastShown = -1;   // 퍼센트가 바뀔 때만 찍는다(같은 줄을 0.5초마다 반복하지 않는다)
        while (true) {
            try {
                all.get(500, java.util.concurrent.TimeUnit.MILLISECONDS);
                break;
            } catch (java.util.concurrent.TimeoutException e) {
                long done = fs.stream().filter(java.util.concurrent.CompletableFuture::isDone).count();
                long percent = done * 100 / fs.size();
                if (percent != lastShown) {
                    lastShown = percent;
                    log.info("Preparing spawn area: {}%", percent);
                }
            } catch (Exception e) {
                log.warn(Lang.t("world.spawn-prepare-failed"), e);
                break;
            }
        }
        log.info("Time elapsed: {} ms", (System.nanoTime() - t0) / 1_000_000);
    }

    /**
     * 바닐라 WorldOptions.generateStructures(level.dat WorldGenSettings.generate_features): 끄면 STRUCTURE_STARTS 단계가 시작점을 만들지 않는다
     * (ChunkStatusTasks.generateStructureStarts). 모든 차원에 같은 값. 이미 저장된 청크의 구조물은 그대로다.
     */
    /** 새 월드: server.properties level-type(바닐라 WorldDimensionData.create)으로 오버월드 생성기를 정한다. */
    static void applyLevelType(LevelData levelData, ServerProperties props) {
        var preset = org.domi.furnace.server.world.storage.WorldPreset.resolve(props.levelType);
        if (preset == null) {
            log.warn("Failed to parse level-type {}, defaulting to {}", props.levelType, "minecraft:normal");
            return;
        }
        switch (preset) {
            case NORMAL -> { }
            case FLAT -> levelData.useFlatOverworld(
                    org.domi.furnace.server.world.gen.SuperflatWorldSource.settingsNbt(props.generatorSettings));
            case LARGE_BIOMES, AMPLIFIED -> levelData.useNoiseOverworld(preset.noiseSettings);
            case SINGLE_BIOME_SURFACE -> levelData.useSingleBiomeOverworld("minecraft:plains");
            case DEBUG_ALL_BLOCK_STATES -> levelData.useDebugOverworld();
        }
    }

    /** level.dat 의 오버월드 노이즈 생성기 — 바닐라 프리셋이면 그대로, 아니면 적힌 바이옴 배치·노이즈 설정을 읽어서. */
    static NoiseWorldSource overworldSource(LevelData levelData, long seed, BlockRegistry blocks, RegistrySet registries) {
        var dim = NoiseWorldSource.Dimension.OVERWORLD;
        if (levelData.overworldNeedsSpec() && !org.domi.furnace.server.world.gen.GeneratorSpec.definedByPack(dim)) {
            try {
                return NoiseWorldSource.of(dim, org.domi.furnace.server.world.gen.GeneratorSpec.fromLevelDat(dim, levelData.overworldGenerator(), registries),
                        seed, blocks, registries);
            } catch (IllegalArgumentException e) {
                log.warn(Lang.t("world.generator-unsupported", e.getMessage()));
                return NoiseWorldSource.overworld(seed, blocks, registries);
            }
        }
        return NoiseWorldSource.overworld(seed, blocks, registries, overworldNoiseSettings(levelData), levelData.overworldFixedBiome());
    }

    /** level.dat 오버월드 노이즈 생성기의 noise_settings — Furnace 가 모르는 설정이면 경고하고 기본 오버월드. */
    static String overworldNoiseSettings(LevelData levelData) {
        String id = levelData.overworldNoiseSettings();
        var gen = levelData.overworldGenerator();
        boolean flat = gen != null && ("minecraft:flat".equals(gen.tags().get("type")) || "minecraft:debug".equals(gen.tags().get("type")));
        if (id != null && NoiseWorldSource.knownNoiseSettings(id)) return id;
        if (!flat) {
            log.warn(Lang.t("world.generator-unsupported", id != null ? id : gen != null ? gen.tags().get("type") : "?"));
        }
        return "minecraft:overworld";
    }

    /**
     * 기본 차원의 플러그인 저장 백엔드(furnace.properties world-storage.*, 점검 묶음 마)를 연다. 키를 안 정했으면 null(바닐라 .mca).
     * 정한 키를 등록한 플러그인이 없거나 열지 못하면 서버를 시작하지 않는다 — 디스크로 몰래 열면 백엔드의 월드와 갈라진다.
     */
    static org.domi.furnace.server.world.anvil.PluginChunkStorage openDefaultStorage(org.domi.furnace.server.plugin.PluginBootstrapper boot,
            org.domi.furnace.server.world.WorldSettings settings, String levelKey, String worldName, long seed, Path dir) throws java.io.IOException {
        String key = settings.storage(levelKey);
        if (key.isEmpty()) return null;
        var provider = boot == null ? null : boot.storage().world(key);
        if (provider == null) {
            throw new IllegalStateException("world-storage for " + levelKey + " is " + key + ", but no plugin registered that storage backend"
                    + " (remove the key to use the vanilla region files)");
        }
        return org.domi.furnace.server.world.anvil.PluginChunkStorage.open(key, provider,
                new org.domi.furnace.api.storage.WorldStorageContext(worldName, levelKey, seed, dir));
    }

    /** 차원 폴더들과 주 월드 폴더의 잠금을 놓는다. */
    private static void closeLevelFiles(java.util.List<org.domi.furnace.server.world.storage.DimensionLevelDat> dats, LevelStorage storage) {
        for (AutoCloseable c : java.util.stream.Stream.concat(dats.stream(), java.util.stream.Stream.of(storage)).toList()) {
            try {
                c.close();
            } catch (Exception e) {
                log.warn(Lang.t("stop.flush-failed"), e);
            }
        }
    }

    /**
     * 플레이어 데이터 백엔드(furnace.properties player-storage, 점검 묶음 마 2부)를 열어 주 월드 폴더에 붙인다. 키를 안 정했으면 아무것도 안 한다
     * (바닐라 파일). 정한 키를 등록한 플러그인이 없거나 열지 못하면 서버를 시작하지 않는다.
     */
    static void openPlayerStorage(org.domi.furnace.server.plugin.PluginBootstrapper boot, Path furnaceProps, Path worldDir) throws java.io.IOException {
        String key = java.nio.file.Files.exists(furnaceProps)
                ? org.domi.furnace.server.config.FurnaceProps.read(furnaceProps).getProperty("player-storage", "").strip() : "";
        if (key.isEmpty()) return;
        var provider = boot == null ? null : boot.storage().players(key);
        if (provider == null) {
            throw new IllegalStateException("player-storage is " + key + ", but no plugin registered that storage backend"
                    + " (remove the key to use the vanilla playerdata files)");
        }
        org.domi.furnace.api.storage.PlayerStorage opened;
        try {
            opened = provider.open(worldDir);
        } catch (RuntimeException e) {
            throw new java.io.IOException("player storage " + key + " failed to open", e);
        }
        if (opened == null) throw new java.io.IOException("player storage " + key + " returned no storage");
        org.domi.furnace.server.entity.PlayerStorages.bind(worldDir, key, opened);
    }

    static void applyWorldGenOptions(LevelData levelData, NoiseWorldSource source) {
        source.structureEngine().setStructuresEnabled(levelData.generateFeatures);
    }
}
