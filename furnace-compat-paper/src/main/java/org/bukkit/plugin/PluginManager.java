package org.bukkit.plugin;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.List;
import java.util.Set;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.Permission;

/** 플러그인 관리·이벤트·권한(Bukkit PluginManager + Paper 가 더한 addPermissions·clearPermissions). 구현은 {@link SimplePluginManager}. */
public interface PluginManager {

    Plugin getPlugin(String name);

    Plugin[] getPlugins();

    /** Bukkit 플러그인뿐 아니라 Furnace 플러그인도 이름으로 켜짐 여부를 본다. */
    boolean isPluginEnabled(String name);

    boolean isPluginEnabled(Plugin plugin);

    Plugin loadPlugin(File file) throws InvalidPluginException, InvalidDescriptionException, UnknownDependencyException;

    Plugin[] loadPlugins(File directory);



    void disablePlugins();

    void clearPlugins();

    void callEvent(Event event) throws IllegalStateException;

    void registerEvents(Listener listener, Plugin plugin);

    void registerEvent(Class<? extends Event> event, Listener listener, EventPriority priority, EventExecutor executor, Plugin plugin);

    void registerEvent(Class<? extends Event> event, Listener listener, EventPriority priority, EventExecutor executor, Plugin plugin,
                       boolean ignoreCancelled);

    void enablePlugin(Plugin plugin);

    void disablePlugin(Plugin plugin);

    // ------------------------------------------------------------------ 권한

    Permission getPermission(String name);

    void addPermission(Permission perm);

    void removePermission(Permission perm);

    void removePermission(String name);

    Set<Permission> getDefaultPermissions(boolean op);

    void recalculatePermissionDefaults(Permission perm);

    void subscribeToPermission(String permission, Permissible permissible);

    void unsubscribeFromPermission(String permission, Permissible permissible);

    Set<Permissible> getPermissionSubscriptions(String permission);

    void subscribeToDefaultPerms(boolean op, Permissible permissible);

    void unsubscribeFromDefaultPerms(boolean op, Permissible permissible);

    Set<Permissible> getDefaultPermSubscriptions(boolean op);

    Set<Permission> getPermissions();

    /** Paper: 여러 권한을 한 번에 올린다. */
    void addPermissions(List<Permission> perm);

    /** Paper: 모든 권한을 지운다. */
    void clearPermissions();

    boolean useTimings();

    /** Paper: plugin 이 depend 에 바로나 건너서 기대는가. */
    boolean isTransitiveDependency(io.papermc.paper.plugin.configuration.PluginMeta plugin, io.papermc.paper.plugin.configuration.PluginMeta depend);

    /** 권한 관리를 다른 구현에 넘긴다. */
    @Deprecated
    void overridePermissionManager(Plugin plugin, io.papermc.paper.plugin.PermissionManager permissionManager);

    @Deprecated
    void registerInterface(Class<? extends PluginLoader> loader) throws IllegalArgumentException;
}
