package org.bukkit;

import io.papermc.paper.configuration.ServerConfiguration; // api-copy:import
import net.kyori.adventure.text.Component; // api-copy:import
import com.google.common.collect.ImmutableList; // api-copy:import
import java.awt.image.BufferedImage; // api-copy:import
import java.io.File; // api-copy:import
import java.io.Serializable; // api-copy:import
import java.net.InetAddress; // api-copy:import
import java.util.Collections; // api-copy:import
import java.util.Iterator; // api-copy:import
import java.util.Map; // api-copy:import
import java.util.Set; // api-copy:import
import java.util.function.Consumer; // api-copy:import
import org.bukkit.Warning.WarningState; // api-copy:import
import org.bukkit.advancement.Advancement; // api-copy:import
import org.bukkit.block.data.BlockData; // api-copy:import
import org.bukkit.boss.BarColor; // api-copy:import
import org.bukkit.boss.BarFlag; // api-copy:import
import org.bukkit.boss.BarStyle; // api-copy:import
import org.bukkit.boss.BossBar; // api-copy:import
import org.bukkit.boss.KeyedBossBar; // api-copy:import
import org.bukkit.command.CommandException; // api-copy:import
import org.bukkit.command.PluginCommand; // api-copy:import
import org.bukkit.entity.Entity; // api-copy:import
import org.bukkit.entity.EntityFactory; // api-copy:import
import org.bukkit.entity.EntitySnapshot; // api-copy:import
import org.bukkit.entity.SpawnCategory; // api-copy:import
import org.bukkit.event.inventory.InventoryType; // api-copy:import
import org.bukkit.event.server.ServerListPingEvent; // api-copy:import
import org.bukkit.generator.ChunkGenerator; // api-copy:import
import org.bukkit.help.HelpMap; // api-copy:import
import org.bukkit.inventory.Inventory; // api-copy:import
import org.bukkit.inventory.InventoryHolder; // api-copy:import
import org.bukkit.inventory.ItemCraftResult; // api-copy:import
import org.bukkit.inventory.ItemFactory; // api-copy:import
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
import org.bukkit.plugin.messaging.Messenger; // api-copy:import
import org.bukkit.profile.PlayerProfile; // api-copy:import
import org.bukkit.scoreboard.Criteria; // api-copy:import
import org.bukkit.scoreboard.ScoreboardManager; // api-copy:import
import org.bukkit.structure.StructureManager; // api-copy:import
import org.bukkit.util.CachedServerIcon; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.Contract; // api-copy:import
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.scheduler.BukkitScheduler;

/** 정적 입구 — Server 의 같은 메서드를 부른다. 서버가 정해지기 전에는 getServer() 가 null. */
public final class Bukkit {

    private static volatile Server server;

    private Bukkit() {}

    public static Server getServer() { return server; }

    /** 호환 모듈 전용 — 한 번만 정할 수 있다(같은 객체를 다시 정하는 것은 괜찮다). */
    public static void setServer(Server s) {
        synchronized (Bukkit.class) {
            if (server != null && server != s) throw new UnsupportedOperationException("Cannot redefine singleton Server");
            server = s;
        }
    }

    private static Server s() {
        Server x = server;
        if (x == null) throw new IllegalStateException("the server is not ready yet");
        return x;
    }

    public static String getName() { return s().getName(); }

    public static String getVersion() { return s().getVersion(); }

    public static String getBukkitVersion() { return s().getBukkitVersion(); }

    public static String getMinecraftVersion() { return s().getMinecraftVersion(); }

    @Deprecated
    public static UnsafeValues getUnsafe() { return s().getUnsafe(); }

    public static org.bukkit.inventory.ItemFactory getItemFactory() { return s().getItemFactory(); }

    /** 서버가 없어도(시험·정적 초기화) 답한다 — 값이 고정 목록이라서. */
    public static <T extends Keyed> Registry<T> getRegistry(Class<T> tClass) { return org.domi.furnace.compat.paper.CompatRegistries.forType(tClass); }

    /** 태그(Bukkit.getTag) — 없는 태그면 null. 호환 모듈이 Furnace 서버를 쥐고 있을 때 답한다(Bukkit 서버 객체는 필요 없다). */
    public static <T extends Keyed> Tag<T> getTag(String registry, NamespacedKey tag, Class<T> clazz) { return org.domi.furnace.compat.paper.CompatTags.get(registry, tag, clazz); }

    /** 그 레지스트리의 태그 전부. */
    public static <T extends Keyed> Iterable<Tag<T>> getTags(String registry, Class<T> clazz) { return org.domi.furnace.compat.paper.CompatTags.all(registry, clazz); }

    public static Logger getLogger() { return s().getLogger(); }

    public static PluginManager getPluginManager() { return s().getPluginManager(); }

    public static void reloadPermissions() { s().reloadPermissions(); }

    public static Collection<? extends Player> getOnlinePlayers() { return s().getOnlinePlayers(); }

    public static void shutdown() { s().shutdown(); }

    public static int getCurrentTick() { return s().getCurrentTick(); }

    public static int getMaxPlayers() { return s().getMaxPlayers(); }

    public static Player getPlayerExact(String name) { return s().getPlayerExact(name); }

    public static Player getPlayer(String name) { return s().getPlayer(name); }

    public static Player getPlayer(UUID id) { return s().getPlayer(id); }

    public static org.bukkit.entity.Entity getEntity(UUID uuid) { return s().getEntity(uuid); }

    public static OfflinePlayer getOfflinePlayer(UUID id) { return s().getOfflinePlayer(id); }

    @Deprecated
    public static OfflinePlayer getOfflinePlayer(String name) { return s().getOfflinePlayer(name); }

    public static OfflinePlayer getOfflinePlayerIfCached(String name) { return s().getOfflinePlayerIfCached(name); }

    public static UUID getPlayerUniqueId(String playerName) { return s().getPlayerUniqueId(playerName); }

    public static List<Player> matchPlayer(String name) { return s().matchPlayer(name); }

    public static boolean isTickingWorlds() { return s().isTickingWorlds(); }

    public static org.bukkit.Warning.WarningState getWarningState() { return s().getWarningState(); }

    public static OfflinePlayer[] getOfflinePlayers() { return s().getOfflinePlayers(); }

    public static java.util.Set<OfflinePlayer> getOperators() { return s().getOperators(); }

    public static boolean getOnlineMode() { return s().getOnlineMode(); }

    public static List<World> getWorlds() { return s().getWorlds(); }

    public static World getWorld(String name) { return s().getWorld(name); }

    public static World createWorld(WorldCreator creator) { return s().createWorld(creator); }

    @Deprecated
    public static org.bukkit.generator.ChunkGenerator.ChunkData createChunkData(World world) { return s().createChunkData(world); }

    public static World getWorld(UUID id) { return s().getWorld(id); }

    public static int broadcastMessage(String message) { return s().broadcastMessage(message); }

    public static int broadcast(String message, String permission) { return s().broadcast(message, permission); }

    public static int broadcast(net.kyori.adventure.text.Component message) { return s().broadcast(message); }

    public static int broadcast(net.kyori.adventure.text.Component message, String permission) { return s().broadcast(message, permission); }

    public static ConsoleCommandSender getConsoleSender() { return s().getConsoleSender(); }

    public static boolean dispatchCommand(CommandSender sender, String commandLine) { return s().dispatchCommand(sender, commandLine); }

    public static String getMotd() { return s().getMotd(); }

    public static int getViewDistance() { return s().getViewDistance(); }

    public static io.papermc.paper.datapack.DatapackManager getDatapackManager() { return s().getDatapackManager(); }

    public static int getSimulationDistance() { return s().getSimulationDistance(); }

    public static BukkitScheduler getScheduler() { return s().getScheduler(); }

    public static io.papermc.paper.threadedregions.scheduler.AsyncScheduler getAsyncScheduler() { return s().getAsyncScheduler(); }

    public static io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler getGlobalRegionScheduler() { return s().getGlobalRegionScheduler(); }

    public static io.papermc.paper.threadedregions.scheduler.RegionScheduler getRegionScheduler() { return s().getRegionScheduler(); }

    public static ServicesManager getServicesManager() { return s().getServicesManager(); }

    public static org.bukkit.plugin.messaging.Messenger getMessenger() { return s().getMessenger(); }

    public static org.bukkit.help.HelpMap getHelpMap() { return s().getHelpMap(); }

    public static boolean isPrimaryThread() { return s().isPrimaryThread(); }

    public static org.bukkit.command.CommandMap getCommandMap() { return s().getCommandMap(); }

    public static org.bukkit.command.PluginCommand getPluginCommand(String name) { return s().getPluginCommand(name); }

    public static org.bukkit.block.data.BlockData createBlockData(Material material) { return s().createBlockData(material); }

    public static org.bukkit.block.data.BlockData createBlockData(String data) { return s().createBlockData(data); }

    public static org.bukkit.block.data.BlockData createBlockData(Material material, String data) { return s().createBlockData(material, data); }

    public static org.bukkit.profile.PlayerProfile createPlayerProfile(UUID uniqueId) { return s().createPlayerProfile(uniqueId); }

    public static org.bukkit.profile.PlayerProfile createPlayerProfile(String name) { return s().createPlayerProfile(name); }

    public static org.bukkit.profile.PlayerProfile createPlayerProfile(UUID uniqueId, String name) { return s().createPlayerProfile(uniqueId, name); }

    public static com.destroystokyo.paper.profile.PlayerProfile createProfile(UUID uuid) { return s().createProfile(uuid); }

    public static com.destroystokyo.paper.profile.PlayerProfile createProfile(String name) { return s().createProfile(name); }

    public static com.destroystokyo.paper.profile.PlayerProfile createProfile(UUID uuid, String name) { return s().createProfile(uuid, name); }

    public static com.destroystokyo.paper.profile.PlayerProfile createProfileExact(UUID uuid, String name) { return s().createProfileExact(uuid, name); }

    public static org.bukkit.inventory.Merchant createMerchant(net.kyori.adventure.text.Component title) { return s().createMerchant(title); }

    @Deprecated
    public static org.bukkit.inventory.Merchant createMerchant(String title) { return s().createMerchant(title); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, int size) { return s().createInventory(owner, size); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, int size, String title) { return s().createInventory(owner, size, title); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, org.bukkit.event.inventory.InventoryType type) { return s().createInventory(owner, type); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, org.bukkit.event.inventory.InventoryType type, String title) { return s().createInventory(owner, type, title); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, int size, net.kyori.adventure.text.Component title) { return s().createInventory(owner, size, title); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, org.bukkit.event.inventory.InventoryType type, net.kyori.adventure.text.Component title) { return s().createInventory(owner, type, title); }

    public static org.bukkit.boss.BossBar createBossBar(String title, org.bukkit.boss.BarColor color, org.bukkit.boss.BarStyle style, org.bukkit.boss.BarFlag... flags) { return s().createBossBar(title, color, style, flags); }

    public static org.bukkit.boss.KeyedBossBar createBossBar(NamespacedKey key, String title, org.bukkit.boss.BarColor color, org.bukkit.boss.BarStyle style, org.bukkit.boss.BarFlag... flags) { return s().createBossBar(key, title, color, style, flags); }

    public static void setMotd(String motd) { s().setMotd(motd); }

    public static void motd(net.kyori.adventure.text.Component motd) { s().motd(motd); }

    public static void setMaxPlayers(int maxPlayers) { s().setMaxPlayers(maxPlayers); }

    public static int getPauseWhenEmptyTime() { return s().getPauseWhenEmptyTime(); }

    public static void setPauseWhenEmptyTime(int seconds) { s().setPauseWhenEmptyTime(seconds); }

    public static boolean isOwnedByCurrentRegion(World world, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ) {
        return s().isOwnedByCurrentRegion(world, minChunkX, minChunkZ, maxChunkX, maxChunkZ);
    }

    public static void setWhitelistEnforced(boolean value) { s().setWhitelistEnforced(value); }

    public static org.bukkit.util.CachedServerIcon loadServerIcon(java.io.File file) throws IllegalArgumentException, Exception { return s().loadServerIcon(file); }

    public static org.bukkit.util.CachedServerIcon loadServerIcon(java.awt.image.BufferedImage image) throws IllegalArgumentException, Exception { return s().loadServerIcon(image); }

    public static org.bukkit.util.CachedServerIcon getServerIcon() { return s().getServerIcon(); }

    public static void savePlayers() { s().savePlayers(); }

    public static boolean unloadWorld(String name, boolean save) { return s().unloadWorld(name, save); }

    public static boolean unloadWorld(World world, boolean save) { return s().unloadWorld(world, save); }

    public static WorldBorder createWorldBorder() { return s().createWorldBorder(); }

    public static org.bukkit.block.data.BlockData createBlockData(Material material, java.util.function.Consumer<? super org.bukkit.block.data.BlockData> consumer) { return s().createBlockData(material, consumer); }

    public static java.util.Iterator<org.bukkit.boss.KeyedBossBar> getBossBars() { return s().getBossBars(); }

    public static org.bukkit.boss.KeyedBossBar getBossBar(NamespacedKey key) { return s().getBossBar(key); }

    public static boolean removeBossBar(NamespacedKey key) { return s().removeBossBar(key); }

    public static org.bukkit.scoreboard.ScoreboardManager getScoreboardManager() { return s().getScoreboardManager(); }

    public static org.bukkit.scoreboard.Criteria getScoreboardCriteria(String name) { return s().getScoreboardCriteria(name); }

    // ---- 서버 설정 조회·이름 키 월드·지역 소유(Server 의 같은 메서드)

    public static int getPort() { return s().getPort(); }

    public static String getIp() { return s().getIp(); }

    public static String getWorldType() { return s().getWorldType(); }

    public static boolean getGenerateStructures() { return s().getGenerateStructures(); }

    public static int getMaxWorldSize() { return s().getMaxWorldSize(); }

    public static boolean getAllowEnd() { return s().getAllowEnd(); }

    public static boolean getAllowNether() { return s().getAllowNether(); }

    public static boolean getAllowFlight() { return s().getAllowFlight(); }

    public static boolean isHardcore() { return s().isHardcore(); }

    public static void banIP(String address) { s().banIP(address); }

    public static void banIP(java.net.InetAddress address) { s().banIP(address); }

    public static void unbanIP(String address) { s().unbanIP(address); }

    public static void unbanIP(java.net.InetAddress address) { s().unbanIP(address); }

    @Deprecated(since = "1.20.4")
    public static <T extends BanList<?>> T getBanList(BanList.Type type) { return s().getBanList(type); }

    public static <B extends BanList<E>, E> B getBanList(io.papermc.paper.ban.BanListType<B> type) { return s().getBanList(type); }

    public static java.util.Set<OfflinePlayer> getBannedPlayers() { return s().getBannedPlayers(); }

    public static java.util.Set<String> getIPBans() { return s().getIPBans(); }

    public static java.util.Set<OfflinePlayer> getWhitelistedPlayers() { return s().getWhitelistedPlayers(); }

    public static void reloadWhitelist() { s().reloadWhitelist(); }

    @Deprecated(forRemoval = true, since = "1.20")
    public static org.bukkit.packs.DataPackManager getDataPackManager() { return s().getDataPackManager(); }

    public static org.bukkit.structure.StructureManager getStructureManager() { return s().getStructureManager(); }

    public static org.bukkit.packs.ResourcePack getServerResourcePack() { return s().getServerResourcePack(); }

    public static org.bukkit.command.CommandSender createCommandSender(java.util.function.Consumer<? super net.kyori.adventure.text.Component> feedback) { return s().createCommandSender(feedback); }

    public static void reloadData() { s().reloadData(); }

    public static void reload() { s().reload(); }

    public static void updateResources() { s().updateResources(); }

    public static java.util.Map<String, String[]> getCommandAliases() { return s().getCommandAliases(); }

    public static boolean reloadCommandAliases() { return s().reloadCommandAliases(); }

    public static org.bukkit.loot.LootTable getLootTable(NamespacedKey key) { return s().getLootTable(key); }

    public static org.bukkit.entity.EntityFactory getEntityFactory() { return s().getEntityFactory(); }

    public static java.util.List<org.bukkit.entity.Entity> selectEntities(org.bukkit.command.CommandSender sender, String selector) throws IllegalArgumentException {
        return s().selectEntities(sender, selector);
    }

    public static org.bukkit.potion.PotionBrewer getPotionBrewer() { return s().getPotionBrewer(); }
    public static com.destroystokyo.paper.entity.ai.MobGoals getMobGoals() { return s().getMobGoals(); }

    @Deprecated
    public static boolean shouldSendChatPreviews() { return s().shouldSendChatPreviews(); }

    public static String getUpdateFolder() { return s().getUpdateFolder(); }

    public static java.io.File getUpdateFolderFile() { return s().getUpdateFolderFile(); }

    public static String getShutdownMessage() { return s().getShutdownMessage(); }

    public static net.kyori.adventure.text.Component shutdownMessage() { return s().shutdownMessage(); }

    public static long getConnectionThrottle() { return s().getConnectionThrottle(); }

    public static int getSpawnLimit(org.bukkit.entity.SpawnCategory spawnCategory) { return s().getSpawnLimit(spawnCategory); }

    public static int getTicksPerSpawns(org.bukkit.entity.SpawnCategory spawnCategory) { return s().getTicksPerSpawns(spawnCategory); }

    public static boolean suggestPlayerNamesWhenNullTabCompletions() { return s().suggestPlayerNamesWhenNullTabCompletions(); }

    public static boolean hasWhitelist() { return s().hasWhitelist(); }

    public static void setWhitelist(boolean value) { s().setWhitelist(value); }

    public static boolean isWhitelistEnforced() { return s().isWhitelistEnforced(); }

    public static int getIdleTimeout() { return s().getIdleTimeout(); }

    public static void setIdleTimeout(int threshold) { s().setIdleTimeout(threshold); }

    public static int getSpawnRadius() { return s().getSpawnRadius(); }

    public static void setSpawnRadius(int value) { s().setSpawnRadius(value); }

    public static GameMode getDefaultGameMode() { return s().getDefaultGameMode(); }

    public static void setDefaultGameMode(GameMode mode) { s().setDefaultGameMode(mode); }

    public static boolean isLoggingIPs() { return s().isLoggingIPs(); }

    public static boolean isEnforcingSecureProfiles() { return s().isEnforcingSecureProfiles(); }

    public static boolean isAcceptingTransfers() { return s().isAcceptingTransfers(); }

    public static boolean getHideOnlinePlayers() { return s().getHideOnlinePlayers(); }

    public static int getMaxChainedNeighborUpdates() { return s().getMaxChainedNeighborUpdates(); }

    public static java.io.File getWorldContainer() { return s().getWorldContainer(); }

    public static java.io.File getPluginsFolder() { return s().getPluginsFolder(); }

    public static String getResourcePack() { return s().getResourcePack(); }

    public static String getResourcePackHash() { return s().getResourcePackHash(); }

    public static String getResourcePackPrompt() { return s().getResourcePackPrompt(); }

    public static boolean isResourcePackRequired() { return s().isResourcePackRequired(); }

    public static List<String> getInitialEnabledPacks() { return s().getInitialEnabledPacks(); }

    public static List<String> getInitialDisabledPacks() { return s().getInitialDisabledPacks(); }

    public static boolean isStopping() { return s().isStopping(); }

    public static double[] getTPS() { return s().getTPS(); }

    public static double getAverageTickTime() { return s().getAverageTickTime(); }

    public static long[] getTickTimes() { return s().getTickTimes(); }

    public static ServerTickManager getServerTickManager() { return s().getServerTickManager(); }

    public static net.kyori.adventure.text.Component motd() { return s().motd(); }

    public static String getPermissionMessage() { return s().getPermissionMessage(); }

    public static net.kyori.adventure.text.Component permissionMessage() { return s().permissionMessage(); }

    public static int getMonsterSpawnLimit() { return s().getMonsterSpawnLimit(); }

    public static int getAnimalSpawnLimit() { return s().getAnimalSpawnLimit(); }

    public static int getWaterAnimalSpawnLimit() { return s().getWaterAnimalSpawnLimit(); }

    public static int getWaterAmbientSpawnLimit() { return s().getWaterAmbientSpawnLimit(); }

    public static int getWaterUndergroundCreatureSpawnLimit() { return s().getWaterUndergroundCreatureSpawnLimit(); }

    public static int getAmbientSpawnLimit() { return s().getAmbientSpawnLimit(); }

    public static int getTicksPerAnimalSpawns() { return s().getTicksPerAnimalSpawns(); }

    public static int getTicksPerMonsterSpawns() { return s().getTicksPerMonsterSpawns(); }

    public static int getTicksPerWaterSpawns() { return s().getTicksPerWaterSpawns(); }

    public static int getTicksPerWaterAmbientSpawns() { return s().getTicksPerWaterAmbientSpawns(); }

    public static int getTicksPerWaterUndergroundCreatureSpawns() { return s().getTicksPerWaterUndergroundCreatureSpawns(); }

    public static int getTicksPerAmbientSpawns() { return s().getTicksPerAmbientSpawns(); }

    public static World getWorld(NamespacedKey worldKey) { return s().getWorld(worldKey); }

    public static World getWorld(net.kyori.adventure.key.Key worldKey) { return s().getWorld(worldKey); }

    public static boolean isOwnedByCurrentRegion(Location location) { return s().isOwnedByCurrentRegion(location); }

    public static boolean isOwnedByCurrentRegion(Location location, int squareRadiusChunks) { return s().isOwnedByCurrentRegion(location, squareRadiusChunks); }

    public static boolean isOwnedByCurrentRegion(org.bukkit.block.Block block) { return s().isOwnedByCurrentRegion(block); }

    public static boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ) { return s().isOwnedByCurrentRegion(world, chunkX, chunkZ); }

    public static boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ, int squareRadiusChunks) { return s().isOwnedByCurrentRegion(world, chunkX, chunkZ, squareRadiusChunks); }

    public static boolean isOwnedByCurrentRegion(World world, io.papermc.paper.math.Position position) { return s().isOwnedByCurrentRegion(world, position); }

    public static boolean isOwnedByCurrentRegion(World world, io.papermc.paper.math.Position position, int squareRadiusChunks) { return s().isOwnedByCurrentRegion(world, position, squareRadiusChunks); }

    public static boolean isOwnedByCurrentRegion(org.bukkit.entity.Entity entity) { return s().isOwnedByCurrentRegion(entity); }

    public static boolean isGlobalTickThread() { return s().isGlobalTickThread(); }

    public static Server.Spigot spigot() { return s().spigot(); }

    
    public static ServerLinks getServerLinks() { return s().getServerLinks(); }

    @Nullable
    public static org.bukkit.advancement.Advancement getAdvancement(@NotNull NamespacedKey key) { return s().getAdvancement(key); }

    @NotNull
    public static java.util.Iterator<org.bukkit.advancement.Advancement> advancementIterator() { return s().advancementIterator(); }

    @Deprecated
    @Nullable
    public static org.bukkit.map.MapView getMap(int id) { return s().getMap(id); }

    @NotNull
    public static org.bukkit.map.MapView createMap(@NotNull World world) { return s().createMap(world); }

    @Deprecated
    public static org.bukkit.inventory.ItemStack createExplorerMap(World world, Location location, StructureType structureType) { return s().createExplorerMap(world, location, structureType); }

    @Deprecated
    public static org.bukkit.inventory.ItemStack createExplorerMap(World world, Location location, StructureType structureType, int radius, boolean findUnexplored) {
        return s().createExplorerMap(world, location, structureType, radius, findUnexplored);
    }

    public static org.bukkit.inventory.ItemStack createExplorerMap(World world, Location location, org.bukkit.generator.structure.StructureType structureType,
                                                                   org.bukkit.map.MapCursor.Type mapIcon) {
        return s().createExplorerMap(world, location, structureType, mapIcon);
    }

    public static org.bukkit.inventory.ItemStack createExplorerMap(World world, Location location, org.bukkit.generator.structure.StructureType structureType,
                                                                   org.bukkit.map.MapCursor.Type mapIcon, int radius, boolean findUnexplored) {
        return s().createExplorerMap(world, location, structureType, mapIcon, radius, findUnexplored);
    }

    public static void updateRecipes() { s().updateRecipes(); }

    public static boolean addRecipe(org.bukkit.inventory.Recipe recipe) { return s().addRecipe(recipe); }

    public static boolean addRecipe(org.bukkit.inventory.Recipe recipe, boolean resendRecipes) { return s().addRecipe(recipe, resendRecipes); }

    public static List<org.bukkit.inventory.Recipe> getRecipesFor(org.bukkit.inventory.ItemStack result) { return s().getRecipesFor(result); }

    public static org.bukkit.inventory.Recipe getRecipe(NamespacedKey recipeKey) { return s().getRecipe(recipeKey); }

    public static org.bukkit.inventory.Recipe getCraftingRecipe(org.bukkit.inventory.ItemStack[] craftingMatrix, World world) { return s().getCraftingRecipe(craftingMatrix, world); }

    public static org.bukkit.inventory.ItemStack craftItem(org.bukkit.inventory.ItemStack[] craftingMatrix, World world, org.bukkit.entity.Player player) { return s().craftItem(craftingMatrix, world, player); }

    public static org.bukkit.inventory.ItemStack craftItem(org.bukkit.inventory.ItemStack[] craftingMatrix, World world) { return s().craftItem(craftingMatrix, world); }

    public static org.bukkit.inventory.ItemCraftResult craftItemResult(org.bukkit.inventory.ItemStack[] craftingMatrix, World world, org.bukkit.entity.Player player) { return s().craftItemResult(craftingMatrix, world, player); }

    public static org.bukkit.inventory.ItemCraftResult craftItemResult(org.bukkit.inventory.ItemStack[] craftingMatrix, World world) { return s().craftItemResult(craftingMatrix, world); }

    public static java.util.Iterator<org.bukkit.inventory.Recipe> recipeIterator() { return s().recipeIterator(); }

    public static void clearRecipes() { s().clearRecipes(); }

    public static void resetRecipes() { s().resetRecipes(); }

    public static boolean removeRecipe(NamespacedKey key) { return s().removeRecipe(key); }

    public static boolean removeRecipe(NamespacedKey key, boolean resendRecipes) { return s().removeRecipe(key, resendRecipes); }

    /**
     * Creates an empty merchant.
     *
     * @return a new merchant
     */
    @NotNull
    public static Merchant createMerchant() {
        return server.createMerchant();
    }

    /**
     * Restarts the server. If the server administrator has not configured restarting, the server will stop.
     */
    public static void restart() {
        server.restart();
    }

    // api-copy:begin m18
    /**
     * Retrieves the server configuration.
     *
     * @return the instance of ServerConfiguration containing the server's configuration details
     */
    public static @NotNull ServerConfiguration getServerConfig() {
        return server.getServerConfig();
    }
    // api-copy:end m18

    // api-copy:begin m19
    
    /**
     * Gets whether the default gamemode is being enforced.
     *
     * @return {@code true} if the default gamemode is being forced, {@code false} otherwise
     */
    public static boolean forcesDefaultGameMode() {
        return server.forcesDefaultGameMode();
    }
    // api-copy:end m19
}
