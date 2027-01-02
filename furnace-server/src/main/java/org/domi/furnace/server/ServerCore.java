// 명령·플러그인·연결이 함께 쓰는 서버 전역 핸들(바닐라 MinecraftServer/DedicatedServer 의 공개 부분).
package org.domi.furnace.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.domi.furnace.api.sched.FurnaceScheduler;
import org.domi.furnace.server.command.Commands;
import org.domi.furnace.server.config.ServerPropertiesFile;
import org.domi.furnace.server.config.game.GameKey;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.net.protocol.play.EntityEvent;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.players.GameProfileCache;
import org.domi.furnace.server.players.PlayerLists;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort({"net.minecraft.server.MinecraftServer", "net.minecraft.server.dedicated.DedicatedServer"})
public final class ServerCore {

    private static final Logger log = LoggerFactory.getLogger("Server");

    private final ServerPropertiesFile settings;
    private final PlayerLists lists;
    private final GameProfileCache profileCache;
    private final org.domi.furnace.server.item.ProfileFill.Service profileFill;
    /** 옛 저장이 이름으로 적은 몹 주인을 찾는 곳(OldUsersConverter). */
    private final java.util.function.Function<String, java.util.Optional<org.domi.furnace.server.players.GameProfile>> mobOwnerLookup;
    private final World world;
    private final LevelData levelData;
    private final FurnaceScheduler scheduler;
    private final Commands commands;
    private final org.domi.furnace.server.chat.ServicesKeys servicesKeys = new org.domi.furnace.server.chat.ServicesKeys();
    private final org.domi.furnace.server.world.GameRules gameRules;
    private final org.domi.furnace.server.world.WorldClock clock;
    /** 오버월드 보더(바닐라 overworld().getWorldBorder()) — 명령·level.dat·접속자 패킷이 이것을 쓴다. 다른 차원 보더는 이것을 따라간다. */
    private final org.domi.furnace.server.world.WorldBorder border;
    /** /stop 의 JVM 끝내기(FurnaceMain 은 System::exit, 시험은 기록). null 이면 /stop 이 아무것도 안 한다(서버 조각 시험). */
    private volatile java.util.function.IntConsumer haltExit;
    /** /stop 이 JVM 을 끝내기 전에 도는 종료 단계(아직 없으면 바로 끝낸다). */
    private volatile ShutdownSequence shutdownSequence;
    /** /save-all·빈 서버 일시정지 저장(서버가 채운다). 돌려주는 future 는 저장이 끝나면 완료된다 — 부른 스레드를 막지 않는다. */
    @FunctionalInterface
    public interface SaveAll { java.util.concurrent.CompletableFuture<Void> save(boolean flush); }

    private volatile SaveAll saveAll = flush -> java.util.concurrent.CompletableFuture.completedFuture(null);

    /** 한 월드 저장(Paper World#save — 그 월드 청크를 IO 레인에 넣고 level.dat). */
    public interface SaveWorld { java.util.concurrent.CompletableFuture<Void> save(World world); }

    private volatile SaveWorld saveWorld = w -> java.util.concurrent.CompletableFuture.completedFuture(null);

    public ServerCore(ServerPropertiesFile settings, PlayerLists lists, GameProfileCache profileCache, World world,
                      LevelData levelData, FurnaceScheduler scheduler) {
        this.settings = settings;
        this.lists = lists;
        this.profileCache = profileCache;
        this.mobOwnerLookup = n -> profileCache.get(n);
        if (profileCache != null) org.domi.furnace.server.players.MobOwners.install(mobOwnerLookup);
        // 이름·UUID 만 있는 머리의 스킨 확인(PlayerHeadItem.verifyComponentsAfterLoad) — 접속자·사용자 캐시·Mojang 이름 조회와 세션 서버. 서버가 멈출 때 closeProfileFill 이 뗀다.
        this.profileFill = org.domi.furnace.server.item.ProfileFill.install(new org.domi.furnace.server.players.HeadProfileBackend(
                n -> java.util.Optional.ofNullable(playerByName(n)).map(ServerCore::profileOf), profileCache,
                new org.domi.furnace.server.players.HeadProfileBackend.Sessions() {
                    private final java.time.Duration delay = org.domi.furnace.server.players.HeadProfileBackend.RETRY_DELAY;
                    private final int attempts = org.domi.furnace.server.players.HeadProfileBackend.ATTEMPTS;

                    @Override
                    public java.util.concurrent.CompletableFuture<java.util.Optional<org.domi.furnace.server.players.GameProfile>> lookupByName(String name) {
                        return profileEvents().lookup(name, () -> sessionService().lookupByNameRetrying(name, attempts, delay));
                    }

                    @Override
                    public java.util.concurrent.CompletableFuture<java.util.Optional<org.domi.furnace.server.players.GameProfile>> fetchProfile(java.util.UUID id) {
                        return sessionService().fetchProfileRetrying(id, attempts, delay);
                    }

                    @Override
                    public java.util.concurrent.CompletableFuture<java.util.Optional<org.domi.furnace.server.players.GameProfile>> fetchProfile(org.domi.furnace.server.players.GameProfile known) {
                        return profileEvents().fill(known, p -> fetchProfile(p.id()));
                    }
                }));
        this.world = world;
        this.border = world.border();
        bindBorderEvents(world);
        org.domi.furnace.server.map.MapStore.install(world.worldDir());   // 지도 저장 데이터(world/data/map_N.dat) 읽기
        this.levelData = levelData;
        world.bukkitValuesOwner(levelData);   // Paper PrimaryLevelData: 오버월드 PDC 는 level.dat
        this.scheduler = scheduler;
        // 전역 지연 작업은 서버 틱으로 센다(A14-04). 운영 서버는 scheduledTick0 이 틱마다 낸다(driveByServerTicks). 서버 박동이 없는 시험은
        // 대체 박동이 rate/20 씩, sprint 중에는 sprint 틱마다 하나(tickSprint)
        if (scheduler.global() instanceof org.domi.furnace.server.sched.GlobalThread g) g.ticksPerBeat(() -> {
            var ts = tickState();
            return ts.sprinting() ? 0.0 : ts.rate() / org.domi.furnace.server.world.TickState.DEFAULT_RATE;
        });
        this.gameRules = org.domi.furnace.server.world.GameRules.fromStrings(levelData.gameRules);
        this.gameRules.onChange((rule, value) -> onGameRuleChanged(this.gameRules, rule, value));
        world.gameRules(gameRules);
        this.clock = world.clock();
        this.lootWorld = lootWorldFor(world);
        this.randomSequences = org.domi.furnace.server.loot.RandomSequences.open(levelData.seed, world.worldDir());
        this.biomeZoomSeed = org.domi.furnace.server.net.protocol.play.LoginPlay.obfuscateSeed(levelData.seed);
        this.clock.restore(levelData.gameTime, levelData.dayTime, levelData.clearWeatherTime, levelData.rainTime,
                levelData.thunderTime, levelData.raining, levelData.thundering);
        this.clock.hooks(clockHooks);
        // 바닐라 createLevels: 저장된 보더 설정을 적용한 뒤에 리스너를 붙인다(적용 중 변경은 접속자에게 알리지 않는다).
        this.border.setAbsoluteMaxSize(settings.get().maxWorldSize);   // server.properties max-world-size (ServerLevel: setAbsoluteMaxSize)
        world.loadBorder(levelData.legacyWorldBorder, true);
        this.border.addListener(new BorderBroadcaster(w -> w == world));   // 1.21.9: 보더 변경은 그 차원 사람에게만
        this.customBossEvents = new org.domi.furnace.server.bossbar.CustomBossEvents(this::playerByUuid);
        this.customBossEvents.load(levelData.customBossEventsData());
        this.scheduledEvents.load(levelData.scheduledEventsData());
        this.scoreboards = new org.domi.furnace.server.scores.PlayerScoreboards(this::players);
        this.scoreboard = org.domi.furnace.server.scores.ServerScoreboard.open(scoreboards::mainViewers, world.worldDir());   // 주 점수판 패킷은 주 점수판을 보는 플레이어에게만
        scoreboards.main(scoreboard);
        this.commands = new Commands(this);
        this.functions = new org.domi.furnace.server.function.FunctionManager(this,
                (org.domi.furnace.api.concurrent.ThreadOwner) scheduler.global(), org.domi.furnace.server.function.FunctionLibrary.EMPTY);
        world.levelServices(levelServices);
        world.gameHolder(org.domi.furnace.server.config.game.GameSettings.current().holder(worldName(world)));   // 차원 없이 오버월드만 띄울 때도
        this.pluginHost = new org.domi.furnace.server.plugin.PluginHost(this, java.nio.file.Path.of("plugins"));
        if (lists != null) lists.listener(new org.domi.furnace.server.plugin.PlayerListEvents(events()));
        org.domi.furnace.server.map.MapStore.initializeListener(id -> events().call(new org.domi.furnace.api.event.server.MapInitializeEvent(id)));
    }

    private final org.domi.furnace.server.plugin.PluginHost pluginHost;
    private final org.domi.furnace.server.function.FunctionManager functions;
    /** /schedule 이 쓰는 지연 실행 큐(바닐라는 오버월드 레벨 데이터의 TimerQueue). 전역 스레드 전용. */
    private final org.domi.furnace.server.function.ScheduledEvents scheduledEvents = new org.domi.furnace.server.function.ScheduledEvents();

    public org.domi.furnace.server.function.ScheduledEvents scheduledEvents() { return scheduledEvents; }

    /** 데이터 팩 함수(바닐라 ServerFunctionManager). */
    public org.domi.furnace.server.function.FunctionManager functions() { return functions; }
    private final org.domi.furnace.server.scores.ServerScoreboard scoreboard;

    /** 서버 점수판(모든 차원이 함께 쓴다). */
    public org.domi.furnace.server.scores.ServerScoreboard scoreboard() { return scoreboard; }
    private final org.domi.furnace.server.scores.PlayerScoreboards scoreboards;

    /** 플러그인 점수판·플레이어별 점수판(Paper CraftScoreboardManager). */
    public org.domi.furnace.server.scores.PlayerScoreboards scoreboards() { return scoreboards; }
    private final org.domi.furnace.server.bossbar.CustomBossEvents customBossEvents;

    /** /bossbar 로 만든 커스텀 보스바. */
    public org.domi.furnace.server.bossbar.CustomBossEvents customBossEvents() { return customBossEvents; }

    private volatile org.domi.furnace.server.world.WorldSettings worldSettings = org.domi.furnace.server.world.WorldSettings.DEFAULT;

    /** furnace.properties 의 월드 설정(시드·훅·이름별 생성기 — T-222). 서버 본체가 시작 때 건다. */
    public org.domi.furnace.server.world.WorldSettings worldSettings() { return worldSettings; }

    /** 접속을 받기 전에 한 번 — 이미 붙은 월드에 월드별 거리(furnace.yml)를 단다. 나중에 붙는 월드는 {@link #attachWorld} 가. */
    public void worldSettings(org.domi.furnace.server.world.WorldSettings s) {
        this.worldSettings = java.util.Objects.requireNonNull(s);
        serverViewDistance = viewDistance();
        for (World w : worlds()) configuredDistances(w);
    }

    private volatile org.domi.furnace.server.net.registry.RegistrySet registries;

    /** 클라이언트와 동기하는 레지스트리(플러그인 바이옴·차원 타입 포함). 없으면 null — 접속 처리가 바닐라 목록을 쓴다. */
    public org.domi.furnace.server.net.registry.RegistrySet registries() { return registries; }

    public void registries(org.domi.furnace.server.net.registry.RegistrySet set) { this.registries = set; }

    private volatile org.domi.furnace.server.data.DataPackManager dataPacks;

    /** 데이터 팩(없으면 null — 바닐라 데이터를 못 구했거나 테스트). */
    public org.domi.furnace.server.data.DataPackManager dataPacks() { return dataPacks; }

    /** 데이터 팩을 붙인다 — /reload 가 끝나면 접속자에게 새 태그를 보낸다(바닐라 PlayerList.reloadResources). */
    public void dataPacks(org.domi.furnace.server.data.DataPackManager m) {
        this.dataPacks = m;
        m.onReload((dp, cause) -> {
            installFunctions(dp.functions());   // 리로드 스레드(background)에서 오므로 전역으로 넘긴다(설계 §4.4 I4)
            // Paper: 새 명령 트리를 만든 뒤 LifecycleEvents.COMMANDS 를 RELOAD 로 다시 부르고, 끝에 ServerResourcesReloadedEvent — 전역 스레드
            if (pluginHost != null) scheduler.global().execute(() -> pluginHost.pluginsImpl().dataPacksReloaded());
            reloadPlayerResources(dp);
            if (pluginHost != null && cause != null) scheduler.global().execute(() -> events().call(new org.domi.furnace.api.event.server.DataPacksReloadedEvent(cause)));
        });
    }

    /** 바닐라 PlayerList.reloadTagData: 지금 데이터 팩의 태그만 접속자에게 다시 보낸다. 아무 스레드(보내기는 스레드 안전). */
    public void broadcastTags() {
        var dp = dataPacks;
        if (dp != null) sendTags(dp.tags());
    }

    private void sendTags(org.domi.furnace.server.net.registry.TagSet tags) {
        var packet = new org.domi.furnace.server.net.protocol.play.UpdateTagsPlay(tags);
        for (Player p : players()) p.send(packet);
    }

    /**
     * 바닐라 PlayerList.reloadResources: 발전 과제를 저장한 뒤 새 매니저로 다시 읽고, 태그를 방송한 뒤 플레이어마다 레시피 목록·레시피 북을 보낸다.
     * /reload 가 끝났을 때와 호환 계층의 Server#updateResources 가 부른다(전역 스레드에서).
     */
    public void reloadPlayerResources(org.domi.furnace.server.data.DataPackManager dp) {
        // 바닐라 reloadResources: 플레이어 발전 과제를 저장한 뒤 새 매니저로 다시 읽는다(보내는 것은 다음 틱 flushDirty)
        var advancements = dp.advancements();
        for (Player p : players()) {
            var adv = p.advancements();
            if (adv != null && advancements != null) {
                adv.save();
                adv.reload(advancements);
            }
        }
        // 바닐라 PlayerList.reloadResources: 태그 방송 → 플레이어마다 레시피 목록 + 레시피 북 INIT
        sendTags(dp.tags());
        var recipes = dp.recipes();
        if (recipes == null) return;
        if (pluginHost != null) pluginHost.recipes().reapply(recipes);   // 플러그인 레시피·제거 기록을 새 매니저에 입힌다(보내기 전에)
        var recipePacket = new org.domi.furnace.server.net.protocol.play.UpdateRecipes(recipes.networkBody());
        for (Player p : players()) {
            p.send(recipePacket);
            p.sendRecipeBook(recipes);
        }
    }

    /**
     * 함수 로더를 붙이고 지금 리소스로 함수를 읽는다. 함수 줄은 디스패처로 파싱되므로 플러그인 명령까지 등록된 뒤(FurnaceMain: 플러그인 loadAll 뒤)
     * 불러야 한다. 이후 /reload 는 DataPackManager.loadFrom 이 레시피 뒤·발전 과제 앞에서 읽는다.
     */
    public void loadFunctions() {
        var m = dataPacks;
        if (m == null) return;
        // 바닐라 alf 의 컴파일 소스: 위치 (0,0,0)·회전 0. 레벨은 Furnace 소스가 null 을 못 가져 오버월드(파싱은 레벨을 읽지 않는다)
        var compile = org.domi.furnace.server.command.CommandSource.forProfile(this, "", functionCompilationLevel()).withPosition(0, 0, 0);
        m.functionLoader(rm -> org.domi.furnace.server.function.FunctionLibrary.load(rm, commands.getDispatcher(), compile));
        installFunctions(m.functions());
    }

    /** 새 함수 라이브러리를 전역 스레드에서 끼운다(tick 스냅샷·postReload 는 전역 틱이 읽는다). */
    private void installFunctions(org.domi.furnace.server.function.FunctionLibrary lib) {
        if (lib == null) return;
        try {
            scheduler.global().execute(() -> functions.replaceLibrary(lib));
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // 종료 중
        }
    }

    /** 전리품 평가가 보는 월드(난수 시퀀스는 월드 시드로 — 바닐라 RandomSequences). */
    private final org.domi.furnace.server.loot.RandomSequences randomSequences;

    /** 난수 시퀀스 저장소(전리품 표와 /random 이 함께 쓴다). */
    public org.domi.furnace.server.loot.RandomSequences randomSequences() { return randomSequences; }
    private final org.domi.furnace.server.loot.LootWorld lootWorld;

    /** 그 차원 월드를 보는 전리품 월드(바이옴·차원 조건). */
    private org.domi.furnace.server.loot.LootWorld lootWorldFor(World world) {
        return new org.domi.furnace.server.loot.LootWorld() {
        public org.domi.furnace.server.world.gen.noise.NoiseRandom random() {
            return new org.domi.furnace.server.world.gen.carver.LegacyRandom(java.util.concurrent.ThreadLocalRandom.current().nextLong());
        }

        public org.domi.furnace.server.world.gen.noise.NoiseRandom randomSequence(org.domi.furnace.server.data.ResourceId id) { return randomSequences.get(id); }

        public boolean splitOverstackedLoot() { return world.game().bool(org.domi.furnace.server.config.game.GameKeys.SPLIT_OVERSTACKED_LOOT); }

        public long dayTime() { return world.clock().dayTime(); }

        public org.domi.furnace.server.loot.LootStack smeltingResult(org.domi.furnace.server.loot.LootStack item) {
            var dp = dataPacks;
            if (dp == null) return null;
            ItemStack in = dp.network().toItemStack(item);
            var e = in == null ? null : dp.recipes().findCooking("minecraft:smelting", in);
            return e == null ? null : lootStack(e.recipe().result().stack(dp.recipes().context()));
        }

        // 하늘빛 없는 차원(네더·엔드)은 비 세기가 늘 0 — 바닐라 advanceWeatherCycle 이 hasSkyLight 일 때만 바꾼다
        public boolean isRaining() { return world.dimensionType().hasSkyLight() && !world.dimensionType().hasCeiling() && world.clock().isRaining(); }

        public boolean isThundering() { return world.dimensionType().hasSkyLight() && !world.dimensionType().hasCeiling() && world.clock().isThundering(); }

        /**
         * 바닐라 Level.getBiome(pos)(확대 지터 포함). 지터로 고른 quart 는 이웃 청크일 수 있다(청크 가장자리 두 칸).
         * 바닐라 LevelReader.getNoiseBiome 처럼 그 청크가 있으면 저장된 바이옴을 읽는다. 이 스레드가 그 청크를 읽을 수 없으면(다른 region·미로드)
         * 새로 생성했을 때의 저장 바이옴({@link #generatorBiome}) — 생성 뒤 바이옴이 바뀐 이웃(/fillbiome·setBiome·생성 훅·옛/들여온 청크)만 다르다.
         */
        public String biomeAt(int x, int y, int z) {
            var dp = dataPacks;
            if (dp == null || dp.loot() == null) return null;
            int[] q = org.domi.furnace.server.world.BiomeZoom.quart(biomeZoomSeed(world), x, y, z);
            int cx = q[0] >> 2, cz = q[2] >> 2;
            var names = dp.loot().registries().entries("minecraft:worldgen/biome");
            var here = world.regionOnCurrentThread(cx, cz);
            if (here != null) {
                int id = here.biomeIdAtQuart(q[0], q[1], q[2]);
                if (id >= 0) return id < names.size() ? names.get(id) : null;
            }
            return generatorBiome(world, q[0], q[1], q[2], names);
        }

        /** NaturalSpawner.getRoughBiome: 확대 지터 없이 ChunkAccess.getNoiseBiome(x>>2, y>>2, z>>2) — 지금 스레드가 그 region 을 가진 경우에만. */
        public String roughBiomeAt(int x, int y, int z) {
            var dp = dataPacks;
            if (dp == null || dp.loot() == null) return null;
            int cx = x >> 4, cz = z >> 4;
            var here = world.regionOnCurrentThread(cx, cz);
            if (here == null) return null;
            int id = here.noiseBiomeIdAtBlock(x, y, z);
            var names = dp.loot().registries().entries("minecraft:worldgen/biome");
            return id >= 0 && id < names.size() ? names.get(id) : null;
        }

        /** 그 칸 청크를 지금 스레드가 가진 region 에서만 읽는다(아니면 null — 위치 조건은 거짓). */
        public org.domi.furnace.server.loot.LootBlockState blockAt(int x, int y, int z) {
            int cx = x >> 4, cz = z >> 4;
            if (!world.ownsChunkOnCurrentThread(cx, cz)) return null;
            return lootBlockState(world.regionizer().ownerOf(cx, cz).getBlock(x, y, z));
        }

        /** 그 칸 청크를 지금 스레드가 가진 region 의 레벨(아니면 null). */
        private org.domi.furnace.server.block.ChunkLevel levelAt(int x, int z) {
            int cx = x >> 4, cz = z >> 4;
            if (!world.ownsChunkOnCurrentThread(cx, cz)) return null;
            return world.regionizer().ownerOf(cx, cz).level();
        }

        public Boolean structureWithPieceAt(int x, int y, int z, java.util.function.Predicate<String> ids) {
            var lv = levelAt(x, z);
            if (lv == null) return null;
            var pos = new org.domi.furnace.server.block.Pos(x, y, z);
            for (var r : lv.structuresAt(pos)) if (ids.test(r.id()) && r.hasPieceAt(x, y, z)) return true;
            return false;
        }

        public Boolean smokeyAt(int x, int y, int z) {
            var lv = levelAt(x, z);
            return lv == null ? null : org.domi.furnace.server.block.types.CampfireBlock.isSmokeyPos(lv, new org.domi.furnace.server.block.Pos(x, y, z));
        }

        public Integer lightAt(int x, int y, int z) {
            var lv = levelAt(x, z);
            return lv == null ? null : lv.getMaxLocalRawBrightness(new org.domi.furnace.server.block.Pos(x, y, z));
        }

        public Boolean canSeeSkyAt(int x, int y, int z) {
            var lv = levelAt(x, z);
            return lv == null ? null : lv.canSeeSky(new org.domi.furnace.server.block.Pos(x, y, z));
        }

        public org.domi.furnace.server.loot.LootBlockState fluidAt(int x, int y, int z) {
            var lv = levelAt(x, z);
            if (lv == null) return null;
            int f = lv.getFluidState(new org.domi.furnace.server.block.Pos(x, y, z));
            java.util.Map<String, String> props = new java.util.LinkedHashMap<>();
            int type = org.domi.furnace.server.block.Fluids.type(f);
            String name = switch (type) {
                case org.domi.furnace.server.block.Fluids.T_FLOWING_WATER -> "minecraft:flowing_water";
                case org.domi.furnace.server.block.Fluids.T_WATER -> "minecraft:water";
                case org.domi.furnace.server.block.Fluids.T_FLOWING_LAVA -> "minecraft:flowing_lava";
                case org.domi.furnace.server.block.Fluids.T_LAVA -> "minecraft:lava";
                default -> "minecraft:empty";
            };
            if (type != org.domi.furnace.server.block.Fluids.EMPTY) {
                if (!org.domi.furnace.server.block.Fluids.isSource(f)) props.put("level", Integer.toString(org.domi.furnace.server.block.Fluids.amount(f)));
                props.put("falling", Boolean.toString(org.domi.furnace.server.block.Fluids.falling(f)));
            }
            return new org.domi.furnace.server.loot.LootBlockState(name, props);
        }

        public org.domi.furnace.server.net.io.nbt.NbtCompound blockEntityNbtAt(int x, int y, int z) {
            var lv = levelAt(x, z);
            if (lv == null) return null;
            return lv.getBlockEntity(new org.domi.furnace.server.block.Pos(x, y, z)) instanceof org.domi.furnace.server.block.entity.BlockEntity be
                    ? be.saveWithFullMetadata() : null;
        }

        public org.domi.furnace.server.net.io.nbt.NbtCompound storageNbt(String storage) { return ServerCore.this.world.commandStorage().get(storage); }

        /**
         * 바닐라 ExplorationMapFunction.run 의 ServerLevel.findNearestMapStructure(태그, BlockPos.containing(origin), 반경, skip):
         * 구조물 생성이 꺼졌거나 태그가 없으면 null. 그 월드 생성기로 찾는다(탐험 지도 거래와 같은 경로).
         */
        public int[] findNearestMapStructure(String structureTag, double[] origin, int radius, boolean skipExisting) {
            var b = explorerMapBackend(world);
            var game = world.game();
            if (b == null || !game.bool(org.domi.furnace.server.config.game.GameKeys.TREASURE_MAPS)) return null;
            boolean skip = switch (game.text(org.domi.furnace.server.config.game.GameKeys.TREASURE_LOOT_FOUND)) {
                case "allow" -> false;
                case "skip" -> true;
                default -> skipExisting;
            };
            return b.findNearestMapStructure(structureTag, (int) Math.floor(origin[0]), (int) Math.floor(origin[1]), (int) Math.floor(origin[2]), radius, skip);
        }

        /**
         * 바닐라 ExplorationMapFunction.run: MapItem.create(level, x, z, zoom, true, true) → MapItem.renderBiomePreviewMap
         * → MapItemSavedData.addTargetDecoration(map, pos, "+", 장식). 새 지도 한 장(이름 없음 — 이름은 뒤의 set_name 이 붙인다).
         */
        public org.domi.furnace.server.loot.LootStack createExplorationMap(int x, int z, int zoom, String decoration) {
            var b = explorerMapBackend(world);
            if (b == null) return null;
            var type = org.domi.furnace.server.map.MapDecorationType.byName(decoration);
            if (type == null) return null;
            return lootStack(org.domi.furnace.server.map.ExplorerMaps.createAt(b, x, z, (byte) zoom, type));
        }

        public String dimension() { return world.dimension(); }
        };
    }
    private final long biomeZoomSeed;

    /** 그 월드의 전리품 월드(주 월드는 만들어 둔 것, 다른 월드는 호출마다 새로 — 상태가 없는 얇은 감싸개라 싸다). */
    private org.domi.furnace.server.loot.LootWorld lootWorldOf(World w) {
        return w == null || w == world ? lootWorld : lootWorldFor(w);
    }

    /** LevelServices.unpackContainerLoot(호퍼·파괴 등 플레이어 없는 풀기): 그 월드 기준. */
    private void unpackContainerLootIn(World w, Object container) {
        if (container instanceof org.domi.furnace.server.block.entity.ContainerBlockEntity c) unpackLoot(w, c, null);
        else if (container instanceof org.domi.furnace.server.entity.ContainerEntity e) unpackLoot(w, e, null);
    }

    /** 명령이 전리품 표를 평가한다(/loot): random_sequence 또는 월드 난수, 최대 스택으로 나눈 결과. 데이터 팩이 없으면 빈 목록. */
    public java.util.List<ItemStack> commandLoot(World w, org.domi.furnace.server.loot.LootTable table, org.domi.furnace.server.loot.LootParams params) {
        return rollLoot(w, table, params, 0L);
    }

    /** 바닐라 {@code LootTable#getRandomItems(LootParams, long)}(플러그인 호환 계층): 시드가 0 이 아니면 그 시드의 난수. 데이터 팩이 없으면 빈 목록. */
    public java.util.List<ItemStack> rollLoot(World w, org.domi.furnace.server.loot.LootTable table, org.domi.furnace.server.loot.LootParams params, long seed) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return java.util.List.of();
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var st : table.getRandomItems(table.context(dp.loot(), lootWorldOf(w), params, seed))) {
            ItemStack is = dp.network().toItemStack(st);
            if (is != null && !is.isEmpty()) out.add(is);
        }
        return out;
    }

    /** 바닐라 {@code LootTable#getRandomItemsRaw}: 표 함수까지 적용하고 스택을 나누지 않는다(빈 스택은 그대로 둔다). */
    public java.util.List<ItemStack> rollLootRaw(World w, org.domi.furnace.server.loot.LootTable table, org.domi.furnace.server.loot.LootParams params, long seed) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return java.util.List.of();
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        table.getRandomItemsRaw(table.context(dp.loot(), lootWorldOf(w), params, seed), st -> {
            ItemStack is = dp.network().toItemStack(st);
            out.add(is == null ? ItemStack.EMPTY : is);
        });
        return out;
    }

    /** 바닐라 {@code LootTable#fill(Container, LootParams, long)}: 칸 배열(빈 칸은 null)을 채운다. */
    public void fillLoot(World w, org.domi.furnace.server.loot.LootTable table, org.domi.furnace.server.loot.LootParams params, long seed,
                         org.domi.furnace.server.loot.LootStack[] cells,
                         java.util.function.UnaryOperator<java.util.List<org.domi.furnace.server.loot.LootStack>> review) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return;
        table.fill(cells, dp.loot(), lootWorldOf(w), params, seed, review);
    }

    /**
     * 이 스레드가 읽을 수 없는(다른 region·미로드) 청크의 바이옴 대체값: 그 청크를 새로 생성했을 때 저장될 바이옴(quart y 를 죔).
     * 바닐라가 이 조회를 하는 자리(청크 생성 스폰의 WorldGenRegion, 틱 도는 청크 옆)에서는 이웃 청크가 거의 늘 있어 그 저장 바이옴을 읽으므로,
     * 생성기 바이옴 소스를 바로 묻는 getUncachedNoiseBiome 보다 이쪽이 맞다(R-트리 거리 동률에서 둘이 다르다 — PR #364 검토 R1).
     * 평지·디버그 월드는 한 가지 바이옴. 모르는 생성기면 null.
     */
    public static String generatorBiome(World w, int qx, int qy, int qz, java.util.List<String> names) {
        var src = w.worldSource();
        if (src instanceof org.domi.furnace.server.world.gen.AnvilWorldSource a) src = a.base();
        int id;
        if (src instanceof org.domi.furnace.server.world.gen.NoiseWorldSource n) {
            String b = n.storedBiomeAtQuart(qx, qy, qz);
            return b == null || b.isEmpty() ? null : b;
        } else if (src instanceof org.domi.furnace.server.world.gen.SuperflatWorldSource s) {
            id = s.biomeId();
        } else if (src instanceof org.domi.furnace.server.world.gen.DebugWorldSource d) {
            id = d.biomeId();
        } else {
            return null;
        }
        return id >= 0 && id < names.size() ? names.get(id) : null;
    }

    /** 바이옴 확대 지터 시드(Level.getBiome — 명령의 biome 조건용). */
    public long biomeZoomSeed() { return biomeZoomSeed; }

    /** 그 월드의 바이옴 확대 지터 시드 = 클라이언트가 LoginPlay/Respawn 으로 받는 hashed seed(차원별 시드를 정하지 않았으면 서버 시드 — 바닐라). */
    public long biomeZoomSeed(World w) {
        // 월드가 시드를 정할 때 한 번 계산해 둔 값을 읽는다(SHA-256 을 부를 때마다 다시 하지 않는다 — O00-01, T-010)
        return w.zoomSeedOr(biomeZoomSeed);
    }

    // hide-hashed-seed: 0 이면 끔. 켜면 기동마다 새 비밀값을 섞어, 클라이언트가 받는 해시로 시드를 맞춰 볼 수 없게 한다.
    private volatile long seedSalt;

    public void hideHashedSeed(boolean hide) {
        this.seedSalt = hide ? new java.security.SecureRandom().nextLong() | 1L : 0L;
    }

    /** LoginPlay·Respawn 에 싣는 hashed seed. 서버 안의 바이옴 판정은 {@link #biomeZoomSeed(World)} 그대로다. */
    public long clientHashedSeed(World w) {
        long hashed = biomeZoomSeed(w);
        long salt = seedSalt;
        return salt == 0 ? hashed : org.domi.furnace.server.world.BiomeZoom.obfuscateSeed(hashed ^ salt);
    }

    /** 그 월드의 생성 시드(정하지 않았으면 서버 시드). */
    public long seedOf(World w) { return w.seedOr(levelData.seed); }

    /**
     * /execute if predicate: 명령 문맥(origin, 있으면 this_entity)에서 조건 하나를 평가한다. 난수는 월드 난수(바닐라 level.getRandom).
     * 데이터 팩이 없으면 false.
     */
    public boolean commandCondition(World w, org.domi.furnace.server.loot.LootCondition cond, org.domi.furnace.server.loot.LootParams params) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return false;
        var lw = lootWorldFor(w);
        return dp.loot().test(cond, new org.domi.furnace.server.loot.LootContext(dp.loot(), lw, params, lw.random()));
    }

    /** 명령이 아이템 수정자를 적용한다(/item modify, 바닐라 ItemCommands.applyModifier — 월드 난수). */
    public ItemStack applyModifier(World w, org.domi.furnace.server.loot.LootFunction modifier, ItemStack stack, org.domi.furnace.server.loot.LootParams params) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return stack;
        var lw = lootWorldOf(w);   // 바닐라 ItemCommands: source.getLevel()
        var ctx = new org.domi.furnace.server.loot.LootContext(dp.loot(), lw, params, lw.random());
        ItemStack out = dp.network().toItemStack(modifier.apply(lootStack(stack), ctx));
        return out == null ? ItemStack.EMPTY : out;
    }

    /** 서버 아이템 → 전리품 스택(명령용 공개판). */
    public static org.domi.furnace.server.loot.LootStack toLootStack(ItemStack s) { return lootStack(s); }

    /** 플레이어의 전리품 엔티티 보기(명령용 공개판). */
    public static org.domi.furnace.server.loot.LootEntity playerLootEntity(Player p) { return lootEntity(p); }

    /** 전리품 조건이 보는 플레이어(바닐라 ADVANCEMENT_ENTITY 의 this_entity). */
    private static org.domi.furnace.server.loot.LootEntity lootEntity(Player p) { return org.domi.furnace.server.entity.LootEntities.of(p); }

    /** 월드별 탐험 지도 지원(생성기가 없는 월드는 넣지 않는다 — 매번 다시 본다). */
    private final java.util.Map<World, org.domi.furnace.server.map.ExplorerMaps.Backend> explorerBackends = new java.util.concurrent.ConcurrentHashMap<>();

    /** 오버월드의 탐험 지도 지원. */
    private org.domi.furnace.server.map.ExplorerMaps.Backend explorerMapBackend() { return explorerMapBackend(world); }

    /**
     * 플러그인 API 의 탐험 지도(Paper CraftServer#createExplorerMap): MapItem.create(위치 추적·무제한 추적) → renderBiomePreviewMap → addTargetDecoration("+").
     *
     * @throws IllegalStateException 그 월드에 생성기가 없다
     * @throws IllegalArgumentException 모르는 표식
     */
    public ItemStack createExplorerMap(World w, int x, int z, int scale, String decoration) {
        var b = explorerMapBackend(w);
        if (b == null) throw new IllegalStateException("world " + w.dimension() + " has no world generator for explorer maps");
        var type = org.domi.furnace.server.map.MapDecorationType.byName(decoration);
        if (type == null) throw new IllegalArgumentException("unknown map decoration: " + decoration);
        return org.domi.furnace.server.map.ExplorerMaps.createAt(b, x, z, (byte) scale, type);
    }

    /**
     * 탐험 지도 지원: 구조물 찾기(StructureLocator — 바닐라 ServerLevel.findNearestMapStructure, 그 월드의 생성기)와
     * 지도 바탕용 바이옴(Level.getBiome — 확대 지터 포함, 생성기 바이옴). 월드 생성기가 없으면(평지·시험) null.
     */
    private org.domi.furnace.server.map.ExplorerMaps.Backend explorerMapBackend(World w) {
        var b = explorerBackends.get(w);
        if (b != null) return b;
        var gen = org.domi.furnace.server.world.gen.NoiseWorldSource.of(w.worldSource());
        if (gen == null) return null;
        long zoomSeed = biomeZoomSeed(w);
        String dim = w.dimension();
        b = new org.domi.furnace.server.map.ExplorerMaps.Backend() {
            private final java.util.Set<String> waterBiomes =
                    org.domi.furnace.server.world.gen.structure.StructureRegistry.biomeTag("minecraft:water_on_map_outlines");

            public int[] findNearestMapStructure(String tag, int x, int y, int z, int radius, boolean skipKnown) {
                if (!levelData.generateFeatures) return null;   // ServerLevel.findNearestMapStructure: level.dat 의 generate_features
                var ids = org.domi.furnace.server.world.gen.structure.StructureRegistry.structureTag(tag);
                if (ids == null) return null;
                var f = org.domi.furnace.server.world.gen.WorldLocate.structure(w, ids, x, y, z, radius, skipKnown);
                return f == null ? null : new int[] {f.x(), f.z()};
            }

            public int[] findNearestStructurePos(String tag, int x, int y, int z, int radius) {
                if (!levelData.generateFeatures) return null;
                var ids = org.domi.furnace.server.world.gen.structure.StructureRegistry.structureTag(tag);
                if (ids == null) return null;
                var f = org.domi.furnace.server.world.gen.WorldLocate.structure(w, ids, x, y, z, radius, false);
                return f == null ? null : new int[] {f.x(), f.y(), f.z()};
            }

            public boolean waterOnMapOutlines(int bx, int bz) {
                int[] q = org.domi.furnace.server.world.BiomeZoom.quart(zoomSeed, bx, 0, bz);
                return waterBiomes.contains(gen.biomeAt(q[0] << 2, q[1] << 2, q[2] << 2));
            }

            public String dimension() { return dim; }

            public boolean tradesMaps() { return w.game().bool(org.domi.furnace.server.config.game.GameKeys.TREASURE_MAPS); }

            public boolean tradeSkipsFound() { return !w.game().bool(org.domi.furnace.server.config.game.GameKeys.TREASURE_TRADE_FOUND); }
        };
        var prev = explorerBackends.putIfAbsent(w, b);
        return prev != null ? prev : b;
    }

    /** 접속한 플레이어의 발전 과제 진행을 만든다(바닐라 PlayerList.getPlayerAdvancements). 데이터 팩이 없으면 null. */
    public org.domi.furnace.server.advancement.PlayerAdvancements attachAdvancements(Player p) {
        var dp = dataPacks;
        if (dp == null || dp.advancements() == null) return null;
        var host = new org.domi.furnace.server.advancement.PlayerAdvancements.Host() {
            public void send(org.domi.furnace.server.net.protocol.Packet packet) { p.send(packet); }

            public void awardRecipes(java.util.List<org.domi.furnace.server.data.ResourceId> ids) {
                var rm = recipes();
                if (rm != null) p.awardRecipes(ids, rm);
            }

            public void giveExperience(int points) { p.runOnOwner(() -> p.vitals().giveExperiencePoints(points)); }

            /**
             * 바닐라 AdvancementRewards.grant 의 전리품: 표를 ADVANCEMENT_REWARD 문맥(this_entity = 플레이어, origin = 플레이어 위치)으로 굴려
             * 하나씩 인벤토리에 넣고(들어가면 픽업 소리 0.2, 플레이어 난수), 못 넣은 분은 던지되 줍기 지연 없이 그 플레이어만 줍게 한다.
             * 하나라도 들어갔으면 열린 창을 동기화한다. giveLoot 가 주인 스레드(runOnOwner)로 보낸 뒤 여기서 돈다.
             */
            public void giveLoot(String tableName) {
                // /advancement grant 는 전역 스레드에서 award 를 부른다 — 인벤토리·소리·창은 region 소유 상태라 주인 스레드로 보낸다
                p.runOnOwner(() -> giveLootOnOwner(tableName));
            }

            private void giveLootOnOwner(String tableName) {
                var level = p.currentLevel;
                boolean any = false;
                for (ItemStack st : giftLoot(lootWorld, tableName, lootEntity(p), p.x(), p.y(), p.z())) {
                    ItemStack left = p.inventory().add(st, false, org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(st),
                            org.domi.furnace.server.item.ItemTools.damage(st) > 0);
                    if (left.isEmpty()) {
                        if (level != null) {
                            var r = p.random();
                            level.playSound(null, p.x(), p.y(), p.z(), "minecraft:entity.item.pickup", "players", 0.2F,
                                    ((r.nextFloat() - r.nextFloat()) * 0.7F + 1.0F) * 2.0F);
                        }
                        any = true;
                    } else {
                        final ItemStack rest = left;
                        world.runAt(p.x(), p.z(), region -> {
                            var ie = region.playerDrop(p, rest, false, false);
                            if (ie != null) {
                                ie.setNoPickUpDelay();
                                ie.setTarget(p.uuid());
                            }
                        });
                    }
                }
                if (any) {
                    try (var menuHeld = p.menuLock().hold()) { p.containerMenu().broadcastChanges(); }
                }
            }

            public void broadcast(Text message) { broadcastSystemMessage(message, false); }

            public boolean criterionGranted(String advancement, String criterion) { return gameEvents().playerCriterionGrant(p, advancement, criterion); }

            public Text advancementDone(String advancement, Text message) { return gameEvents().playerAdvancementDone(p, advancement, message); }

            public boolean announceAdvancements() { return rulesOf(p.dimension()).getBoolean("announceAdvancements"); }

            public Text displayName() { return p.displayName(); }

            public org.domi.furnace.server.loot.LootContext playerContext() {
                var loot = dataPacks.loot();
                var params = new org.domi.furnace.server.loot.LootParams()
                        .with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, lootEntity(p))
                        .with(org.domi.furnace.server.loot.LootParams.ORIGIN, new double[]{p.x(), p.y(), p.z()});
                return new org.domi.furnace.server.loot.LootContext(loot, lootWorld, params, lootWorld.random());
            }

            public org.domi.furnace.server.loot.LootRegistries registries() { return dataPacks.loot().registries(); }

            // 바닐라는 award 안에서 바로 실행한다. 함수 관리자는 전역 스레드 전용이라 region 스레드에서는 전역으로 넘긴다(다음 전역 틱 차이).
            public void runFunction(String function) {
                // 실행 주체(위치·회전)는 플레이어 소유 스레드인 여기서 만든다
                var source = org.domi.furnace.server.command.CommandSource.player(ServerCore.this, p).withSilent().withPermission(2);
                var id = org.domi.furnace.server.data.ResourceId.parse(function);
                Runnable run = () -> {
                    var fm = functions();
                    if (fm != null) fm.library().function(id).ifPresent(f -> fm.execute(f, source, org.domi.furnace.api.event.server.FunctionExecuteEvent.Trigger.ADVANCEMENT));
                };
                // 전역 스레드에서 부여했으면(/advancement grant 등) 바닐라처럼 award 안에서 바로, region 스레드면 다음 전역 틱에
                if (((org.domi.furnace.api.concurrent.ThreadOwner) scheduler().global()).isOwnerThread()) run.run();
                else scheduler().global().execute(run);
            }
        };
        var adv = new org.domi.furnace.server.advancement.PlayerAdvancements(world.worldDir(), p.uuid(), dp.advancements(), host);
        p.advancements(adv);
        return adv;
    }

    /** 위치 문맥(바닐라 ADVANCEMENT_LOCATION: origin = 블록 중심, this_entity, block_state, tool) — placed_block 등. */
    public org.domi.furnace.server.loot.LootContext locationContext(Player p, int x, int y, int z, String blockState,
                                                                     org.domi.furnace.server.loot.LootStack tool) {
        var loot = dataPacks.loot();
        var params = new org.domi.furnace.server.loot.LootParams()
                .with(org.domi.furnace.server.loot.LootParams.ORIGIN, new double[]{x + 0.5, y + 0.5, z + 0.5})
                .with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, lootEntity(p))
                .with(org.domi.furnace.server.loot.LootParams.BLOCK_STATE, org.domi.furnace.server.loot.LootBlockState.parse(blockState))
                .with(org.domi.furnace.server.loot.LootParams.TOOL, tool);
        return new org.domi.furnace.server.loot.LootContext(loot, lootWorld, params, lootWorld.random());
    }

    /**
     * 바닐라 RandomizableContainer.unpackLootTable — 열지 않은 전리품 상자를 채운다(region 스레드에서).
     * 표 이름을 먼저 지우고, 위치는 상자 중심, 연 플레이어가 this_entity. {@code w} 는 상자가 있는 월드(탐험 지도·바이옴 조건이 그 월드를 본다).
     * Paper "replenishable lootables": 다시 채울 수 있는 용기는 {@link org.domi.furnace.server.loot.LootableData} 가 채울지·표를 남길지 정한다.
     */
    public void unpackLoot(World w, org.domi.furnace.server.block.entity.ContainerBlockEntity chest, Player opener) {
        unpackLoot(w, chest, opener, false);
    }

    /** Paper unpackLootTable(player, forceClearLootTable): 셜커 상자를 플레이어가 부술 때 표를 반드시 지운다(아이템에 기록이 남지 않게). */
    public void unpackLoot(World w, org.domi.furnace.server.block.entity.ContainerBlockEntity chest, Player opener, boolean forceClear) {
        // 바닐라는 표를 찾지 못해도(LootTable.EMPTY) 표 이름을 지운다 — 데이터 팩이 없을 때도 같다(채우기만 건너뜀)
        if (chest.lootTable == null) return;
        String table = chest.lootTable;
        var cfg = org.domi.furnace.server.config.LootableSettings.current();
        var data = chest.lootableData();
        java.util.UUID who = opener == null ? null : opener.uuid();
        var pos = new org.domi.furnace.server.block.Pos(chest.pos().x(), chest.pos().y(), chest.pos().z());
        if (data != null && !data.shouldReplenish(true, cfg, who, canLoot -> replenishEvent(w, opener, pos, null, canLoot))) {
            if (forceClear) chest.lootTable = null;
            return;
        }
        generatedLoot(opener, table);
        if (forceClear || data == null || data.shouldClearLootTable(cfg, who, () -> chest.lootSeed = 0L)) chest.lootTable = null;
        // 씨앗은 지운 뒤에 읽는다(Paper: reset-seed-on-fill 이면 0 = 무작위)
        fillLoot(w, chest.items, table, chest.lootSeed, new double[]{chest.pos().x() + 0.5, chest.pos().y() + 0.5, chest.pos().z() + 0.5}, opener,
                pos, null);
    }

    /** 바닐라 ContainerEntity.unpackChestVehicleLootTable — 엔티티 용기의 전리품 표를 푼다(그 엔티티의 region 스레드에서). 위치는 엔티티 위치. */
    public void unpackLoot(World w, org.domi.furnace.server.entity.ContainerEntity entity, Player opener) {
        String table = entity.lootTable();
        var cfg = org.domi.furnace.server.config.LootableSettings.current();
        java.util.UUID who = opener == null ? null : opener.uuid();
        // Paper: 표가 없으면 shouldReplenish 가 거짓. 데이터 팩이 없어도 표 이름은 지운다(바닐라 EMPTY 표와 같음, 채우기만 건너뜀)
        if (!entity.lootableData().shouldReplenish(table != null, cfg, who,
                canLoot -> replenishEvent(w, opener, null, entity.asEntity(), canLoot))) return;
        generatedLoot(opener, table);
        if (entity.lootableData().shouldClearLootTable(cfg, who, () -> entity.setLootTableSeed(0L))) entity.setLootTable(null);
        var e = entity.asEntity();
        fillLoot(w, entity.chestVehicleItems(), table, entity.lootTableSeed(), new double[]{e.x(), e.y(), e.z()}, opener, null, e);
    }

    /** Paper LootableInventoryReplenishEvent: 다시 채우기 직전, 털 수 없으면 취소된 채로 시작. 플러그인 호스트가 없으면 그 값 그대로. */
    private boolean replenishEvent(World w, Player opener, org.domi.furnace.server.block.Pos block, org.domi.furnace.server.entity.Entity entity, boolean canLoot) {
        if (pluginHost == null || opener == null) return canLoot;
        return gameEvents().lootableReplenish(w.dimension(), pluginHost.player(opener), block, entity == null ? null : org.domi.furnace.server.plugin.EntityHandle.of(pluginHost, entity), canLoot);
    }

    /** 바닐라 unpackLootTable: 플레이어가 열어 전리품이 풀리면 전리품을 만들기 전에 player_generates_container_loot. */
    private static void generatedLoot(Player opener, String table) {
        if (opener == null) return;
        String id = table.indexOf(':') < 0 ? "minecraft:" + table : table;
        opener.triggerAdvancement(a -> a.triggerContainerLoot(id));
    }

    /** LootTable.fill(container, params, seed): 빈 칸에 전리품을 흩어 넣는다. 데이터 팩이 없으면 아무것도. */
    private void fillLoot(World w, ItemStack[] items, String tableName, long seed, double[] origin, Player opener,
                          org.domi.furnace.server.block.Pos containerBlock, org.domi.furnace.server.entity.Entity containerEntity) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return;
        var loot = dp.loot();
        var table = loot.table(tableName);
        var slots = new org.domi.furnace.server.loot.LootStack[items.length];
        var occupied = new org.domi.furnace.server.loot.LootStack("minecraft:stone", 1);
        for (int i = 0; i < slots.length; i++) if (items[i] != null && !items[i].isEmpty()) slots[i] = occupied;
        var params = new org.domi.furnace.server.loot.LootParams().with(org.domi.furnace.server.loot.LootParams.ORIGIN, origin);
        if (opener != null) {
            params.with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, () -> "minecraft:player");
            params.luck(lootEntity(opener).luck());   // 바닐라 unpackLootTable: withLuck(player.getLuck())
        }
        float luck = opener == null ? 0f : lootEntity(opener).luck();
        // Paper LootTable.fill → LootGenerateEvent(plugin=false): 표를 굴린 뒤, 칸에 나누기 전
        table.fill(slots, loot, lootWorldOf(w), params, seed, rolled -> gameEvents().lootGenerate(w.dimension(), tableName.indexOf(':') < 0 ? "minecraft:" + tableName : tableName,
                opener == null ? null : pluginHost.player(opener), null, containerBlock,
                containerEntity == null ? null : org.domi.furnace.server.plugin.EntityHandle.of(pluginHost, containerEntity), null, origin, luck, rolled, false));
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null && slots[i] != occupied) items[i] = dp.network().toItemStack(slots[i]);
        }
    }

    /** 지금 레시피 매니저(데이터 팩 없이 뜬 서버면 null). */
    public org.domi.furnace.server.recipe.RecipeManager recipes() {
        var dp = dataPacks;
        return dp == null ? null : dp.recipes();
    }

    /** 플러그인 호스트(Furnace API 파사드·이벤트 버스·플러그인 관리자). */
    public org.domi.furnace.server.plugin.PluginHost plugins() { return pluginHost; }

    /** 서버 게임 코드가 플러그인 이벤트를 부르는 입구(ConnectionHandler 등). */
    public org.domi.furnace.server.plugin.GameEvents gameEvents() { return pluginHost.gameEvents(); }

    /** 플러그인 호스트가 아직 없을 때(시작 중)는 아무 이벤트도 부르지 않는 걸이. */
    private org.domi.furnace.server.plugin.GameEvents gameEventsOrNone() { return pluginHost == null ? org.domi.furnace.server.plugin.GameEvents.NONE : pluginHost.gameEvents(); }

    /** 이벤트 버스(구독자가 없으면 이벤트 객체를 만들지 않도록 hasSubscribers 로 먼저 묻는다). */
    public org.domi.furnace.server.plugin.EventBusImpl events() { return pluginHost.eventsImpl(); }

    /** 프로필 조회 둘레의 플러그인 이벤트. */
    public org.domi.furnace.server.plugin.ProfileEvents profileEvents() {
        return new org.domi.furnace.server.plugin.ProfileEvents(events(), pluginHost.loginEventExecutor());
    }

    /** 워치독용 전역 틱 박동(마지막 scheduledTick 시작 시각)과 그 스레드. */
    /** 0 = 첫 전역 틱 전(기동 중). 워치독은 첫 틱 전에는 멈춘 것으로 보지 않는다. */
    private volatile long globalBeat;
    private volatile Thread globalTickThread;

    /** 전역 틱(scheduledTick) 소요 시간 분포 — /furnace 관측용. */
    private final org.domi.furnace.server.sched.TickTimeRing globalTickRing = new org.domi.furnace.server.sched.TickTimeRing(512);

    /** F3 틱 시간 그래프 구독(OP 전용) — 전역 박동이 끝날 때마다 표본을 보낸다. */
    private final org.domi.furnace.server.net.DebugSampleSubscribers debugSamples =
            new org.domi.furnace.server.net.DebugSampleSubscribers(p -> lists().isOp(profileOf(p)));

    public org.domi.furnace.server.net.DebugSampleSubscribers debugSamples() { return debugSamples; }

    public org.domi.furnace.server.sched.TickTimeRing.Stats globalTickTimes() { return globalTickRing.stats(); }

    /** 최근 전역 박동 n 개의 소요(ns)를 박동 번호 % n 자리에 담은 사본(JMX tickTimes). */
    public long[] recentGlobalTickTimes(int n) { return globalTickRing.recentByTickNumber(n); }

    /** 지금까지 기록한 전역 박동 수. */
    public long globalTickCount() { return globalTickRing.count(); }

    /** 지금까지 기록한 전역 박동 소요의 합(ns). */
    public long globalTickTotalNanos() { return globalTickRing.totalNanos(); }

    private volatile org.domi.furnace.server.profiling.PerfRecorder perf;

    /** /perf 가 쓰는 성능 표본 기록기(처음 쓸 때 만든다). */
    public org.domi.furnace.server.profiling.PerfRecorder perfRecorder() {
        var p = perf;
        if (p == null) {
            synchronized (this) {
                if (perf == null) perf = new org.domi.furnace.server.profiling.PerfRecorder(new PerfSource(), java.nio.file.Path.of("."));
                p = perf;
            }
        }
        return p;
    }

    private final class PerfSource implements org.domi.furnace.server.profiling.PerfRecorder.Source {
        public long globalTicks() { return globalTickRing.count(); }
        public long globalTickNanos() { return globalTickRing.totalNanos(); }
        public java.util.List<org.domi.furnace.server.profiling.PerfRecorder.DimTicks> dimensions() {
            java.util.List<org.domi.furnace.server.profiling.PerfRecorder.DimTicks> out = new java.util.ArrayList<>();
            for (World w : worlds()) {
                var rz = w.regionizer();
                if (rz == null) continue;
                var tw = rz.tickWindows();
                out.add(new org.domi.furnace.server.profiling.PerfRecorder.DimTicks(rz.dimension(), tw.totalTicks(), tw.totalNanos()));
            }
            return out;
        }
        public int players() { return ServerCore.this.players().size(); }
        public String levelName() { return settings().get().levelName; }
    }

    /** 전역 틱 시작 시각(/tps — 15분 × 20회를 덮는 2^15 칸)과 시간 창별 소요 시간(/mspt). 전역 스레드만 쓴다. */
    private final org.domi.furnace.server.sched.TickStartRing globalTickStarts = new org.domi.furnace.server.sched.TickStartRing(1 << 15);
    private final org.domi.furnace.server.sched.TickWindows globalTickWindows = new org.domi.furnace.server.sched.TickWindows();

    public org.domi.furnace.server.sched.TickStartRing globalTickStarts() { return globalTickStarts; }

    public org.domi.furnace.server.sched.TickWindows globalTickWindows() { return globalTickWindows; }

    /** 활성 region(플레이어가 있는 region) 평균 TPS 의 1초 표본 기록 — getTPS 의 1분·5분·15분 값. 전역 스레드가 쓴다. */
    private final org.domi.furnace.server.sched.ActiveTpsHistory activeTpsHistory = new org.domi.furnace.server.sched.ActiveTpsHistory();

    /** 표본 창(1초)과 /tps·getTPS 의 5초 창, 잴 수 있으려면 필요한 기록 길이. */
    static final long TPS_SAMPLE_WINDOW = 1_000_000_000L, TPS_LIVE_WINDOW = 5_000_000_000L, TPS_MIN_HISTORY = 1_000_000_000L;

    private org.domi.furnace.server.world.Regionizer.ActiveSummary activeSummary(long now, long window) {
        var sum = org.domi.furnace.server.world.Regionizer.ActiveSummary.NONE;
        for (World w : worlds()) {
            var rz = w.regionizer();
            if (rz != null) sum = sum.plus(rz.activeSummary(now, window, TPS_MIN_HISTORY));
        }
        return sum;
    }

    /** 1초마다(전역 스레드): 활성 region 평균(없으면 전역 박동)을 한 표본으로 적는다. */
    private void sampleActiveTps(long now) {
        if (!activeTpsHistory.due(now)) return;
        double v = activeSummary(now, TPS_SAMPLE_WINDOW).weightedAverage();
        if (Double.isNaN(v)) v = globalTickStarts.rate(now, TPS_SAMPLE_WINDOW, TPS_MIN_HISTORY);
        activeTpsHistory.record(now, v);
    }

    /** 서버 TPS(플러그인 API Furnace.tps() 와 /tps 의 바탕). 아무 스레드. 정의는 docs/api/tps.md. */
    public org.domi.furnace.api.world.ServerTps serverTps() {
        long now = System.nanoTime();
        var live = activeSummary(now, TPS_LIVE_WINDOW);
        double g5 = globalTickStarts.rate(now, 5L * SEC_NANOS, TPS_MIN_HISTORY);
        double a5 = live.weightedAverage();
        if (Double.isNaN(a5)) a5 = g5;
        return new org.domi.furnace.api.world.ServerTps(a5,
                activeAvgOrGlobal(now, 60L * SEC_NANOS), activeAvgOrGlobal(now, 300L * SEC_NANOS), activeAvgOrGlobal(now, 900L * SEC_NANOS),
                live.activeRegions(), live.activePlayers(), live.slowestActive(), live.slowestAny(),
                g5, globalTickStarts.rate(now, 60L * SEC_NANOS, TPS_MIN_HISTORY), globalTickStarts.rate(now, 300L * SEC_NANOS, TPS_MIN_HISTORY),
                globalTickStarts.rate(now, 900L * SEC_NANOS, TPS_MIN_HISTORY));
    }

    private static final long SEC_NANOS = 1_000_000_000L;

    private double activeAvgOrGlobal(long now, long window) {
        double v = activeTpsHistory.average(now, window);
        return Double.isNaN(v) ? globalTickStarts.rate(now, window, TPS_MIN_HISTORY) : v;
    }

    /** 전역 스레드 이름(관측용). */
    public String globalThreadName() {
        return scheduler.global() instanceof org.domi.furnace.server.sched.GlobalThread g ? g.ownerName() : "global";
    }

    /** 전역 스레드의 대기 작업 수(관측용). */
    public int globalQueueLength() {
        return scheduler.global() instanceof org.domi.furnace.server.sched.GlobalThread g ? g.queueLength() : 0;
    }

    /** 플러그인이 "아직 일하는 중"이라고 마지막으로 알린 시각(nanoTime). 0 이면 없음. */
    private volatile long tickProgressAt;

    /** 바닐라 {@code nextTickTime} 쓰기의 뜻: 감시자가 멈춘 시간을 이 시각부터 센다(바닐라처럼 서버 전체에 하나). 앞으로의 시각은 지금으로 본다. 아무 스레드. */
    public void tickProgress(long nanos) {
        long now = System.nanoTime();
        tickProgressAt = nanos - now > 0 ? now : nanos;
    }

    /** 켜져 있는 감시자(max-tick-time 이 꺼져 있으면 null). */
    private volatile ServerWatchdog watchdog;

    void watchdog(ServerWatchdog running) { watchdog = running; }

    /** 플러그인이 감시 한도를 바꾼다(0 이하면 감시를 끝낸다). 운영자가 꺼 둔 감시는 켜지 않는다. 아무 스레드. */
    public void watchdogLimit(long millis) {
        var w = watchdog;
        if (w != null) w.limit(millis);
    }

    /** 멈춘 시간에서 플러그인이 알린 시각 앞의 것을 뺀다. */
    private long sinceProgress(long stalled, long now) {
        long at = tickProgressAt;
        return at == 0 ? stalled : Math.min(stalled, now - at);
    }

    /** 워치독이 볼 곳들: 전역 틱 + 차원마다 region 틱. 잠금 없이 휘발성 값만 읽는다. */
    public List<ServerWatchdog.Probe> watchdogProbes() {
        List<ServerWatchdog.Probe> out = new ArrayList<>();
        out.add(new ServerWatchdog.Probe() {
            @Override public String name() { return "global tick"; }
            @Override public long stalledNanos(long now) { long b = globalBeat; return b == 0 ? 0 : now - b; }
            @Override public Thread thread() { return globalTickThread; }
        });
        for (World w : worlds()) {
            var rz = w.regionizer();
            if (rz == null) continue;
            out.add(new ServerWatchdog.Probe() {
                @Override public String name() { return "region tick " + rz.dimension(); }
                @Override public long stalledNanos(long now) { return rz.stalledNanos(now); }
                @Override public Thread thread() { return rz.longestRunningThread(System.nanoTime()); }
            });
        }
        return out;
    }

    /**
     * RCON 명령: IO 스레드가 부른다. 전역 스레드에서 실행하고(performPrefixedCommandAsync) 컨텍스트가 끝날 때까지 기다려 출력을 돌려준다.
     * 전역/region 스레드에서 부르면 데드락이므로 막는다(CommandFuture 가드).
     */
    /** RCON 명령 대기 한도. 지연 결과가 가장 긴 /save-all(10분 안전망)보다 길어야 응답이 저장 결과를 담는다(바닐라 RCON 은 끝까지 기다린다). */
    static final long RCON_COMMAND_WAIT_MINUTES = 11;

    public String runRconCommand(String command) throws Exception {
        var spawn = world.defaultSpawn();
        var sink = new org.domi.furnace.server.remote.RconConsole(() -> settings.get().broadcastRconToOps, spawn.x(), spawn.y(), spawn.z());
        var events = events();
        if (events.hasSubscribers(org.domi.furnace.api.event.server.RemoteServerCommandEvent.class)) {
            // Paper DedicatedServer.runCommand: RemoteServerCommandEvent → 취소면 빈 응답, 아니면 바뀐 명령을 실행
            var ev = events.call(new org.domi.furnace.api.event.server.RemoteServerCommandEvent(pluginHost.rconSender(sink::sendSystemMessage), command));
            if (ev.isCancelled()) return "";
            command = ev.command();
        }
        commands.performPrefixedCommandAsync(org.domi.furnace.server.command.CommandSource.rcon(this, sink), command)
                .get(RCON_COMMAND_WAIT_MINUTES, java.util.concurrent.TimeUnit.MINUTES);
        return sink.takeOutput();
    }

    /** 콘솔 명령(ServerCommandEvent → 실행). */
    public void runConsoleCommand(String command) {
        var events = events();
        if (events.hasSubscribers(org.domi.furnace.api.event.server.ServerCommandEvent.class)) {
            var ev = events.call(new org.domi.furnace.api.event.server.ServerCommandEvent(pluginHost.console(), command));
            if (ev.isCancelled()) return;
            command = ev.command();
        }
        // 플러그인이 콘솔 입력을 가로챘다(Bukkit 콘솔 Conversation) — CraftServer.dispatchServerCommand 처럼 ServerCommandEvent 뒤, 명령 실행 대신
        java.util.function.Consumer<String> capture = consoleInputHandler;
        if (capture != null) {
            capture.accept(command);
            return;
        }
        commands.performPrefixedCommand(org.domi.furnace.server.command.CommandSource.console(this), command);
    }

    /** 플러그인이 가로챈 콘솔 입력 처리기(API Furnace.consoleInputHandler). 전역 스레드에서 부른다. */
    private volatile java.util.function.Consumer<String> consoleInputHandler;

    public void consoleInputHandler(java.util.function.Consumer<String> handler) { this.consoleInputHandler = handler; }

    public ServerPropertiesFile settings() { return settings; }

    private volatile org.domi.furnace.server.net.ServerLoginContext login;
    private volatile Boolean enforceWhitelistOverride;

    /** 플러그인이 접속 통로에 끼어들 때만 거는 걸개(없으면 null). */
    private volatile org.domi.furnace.server.net.ChannelHooks channelHooks;

    /** 설정 단계에 붙들어 둔 접속(UUID → 다시 월드로 보내기). 아무 스레드. */
    private final java.util.concurrent.ConcurrentHashMap<java.util.UUID, Runnable> heldConnections = new java.util.concurrent.ConcurrentHashMap<>();

    public java.util.concurrent.ConcurrentHashMap<java.util.UUID, Runnable> heldConnections() { return heldConnections; }

    public void channelHooks(org.domi.furnace.server.net.ChannelHooks hooks) { this.channelHooks = hooks; }

    public org.domi.furnace.server.net.ChannelHooks channelHooks() { return channelHooks; }

    /** 플러그인이 만든 채널을 접속으로 받는 자리(네트워크 서버가 켜질 때 건다). */
    private volatile java.util.function.BiConsumer<io.netty.channel.Channel, java.util.function.Supplier<java.net.SocketAddress>> channelAcceptor;

    public void channelAcceptor(java.util.function.BiConsumer<io.netty.channel.Channel, java.util.function.Supplier<java.net.SocketAddress>> acceptor) {
        this.channelAcceptor = acceptor;
    }

    public java.util.function.BiConsumer<io.netty.channel.Channel, java.util.function.Supplier<java.net.SocketAddress>> channelAcceptor() { return channelAcceptor; }

    /** 접속 처리가 쓰는 로그인 맥락(MOTD·최대 인원·아이콘의 살아 있는 값을 가진다). 로그인 맥락이 {@code core(...)} 로 스스로 붙인다. */
    public void attachLogin(org.domi.furnace.server.net.ServerLoginContext login) { this.login = login; }

    /** 접속자에게 보내는 서버 자원 팩(플러그인이 바꿨으면 그 값, 아니면 server.properties). 없으면 null. */
    public org.domi.furnace.server.config.ServerProperties.ResourcePackInfo serverResourcePack() {
        var l = login;
        return l != null ? l.resourcePack() : settings().get().serverResourcePackInfo.orElse(null);
    }

    /** 서버 자원 팩 바꾸기 — 이후 접속하는 사람부터 받는다(null 이면 없앰). */
    public void setServerResourcePack(org.domi.furnace.server.config.ServerProperties.ResourcePackInfo info) {
        var l = login;
        if (l != null) l.resourcePack(info);
    }

    /** MOTD 원문 — 플러그인이 바꿨으면 그 값, 아니면 server.properties. */
    public String motdRaw() {
        var l = login;
        return l != null ? l.motd() : settings().get().motd;
    }

    public void motdRaw(String raw) {
        var l = login;
        if (l == null) throw new IllegalStateException("the network is not up yet");
        l.motd(raw);
    }

    /** 접속 가능 인원 — 플러그인이 바꿨으면 그 값, 아니면 server.properties. */
    public int maxPlayers() {
        var l = login;
        return l != null ? l.maxPlayers() : settings().get().maxPlayers;
    }

    public void maxPlayers(int max) {
        var l = login;
        if (l == null) throw new IllegalStateException("the network is not up yet");
        l.maxPlayers(max);
    }

    /** 서버 아이콘 data URI(server-icon.png, 없으면 null). */
    public String faviconDataUri() {
        var l = login;
        return l == null ? null : l.favicon();
    }

    /** enforce-whitelist — 플러그인이 바꿨으면 그 값, 아니면 server.properties(바닐라 DedicatedServer.isEnforceWhitelist). */
    public boolean enforceWhitelist() {
        Boolean o = enforceWhitelistOverride;
        return o != null ? o : settings().get().enforceWhitelist;
    }

    public void enforceWhitelist(boolean value) { this.enforceWhitelistOverride = value; }

    private volatile Boolean allowFlightOverride;
    private volatile Boolean onlineModeOverride;
    private volatile Boolean pvpSettingOverride;

    /** 바닐라 MinecraftServer.isPvpAllowed: 플러그인이 바꿨으면 그 값, 아니면 server.properties. 월드의 PVP 는 월드마다 따로라 이 값을 바꿔도 그대로다(Paper 와 같음). */
    public boolean pvpSetting() {
        Boolean o = pvpSettingOverride;
        return o != null ? o : settings().get().pvp;
    }

    /** null 이면 server.properties 값으로 되돌린다. */
    public void pvpSetting(Boolean value) { this.pvpSettingOverride = value; }

    /** allow-flight — 플러그인이 바꿨으면 그 값, 아니면 server.properties(바닐라 MinecraftServer.isFlightAllowed). 다음 틱의 날기 검사부터 쓰인다. */
    public boolean allowFlight() {
        Boolean o = allowFlightOverride;
        return o != null ? o : settings().get().allowFlight;
    }

    /** null 이면 server.properties 값으로 되돌린다(/reload config — Paper 도 다시 읽은 값을 넣는다). */
    public void allowFlight(Boolean value) { this.allowFlightOverride = value; }

    /** online-mode — 플러그인이 바꿨으면 그 값, 아니면 server.properties(바닐라 MinecraftServer.usesAuthentication). server.properties 가 없는 시험 서버는 오프라인. */
    public boolean onlineMode() {
        Boolean o = onlineModeOverride;
        return o != null ? o : settings != null && settings.get().onlineMode;
    }

    /** 바꾼 뒤 시작하는 로그인부터 정품 확인을 하거나 하지 않는다. */
    public void onlineMode(boolean value) {
        requireLogin().onlineMode(value);
        this.onlineModeOverride = value;
    }

    /** 접속 처리가 쓰는 로그인 맥락. 네트워크가 뜨기 전이면 예외. */
    public org.domi.furnace.server.net.ServerLoginContext requireLogin() {
        var l = login;
        if (l == null) throw new IllegalStateException("the network is not up yet");
        return l;
    }

    public PlayerLists lists() { return lists; }

    private volatile java.util.List<org.domi.furnace.api.net.ServerLinks.Link> serverLinks;

    /**
     * 서버 링크 목록(바닐라 DedicatedServer.serverLinks). 처음에는 bug-report-link 가 유효한 URI 일 때만 report_bug 하나이고
     * (파싱 실패는 경고 뒤 빈 목록), 플러그인이 {@link #serverLinks(java.util.List)} 로 바꾼다.
     */
    public java.util.List<org.domi.furnace.api.net.ServerLinks.Link> serverLinks() {
        var l = serverLinks;
        if (l != null) return l;
        synchronized (this) {
            if (serverLinks == null) serverLinks = initialServerLinks();
            return serverLinks;
        }
    }

    public void serverLinks(java.util.List<org.domi.furnace.api.net.ServerLinks.Link> links) { this.serverLinks = java.util.List.copyOf(links); }

    private java.util.List<org.domi.furnace.api.net.ServerLinks.Link> initialServerLinks() {
        String link = settings().get().bugReportLink;
        if (link == null || link.isEmpty()) return java.util.List.of();
        try {
            return java.util.List.of(org.domi.furnace.api.net.ServerLinks.Link.known(
                    org.domi.furnace.api.net.ServerLinks.KnownType.REPORT_BUG, new java.net.URI(link)));
        } catch (Exception e) {
            log.warn("Failed to parse bug link {}", link, e);
            return java.util.List.of();
        }
    }

    public GameProfileCache profileCache() { return profileCache; }

    public World world() { return world; }

    public LevelData levelData() { return levelData; }

    public FurnaceScheduler scheduler() { return scheduler; }

    public Commands commands() { return commands; }

    /** MinecraftServer.isCommandBlockEnabled: server.properties enable-command-block. */
    public boolean commandBlockEnabled() { return settings.get().enableCommandBlock; }

    /**
     * 명령 블록·명령 블록 수레 명령 실행(BaseCommandBlock.performCommand 의 서버 쪽): 권한 2 소스로 전역 스레드의 명령 큐에서 돌리고,
     * 컨텍스트가 모두 끝나면(지연 결과 포함) 성공 콜백 횟수로 done 을 부른다. done 은 전역 스레드(또는 종료 중이면 호출 스레드)에서 불린다.
     */
    public void runBlockCommand(World w, org.domi.furnace.server.block.BlockCommandSink sink, String command, java.util.function.IntConsumer done) {
        java.util.concurrent.atomic.AtomicInteger success = new java.util.concurrent.atomic.AtomicInteger();
        var source = org.domi.furnace.server.command.CommandSource.block(this, w, sink).withCallback(
                org.domi.furnace.server.command.exec.ResultCallback.sync((ok, r) -> { if (ok) success.incrementAndGet(); }));
        commands().performPrefixedCommandAsync(source, command).whenComplete((r, ex) -> {
            if (ex != null) log.error(Lang.t("core.cmdblock-failed", command), ex);
            done.accept(success.get());
        });
    }

    public org.domi.furnace.server.chat.ServicesKeys servicesKeys() { return servicesKeys; }

    private volatile org.domi.furnace.server.net.auth.SessionService sessionService;

    /** 프로필 조회용 세션 서버 클라이언트(플러그인 API 의 fetchProfile 등) — 처음 쓸 때 만든다(HTTP 클라이언트가 스레드를 띄우므로). */
    public org.domi.furnace.server.net.auth.SessionService sessionService() {
        var s = sessionService;
        if (s == null) {
            synchronized (this) {
                s = sessionService;
                if (s == null) sessionService = s = new org.domi.furnace.server.net.auth.SessionService();
            }
        }
        return s;
    }

    /** 주 오버월드의 게임 규칙(바닐라 MinecraftServer.getGameRules). 월드마다의 규칙은 {@link World#gameRules()}. */
    public org.domi.furnace.server.world.GameRules gameRules() { return gameRules; }

    /** 그 차원 월드의 게임 규칙(모르는 차원은 주 오버월드 것). */
    public org.domi.furnace.server.world.GameRules rulesOf(String dimension) { return rulesOf(dimension == null ? null : world(dimension)); }

    /** 그 월드의 게임 규칙(서버에 아직 안 붙은 월드는 주 오버월드 것). */
    public org.domi.furnace.server.world.GameRules rulesOf(World w) {
        var r = w == null ? null : w.gameRules();
        return r != null ? r : gameRules;
    }

    /** 그 차원 월드의 시계(모르는 차원은 주 오버월드 것). */
    public org.domi.furnace.server.world.WorldClock clockOf(String dimension) {
        World w = dimension == null ? null : world(dimension);
        return w == null ? clock : w.clock();
    }

    /** 이 시계·이 규칙을 쓰는 월드에 있는 접속자들. */
    private void forPlayers(java.util.function.Predicate<World> where, java.util.function.Consumer<Player> c) {
        for (Player p : players()) {
            World w = world(p.dimension());
            if (where.test(w == null ? world : w)) c.accept(p);
        }
    }

    /** 시각이 바뀐 직후 그 시계를 쓰는 월드의 접속자에게 알린다(Paper CraftWorld#setFullTime: 그 월드 접속자). */
    public void sendTime(World w) {
        var pkt = w.clock().timePacket(rulesOf(w));
        forPlayers(o -> o.clock() == w.clock(), p -> { if (!p.isDisconnected()) p.send(pkt); });
    }

    /**
     * 플러그인이 월드 하나의 규칙을 바꾼다(Paper CraftWorld#setGameRule). 네더·엔드가 주 오버월드와 함께 쓰던 규칙은 여기서 갈라진다.
     */
    public void setGameRule(World w, String name, int value) {
        var rules = rulesOf(w);
        if (name.equals("doDaylightCycle") && rules.raw(name) != value) separateClock(w);   // 한쪽만 시간이 흐르므로 시계도 갈라진다
        rules.setOnly(name, value);
    }

    /** 모든 월드의 규칙을 한 값으로(Furnace API GameRuleRegistry.set). */
    public void setGameRuleEverywhere(String name, int value) {
        gameRules.set(name, value);
        for (World w : worlds()) if (w != world && w.gameRules() != null) w.gameRules().rejoin(name, value);
    }

    /**
     * 플러그인이 월드 하나의 시간·날씨를 바꾸기 직전: 함께 쓰던 시계를 가른다. 네더·엔드를 바꾸면 그 월드가, 주 오버월드를 바꾸면 아직 따르던
     * 네더·엔드가 지금 시각 그대로 자기 시계를 갖는다(Paper 는 세 차원의 level.dat 이 따로다).
     */
    public void separateClock(World w) {
        if (w == world) {
            for (World o : worlds()) if (o != world) separateClock(o);
            return;
        }
        synchronized (separateLock) {
            if (!w.hasOwnClock()) w.ownClock(w.clock().split(w.dimension()));
        }
    }

    private final Object separateLock = new Object();
    /** 비·천둥·시각 바뀜 이벤트(월드마다의 시계가 함께 쓴다). */
    private final org.domi.furnace.server.world.WorldClock.Hooks clockHooks = new org.domi.furnace.server.world.WorldClock.Hooks() {
        @Override public boolean rain(String dimension, boolean to, int cause) { return gameEventsOrNone().weatherChange(dimension, to, cause); }
        @Override public boolean thunder(String dimension, boolean to, int cause) { return gameEventsOrNone().thunderChange(dimension, to, cause); }
        @Override public java.util.OptionalLong timeSkip(String dimension, int reason, long amount) { return gameEventsOrNone().timeSkip(dimension, reason, amount); }
    };

    /** 주 오버월드의 시계(예약 함수도 이 시각으로 돈다). 월드마다의 시계는 {@link World#clock()}. */
    public org.domi.furnace.server.world.WorldClock clock() { return clock; }

    public org.domi.furnace.server.world.WorldBorder border() { return border; }

    /** 보더 {minX, minZ, maxX, maxZ}(블록 레벨 서비스 꼴). */
    private static double[] bounds(org.domi.furnace.server.world.WorldBorder b) {
        return b.bounds();
    }

    /** 그 월드에서 명령이 바꾸고 접속자에게 보내는 보더(바닐라 level.getWorldBorder()). 월드가 없으면 오버월드 것. */
    public org.domi.furnace.server.world.WorldBorder commandBorder(World w) { return w != null ? w.border() : border; }

    /** 그 차원의 보더(바닐라 level.getWorldBorder()). 띄우지 않은 차원이면 오버월드 것. */
    public org.domi.furnace.server.world.WorldBorder borderOf(String dimension) {
        World w = dimension == null ? null : world(dimension);
        return w != null ? w.border() : border;
    }

    /** /tick 이 바꾸는 서버 틱 상태(모든 차원이 같은 객체를 본다). */
    public org.domi.furnace.server.world.TickState tickState() { return world.tickState(); }

    // ------------------------------------------------------------------ /debug start·stop 의 틱 프로파일(바닐라 MinecraftServer.tickCount·profiler 상태)

    /** 바닐라 tickCount 에 해당하는 서버 틱 번호. 전역 스레드(전역 틱 반복)만 늘린다. */
    private volatile long serverTickCount;
    /** /debug start 가 요청했고 다음 틱 머리에서 시작을 기다리는 중. */
    private volatile boolean tickProfileRequested;
    /** 진행 중인 틱 프로파일 {시작 nanoTime, 시작 틱 번호}. 없으면 null. */
    private volatile long[] tickProfile;

    /** 바닐라 isRecordingMetrics 의 "요청됨 또는 진행 중". */
    public boolean isTickProfiling() { return tickProfileRequested || tickProfile != null; }

    /** /debug start: 다음 틱 머리에서 시작하게 요청한다(바닐라 startTickMetric). */
    public void requestTickProfile() { tickProfileRequested = true; }

    /**
     * /debug stop: 진행 중이던 프로파일을 끝내고 {걸린 시간 nanos, 센 틱 수}를 돌려준다. 시작 틱 전에 멈추면 {0, 0}이고 요청은 그대로 남는다
     * (바닐라 stopRecordingMetrics 가 아직 시작 안 한 요청을 지우지 않는 것과 같다).
     */
    public long[] stopTickProfile() {
        long[] p = tickProfile;
        if (p == null) return new long[] {0L, 0L};
        tickProfile = null;
        return new long[] {System.nanoTime() - p[0], serverTickCount - p[1]};
    }

    /** 서버 틱 번호(바닐라 tickCount — 틱 머리에서 오른다). 아무 스레드. */
    public long serverTickCount() { return serverTickCount; }

    /** 틱 하나의 머리: 요청이 있으면 프로파일을 시작하고(틱 번호를 올리기 전) 서버 틱 번호를 올린다. */
    private void beginServerTick() {
        if (tickProfileRequested) {
            tickProfileRequested = false;
            tickProfile = new long[] {System.nanoTime(), serverTickCount};
        }
        serverTickCount++;
    }

    private float globalTickCredit;

    /**
     * 전역 틱 반복(50ms 마다)이 부르는 진입점. /tick rate 는 한 번에 rate/20 틱씩 낸다(20 미만이면 몇 번 걸러서), /tick freeze 중에는
     * 시간·날씨·보더를 멈추고 /tick step 으로 요청한 만큼만 낸다.
     */
    private long prevTickStart;   // 전역 스레드만(debug_sample 의 틱 간격)

    /** 전역 박동의 다음 마감(바닐라 nextTickTimeNanos, System.nanoTime 기준) — 박동이 없으면(시험) 0. */
    private volatile java.util.function.LongSupplier tickDeadline = () -> 0L;

    public void tickDeadline(java.util.function.LongSupplier s) {
        this.tickDeadline = s;
        org.domi.furnace.server.world.CommandDrainGate.tickDeadline(s);
    }

    /** 바닐라 MinecraftServer.nextTickTimeNanos: 다음 서버 틱 마감(nanoTime). 아무 스레드. */
    public long nextTickNanos() { return tickDeadline.getAsLong(); }

    /** Paper MinecraftServer.lastTick: 마지막 서버 틱이 시작한 시각(nanoTime, 아직 없으면 0). 아무 스레드. */
    public long lastTickStartNanos() { return globalBeat; }

    /** 바닐라 MinecraftServer.serverThread: 서버 틱(전역 틱)을 도는 스레드 — 첫 틱 전이면 전역 스레드(운영 서버는 그 스레드가 틱을 돈다). */
    public Thread serverThread() {
        Thread t = globalTickThread;
        if (t != null) return t;
        return scheduler.global() instanceof org.domi.furnace.server.sched.GlobalThread g ? g.thread() : null;
    }

    private final java.util.List<Runnable> globalTickTasks = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** 전역 틱마다 부를 일(호환 계층의 설정 값 맞추기). */
    public void onGlobalTick(Runnable task) { globalTickTasks.add(task); }

    public void scheduledTick() {
        long t0 = System.nanoTime();
        globalBeat = t0;   // 워치독이 보는 전역 틱 박동
        globalTickThread = Thread.currentThread();
        globalTickStarts.record(t0);
        int tickNo = (int) globalTickRing.count() + 1;
        try {
            sampleActiveTps(t0);
            if (events().hasSubscribers(org.domi.furnace.api.event.server.ServerTickStartEvent.class)) events().call(new org.domi.furnace.api.event.server.ServerTickStartEvent(tickNo));
            for (Runnable task : globalTickTasks) {
                try { task.run(); } catch (RuntimeException e) { log.debug("전역 틱 작업 오류", e); }
            }
            scheduledTick0();
        } finally {
            long took = System.nanoTime() - t0;
            if (events().hasSubscribers(org.domi.furnace.api.event.server.ServerTickEndEvent.class)) {
                try { events().call(new org.domi.furnace.api.event.server.ServerTickEndEvent(tickNo, took / 1_000_000.0, 50_000_000L - took)); }
                catch (RuntimeException e) { log.debug("ServerTickEndEvent 처리기 오류", e); }
            }
            globalTickRing.record(took);
            globalTickWindows.record(t0, took);
            long full = prevTickStart == 0 ? 50_000_000L : t0 - prevTickStart;
            prevTickStart = t0;
            try { debugSamples.tick(full, took); } catch (RuntimeException e) { log.debug("debug_sample 전송 실패", e); }
        }
    }

    // ------------------------------------------------------------------ 전역 틱 붙잡기(백업 기준점)·빈 서버 일시정지

    private final java.util.concurrent.atomic.AtomicInteger globalHolds = new java.util.concurrent.atomic.AtomicInteger();

    /** 전역 게임 틱(시간·날씨·함수)을 붙잡는다 / 놓는다. 붙잡힌 동안 전역 스레드는 작업만 돌린다. 횟수로 센다. */
    public void holdGlobalTicks(boolean on) {
        if (on) globalHolds.incrementAndGet();
        else if (globalHolds.decrementAndGet() < 0) globalHolds.set(0);
    }

    public boolean globalTicksHeld() { return globalHolds.get() > 0; }

    /** 전역 스레드가 지금 도는 틱을 끝내면 완료(붙잡은 뒤 부른다 — 그 뒤 전역 틱은 건너뛴다). */
    public java.util.concurrent.CompletableFuture<Void> quiesceGlobal() {
        return java.util.concurrent.CompletableFuture.runAsync(() -> { }, r -> scheduler.global().execute(r));
    }

    private volatile org.domi.furnace.server.maintenance.WorldBackup backup;

    /** 월드 백업(/furnace backup). 기동 전·시험은 null. */
    public org.domi.furnace.server.maintenance.WorldBackup backup() { return backup; }

    public void backup(org.domi.furnace.server.maintenance.WorldBackup b) { this.backup = b; }

    private volatile org.domi.furnace.server.world.Pregen pregen;

    /** 미리 생성(/furnace pregen, T-175). 처음 부를 때 만든다. */
    public org.domi.furnace.server.world.Pregen pregen() {
        var p = pregen;
        if (p != null) return p;
        synchronized (this) {
            if (pregen == null) pregen = new org.domi.furnace.server.world.Pregen();
            return pregen;
        }
    }

    /** 만들어 둔 미리 생성 관리자(없으면 null — 종료 때 새로 만들지 않는다). */
    public org.domi.furnace.server.world.Pregen pregenIfStarted() { return pregen; }

    private volatile org.domi.furnace.server.maintenance.IdlePause idlePause;

    /** 빈 서버 일시정지(furnace.properties idle-pause.*). null 이면 끔(server.properties pause-when-empty-seconds 도 여기로 온다). */
    public void idlePause(org.domi.furnace.server.maintenance.IdlePause p) { this.idlePause = p; }

    public org.domi.furnace.server.maintenance.IdlePause idlePause() { return idlePause; }

    /** 지금 빈 서버 일시정지 중인가. */
    public boolean pausedWhileEmpty() {
        var p = idlePause;
        return p != null && p.paused();
    }

    private void scheduledTick0() {
        commands.queue().tick();   // 명령 컨텍스트 경과 틱(정지 중에도 센다 — head-of-line 관측)
        var ts = tickState();
        // 이번 박동이 낼 서버 틱 수(/tick rate). sprint 중에는 박동이 아니라 sprint 틱마다 센다.
        int n = 0;
        if (!ts.sprinting()) {
            globalTickCredit += ts.rate() / org.domi.furnace.server.world.TickState.DEFAULT_RATE;
            n = Math.min((int) globalTickCredit, 1000);
            globalTickCredit -= (int) globalTickCredit;
        }
        // 바닐라 1.21.2+ MinecraftServer.tickServer 의 pause-when-empty: 비어 있는 동안 틱을 세다가 넘으면 틱을 멈춘다(연결 처리만)
        var pause = idlePause;
        if (pause != null && pause.onGlobalTick(world.onlinePlayers().isEmpty(), ts.sprinting())) {
            schedulerTicks(n);   // 플러그인·내부 지연 작업은 계속 센다(퇴장 저장·종료가 그 길)
            return;
        }
        if (globalTicksHeld()) {
            schedulerTicks(n);
            return;
        }
        if (ts.sprinting()) {
            tickSprint(ts);
            return;
        }
        if (ts.frozen()) {
            schedulerTicks(n);   // Paper: 정지 중에도 tickServer 와 스케줄러 heartbeat 는 rate 대로 돈다
            if (ts.takeGlobalStep()) {
                tick();
                if (ts.globalStepsLeft() == 0) broadcastTickStep(0);
            } else {
                beginServerTick();   // 바닐라는 정지 중에도 서버 틱 번호가 간다
                for (int i = 0; i < n; i++) tickEmptyTimes();   // 레벨 tick 은 정지 중에도 /tick rate 대로 불려 emptyTime 이 는다
            }
            return;
        }
        for (int i = 0; i < n; i++) {
            schedulerTicks(1);   // Paper: heartbeat 는 tickChildren 머리 — 월드 틱보다 먼저
            tick();
        }
    }

    /** 운영 서버(전역 스케줄러가 서버 틱으로 구동될 때): 스케줄러 틱 n 개를 낸다(A14-04). 시험처럼 대체 박동이 세는 경우는 아무것도 안 한다. */
    private void schedulerTicks(int n) {
        if (n > 0 && scheduler.global() instanceof org.domi.furnace.server.sched.GlobalThread g && g.serverDriven())
            for (int i = 0; i < n; i++) g.serverTick();
    }

    /** sprint 중 전역 틱 한 번 호출에 쓰는 최대 시간: 넘으면 돌려주고 다음 호출에서 잇는다(그 사이 전역 인박스·명령이 돈다). */
    private static final long SPRINT_BUDGET_NANOS = 40_000_000L;

    /**
     * /tick sprint 중 전역 틱(설계 docs/feature-parity/tick-sprint-design-2026-10-28.md): 남은 전역 sprint 틱을 기다림 없이 돌리고,
     * 전역 틱을 다 썼고 모든 차원의 모든 region 이 sprint 틱을 다 돌았으면 끝내고 보고한다.
     */
    private void tickSprint(org.domi.furnace.server.world.TickState ts) {
        long until = System.nanoTime() + SPRINT_BUDGET_NANOS;
        while (ts.sprinting() && ts.sprintGlobalLeft() > 0 && System.nanoTime() < until) {
            // lockstep: 모든 참여 region 이 마친 틱 수보다 앞서 시작하지 않는다(전역 진행 ≤ region 최솟값 + 1)
            int g = ts.sprintGeneration();
            long min = Long.MAX_VALUE;
            for (World w : worlds()) min = Math.min(min, w.regionizer().sprintMinDone(g));
            if (ts.sprintGlobalDone() > min) {
                java.util.concurrent.locks.LockSupport.parkNanos(50_000L);
                continue;
            }
            // 바닐라 checkShouldSprintThisTick: 남은 수를 틱 전에 줄인다(틱 안의 함수가 sprint 를 다시 걸면 N 이 그대로 남는다)
            ts.takeSprintGlobalTick();
            if (scheduler.global() instanceof org.domi.furnace.server.sched.GlobalThread gt) gt.serverTick();   // Paper: sprint 중 tickServer 마다 스케줄러 heartbeat
            tick();
        }
        if (!ts.sprinting() || ts.sprintGlobalLeft() > 0) return;
        int gen = ts.sprintGeneration();
        for (World w : worlds()) if (!w.regionizer().sprintDone(gen)) return;
        finishSprint();
    }

    /**
     * 바닐라 ServerTickRateManager.finishTickSprint: 보고(commands.tick.sprint.report — 초당 틱, 틱당 밀리초)를 서버 명령 소스로 알리고
     * 정지 상태를 되돌린다. sprint 중이 아니었으면 거짓. 시간은 바닐라의 틱 작업 시간 합 대신 시작부터 끝까지의 벽시계 시간이다.
     */
    public boolean finishSprint() {
        var ts = tickState();
        var r = ts.endSprint(System.nanoTime());
        if (r == null) return false;
        long ticks = r.ticks();
        double ms = Math.max(1.0, (double) r.elapsedNanos()) / 1_000_000.0;
        int tps = (int) (1000L * ticks / ms);
        String mspt = String.format(java.util.Locale.ROOT, "%.2f", ticks == 0L ? (double) ((float) ts.nanosPerTick() / 1_000_000.0F) : ms / ticks);
        org.domi.furnace.server.command.CommandSource.console(this)
                .sendSuccess(() -> org.domi.furnace.api.text.Text.translatable("commands.tick.sprint.report", tps, mspt), true);
        broadcastTickState();
        return true;
    }

    /** 바닐라 requestGameToSprint: 정지를 풀고 ticks 만큼 sprint. 이미 sprint 중이었으면 참. */
    public boolean startSprint(int ticks) {
        boolean was = tickState().startSprint(ticks, System.nanoTime());
        broadcastTickState();
        return was;
    }

    /** 바닐라 ServerTickRateManager.setTickRate(명령·플러그인 공통): 속도를 바꾸고 모든 region 의 틱 주기와 접속자에게 알린다. */
    public void setTickRate(float rate) {
        var ts = tickState();
        ts.setRate(rate);
        for (World w : worlds()) w.setTickNanos(ts.nanosPerTick());
        broadcastTickState();
    }

    /** 바닐라 ServerTickRateManager.setFrozen: 정지 전에 sprint 를 멈추고(보고 포함) 접속자에게 정지·남은 step 0 을 알린다. */
    public void setTickFrozen(boolean frozen) {
        if (frozen && tickState().sprinting()) finishSprint();
        tickState().setFrozen(frozen);
        broadcastTickState();
        broadcastTickStep(0);
    }

    /** 바닐라 stepGameIfPaused: 정지 중이 아니면 거짓. */
    public boolean stepTicks(int ticks) {
        var ts = tickState();
        if (!ts.frozen()) return false;
        ts.startStep(ticks);
        broadcastTickStep(ticks);
        return true;
    }

    /** 바닐라 stopStepping: 진행 중인 step 이 있었으면 참. */
    public boolean stopStepping() {
        if (!tickState().cancelSteps()) return false;
        broadcastTickStep(0);
        return true;
    }

    /** 모든 접속자에게 틱 속도·정지 상태(ClientboundTickingStatePacket)를 알린다. */
    public void broadcastTickState() {
        var ts = tickState();
        for (Player p : players()) {
            World w = world(p.dimension());   // 월드마다 속도가 다를 수 있다
            p.send(new org.domi.furnace.server.net.protocol.play.TickingState(w == null ? ts.rate() : w.effectiveTickRate(), ts.frozen()));
        }
    }

    /** 정지 중 남은 진행 틱 수(ClientboundTickingStepPacket). */
    public void broadcastTickStep(int steps) {
        var pkt = new org.domi.furnace.server.net.protocol.play.TickingStep(steps);
        for (Player p : players()) p.send(pkt);
    }

    /** 전역 틱(20TPS): 보더 보간 진행, 시간·날씨 진행과 주기적 시간 동기화. */
    public void tick() {
        beginServerTick();
        org.domi.furnace.server.world.CommandDrainGate.newGlobalTick();   // 명령 큐 즉시 처리 예산을 되살린다
        functions.tick();   // 바닐라 tickChildren: 함수(#tick, 리로드 뒤 #load)가 레벨 틱보다 먼저
        for (World w : worlds()) w.border().tick();   // 바닐라 ServerLevel.tick: 차원마다 자기 보더(보간이 끝나면 정적 크기로)
        // 시계마다 한 번: 주 오버월드(네더·엔드가 함께 쓴다)와 자기 시계를 가진 월드. 추가 월드가 없으면 바닐라처럼 시계 하나다.
        List<World> clocks = new java.util.ArrayList<>();
        for (World w : worlds()) if (w == world || w.hasOwnClock()) clocks.add(w);
        for (World w : clocks) if (w.dimensionType().hasSkyLight()) tickWeather(w);   // 바닐라 advanceWeatherCycle: 하늘빛 있는 차원만
        tickSleep();
        for (World w : worlds()) w.updateSkyBrightness(w.clock());   // 바닐라 ServerLevel.tick: updateSkyBrightness 는 날씨 진행·밤 건너뛰기 뒤, tickTime 앞
        // 바닐라 ServerLevel.tickTime: gameTime+1 → 예약된 함수 → dayTime+1. 예약 함수는 clock 락 밖에서 돈다.
        // 한계(가정): 명령 큐가 idle 이면 함수 본문이 여기서 동기로 끝나 바닐라 순서와 같다. 앞선 컨텍스트(#tick 함수, 다른 명령)가
        // region 왕복으로 기다리는 중이면 FIFO 뒤로 밀려 dayTime 증가 뒤나 다음 틱 이후에 돈다(context-notes 의도한 차이).
        long gameTimeNow = clock.advanceGameTime();
        scheduledEvents.tick(gameTimeNow, () -> !commands.queue().isClosed(), functions::runScheduled);
        for (World w : clocks) {
            var c = w.clock();
            if (w != world) c.advanceGameTime();
            var rules = rulesOf(w);
            // Paper MinecraftServer.tickChildren: 플레이어 시간(setPlayerTime)이 월드 시간과 다르면 그 플레이어에게는 자기 시간을 보낸다
            c.advanceDayTime(rules, packet -> forPlayers(o -> o.clock() == c, p -> {
                long mine = p.playerTime(c.dayTime());
                p.send(mine == c.dayTime() ? packet : new org.domi.furnace.server.net.protocol.play.SetTime(c.gameTime(), mine, rules.getBoolean("doDaylightCycle")));
            }));
        }
        // 바닐라 ServerLevel.tick: 시간 진행 뒤 청크 틱의 특수 스포너 — 차원에 하나뿐인 포위·상인은 여기서 게임 틱마다 한 번
        var spawners = world.dimensionSpawners();
        if (spawners != null) {
            try {
                spawners.tick();
            } catch (RuntimeException e) {
                log.error(Lang.t("core.raid-spawner-failed"), e);
            }
        }
        tickEmptyTimes();
    }

    /** 그 월드 시계의 날씨 한 틱과 알림. 세기 변화는 그 월드 접속자에게만, 비 시작·끝은 그 시계를 쓰는 월드의 접속자 모두에게. */
    private void tickWeather(World w) {
        var c = w.clock();
        // 플레이어 날씨(Paper setPlayerWeather)를 정한 플레이어는 월드 날씨 패킷 대신 자기 날씨만 받는다
        c.tickWeather(rulesOf(w),
                packet -> forPlayers(o -> o.clock() == c, p -> { if (p.playerWeather() == null) p.send(packet); }),
                packet -> forPlayers(o -> o == w, p -> { if (p.playerWeather() == null) p.send(packet); }));
        for (Player p : players()) {
            if (p.playerWeather() == null || !w.dimension().equals(p.dimension())) continue;
            p.tickPluginWeather();
            p.updatePluginWeather(c.previousRainLevel(), c.rainLevel(), c.previousThunderLevel(), c.thunderLevel());
        }
    }

    /** 바닐라 ServerLevel.tick 의 emptyTime(차원마다, 정지 중에도 센다). region 틱보다 먼저 정해 둔다 — 이번 틱 엔티티·블록 엔티티를 돌릴지. */
    private void tickEmptyTimes() {
        String mode = org.domi.furnace.server.config.OperatorOptions.current().tickWhenEmpty();
        boolean always = switch (mode) {
            case org.domi.furnace.server.config.OperatorOptions.TICK_WHEN_EMPTY_ALWAYS -> true;
            case org.domi.furnace.server.config.OperatorOptions.TICK_WHEN_EMPTY_VANILLA -> false;
            default -> pluginHost != null && pluginHost.pluginsImpl().foreignPluginsLoaded();   // auto: Bukkit 플러그인이 있으면 Paper 처럼
        };
        for (World w : worlds()) w.tickEmptyTime(always);
    }

    /**
     * ServerLevel.tick 의 밤 건너뛰기(차원마다 그 차원 접속자로 센다): 자는 사람이 playersSleepingPercentage 만큼이고 그만큼이 100틱 넘게
     * 잤으면 그 월드 시계를 아침으로·깨우기·날씨 초기화. 오버월드 시계를 함께 쓰는 네더·엔드(바닐라 DerivedLevelData 는 시간·날씨 setter 가
     * 아무 일도 하지 않는다)는 깨우기만 한다(M10). 깨우기는 각 플레이어의 region 스레드로 넘긴다(다음 region 틱).
     */
    private void tickSleep() {
        for (World w : worlds()) {
            int pct = rulesOf(w).getInt("playersSleepingPercentage");
            var status = w.sleepStatus();
            if (!status.areEnoughSleeping(pct)) continue;
            var here = w.playersHere();
            if (!status.areEnoughDeepSleeping(pct, here)) continue;
            Runnable wake = () -> {
                status.removeAllSleepers();   // wakeUpAllPlayers
                for (Player p : here) {
                    if (!p.isSleeping()) continue;
                    w.runAt(p.x(), p.z(), r -> {
                        if (p.isSleeping()) org.domi.furnace.server.entity.PlayerSleeping.stopSleepInBed(p, r.level(), false, false);
                    });
                }
            };
            if (w == world || w.hasOwnClock()) w.clock().skipNight(rulesOf(w), wake);
            else wake.run();
        }
    }

    /** level.dat 저장 전에 런타임 상태를 LevelData 에 반영한다. */
    public void writeLevelData() {
        clock.saveTo(levelData);
        for (World w : worlds()) saveBorder(w);   // data/world_border.dat(바뀐 것만)
        levelData.customBossEvents = customBossEvents.save();
        levelData.scheduledEvents = scheduledEvents.save();
        scoreboard.saveIfDirty();   // 바닐라는 overworld 데이터 저장소(data/scoreboard.dat)와 함께 저장
        randomSequences.saveIfDirty();   // data/random_sequences.dat — 같은 저장소
        levelData.gameRules.clear();
        levelData.gameRules.putAll(gameRules.toStrings());
        for (World w : worlds()) {   // 네더·엔드가 갈라진 것(안 띄운 차원의 저장된 상태는 그대로 둔다)
            if (w == world || w.isExtraWorld() || w.gameRules() == null) continue;
            var state = org.domi.furnace.server.world.DimensionState.of(w);
            if (state == null) levelData.dimensionState.remove(w.dimension());
            else levelData.dimensionState.put(w.dimension(), state);
        }
    }

    /** 바닐라 PlayerList 의 보더 리스너: 변경을 그 보더를 보는 접속자에게(기본 세 차원은 함께, 추가 월드는 그 월드만) 알린다(피해량·안전 거리 변경은 아무것도 보내지 않는다). */
    private final class BorderBroadcaster implements org.domi.furnace.server.world.WorldBorder.Listener {
        private final java.util.function.Predicate<World> where;

        BorderBroadcaster(java.util.function.Predicate<World> where) { this.where = where; }

        private void broadcast(org.domi.furnace.server.net.protocol.Packet packet) {
            forPlayers(where, p -> p.send(packet));
        }

        @Override
        public void onSizeSet(org.domi.furnace.server.world.WorldBorder b, double size) {
            broadcast(org.domi.furnace.server.net.protocol.play.SetBorderSize.of(b));
        }

        @Override
        public void onSizeLerping(org.domi.furnace.server.world.WorldBorder b, double from, double to, long timeMs) {
            broadcast(org.domi.furnace.server.net.protocol.play.SetBorderLerpSize.of(b));
        }

        @Override
        public void onCenterSet(org.domi.furnace.server.world.WorldBorder b, double x, double z) {
            broadcast(org.domi.furnace.server.net.protocol.play.SetBorderCenter.of(b));
        }

        @Override
        public void onWarningTimeSet(org.domi.furnace.server.world.WorldBorder b, int seconds) {
            broadcast(org.domi.furnace.server.net.protocol.play.SetBorderWarningDelay.of(b));
        }

        @Override
        public void onWarningBlocksSet(org.domi.furnace.server.world.WorldBorder b, int blocks) {
            broadcast(org.domi.furnace.server.net.protocol.play.SetBorderWarningDistance.of(b));
        }
    }

    /** 게임룰이 바뀌었을 때 바닐라가 즉시 알리는 것들 — 그 값을 읽는 월드의 접속자에게(Paper GameRules: level.players()). */
    private void onGameRuleChanged(org.domi.furnace.server.world.GameRules source, org.domi.furnace.server.world.GameRules.Rule rule, int value) {
        java.util.function.Predicate<World> where = w -> rulesOf(w).reads(source, rule.name());
        switch (rule.name()) {
            case "reducedDebugInfo" -> forPlayers(where, p -> p.send(new EntityEvent(p.entityId(), (byte) (value != 0 ? 22 : 23))));
            case "doLimitedCrafting" -> forPlayers(where, p -> p.send(new org.domi.furnace.server.net.protocol.play.GameEvent(
                    org.domi.furnace.server.net.protocol.play.GameEvent.LIMITED_CRAFTING, value != 0 ? 1f : 0f)));
            case "doImmediateRespawn" -> forPlayers(where, p -> p.send(new org.domi.furnace.server.net.protocol.play.GameEvent(
                    org.domi.furnace.server.net.protocol.play.GameEvent.IMMEDIATE_RESPAWN, value != 0 ? 1f : 0f)));
            case "spawnChunkRadius" -> {   // 바닐라 규칙 콜백: 그 레벨의 setDefaultSpawnPos(지금 스폰) — 티켓을 새 반경으로
                for (World w : worlds()) if (where.test(w)) w.refreshSpawnTicket();
            }
            default -> { }
        }
    }

    /** 그 월드의 난이도 칸(Paper ServerLevel.serverLevelData). 서버가 아직 안 붙인 월드는 오버월드 level.dat 칸. */
    public org.domi.furnace.server.world.WorldDifficulty difficultyOf(World w) {
        var d = w == null ? null : w.difficultyState();
        if (d != null) return d;
        if (w == null || w == world) return overworldDifficulty();
        d = org.domi.furnace.server.world.WorldDifficulty.derived(levelData, w.dimension());
        w.difficultyState(d);
        return d;
    }

    private org.domi.furnace.server.world.WorldDifficulty overworldDifficulty() {
        var d = world.difficultyState();
        if (d == null) {
            d = org.domi.furnace.server.world.WorldDifficulty.own(levelData);
            world.difficultyState(d);
        }
        return d;
    }

    /** 그 차원 월드의 난이도(모르는 차원은 오버월드 것). */
    public org.domi.furnace.server.world.Difficulty difficulty(String dimension) {
        return difficultyOf(dimension == null ? world : world(dimension)).get();
    }

    /** Paper MinecraftServer.sendDifficultyUpdate: 플레이어가 있는 월드의 level.dat 값. */
    public org.domi.furnace.server.net.protocol.play.ChangeDifficulty difficultyPacket(World w) {
        var d = difficultyOf(w);
        return new org.domi.furnace.server.net.protocol.play.ChangeDifficulty(d.get().id(), d.locked());
    }

    /**
     * Paper MinecraftServer.setDifficulty(level, difficulty, ignoreLock): 그 월드 level.dat 만 바꾼다(하드코어면 HARD, 잠겼고 ignoreLock 이
     * 아니면 그대로). 그 월드의 접속자에게 ChangeDifficulty 를 보낸다(Paper PrimaryLevelData.setDifficulty). 플러그인 난이도 프로필은 내린다.
     */
    public void setDifficulty(World w, org.domi.furnace.server.world.Difficulty difficulty, boolean ignoreLock) {
        var d = difficultyOf(w);
        if (!ignoreLock && d.locked()) return;
        synchronized (difficultyLock) {
            clearProfileState();
            d.set(d.hardcore() ? org.domi.furnace.server.world.Difficulty.HARD : difficulty);
        }
        var packet = difficultyPacket(w);
        for (Player p : players()) if (world(p.dimension()) == w) p.send(packet);
    }

    /** 모든 월드를 한 난이도로(Furnace API DifficultySettings.setDifficulty) — 하드코어 월드는 HARD, 접속자에게 자기 월드 값을 알린다. 프로필은 내린다. */
    public void setDifficulty(org.domi.furnace.server.world.Difficulty difficulty, boolean ignoreLock) {
        synchronized (difficultyLock) {
            clearProfileState();
            for (World w : worlds()) {
                var d = difficultyOf(w);
                if (!ignoreLock && d.locked()) continue;
                d.set(d.hardcore() ? org.domi.furnace.server.world.Difficulty.HARD : difficulty);
            }
        }
        sendDifficultyToAll();
    }

    /** 접속자마다 자기 월드의 난이도·잠금(Paper sendDifficultyUpdate). */
    private void sendDifficultyToAll() {
        for (Player p : players()) p.send(difficultyPacket(world(p.dimension())));
    }

    // ------------------------------------------------------------------ 난이도 프로필(불만 표 37번, 플러그인 전용·저장 안 함)

    private final Object difficultyLock = new Object();
    private volatile org.domi.furnace.api.world.DifficultyProfile difficultyProfile;   // null = 바닐라
    private volatile String difficultyProfileOwner;

    /** 지금 플러그인 프로필(없으면 null). */
    public org.domi.furnace.api.world.DifficultyProfile difficultyProfile() { return difficultyProfile; }

    public String difficultyProfileOwner() { return difficultyProfileOwner; }

    /** 프로필을 건다: 난이도는 base 로(클라에 알린다), 배율은 DifficultyModifiers 로. 하드코어에서 base 가 HARD 가 아니면 IllegalStateException. */
    public void setDifficultyProfile(String owner, org.domi.furnace.api.world.DifficultyProfile profile) {
        var base = org.domi.furnace.server.world.Difficulty.valueOf(profile.base().name());
        if (levelData.hardcore && base != org.domi.furnace.server.world.Difficulty.HARD) {
            throw new IllegalStateException("a hardcore world can only use the HARD difficulty");
        }
        synchronized (difficultyLock) {
            for (World w : worlds()) difficultyOf(w).set(base);   // 프로필은 서버 전체(모든 월드)
            difficultyProfile = profile;
            difficultyProfileOwner = owner;
            org.domi.furnace.server.world.DifficultyModifiers.set(profile.playerDamageMultiplier(), profile.localDifficultyMultiplier());
        }
        sendDifficultyToAll();
    }

    /** 프로필을 내린다(owner 가 null 이면 누구 것이든, 아니면 그 주인 것일 때만). 난이도(base)는 그대로. 내렸으면 true. */
    public boolean clearDifficultyProfile(String owner) {
        synchronized (difficultyLock) {
            if (difficultyProfile == null || (owner != null && !owner.equals(difficultyProfileOwner))) return false;
            clearProfileState();
            return true;
        }
    }

    private void clearProfileState() {
        difficultyProfile = null;
        difficultyProfileOwner = null;
        org.domi.furnace.server.world.DifficultyModifiers.reset();
    }

    /** Paper MinecraftServer.setDifficultyLocked: 주 level.dat(오버월드)의 잠금을 바꾸고, 접속자마다 자기 월드의 값을 알린다. */
    public void setDifficultyLocked(boolean locked) {
        levelData.difficultyLocked = locked;
        sendDifficultyToAll();
    }

    /** 그 월드 level.dat 의 잠금(Paper PrimaryLevelData.setDifficultyLocked — 바꾸고 접속자에게 알린다). 잠금이 없는 월드면 거짓. */
    public boolean setDifficultyLocked(World w, boolean locked) {
        if (!difficultyOf(w).setLocked(locked)) return false;
        sendDifficultyToAll();
        return true;
    }

    /**
     * 바닐라 DedicatedServer.isUnderSpawnProtection(월드 스폰 차원): OP 가 한 명이라도 있고, 이 플레이어가 OP 가 아니며,
     * spawn-protection > 0 이고 월드 스폰과의 체비셰프 거리가 그 이하인가.
     */
    public boolean isUnderSpawnProtection(int x, int z, Player p) { return isUnderSpawnProtection(p.dimension(), x, z, p); }

    /** 위와 같되 칸의 차원을 따로 준다(Paper CraftEventFactory.canBuild 는 놓는 레벨의 차원을 본다). */
    public boolean isUnderSpawnProtection(String dimension, int x, int z, Player p) {
        var spawn = world.defaultSpawn();
        String spawnDimension = spawn.dimension() != null ? spawn.dimension() : "minecraft:overworld";
        if (!spawnDimension.equals(dimension)) return false;   // 바닐라: 월드 스폰의 차원만
        if (lists.getOps().isEmpty()) return false;
        if (lists.isOp(profileOf(p))) return false;
        int radius = settings.get().spawnProtection;
        if (radius <= 0) return false;
        if (Math.max(Math.abs(x - spawn.x()), Math.abs(z - spawn.z())) > radius) return false;
        // 권한 플러그인이 이 권한을 주면 지나간다. 준 적 없으면 바닐라처럼 OP 만(Paper 에는 이 권한이 없다)
        return pluginHost == null || !pluginHost.player(p).hasPermission(SPAWN_PROTECTION_BYPASS);
    }

    public static final String SPAWN_PROTECTION_BYPASS = "furnace.spawnprotection.bypass";

    /** 바닐라 Level.mayInteract(ServerLevel): 스폰 보호 밖이고 월드 보더 안. */
    public boolean mayInteract(Player p, int x, int z) {
        org.domi.furnace.server.world.WorldBorder own = p == null ? null : p.viewLayers().enforcedBorder(p.dimension());   // 플러그인이 enforce 한 개인 보더(PlayerViews)
        return !isUnderSpawnProtection(x, z, p) && (own != null ? own : borderOf(p == null ? null : p.dimension())).isWithinBounds(x, z);
    }

    /** Paper SpawnChangeEvent: 스폰을 바꾼 직후(접속자에게 알리기 앞). previous 는 바뀌기 전 스폰. */
    public void fireSpawnChange(String dimension, org.domi.furnace.server.world.SpawnPoint previous) {
        if (pluginHost == null) return;
        var bus = events();
        if (!bus.hasSubscribers(org.domi.furnace.api.event.world.SpawnChangeEvent.class)) return;
        bus.call(new org.domi.furnace.api.event.world.SpawnChangeEvent(dimension,
                new org.domi.furnace.api.world.Location(dimension, previous.x(), previous.y(), previous.z(), previous.yaw(), 0f)));
    }

    /** 오버월드를 월드 스폰으로(Paper ServerLevel.setDefaultSpawnPos — 오버월드). */
    public void setWorldSpawn(int x, int y, int z, float angle) {
        setRespawnData(new org.domi.furnace.server.world.SpawnPoint(x, y, z, angle, 0.0f, "minecraft:overworld"));
    }

    /** 바닐라 MinecraftServer.setRespawnData: 월드 스폰(차원·자리·yaw·pitch)이 바뀌었으면 level.dat 에 남기고 모두에게 알린다. */
    public void setRespawnData(org.domi.furnace.server.world.SpawnPoint spawn) {
        var old = world.defaultSpawn();
        if (old.equals(spawn)) return;
        synchronized (levelData) {   // level.dat 옮기기·쓰기(synchronized(level))와 엇갈려 칸이 찢어지지 않게 — 플러그인은 아무 스레드에서 부른다
            levelData.spawnDimension = spawn.dimension();
            levelData.spawnX = spawn.x();
            levelData.spawnY = spawn.y();
            levelData.spawnZ = spawn.z();
            levelData.spawnAngle = spawn.yaw();
            levelData.spawnPitch = spawn.pitch();
        }
        world.defaultSpawn(spawn);
        // 월드 스폰은 서버에 하나(DerivedLevelData)라 다른 차원도 따라간다. 추가 월드와 자기 스폰을 받은 네더·엔드는 그대로다.
        for (World w : worlds()) if (w != world && !w.isExtraWorld() && !w.hasOwnSpawn()) w.defaultSpawn(spawn);
        spawnChanged(world, old);
    }

    /** 그 월드만의 스폰을 바꾼다(Paper ServerLevel.setDefaultSpawnPos). 추가 월드의 level.dat 에는 WorldManager 가 저장 때 옮긴다. */
    public void setWorldSpawn(World w, int x, int y, int z, float angle) {
        if (w == world) {
            setWorldSpawn(x, y, z, angle);
            return;
        }
        var old = w.defaultSpawn();
        if (old.x() == x && old.y() == y && old.z() == z && old.yaw() == angle) return;
        w.ownSpawn(new org.domi.furnace.server.world.SpawnPoint(x, y, z, angle));
        spawnChanged(w, old);
    }

    /** 이벤트와 알림(바닐라 setDefaultSpawnPos: 월드와 무관하게 broadcastAll). */
    private void spawnChanged(World w, org.domi.furnace.server.world.SpawnPoint old) {
        fireSpawnChange(w.dimension(), old);
        var pkt = org.domi.furnace.server.net.ConnectionHandler.defaultSpawnPacket(w);
        for (Player p : players()) p.send(pkt);
    }

    private volatile int port = -1;

    /** 바닐라 DedicatedServer.getPort: 받는 포트(--port 가 있으면 그 값, 아니면 server-port). */
    public int port() { int p = port; return p >= 0 ? p : settings.get().serverPort; }

    /** 기동 때 정한 포트(FurnaceMain). */
    public void port(int port) { this.port = port; }

    /** 바닐라 MinecraftServer.getDefaultGameType: level.dat 의 GameType. */
    public org.domi.furnace.server.world.GameMode defaultGameMode() { return levelData.gameType; }

    /** 바닐라 DedicatedServer.getForcedGameType: force-gamemode 면 기본 게임 모드, 아니면 null. */
    public org.domi.furnace.server.world.GameMode forcedGameMode() {
        return settings.get().forceGameMode ? levelData.gameType : null;
    }

    /** 바닐라 MinecraftServer.setDefaultGameType(/defaultgamemode): level.dat 에 남는다. */
    public void setDefaultGameMode(org.domi.furnace.server.world.GameMode mode) { levelData.gameType = mode; }

    private final org.domi.furnace.server.entity.PlayerVitals.Env vitalsEnv = new org.domi.furnace.server.entity.PlayerVitals.Env() {
        public org.domi.furnace.server.plugin.GameEvents gameEvents() { return pluginHost.gameEvents(); }
        public org.domi.furnace.server.world.Difficulty difficulty() { return levelData.difficulty; }
        public org.domi.furnace.server.world.Difficulty difficulty(String dimension) { return ServerCore.this.difficulty(dimension); }
        public boolean gameRule(String name) { return gameRules.getBoolean(name); }
        public boolean gameRule(String dimension, String name) { return rulesOf(dimension).getBoolean(name); }
        public org.domi.furnace.server.config.game.GameValues game(String dimension) { return (dimension == null ? world : world(dimension)).game(); }
        public boolean pvp() { return settings.get().pvp; }
        public boolean inNetherRoof(String dimension, double y) {
            World w = dimension == null ? world : world(dimension);
            return w.dimensionType().hasCeiling() && org.domi.furnace.server.entity.Entity.aboveRoof(w.game(), y);
        }
        public org.domi.furnace.server.world.WorldToggles toggles(String dimension) { return (dimension == null ? world : world(dimension)).toggles(); }
        public boolean pvp(String dimension) { return (dimension == null ? world : world(dimension)).toggles().pvp(settings.get().pvp); }
        public void broadcastSystemMessage(Text message) { ServerCore.this.broadcastSystemMessage(message, false); }
        public void broadcastDeathMessage(Player player, Text message) {
            // 바닐라: 팀 없음·always → 전원(콘솔 포함), hideForOtherTeams → 같은 팀(자신 제외), hideForOwnTeam → 다른 팀(팀 없으면 전원), never → 없음
            var team = scoreboard.getPlayersTeam(player.name());
            var v = team == null ? org.domi.furnace.server.scores.PlayerTeam.Visibility.ALWAYS : team.deathMessageVisibility();
            switch (v) {
                case ALWAYS -> ServerCore.this.broadcastSystemMessage(message, false);
                case HIDE_FOR_OTHER_TEAMS -> {
                    for (String m : team.playersCopy()) {
                        Player q = playerByName(m);
                        if (q != null && q != player) q.sendSystemMessage(message, false);
                    }
                }
                case HIDE_FOR_OWN_TEAM -> {
                    for (Player q : players()) if (scoreboard.getPlayersTeam(q.name()) != team) q.sendSystemMessage(message, false);
                }
                case NEVER -> { }
            }
        }
        public void broadcastAll(org.domi.furnace.server.net.protocol.Packet packet) { for (Player p : players()) p.send(packet); }
        public void broadcastToTrackers(int entityId, org.domi.furnace.server.net.protocol.Packet packet) { world.broadcastToTrackers(entityId, packet); }
        public org.domi.furnace.server.entity.PlayerVitals.DeathOutcome death(Player player, Text message, boolean keepInventory,
                                                                              java.util.List<org.domi.furnace.server.entity.ItemStack> drops, int droppedExp,
                                                                              float maxHealth,
                                                                              org.domi.furnace.server.entity.damage.DeathSource killing,
                                                                              org.domi.furnace.api.event.entity.DeathSound sound) {
            var events = events();
            if (!events.hasSubscribers(org.domi.furnace.api.event.player.PlayerDeathEvent.class)) {
                return org.domi.furnace.server.entity.PlayerVitals.DeathOutcome.unchanged(message, keepInventory, drops, droppedExp, sound);
            }
            // 플러그인이 건드리지 않은 아이템은 변환 없이 원래 스택으로 되돌려 쓴다(API 값으로 한 번 갔다 오면 달라질 수 있는 컴포넌트 보호)
            var conv = new org.domi.furnace.server.plugin.ApiDrops(drops, world.itemRegistry());
            var made = new org.domi.furnace.api.event.player.PlayerDeathEvent(pluginHost.player(player), message, keepInventory, conv.api(),
                    droppedExp, maxHealth).withKillingDamage(pluginHost.gameEvents() instanceof org.domi.furnace.server.plugin.PluginGameEvents pg
                            ? pg.killingDamage(killing, player.dimension()) : org.domi.furnace.api.event.entity.KillingDamage.GENERIC);
            made.deathSound(sound);
            player.inDeathEvent = true;
            org.domi.furnace.api.event.player.PlayerDeathEvent ev;
            try {
                ev = events.call(made);
            } finally {
                player.inDeathEvent = false;
            }
            if (ev.isCancelled()) {
                return new org.domi.furnace.server.entity.PlayerVitals.DeathOutcome(message, keepInventory, keepInventory, drops, droppedExp,
                        0, 0, 0, java.util.List.of(), true, true, ev.reviveHealth(), ev.deathSound());
            }
            var finalDrops = conv.back(ev.drops(), "PlayerDeathEvent");
            var keep = conv.values(ev.itemsToKeep(), "PlayerDeathEvent getItemsToKeep");
            return new org.domi.furnace.server.entity.PlayerVitals.DeathOutcome(ev.deathMessage(), ev.keepInventory(), ev.keepLevel(),
                    finalDrops, ev.droppedExp(), ev.newExp(), ev.newLevel(), ev.newTotalExp(), keep, ev.shouldDropExperience(), false, ev.reviveHealth(), ev.deathSound());
        }
        public boolean allowGameModeChange(Player player, org.domi.furnace.server.world.GameMode mode,
                                           org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause cause, java.util.function.Consumer<Text> onCancel) {
            var events = events();
            if (!events.hasSubscribers(org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.class)) return true;
            // Paper: 명령은 빈 글로 시작하고(취소하면 빈 글이라도 보낸다) 나머지는 null
            var ev = events.call(new org.domi.furnace.api.event.player.PlayerGameModeChangeEvent(pluginHost.player(player),
                    org.domi.furnace.api.entity.GameMode.byId(mode.id()), cause, onCancel == null ? null : Text.empty()));
            if (ev.isCancelled() && onCancel != null && ev.cancelMessage() != null) onCancel.accept(ev.cancelMessage());
            return !ev.isCancelled();
        }
        public float borderDamage(double x, double y, double z) {
            return border.computePlayerDamage(x - 0.3, z - 0.3, x + 0.3, z + 0.3, x, z);
        }
        public float borderDamage(Player player, double x, double y, double z) {
            org.domi.furnace.server.world.WorldBorder own = player.viewLayers().enforcedBorder(player.dimension());
            double hw = player.bbWidth() / 2.0F;
            return (own != null ? own : borderOf(player.dimension())).computePlayerDamage(x - hw, z - hw, x + hw, z + hw, x, z);
        }
    };

    /** 블록 레벨이 보는 서버 쪽 정보(게임룰·난이도·보더·날씨·시간·접속자). */
    private final org.domi.furnace.server.block.LevelServices levelServices = new org.domi.furnace.server.block.LevelServices() {
        public boolean gameRule(String name) { return gameRules.getBoolean(name); }
        public int gameRuleInt(String name) { return gameRules.getInt(name); }
        public org.domi.furnace.server.plugin.GameEvents gameEvents() { return pluginHost == null ? org.domi.furnace.server.plugin.GameEvents.NONE : pluginHost.gameEvents(); }
        public int difficulty() { return overworldDifficulty().get().id(); }
        public boolean pvp() { return world.toggles().pvp(settings.get().pvp); }
        public org.domi.furnace.server.world.WorldToggles toggles() { return world.toggles(); }
        public org.domi.furnace.server.config.game.GameValues game() { return world.game(); }
        public org.domi.furnace.server.scores.Scoreboard scoreboard() { return scoreboard; }
        public boolean worldAdventure() { return levelData.gameType == org.domi.furnace.server.world.GameMode.ADVENTURE; }
        public boolean runSignCommand(Player player, int x, int y, int z, boolean front, String command) {
            return signCommand(world, player, x, y, z, front, command);
        }
        public boolean commandBlockEnabled() { return ServerCore.this.commandBlockEnabled(); }
        public void resolveSignLines(org.domi.furnace.server.block.BlockLevel level, int x, int y, int z, java.util.List<org.domi.furnace.api.text.Text> lines,
                                     java.util.function.BiConsumer<org.domi.furnace.server.block.BlockLevel, java.util.List<org.domi.furnace.api.text.Text>> apply) {
            ServerCore.this.resolveSignLines(world, level, x, y, z, lines, apply);
        }
        public void resolveLecternBook(org.domi.furnace.server.block.BlockLevel level, int x, int y, int z, ItemStack book,
                                       java.util.function.BiConsumer<org.domi.furnace.server.block.BlockLevel, ItemStack> apply) {
            ServerCore.this.resolveLecternBook(world, level, x, y, z, book, apply);
        }
        public void runBlockCommand(org.domi.furnace.server.block.BlockCommandSink sink, String command, java.util.function.IntConsumer done) {
            ServerCore.this.runBlockCommand(world, sink, command, done);
        }
        public boolean withinBorder(int x, int z) { return border.isWithinBounds(x, z); }
        public double[] borderBounds() { return bounds(border); }
        public double[] borderBoundsOf(String dimension) { return bounds(borderOf(dimension)); }
        public org.domi.furnace.server.config.game.GameValues gameOf(String dimension) {
            var w = world.otherWorld(dimension);
            return w != null ? w.game() : game();
        }
        public org.domi.furnace.server.world.DimensionType dimensionTypeOf(String dimension) {
            var w = world.otherWorld(dimension);
            return w != null ? w.dimensionType() : org.domi.furnace.server.world.DimensionType.byLevelKey(dimension);
        }
        public boolean isRaining() { return clock.isRaining(); }
        public boolean isThundering() { return clock.isThundering(); }
        public float rainLevel() { return clock.rainLevel(); }
        public float rainLevel(float delta) { return clock.rainLevel(delta); }
        public float thunderLevel(float delta) { return clock.thunderLevel(delta); }
        public float thunderLevel() { return clock.thunderLevel(); }
        public long dayTime() { return clock.dayTime(); }
        public long gameTime() { return clock.gameTime(); }
        public String dimension() { return "minecraft:overworld"; }
        public org.domi.furnace.server.block.LevelServices.DimensionTravel dimensionTravel() { return world.travelService(); }
        public boolean ultraWarm() { return false; }
        public int maxChainedNeighborUpdates() { return settings.get().maxChainedNeighborUpdates; }
        public void forEachPlayer(java.util.function.Consumer<Player> c) { world.forEachPlayerHere(c); }
        public void forEachConnectedPlayer(java.util.function.Consumer<Player> c) { world.forEachConnectedPlayerHere(c); }
        public void forEachServerPlayer(java.util.function.Consumer<Player> c) { for (Player p : players()) c.accept(p); }

        @Override
        public Player onlinePlayer(UUID id) { return world.onlinePlayer(id); }

        @Override
        public boolean antiXrayBypass(Player p) { return pluginHost != null && pluginHost.player(p).hasPermission("paper.antixray.bypass"); }
        public org.domi.furnace.server.world.PlayerRoster.Level playerIndex() { return world.playerIndex(); }
        public boolean biomeIs(int x, int y, int z, String tag) {
            String b = lootWorld.biomeAt(x, y, z);
            var dp = dataPacks;
            return b != null && dp != null && dp.loot() != null && dp.loot().registries().tag("minecraft:worldgen/biome", tag).contains(b);
        }
        public java.util.List<ItemStack> entityDrops(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z,
                org.domi.furnace.server.loot.LootDamageSource source, Player lastPlayer, long seed) {
            return ServerCore.this.entityDrops(lootTable, self, x, y, z, source, lastPlayer, seed);
        }

        public java.util.List<ItemStack> blockDrops(String lootTable, int state, double x, double y, double z, ItemStack tool, Object entity,
                                                    Float explosionRadius, java.util.Map<String, Object> blockEntity) {
            return ServerCore.this.blockDrops(lootTable, state, x, y, z, tool, entity, explosionRadius, blockEntity);
        }
        public java.util.List<ItemStack> fishingLoot(org.domi.furnace.server.loot.LootEntity hook, double x, double y, double z, ItemStack tool, float luck) {
            return ServerCore.this.fishingLoot(hook, x, y, z, tool, luck);
        }
        public java.util.List<ItemStack> giftLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z) {
            return ServerCore.this.giftLoot(lootWorld, lootTable, self, x, y, z);
        }
        public java.util.List<ItemStack> shearingLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z, ItemStack tool) {
            return ServerCore.this.giftLoot(lootWorld, lootTable, self, x, y, z, tool);
        }
        public java.util.concurrent.CompletableFuture<org.domi.furnace.api.text.Text> resolveBookText(Object player, org.domi.furnace.api.text.Text text) {
            return ServerCore.this.resolveBookText(player, text);
        }
        public java.util.List<ItemStack> lootItems(String lootTable, double[] origin, org.domi.furnace.server.loot.LootEntity thisEntity, float luck,
                long seed, org.domi.furnace.server.block.RandomSource random) {
            return ServerCore.this.lootItems(lootWorld, lootTable, origin, thisEntity, luck, null, seed, random);
        }

        @Override public java.util.List<ItemStack> vaultLoot(String lootTable, double[] origin, org.domi.furnace.server.loot.LootEntity thisEntity, float luck, ItemStack tool) {
            return ServerCore.this.lootItems(lootWorld, lootTable, origin, thisEntity, luck, tool, 0L, null);
        }

        public java.util.List<ItemStack> archaeologyLoot(String lootTable, long seed, double x, double y, double z, Object player, float luck, ItemStack tool) {
            return ServerCore.this.archaeologyLoot(lootWorld, lootTable, seed, x, y, z, player, luck, tool);
        }
        public String biomeAt(int x, int y, int z) { return lootWorld.biomeAt(x, y, z); }
        public org.domi.furnace.server.map.ExplorerMaps.Backend explorerMaps() { return explorerMapBackend(); }
        public long seed() { return levelData.seed; }
        public int[] sharedSpawnPos() { return new int[] {levelData.spawnX, levelData.spawnY, levelData.spawnZ}; }
        public org.domi.furnace.server.world.SpawnPoint respawnPoint() { return levelData.spawnPoint(); }
        public String endExitDimension() { return levelData.spawnDimension; }
        public int[] sharedSpawnPosOf(String dimension) {
            World w = world(dimension);
            if (w == null || w == world) return sharedSpawnPos();
            var sp = w.defaultSpawn();
            return new int[] {sp.x(), sp.y(), sp.z()};
        }
        public boolean spawnMonsters() { return world.toggles().spawnMonsters(settings.get().spawnMonsters); }
        public boolean spawnAnimals() { return world.toggles().spawnAnimals(true); }
        public int simulationDistance() { return ServerCore.this.simulationDistance(); }
        public int playerIdleTimeoutMinutes() { return settings.get().playerIdleTimeout.get(); }
        public int entityBroadcastRangePercentage() { return settings.get().entityBroadcastRangePercentage; }
        public boolean flightAllowed() { return allowFlight(); }
        public boolean tickRunsNormally() { return !tickState().frozen(); }
        public Object recipes() { return ServerCore.this.recipes(); }
        public org.domi.furnace.server.loot.LootData loot() {
            var dp = dataPacks;
            return dp == null ? null : dp.loot();
        }
        public void unpackContainerLoot(Object container) { unpackContainerLootIn(world, container); }
        public void unpackContainerLootForced(Object container) {
            if (container instanceof org.domi.furnace.server.block.entity.ContainerBlockEntity c) unpackLoot(world, c, null, true);
            else unpackContainerLootIn(world, container);
        }
    };

    private volatile org.domi.furnace.server.world.Dimensions dimensions;

    private void saveBorder(World w) {
        try {
            w.saveBorder();
        } catch (java.io.IOException e) {
            log.error(Lang.t("border.write-failed", w.dimension()), e);
        }
    }

    /** 옛 Paper 배치의 차원별 level.dat 에 있던 보더(차원 키 → 값). {@link #dimensions} 앞에 둔다. */
    public void legacyBorders(java.util.Map<String, org.domi.furnace.server.world.WorldBorder.Settings> byDimension) {
        this.legacyBorders = java.util.Map.copyOf(byDimension);
    }

    private volatile java.util.Map<String, org.domi.furnace.server.world.WorldBorder.Settings> legacyBorders = java.util.Map.of();

    /** 서버가 띄운 차원들(오버월드만 띄웠거나 테스트면 null). */
    public org.domi.furnace.server.world.Dimensions dimensions() { return dimensions; }

    /** 차원 월드를 붙인다: 오버월드가 아닌 월드에는 그 차원의 블록 레벨 서비스를 단다(게임룰·난이도·보더는 서버 공용). */
    public void dimensions(org.domi.furnace.server.world.Dimensions d) {
        this.dimensions = d;
        for (World w : d.all()) attachWorld(w);
        // 바닐라 createLevels: 모든 차원이 옛 보더를 받았으면 level.dat 에서는 지운다 — 먼저 차원마다 파일에 남기고
        for (World w : d.all()) saveBorder(w);
        levelData.legacyWorldBorder = null;
    }

    /** Bukkit 식 월드 이름: 추가 월드는 폴더 이름, 기본 차원은 level-name·_nether·_the_end, 이름 없이 만든 월드는 차원 키. */
    public String worldName(World w) {
        if (w.levelName() != null) return w.levelName();
        if (!w.dimensionType().packLevel() && org.domi.furnace.server.world.DimensionType.byLevelKey(w.dimension()) == null) return w.dimension();
        return org.domi.furnace.server.world.DefaultWorldGenerators.worldName(levelData.levelName, w.dimension());
    }

    /** 오버월드가 아닌 월드에 그 차원의 레벨 서비스와 공용 /tick 상태를 단다(시작 때 기본 차원, 실행 중 추가 월드). */
    public void attachWorld(World w) {
        w.gameHolder(org.domi.furnace.server.config.game.GameSettings.current().holder(worldName(w)));
        bindBorderEvents(w);
        difficultyOf(w);   // 난이도 칸: 오버월드·추가 월드(WorldManager 가 단 것)는 자기 level.dat, 주 월드의 다른 차원은 주 level.dat 의 차원 표
        if (w == world) return;
        attachState(w);
        // 바닐라 ServerLevel 생성자 setAbsoluteMaxSize. 추가 월드의 보더는 WorldManager 가 붙이기 전에 읽는다.
        w.border().setAbsoluteMaxSize(settings.get().maxWorldSize);
        if (!w.isExtraWorld()) w.loadBorder(legacyBorders.getOrDefault(w.dimension(), levelData.legacyWorldBorder), true);
        w.border().addListener(new BorderBroadcaster(o -> o == w));
        w.levelServices(new DimensionServices(w));
        w.tickState(world.tickState());   // /tick 상태는 차원 공용
        if (w.isExtraWorld()) configuredDistances(w);   // 기본 차원은 worldSettings 가 단다
    }

    /** 규칙·시계를 서버에 잇는다: 추가 월드는 WorldManager 가 단 자기 것, 네더·엔드는 오버월드 것을 따르되 저장된 갈라진 상태를 되살린다. */
    private void attachState(World w) {
        synchronized (gameRules) {   // 플러그인 규칙 등록(GameRuleRegistryImpl)과 엇갈려 빠지지 않게
            if (w.gameRules() == null) org.domi.furnace.server.world.DimensionState.apply(w, gameRules, levelData.dimensionState.get(w.dimension()));
            else w.gameRules().adoptCustom(gameRules);
        }
        var rules = w.gameRules();
        rules.onChange((rule, value) -> onGameRuleChanged(rules, rule, value));
        if (w.hasOwnClock()) w.clock().hooks(clockHooks);
    }

    /** Paper WorldBorder.world 자리: 월드의 경계가 크기·중심을 바꾸기 직전과 보간이 끝날 때 플러그인 이벤트를 부른다(월드마다 자기 경계). */
    private void bindBorderEvents(World w) {
        w.border().events(new org.domi.furnace.server.world.WorldBorder.Events() {
            private org.domi.furnace.server.plugin.GameEvents ge() {
                var h = pluginHost;   // 플러그인 호스트 없이 만든 서버(시험)는 처리기가 없다
                return h == null ? org.domi.furnace.server.plugin.GameEvents.NONE : h.gameEvents();
            }

            @Override public double[] centerChange(double oldX, double oldZ, double newX, double newZ) { return ge().borderCenterChange(w.dimension(), oldX, oldZ, newX, newZ); }

            @Override public org.domi.furnace.server.world.WorldBorder.Bounds boundsChange(boolean started, double oldSize, double newSize, long duration) {
                return ge().borderBoundsChange(w.dimension(), started, oldSize, newSize, duration);
            }

            @Override public void boundsFinish(double from, double to, double durationMs) { ge().borderBoundsFinish(w.dimension(), from, to, durationMs); }
        });
    }

    private volatile org.domi.furnace.server.world.WorldManager worldManager;

    /** 다중 월드 관리자(추가 월드 만들기·내리기). 서버 본체 없이(시험)는 null. */
    public org.domi.furnace.server.world.WorldManager worldManager() { return worldManager; }

    /** 관리자를 붙이고 서버 쪽 고리(레벨 서비스·플러그인 이벤트·W2 차원 타입)를 건다. */
    public void worldManager(org.domi.furnace.server.world.WorldManager m) {
        this.worldManager = m;
        m.hooks(new org.domi.furnace.server.world.WorldManager.Hooks() {
            @Override public void attach(World w) { attachWorld(w); }
            @Override public void loaded(World w) { pluginHost.worldLoaded(w); }
            @Override public boolean beforeUnload(World w, boolean save) { return pluginHost.worldUnloading(w, save); }
            @Override public void detached(World w) {
                pluginHost.worldDetached(w);
                explorerBackends.remove(w);   // 내린 월드의 생성기를 붙잡지 않는다
            }
            @Override public org.domi.furnace.api.worldgen.DimensionTypeDefinition pluginDimensionType(String key) {
                return pluginHost.pluginDimensionType(key);
            }
            @Override public org.domi.furnace.api.worldgen.ChunkGenerationHooks generationHooks(String key) {
                return pluginHost.generationHooks(key);
            }
            @Override public org.domi.furnace.api.storage.WorldStorageProvider worldStorage(String key) {
                return pluginHost.worldStorage(key);
            }
        });
    }

    /** 그 차원의 월드(없으면 null). 오버월드는 world(). */
    public World world(String dimension) {
        if (world.dimension().equals(dimension)) return world;
        var d = dimensions;
        return d == null ? null : d.get(dimension);
    }

    /** 모든 차원 월드(오버월드 먼저). */
    /** 실행 중 바꾼 시뮬레이션 거리(-1 = server.properties 값). */
    private volatile int simulationDistanceOverride = -1;

    /** 지금 시뮬레이션 거리(바닐라 PlayerList.getSimulationDistance). */
    public int simulationDistance() {
        int o = simulationDistanceOverride;
        return o >= 0 ? o : settings.get().simulationDistance;
    }

    /** 서버 기본 시야 거리(server.properties 또는 {@link #setViewDistance}). -1 이면 오버월드 값(서버 본체 없이 만든 시험). */
    private volatile int serverViewDistance = -1;

    /** 지금 서버 기본 시야 거리 — 월드별로 따로 정한 값은 {@link World#viewDistance()}. */
    public int viewDistance() {
        int v = serverViewDistance;
        return v >= 0 ? v : worlds().get(0).viewDistance();
    }

    /**
     * 바닐라 PlayerList.setViewDistance: 모든 플레이어에게 set_chunk_cache_radius 를 보내고 모든 차원의 시야 거리를 바꾼다(월드별로 정한 값도 덮는다 — Paper 와 같다).
     * 플레이어가 받는 거리는 새 값과 클라이언트 렌더 거리의 최솟값으로 다시 잡힌다(다음 틱부터 청크를 더 보내거나 내린다).
     * 값은 2~32 로 자른다(ChunkMap.setServerViewDistance). 어느 스레드에서 불러도 된다(호출끼리는 직렬화).
     */
    public synchronized void setViewDistance(int vd) {   // 동시 호출이 섞이면 월드 값과 클라이언트에 보낸 값이 어긋난다 — 한 번에 하나
        int v = clampDistance(vd);
        serverViewDistance = v;
        for (World w : worlds()) w.viewDistance(v);
        for (Player p : players()) applyPlayerDistances(p, true, false);
    }

    /** 바닐라 PlayerList.setSimulationDistance: 모든 플레이어에게 set_simulation_distance 를 보낸다. region 은 다음 틱부터 새 값을 쓴다. 2~32 로 자른다. 월드별 값도 덮는다. */
    public synchronized void setSimulationDistance(int sd) {
        simulationDistanceOverride = clampDistance(sd);
        for (World w : worlds()) w.simulationDistance(-1);
        for (Player p : players()) applyPlayerDistances(p, false, true);
    }

    /** Paper World#setViewDistance: 이 월드에만(2~32 로 자른다). 이 월드에 있는 플레이어에게 바뀐 반경을 알린다. 아무 스레드. */
    public synchronized void setViewDistance(World w, int vd) {
        w.viewDistance(vd);
        applyWorldDistances(w);
    }

    /** Paper World#setSimulationDistance: 이 월드에만(2~32 로 자른다, 음수면 서버 값을 따른다). 아무 스레드. */
    public synchronized void setSimulationDistance(World w, int sd) {
        w.simulationDistance(sd);
        applyWorldDistances(w);
    }

    /** Paper World#setSendViewDistance: 이 월드에서 청크를 보내는 거리의 상한(음수면 정하지 않음 = 시야 거리만큼). 아무 스레드. */
    public synchronized void setSendViewDistance(World w, int vd) {
        w.sendViewDistance(vd);
        applyWorldDistances(w);
    }

    private void applyWorldDistances(World w) {
        for (Player p : players()) if (playerWorld(p) == w) applyPlayerDistances(p, false, false);
    }

    private static int clampDistance(int chunks) {
        return Math.clamp(chunks, org.domi.furnace.server.config.Config.MIN_VIEW_DISTANCE, org.domi.furnace.server.config.Config.MAX_VIEW_DISTANCE);
    }

    /** 플레이어가 있는 월드(그 사이 내렸으면 오버월드). */
    public World playerWorld(Player p) {
        World w = world(p.dimension());
        return w == null ? world : w;
    }

    /** furnace.yml view 묶음(furnace.properties 의 view-distance.&lt;월드 이름&gt; 등을 이어받는다)의 거리를 그 월드에 단다 — 정하지 않은 월드는 서버 값. */
    private void configuredDistances(World w) { configuredDistances(w, java.util.Set.copyOf(GameKeys.all())); }

    private synchronized void configuredDistances(World w, java.util.Set<GameKey> changed) {
        var g = w.game();
        if (changed.contains(GameKeys.VIEW_DISTANCE)) {
            int v = g.i(GameKeys.VIEW_DISTANCE);
            w.viewDistance(v < 0 ? viewDistance() : v);
        }
        if (changed.contains(GameKeys.SIMULATION_DISTANCE)) w.simulationDistance(g.i(GameKeys.SIMULATION_DISTANCE));
        if (changed.contains(GameKeys.SEND_VIEW_DISTANCE)) w.sendViewDistance(g.i(GameKeys.SEND_VIEW_DISTANCE));
    }

    /** 도는 중에 furnace.yml 값이 바뀌면 그 월드에 옮긴다(기동 때 한 번 건다). 바뀐 키만 — 플러그인이 월드에 직접 정한 다른 거리는 남는다. */
    public void followGameSettings() {
        org.domi.furnace.server.config.game.GameSettings.current().onChange(c -> {
            for (World w : worlds()) {
                if (!worldName(w).equals(c.world())) continue;
                configuredDistances(w, c.keys());
                applyWorldDistances(w);
                w.gameChanged();
            }
        });
    }

    /**
     * 플레이어·월드·서버 거리가 바뀐 뒤 보내는 거리 상한({@link World#sendLimit})과 시뮬레이션 거리({@link World#tickDistance})를 다시 잡고, 바뀐 것만
     * (force 면 늘) set_chunk_cache_radius·set_simulation_distance 로 알린다. region 은 다음 틱에 추적 범위를 다시 잡는다. 아무 스레드.
     */
    public void applyPlayerDistances(Player p, boolean forceRadius, boolean forceSimulation) {
        synchronized (p.distanceLock) {   // 월드를 옮기는 쪽(ConnectionHandler.enterDistances)도 같은 잠금 안에서 차원과 상한을 함께 바꾼다
            World w = playerWorld(p);
            int limit = w.sendLimit(p), tick = w.sentTickDistance(p);
            boolean radius = forceRadius || limit != p.sendCap(), simulation = forceSimulation || tick != p.sentTickDistance();
            p.sendCap(limit);
            p.sentTickDistance(tick);
            if (radius) p.send(new org.domi.furnace.server.net.protocol.play.SetChunkCacheRadius(limit));
            if (simulation) p.send(new org.domi.furnace.server.net.protocol.play.SetSimulationDistance(tick));
        }
    }

    /** furnace.properties bungeecord — 플러그인 API 가 알려 준다(Spigot SpigotConfig.bungee). 기동 때 한 번 정한다. */
    private volatile boolean bungeeCordForwarding;

    public void bungeeCordForwarding(boolean on) { this.bungeeCordForwarding = on; }

    public boolean bungeeCordForwarding() { return bungeeCordForwarding; }

    private volatile String pluginUpdateFolder = "update";

    public void pluginUpdateFolder(String folder) { this.pluginUpdateFolder = folder; }

    public String pluginUpdateFolder() { return pluginUpdateFolder; }

    public long connectionThrottleMillis() {
        if (bungeeCordForwarding || !velocitySecret.isEmpty()) return -1;
        return connectionLimits.reconnectThrottle();
    }

    /** furnace.properties velocity-secret(빈 값이면 꺼짐) — 플러그인 호환 계층의 Paper 전역 설정이 비춘다. 기동 때 한 번 정한다. */
    private volatile String velocitySecret = "";
    /** furnace.properties 접속 방어·길이 제한 — 위와 같다. */
    private volatile org.domi.furnace.server.net.ConnectionLimits connectionLimits = org.domi.furnace.server.net.ConnectionLimits.DEFAULT;

    public void proxyAndLimits(String velocitySecret, org.domi.furnace.server.net.ConnectionLimits limits) {
        this.velocitySecret = java.util.Objects.requireNonNull(velocitySecret, "velocitySecret");
        this.connectionLimits = java.util.Objects.requireNonNull(limits, "limits");
    }

    public String velocitySecret() { return velocitySecret; }

    public org.domi.furnace.server.net.ConnectionLimits connectionLimits() { return connectionLimits; }

    public List<World> worlds() {
        var d = dimensions;
        return d == null ? List.of(world) : d.all();
    }

    /**
     * 오버월드가 아닌 차원의 블록 레벨 서비스: 차원 타입(높이·하늘빛·초고온), 그 차원의 접속자, 날씨 없음(하늘빛이 없으면 비 세기가
     * 늘 0 — 바닐라 advanceWeatherCycle), 그 차원의 바이옴·전리품 월드. 게임룰·시간·날씨·스폰·난이도는 그 월드 것(추가 월드는 자기 level.dat,
     * 네더·엔드는 갈라지지 않았으면 오버월드 것 — 바닐라 DerivedLevelData). 나머지는 오버월드와 같다.
     */
    private final class DimensionServices extends org.domi.furnace.server.block.LevelServices.Delegating {
        private final World w;
        private final org.domi.furnace.server.loot.LootWorld lw;

        DimensionServices(World w) {
            super(levelServices);
            this.w = w;
            this.lw = lootWorldFor(w);
        }

        private boolean sky() { return w.dimensionType().hasSkyLight(); }

        @Override public boolean pvp() { return w.toggles().pvp(settings.get().pvp); }
        @Override public org.domi.furnace.server.world.WorldToggles toggles() { return w.toggles(); }
        @Override public org.domi.furnace.server.config.game.GameValues game() { return w.game(); }
        @Override public boolean spawnMonsters() { return w.toggles().spawnMonsters(settings.get().spawnMonsters); }
        @Override public boolean spawnAnimals() { return w.toggles().spawnAnimals(true); }

        @Override public String dimension() { return w.dimension(); }
        @Override public void unpackContainerLoot(Object container) { unpackContainerLootIn(w, container); }
        @Override public void unpackContainerLootForced(Object container) {
            if (container instanceof org.domi.furnace.server.block.entity.ContainerBlockEntity c) unpackLoot(w, c, null, true);
            else unpackContainerLootIn(w, container);
        }
        @Override public boolean runSignCommand(Player player, int x, int y, int z, boolean front, String command) {
            return signCommand(w, player, x, y, z, front, command);
        }
        @Override public void resolveSignLines(org.domi.furnace.server.block.BlockLevel level, int x, int y, int z, java.util.List<org.domi.furnace.api.text.Text> lines,
                                               java.util.function.BiConsumer<org.domi.furnace.server.block.BlockLevel, java.util.List<org.domi.furnace.api.text.Text>> apply) {
            ServerCore.this.resolveSignLines(w, level, x, y, z, lines, apply);
        }
        @Override public void resolveLecternBook(org.domi.furnace.server.block.BlockLevel level, int x, int y, int z, ItemStack book,
                                                 java.util.function.BiConsumer<org.domi.furnace.server.block.BlockLevel, ItemStack> apply) {
            ServerCore.this.resolveLecternBook(w, level, x, y, z, book, apply);
        }
        @Override public void runBlockCommand(org.domi.furnace.server.block.BlockCommandSink sink, String command, java.util.function.IntConsumer done) {
            ServerCore.this.runBlockCommand(w, sink, command, done);
        }
        @Override public boolean ultraWarm() { return w.dimensionType().ultraWarm(); }
        @Override public int difficulty() { return difficultyOf(w).get().id(); }   // Paper: 월드마다 level.dat 난이도
        @Override public boolean withinBorder(int x, int z) { return w.border().isWithinBounds(x, z); }   // 이 차원의 보더(네더는 중심 1/8)
        @Override public double[] borderBounds() { return bounds(w.border()); }
        @Override public boolean hasSkyLight() { return sky(); }
        @Override public int skyDarken() { return w.skyDarkenCached(); }
        @Override public boolean gameRule(String name) { return w.gameRules().getBoolean(name); }
        @Override public int gameRuleInt(String name) { return w.gameRules().getInt(name); }
        @Override public long dayTime() { return w.clock().dayTime(); }
        @Override public long gameTime() { return w.clock().gameTime(); }
        @Override public int[] sharedSpawnPos() {
            var sp = w.defaultSpawn();
            return new int[] {sp.x(), sp.y(), sp.z()};
        }
        @Override public org.domi.furnace.server.world.SpawnPoint respawnPoint() {
            var sp = w.defaultSpawn();
            return sp.dimension() != null ? sp : new org.domi.furnace.server.world.SpawnPoint(sp.x(), sp.y(), sp.z(), sp.yaw(), sp.pitch(), w.dimension());
        }
        @Override public String endExitDimension() { return w.isExtraWorld() ? "minecraft:overworld" : levelData.spawnDimension; }
        @Override public org.domi.furnace.server.world.DimensionType dimensionType() { return w.dimensionType(); }
        @Override public boolean isRaining() { return sky() && !w.dimensionType().hasCeiling() && w.clock().isRaining(); }
        @Override public boolean isThundering() { return sky() && !w.dimensionType().hasCeiling() && w.clock().isThundering(); }
        @Override public float rainLevel() { return sky() ? w.clock().rainLevel() : 0f; }
        @Override public float rainLevel(float delta) { return sky() ? w.clock().rainLevel(delta) : 0f; }
        @Override public float thunderLevel(float delta) { return sky() ? w.clock().thunderLevel(delta) : 0f; }
        @Override public float thunderLevel() { return sky() ? w.clock().thunderLevel() : 0f; }
        @Override public void forEachPlayer(java.util.function.Consumer<Player> c) { w.forEachPlayerHere(c); }
        @Override public void forEachConnectedPlayer(java.util.function.Consumer<Player> c) { w.forEachConnectedPlayerHere(c); }
        @Override public void forEachServerPlayer(java.util.function.Consumer<Player> c) { for (Player p : players()) c.accept(p); }
        @Override public Player onlinePlayer(UUID id) { return w.onlinePlayer(id); }
        @Override public org.domi.furnace.server.world.PlayerRoster.Level playerIndex() { return w.playerIndex(); }
        @Override public org.domi.furnace.server.block.LevelServices.DimensionTravel dimensionTravel() { return w.travelService(); }
        @Override public String biomeAt(int x, int y, int z) { return lw.biomeAt(x, y, z); }
        @Override public boolean biomeIs(int x, int y, int z, String tag) {
            String b = lw.biomeAt(x, y, z);
            var dp = dataPacks;
            return b != null && dp != null && dp.loot() != null && dp.loot().registries().tag("minecraft:worldgen/biome", tag).contains(b);
        }
        @Override public java.util.List<ItemStack> blockDrops(String lootTable, int state, double x, double y, double z, ItemStack tool, Object entity,
                                                              Float explosionRadius, java.util.Map<String, Object> blockEntity) {
            return ServerCore.this.blockDrops(lw, lootTable, state, x, y, z, tool, entity, explosionRadius, blockEntity);
        }
        @Override public java.util.List<ItemStack> entityDrops(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z,
                org.domi.furnace.server.loot.LootDamageSource source, Player lastPlayer, long seed) {
            return ServerCore.this.entityDrops(lw, lootTable, self, x, y, z, source, lastPlayer, seed);
        }
        @Override public java.util.List<ItemStack> fishingLoot(org.domi.furnace.server.loot.LootEntity hook, double x, double y, double z, ItemStack tool,
                                                               float luck) {
            return ServerCore.this.fishingLoot(lw, hook, x, y, z, tool, luck);
        }
        @Override public java.util.List<ItemStack> giftLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z) {
            return ServerCore.this.giftLoot(lw, lootTable, self, x, y, z);
        }
        @Override public java.util.List<ItemStack> shearingLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z,
                                                                ItemStack tool) {
            return ServerCore.this.giftLoot(lw, lootTable, self, x, y, z, tool);
        }
        @Override public java.util.concurrent.CompletableFuture<org.domi.furnace.api.text.Text> resolveBookText(Object player, org.domi.furnace.api.text.Text text) {
            return ServerCore.this.resolveBookText(player, text);
        }
        @Override public java.util.List<ItemStack> lootItems(String lootTable, double[] origin, org.domi.furnace.server.loot.LootEntity thisEntity,
                float luck, long seed, org.domi.furnace.server.block.RandomSource random) {
            return ServerCore.this.lootItems(lw, lootTable, origin, thisEntity, luck, null, seed, random);
        }

        @Override public java.util.List<ItemStack> vaultLoot(String lootTable, double[] origin, org.domi.furnace.server.loot.LootEntity thisEntity, float luck, ItemStack tool) {
            return ServerCore.this.lootItems(lw, lootTable, origin, thisEntity, luck, tool, 0L, null);
        }

        @Override public java.util.List<ItemStack> archaeologyLoot(String lootTable, long seed, double x, double y, double z, Object player, float luck, ItemStack tool) {
            return ServerCore.this.archaeologyLoot(lw, lootTable, seed, x, y, z, player, luck, tool);
        }
    }

    /**
     * 표지판 run_command 클릭(SignBlockEntity.executeClickCommandsIfPresent) — Paper 1.21.1 처럼 앞에 '/' 를 붙여 콘솔에 "issued server command" 를 남기고
     * PlayerSignCommandPreprocessEvent(PlayerCommandPreprocessEvent 하위)를 부른다. 취소되면 돌리지 않고 false, 아니면 (바뀐) 명령을 표지판 소스(권한 2)로
     * 전역 스레드에서 돌린다 — 실행 권한은 바닐라 그대로다. 표지판의 region 스레드에서 불린다.
     */
    boolean signCommand(World w, Player player, int x, int y, int z, boolean front, String command) {
        String message = command.startsWith("/") ? command : "/" + command;
        if (player != null) {
            if (org.domi.furnace.server.config.PaperSettings.current().logCommands()) {
                log.info("{} issued server command: {}", player.name(), message);
            }
            var events = pluginHost == null ? null : events();
            if (events != null && events.hasSubscribers(org.domi.furnace.api.event.player.PlayerSignCommandPreprocessEvent.class)) {
                var ev = events.call(new org.domi.furnace.api.event.player.PlayerSignCommandPreprocessEvent(pluginHost.player(player), message,
                        w.dimension(), new org.domi.furnace.api.world.BlockPos(x, y, z), front));
                if (ev.isCancelled()) return false;
                message = ev.message();
            }
        }
        String run = message;
        commands().inbox().execute(() -> commands().performPrefixedCommand(
                org.domi.furnace.server.command.CommandSource.sign(ServerCore.this, player, x, y, z), run));
        return true;
    }

    /**
     * SignBlockEntity.loadLine(레벨이 서버 레벨일 때): 표지판 소스(플레이어 없음·이름 "Sign"·권한 2·칸 가운데·그 월드)로 줄마다 updateForEntity(…, null).
     * 명령 오류(CommandSyntaxException)면 원래 줄. 표지판의 region 스레드에서 불린다. 플레이어·점수판·저장소만 쓰면 그 자리에서 끝나 apply 를 바로 부르고,
     * 일반 엔티티를 찾는 선택자(@e)·엔티티 NBT 는 다른 region 에서 읽어야 하므로 끝난 뒤 그 칸의 주인 region 에서 apply 를 부른다(바닐라는 동기).
     */
    void resolveSignLines(World w, org.domi.furnace.server.block.BlockLevel level, int x, int y, int z,
                          java.util.List<org.domi.furnace.api.text.Text> lines,
                          java.util.function.BiConsumer<org.domi.furnace.server.block.BlockLevel, java.util.List<org.domi.furnace.api.text.Text>> apply) {
        var source = org.domi.furnace.server.command.CommandSource.sign(this, w, x, y, z);
        java.util.List<java.util.concurrent.CompletableFuture<org.domi.furnace.api.text.Text>> fs = new java.util.ArrayList<>(lines.size());
        for (org.domi.furnace.api.text.Text line : lines) {
            java.util.concurrent.CompletableFuture<org.domi.furnace.api.text.Text> f;
            try {
                f = org.domi.furnace.server.command.ComponentUtils.resolve(source, line, null);
            } catch (RuntimeException e) {
                f = java.util.concurrent.CompletableFuture.failedFuture(e);
            }
            fs.add(f.exceptionally(e -> {
                Throwable c = e instanceof java.util.concurrent.CompletionException && e.getCause() != null ? e.getCause() : e;
                if (!(c instanceof org.domi.furnace.server.command.brigadier.CommandSyntaxException)) log.warn(Lang.t("core.sign-text-failed", x, y, z), c);
                return line;
            }));
        }
        var all = java.util.concurrent.CompletableFuture.allOf(fs.toArray(new java.util.concurrent.CompletableFuture[0]));
        java.util.function.Supplier<java.util.List<org.domi.furnace.api.text.Text>> out = () -> fs.stream().map(java.util.concurrent.CompletableFuture::join).toList();
        if (all.isDone()) {
            apply.accept(level, out.get());
            return;
        }
        all.whenComplete((v, e) -> w.runAtChunk(new org.domi.furnace.server.world.ChunkPos(x >> 4, z >> 4), r -> apply.accept(r.level(), out.get())));
    }

    /**
     * LecternBlockEntity.resolveBook: 독서대 소스(플레이어 없음·"Lectern"·권한 2·칸 가운데)로 서명된 책 쪽의 글을 푼다. 푼 책은 apply 로(끝난 쪽이
     * 다른 region 의 엔티티를 읽었으면 그 칸의 주인 region 에서).
     */
    void resolveLecternBook(World w, org.domi.furnace.server.block.BlockLevel level, int x, int y, int z, ItemStack book,
                            java.util.function.BiConsumer<org.domi.furnace.server.block.BlockLevel, ItemStack> apply) {
        var source = org.domi.furnace.server.command.CommandSource.lectern(this, w, x, y, z);
        var f = org.domi.furnace.server.block.ItemUse.resolveBookStack(book, t -> {
            try {
                return org.domi.furnace.server.command.ComponentUtils.resolve(source, t, null);
            } catch (RuntimeException e) {
                return java.util.concurrent.CompletableFuture.failedFuture(e);
            }
        });
        if (f.isDone()) {
            apply.accept(level, f.join());
            return;
        }
        f.whenComplete((out, e) -> { if (out != null) w.runAtChunk(new org.domi.furnace.server.world.ChunkPos(x >> 4, z >> 4), r -> apply.accept(r.level(), out)); });
    }

    /** 바닐라 BlockBehaviour.getDrops: 표가 비었으면 빈 목록, 아니면 random_sequence 난수로 평가하고 최대 스택으로 나눈다. */
    java.util.List<ItemStack> blockDrops(String lootTable, int state, double x, double y, double z, ItemStack tool, Object entity, Float explosionRadius,
                                         java.util.Map<String, Object> blockEntity) {
        return blockDrops(lootWorld, lootTable, state, x, y, z, tool, entity, explosionRadius, blockEntity);
    }

    java.util.List<ItemStack> blockDrops(org.domi.furnace.server.loot.LootWorld lootWorld, String lootTable, int state, double x, double y, double z,
                                         ItemStack tool, Object entity, Float explosionRadius, java.util.Map<String, Object> blockEntity) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null || lootTable == null || lootTable.equals("minecraft:empty")) return java.util.List.of();
        var loot = dp.loot();
        var table = loot.table(lootTable);
        var params = new org.domi.furnace.server.loot.LootParams()
                .with(org.domi.furnace.server.loot.LootParams.ORIGIN, new double[]{x, y, z})
                .with(org.domi.furnace.server.loot.LootParams.TOOL, lootStack(tool))
                .with(org.domi.furnace.server.loot.LootParams.BLOCK_STATE, lootBlockState(state))
                .with(org.domi.furnace.server.loot.LootParams.EXPLOSION_RADIUS, explosionRadius);
        if (entity instanceof Player p) params.with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, lootEntity(p));
        if (blockEntity != null) {
            params.with(org.domi.furnace.server.loot.LootParams.BLOCK_ENTITY, blockEntity);   // collectComponents(region 스레드에서 모은 것)
            if (org.domi.furnace.server.block.B.is(state, "decorated_pot")) params.sherds(blockEntity);   // DecoratedPotBlock.getDrops: 동적 드롭 minecraft:sherds
        }
        var ctx = table.context(loot, lootWorld, params, 0L);
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var s : table.getRandomItems(ctx)) {
            ItemStack is = dp.network().toItemStack(s);
            if (is != null && !is.isEmpty()) out.add(is);
        }
        return out;
    }

    /** 바닐라 LivingEntity.dropFromLootTable: 엔티티 표 평가(시드 0 이면 random_sequence/월드 난수). */
    java.util.List<ItemStack> entityDrops(String lootTable, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z,
            org.domi.furnace.server.loot.LootDamageSource source, Player lastPlayer, long seed) {
        return entityDrops(lootWorld, lootTable, self, x, y, z, source, lastPlayer, seed);
    }

    java.util.List<ItemStack> entityDrops(org.domi.furnace.server.loot.LootWorld lootWorld, String lootTable, org.domi.furnace.server.loot.LootEntity self,
            double x, double y, double z, org.domi.furnace.server.loot.LootDamageSource source, Player lastPlayer, long seed) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null || lootTable == null) return java.util.List.of();
        var loot = dp.loot();
        var table = loot.table(lootTable);
        var params = new org.domi.furnace.server.loot.LootParams()
                .with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, self)
                .with(org.domi.furnace.server.loot.LootParams.ORIGIN, new double[]{x, y, z})
                .with(org.domi.furnace.server.loot.LootParams.DAMAGE_SOURCE, source)
                .with(org.domi.furnace.server.loot.LootParams.ATTACKING_ENTITY, source.entity())
                .with(org.domi.furnace.server.loot.LootParams.DIRECT_ATTACKING_ENTITY, source.directEntity());
        if (lastPlayer != null) {   // 바닐라 LivingEntity.dropFromLootTable: killedByPlayer 면 withLuck(lastHurtByPlayer.getLuck())
            var lastEntity = lootEntity(lastPlayer);
            params.with(org.domi.furnace.server.loot.LootParams.LAST_DAMAGE_PLAYER, lastEntity).luck(lastEntity.luck());
        }
        var ctx = table.context(loot, lootWorld, params, seed);
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var st : table.getRandomItems(ctx)) {
            ItemStack is = dp.network().toItemStack(st);
            if (is != null && !is.isEmpty()) out.add(is);
        }
        return out;
    }

    /** 바닐라 FishingHook.retrieve: gameplay/fishing 을 FISHING 문맥으로(random_sequence 난수). */
    java.util.List<ItemStack> fishingLoot(org.domi.furnace.server.loot.LootEntity hook, double x, double y, double z, ItemStack tool, float luck) {
        return fishingLoot(lootWorld, hook, x, y, z, tool, luck);
    }

    java.util.List<ItemStack> fishingLoot(org.domi.furnace.server.loot.LootWorld lootWorld, org.domi.furnace.server.loot.LootEntity hook,
            double x, double y, double z, ItemStack tool, float luck) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return java.util.List.of();
        var loot = dp.loot();
        var table = loot.table("minecraft:gameplay/fishing");
        var params = org.domi.furnace.server.loot.LootParams.fishing(new double[]{x, y, z}, lootStack(tool), hook, luck);
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var st : table.getRandomItems(table.context(loot, lootWorld, params, 0L))) {
            ItemStack is = dp.network().toItemStack(st);
            if (is != null && !is.isEmpty()) out.add(is);
        }
        return out;
    }

    /** 바닐라 BrushableBlockEntity.unpackLootTable: 표를 ARCHAEOLOGY 문맥(origin, this_entity, tool, luck)과 시드로 평가(최대 스택으로 나눈다). */
    java.util.List<ItemStack> archaeologyLoot(org.domi.furnace.server.loot.LootWorld lootWorld, String lootTable, long seed, double x, double y, double z,
            Object player, float luck, ItemStack tool) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return java.util.List.of();
        var loot = dp.loot();
        var table = loot.table(lootTable);
        var params = new org.domi.furnace.server.loot.LootParams()
                .with(org.domi.furnace.server.loot.LootParams.ORIGIN, new double[]{x, y, z}).luck(luck);
        params.with(org.domi.furnace.server.loot.LootParams.TOOL, lootStack(tool));
        if (player instanceof Player p) params.with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, lootEntity(p));
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var st : table.getRandomItems(table.context(loot, lootWorld, params, seed))) {
            ItemStack is = dp.network().toItemStack(st);
            out.add(is == null ? ItemStack.EMPTY : is);
        }
        return out;
    }

    /** 바닐라 ComponentUtils.updateForEntity(createCommandSourceStack, 쪽, player, 0) — 서명된 책을 펼칠 때 쪽마다. */
    java.util.concurrent.CompletableFuture<org.domi.furnace.api.text.Text> resolveBookText(Object player, org.domi.furnace.api.text.Text text) {
        if (!(player instanceof Player p)) return java.util.concurrent.CompletableFuture.completedFuture(text);
        try {
            return org.domi.furnace.server.command.ComponentUtils.resolve(org.domi.furnace.server.command.CommandSource.player(this, p), text, p);
        } catch (RuntimeException e) {
            return java.util.concurrent.CompletableFuture.failedFuture(e);
        }
    }

    /** 바닐라 GiveGiftToHero.getItemToThrow: 표를 GIFT 문맥(origin, this_entity)으로 평가. */
    java.util.List<ItemStack> giftLoot(org.domi.furnace.server.loot.LootWorld lootWorld, String lootTable, org.domi.furnace.server.loot.LootEntity self,
            double x, double y, double z) {
        return giftLoot(lootWorld, lootTable, self, x, y, z, null);
    }

    /** tool 이 있으면 가위질 문맥(origin, this_entity, tool). */
    private java.util.List<ItemStack> giftLoot(org.domi.furnace.server.loot.LootWorld lootWorld, String lootTable, org.domi.furnace.server.loot.LootEntity self,
            double x, double y, double z, ItemStack tool) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return java.util.List.of();
        var loot = dp.loot();
        var table = loot.table(lootTable);
        var params = new org.domi.furnace.server.loot.LootParams()
                .with(org.domi.furnace.server.loot.LootParams.ORIGIN, new double[]{x, y, z})
                .with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, self);
        if (tool != null) params.with(org.domi.furnace.server.loot.LootParams.TOOL, lootStack(tool));
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var st : table.getRandomItems(table.context(loot, lootWorld, params, 0L))) {
            ItemStack is = dp.network().toItemStack(st);
            if (is != null && !is.isEmpty()) out.add(is);
        }
        return out;
    }

    /**
     * 일반 전리품 평가: origin·this_entity·luck. 난수는 seed(0 아님) → 넘겨 준 레벨 난수 → 표의 random_sequence/월드 난수 순.
     * 바닐라 LootTable.getRandomItems(params[, seed | random]) — 최대 스택으로 나눈다.
     */
    java.util.List<ItemStack> lootItems(org.domi.furnace.server.loot.LootWorld lootWorld, String lootTable, double[] origin,
            org.domi.furnace.server.loot.LootEntity thisEntity, float luck, ItemStack tool, long seed, org.domi.furnace.server.block.RandomSource random) {
        var dp = dataPacks;
        if (dp == null || dp.loot() == null) return java.util.List.of();
        var loot = dp.loot();
        var table = loot.table(lootTable);
        var params = new org.domi.furnace.server.loot.LootParams().luck(luck);
        if (origin != null) params.with(org.domi.furnace.server.loot.LootParams.ORIGIN, origin);
        if (thisEntity != null) params.with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, thisEntity);
        if (tool != null) params.with(org.domi.furnace.server.loot.LootParams.TOOL, lootStack(tool));
        org.domi.furnace.server.loot.LootContext ctx = seed == 0L && random != null
                ? new org.domi.furnace.server.loot.LootContext(loot, lootWorld, params, new org.domi.furnace.server.loot.LegacyNoiseRandom(random))
                : table.context(loot, lootWorld, params, seed);
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var st : table.getRandomItems(ctx)) {
            ItemStack is = dp.network().toItemStack(st);
            if (is != null && !is.isEmpty()) out.add(is);
        }
        return out;
    }

    /** 블록 상태 → 전리품 블록 상태(블록 이름과 전체 속성). */
    public static org.domi.furnace.server.loot.LootBlockState lootBlockState(int state) {
        var blocks = org.domi.furnace.server.block.Blocks.get();
        java.util.Map<String, String> props = new java.util.LinkedHashMap<>();
        for (var p : blocks.propsOf(blocks.blockOf(state))) props.put(p.name(), p.valueName(state));
        return new org.domi.furnace.server.loot.LootBlockState(blocks.name(blocks.blockOf(state)), props);
    }

    /** 서버 아이템 → 전리품 스택(공개판 — 발전 과제 사건용). */
    public static org.domi.furnace.server.loot.LootStack lootStackOf(ItemStack s) { return lootStack(s); }

    /** 서버 아이템 → 전리품 스택(컴포넌트 패치까지). */
    private static org.domi.furnace.server.loot.LootStack lootStack(ItemStack s) {
        if (s == null || s.isEmpty()) return org.domi.furnace.server.loot.LootStack.empty();
        String name = org.domi.furnace.server.item.ItemContext.name("minecraft:item", s.itemId());
        return name == null ? org.domi.furnace.server.loot.LootStack.empty()
                : org.domi.furnace.server.loot.LootStack.of(name, s.count(), s.patch().entries());
    }

    /** 플레이어 생존 상태가 쓰는 서버 쪽 정보·브로드캐스트. */
    public org.domi.furnace.server.entity.PlayerVitals.Env vitalsEnv() { return vitalsEnv; }

    /** 바닐라 DedicatedServer.enforceSecureProfile: 설정이 켜져 있고 온라인 모드이며 Mojang 프로필 키를 검증할 수 있을 때. */
    public boolean enforceSecureProfile() {
        var p = settings.get();
        return p.enforceSecureProfile && p.onlineMode && servicesKeys.canValidateProfileKeys();
    }

    /** /stop 이 단계를 마친 뒤 JVM 을 끝낼 함수. */
    public void onHalt(java.util.function.IntConsumer exit) { this.haltExit = exit; }

    /** /stop 이 JVM 을 끝내기 전에 돌 종료 단계(JVM 종료 훅과 같은 객체 — 한 번만 돈다). */
    public void shutdownSequence(ShutdownSequence seq) { this.shutdownSequence = seq; }

    public void onSaveAll(SaveAll s) { this.saveAll = s; }

    private volatile java.util.function.Function<org.domi.furnace.server.entity.DrivenPlayer, java.util.concurrent.CompletableFuture<Void>> drivenPlacer;

    /** 네트워크 서버가 플러그인이 만든 플레이어의 접속을 맡는다(기동 때 한 번). */
    public void onPlaceDriven(java.util.function.Function<org.domi.furnace.server.entity.DrivenPlayer, java.util.concurrent.CompletableFuture<Void>> placer) {
        this.drivenPlacer = placer;
    }

    public java.util.concurrent.CompletableFuture<Void> placeDriven(org.domi.furnace.server.entity.DrivenPlayer player) {
        var placer = drivenPlacer;
        if (placer == null) throw new IllegalStateException("the network server is not running");
        return placer.apply(player);
    }

    public void onSaveWorld(SaveWorld s) { this.saveWorld = s; }

    private volatile java.util.function.BooleanSupplier savingState = () -> false;
    /** 저장 진행 상태 공급자(FurnaceMain 이 저장 스레드의 상태를 건다). */
    public void onSavingState(java.util.function.BooleanSupplier s) { this.savingState = s; }
    /** 바닐라 MinecraftServer.isSaving: 저장(save-all·자동 저장·월드 저장)이 돌거나 줄에서 기다리는 동안 참. 아무 스레드. */
    public boolean isSaving() { return savingState.getAsBoolean(); }

    /** 다음 자동 저장(level.dat)이 돌 서버 틱 번호. 전역 스레드가 쓴다. */
    private volatile long nextAutosaveTick = Long.MAX_VALUE;
    public void nextAutosaveTick(long t) { this.nextAutosaveTick = t; }
    /** 바닐라 MinecraftServer.ticksUntilAutosave: 다음 자동 저장까지 남은 서버 틱(이미 때가 지났으면 0, 예약이 없으면 자동 저장 주기). 아무 스레드. */
    public int ticksUntilAutosave() {
        long next = nextAutosaveTick;
        if (next == Long.MAX_VALUE) return world.autosaveTicks();
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, next - serverTickCount));
    }

    /** Paper World#save: 그 월드만 저장을 시작한다(플레이어는 저장하지 않는다). 기다림은 저장 스레드에서. */
    public java.util.concurrent.CompletableFuture<Void> saveWorldAsync(World world) { return saveWorld.save(world); }

    /** 서버가 멈출 때: 머리 스킨 확인·몹 주인 이름 조회(전역)를 뗀다 — 멈춘 서버의 조회기가 남아 다음 서버·시험에서 쓰이지 않게. */
    public void closeProfileFill() {
        org.domi.furnace.server.item.ProfileFill.uninstall(profileFill);
        org.domi.furnace.server.players.MobOwners.uninstall(mobOwnerLookup);
    }

    /**
     * /stop — 새 "Server Shutdown Thread" 에서 종료 단계(플러그인 끄기·저장)를 다 돈 뒤 JVM 을 끝낸다. Paper 처럼 onDisable 이 JVM 종료 훅보다
     * 먼저 돌아야 플러그인이 자기 훅을 뗄 수 있다(H2 OnExitDatabaseCloser — 예전엔 exit 먼저라 LuckPerms 종료 때 NoClassDefFoundError).
     * 부른 스레드(전역·명령)에서 exit 하면 훅과 교착이라 따로 띄운다.
     */
    public void halt() { halt(0); }

    /** {@link #halt()} 를 그 종료 코드로(Furnace#shutdown(int)). */
    public void halt(int exitCode) {
        java.util.function.IntConsumer exit = haltExit;
        if (exit == null) return;
        ShutdownSequence.stopThread(() -> shutdownSequence, ignored -> exit.accept(exitCode)).start();
    }

    /**
     * 바닐라 saveEverything(suppressLogs, flush, forced=true) 을 시작한다. 플레이어 저장 요청·level.dat 값은 부른 스레드에서 바로 뜨고,
     * 기다림은 저장 스레드에서 한다 — /save-all 이 전역 스레드를 막지 않게(P-O14-10). flush 면 디스크 동기화까지 끝난 뒤 완료된다.
     */
    public java.util.concurrent.CompletableFuture<Void> saveAllAsync(boolean flush) { return saveAll.save(flush); }

    /** 끝날 때까지 기다리는 판(flush 없음). 유지보수 스레드 전용 — 전역·region 스레드에서 부르지 않는다. */
    public void saveAll() { saveAllAsync(false).join(); }

    public boolean autosaveEnabled() { return world.autosaveEnabled(); }

    public void autosaveEnabled(boolean v) { for (World w : worlds()) w.autosaveEnabled(v); }

    /** 접속 중(끊기지 않은) 플레이어. */
    public List<Player> players() {
        List<Player> out = new ArrayList<>();
        for (Player p : world.onlinePlayers()) if (!p.isDisconnected()) out.add(p);
        return out;
    }

    /**
     * 바닐라 PlayerList.getPlayerByName: 대소문자 무시. **접속 때의 이름**으로 찾는다(Paper/Spigot {@code playersByName} 은 접속 때 이름을 넣어 두고
     * 프로필 이름을 바꿔도 따라가지 않는다 — D2). 그래서 {@code getPlayerExact}·이름 선택자·{@code /ban 진짜이름} 이 닉네임·스킨 플러그인 뒤에도 그대로 된다.
     * Paper 의 퇴장 뒤 옛 이름 항목 누수는 따르지 않는다(접속자를 훑으므로 퇴장하면 사라진다).
     * 현재(프로필) 이름 앞부분 일치는 호환의 {@code Bukkit.getPlayer(이름)} 이 {@code Player.name()} 으로 따로 훑는다.
     */
    public Player playerByName(String name) {
        for (Player p : world.onlineArray()) if (!p.isDisconnected() && p.joinName().equalsIgnoreCase(name)) return p;
        return null;
    }

    public Player playerByUuid(UUID id) {
        Player[] src = world.onlineArray();
        ByUuid s = byUuid;
        if (s == null || s.source != src) {
            Map<UUID, Player> m = new HashMap<>(src.length * 2);
            for (Player p : src) m.putIfAbsent(p.uuid(), p);
            byUuid = s = new ByUuid(src, m);
        }
        Player p = s.map.get(id);
        if (p == null || !p.isDisconnected()) return p;
        // 같은 UUID 의 끊긴 접속이 목록에 아직 남았다 — 뒤에 새 접속이 있을 수 있어 순서대로 다시 본다
        for (Player q : src) if (!q.isDisconnected() && q.uuid().equals(id)) return q;
        return null;
    }

    /** 접속자 배열(접속·퇴장마다 다른 배열) 하나에 맞춘 UUID 색인. 경합하면 둘이 만들 수 있지만 내용이 같다. */
    private record ByUuid(Player[] source, Map<UUID, Player> map) {}

    private volatile ByUuid byUuid;

    /**
     * 퇴장으로 접속자 배열이 바뀐 뒤: 옛 배열에 맞춘 색인·목록을 놓는다. 다음에 찾을 때 어차피 다시 만들지만, 모두 나간 서버는 찾는 일이 없어
     * 그때까지 마지막 접속자들이 통째로 남는다.
     */
    public void dropStaleRoster() {
        ByUuid s = byUuid;
        if (s != null && s.source != world.onlineArray()) byUuid = null;
        pluginHost.dropStaleOnlineSnapshot();
    }

    /** 플레이어의 지금 게임 프로필(Paper getGameProfile) — op·화이트리스트·밴·권한은 엔티티 UUID 가 아니라 이것으로 본다. */
    public static GameProfile profileOf(Player p) { return p.profile(); }

    private final java.util.List<java.util.function.Consumer<Text>> consoleListeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** 콘솔 메시지 구독(RCON·테스트·플러그인 콘솔). */
    public void addConsoleListener(java.util.function.Consumer<Text> l) { consoleListeners.add(l); }

    /** 콘솔(서버 로그)로 보내는 메시지 — 바닐라 MinecraftServer.sendSystemMessage. */
    public void sendSystemMessage(Text message) {
        log.info("{}", new org.domi.furnace.server.log.ConsoleText(message));
        for (var l : consoleListeners) l.accept(message);
    }

    /** 모든 플레이어 + 콘솔(바닐라 PlayerList.broadcastSystemMessage). */
    public void broadcastSystemMessage(Text message, boolean overlay) {
        sendSystemMessage(message);
        for (Player p : players()) p.sendSystemMessage(message, overlay);
    }

    /** 바닐라 MinecraftServer.logChatMessage — "[Not Secure] <이름> 내용" 처럼 장식한 문장을 로그에. */
    public void logChatMessage(Text content, org.domi.furnace.server.chat.ChatType.Bound bound, String tag) {
        String s = bound.decorate(content).getString();
        if (tag != null) log.info("[{}] {}", tag, s);
        else log.info("{}", s);
        Text line = tag != null ? Text.text("[" + tag + "] " + s) : Text.text(s);
        for (var l : consoleListeners) l.accept(line);
    }

    /** 바닐라 PlayerList.broadcastChatMessage — 서명 신뢰 여부로 로그 태그를 정하고 모든 플레이어에게 보낸다. */
    public void broadcastChatMessage(org.domi.furnace.server.chat.PlayerChatMessage message, Player sender,
                                     org.domi.furnace.server.chat.ChatType.Bound bound) {
        broadcastChatMessage(message, sender, bound, null);
    }

    /** recipients 가 null 이 아니면 그 UUID 의 플레이어에게만 보낸다(플러그인이 받는 사람을 걸렀을 때). 콘솔 로그는 늘 남는다. */
    public void broadcastChatMessage(org.domi.furnace.server.chat.PlayerChatMessage message, Player sender,
                                     org.domi.furnace.server.chat.ChatType.Bound bound, java.util.Set<UUID> recipients) {
        boolean trusted = message.hasSignature() && !message.hasExpiredServer(java.time.Instant.now());
        logChatMessage(message.decoratedContent(), bound, trusted ? null : "Not Secure");
        for (Player p : players()) if (recipients == null || recipients.contains(p.uuid())) sendChatMessage(p, message, false, bound);
    }

    /**
     * chat.unsigned-as-system: 서명 없는 시스템 메시지로 보낸다 — 클라이언트가 신고 대상으로 잡지 않는다. 채팅을 보는 설정인 플레이어에게만.
     */
    public void broadcastChatAsSystem(org.domi.furnace.server.chat.PlayerChatMessage message,
                                      org.domi.furnace.server.chat.ChatType.Bound bound) {
        broadcastChatAsSystem(message, bound, null);
    }

    public void broadcastChatAsSystem(org.domi.furnace.server.chat.PlayerChatMessage message,
                                      org.domi.furnace.server.chat.ChatType.Bound bound, java.util.Set<UUID> recipients) {
        logChatMessage(message.decoratedContent(), bound, null);
        Text line = bound.decorate(message.decoratedContent());
        for (Player p : players()) {
            if (recipients != null && !recipients.contains(p.uuid())) continue;
            if (p.chat().acceptsChatMessages()) p.sendSystemMessage(line, false);
        }
    }

    /**
     * 플러그인 렌더러(AsyncChatEvent.renderer)로 받는 사람마다 줄을 만들어 서명 없는 시스템 메시지로 보낸다 — 채팅을 보는 설정인 플레이어에게만.
     * 콘솔 로그에는 콘솔을 받는 사람으로 한 번 렌더한다. 렌더러가 예외를 던지면 그 사람에게는 바닐라 서식으로 보낸다.
     */
    public void broadcastRenderedChat(Player sender, Text senderName, Text content, org.domi.furnace.api.event.player.ChatRenderer renderer) {
        broadcastRenderedChat(sender, senderName, content, renderer, null);
    }

    public void broadcastRenderedChat(Player sender, Text senderName, Text content, org.domi.furnace.api.event.player.ChatRenderer renderer,
                                      java.util.Set<UUID> recipients) {
        broadcastRenderedChat(sender, null, senderName, content, renderer, recipients);
    }

    /**
     * Paper ChatProcessor(렌더러가 바뀐 채팅): 받는 사람마다 렌더러 줄을 서명 안 된 내용으로 실은 서명 채팅, 채팅 타입 paper:raw(내용만).
     * message 가 null 이거나 paper:raw 가 레지스트리에 없거나 chat.unsigned-as-system 이면 서명 없는 시스템 메시지로 보낸다.
     */
    public void broadcastRenderedChat(Player sender, org.domi.furnace.server.chat.PlayerChatMessage message, Text senderName, Text content,
                                      org.domi.furnace.api.event.player.ChatRenderer renderer, java.util.Set<UUID> recipients) {
        var raw = org.domi.furnace.server.chat.ChatType.PAPER_RAW;
        boolean signed = message != null && raw.registered() && !org.domi.furnace.server.config.OperatorOptions.current().unsignedChatAsSystem();
        var bound = signed ? raw.bind(senderName) : null;
        var host = plugins();
        var source = host.player(sender);
        Text consoleLine;
        try {
            consoleLine = renderer.render(source, senderName, content, host.console());
        } catch (RuntimeException e) {
            log.warn(Lang.t("core.chat-renderer-console"), e);
            consoleLine = org.domi.furnace.api.event.player.ChatRenderer.vanilla().render(source, senderName, content, host.console());
        }
        log.info("{}", consoleLine.getString());
        for (var l : consoleListeners) l.accept(consoleLine);
        for (Player p : players()) {
            if (recipients != null && !recipients.contains(p.uuid())) continue;
            if (!p.chat().acceptsChatMessages()) continue;
            Text line;
            try {
                line = renderer.render(source, senderName, content, host.player(p));
            } catch (RuntimeException e) {
                log.warn(Lang.t("core.chat-renderer-player", p.name()), e);
                line = org.domi.furnace.api.event.player.ChatRenderer.vanilla().render(source, senderName, content, host.player(p));
            }
            if (signed) sendChatMessage(p, message.withUnsignedContent(line), false, bound);
            else p.sendSystemMessage(line, false);
        }
    }

    /** 바닐라 ServerPlayer.sendChatMessage: 채팅을 모두 보는 설정일 때만. */
    public void sendChatMessage(Player receiver, org.domi.furnace.server.chat.PlayerChatMessage message, boolean filtered,
                                org.domi.furnace.server.chat.ChatType.Bound bound) {
        if (receiver.chat().acceptsChatMessages()) sendPlayerChatMessage(receiver, message, null, bound);
    }

    /**
     * Paper ServerGamePacketListenerImpl.sendPlayerChatMessage: 보낸 이가 이 플레이어에게 보이는 접속자가 아니면(시스템 메시지, 숨긴 플레이어) 서명 없는 채팅으로 —
     * 클라이언트는 탭 목록에 없는 이의 서명 채팅을 오류로 보여 준다. mask 는 가려진 글자 자리(보통 null).
     */
    public void sendPlayerChatMessage(Player receiver, org.domi.furnace.server.chat.PlayerChatMessage message, java.util.BitSet mask,
                                      org.domi.furnace.server.chat.ChatType.Bound bound) {
        UUID sender = message.sender();
        if (!sender.equals(receiver.uuid()) && (playerByUuid(sender) == null
                || !org.domi.furnace.server.entity.view.EntityViewRules.canSee(receiver, sender))) {
            receiver.send(new org.domi.furnace.server.net.protocol.play.DisguisedChatPacket(message.decoratedContent(), bound));
            return;
        }
        boolean ok = receiver.chat().packAndTrack(message, cache -> {
            receiver.send(new org.domi.furnace.server.net.protocol.play.PlayerChatPacket(receiver.chat().nextChatIndex(), message, cache, bound, mask));
            return null;
        });
        if (!ok) tooManyPendingChats(receiver);
    }

    /** 바닐라 resetPlayerChatState 의 끝: 플레이어의 세션을 바꾸고 모두의 탭 목록에 알린다. */
    public void announceChatSession(Player p, org.domi.furnace.server.chat.RemoteChatSession session) {
        p.chat().announce(session);
        var packet = org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate.initializeChat(p.uuid(), session.asData());
        for (Player other : players()) other.send(packet);
    }

    /** 확인 안 된 서명 채팅이 너무 많이 쌓였다(바닐라 addPendingMessage). */
    public void tooManyPendingChats(Player receiver) {
        kickOnGlobal(receiver, Text.translatable("multiplayer.disconnect.too_many_pending_chats"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.TOO_MANY_PENDING_CHATS);
    }

    /** 도배 셈에서 빼는 글머리. 기본은 설정 commands.spam-exclusions, 호환 계층이 있으면 SpigotConfig.spamExclusions 의 지금 값. */
    private volatile java.util.function.Supplier<java.util.List<String>> spamExclusions =
            () -> org.domi.furnace.server.config.PaperSettings.current().spamExclusionList();

    public void spamExclusions(java.util.function.Supplier<java.util.List<String>> prefixes) { this.spamExclusions = prefixes; }

    /** Paper detectRateSpam: 빼는 글머리로 시작하지 않으면 도배 셈을 올리고, 넘쳤으면 운영자가 아닌 플레이어를 끊는다. 아무 스레드. */
    public void detectRateSpam(Player p, String message) {
        for (String prefix : spamExclusions.get()) if (prefix != null && message.startsWith(prefix)) return;
        if (p.chat().incrementSpamAndCheck() && !lists().isOp(profileOf(p))) {
            kickOnGlobal(p, Text.translatable("disconnect.spam"), org.domi.furnace.api.event.player.PlayerKickEvent.Cause.SPAM);
        }
    }

    /**
     * Paper disconnectAsync: PlayerKickEvent 는 주(전역) 스레드에서 낸다. 전역이면 곧바로 킥하고, 아니면(채팅 스레드 등) 그 연결의 읽기를
     * 멈춘 채 전역에 넘긴다 — 그사이 들어온 패킷이 킥 이벤트를 또 부르지 않게. 플러그인이 취소하면 다시 읽는다.
     */
    public void kickOnGlobal(Player p, Text reason, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause) {
        kickOnGlobal(p, reason, cause, null);
    }

    /** {@link #kickOnGlobal(Player, Text, org.domi.furnace.api.event.player.PlayerKickEvent.Cause)} + 플러그인이 취소했을 때 부를 처리(null 가능). */
    public void kickOnGlobal(Player p, Text reason, org.domi.furnace.api.event.player.PlayerKickEvent.Cause cause, Runnable onCancelled) {
        var global = scheduler().global();
        if (global instanceof org.domi.furnace.api.concurrent.ThreadOwner o && o.isOwnerThread()) {
            if (!p.kick(new org.domi.furnace.server.net.protocol.play.Disconnect(reason), cause) && onCancelled != null) onCancelled.run();
            return;
        }
        io.netty.channel.Channel ch = p.channel();
        if (ch != null) ch.config().setAutoRead(false);
        try {
            global.execute(() -> {
                if (!p.kick(new org.domi.furnace.server.net.protocol.play.Disconnect(reason), cause) && ch != null && !p.isDisconnected()) {
                    ch.config().setAutoRead(true);   // 취소됐다 — Paper 처럼 다시 읽는다
                }
                if (onCancelled != null && !p.isDisconnected() && p.kickReason() == null) onCancelled.run();
            });
        } catch (java.util.concurrent.RejectedExecutionException closing) {   // 서버가 닫히는 중 — 이벤트 없이 끊는다
            p.kickForced(new org.domi.furnace.server.net.protocol.play.Disconnect(reason));
        }
    }

    public int operatorUserPermissionLevel() { return settings.get().opPermissionLevel; }

    public int functionCompilationLevel() { return settings.get().functionPermissionLevel; }

    /** 바닐라 getProfilePermissions: OP 목록의 레벨, 아니면 0. */
    public int profilePermissions(GameProfile profile) { return lists.opLevel(profile); }

    /** 주 오버월드의 불리언 규칙(바닐라 server.getGameRules() 를 읽는 자리 — 명령 알림 등). */
    public boolean gameRule(String name) { return gameRules.getBoolean(name); }

    /** OP 변경 후: 그 플레이어에게 권한 레벨과 명령 트리를 다시 보낸다(바닐라 sendPlayerPermissionLevel). */
    public void sendPlayerPermissionLevel(Player p) {
        p.send(EntityEvent.permissionLevel(p.entityId(), profilePermissions(profileOf(p))));
        commands.sendCommands(p);
    }
}
