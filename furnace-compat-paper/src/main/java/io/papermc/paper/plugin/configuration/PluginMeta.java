package io.papermc.paper.plugin.configuration;

import java.util.List;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginLoadOrder;

/** Paper 1.21.1 PluginMeta: 플러그인 설명(plugin.yml 의 PluginDescriptionFile 이 구현한다). */
public interface PluginMeta {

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
}
