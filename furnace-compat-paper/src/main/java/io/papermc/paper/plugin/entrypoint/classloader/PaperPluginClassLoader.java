package io.papermc.paper.plugin.entrypoint.classloader;

import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PaperClassLoaderStorage;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import java.io.IOException;
import java.net.MalformedURLException;
import org.bukkit.plugin.java.JavaPlugin;
import org.domi.furnace.api.plugin.PluginJarLoader;
import org.domi.furnace.compat.paper.ForeignLoaders;
import org.domi.furnace.compat.paper.PluginDependencies;

/**
 * paper-plugin.yml 플러그인의 클래스로더. 묶음은 Paper 처럼 {@code has-open-classloader} 면 전역, 아니면 의존하는 플러그인만이다.
 * 다만 클래스를 찾는 것 자체는 서버 몸통({@link PluginJarLoader})이 하므로, Paper 와 달리 의존을 적지 않은 플러그인의 클래스도 보인다.
 */
public class PaperPluginClassLoader extends PluginJarLoader implements ConfiguredPluginClassLoader {

    static {
        ClassLoader.registerAsParallelCapable();
    }

    protected final PluginMeta configuration;
    /**
     * Paper 의 라이브러리 로더 칸. 라이브러리를 실행 중에 붙이는 도구(libby 의 PaperLibraryManager)가 리플렉션으로 꺼내 주소를 더한다.
     * Furnace 는 라이브러리를 플러그인 로더 자신에게 붙이므로 자기 자신을 둔다.
     */
    private final java.net.URLClassLoader libraryLoader = this;
    private JavaPlugin loadedJavaPlugin;
    private final PluginClassLoaderGroup group;

    /** 호환 계층 전용. */
    public PaperPluginClassLoader(Spec spec, PluginMeta configuration, boolean openClassloader) throws MalformedURLException {
        super(spec);
        this.configuration = configuration;
        this.group = openClassloader ? PaperClassLoaderStorage.instance().registerOpenGroup(this)
                : PaperClassLoaderStorage.instance().registerAccessBackedGroup(this,
                        other -> PluginDependencies.dependsOn(configuration, other.getConfiguration()));
    }

    @Override
    public Class<?> loadClass(String name, boolean resolve, boolean checkGlobal, boolean checkLibraries) throws ClassNotFoundException {
        if (checkGlobal) return loadClass(name, resolve);
        // Paper: 라이브러리 로더(서버가 부모)가 늘 있어 checkLibraries 면 서버의 클래스도 나온다
        Class<?> c = findForOthers(name, checkLibraries, checkLibraries);
        if (c == null) throw new ClassNotFoundException(name);
        return c;
    }

    @Override
    protected Class<?> findElsewhere(String name) { return ForeignLoaders.find(name); }

    @Override
    public PluginMeta getConfiguration() { return configuration; }

    @Override
    public void init(JavaPlugin plugin) { loadedJavaPlugin = plugin; }

    @Override
    public JavaPlugin getPlugin() { return loadedJavaPlugin; }

    @Override
    public PluginClassLoaderGroup getGroup() { return group; }

    @Override
    public void detached() { PaperClassLoaderStorage.instance().unregisterClassloader(this); }

    @Override
    public void close() throws IOException {
        detached();
        super.close();
    }

    @Override
    public String toString() { return "PaperPluginClassLoader{loadedJavaPlugin=" + loadedJavaPlugin + "}"; }
}
