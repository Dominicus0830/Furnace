package org.bukkit.plugin.java;

import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.plugin.PluginDescriptionFile;
import org.domi.furnace.compat.lifecycle.PluginBootstraps;

/** plugin.yml libraries 를 서버 해석기로 받아 그것만 담은 로더를 만든다(Paper 는 Maven Resolver). */
public class LibraryLoader {
    private final Logger logger;

    public LibraryLoader(Logger logger) { this.logger = logger; }

    public ClassLoader createLoader(PluginDescriptionFile desc) {
        if (desc.getLibraries().isEmpty()) return null;
        logger.info("[" + desc.getName() + "] Loading " + desc.getLibraries().size() + " libraries... please wait");
        try {
            List<Path> jars = PluginBootstraps.resolveLibraries(desc.getLibraries(), List.of());
            URL[] urls = new URL[jars.size()];
            for (int i = 0; i < urls.length; i++) urls[i] = jars.get(i).toUri().toURL();
            return new URLClassLoader(urls, getClass().getClassLoader());
        } catch (MalformedURLException e) {
            throw new AssertionError(e);
        } catch (Exception e) {
            throw new RuntimeException("Error resolving libraries", e);
        }
    }
}
