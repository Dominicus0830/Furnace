package org.bukkit;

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

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, int size) { return s().createInventory(owner, size); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, int size, String title) { return s().createInventory(owner, size, title); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, org.bukkit.event.inventory.InventoryType type) { return s().createInventory(owner, type); }

    public static org.bukkit.inventory.Inventory createInventory(org.bukkit.inventory.InventoryHolder owner, org.bukkit.event.inventory.InventoryType type, String title) { return s().createInventory(owner, type, title); }

    public static org.bukkit.boss.BossBar createBossBar(String title, org.bukkit.boss.BarColor color, org.bukkit.boss.BarStyle style, org.bukkit.boss.BarFlag... flags) { return s().createBossBar(title, color, style, flags); }

    public static org.bukkit.scoreboard.ScoreboardManager getScoreboardManager() { return s().getScoreboardManager(); }

    public static org.bukkit.scoreboard.Criteria getScoreboardCriteria(String name) { return s().getScoreboardCriteria(name); }
}
