package org.bukkit;

import com.google.common.collect.ImmutableList; // api-copy:import
import java.awt.image.BufferedImage; // api-copy:import
import java.io.Serializable; // api-copy:import
import java.net.InetAddress; // api-copy:import
import java.util.Collections; // api-copy:import
import java.util.Iterator; // api-copy:import
import java.util.Map; // api-copy:import
import java.util.function.Consumer; // api-copy:import
import net.kyori.adventure.text.Component; // api-copy:import
import net.kyori.adventure.text.minimessage.MiniMessage; // api-copy:import
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver; // api-copy:import
import org.bukkit.advancement.Advancement; // api-copy:import
import org.bukkit.boss.KeyedBossBar; // api-copy:import
import org.bukkit.command.CommandException; // api-copy:import
import org.bukkit.entity.EntityFactory; // api-copy:import
import org.bukkit.entity.EntitySnapshot; // api-copy:import
import org.bukkit.entity.SpawnCategory; // api-copy:import
import org.bukkit.event.server.ServerListPingEvent; // api-copy:import
import org.bukkit.inventory.ItemCraftResult; // api-copy:import
import org.bukkit.inventory.ItemStack; // api-copy:import
import org.bukkit.inventory.MenuType; // api-copy:import
import org.bukkit.inventory.Merchant; // api-copy:import
import org.bukkit.inventory.Recipe; // api-copy:import
import org.bukkit.inventory.meta.ItemMeta; // api-copy:import
import org.bukkit.loot.LootTable; // api-copy:import
import org.bukkit.map.MapView; // api-copy:import
import org.bukkit.packs.DataPackManager; // api-copy:import
import org.bukkit.packs.ResourcePack; // api-copy:import
import org.bukkit.permissions.Permissible; // api-copy:import
import org.bukkit.structure.StructureManager; // api-copy:import
import org.bukkit.util.CachedServerIcon; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.Contract; // api-copy:import
import java.io.File;
import java.util.Set;
import org.bukkit.Warning.WarningState;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Entity;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.help.HelpMap;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageRecipient;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.ScoreboardManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.scheduler.BukkitScheduler;

/** 서버. 호환 범위는 docs/api/compat-paper.md. */
public interface Server extends org.bukkit.plugin.messaging.PluginMessageRecipient, net.kyori.adventure.audience.ForwardingAudience {

    /** Paper: 관리자 방송을 받는 권한. */
    String BROADCAST_CHANNEL_ADMINISTRATIVE = "bukkit.broadcast.admin";

    /** Paper: 일반 방송을 받는 권한(기본값 참). */
    String BROADCAST_CHANNEL_USERS = "bukkit.broadcast.user";


    String getName();

    /** 서버 버전 문자열(예: "Furnace 1.0 (MC: 1.21.1)"). */
    String getVersion();

    /** Bukkit API 버전 문자열(예: "1.21.1-R0.1-SNAPSHOT"). */
    String getBukkitVersion();

    /** 마인크래프트 버전(Paper API). */
    String getMinecraftVersion();

    /** 내부 값 창구(데이터 버전·프로토콜 번호 등). 지원 범위는 {@link UnsafeValues}. */
    @Deprecated
    UnsafeValues getUnsafe();

    /** 아이템 메타 공장(종류별 메타를 골라 준다). */
    org.bukkit.inventory.ItemFactory getItemFactory();

    /** 그 형의 레지스트리(이 호환 계층에 없는 형이면 null). */
    default <T extends Keyed> Registry<T> getRegistry(Class<T> tClass) { return org.domi.furnace.compat.paper.CompatRegistries.forType(tClass); }

    /** 태그(없는 태그면 null). */
    default <T extends Keyed> Tag<T> getTag(String registry, NamespacedKey tag, Class<T> clazz) { return org.domi.furnace.compat.paper.CompatTags.get(registry, tag, clazz); }

    /** 그 레지스트리의 태그 전부. */
    default <T extends Keyed> Iterable<Tag<T>> getTags(String registry, Class<T> clazz) { return org.domi.furnace.compat.paper.CompatTags.all(registry, clazz); }

    Logger getLogger();

    PluginManager getPluginManager();


    /** 권한 노드를 다시 읽는다(Paper): 모두 지운 뒤 permissions.yml·플러그인 설명 파일의 권한·Bukkit 기본 권한을 다시 올린다. */

    void reloadPermissions();

    Collection<? extends Player> getOnlinePlayers();

    /** 서버를 정상 종료한다(/stop 과 같다). */
    void shutdown();

    /** 서버가 시작한 뒤 센 틱(Paper MinecraftServer.currentTick — 0 부터, 틱 머리에서 오른다). int 로 넘친다. */
    int getCurrentTick();

    int getMaxPlayers();

    /** 접속 중인 플레이어를 이름(대소문자 무시)으로, 없으면 null. */
    Player getPlayerExact(String name);

    /** 접속 중인 플레이어를 이름 일부로(Bukkit 처럼 정확히 같은 이름을 먼저, 없으면 앞부분이 같은 가장 짧은 이름), 없으면 null. */
    Player getPlayer(String name);

    Player getPlayer(UUID id);

    /** Bukkit Server#getEntity(UUID): 모든 월드에서 찾는다(없으면 null). */
    default org.bukkit.entity.Entity getEntity(UUID uuid) { return null; }

    /** 접속 중이면 그 Player, 아니면 UUID 로 가리키는 OfflinePlayer(한 번도 못 본 UUID 도). */
    org.bukkit.OfflinePlayer getOfflinePlayer(UUID id);

    /**
     * 접속 중이면 그 Player, 아니면 이름의 OfflinePlayer. online-mode 면 서버가 아는 이름(usercache)의 UUID 를,
     * 모르거나 offline-mode 면 오프라인 UUID("OfflinePlayer:" + 이름)를 쓴다. Mojang 에 묻지는 않는다(Bukkit 은 묻고 기다린다 — 차이).
     */
    @Deprecated
    org.bukkit.OfflinePlayer getOfflinePlayer(String name);

    /** Paper: 접속 중이 아닌 이름은 서버 프로필 캐시에 있을 때만 그 플레이어를, 없으면 null. 이름은 비거나 null 일 수 없다. */
    @Nullable
    org.bukkit.OfflinePlayer getOfflinePlayerIfCached(@NotNull String name);

    /** Paper: 이름의 UUID(접속자 → 프록시 온라인 모드면 프로필 캐시, 아니면 오프라인 UUID). 모르면 null. */
    @Nullable
    UUID getPlayerUniqueId(@NotNull String playerName);

    /** 이름 일부가 맞는 접속자 목록. 이름이 정확히 같은 접속자가 있으면 그 하나만. */
    @NotNull
    List<Player> matchPlayer(@NotNull String name);

    /** Paper: 서버가 월드 목록을 훑으며 틱하는 중인지. */
    boolean isTickingWorlds();

    /** 저장 데이터(&lt;uuid&gt;.dat)가 있는 모든 플레이어와 접속자(Paper — 디렉터리를 이 스레드에서 읽는다). */
    org.bukkit.OfflinePlayer[] getOfflinePlayers();

    /** ops.json 의 모든 플레이어. */
    java.util.Set<org.bukkit.OfflinePlayer> getOperators();

    /** server.properties 의 online-mode. */
    boolean getOnlineMode();

    List<World> getWorlds();

    World getWorld(String name);

    World getWorld(UUID id);

    /**
     * 새 월드를 만들거나 그 폴더를 불러온다(Paper CraftServer#createWorld). 같은 이름의 월드가 이미 있으면 그 월드. 돌아올 때 월드가 돌고 있고
     * WorldInitEvent·WorldLoadEvent 가 지나갔다.
     */
    World createWorld(WorldCreator creator);

    /** 옛 ChunkGenerator#generateChunkData 가 돌려줄 빈 청크 데이터(Paper CraftServer#createChunkData — 그 월드 높이). */
    @Deprecated
    default org.bukkit.generator.ChunkGenerator.ChunkData createChunkData(World world) {
        if (world == null) throw new IllegalArgumentException("World cannot be null");
        return org.domi.furnace.compat.paper.BukkitChunkGenerators.createOldChunkData(world.getMinHeight(), world.getMaxHeight());
    }

    int broadcastMessage(String message);

    /** 그 권한을 가진(값이 정해져 참인) 접속자·콘솔에게 보낸다. 받은 수를 돌려준다. */
    int broadcast(String message, String permission);

    /** Paper: 모두에게 알린다(broadcastMessage 의 컴포넌트 판). 받은 수를 돌려준다. */
    int broadcast(net.kyori.adventure.text.Component message);

    /** Paper: 그 권한을 가진 발신자(명령 블록 제외)에게 BroadcastMessageEvent 를 거쳐 보낸다. 받은 수를 돌려준다(취소면 0). */
    int broadcast(net.kyori.adventure.text.Component message, String permission);

    ConsoleCommandSender getConsoleSender();

    boolean dispatchCommand(CommandSender sender, String commandLine);

    String getMotd();

    int getViewDistance();

    /** Paper(폐기 예정): Bukkit 데이터 팩 보기. */
    @Deprecated(forRemoval = true, since = "1.20")
    org.bukkit.packs.DataPackManager getDataPackManager();

    /** Gets the structure manager for loading and saving structures. */
    org.bukkit.structure.StructureManager getStructureManager();

    /** Paper: 데이터 팩 목록·켜고 끄기(T-141 E4b). */
    default io.papermc.paper.datapack.DatapackManager getDatapackManager() { return org.domi.furnace.compat.paper.CompatDatapacks.INSTANCE; }

    int getSimulationDistance();

    /** 옛 스케줄러(틱 단위). 동기 작업은 전역(주) 스레드에서 한 줄로 돈다. */
    BukkitScheduler getScheduler();

    /** Paper 비동기 스케줄러(벽시계 시간, 서버 스레드 밖 풀). */
    io.papermc.paper.threadedregions.scheduler.AsyncScheduler getAsyncScheduler();

    /** Paper 전역 스케줄러(서버 틱, 전역 스레드). */
    io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler getGlobalRegionScheduler();

    /** Paper region 스케줄러(청크를 가진 region 스레드). */
    io.papermc.paper.threadedregions.scheduler.RegionScheduler getRegionScheduler();

    /** 플러그인끼리 서비스를 주고받는 곳. */
    ServicesManager getServicesManager();

    /** 플러그인 채널 메신저(서버마다 하나). */
    org.bukkit.plugin.messaging.Messenger getMessenger();

    /** /help 항목 모음. 넣은 항목은 보관되지만 Furnace 의 /help 는 아직 보이지 않는다. */
    org.bukkit.help.HelpMap getHelpMap();

    /** 지금 스레드가 "주 스레드"인가: 전역 스레드이거나, 호환 계층이 옛 코드를 돌리려고 표시한 스레드. */
    boolean isPrimaryThread();

    /** 지울 예정인 API 를 쓸 때 경고를 낼지(Paper bukkit.yml settings.deprecated-verbose). Furnace 는 시스템 속성 furnace.compat.deprecated-verbose(on/off/default), 없으면 default. */
    org.bukkit.Warning.WarningState getWarningState();

    /** 이 서버의 명령 지도. */
    CommandMap getCommandMap();

    /** 이름이나 별칭으로 찾은 플러그인 명령(플러그인 명령이 아니면 null). */
    org.bukkit.command.PluginCommand getPluginCommand(String name);

    /** 기본 상태의 블록 데이터. 블록이 아니면 IllegalArgumentException. */
    org.bukkit.block.data.BlockData createBlockData(Material material);

    /** "oak_stairs[facing=north]" 같은 문자열에서(적지 않은 속성은 기본값). 잘못이면 IllegalArgumentException. */
    org.bukkit.block.data.BlockData createBlockData(String data);

    org.bukkit.block.data.BlockData createBlockData(Material material, String data);

    /** 프로필(Bukkit 꼴). UUID 와 이름이 둘 다 없거나 이름이 비었으면 IllegalArgumentException. */
    org.bukkit.profile.PlayerProfile createPlayerProfile(UUID uniqueId);

    org.bukkit.profile.PlayerProfile createPlayerProfile(String name);

    org.bukkit.profile.PlayerProfile createPlayerProfile(UUID uniqueId, String name);

    /** Paper 프로필. 그 UUID·이름의 플레이어가 접속 중이면 그 플레이어의 속성(스킨)을 복사해 담는다. */
    com.destroystokyo.paper.profile.PlayerProfile createProfile(UUID uuid);

    com.destroystokyo.paper.profile.PlayerProfile createProfile(String name);

    com.destroystokyo.paper.profile.PlayerProfile createProfile(UUID uuid, String name);

    /** 접속 중인 플레이어와 UUID·이름이 모두 같을 때만 그 플레이어의 프로필(속성 포함)을 담고, 아니면 주어진 값 그대로(속성은 접속 중 플레이어의 것을 복사). */
    com.destroystokyo.paper.profile.PlayerProfile createProfileExact(UUID uuid, String name);

    /** 플러그인이 만드는 상인(거래 창을 열 수 있다). title 이 null 이면 빈 제목. */
    org.bukkit.inventory.Merchant createMerchant(net.kyori.adventure.text.Component title);

    @Deprecated
    org.bukkit.inventory.Merchant createMerchant(String title);

    /**
     * 플러그인 인벤토리(창으로 열 수 있는 가상 보관함). Furnace 보관함 메뉴(org.domi.furnace.api.menu.Menu#storage) 위에 있다.
     * 크기는 9..54 의 9 배수. 종류로 만들 때는 상자·발사기·깔때기 모양만 된다(나머지는 UnsupportedFeature).
     */
    Inventory createInventory(InventoryHolder owner, int size);

    Inventory createInventory(InventoryHolder owner, int size, String title);

    Inventory createInventory(InventoryHolder owner, InventoryType type);

    Inventory createInventory(InventoryHolder owner, InventoryType type, String title);

    /** Paper: Adventure 제목의 상자 인벤토리(9..54 의 9 배수). */
    Inventory createInventory(InventoryHolder owner, int size, net.kyori.adventure.text.Component title);

    /** Paper: Adventure 제목의 그 종류 인벤토리. */
    Inventory createInventory(InventoryHolder owner, InventoryType type, net.kyori.adventure.text.Component title);

    /** 보스 막대(처음엔 보이고 보는 사람이 없다). Furnace 보스 막대(org.domi.furnace.api.bossbar.BossBar) 위에 있다. */
    org.bukkit.boss.BossBar createBossBar(String title, org.bukkit.boss.BarColor color, org.bukkit.boss.BarStyle style, org.bukkit.boss.BarFlag... flags);

    /** 서버가 저장하는 이름 붙은 보스바(/bossbar 와 같은 것)를 만든다. 같은 키가 있으면 덮어쓴다(바닐라 CustomBossEvents.create 와 같음). */
    org.bukkit.boss.KeyedBossBar createBossBar(NamespacedKey key, String title, org.bukkit.boss.BarColor color, org.bukkit.boss.BarStyle style, org.bukkit.boss.BarFlag... flags);

    /** MOTD 를 지금부터 바꾼다(server.properties 는 그대로). */
    void setMotd(String motd);

    /** MOTD 를 지금부터 바꾼다(§ 서식 글자로 바꿔 저장한다). */
    void motd(net.kyori.adventure.text.Component motd);

    /** 접속 가능 인원을 지금부터 바꾼다(server.properties 는 그대로). 이미 접속한 사람은 내보내지 않는다. */
    void setMaxPlayers(int maxPlayers);

    /** Paper 1.21.2+: pause-when-empty-seconds(0 이하 = 멈추지 않음). */
    int getPauseWhenEmptyTime();

    void setPauseWhenEmptyTime(int seconds);

    /** 비어서 게임 틱이 멈춰 있는가. */
    boolean isPaused();

    /** value 가 거짓이면 이 플러그인이 켜져 있는 동안(또는 참으로 다시 부를 때까지) 빈 서버가 멈추지 않는다. */
    void allowPausing(org.bukkit.plugin.Plugin plugin, boolean value);

    /** 네모 안의 청크가 모두 지금 region 것인가. */
    boolean isOwnedByCurrentRegion(World world, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ);

    /** enforce-whitelist 를 지금부터 바꾼다(server.properties 는 그대로). */
    void setWhitelistEnforced(boolean value);

    /** 64x64 이미지 파일에서 서버 아이콘을 만든다. 파일이 아니거나 읽을 수 없거나 크기가 틀리면 IllegalArgumentException. */
    org.bukkit.util.CachedServerIcon loadServerIcon(java.io.File file) throws IllegalArgumentException, Exception;

    /** 64x64 이미지에서 서버 아이콘을 만든다. */
    org.bukkit.util.CachedServerIcon loadServerIcon(java.awt.image.BufferedImage image) throws IllegalArgumentException, Exception;

    /** 지금 서버 아이콘(server-icon.png), 없으면 null. */
    org.bukkit.util.CachedServerIcon getServerIcon();

    /** 접속 중인 플레이어를 모두 저장한다(바닐라 PlayerList.saveAll). 다 쓸 때까지 기다린다. */
    void savePlayers();

    /** 월드를 내린다(save 면 저장 뒤). 오버월드·플레이어가 있는 월드·취소된 WorldUnloadEvent 는 false. Furnace 는 네더·엔드도 내리지 않는다(false). */
    boolean unloadWorld(String name, boolean save);

    boolean unloadWorld(World world, boolean save);

    /** 월드에 묶이지 않은 새 경계(가상 경계: 크기·중심만 가지며 어떤 월드에도 적용되지 않는다, getWorld() 는 null). */
    WorldBorder createWorldBorder();

    /** 블록 데이터를 만들고 consumer 로 고친 뒤 돌려준다(consumer 가 null 이면 그대로). */
    org.bukkit.block.data.BlockData createBlockData(Material material, java.util.function.Consumer<? super org.bukkit.block.data.BlockData> consumer);

    /** 지금 있는 이름 붙은 보스바. */
    java.util.Iterator<org.bukkit.boss.KeyedBossBar> getBossBars();

    /** 키의 이름 붙은 보스바, 없으면 null. */
    org.bukkit.boss.KeyedBossBar getBossBar(NamespacedKey key);

    /** 이름 붙은 보스바를 지운다(보던 사람에게서도). 있었으면 true. */
    boolean removeBossBar(NamespacedKey key);

    /** 점수판 관리자(주 점수판·새 점수판). 서버 점수판(바닐라 명령·저장과 같은 것) 위에 있다. */
    org.bukkit.scoreboard.ScoreboardManager getScoreboardManager();

    /** 이름으로 점수판 기준(모르는 이름은 dummy 처럼 동작). */
    org.bukkit.scoreboard.Criteria getScoreboardCriteria(String name);

    // ---- 서버 설정 조회(Paper CraftServer — server.properties·실행 값)

    /** 받는 포트(--port 가 있으면 그 값). */
    int getPort();

    /** server.properties server-ip(비면 ""). */
    String getIp();

    /** server.properties level-type(정규화한 값, 예 "minecraft:normal"). */
    String getWorldType();

    /** 기본 월드(오버월드) 생성 설정의 구조물 생성. */
    boolean getGenerateStructures();

    int getMaxWorldSize();

    /** Furnace 는 엔드를 끄는 설정이 없다 — 늘 true(Paper bukkit.yml settings.allow-end 기본값). */
    boolean getAllowEnd();

    boolean getAllowNether();

    boolean getAllowFlight();

    boolean isHardcore();

    boolean hasWhitelist();

    void setWhitelist(boolean value);

    boolean isWhitelistEnforced();

    /** 잠수 추방 시간(분, 0 = 끔). */
    int getIdleTimeout();

    void setIdleTimeout(int threshold);

    /** server.properties spawn-protection. */
    int getSpawnRadius();

    /** Paper 는 bukkit.yml settings.spawn-radius 에만 쓰고 getSpawnRadius 는 바뀌지 않는다 — Furnace 도 같은 결과(아무것도 바꾸지 않음). */
    void setSpawnRadius(int value);

    GameMode getDefaultGameMode();

    void setDefaultGameMode(GameMode mode);

    boolean isLoggingIPs();

    boolean isEnforcingSecureProfiles();

    boolean isAcceptingTransfers();

    boolean getHideOnlinePlayers();

    int getMaxChainedNeighborUpdates();

    /** 월드 폴더들이 있는 폴더(기본 월드 폴더의 부모). */
    java.io.File getWorldContainer();

    /** 플러그인 jar 폴더. */
    java.io.File getPluginsFolder();

    /** 서버 리소스 팩 주소(없으면 ""). */
    String getResourcePack();

    /** 서버 리소스 팩 SHA-1(대문자, 없으면 ""). */
    String getResourcePackHash();

    /** 서버 리소스 팩 안내 글(§ 서식, 없으면 ""). */
    String getResourcePackPrompt();

    boolean isResourcePackRequired();

    List<String> getInitialEnabledPacks();

    List<String> getInitialDisabledPacks();

    boolean isStopping();

    /** 최근 1분·5분·15분 TPS(활성 region 평균, 아직 잴 수 없으면 20). */
    double[] getTPS();

    /** 최근 region 틱 소요 시간의 평균(밀리초). Paper 는 서버 틱 5초 표본의 평균. */
    double getAverageTickTime();

    /** 최근 틱 소요 시간 표본(나노초, 길이 100). */
    long[] getTickTimes();

    /** 서버 틱 속도·정지·sprint 제어(/tick). */
    ServerTickManager getServerTickManager();

    net.kyori.adventure.text.Component motd();

    /** 권한 없음 메시지(§ 서식). */
    String getPermissionMessage();

    net.kyori.adventure.text.Component permissionMessage();

    int getMonsterSpawnLimit();

    int getAnimalSpawnLimit();

    int getWaterAnimalSpawnLimit();

    int getWaterAmbientSpawnLimit();

    int getWaterUndergroundCreatureSpawnLimit();

    int getAmbientSpawnLimit();

    /** Paper: 밴 목록(이 종류 밴 목록은 목록만 고치고 접속 중인 사람은 내보내지 않는다). */
    @Deprecated
    <T extends BanList<?>> T getBanList(BanList.Type type);

    /** Paper: 형으로 고르는 밴 목록. */
    <B extends BanList<E>, E> B getBanList(io.papermc.paper.ban.BanListType<B> type);

    /** Paper: IP 를 밴한다(목록에만 쓴다). */
    void banIP(String address);

    void banIP(java.net.InetAddress address);

    void unbanIP(String address);

    void unbanIP(java.net.InetAddress address);

    /** Paper: 밴된 플레이어(banned-players.json). */
    java.util.Set<org.bukkit.OfflinePlayer> getBannedPlayers();

    /** Paper: 밴된 IP 주소(banned-ips.json). */
    java.util.Set<String> getIPBans();

    /** Paper: 화이트리스트에 있는 플레이어(whitelist.json). */
    java.util.Set<org.bukkit.OfflinePlayer> getWhitelistedPlayers();

    /** Paper: whitelist.json 을 다시 읽는다. */
    void reloadWhitelist();

    /** Paper: 채팅 미리보기는 1.19.3 부터 없어 항상 false. */
    @Deprecated
    boolean shouldSendChatPreviews();

    /** Paper: bukkit.yml settings.update-folder(기본 "update"). */
    String getUpdateFolder();

    /** Paper: 플러그인 폴더 아래 업데이트 폴더. */
    java.io.File getUpdateFolderFile();

    /** Paper: 서버 설정의 리소스 팩(없으면 null). */
    @org.jetbrains.annotations.Nullable org.bukkit.packs.ResourcePack getServerResourcePack();

    /** Paper: 명령 결과 글을 feedback 으로 넘기는 발신자(권한은 콘솔과 같다). */
    org.bukkit.command.CommandSender createCommandSender(java.util.function.Consumer<? super net.kyori.adventure.text.Component> feedback);

    /** Paper: 데이터(발전 과제·전리품 표·태그·레시피 등)만 다시 읽는다(바닐라 /reload 와 같다). */
    void reloadData();

    /** Paper: 설정·데이터 팩·플러그인을 모두 다시 읽는다(/reload confirm). */
    void reload();

    /** Paper: 발전 과제·태그·레시피를 접속자 전원에게 다시 보낸다. */
    void updateResources();

    /** Paper: commands.yml 의 aliases(이름 → 실행할 명령 줄들). 파일에서 읽은 지금 값이다. */
    java.util.Map<String, String[]> getCommandAliases();

    /** Paper: commands.yml 을 다시 읽어 서버 별칭을 새로 올린다. 읽기에 실패하면 false(예외는 서버 로그에). */
    boolean reloadCommandAliases();

    /** Paper: 데이터 팩 키로 전리품 표를 찾는다. 없는 키는 null. */
    @org.jetbrains.annotations.Nullable org.bukkit.loot.LootTable getLootTable(org.bukkit.NamespacedKey key);

    /** Paper: EntitySnapshot 을 문자열에서 만드는 공장. */
    @org.jetbrains.annotations.NotNull org.bukkit.entity.EntityFactory getEntityFactory();

    /** 선택자(@e[...] 따위)로 엔티티를 고른다. 틀리면 IllegalArgumentException. */
    @org.jetbrains.annotations.NotNull java.util.List<org.bukkit.entity.Entity> selectEntities(@org.jetbrains.annotations.NotNull org.bukkit.command.CommandSender sender,
            @org.jetbrains.annotations.NotNull String selector) throws IllegalArgumentException;

    /** Paper: 양조 레시피 관리. */
    @org.jetbrains.annotations.NotNull org.bukkit.potion.PotionBrewer getPotionBrewer();

    /** Paper: 몹 목표(goal) 넣기·빼기·보기. */
    @org.jetbrains.annotations.NotNull com.destroystokyo.paper.entity.ai.MobGoals getMobGoals();

    /** Paper: 서버 종료 때 플레이어에게 보이는 문구(bukkit.yml settings.shutdown-message, 기본 "Server closed"). */
    String getShutdownMessage();

    /** Paper: {@link #getShutdownMessage()} 를 § 서식으로 읽은 Component(없으면 null). */
    net.kyori.adventure.text.Component shutdownMessage();

    /** Paper: bukkit.yml settings.connection-throttle(프록시가 앞에 있으면 -1). */
    long getConnectionThrottle();

    /** Paper: 몹 분류별 스폰 한도. MISC 는 한도가 없어 IllegalArgumentException. */
    int getSpawnLimit(org.bukkit.entity.SpawnCategory spawnCategory);

    /** Paper: 몹 분류별 스폰 주기(틱). MISC 는 IllegalArgumentException. */
    int getTicksPerSpawns(org.bukkit.entity.SpawnCategory spawnCategory);

    /** Paper: 자동완성이 null 을 돌려줄 때 플레이어 이름을 제안할지(paper-global commands). */
    boolean suggestPlayerNamesWhenNullTabCompletions();

    int getTicksPerAnimalSpawns();

    int getTicksPerMonsterSpawns();

    int getTicksPerWaterSpawns();

    int getTicksPerWaterAmbientSpawns();

    int getTicksPerWaterUndergroundCreatureSpawns();

    int getTicksPerAmbientSpawns();

    // ---- 이름 키로 월드 찾기·지역 소유(Paper·Folia API)

    /** 차원 키(예 minecraft:overworld)로 월드. */
    default World getWorld(NamespacedKey worldKey) { return getWorld((net.kyori.adventure.key.Key) worldKey); }

    World getWorld(net.kyori.adventure.key.Key worldKey);

    /** 지금 스레드가 그 위치의 청크를 가진 region 스레드인가(전역 빌림 구간이면 빌려 본다). */
    boolean isOwnedByCurrentRegion(Location location);

    /** squareRadiusChunks 안의 청크를 모두 가졌는가. */
    boolean isOwnedByCurrentRegion(Location location, int squareRadiusChunks);

    default boolean isOwnedByCurrentRegion(org.bukkit.block.Block block) { return isOwnedByCurrentRegion(block.getLocation()); }

    boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ);

    boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ, int squareRadiusChunks);

    boolean isOwnedByCurrentRegion(World world, io.papermc.paper.math.Position position);

    boolean isOwnedByCurrentRegion(World world, io.papermc.paper.math.Position position, int squareRadiusChunks);

    boolean isOwnedByCurrentRegion(org.bukkit.entity.Entity entity);

    /**
     * Folia: 지금 스레드가 전역 틱 스레드인가(호환 계층이 옛 코드를 돌리려고 "주 스레드"로 표시한 스레드는 아니다 — {@link #isPrimaryThread} 와 다르다).
     * 서버가 아직 없으면 false.
     */
    default boolean isGlobalTickThread() {
        try {
            return org.domi.furnace.compat.thread.PrimaryThread.isGlobalThread(org.domi.furnace.api.Furnace.server());
        } catch (IllegalStateException e) {
            return false;
        }
    }

    /** Spigot 서버 확장(설정 읽기·방송·재시작). */
    Spigot spigot();

    /**
     * Paper {@code Server.Spigot}: 설정 파일 읽기, 구성요소 방송, 재시작.
     * Furnace 에는 bukkit.yml·spigot.yml·paper-global.yml 파일이 없다 — 여기 기본은 빈 설정이고, 서버 구현이 실제 값을 담아 준다({@code ServerSpigot}).
     */
    class Spigot {
        private final org.bukkit.configuration.file.YamlConfiguration empty = new org.bukkit.configuration.file.YamlConfiguration();

        /** 옛 Spigot 의 설정(spigot.yml 자리). */
        @Deprecated
        public org.bukkit.configuration.file.YamlConfiguration getConfig() { return empty; }

        public org.bukkit.configuration.file.YamlConfiguration getBukkitConfig() { return empty; }

        public org.bukkit.configuration.file.YamlConfiguration getSpigotConfig() { return empty; }

        public org.bukkit.configuration.file.YamlConfiguration getPaperConfig() { return empty; }

        /** CraftBukkit Spigot.broadcast: 접속자마다 spigot().sendMessage 로 보낸다. */
        public void broadcast(net.md_5.bungee.api.chat.BaseComponent component) {
            for (org.bukkit.entity.Player player : Bukkit.getOnlinePlayers()) player.spigot().sendMessage(component);
        }

        public void broadcast(net.md_5.bungee.api.chat.BaseComponent... components) {
            for (org.bukkit.entity.Player player : Bukkit.getOnlinePlayers()) player.spigot().sendMessage(components);
        }

        /** 재시작 스크립트가 없는 Spigot 처럼 안내하고 끈다(Furnace 는 재시작 스크립트를 돌리지 않는다). */
        public void restart() {
            Bukkit.getLogger().warning("Attempt to restart with no restart script configured!");
            Bukkit.shutdown();
        }
    }

    // Paper start
    /**
     * Sends the component to all online players.
     *
     * @param component the component to send
     * @deprecated use {@code sendMessage} methods that accept {@link net.kyori.adventure.text.Component}
     */
    @Deprecated
    public default void broadcast(@NotNull net.md_5.bungee.api.chat.BaseComponent component) {
        spigot().broadcast(component);
    }

    /**
     * Sends an array of components as a single message to all online players.
     *
     * @param components the components to send
     * @deprecated use {@code sendMessage} methods that accept {@link net.kyori.adventure.text.Component}
     */
    @Deprecated
    public default void broadcast(@NotNull net.md_5.bungee.api.chat.BaseComponent... components) {
        spigot().broadcast(components);
    }


    /**
     * Gets the server links that are sent to the client in the pause menu.
     *
     * @return the server links
     */
    @NotNull
    ServerLinks getServerLinks();

    /**
     * Get the advancement specified by this key.
     *
     * @param key unique advancement key
     * @return advancement or null if not exists
     */
    @Nullable
    org.bukkit.advancement.Advancement getAdvancement(@NotNull NamespacedKey key);

    /**
     * Get an iterator through all advancements. Advancements cannot be removed
     * from this iterator,
     *
     * @return an advancement iterator
     */
    @NotNull
    java.util.Iterator<org.bukkit.advancement.Advancement> advancementIterator();

    /**
     * Get the map from the given item ID.
     *
     * @param id the id of the map to get
     * @return a map view if it exists, or null otherwise
     * @deprecated Magic value
     */
    @Deprecated
    @Nullable
    org.bukkit.map.MapView getMap(int id);

    /**
     * Create a new map with an automatically assigned ID.
     *
     * @param world the world the map will belong to
     * @return a newly created map view
     */
    @NotNull
    org.bukkit.map.MapView createMap(@NotNull World world);

    /** Creates an explorer map (Paper Server#createExplorerMap). */
    @Deprecated
    @org.jetbrains.annotations.NotNull
    org.bukkit.inventory.ItemStack createExplorerMap(@org.jetbrains.annotations.NotNull World world, @org.jetbrains.annotations.NotNull Location location,
                                                     @org.jetbrains.annotations.NotNull StructureType structureType);

    @Deprecated
    @org.jetbrains.annotations.NotNull
    org.bukkit.inventory.ItemStack createExplorerMap(@org.jetbrains.annotations.NotNull World world, @org.jetbrains.annotations.NotNull Location location,
                                                     @org.jetbrains.annotations.NotNull StructureType structureType, int radius, boolean findUnexplored);

    default @org.jetbrains.annotations.Nullable org.bukkit.inventory.ItemStack createExplorerMap(@org.jetbrains.annotations.NotNull World world,
            @org.jetbrains.annotations.NotNull Location location, @org.jetbrains.annotations.NotNull org.bukkit.generator.structure.StructureType structureType,
            @org.jetbrains.annotations.NotNull org.bukkit.map.MapCursor.Type mapIcon) {
        return this.createExplorerMap(world, location, structureType, mapIcon, 100, true);
    }

    @org.jetbrains.annotations.Nullable
    org.bukkit.inventory.ItemStack createExplorerMap(@org.jetbrains.annotations.NotNull World world, @org.jetbrains.annotations.NotNull Location location,
            @org.jetbrains.annotations.NotNull org.bukkit.generator.structure.StructureType structureType, @org.jetbrains.annotations.NotNull org.bukkit.map.MapCursor.Type mapIcon,
            int radius, boolean findUnexplored);

    // ---- 레시피 (Paper Server.java 와 같은 선언)
    void updateRecipes();

    boolean addRecipe(@org.jetbrains.annotations.Nullable org.bukkit.inventory.Recipe recipe);

    boolean addRecipe(@org.jetbrains.annotations.Nullable org.bukkit.inventory.Recipe recipe, boolean resendRecipes);

    @org.jetbrains.annotations.NotNull
    List<org.bukkit.inventory.Recipe> getRecipesFor(@org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack result);

    @org.jetbrains.annotations.Nullable
    org.bukkit.inventory.Recipe getRecipe(@org.jetbrains.annotations.NotNull NamespacedKey recipeKey);

    @org.jetbrains.annotations.Nullable
    org.bukkit.inventory.Recipe getCraftingRecipe(@org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack[] craftingMatrix, @org.jetbrains.annotations.NotNull World world);

    @org.jetbrains.annotations.NotNull
    org.bukkit.inventory.ItemStack craftItem(@org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack[] craftingMatrix, @org.jetbrains.annotations.NotNull World world,
            @org.jetbrains.annotations.NotNull org.bukkit.entity.Player player);

    @org.jetbrains.annotations.NotNull
    org.bukkit.inventory.ItemStack craftItem(@org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack[] craftingMatrix, @org.jetbrains.annotations.NotNull World world);

    @org.jetbrains.annotations.NotNull
    org.bukkit.inventory.ItemCraftResult craftItemResult(@org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack[] craftingMatrix, @org.jetbrains.annotations.NotNull World world,
            @org.jetbrains.annotations.NotNull org.bukkit.entity.Player player);

    @org.jetbrains.annotations.NotNull
    org.bukkit.inventory.ItemCraftResult craftItemResult(@org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack[] craftingMatrix, @org.jetbrains.annotations.NotNull World world);

    @org.jetbrains.annotations.NotNull
    java.util.Iterator<org.bukkit.inventory.Recipe> recipeIterator();

    void clearRecipes();

    void resetRecipes();

    boolean removeRecipe(@org.jetbrains.annotations.NotNull NamespacedKey key);

    boolean removeRecipe(@org.jetbrains.annotations.NotNull NamespacedKey key, boolean resendRecipes);

    // Paper end

    /**
     * Sends a message with the MiniMessage format to the server.
     * <p>
     * See <a href="https://docs.advntr.dev/minimessage/">MiniMessage docs</a>
     * for more information on the format.
     *
     * @param message MiniMessage content
     */
    default void sendRichMessage(final @NotNull String message) {
        this.sendMessage(MiniMessage.miniMessage().deserialize(message, this));
    }

    /**
     * Sends a message with the MiniMessage format to the server.
     * <p>
     * See <a href="https://docs.advntr.dev/minimessage/">MiniMessage docs</a> and <a href="https://docs.advntr.dev/minimessage/dynamic-replacements">MiniMessage Placeholders docs</a>
     * for more information on the format.
     *
     * @param message MiniMessage content
     * @param resolvers resolvers to use
     */
    default void sendRichMessage(final @NotNull String message, final @NotNull TagResolver... resolvers) {
        this.sendMessage(MiniMessage.miniMessage().deserialize(message, this, resolvers));
    }

    /**
     * Sends a plain message to the server.
     *
     * @param message plain message
     */
    default void sendPlainMessage(final @NotNull String message) {
        this.sendMessage(Component.text(message));
    }

    org.bukkit.inventory.Merchant createMerchant();

    void restart();

    /**
     * Retrieves the server configuration.
     */
    io.papermc.paper.configuration.ServerConfiguration getServerConfig();

    /**
     * Gets whether the default gamemode is being enforced.
     */
    boolean forcesDefaultGameMode();
}
