package io.papermc.paper.plugin.manager;

import java.io.File;
import java.util.List;
import java.util.Set;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.InvalidDescriptionException;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginLoader;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.UnknownDependencyException;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Paper {@code PaperPluginManagerImpl}: {@code getInstance()} 로 꺼내 쓰는 플러그인 관리자. Furnace 는 플러그인을 서버의 관리자 하나에서
 * 읽으므로, 모든 일을 {@code Bukkit.getPluginManager()} 에 넘긴다(같은 목록·같은 권한·같은 이벤트).
 */
public class PaperPluginManagerImpl implements PluginManager {

    private static final PaperPluginManagerImpl INSTANCE = new PaperPluginManagerImpl();

    private PaperPluginManagerImpl() {}

    public static PaperPluginManagerImpl getInstance() { return INSTANCE; }

    private static PluginManager server() { return org.bukkit.Bukkit.getPluginManager(); }

    @Override
    public Plugin getPlugin(String name) { return server().getPlugin(name); }

    /** Paper DependencyContext: 그 이름(또는 provides 이름)의 플러그인이 올라와 있는가. */
    public boolean hasDependency(String pluginIdentifier) { return getPlugin(pluginIdentifier) != null; }

    /** Paper: 플러그인 의존 그래프(플러그인 → 의존·선택 의존·내놓은 이름). */
    public com.google.common.graph.MutableGraph<String> getInstanceManagerGraph() { return org.domi.furnace.compat.paper.PluginDependencies.graph(); }

    @Override
    public Plugin[] getPlugins() { return server().getPlugins(); }

    @Override
    public boolean isPluginEnabled(String name) { return server().isPluginEnabled(name); }

    @Override
    public boolean isPluginEnabled(Plugin plugin) { return server().isPluginEnabled(plugin); }

    @Override
    public Plugin loadPlugin(File file) throws InvalidPluginException, InvalidDescriptionException, UnknownDependencyException { return server().loadPlugin(file); }

    @Override
    public Plugin[] loadPlugins(File directory) { return server().loadPlugins(directory); }

    @Override
    public void disablePlugins() { server().disablePlugins(); }

    @Override
    public void clearPlugins() { server().clearPlugins(); }

    @Override
    public void callEvent(Event event) throws IllegalStateException { server().callEvent(event); }

    @Override
    public void registerEvents(Listener listener, Plugin plugin) { server().registerEvents(listener, plugin); }

    @Override
    public void registerEvent(Class<? extends Event> event, Listener listener, EventPriority priority, EventExecutor executor, Plugin plugin) { server().registerEvent(event, listener, priority, executor, plugin); }

    @Override
    public void registerEvent(Class<? extends Event> event, Listener listener, EventPriority priority, EventExecutor executor, Plugin plugin, boolean ignoreCancelled) { server().registerEvent(event, listener, priority, executor, plugin, ignoreCancelled); }

    @Override
    public void enablePlugin(Plugin plugin) { server().enablePlugin(plugin); }

    @Override
    public void disablePlugin(Plugin plugin) { server().disablePlugin(plugin); }

    @Override
    public Permission getPermission(String name) { return server().getPermission(name); }

    @Override
    public void addPermission(Permission perm) { server().addPermission(perm); }

    @Override
    public void removePermission(Permission perm) { server().removePermission(perm); }

    @Override
    public void removePermission(String name) { server().removePermission(name); }

    @Override
    public Set<Permission> getDefaultPermissions(boolean op) { return server().getDefaultPermissions(op); }

    @Override
    public void recalculatePermissionDefaults(Permission perm) { server().recalculatePermissionDefaults(perm); }

    @Override
    public void subscribeToPermission(String permission, Permissible permissible) { server().subscribeToPermission(permission, permissible); }

    @Override
    public void unsubscribeFromPermission(String permission, Permissible permissible) { server().unsubscribeFromPermission(permission, permissible); }

    @Override
    public Set<Permissible> getPermissionSubscriptions(String permission) { return server().getPermissionSubscriptions(permission); }

    @Override
    public void subscribeToDefaultPerms(boolean op, Permissible permissible) { server().subscribeToDefaultPerms(op, permissible); }

    @Override
    public void unsubscribeFromDefaultPerms(boolean op, Permissible permissible) { server().unsubscribeFromDefaultPerms(op, permissible); }

    @Override
    public Set<Permissible> getDefaultPermSubscriptions(boolean op) { return server().getDefaultPermSubscriptions(op); }

    @Override
    public Set<Permission> getPermissions() { return server().getPermissions(); }

    @Override
    public void addPermissions(List<Permission> perm) { server().addPermissions(perm); }

    @Override
    public void clearPermissions() { server().clearPermissions(); }

    @Override
    public boolean useTimings() { return server().useTimings(); }

    @Override
    public boolean isTransitiveDependency(io.papermc.paper.plugin.configuration.PluginMeta plugin, io.papermc.paper.plugin.configuration.PluginMeta depend) { return server().isTransitiveDependency(plugin, depend); }

    @Override
    public void overridePermissionManager(Plugin plugin, io.papermc.paper.plugin.PermissionManager permissionManager) { server().overridePermissionManager(plugin, permissionManager); }

    @Override
    public void registerInterface(Class<? extends PluginLoader> loader) throws IllegalArgumentException { server().registerInterface(loader); }
}
