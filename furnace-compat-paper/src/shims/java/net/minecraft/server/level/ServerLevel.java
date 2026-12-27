package net.minecraft.server.level;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import net.minecraft.world.entity.Entity;
import org.domi.furnace.compat.paper.Compat;

/**
 * 서버 월드 shim(Mojang 이름, H6 최소 표면): {@code ((CraftWorld) w).getHandle()}. 같은 CraftWorld 는 같은 shim 이다.
 * 블록 읽기·쓰기·청크 얻기(N1·N2a)는 {@link Level} 에 있다.
 */
@org.domi.furnace.compat.nms.NmsInheritable   // 편집 내용을 답하는 레벨 프록시(FAWE PaperweightLevelProxy — Unsafe 로 만들어 필드는 null, 읽기만 재정의), //regen 임시 레벨(PaperweightRegen — 15 인자 생성자, save 재정의)
class ServerLevel {

    private final ServerChunkCache chunkSource;

    /** Paper: 이 레벨의 청크 스케줄러 — 자리·티켓을 서버 청크로 옮기는 보기 하나(2026-12-22). */
    public final io.papermc.paper.chunk.system.scheduling.ChunkTaskScheduler chunkTaskScheduler =
            io.papermc.paper.chunk.system.scheduling.ChunkTaskScheduler.furnaceFor(this);

    /** 호환 모듈 전용. */
    public io.papermc.paper.chunk.system.scheduling.ChunkTaskScheduler furnaceChunkScheduler() { return chunkTaskScheduler; }

    /**
     * Paper: 네모 안의 청크를 그 단계까지 모두 불러온 뒤 onLoad 를 한 번 부른다(못 만든 청크는 목록에서 빠진다). 그때까지 청크마다 티켓으로 붙잡고, 끝나면 1틱 티켓을 남긴다.
     * Paper 는 청크마다 주 스레드에서 세지만 Furnace 는 청크의 주인 스레드마다 끝나므로 목록을 잠가 모은다. onLoad 는 마지막 청크가 끝난 스레드에서 부른다.
     */
    public final void loadChunksAsync(int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ, net.minecraft.world.level.chunk.ChunkStatus chunkStatus,
                                      ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor.Priority priority,
                                      java.util.function.Consumer<java.util.List<net.minecraft.world.level.chunk.ChunkAccess>> onLoad) {
        org.domi.furnace.compat.nms.NmsChunkLoads.loadAll(this, minChunkX, maxChunkX, minChunkZ, maxChunkZ, chunkStatus, priority, onLoad);
    }

    /**
     * Paper 의 BlockPhysicsEvent 구독자 표지. Paper 는 틱마다 구독자가 있는지로 정하지만(없으면 이벤트를 만들지 않는 최적화)
     * 구독자가 없을 때 이벤트를 불러도 관측 결과는 같으므로(취소할 쪽이 없다) 늘 참이다.
     */
    public boolean hasPhysicsEvent = true;

    /**
     * 바닐라 습격 목록 칸(getRaids·getRaidAt·isRaided 가 읽는다): 서버 습격을 비추는 보기 하나(설계 level-shim-roots-design 1.2). 습격 틱은 서버가 돌린다.
     */
    protected final net.minecraft.world.entity.raid.Raids raids = new net.minecraft.world.entity.raid.Raids(this, getWorld().furnaceHandle());

    /** 호환 모듈 전용: 이 레벨의 습격 목록 보기(Raider.raid 가 같은 습격 객체를 찾는다). */
    public net.minecraft.world.entity.raid.Raids furnaceRaids() { return raids; }

    /** 이 레벨의 드래곤 전투 보기(NmsDragonFight — 처음 물을 때 만들고 늘 같은 객체). */
    private volatile net.minecraft.world.level.dimension.end.EndDragonFight furnaceDragonFight;

    /** 호환 모듈 전용. */
    public net.minecraft.world.level.dimension.end.EndDragonFight furnaceDragonFight(java.util.function.Function<ServerLevel, net.minecraft.world.level.dimension.end.EndDragonFight> make) {
        var f = furnaceDragonFight;
        if (f == null) {
            synchronized (this) {
                f = furnaceDragonFight;
                if (f == null) furnaceDragonFight = f = make.apply(this);
            }
        }
        return f;
    }

    /** 바닐라(CraftBukkit 이 연) 레벨 데이터 칸. 서버 월드는 그 월드에서 그때그때 읽는 값({@link net.minecraft.world.level.storage.PrimaryLevelData#of}). */
    public final net.minecraft.world.level.storage.PrimaryLevelData serverLevelData;
    /**
     * CraftBukkit: 이 월드의 저장 손잡이(레벨 폴더·차원 폴더 경로). 서버 월드는 그 월드의 레벨 폴더로 만든 것
     * ({@link net.minecraft.world.level.storage.LevelStorageSource#furnaceAccess}), 따로 떨어진 레벨은 받은 손잡이. 폴더 없는 시험용 월드면 null.
     */
    public final net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess convertable;
    /** 바닐라 저장 끔 칸(/save-off). Furnace 서버 월드의 저장은 서버가 정한다 — 이 칸은 {@link #save} 의 기본 인자일 뿐이다. */
    public boolean noSave;
    /** 플러그인이 만든 따로 떨어진 레벨(T-203 임시 월드)이면 받은 차원 키, 아니면 null. */
    private final net.minecraft.resources.ResourceKey<Level> stemKey;
    private final boolean scratch;
    private final boolean debug;
    private volatile net.minecraft.world.RandomSequences randomSequences;
    private final net.minecraft.world.entity.ai.village.poi.PoiManager poiManager;
    /** Paper: 이 레벨의 엔티티 지역 파일. 서버 저장에 묶여 있다. */
    private final EntityRegionFileStorage entityStorage;

    /** Paper: 엔티티 지역 파일. 청크 자리가 다른 데이터를 쓰려 하면 거절한다. */
    private static final class EntityRegionFileStorage extends net.minecraft.world.level.chunk.storage.RegionFileStorage {

        public EntityRegionFileStorage(java.nio.file.Path folder, boolean sync) { super(folder, sync); }

        @Override
        protected void write(net.minecraft.world.level.ChunkPos pos, net.minecraft.nbt.CompoundTag tag) throws java.io.IOException {
            net.minecraft.world.level.ChunkPos written = null;
            if (tag != null) {
                int[] at = tag.getIntArray("Position");
                written = new net.minecraft.world.level.ChunkPos(at[0], at[1]);
            }
            if (written != null && !pos.equals(written)) {
                throw new IllegalArgumentException("Entity chunk coordinate and serialized data do not have matching coordinates, trying to serialize coordinate "
                        + pos + " but compound says coordinate is " + written + " for world: " + this);
            }
            super.write(pos, tag);
        }
    }

    /** 바닐라: 이 레벨의 관심 지점 저장소(NMS shim 5d — 서버 POI 를 바꾸는 보기, 아무 스레드). */
    public net.minecraft.world.entity.ai.village.poi.PoiManager getPoiManager() { return poiManager; }

    /** 호환 모듈 전용(CraftWorld 가 만든다). */
    public ServerLevel(CraftWorld world) {
        super(world);
        this.serverLevelData = net.minecraft.world.level.storage.PrimaryLevelData.of(world);
        this.convertable = furnaceAccess(world);
        this.stemKey = null;
        this.scratch = false;
        this.debug = false;
        // 저장 폴더(convertable)를 정한 뒤에
        this.poiManager = net.minecraft.world.entity.ai.village.poi.PoiManager.furnaceFor(this);
        this.entityStorage = org.domi.furnace.compat.nms.NmsLevelStorages.entityStorage(this, EntityRegionFileStorage::new);
        this.chunkSource = new ServerChunkCache(this);
    }

    /**
     * Paper 의 레벨 생성자(15 인자, CraftBukkit 이 환경·Bukkit 생성기·바이옴 공급자를 더한 것) — 플러그인이 따로 떨어진 레벨을 만들 때 쓴다
     * (FAWE {@code //regen} 의 임시 레벨). Furnace 는 stem 의 생성기가 가리키는 월드와 같은 차원 타입·생성 설정, 시드 seed 의 <b>임시 월드</b>를 만든다:
     * 처음 상태의 생성기로 청크를 만들고, 게임 틱이 돌지 않으며(Paper 의 그 레벨도 서버 레벨 목록에 없어 틱을 돌지 않는다), 저장하지 않고,
     * 월드 목록·플러그인 이벤트에 나오지 않는다. 다 쓰면 {@code getChunkSource().close(false)}. 이름은 data 의 레벨 이름({@code checkName} 으로 바뀐다),
     * {@link #dimension()} 은 받은 키다. server·executor·session·progress·spawners·tickTime·environment 는 쓰지 않는다(차원 타입은 원래 월드 것).
     *
     * @throws org.domi.furnace.compat.nms.UnsupportedNmsCall 생성기가 불러온 월드의 것({@link ServerChunkCache#getGenerator})이 아니거나, Bukkit 생성기·바이옴 공급자를 줄 때
     */
    public ServerLevel(MinecraftServer server, java.util.concurrent.Executor executor,
                       net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess session,
                       net.minecraft.world.level.storage.PrimaryLevelData data, net.minecraft.resources.ResourceKey<Level> dimension,
                       net.minecraft.world.level.dimension.LevelStem stem, net.minecraft.server.level.progress.ChunkProgressListener progress,
                       boolean debug, long seed, List<?> spawners, boolean tickTime, net.minecraft.world.RandomSequences randomSequences,
                       org.bukkit.World.Environment environment, org.bukkit.generator.ChunkGenerator generator,
                       org.bukkit.generator.BiomeProvider biomeProvider) {
        this(openScratch(data, stem, seed, environment, generator, biomeProvider), session, data, dimension, debug, randomSequences);
    }

    private ServerLevel(Object[] opened, net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess session,
                        net.minecraft.world.level.storage.PrimaryLevelData data, net.minecraft.resources.ResourceKey<Level> dimension,
                        boolean debug, net.minecraft.world.RandomSequences randomSequences) {
        super((CraftWorld) opened[0]);
        this.serverLevelData = data;
        this.convertable = session;
        this.stemKey = dimension;
        this.scratch = true;
        this.debug = debug;
        this.randomSequences = randomSequences;
        this.scratchBiomeProvider = opened[2];
        this.poiManager = net.minecraft.world.entity.ai.village.poi.PoiManager.furnaceFor(this);
        this.entityStorage = org.domi.furnace.compat.nms.NmsLevelStorages.entityStorage(this, EntityRegionFileStorage::new);
        this.chunkSource = new ServerChunkCache(this);
        getWorld().bindScratch(this);
        if (opened[1] instanceof org.bukkit.craftbukkit.generator.CraftWorldInfo info) org.domi.furnace.compat.paper.BukkitBiomeProviders.bind(info, getWorld());
        // 닫지 않고 버린 레벨도 GC 가 거둘 때 닫는다(#486 검토 1). 동작은 이 레벨·CraftWorld 를 쥐지 않는다.
        this.scratchCleanup = SCRATCH_CLEANER.register(this, new ScratchClose(getWorld().furnaceHandle()));
    }

    /** 임시 월드 생성기가 약하게 쥐는 플러그인 바이옴 공급자를 이 레벨이 쥔다(레벨이 살아 있는 동안 공급자도 산다). */
    @SuppressWarnings("unused")
    private Object scratchBiomeProvider;

    private static final java.lang.ref.Cleaner SCRATCH_CLEANER = java.lang.ref.Cleaner.create();
    private java.lang.ref.Cleaner.Cleanable scratchCleanup;

    /** 임시 월드 닫기(명시적 close 와 GC 안전망이 같이 쓴다 — 두 번 불러도 된다). */
    private record ScratchClose(org.domi.furnace.api.world.World world) implements Runnable {
        @Override
        public void run() {
            Compat.scratchClosed(world.dimension());
            // 서버가 이미 내려갔거나 바뀌었다(시험 서버 교체 등) — 종료 훅이 닫았다. 그 밖의 실패는 부른 쪽(명시적 close)에 그대로 간다.
            var server = org.domi.furnace.api.Furnace.serverOrNull();
            if (server == null) return;
            var scratchWorlds = org.domi.furnace.compat.CompatInternals.of(server).scratchWorlds();
            if (scratchWorlds.isScratch(world)) scratchWorlds.close(world);
        }
    }

    /** 서버 월드의 저장 손잡이 — 레벨 폴더가 없는 시험용 월드(API 기본 구현)면 null. */
    private net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess furnaceAccess(CraftWorld world) {
        try {
            return net.minecraft.world.level.storage.LevelStorageSource.furnaceAccess(world.furnaceHandle(), getTypeKey());
        } catch (UnsupportedOperationException noFolder) {
            return null;
        }
    }

    /** 임시 월드를 연다 — [CraftWorld, 바이옴 공급자에 넘긴 WorldInfo 또는 null]. */
    private static Object[] openScratch(net.minecraft.world.level.storage.PrimaryLevelData data, net.minecraft.world.level.dimension.LevelStem stem,
                                        long seed, org.bukkit.World.Environment environment, org.bukkit.generator.ChunkGenerator generator,
                                        org.bukkit.generator.BiomeProvider biomeProvider) {
        if (generator != null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerLevel#<init>", "a level with a Bukkit ChunkGenerator is not supported - Furnace worlds use their own generator");
        }
        var original = stem == null || stem.generator() == null ? null : stem.generator().furnaceWorld();
        if (original == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerLevel#<init>",
                    "only the generator of a loaded world (ServerLevel#getChunkSource().getGenerator()) can make a separate level");
        }
        String name = data == null ? null : data.getLevelName();
        org.domi.furnace.api.worldgen.BiomeProvider biomes = null;
        org.bukkit.craftbukkit.generator.CraftWorldInfo info = null;
        if (biomeProvider != null) {
            // CraftBukkit: 바이옴 공급자가 있으면 생성기의 바이옴 원천을 CustomWorldChunkManager(그 레벨의 CraftWorld 를 WorldInfo 로)로 바꾼다
            org.bukkit.World ow = Compat.world(original.dimension());
            info = org.domi.furnace.compat.paper.BukkitBiomeProviders.worldInfo(name == null ? original.name() : name,
                    environment != null ? environment : ow.getEnvironment(), seed, ow.getMinHeight(), ow.getMaxHeight());
            biomes = org.domi.furnace.compat.paper.BukkitBiomeProviders.adaptWeak(biomeProvider, info);   // 이 레벨이 공급자를 쥔다(아래 필드)
        }
        org.domi.furnace.api.world.World fw;
        try {
            fw = org.domi.furnace.compat.CompatInternals.get().scratchWorlds().create(original, seed, name, biomes);
        } catch (org.domi.furnace.compat.paper.UnsupportedFeature e) {
            throw e;
        } catch (UnsupportedOperationException e) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerLevel#<init>", e.getMessage());   // 바이옴 공급자를 받지 않는 생성기(평지 등)
        }
        CraftWorld cw = new CraftWorld(fw);
        Compat.scratchOpened(cw);
        return new Object[] {cw, info, biomeProvider};
    }

    /** 플러그인이 만든 따로 떨어진 레벨(임시 월드)인가(호환 모듈 전용). */
    public boolean furnaceScratch() { return scratch; }

    /** 임시 월드를 버린다(호환 모듈 전용 — {@link ServerChunkCache#close}). 두 번 불러도 된다. */
    void furnaceCloseScratch() {
        scratchCleanup.clean();
        org.domi.furnace.compat.nms.NmsLevelStorages.closeOwn(this);
    }

    @Override
    public net.minecraft.resources.ResourceKey<Level> dimension() { return stemKey != null ? stemKey : super.dimension(); }

    /**
     * CraftBukkit getTypeKey: 이 월드가 만들어진 차원 줄기 키 — 월드 환경이 정한다(NORMAL = overworld, NETHER = the_nether, THE_END = the_end).
     * 저장 폴더 배치({@code LevelStorageSource#getStorageFolder})가 이 키로 갈린다.
     */
    public net.minecraft.resources.ResourceKey<net.minecraft.world.level.dimension.LevelStem> getTypeKey() {
        // switch 를 쓰면 컴파일러가 만드는 ServerLevel$1 이 Paper 의 같은 이름 클래스(지역 파일 자료 관리)와 겹친다
        var environment = getWorld().furnaceHandle().environment();
        if (environment == org.domi.furnace.api.world.WorldEnvironment.NETHER) return net.minecraft.world.level.dimension.LevelStem.NETHER;
        return environment == org.domi.furnace.api.world.WorldEnvironment.THE_END ? net.minecraft.world.level.dimension.LevelStem.END : net.minecraft.world.level.dimension.LevelStem.OVERWORLD;
    }

    private volatile org.domi.furnace.compat.nms.NmsSleepStatus furnaceSleepStatus;

    /** 호환 모듈 전용: 바닐라 sleepStatus 필드가 주는 서버 잠 상태 보기(처음 부를 때 만든다). */
    public net.minecraft.server.players.SleepStatus furnaceSleepStatus() {
        var s = furnaceSleepStatus;
        if (s == null) furnaceSleepStatus = s = new org.domi.furnace.compat.nms.NmsSleepStatus(this);
        return s;
    }

    /** 바닐라 updateSleepingPlayerList: 서버 잠 상태를 다시 세어 바뀌었으면 그 차원에 알린다(서버 잠자기와 같은 길). */
    public void updateSleepingPlayerList() { org.domi.furnace.compat.CompatInternals.get().updateSleepingPlayerList(getWorld().furnaceHandle()); }

    private volatile net.minecraft.world.ticks.LevelTicks<net.minecraft.world.level.block.Block> blockTicks;
    private volatile net.minecraft.world.ticks.LevelTicks<net.minecraft.world.level.material.Fluid> fluidTicks;

    /** 바닐라 getBlockTicks: 서버 블록 예약 틱에 건 보기({@link org.domi.furnace.compat.nms.NmsLevelTicks}, 처음 부를 때 만든다). */
    public net.minecraft.world.ticks.LevelTicks<net.minecraft.world.level.block.Block> getBlockTicks() {
        var t = blockTicks;
        if (t == null) blockTicks = t = new org.domi.furnace.compat.nms.NmsLevelTicks<>(this, false);
        return t;
    }

    /**
     * 바닐라 blockEvent: 그 칸의 틱 끝 블록 이벤트 큐에 넣는다(상자 뚜껑·음표 블록·피스톤 등 — 틱 끝에 블록이 그대로면 triggerEvent 후 둘레 64칸에 방송).
     * 서버 큐와 같은 것이다. 다른 스레드에서 부르면 그 칸 주인 region 작업으로 넘긴다(기다리지 않음). 청크가 로드돼 있지 않으면 넣지 않는다.
     */
    public void blockEvent(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.Block block, int type, int data) {
        org.domi.furnace.compat.nms.NmsEffects.run(this, pos, org.domi.furnace.compat.nms.NmsEffects.BLOCK_EVENT,
                block.defaultBlockState().furnaceStateId(), type, data, 0L, "ServerLevel#blockEvent");
    }

    /** 바닐라 clearBlockEvents: 상자 안 칸의 기다리는 블록 이벤트를 버린다(다른 스레드에서 부르면 청크마다 그 주인 작업으로 넘긴다). */
    public void clearBlockEvents(net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                org.domi.furnace.compat.nms.NmsEffects.run(this,
                        new net.minecraft.core.BlockPos(Math.max(box.minX(), cx << 4), box.minY(), Math.max(box.minZ(), cz << 4)),
                        org.domi.furnace.compat.nms.NmsEffects.CLEAR_BLOCK_EVENTS, Math.min(box.maxX(), (cx << 4) + 15), box.maxY(), Math.min(box.maxZ(), (cz << 4) + 15),
                        0L, "ServerLevel#clearBlockEvents");
            }
        }
    }

    /** 바닐라 getFluidTicks: 서버 유체 예약 틱에 건 보기. */
    public net.minecraft.world.ticks.LevelTicks<net.minecraft.world.level.material.Fluid> getFluidTicks() {
        var t = fluidTicks;
        if (t == null) fluidTicks = t = new org.domi.furnace.compat.nms.NmsLevelTicks<>(this, true);
        return t;
    }

    /** 바닐라 isDebug: 모든 블록 상태 격자 월드인가. */
    public boolean isDebug() { return scratch ? debug : serverLevelData.isDebugWorld(); }

    /** 바닐라 getRandomSequences(T-203 — {@link net.minecraft.world.RandomSequences} 설명). */
    public net.minecraft.world.RandomSequences getRandomSequences() {
        var r = randomSequences;
        if (r == null) randomSequences = r = new net.minecraft.world.RandomSequences(getSeed());
        return r;
    }

    /** 바닐라(spigot) save(진행, flush, 저장 끔): 임시 월드는 저장하지 않는다. 서버 월드 저장은 서버가 한다(/save-all) — 이 길은 없다. */
    public void save(net.minecraft.util.ProgressListener progress, boolean flush, boolean savingDisabled) {
        if (scratch || savingDisabled) return;
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerLevel#save", "server worlds are saved by the server (/save-all)");
    }

    /** Paper save(진행, flush, 저장 끔, 닫기). */
    public void save(net.minecraft.util.ProgressListener progress, boolean flush, boolean savingDisabled, boolean close) {
        save(progress, flush, savingDisabled);
    }

    /** 청크 공급원(N2a) — 서버 청크의 보기를 준다. */
    @Override
    public ServerChunkCache getChunkSource() { return chunkSource; }

    /** 바닐라 WorldGenLevel#getLevel: 자기 자신. */
    public ServerLevel getLevel() { return this; }

    /** 바닐라 ServerLevelAccessor#getMinecraftWorld: 자기 자신. */
    public ServerLevel getMinecraftWorld() { return this; }

    public long getSeed() { return getWorld().getSeed(); }

    /** 바닐라 ServerLevel#getShade: 서버는 면 밝기를 쓰지 않는다 — 늘 1(T-211 3단계). */
    public float getShade(net.minecraft.core.Direction direction, boolean shaded) { return 1.0F; }

    public MinecraftServer getServer() { return MinecraftServer.getServer(); }

    /** 바닐라 getScoreboard: 서버의 주 점수판. */
    public net.minecraft.server.ServerScoreboard getScoreboard() { return getServer().getScoreboard(); }

    // ------------------------------------------------------------------ 시간·날씨·규칙 (NMS shim 5c — Axiom 월드 속성)

    /** 바닐라 날씨 순환 범위(맑음·비 기다림, 비 길이, 천둥 길이 — 틱). */
    public static final net.minecraft.util.valueproviders.IntProvider RAIN_DELAY = net.minecraft.util.valueproviders.UniformInt.of(12000, 180000);
    public static final net.minecraft.util.valueproviders.IntProvider RAIN_DURATION = net.minecraft.util.valueproviders.UniformInt.of(12000, 24000);
    private static final net.minecraft.util.valueproviders.IntProvider THUNDER_DELAY = net.minecraft.util.valueproviders.UniformInt.of(12000, 180000);
    public static final net.minecraft.util.valueproviders.IntProvider THUNDER_DURATION = net.minecraft.util.valueproviders.UniformInt.of(3600, 15600);

    /**
     * 바닐라 setWeatherParameters(맑음 시간, 비 시간, 비, 천둥): 맑음·비·천둥 남은 틱(천둥 = 비 시간)과 두 깃발을 바꾼다. 아무 스레드.
     * 이 월드의 날씨만 바뀐다(Bukkit {@code setStorm} 과 같다).
     */
    public void setWeatherParameters(int clearTime, int rainTime, boolean raining, boolean thundering) {
        getWorld().furnaceHandle().setWeather(raining, thundering, rainTime, rainTime, clearTime);
    }

    /**
     * 바닐라 setDayTime: 이 월드의 하루 시각을 바꾼다. 바닐라는 다음 시간 알림(20 틱마다)에 클라이언트가 알지만 Furnace 는
     * 곧바로 알린다(Bukkit {@code setFullTime} 과 같은 길) — 시계가 최대 1초 일찍 맞춰질 뿐 값은 같다.
     */
    public void setDayTime(long time) { getWorld().furnaceHandle().setDayTime(time); }

    /** 바닐라 getGameRules: 레벨 데이터의 규칙 묶음 — 서버 월드면 그 월드를 보는 묶음({@link net.minecraft.world.level.GameRules}). */
    public net.minecraft.world.level.GameRules getGameRules() { return serverLevelData.getGameRules(); }

    private volatile net.minecraft.world.level.StructureManager structureManager;
    private volatile net.minecraft.world.level.levelgen.structure.StructureCheck furnaceStructureCheck;
    private volatile alternate.current.wire.WireHandler furnaceWireHandler;
    private static final long LAG_COMPENSATION_START = System.nanoTime();

    /** 호환 모듈 전용(필드 {@code wireHandler}). 처음 물을 때 만든다. */
    public alternate.current.wire.WireHandler furnaceWireHandler() {
        var h = furnaceWireHandler;
        if (h != null) return h;
        synchronized (this) {
            return furnaceWireHandler == null ? furnaceWireHandler = new alternate.current.wire.WireHandler(this) : furnaceWireHandler;
        }
    }

    /** 호환 모듈 전용(필드 {@code structureCheck}): 이 레벨의 구조물 확인 — 구조물 관리자가 쓰는 그 객체. 처음 물을 때 만든다. */
    public net.minecraft.world.level.levelgen.structure.StructureCheck furnaceStructureCheck() {
        var c = furnaceStructureCheck;
        if (c != null) return c;
        c = org.domi.furnace.compat.nms.NmsStructureCheck.of(this);
        synchronized (this) {
            return furnaceStructureCheck == null ? furnaceStructureCheck = c : furnaceStructureCheck;
        }
    }

    /** 바닐라 getStructureManager: 서버의 구조물 템플릿 관리자(서버에 하나, T-211 2단계). */
    public net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager getStructureManager() {
        return net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager.of();
    }

    /** 바닐라 structureManager: 이 레벨의 구조물 관리자 손잡이(같은 레벨은 같은 객체, T-211 2단계). */
    public net.minecraft.world.level.StructureManager structureManager() {
        var m = structureManager;
        if (m == null) {
            synchronized (this) {
                m = structureManager;
                if (m == null) structureManager = m = new net.minecraft.world.level.StructureManager(getWorld().furnaceHandle(), this);
            }
        }
        return m;
    }

    /** 대기 한도(ms) — 네트워크·비동기 스레드가 id 로 엔티티를 찾을 때 소유 region 의 응답을 기다리는 시간. */
    private static final long LOOKUP_WAIT_MILLIS = Long.getLong("furnace.compat.entityLookupWaitMillis", 1_000L);

    @Override
    public Entity getEntity(int id) {
        var w = getWorld().furnaceHandle();
        java.util.Optional<org.domi.furnace.api.entity.Entity> found;
        try {
            found = w.entityByIdNow(id);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            // Paper·Folia 의 EntityLookup#get(int) 는 어느 스레드에서나 기다림 없이 돌려준다 — 그 엔티티의 Bukkit 객체를 이미 알면(UUID 캐시)
            // 소유 region 을 기다리지 않고 그것(마지막 스냅샷)을 준다. 상태를 읽을 때의 스레드 검사는 지금처럼 그 호출이 한다.
            var uuid = w.entityUuidById(id);
            if (uuid.isEmpty()) return null;   // 그 사이 사라졌다
            var cached = Compat.cachedEntity(uuid.get());
            if (cached != null) return cached.getHandle();
            // 처음 보는 엔티티: 스냅샷은 그 엔티티를 가진 region 이 떠야 한다. 틱 스레드가 아닌 쪽만 기다린다
            if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.api.Furnace.server().scheduler().isTickThread()) throw notOwner;
            try {
                found = w.entityById(id).get(LOOKUP_WAIT_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw notOwner;
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException late) {
                throw notOwner;
            }
        }
        return found.map(e -> ((org.bukkit.craftbukkit.entity.CraftEntity) Compat.entity(e)).getHandle()).orElse(null);
    }

    /**
     * 바닐라 ServerLevel#getEntity(UUID): 이 월드의 그 엔티티(플레이어 포함), 없으면 null. 스레드 규칙은 {@link #getEntity(int)} 와 같다
     * (그 엔티티의 Bukkit 객체를 이미 알면 어느 스레드에서나 그 스냅샷, 처음 보는 것은 소유 region 스레드이거나 틱 스레드가 아닌 스레드가 최대 1초 기다린다).
     */
    public Entity getEntity(java.util.UUID uuid) {
        var w = getWorld().furnaceHandle();
        java.util.Optional<org.domi.furnace.api.entity.Entity> found;
        try {
            found = w.entityByUuidNow(uuid);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            var cached = Compat.cachedEntity(uuid);
            if (cached != null) return cached.getWorld() == getWorld() ? cached.getHandle() : null;
            if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.api.Furnace.server().scheduler().isTickThread()) throw notOwner;
            try {
                found = w.entityByUuid(uuid).get(LOOKUP_WAIT_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw notOwner;
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException late) {
                throw notOwner;
            }
        }
        return found.map(e -> ((org.bukkit.craftbukkit.entity.CraftEntity) Compat.entity(e)).getHandle()).orElse(null);
    }

    /**
     * 바닐라 {@code ServerLevel#getEntities()}(T-212): 이 월드의 엔티티 찾기. {@code get(int)}·{@code get(UUID)} 는 {@link #getEntity(int)}·
     * {@link #getEntity(java.util.UUID)} 와 같다(FAWE 는 동기 작업에서 지울 엔티티를 UUID 로 찾는다).
     */
    @Override
    public net.minecraft.world.level.entity.LevelEntityGetter<Entity> getEntities() {
        // Paper: 엔티티 찾기가 EntityLookup 이다 — GSit 같은 어댑터가 instanceof EntityLookup 으로 Paper 길을 고른다
        return getEntityLookup();
    }

    private volatile io.papermc.paper.chunk.system.entity.EntityLookup entityLookup;

    /** Paper: 이 월드의 엔티티 찾기(N2b-6 — 청크별 엔티티 묶음만). */
    public final io.papermc.paper.chunk.system.entity.EntityLookup getEntityLookup() {
        var l = entityLookup;
        if (l == null) entityLookup = l = new io.papermc.paper.chunk.system.entity.EntityLookup(this, null);
        return l;
    }

    /** 바닐라: 플레이어 없는 월드가 엔티티 틱을 쉬기까지 세는 수를 처음으로. */
    public void resetEmptyTime() { org.domi.furnace.compat.nms.NmsLevels.bridge().resetEmptyTime(getWorld().furnaceHandle()); }

    /** Paper: 틱 사이의 청크 일이 마지막으로 밀린 때(나노초). 이 서버는 청크 일을 틱 사이에 끼우지 않아 적는 쪽은 부른 플러그인뿐이다. */
    public long lastMidTickExecuteFailure;

    /** Paper: 그 단계의 청크를 기다려 얻는다 — {@link #getChunk(int, int, net.minecraft.world.level.chunk.ChunkStatus, boolean)} 와 같은 규칙. */
    public net.minecraft.world.level.chunk.ChunkAccess syncLoadNonFull(int chunkX, int chunkZ, net.minecraft.world.level.chunk.ChunkStatus status) {
        if (status == null || status.isOrAfter(net.minecraft.world.level.chunk.ChunkStatus.FULL)) throw new IllegalArgumentException("Status: " + status);
        return getChunk(chunkX, chunkZ, status, true);
    }

    /** Paper {@code addFreshEntity(entity)} = 스폰 이유 DEFAULT. */
    public boolean addFreshEntity(Entity entity) { return addFreshEntity(entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT); }

    /**
     * Paper {@code ServerLevel#addFreshEntity(entity, reason)}(T-212): {@code EntityType#create} 로 만든 엔티티를 월드에 넣는다 — 스폰 이벤트를 내고(취소되면
     * 거짓), 같은 UUID 가 이미 있으면 거짓, 넣기 전에 지운 엔티티·빈 아이템 엔티티는 거짓. 이미 월드에 있는 엔티티는 Paper 처럼 오류 기록만 남기고 참.
     * 그 자리의 주인 region 에서 돈다({@link org.domi.furnace.compat.nms.NmsOwner} 규칙 — FAWE 는 동기 작업에서 부른다).
     */
    public boolean addFreshEntity(Entity entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        return entity.furnaceAddToWorld(this, reason, true);
    }

    /**
     * Paper {@code ServerLevel#addEntity}(addWithUUID·addDuringTeleport 의 몸통): 이유가 있으면 {@link #addFreshEntity(Entity,
     * org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason)} 와 같다. null 이면(차원 이동) 스폰 이벤트 없이 넣는다 — 빈 아이템을 거절하고 captureDrops 에
     * 싣는 것은 같다.
     */
    private boolean addEntity(Entity entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        if (reason != null || entity.furnaceInWorld()) return addFreshEntity(entity, reason);
        if (entity instanceof net.minecraft.world.entity.item.ItemEntity item && !entity.isRemoved()) {
            if (item.getItem().isEmpty()) return false;
            var capture = furnaceCaptureDrops();
            if (capture != null) return capture.add(item);
        }
        return entity.furnaceAddToWorld(this, null, false);
    }

    /** Paper {@code addDuringTeleport(entity)} = 이유 없음(스폰 이벤트를 내지 않는다). */
    public void addDuringTeleport(Entity entity) { addDuringTeleport(entity, null); }

    /** Paper {@code addDuringTeleport(entity, reason)}. 플레이어는 접속 처리기가 쥐고 있어 이렇게 넣을 수 없다(Bukkit {@code teleport}·{@code changeDimension} 을 쓴다). */
    public void addDuringTeleport(Entity entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        if (entity instanceof ServerPlayer) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerLevel#addDuringTeleport", "a player cannot be put into a level this way - use changeDimension or the Bukkit teleport API");
        }
        addEntity(entity, reason);
    }

    /**
     * Paper {@code ServerLevelAccessor#addFreshEntityWithPassengers(entity, reason)}: 자신과 승객을 넣는다. {@code EntityType#create} 로 만든 엔티티는 승객이 없어
     * {@link #addFreshEntity(Entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason)} 와 같고, {@code EntityType#loadEntityRecursive} 로 만든 묶음은
     * 서버가 태워 함께 넣는다({@link Entity#furnaceAddToWorldWithPassengers}).
     */
    public void addFreshEntityWithPassengers(Entity entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        if (entity.furnaceHasDetachedPassengers()) entity.furnaceAddToWorldWithPassengers(this, reason);
        else addFreshEntity(entity, reason);
    }

    /** Paper {@code tryAddFreshEntityWithPassengers(entity)} = 스폰 이유 DEFAULT. */
    public boolean tryAddFreshEntityWithPassengers(Entity entity) {
        return tryAddFreshEntityWithPassengers(entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT);
    }

    /**
     * Paper {@code tryAddFreshEntityWithPassengers(entity, reason)}(NMS shim 5e-3 — Axiom 엔티티 놓기): 자신이나 승객의 UUID 가 이 월드에 이미 있으면 거짓
     * (어느 region 이 쥐고 있든 같다 — 월드 전체 색인으로 본다. 검사 뒤 넣기 사이에 생긴 겹침도 서버가 알려 줘서 거짓),
     * 아니면 {@link #addFreshEntityWithPassengers(Entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason)} 하고 참(스폰 이벤트가 취소돼도 참 — Paper 와 같다).
     */
    public boolean tryAddFreshEntityWithPassengers(Entity entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        for (Entity e : (Iterable<Entity>) entity.getSelfAndPassengers()::iterator) {
            java.util.UUID id = e.furnaceKnownUuid();   // 정하지 않은 UUID 는 넣을 때 무작위로 정해진다 — 겹칠 일이 없다
            if (id != null && getWorld().furnaceHandle().entityIdByUuid(id).isPresent()) return false;
        }
        return entity.furnaceTryAddWithPassengers(this, reason);
    }

    /** Paper {@code addFreshEntityWithPassengers(entity)} = 스폰 이유 DEFAULT. */
    public void addFreshEntityWithPassengers(Entity entity) { addFreshEntityWithPassengers(entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT); }

    /** 이 월드에 있는 접속 플레이어. */
    public List<ServerPlayer> players() {
        List<ServerPlayer> out = new ArrayList<>();
        for (var p : getWorld().getPlayers()) out.add(((CraftPlayer) p).getHandle());
        return out;
    }

    /** 바닐라 getPlayerByUUID(uuid): 이 월드에 있는 접속 플레이어, 없으면 null. */
    public net.minecraft.world.entity.player.Player getPlayerByUUID(java.util.UUID uuid) {
        for (ServerPlayer p : players()) if (p.getUUID().equals(uuid)) return p;
        return null;
    }

    // ------------------------------------------------------------------ 몹 AI 가 묻는 가까운 플레이어(1.20.1 Paper: 그 구역 둘레 40청크 안의 플레이어만 본다)

    private List<ServerPlayer> furnacePlayersAround(double x, double z) {
        return org.domi.furnace.compat.nms.NmsNearbyPlayers.around(this, net.minecraft.util.Mth.floor(x) >> 4, net.minecraft.util.Mth.floor(z) >> 4);
    }

    public final ServerPlayer getNearestPlayer(net.minecraft.world.entity.ai.targeting.TargetingConditions condition, net.minecraft.world.entity.LivingEntity source,
            double centerX, double centerY, double centerZ) {
        double best = Double.MAX_VALUE;
        ServerPlayer closest = null;
        for (ServerPlayer p : furnacePlayersAround(centerX, centerZ)) {
            double d = furnaceDistanceSqr(p, centerX, centerY, centerZ);
            if (d < best && condition.test(source, p)) {
                closest = p;
                best = d;
            }
        }
        return closest;
    }

    public net.minecraft.world.entity.player.Player getNearestPlayer(net.minecraft.world.entity.ai.targeting.TargetingConditions condition, net.minecraft.world.entity.LivingEntity source) {
        return getNearestPlayer(condition, source, source.getX(), source.getY(), source.getZ());
    }

    public net.minecraft.world.entity.player.Player getNearestPlayer(net.minecraft.world.entity.ai.targeting.TargetingConditions condition, double x, double y, double z) {
        return getNearestPlayer(condition, null, x, y, z);
    }

    public List<net.minecraft.world.entity.player.Player> getNearbyPlayers(net.minecraft.world.entity.ai.targeting.TargetingConditions condition, net.minecraft.world.entity.LivingEntity source,
            net.minecraft.world.phys.AABB box) {
        List<net.minecraft.world.entity.player.Player> out = new ArrayList<>();
        for (ServerPlayer p : furnacePlayersAround((box.maxX + box.minX) * 0.5, (box.maxZ + box.minZ) * 0.5)) {
            double x = p.getX(), y = p.getY(), z = p.getZ();
            if (x >= box.minX && x < box.maxX && y >= box.minY && y < box.maxY && z >= box.minZ && z < box.maxZ && condition.test(source, p)) out.add(p);
        }
        return out;
    }

    /** Paper: 이 월드의 틱 거리·불러오는 거리(시야 + 1)·보내는 거리. {@code World} 의 같은 메서드와 같다(범위 밖이면 예외, -1 은 서버 값 그대로). */
    public void setTickViewDistance(int distance) { getWorld().setSimulationDistance(distance); }

    public void setLoadViewDistance(int distance) { if (distance != -1) getWorld().setViewDistance(distance - 1); }

    public void setSendViewDistance(int distance) { if (distance != -1) getWorld().setSendViewDistance(distance); }

    /**
     * 바닐라·Paper ServerLevel#explode: 레벨 몸통과 같은 폭발에 더해 64칸 안 플레이어에게 폭발 패킷을 보내고, 블록을 건드리지 않는 폭발이면 끝난 뒤 목록을 비운다
     * (취소된 폭발은 둘 다 없음). 서버 폭발이 한다({@link org.domi.furnace.compat.nms.NmsExplosions}).
     */
    public net.minecraft.world.level.Explosion explode(Entity entity, net.minecraft.world.damagesource.DamageSource damageSource,
            net.minecraft.world.level.ExplosionDamageCalculator behavior, double x, double y, double z, float power, boolean createFire,
            Level.ExplosionInteraction explosionSourceType) {
        return org.domi.furnace.compat.nms.NmsExplosions.explode(this, entity, damageSource, behavior, x, y, z, power, createFire, explosionSourceType, true);
    }

    /** 바닐라 setDefaultSpawnPos: 스폰을 바꾸고 이벤트·알림·스폰 청크 티켓까지 서버가 한다(Bukkit World#setSpawnLocation 과 같은 길). */
    public void setDefaultSpawnPos(net.minecraft.core.BlockPos pos, float angle) {
        getWorld().furnaceHandle().setSpawnLocation(pos.getX(), pos.getY(), pos.getZ(), angle);
    }

    /**
     * 바닐라 ServerLevel#gameEvent: 둘레의 스컬크·엔티티 듣는 쪽에 알린다(서버 GameEventDispatcher — GenericGameEvent 도 서버가 부른다). 그 칸의 주인 스레드에서 돈다.
     */
    public void gameEvent(net.minecraft.world.level.gameevent.GameEvent event, net.minecraft.world.phys.Vec3 pos,
            net.minecraft.world.level.gameevent.GameEvent.Context context) {
        org.domi.furnace.compat.nms.NmsGameEvents.post(this, event, pos, context.sourceEntity(), context.affectedState());
    }

    private net.minecraft.world.level.portal.PortalForcer furnacePortalForcer;

    /** 바닐라 getPortalForcer: 네더 포털 찾기·만들기(처음 물을 때 만든다). */
    public synchronized net.minecraft.world.level.portal.PortalForcer getPortalForcer() {
        if (furnacePortalForcer == null) furnacePortalForcer = new net.minecraft.world.level.portal.PortalForcer(this);
        return furnacePortalForcer;
    }

    /** 바닐라 getEntityOrPart: 네트워크 id 의 엔티티, 없으면 그 id 의 드래곤 부위(부위 id 는 드래곤 id 바로 뒤 여덟 개다). */
    @Deprecated
    public net.minecraft.world.entity.Entity getEntityOrPart(int id) {
        var e = getEntity(id);
        if (e != null) return e;
        for (int k = 1; k <= 8; k++) {
            if (!(getEntity(id - k) instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon)) continue;
            for (var part : dragon.getSubEntities()) if (part.getId() == id) return part;
        }
        return null;
    }

    /** Paper: 이 월드의 틱·불러오기(보는 거리 + 1)·보내기 거리. 보내기 거리는 월드마다 따로 두지 않아 -1(불러오기 거리를 따른다). */
    public io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader.ViewDistances getViewDistances() {
        return new io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader.ViewDistances(getWorld().getSimulationDistance(), getWorld().getViewDistance() + 1, -1);
    }

    /** Paper: 거리 셋을 읽어 바꾼 값을 쓴다. 바뀐 것만 서버에 정한다. */
    private void updateViewDistance(java.util.function.Function<io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader.ViewDistances,
            io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader.ViewDistances> update) {
        var now = getViewDistances();
        var next = update.apply(now);
        if (next.tickViewDistance() != now.tickViewDistance()) setTickViewDistance(next.tickViewDistance());
        if (next.loadViewDistance() != now.loadViewDistance()) setLoadViewDistance(next.loadViewDistance());
        if (next.sendViewDistance() != now.sendViewDistance()) setSendViewDistance(next.sendViewDistance());
    }

    /** Paper: 플레이어 둘레의 청크 불러오기. 서버가 하는 일을 보여 주는 것(레벨마다 하나). */
    public final io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader playerChunkLoader = new io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader(this);

    // ------------------------------------------------------------------ 틱을 나눈 조각(플러그인이 하나씩 부르는 것)

    /** Paper: 지금 틱하고 있는 엔티티({@link #tickNonPassenger}). 서버 자신의 틱은 여러 스레드가 함께 돌아 여기에 적지 않는다. */
    static final java.util.concurrent.atomic.AtomicReference<Entity> currentlyTickingEntity = new java.util.concurrent.atomic.AtomicReference<>();

    private volatile org.domi.furnace.compat.nms.NmsEntityTickList furnaceEntityTickList;

    /** 호환 모듈 전용: 바닐라 entityTickList 필드가 주는, 틱을 받는 엔티티의 보기(처음 부를 때 만든다). */
    public synchronized net.minecraft.world.level.entity.EntityTickList furnaceEntityTickList() {
        if (furnaceEntityTickList == null) furnaceEntityTickList = new org.domi.furnace.compat.nms.NmsEntityTickList(this);
        return furnaceEntityTickList;
    }

    /** 바닐라: 이 레벨의 틱을 도는 중인가 — 부른 스레드가 이 월드의 틱을 돌고 있으면 참. */
    public boolean isHandlingTick() { return org.domi.furnace.compat.nms.NmsLevels.bridge().tickingHere(getWorld().furnaceHandle()); }

    /** 바닐라: 날씨 한 틱(하늘빛 있는 차원). 네더·엔드는 오버월드의 날씨를 함께 쓰므로 아무 일도 하지 않는다. */
    private void advanceWeatherCycle() { org.domi.furnace.compat.nms.NmsLevels.bridge().advanceWeather(getWorld().furnaceHandle()); }

    /** 바닐라: 시간 한 틱(게임 시각 → 예약된 함수 → 하루 시각). 네더·엔드는 오버월드의 시간을 함께 쓰므로 아무 일도 하지 않는다. */
    protected void tickTime() { org.domi.furnace.compat.nms.NmsLevels.bridge().advanceTime(getWorld().furnaceHandle()); }

    /** 바닐라: 특수 스포너(팬텀·순찰·고양이·포위·상인) 한 틱. */
    public void tickCustomSpawners(boolean spawnMonsters, boolean spawnAnimals) {
        org.domi.furnace.compat.nms.NmsLevels.bridge().tickDimensionSpawners(getWorld().furnaceHandle(), spawnMonsters, spawnAnimals);
    }

    /** 바닐라: 기다리는 블록 이벤트(피스톤·상자·종) 처리. 부른 스레드가 맡지 않은 곳의 것은 그곳의 다음 차례에 처리된다. */
    private void runBlockEvents() { org.domi.furnace.compat.nms.NmsLevels.bridge().runBlockEvents(getWorld().furnaceHandle()); }
}
