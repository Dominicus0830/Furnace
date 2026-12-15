// Paper 부트스트랩 단계 자리: paper-plugin.yml 의 loader(클래스패스 꾸미기)와 bootstrapper(서버가 켜지기 전 한 번 + 플러그인 만들기).
// Paper: PaperPluginProviderFactory.build(loader) → BootstrapProviderStorage(ModernPluginLoadingStrategy 순서로 bootstrap) → PaperServerPluginProvider.createInstance(createPlugin).
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.bootstrap.PluginProviderContext;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.ClassPathLibrary;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.domi.furnace.api.plugin.PluginFormat;
import org.domi.furnace.compat.i18n.CompatLang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PluginBootstraps {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");

    /** paper-plugin.yml 에서 읽은, 이 단계가 쓰는 항목. {@code bootstrapDeps} 는 이름 → [load(BEFORE|AFTER|OMIT), required]. */
    public record Extras(String bootstrapper, String loader, Map<String, Dep> bootstrapDeps) {
        public boolean any() { return bootstrapper != null || loader != null; }
    }

    public record Dep(String load, boolean required) {}

    /** 이름 → 부트스트래퍼 인스턴스(createPlugin 이 쓴다). */
    private final Map<String, PluginBootstrap> instances = new HashMap<>();
    private final Map<String, BootstrapContextImpl> contexts = new HashMap<>();

    /** Paper loader 가 불리는 동안만 서 있다 — MavenLibraryResolver 가 서버의 라이브러리 받기 길을 찾는 곳. */
    private static final ThreadLocal<Run> RUN = new ThreadLocal<>();

    private record Run(String plugin, PluginFormat.LibraryHost host) {}

    /** 이 단계가 없는 플러그인에는 아무것도 하지 않는다. */
    public static Extras extrasOf(Map<String, Object> paper) {
        String boot = text(paper.get("bootstrapper")), loader = text(paper.get("loader"));
        Map<String, Dep> deps = new LinkedHashMap<>();
        if (paper.get("dependencies") instanceof Map<?, ?> dm && dm.get("bootstrap") instanceof Map<?, ?> b) {
            for (Map.Entry<?, ?> e : b.entrySet()) {
                String load = "OMIT";
                boolean required = true;
                if (e.getValue() instanceof Map<?, ?> cfg) {
                    if (cfg.get("load") != null) load = String.valueOf(cfg.get("load")).toUpperCase(Locale.ROOT);
                    if (cfg.get("required") != null) required = Boolean.parseBoolean(String.valueOf(cfg.get("required")));
                }
                deps.put(String.valueOf(e.getKey()), new Dep(load, required));
            }
        }
        return new Extras(boot, loader, deps);
    }

    private static String text(Object o) { return o == null ? null : String.valueOf(o); }

    // ------------------------------------------------------------------ loader

    /** Paper PaperPluginProviderFactory.build: 플러그인 jar 만 보이는 임시 로더에서 loader 클래스를 만들어 클래스패스를 꾸민다. */
    public List<Path> loaderLibraries(PluginMeta meta, Extras extras, Path jar, PluginFormat.LibraryHost host, Path pluginsDir) throws Exception {
        if (extras == null || extras.loader() == null) return List.of();
        List<ClassPathLibrary> libraries = new ArrayList<>();
        BuilderImpl builder = new BuilderImpl(provider(meta, pluginsDir, jar, meta.getLoggerPrefix() == null ? meta.getName() : meta.getLoggerPrefix()), libraries);
        try (URLClassLoader cl = new URLClassLoader(new URL[]{jar.toUri().toURL()}, PluginBootstraps.class.getClassLoader())) {
            PluginLoader loader = instantiate(extras.loader(), PluginLoader.class, cl);
            RUN.set(new Run(meta.getName(), host));
            try {
                loader.classloader(builder);
            } finally {
                RUN.remove();
            }
        }
        List<Path> out = new ArrayList<>();
        for (ClassPathLibrary lib : libraries) lib.register(out::add);
        return out;
    }

    /** MavenLibraryResolver 가 부른다: 좌표를 서버 해석기로 푼다. loader 밖에서 부르면 IllegalStateException. */
    public static List<Path> resolveLibraries(List<String> coordinates, List<String> repositories) throws Exception {
        Run run = RUN.get();
        if (run == null) throw new IllegalStateException("MavenLibraryResolver can only resolve while a plugin loader runs");
        for (String repo : repositories) {
            if (!repo.contains("repo.maven.apache.org") && !repo.contains("repo1.maven.org")) LOG.warn(CompatLang.t("compat.paper-loader-repo-ignored", run.plugin(), repo));
        }
        return run.host().resolve(run.plugin(), coordinates);
    }

    // ------------------------------------------------------------------ bootstrapper

    /** 부트스트래퍼가 있는 플러그인 하나. */
    public record Entry(PluginMeta meta, Extras extras, Path jar, java.util.logging.Logger logger, ClassLoader loader) {}

    /**
     * Paper BootstrapProviderStorage: 부트스트랩 의존 순서(BEFORE=그쪽이 먼저, AFTER=그쪽이 나중)로 {@code bootstrap(context)} 를 한 번씩 부른다.
     * 필수 의존이 없으면(부트스트래퍼가 있는 플러그인만 의존이 될 수 있다) 또는 던지면 그 플러그인은 올리지 않는다. 순서에 고리가 있으면 Paper 는 고르지
     * 못하는 쪽을 빼지만 Furnace 는 경고하고 읽은 순서대로 돈다(플러그인이 빠지지 않는 쪽).
     *
     * @return 올리지 않을 플러그인 이름
     */
    public Set<String> bootstrap(List<Entry> entries, Path pluginsDir) {
        Set<String> failed = new LinkedHashSet<>();
        Map<String, Entry> byName = new LinkedHashMap<>();
        for (Entry e : entries) if (e.extras() != null && e.extras().bootstrapper() != null) byName.put(e.meta().getName(), e);
        for (Entry e : byName.values()) {
            List<String> missing = new ArrayList<>();
            for (Map.Entry<String, Dep> d : e.extras().bootstrapDeps().entrySet()) {
                if (d.getValue().required() && !byName.containsKey(d.getKey())) missing.add(d.getKey());
            }
            if (!missing.isEmpty()) {
                LOG.error(CompatLang.t("compat.paper-bootstrap-missing-dependency", e.meta().getName(), missing));
                failed.add(e.meta().getName());
            }
        }
        for (Entry e : order(byName, failed)) {
            String name = e.meta().getName();
            BootstrapContextImpl ctx = new BootstrapContextImpl(e.meta(), pluginsDir.resolve(name), ComponentLogger.logger(e.logger().getName()), e.jar());
            try {
                PluginBootstrap boot = instantiate(e.extras().bootstrapper(), PluginBootstrap.class, e.loader());
                boot.bootstrap(ctx);
                ctx.lock();
                instances.put(name, boot);
                contexts.put(name, ctx);
            } catch (Throwable t) {
                // Paper: "Failed to run bootstrapper for <jar>. This plugin will not be loaded." — 걸린 처리기는 주인이 사라지니 거둔다
                LOG.error("Failed to run bootstrapper for {}. This plugin will not be loaded.", e.jar(), t);
                LifecycleRunner.unregisterAllEventHandlersFor(name);
                failed.add(name);
            }
        }
        return failed;
    }

    /** 순서(위상 정렬, 안정). 고리가 있으면 남은 것을 읽은 순서로 이어 붙인다. */
    private static List<Entry> order(Map<String, Entry> byName, Set<String> failed) {
        Map<String, Set<String>> before = new LinkedHashMap<>();   // 이름 → 그보다 먼저 돌아야 하는 이름들
        for (String n : byName.keySet()) before.put(n, new LinkedHashSet<>());
        for (Entry e : byName.values()) {
            for (Map.Entry<String, Dep> d : e.extras().bootstrapDeps().entrySet()) {
                if (!byName.containsKey(d.getKey())) continue;
                if (d.getValue().load().equals("BEFORE")) before.get(e.meta().getName()).add(d.getKey());
                else if (d.getValue().load().equals("AFTER")) before.get(d.getKey()).add(e.meta().getName());
            }
        }
        List<Entry> out = new ArrayList<>();
        Set<String> done = new LinkedHashSet<>();
        ArrayDeque<String> pending = new ArrayDeque<>(byName.keySet());
        boolean progress = true;
        while (!pending.isEmpty() && progress) {
            progress = false;
            for (String n : new ArrayList<>(pending)) {
                if (done.containsAll(before.get(n))) {
                    done.add(n);
                    pending.remove(n);
                    if (!failed.contains(n)) out.add(byName.get(n));
                    progress = true;
                }
            }
        }
        if (!pending.isEmpty()) {
            LOG.warn(CompatLang.t("compat.paper-bootstrap-cycle", pending));
            for (String n : pending) if (!failed.contains(n)) out.add(byName.get(n));
        }
        return out;
    }

    /** 이 플러그인의 부트스트래퍼(없으면 null). */
    public PluginBootstrap bootstrapOf(String pluginName) { return instances.get(pluginName); }

    /** createPlugin 에 건넬 문맥(Paper PluginProviderContextImpl 자리). */
    public PluginProviderContext providerContext(PluginMeta meta, Path pluginsDir, Path jar, java.util.logging.Logger logger) {
        return provider(meta, pluginsDir, jar, logger.getName());
    }

    /** 부트스트랩이 끝난 문맥들(처리기 주인) 전체 수. 시험·진단용. */
    public int contextCount() { return contexts.size(); }

    private static PluginProviderContext provider(PluginMeta meta, Path pluginsDir, Path jar, String loggerName) {
        return new ProviderContextImpl(meta, pluginsDir.resolve(meta.getName()), ComponentLogger.logger(loggerName), jar);
    }

    @SuppressWarnings("unchecked")
    private static <T> T instantiate(String className, Class<T> type, ClassLoader cl) throws ReflectiveOperationException {
        Class<?> c = Class.forName(className, true, cl);
        if (!type.isAssignableFrom(c)) throw new ClassCastException(className + " does not implement " + type.getName());
        java.lang.reflect.Constructor<?> ctor = c.getDeclaredConstructor();
        ctor.setAccessible(true);
        return (T) ctor.newInstance();
    }

    // ------------------------------------------------------------------ 문맥

    private record ProviderContextImpl(PluginMeta meta, Path dataDir, ComponentLogger logger, Path source) implements PluginProviderContext {
        @Override public PluginMeta getConfiguration() { return meta; }
        @Override public Path getDataDirectory() { return dataDir; }
        @Override public ComponentLogger getLogger() { return logger; }
        @Override public Path getPluginSource() { return source; }
    }

    private record BuilderImpl(PluginProviderContext context, List<ClassPathLibrary> libraries) implements PluginClasspathBuilder {
        @Override
        public PluginClasspathBuilder addLibrary(ClassPathLibrary lib) {
            libraries.add(lib);
            return this;
        }

        @Override public PluginProviderContext getContext() { return context; }
    }

    /** Paper PluginBootstrapContextImpl: 부트스트랩이 끝나면(예외 없이) 처리기 등록을 닫는다. */
    private static final class BootstrapContextImpl implements BootstrapContext {
        private final PluginMeta meta;
        private final Path dataDir, source;
        private final ComponentLogger logger;
        private boolean open = true;
        private final PluginLifecycleManager<BootstrapContext> manager = new PluginLifecycleManager<>(this, () -> open);

        BootstrapContextImpl(PluginMeta meta, Path dataDir, ComponentLogger logger, Path source) {
            this.meta = meta;
            this.dataDir = dataDir;
            this.logger = logger;
            this.source = source;
        }

        void lock() { open = false; }

        @Override public PluginMeta getConfiguration() { return meta; }
        @Override public PluginMeta getPluginMeta() { return meta; }
        @Override public Path getDataDirectory() { return dataDir; }
        @Override public ComponentLogger getLogger() { return logger; }
        @Override public Path getPluginSource() { return source; }
        @Override public LifecycleEventManager<BootstrapContext> getLifecycleManager() { return manager; }

        @Override public String toString() { return "PluginBootstrapContextImpl{" + meta.getName() + "}"; }
    }
}
