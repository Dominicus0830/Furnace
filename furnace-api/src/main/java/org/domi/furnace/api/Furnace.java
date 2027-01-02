// 서버 파사드. 플러그인이 서버와 이야기하는 입구다. FurnacePlugin.server() 또는 Furnace.server() 로 얻는다.
package org.domi.furnace.api;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.domi.furnace.api.command.CommandRegistry;
import org.domi.furnace.api.command.CommandSender;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.EventBus;
import org.domi.furnace.api.permission.PermissionManager;
import org.domi.furnace.api.plugin.PluginManager;
import org.domi.furnace.api.sched.FurnaceScheduler;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.World;

public interface Furnace {

    /** 실행 중인 서버. 서버가 시작될 때 한 번 정해진다. */
    static Furnace server() {
        Furnace s = Holder.server;
        if (s == null) throw new IllegalStateException("the server is not ready yet");
        return s;
    }

    /** 서버가 아직 없으면 null(예외를 만들지 않는다). 서버 없이도 쓰이는 코드(설정만 쓰는 도구·시험)용. */
    static Furnace serverOrNull() { return Holder.server; }

    /** 서버 구현 전용. 한 번만 정할 수 있다. */
    static void setServer(Furnace server) {
        synchronized (Holder.class) {
            if (Holder.server != null && Holder.server != server) throw new IllegalStateException("the server can only be set once");
            Holder.server = server;
        }
    }

    /** 엔티티 없이 제목과 거래 목록만 있는 플러그인 상인을 만든다(Bukkit.createMerchant). 거래 창은 {@code Player#openMerchant} 로 연다. */
    default org.domi.furnace.api.entity.CustomMerchant createMerchant(org.domi.furnace.api.text.Text title) {
        throw new UnsupportedOperationException("createMerchant");
    }

    final class Holder {
        private static volatile Furnace server;

        private Holder() {}
    }

    /** "Furnace". */
    String name();

    /** 전리품 상자 다시 채우기 설정(Paper lootables.*). 서버가 알려 주지 않으면 Paper 기본값. */
    default org.domi.furnace.api.world.LootableRules lootableRules() { return org.domi.furnace.api.world.LootableRules.PAPER_DEFAULT; }

    /** 데이터 팩 전리품 표를 굴리거나 상자를 채운다({@link org.domi.furnace.api.loot.LootTables}). */
    default org.domi.furnace.api.loot.LootTables lootTables() { throw new UnsupportedOperationException("lootTables"); }

    /** 아이템 동작 등록({@link org.domi.furnace.api.item.ItemBehaviors}) — 아이템 종류나 사용자 아이템 키에 사용·공격·캐기·틱 처리기를 붙인다. */
    default org.domi.furnace.api.item.ItemBehaviors itemBehaviors() { throw new UnsupportedOperationException("itemBehaviors"); }

    /** 마법부여에 코드 효과 걸기(맞힐 때·캘 때·틱마다). 마법부여는 부트스트랩의 {@code GameRegistrar#enchantment} 로 만든다. */
    default org.domi.furnace.api.item.EnchantmentBehaviors enchantmentBehaviors() { throw new UnsupportedOperationException("enchantmentBehaviors"); }

    /** 사용자 아이템 종류({@link org.domi.furnace.api.item.custom.CustomItems}) — 이름·텍스처·최대 개수·동작을 한 번에 등록하고 키로 꺼낸다. */
    default org.domi.furnace.api.item.custom.CustomItems customItems() { throw new UnsupportedOperationException("customItems"); }

    String version();

    /** "여기서 부수기·놓기·공격할 수 있나" 묻기({@link org.domi.furnace.api.protection.Protection}). */
    default org.domi.furnace.api.protection.Protection protection() { throw new UnsupportedOperationException("protection"); }

    /** 속성 상한 올리기({@link org.domi.furnace.api.entity.attribute.AttributeLimits}). 부르지 않으면 바닐라 범위다. */
    default org.domi.furnace.api.entity.attribute.AttributeLimits attributeLimits() { throw new UnsupportedOperationException("attributeLimits"); }

    /** 플러그인끼리 값을 함께 읽는 저장소({@link org.domi.furnace.api.service.SharedData}). */
    default org.domi.furnace.api.service.SharedData sharedData() { throw new UnsupportedOperationException("sharedData"); }

    /** "1.21.1". */
    String minecraftVersion();

    Collection<? extends Player> onlinePlayers();

    Player player(UUID id);

    /** 이름(대소문자 무시)으로, 접속 중이 아니면 null. */
    Player player(String name);

    int maxPlayers();

    Text motd();

    /** 차원 키(minecraft:overworld)의 월드, 없으면 null. */
    World world(String dimension);

    /** 모든 차원 월드(오버월드 먼저, 그다음 네더·엔드, 추가 월드는 올린 순서). */
    java.util.List<? extends World> worlds();

    /** 월드 이름(폴더 이름. 주 월드는 world, world_nether, world_the_end, 추가 월드는 그 이름)으로, 없으면 null. 대소문자 구분. */
    default World worldNamed(String name) {
        for (World w : worlds()) if (w.name().equals(name)) return w;
        return null;
    }

    /**
     * 추가 월드를 만들거나 이미 있는 {@code <이름>/} 폴더를 불러온다(Bukkit createWorld, 다중 월드. docs/api/worlds.md).
     * 월드 준비(폴더 잠금·level.dat·생성기)는 백그라운드에서 하고, 틱을 켠 뒤 {@link org.domi.furnace.api.event.world.WorldLoadEvent} 를 보내고 완료된다.
     * <p>
     * 같은 이름이 이미 올라와 있으면 그 월드로 완료된다(같은 설명서일 때). 키가 다른 월드와 겹치거나, 차원 타입을 모르거나 생성기와 높이가 안 맞으면
     * IllegalArgumentException, 서버가 다중 월드를 지원하지 않으면 UnsupportedOperationException 으로 완료된다. 아무 스레드.
     */
    default java.util.concurrent.CompletableFuture<World> createWorld(org.domi.furnace.api.world.WorldCreator creator) {
        return java.util.concurrent.CompletableFuture.failedFuture(new UnsupportedOperationException("createWorld"));
    }

    /**
     * {@link #createWorld} 를 끝까지 기다리는 동기판(Bukkit {@code Server#createWorld} 처럼 돌아올 때 월드가 돌고 있다). 반환 전에
     * {@link org.domi.furnace.api.event.world.WorldInitEvent}·{@link org.domi.furnace.api.event.world.WorldLoadEvent} 를 보낸다(이미 올라온 월드면 보내지 않는다).
     * 전역 스레드에서 부르면 그 이벤트를 이 스레드에서 바로 보내고(월드 준비 동안 전역 스레드는 멈춘다. Paper 의 주 스레드와 같다), 다른 스레드면
     * 전역 스레드가 보낼 때까지 기다린다. 실패는 {@link #createWorld} 와 같은 예외를 그대로 던진다(감싸지 않는다). 5분 안에 못 끝내면 IllegalStateException.
     */
    default World createWorldNow(org.domi.furnace.api.world.WorldCreator creator) {
        throw new UnsupportedOperationException("createWorldNow");
    }

    /**
     * {@code <이름>/} 폴더의 level.dat 에 남은 월드 설명서(Furnace 가 만든 월드는 저장된 설명서, Paper·Spigot·Multiverse 가 만든 폴더는
     * level.dat 생성기 설정과 폴더 배치로 추론한 것). 폴더나 level.dat 이 없으면 null, 읽기 실패는 {@link java.io.UncheckedIOException}.
     * 있는 월드를 다시 불러올 때 생성기·구조물·평지 층을 그대로 쓰려면 이것을 바탕으로 {@link #createWorld} 한다. 아무 스레드.
     */
    default org.domi.furnace.api.world.WorldCreator storedWorldCreator(String name) {
        return null;
    }

    /**
     * 서버 설정이 그 월드 이름에 정해 둔 생성기·바이옴 공급자 플러그인(furnace.properties {@code world-generator.name.<이름>}·
     * {@code world-biome-provider.name.<이름>}, Bukkit bukkit.yml {@code worlds.<이름>.generator·biome-provider} 자리, T-222).
     * 이름은 정확히 같아야 한다(대소문자 구분). 정한 것이 없으면 {@link org.domi.furnace.api.worldgen.WorldGeneratorSetting#NONE}. 아무 스레드.
     */
    default org.domi.furnace.api.worldgen.WorldGeneratorSetting configuredWorldGenerator(String worldName) {
        return org.domi.furnace.api.worldgen.WorldGeneratorSetting.NONE;
    }

    /**
     * 추가 월드를 내린다(Bukkit unloadWorld). 기본 세 차원(오버월드·네더·엔드)은 내릴 수 없고, 월드 안에 플레이어가 있거나
     * {@link org.domi.furnace.api.event.world.WorldUnloadEvent} 가 취소되면 false 로 완료된다. save 면 청크·엔티티·level.dat 을 다 쓴 뒤 닫는다.
     * 내린 월드의 손잡이는 더 쓸 수 없다(블록 접근은 실패로 완료). 아무 스레드.
     */
    default java.util.concurrent.CompletableFuture<Boolean> unloadWorld(World world, boolean save) {
        return java.util.concurrent.CompletableFuture.failedFuture(new UnsupportedOperationException("unloadWorld"));
    }

    /**
     * {@link #unloadWorld} 를 끝날 때까지 기다린다(Bukkit unloadWorld 처럼 동기). 어느 스레드에서 불러도 되고, 전역 스레드에서 부르면 기다리는 동안 전역 일을 대신 돌린다.
     * 월드 안에서 도는 전역 일의 안쪽 등 기다릴 수 없는 자리면 IllegalStateException. 결과 뜻은 {@link #unloadWorld} 와 같다.
     */
    default boolean unloadWorldNow(World world, boolean save) {
        try {
            return unloadWorld(world, save).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while unloading the world", e);
        } catch (java.util.concurrent.ExecutionException e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            if (c instanceof RuntimeException r) throw r;
            throw new IllegalStateException("unloading the world failed", c);
        }
    }

    /**
     * 서버 TPS(Paper getTPS 에 해당). Furnace 는 region 마다 따로 틱하므로 하나의 "서버 TPS"가 없다.
     * {@link org.domi.furnace.api.world.ServerTps} 가 플레이어가 있는 region 의 평균(플레이어 수 가중)을 기본으로, 가장 느린 region·전역 박동 값을 함께 준다.
     * 정의는 docs/api/tps.md. 아무 스레드. 서버가 주지 않으면 값이 모두 NaN 인 {@link org.domi.furnace.api.world.ServerTps#UNKNOWN}.
     */
    default org.domi.furnace.api.world.ServerTps tps() { return org.domi.furnace.api.world.ServerTps.UNKNOWN; }

    /**
     * 그 위치를 가진 region 의 최근 5초 TPS. 월드가 없거나 region 이 없거나 아직 잴 수 없으면 empty. 아무 스레드.
     * (특정 region 의 값은 {@link World#region(int)}·{@link World#regions()} 의 {@code RegionInfo.tps()} 로도 본다.)
     */
    default java.util.OptionalDouble regionTps(org.domi.furnace.api.world.Location where) {
        World w = world(where.world());
        return w == null ? java.util.OptionalDouble.empty() : w.tpsAt(where.blockPos());
    }

    /**
     * 접속 중인 플레이어를 모두 저장한다(Bukkit savePlayers, 바닐라 PlayerList.saveAll). 다 쓰면 완료되는 future — 부른 스레드를 막지 않는다. 아무 스레드.
     * 방금 나가 인벤토리 줄에서 기다리는 퇴장 저장도 함께 기다린다.
     */
    default java.util.concurrent.CompletableFuture<Void> saveOnlinePlayers() {
        return java.util.concurrent.CompletableFuture.failedFuture(new UnsupportedOperationException("saveOnlinePlayers"));
    }

    /** 서버가 저장하는 이름 붙은 보스바(/bossbar). 서버가 주지 않으면 UnsupportedOperationException. */
    default org.domi.furnace.api.bossbar.ServerBossBars serverBossBars() { throw new UnsupportedOperationException("serverBossBars"); }

    /** 점수판 팀·플레이어별 점수판({@link org.domi.furnace.api.scoreboard.Scoreboards}). */
    default org.domi.furnace.api.scoreboard.Scoreboards scoreboards() { throw new UnsupportedOperationException("scoreboards"); }

    /** 서버 틱 제어(/tick 과 같은 상태). 서버가 주지 않으면 UnsupportedOperationException. */
    default org.domi.furnace.api.world.TickControl tickControl() { throw new UnsupportedOperationException("tickControl"); }

    /** 틱 구역 — 영역 하나만 얼리기·무작위 틱 속도({@link org.domi.furnace.api.world.TickZones}). 서버가 주지 않으면 UnsupportedOperationException. */
    default org.domi.furnace.api.world.TickZones tickZones() { throw new UnsupportedOperationException("tickZones"); }

    /** 지도 만들기·칠하기·사람별 그림({@link org.domi.furnace.api.map.Maps}). */
    default org.domi.furnace.api.map.Maps maps() { throw new UnsupportedOperationException("maps"); }

    CommandSender console();

    /** 모든 플레이어와 콘솔에 시스템 메시지(바닐라 broadcastSystemMessage). */
    void broadcast(Text message);

    /**
     * 명령을 실행 큐에 넣는다(앞의 '/' 는 없어도 된다). 어느 스레드에서 불러도 되며 전역 스레드에서 실행된다.
     * 돌려주는 값은 접수 여부(true)다. 명령 결과는 실행이 끝난 뒤 정해진다. 서버 종료 중이면 조용히 버려진다.
     */
    boolean dispatchCommand(CommandSender sender, String commandLine);

    /** 서버가 아는 블록 종류 표(속성·값 범위·기본 상태). */
    org.domi.furnace.api.world.BlockTypes blockTypes();

    /** 레시피 레지스트리(데이터 팩 + 플러그인). */
    org.domi.furnace.api.recipe.RecipeRegistry recipes();

    /** 플러그인 양조 레시피({@link org.domi.furnace.api.recipe.BrewingRecipes}). */
    default org.domi.furnace.api.recipe.BrewingRecipes brewing() { throw new UnsupportedOperationException("brewing"); }

    /** 사용자 엔티티 종류({@link org.domi.furnace.api.entity.custom.CustomEntities}) — 바닐라 바탕 종류 위에 플러그인 동작을 얹는다. */
    default org.domi.furnace.api.entity.custom.CustomEntities customEntities() { throw new UnsupportedOperationException("customEntities"); }

    /** 바닐라 블록 종류의 무작위·예약 틱, 이웃 갱신, 오른쪽 클릭, 디딤에 코드를 끼운다. */
    default org.domi.furnace.api.world.BlockHooks blockHooks() { throw new UnsupportedOperationException("blockHooks"); }

    /** 사용자 블록 종류({@link org.domi.furnace.api.world.custom.CustomBlocks}) — 바닐라 바탕 상태 위에 플러그인 동작을 얹는다. */
    default org.domi.furnace.api.world.custom.CustomBlocks customBlocks() { throw new UnsupportedOperationException("customBlocks"); }

    /** 아이템별 발사기 동작({@link org.domi.furnace.api.item.DispenseBehaviors}). */
    default org.domi.furnace.api.item.DispenseBehaviors dispenseBehaviors() { throw new UnsupportedOperationException("dispenseBehaviors"); }

    FurnaceScheduler scheduler();

    /**
     * 블로킹 작업(파일·DB·HTTP)용 실행기. 기본은 이름 붙은 플랫폼 스레드 풀("Furnace Async Thread - N", Paper 비동기 스케줄러와 같은 모양이며
     * {@code synchronized} 안에서 기다리는 옛 JDBC 드라이버도 다른 작업을 막지 않는다). 서버 설정 {@code plugins.async-threads=virtual} 이면 가상 스레드.
     * 어느 쪽이든 월드·엔티티는 스케줄러로 넘겨 만진다.
     */
    Executor asyncExecutor();

    /** 플러그인별 시간 프로파일러(/timings). 서버가 주지 않으면 아무것도 재지 않는 것. */
    default org.domi.furnace.api.profiler.PluginProfiler profiler() { return org.domi.furnace.api.profiler.PluginProfiler.NONE; }

    EventBus events();

    CommandRegistry commands();

    /** 패킷 API. 보내기·가로채기·수정을 다루며 타입은 버전 중립이다. */
    org.domi.furnace.api.packet.PacketService packets();

    /** 가상 엔티티·가짜 플레이어(NPC)·가짜 탭 줄. 패킷 API 위에 쌓은 서비스다. */
    default org.domi.furnace.api.virtual.VirtualEntities virtualEntities() { throw new UnsupportedOperationException("virtualEntities"); }

    /** 가짜 광원. 블록 없이 서버 빛 엔진에 광원을 더하고 뺀다. */
    default org.domi.furnace.api.light.LightSources lightSources() { throw new UnsupportedOperationException("lightSources"); }

    /** 청크 티켓. 플러그인이 청크를 로드된 채로 붙잡는다(소유 플러그인이 꺼지면 자동으로 풀린다). */
    default org.domi.furnace.api.world.ChunkTickets chunkTickets() { throw new UnsupportedOperationException("chunkTickets"); }

    /** 구조물 템플릿. 바닐라 구조물 NBT 로 영역을 저장하고 놓고, 가까운 구조물을 찾는다. */
    default org.domi.furnace.api.structure.Structures structures() { throw new UnsupportedOperationException("structures"); }

    /** 옛 버전 NBT(블록 상태·이름·아이템·블록 엔티티·엔티티)를 이 서버의 버전으로 올리는 데이터 픽서. */
    default org.domi.furnace.api.nbt.NbtDataFixer dataFixer() { throw new UnsupportedOperationException("dataFixer"); }

    /** 실제 엔티티·플레이어의 플레이어별 보이기·숨기기와 변장. */
    default org.domi.furnace.api.entity.EntityViews entityViews() { throw new UnsupportedOperationException("entityViews"); }

    /** 플레이어별 화면 덮어쓰기. 가상 블록·바이옴 층, 월드 보더, 장비 표시를 다룬다. */
    default org.domi.furnace.api.view.PlayerViews playerViews() { throw new UnsupportedOperationException("playerViews"); }

    PermissionManager permissions();

    PluginManager plugins();

    /** 서버 기본 시야 거리(청크). 월드마다 따로 정한 값은 World#viewDistance. */
    int viewDistance();

    /** 시야 거리를 바꾼다(2~32 로 자름, 모든 월드 — 월드별로 정한 값도 덮는다). 접속자에게 set_chunk_cache_radius 를 보내고 청크 전송 범위를 다시 잡는다. */
    void setViewDistance(int chunks);

    /** 서버 기본 시뮬레이션 거리(청크). 월드마다 따로 정한 값은 World#simulationDistance. */
    int simulationDistance();

    /** 시뮬레이션 거리를 바꾼다(2~32 로 자름, 모든 월드 — 월드별로 정한 값도 덮는다). 접속자에게 set_simulation_distance 를 보낸다. */
    void setSimulationDistance(int chunks);

    /**
     * 플러그인이 이 채널의 메시지를 받는다고 알린다(Bukkit registerIncomingPluginChannel). 접속하는 클라이언트와 지금 접속자에게
     * minecraft:register 로 보낸다. 채널은 "네임스페이스:이름" 소문자 형식이고 minecraft:register·unregister·brand 는 쓸 수 없다.
     * 받은 메시지는 그대로 PluginMessageEvent 로 온다(등록과 관계없이). 플러그인이 꺼지면 그 플러그인의 등록은 자동으로 풀린다.
     */
    void registerPluginChannel(org.domi.furnace.api.plugin.FurnacePlugin owner, String channel);

    /** 등록을 푼다. 다른 플러그인도 같은 채널을 등록했으면 클라이언트에는 계속 등록돼 있다. */
    void unregisterPluginChannel(org.domi.furnace.api.plugin.FurnacePlugin owner, String channel);

    /** 모든 플러그인이 등록한 채널(이름순). */
    java.util.SortedSet<String> pluginChannels();

    /**
     * 서버 내부 객체("NMS")에 닿는 공식 다리. 안정 API 로 안 되는 일에만 쓰고, 내부 클래스는 버전마다 바뀔 수 있다
     * ({@link org.domi.furnace.api.internal.Internals} 문서, docs/api/internals.md).
     */
    default org.domi.furnace.api.internal.Internals internals() {
        throw new UnsupportedOperationException("this server implementation does not provide internals access");
    }

    /** 서버를 정상 종료한다(/stop 과 같다). */
    void shutdown();

    /**
     * {@link #shutdown()} 처럼 플러그인 끄기·저장을 마친 뒤 그 종료 코드(0~255)로 끝낸다. 0 이 아닌 값으로 "비정상이라 끈다"·"다시 켜 달라"를
     * 실행 스크립트나 감시 도구에 알린다.
     */
    default void shutdown(int exitCode) { throw new UnsupportedOperationException("shutdown(int)"); }

    /**
     * 서버가 시작한 뒤 센 서버 틱 번호(바닐라 MinecraftServer.tickCount. 틱 머리에서 하나 오르며 0 부터 센다). 저장되지 않고 /tick freeze 중에도 오른다.
     * 아무 스레드.
     */
    default long currentTick() { throw new UnsupportedOperationException("currentTick"); }

    /**
     * 종료가 시작됐는가(ServerShutdownEvent 이후 true). onDisable 에서 "리로드인가 종료인가"를 가릴 때 쓴다.
     * 종료 순서는 docs/api/lifecycle.md.
     */
    boolean isStopping();

    /** 게임 동기화 레지스트리 보기·마법부여 끄기(불만 표 27·32번). */
    default org.domi.furnace.api.registry.GameRegistries gameRegistries() { throw new UnsupportedOperationException("gameRegistries"); }

    /** 게임 규칙(바닐라 + 플러그인 규칙). */
    default org.domi.furnace.api.world.GameRuleRegistry gameRules() { throw new UnsupportedOperationException("gameRules"); }

    /** 데이터 팩 목록·켜고 끄기. */
    default org.domi.furnace.api.datapack.DataPacks dataPacks() { throw new UnsupportedOperationException("dataPacks"); }

    /** 난이도·난이도 프로필. */
    default org.domi.furnace.api.world.DifficultySettings difficulty() { throw new UnsupportedOperationException("difficulty"); }

    /**
     * UUID 로 가리키는 오프라인 플레이어(접속 중이어도 된다). 서버가 한 번도 못 본 UUID 도 받으며 그 경우 name() 은 null.
     */
    default org.domi.furnace.api.entity.OfflinePlayer offlinePlayer(UUID id) { throw new UnsupportedOperationException("offlinePlayer"); }

    /**
     * 이름(대소문자 무시)으로 오프라인 플레이어를 찾는다. 서버가 아는 이름(접속 중 + usercache.json)만 보고 없으면 null.
     * 인증 서버에 묻지 않으므로 아무 스레드에서 불러도 막히지 않는다.
     */
    default org.domi.furnace.api.entity.OfflinePlayer offlinePlayerCached(String name) { throw new UnsupportedOperationException("offlinePlayerCached"); }

    /**
     * 이름(대소문자 무시)으로 프로필을 찾는다. 접속 중인 플레이어(그 플레이어의 속성 포함), 없으면 사용자 캐시(usercache.json, 속성 없음).
     * 캐시에도 없을 때 서버가 오프라인 모드(인증 안 함)면 바닐라 GameProfileCache.get 처럼 오프라인 UUID 프로필을 만들어 캐시에 넣어 돌려준다.
     * 인증 모드에서 캐시에 없으면 empty. 인증 서버에는 묻지 않으니 어느 스레드에서 불러도 막히지 않는다({@link #fetchProfileByName} 이 묻는 쪽).
     */
    default java.util.Optional<org.domi.furnace.api.entity.ProfileData> profileByName(String name) { throw new UnsupportedOperationException("profileByName"); }

    /** UUID 로 접속 중인 플레이어나 사용자 캐시의 프로필을 찾는다(없으면 empty). 막히지 않는다. */
    default java.util.Optional<org.domi.furnace.api.entity.ProfileData> profileById(UUID id) { throw new UnsupportedOperationException("profileById"); }

    /**
     * 접속 중인 플레이어나 사용자 캐시에 있으면 그 프로필을, 없으면 서버 모드와 상관없이 Mojang 에 이름으로 묻는다(결과는 캐시에 넣는다).
     * 오프라인 프로필을 만들어 넣지 않는다. 네트워크라 비동기이고 실패·없는 이름은 empty. 묻기를 서버 설정에 맡기려면 먼저
     * {@link #profileLookups()} 를 본다(호환 계층의 기본 플래그가 그것이다).
     */
    default java.util.concurrent.CompletableFuture<java.util.Optional<org.domi.furnace.api.entity.ProfileData>> fetchProfileByName(String name) {
        throw new UnsupportedOperationException("fetchProfileByName");
    }

    /**
     * 세션 서버에서 UUID 의 프로필을 서명된 속성(스킨 textures)까지 받아 온다(받은 프로필은 캐시에 넣는다). 서버 모드와 상관없이 부르면 묻는다.
     * 묻기를 서버 설정에 맡기려면 먼저 {@link #profileLookups()} 를 본다. 못 찾거나 요청이 막히거나 실패하면 empty. 네트워크라 비동기다.
     */
    default java.util.concurrent.CompletableFuture<java.util.Optional<org.domi.furnace.api.entity.ProfileData>> fetchProfile(UUID id) {
        throw new UnsupportedOperationException("fetchProfile");
    }

    /**
     * 프로필 속성의 Mojang 서명이 맞는가(서버가 아는 Mojang 공개키로 확인). 공개키를 아직 못 받았거나 서명이 없으면 false.
     */
    default boolean verifyProfileProperty(String name, String value, String signature) { return false; }

    /**
     * playerdata 의 &lt;uuid&gt;.dat 파일 이름에서 읽은 UUID(.dat_old 만 남은 것과 이름이 UUID 가 아닌 파일은 뺀다 — Paper getOfflinePlayers 와 같은 기준).
     * **이 스레드에서 디렉터리를 읽는다(블로킹 IO).**
     */
    default java.util.List<java.util.UUID> savedPlayerIdsNow() { throw new UnsupportedOperationException("savedPlayerIdsNow"); }

    /** 플레이어 데이터 파일이 있는 모든 플레이어(디렉터리를 읽으니 비동기). */
    default java.util.concurrent.CompletableFuture<java.util.List<org.domi.furnace.api.entity.OfflinePlayer>> knownPlayers() {
        throw new UnsupportedOperationException("knownPlayers");
    }

    /**
     * 콘솔 입력 줄을 가로챈다(Bukkit 콘솔 Conversation).
     *
     * <p>handler 가 있으면 콘솔에 친 줄은 명령으로 실행되지 않고 handler 가 받는다.
     * handler 는 전역 스레드에서 불리며, {@code ServerCommandEvent} 뒤에 취소되지 않은 줄만 받는다. 줄은 이벤트가 바꾼 값이다.
     * null 을 넘기면 가로채기를 푼다. 마지막에 정한 handler 하나만 쓴다. RCON 은 가로채지 않는다.
     */
    default void consoleInputHandler(java.util.function.Consumer<String> handler) { throw new UnsupportedOperationException("consoleInputHandler"); }

    /** furnace.properties 의 bungeecord(BungeeCord 레거시 IP 포워딩, Spigot settings.bungeecord)가 켜졌는가. */
    default boolean bungeeCordForwarding() { return false; }

    /** furnace.properties {@code allow-end}(bukkit.yml settings.allow-end): 엔드 포털이 작동하는가. */
    default boolean allowEnd() { return true; }

    /**
     * furnace.properties 의 안내 문구(Paper spigot.yml messages.*·bukkit.yml settings.shutdown-message, & 색 코드 원문).
     * 빈 문자열은 바닐라 번역 문구를 쓴다는 뜻이다. 기본값은 Paper 1.21.1 문구.
     */
    default ServerMessages serverMessages() { return ServerMessages.DEFAULT; }

    record ServerMessages(String whitelist, String serverFull, String unknownCommand, String outdatedClient, String outdatedServer, String shutdown) {
        public static final ServerMessages DEFAULT = new ServerMessages("You are not whitelisted on this server!", "The server is full!",
                "Unknown command. Type \"/help\" for help.", "Outdated client! Please use {0}", "Outdated server! I'm still on {0}", "Server closed");
    }

    /** 같은 IP 재접속 제한(밀리초, Paper {@code connection-throttle}). 프록시 뒤이거나 꺼져 있으면 -1. */
    default long connectionThrottleMillis() { return -1; }

    /** 플러그인 업데이트 폴더 이름(plugins/ 아래). */
    default String pluginUpdateFolder() { return "update"; }

    /** furnace.properties {@code commands.send-namespaced}: 접속자에게 "minecraft:이름" 별칭도 보내는가(Paper spigot.yml 과 같은 뜻). */
    default boolean sendNamespacedCommands() { return true; }

    /** server.properties 의 online-mode(접속할 때 Mojang 세션 인증을 하는가). 프록시 뒤라 false 로 둔 서버면 false. */
    default boolean onlineMode() { throw new UnsupportedOperationException("onlineMode"); }

    /**
     * 프로필 API(스킨 textures·이름→UUID)가 Mojang 에 물어볼 수 있는가(Paper usesAuthentication). 온라인 모드이거나 BungeeCord·Velocity 포워딩이면 참이다.
     * 프록시 뒤 online-mode=false 서버도 스킨은 받아야 한다. 기본은 {@link #onlineMode()}.
     */
    default boolean profileLookups() { return onlineMode(); }

    /** server.properties 의 force-gamemode(접속할 때마다 기본 게임 모드로 맞추는가). */
    default boolean forceGameMode() { return false; }

    /** 프록시(BungeeCord·Velocity) 포워딩을 받는 서버인가. */
    default boolean proxyForwarding() { return false; }

    /** OP·밴·IP 밴·화이트리스트 목록. */
    default org.domi.furnace.api.access.AccessLists access() { throw new UnsupportedOperationException("access"); }

    /** 서버 링크 목록(클라이언트 일시정지 메뉴, 바닐라 ServerLinks). */
    default org.domi.furnace.api.net.ServerLinks serverLinks() { throw new UnsupportedOperationException("serverLinks"); }

    /** 발전 과제 목록·트리·플레이어별 진행. */
    default org.domi.furnace.api.advancement.Advancements advancements() { throw new UnsupportedOperationException("advancements"); }

    /** 서비스 레지스트리(권한·경제·플레이스홀더 등 플러그인 사이 공용 인터페이스). */
    default org.domi.furnace.api.service.ServiceRegistry services() { throw new UnsupportedOperationException("services"); }

    /** 플러그인 번역 서비스(번역 파일 등록, 받는 사람 언어로 렌더링). */
    default org.domi.furnace.api.text.translation.TranslationService translations() { throw new UnsupportedOperationException("translations"); }

    /**
     * 서버 전체를 다시 읽는다(/reload confirm, Bukkit Server.reload): 설정 → 데이터 팩 → 플러그인 전체 → ServerLoadEvent(다시 읽기).
     * 전역 스레드의 다음 차례에 돌고, 끝나면 완료된다.
     */
    default java.util.concurrent.CompletableFuture<Void> reload() {
        return java.util.concurrent.CompletableFuture.failedFuture(new UnsupportedOperationException("reload"));
    }
}
