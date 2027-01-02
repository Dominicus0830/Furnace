package io.papermc.paper.plugin.configuration;

import java.util.Locale; // api-copy:import
import net.kyori.adventure.key.KeyPattern; // api-copy:import
import net.kyori.adventure.key.Namespaced; // api-copy:import
import org.bukkit.plugin.java.JavaPlugin; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jspecify.annotations.NullMarked; // api-copy:import
import org.jspecify.annotations.Nullable; // api-copy:import
import java.util.List;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginLoadOrder;

/** Paper 1.21.1 PluginMeta: 플러그인 설명(plugin.yml 의 PluginDescriptionFile 이 구현한다). */
public interface PluginMeta extends Namespaced {

    String getName();

    /** Paper: "이름 v판". */
    default String getDisplayName() { return getName() + " v" + getVersion(); }

    String getMainClass();

    PluginLoadOrder getLoadOrder();

    String getVersion();

    String getLoggerPrefix();

    List<String> getPluginDependencies();

    List<String> getPluginSoftDependencies();

    List<String> getLoadBeforePlugins();

    List<String> getProvidedPlugins();

    List<String> getAuthors();

    List<String> getContributors();

    String getDescription();

    String getWebsite();

    List<Permission> getPermissions();

    PermissionDefault getPermissionDefault();

    String getAPIVersion();

    // api-copy:begin m13
    @KeyPattern.Namespace
    @SuppressWarnings("PatternValidation")
    @Override
    default String namespace() {
        return this.getName().toLowerCase(Locale.ROOT);
    }
    // api-copy:end m13
}
