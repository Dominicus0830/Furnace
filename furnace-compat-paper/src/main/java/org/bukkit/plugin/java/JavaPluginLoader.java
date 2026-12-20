package org.bukkit.plugin.java;

import com.google.common.base.Preconditions;
import java.io.File;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.bukkit.Server;
import org.bukkit.event.Event;
import org.bukkit.event.Listener;
import org.bukkit.plugin.InvalidDescriptionException;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginLoader;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.UnknownDependencyException;

/** Bukkit 의 jar 플러그인 로더. Furnace 에서는 플러그인 관리자에 맡기는 위임 로더다(Paper 도 같은 방향으로 옮기는 중). */
@Deprecated(forRemoval = true)
@SuppressWarnings({"deprecation", "removal"})
public final class JavaPluginLoader implements PluginLoader {
    final Server server;
    private final PluginLoader delegate = new io.papermc.paper.plugin.manager.DummyBukkitPluginLoader();

    /** This class was not meant to be constructed explicitly. */
    @Deprecated
    public JavaPluginLoader(Server instance) {
        Preconditions.checkArgument(instance != null, "Server cannot be null");
        server = instance;
    }

    @Override
    public Plugin loadPlugin(File file) throws InvalidPluginException, UnknownDependencyException { return delegate.loadPlugin(file); }

    @Override
    public PluginDescriptionFile getPluginDescription(File file) throws InvalidDescriptionException { return delegate.getPluginDescription(file); }

    @Override
    public Pattern[] getPluginFileFilters() { return delegate.getPluginFileFilters(); }

    @Override
    public Map<Class<? extends Event>, Set<RegisteredListener>> createRegisteredListeners(Listener listener, Plugin plugin) {
        return delegate.createRegisteredListeners(listener, plugin);
    }

    @Override
    public void enablePlugin(Plugin plugin) { delegate.enablePlugin(plugin); }

    @Override
    public void disablePlugin(Plugin plugin) { delegate.disablePlugin(plugin); }
}
