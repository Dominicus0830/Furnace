// 플러그인 불러오기·켜기·끄기. jar 찾기·순서·부트스트랩은 PluginBootstrapper 가 먼저 하고(레지스트리·데이터 팩 전),
// 여기서는 그 결과로 메인 클래스를 만들어 onLoad·onEnable·onDisable 을 부른다.
// 켜는 순서는 depend·softdepend·loadbefore 로 정하고(Bukkit 과 같은 규칙), 끄는 순서는 그 반대다.
package org.domi.furnace.server.plugin;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Filter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.event.server.PluginDisableEvent;
import org.domi.furnace.api.event.server.PluginEnableEvent;
import org.domi.furnace.api.permission.Permission;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.plugin.PluginContext;
import org.domi.furnace.api.plugin.PluginDescription;
import org.domi.furnace.api.plugin.PluginJarLoader;
import org.domi.furnace.api.plugin.PluginManager;
import org.domi.furnace.api.profiler.PluginProfiler;
import org.domi.furnace.api.profiler.Timing;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PluginManagerImpl implements PluginManager {

    private static final Logger log = LoggerFactory.getLogger("Furnace");
    /** Paper/Bukkit 플러그인 폴더(plugins 아래). */
    public static final String BUKKIT_FOLDER = PluginBootstrapper.BUKKIT_FOLDER;

    private final PluginHost host;
    private volatile Path dir;
    /** 켜는 순서대로. */
    private final List<Loaded> plugins = new CopyOnWriteArrayList<>();
    /** 이 관리자가 이어받은 부트스트랩 결과(loadAll 전에는 null). */
    private volatile PluginBootstrapper boot;

    private volatile PluginSettings settings = PluginSettings.DEFAULT;
    /** 불러오기·켜기에서 실패한 플러그인 이름(plugins.fail-fast 가 켜져 있으면 시작을 멈추는 근거). */
    private final List<String> failures = new CopyOnWriteArrayList<>();

    public void settings(PluginSettings s) {
        this.settings = s;
        host.asyncPool().useVirtualThreads(s.asyncVirtual());
    }

    public PluginSettings settings() { return settings; }

    /** plugins.fail-fast=true 이고 실패가 있었으면 던진다 — 서버 시작이 멈춘다. */
    private void failFastCheck(String stage) {
        if (settings.failFast() && !failures.isEmpty()) {
            throw new IllegalStateException(Lang.t("plugin.fail-fast", Lang.t(stage), failures));
        }
    }

    record Loaded(FurnacePlugin plugin, PluginDescription description, Path file, PluginJarLoader loader) {}

    PluginManagerImpl(PluginHost host, Path dir) {
        this.host = host;
        this.dir = dir;
    }

    /** 플러그인 폴더를 바꾼다(시험 하니스가 임시 폴더를 쓸 때 — 부트스트랩에 준 경로와 맞춘다). 불러오기 전에만 부른다. */
    public void directory(Path dir) { this.dir = dir; }

    /** 플러그인 jar 폴더(Paper DedicatedServer.getPluginsFolder). */
    public Path directory() { return dir; }

    // ------------------------------------------------------------------ 불러오기

    /** 부트스트랩부터 onLoad 까지 한 번에(서버가 부트스트랩을 따로 돌리지 않았을 때 — 시험 등). */
    public void loadAll() { loadAll(PluginBootstrapper.bootstrap(dir, settings)); }

    /** 부트스트랩을 마친 플러그인을 의존 순서대로 만들고 onLoad 까지 부른다. 실패한 플러그인은 로그를 남기고 건너뛴다. */
    /** 플러그인이 등록한 게임 레지스트리 항목(바이옴·차원 타입). 부트스트랩 전이면 null. */
    public GameRegistryStore gameRegistries() {
        PluginBootstrapper b = boot;
        return b == null ? null : b.gameRegistries();
    }

    /** 호환 어댑터가 모은 "서버에 없는 것" 표(T-233). 부트스트랩 전이거나 어댑터가 없으면 빈 목록. */
    public List<org.domi.furnace.api.plugin.CompatGap> compatGaps() {
        PluginBootstrapper b = boot;
        return b == null ? List.of() : b.compatGaps();
    }

    /** 플러그인 월드젠 훅 저장소(W3). 부트스트랩 전이면 null. */
    public GenerationHookStore generationHooks() {
        PluginBootstrapper b = boot;
        return b == null ? null : b.generationHooks();
    }

    /** 플러그인 저장 백엔드(부트스트랩이 없으면 null). */
    public StorageStore storage() {
        PluginBootstrapper b = boot;
        return b == null ? null : b.storage();
    }

    /** 다른 서버 소프트웨어 형식(Bukkit 등) 플러그인을 한 번이라도 올렸는가 — world.tick-when-empty=auto 가 Paper 쪽으로 간다. */
    private volatile boolean foreignLoaded;

    public boolean foreignPluginsLoaded() { return foreignLoaded; }

    public void loadAll(PluginBootstrapper boot) {
        this.boot = boot;
        failures.addAll(boot.failures());   // 찾기·순서·api-version·부트스트랩 단계 실패
        boot.worldsPhase(host, true);       // 형식 어댑터가 onLoad·STARTUP 동안 월드를 감춘다(Paper 는 그때 월드가 없다) — enableAll 이 드러낸다
        worldsPending = true;
        enablePending = true;
        // Paper 처럼 모두 만든 다음 차례로 onLoad — 딸린 플러그인이 생성자에서 앞 플러그인의 onLoad 전에 등록하는 것(ViaBackwards → ViaVersion)이 된다
        List<Loaded> made = new java.util.ArrayList<>();
        for (PluginBootstrapper.Prepared p : List.copyOf(boot.prepared())) {
            Loaded l = make(p);
            if (l != null) made.add(l);
        }
        for (Loaded l : made) callOnLoad(l);
        failFastCheck("plugin.stage-load");
    }

    private Loaded load(PluginBootstrapper.Prepared c) { return load(c, true); }

    /** callOnLoad=false: Bukkit {@code PluginManager#loadPlugin} 처럼 만들기까지만 — onLoad 는 부른 쪽이 부른다. */
    private Loaded load(PluginBootstrapper.Prepared c, boolean callOnLoad) {
        Loaded l = make(c);
        if (l == null) return null;
        if (callOnLoad) callOnLoad(l);
        else logLoading(l);
        return l;
    }

    private static void logLoading(Loaded l) { l.plugin().logger().info("Loading " + l.description().fullName()); }

    /** 플러그인 객체를 만들어 목록에 올린다(onLoad 전). 실패하면 로그를 남기고 null. */
    private Loaded make(PluginBootstrapper.Prepared c) {
        PluginDescription d = c.description();
        PluginJarLoader loader = c.loader();
        FurnacePlugin plugin;
        Context ctx = new Context(d, c.file(), loader, c.logger(), boot.registries(d));
        try {
            plugin = c.bootstrap() != null ? c.bootstrap().createPlugin(c.context()) : null;
            if (plugin == null && c.format() != null) {
                // 다른 서버 소프트웨어 형식(예: Bukkit): 형식 어댑터가 메인 클래스로 껍데기 플러그인을 만든다
                plugin = c.format().create(ctx, Class.forName(d.main(), true, loader));
            }
            if (plugin == null) {
                Class<?> main = Class.forName(d.main(), true, loader);
                if (!FurnacePlugin.class.isAssignableFrom(main)) throw new IllegalArgumentException("the main class does not extend FurnacePlugin: " + d.main());
                plugin = (FurnacePlugin) main.getDeclaredConstructor().newInstance();
            }
            loader.owner(plugin, this::loaderClosed);
            if (c.format() != null && c.bootstrap() == null) foreignLoaded = true;
        } catch (Throwable t) {
            log.error("Could not load '{}' in folder '{}'", dir.relativize(c.file()), dir.getFileName(), t);
            failures.add(d.name());
            boot.drop(c);
            return null;
        }
        java.util.logging.Logger jul = c.logger();
        Level start = settings.levelFor(d.name());
        if (start != null) jul.setLevel(start);
        plugin.init(ctx);
        Loaded l = new Loaded(plugin, d, c.file(), loader);
        plugins.add(l);
        return l;
    }

    private void callOnLoad(Loaded l) {
        FurnacePlugin plugin = l.plugin();
        PluginDescription d = l.description();
        logLoading(l);
        Timing timing = host.profiler().timing(plugin, PluginProfiler.Kind.LIFECYCLE, "onLoad");
        long t0 = timing.start();
        try {
            plugin.onLoad();
        } catch (Throwable t) {
            log.error("Error occurred while loading {} (Is it up to date?)", d.fullName(), t);
            failures.add(d.name());
        } finally {
            timing.stop(t0);
        }
    }

    /** "[접두어] 메시지" 로 서버 로그(slf4j)에 쓰는 JUL 로거. */
    static java.util.logging.Logger pluginLogger(PluginDescription d) {
        org.domi.furnace.server.log.ConsolePrefixConverter.registerPlugin(d.logPrefix());
        return new PluginLogger(d.name(), "[" + d.logPrefix() + "] ", LoggerFactory.getLogger(d.name()));
    }

    /**
     * Bukkit PluginLogger 처럼 LogManager 에 등록하지 않고 log(LogRecord) 에서 바로 넘긴다 —
     * 등록된 로거의 핸들러는 JVM 종료 훅(LogManager.reset)이 떼어 버려 onDisable 로그가 사라진다.
     */
    private static final class PluginLogger extends java.util.logging.Logger {
        private final String prefix;
        private final String pluginName;
        private final Logger out;

        PluginLogger(String name, String prefix, Logger out) {
            super("furnace.plugin." + name, null);
            this.pluginName = name;
            this.prefix = prefix;
            this.out = out;
            setLevel(Level.INFO);
        }

        @Override
        public void log(LogRecord r) {
            if (!isLoggable(r.getLevel())) return;
            Filter f = getFilter();
            if (f != null && !f.isLoggable(r)) return;
            String msg = prefix + FORMAT.formatMessage(r);
            int lv = r.getLevel().intValue();
            // 로그 패턴의 %X{plugin} 으로 어느 플러그인의 줄인지 구조적으로 걸러 볼 수 있다
            org.slf4j.MDC.put("plugin", pluginName);
            try {
                if (lv >= Level.SEVERE.intValue()) out.error(msg, r.getThrown());
                else if (lv >= Level.WARNING.intValue()) out.warn(msg, r.getThrown());
                else if (lv >= Level.INFO.intValue()) out.info(msg, r.getThrown());
                else out.debug(msg, r.getThrown());
            } finally {
                org.slf4j.MDC.remove("plugin");
            }
        }
    }

    private static final java.util.logging.SimpleFormatter FORMAT = new java.util.logging.SimpleFormatter();

    private final class Context implements PluginContext {
        private final PluginDescription d;
        private final Path file;
        private final ClassLoader loader;
        private final java.util.logging.Logger logger;
        private final org.domi.furnace.api.registry.PluginRegistries registries;

        Context(PluginDescription d, Path file, ClassLoader loader, java.util.logging.Logger logger,
                org.domi.furnace.api.registry.PluginRegistries registries) {
            this.d = d;
            this.file = file;
            this.loader = loader;
            this.logger = logger;
            this.registries = registries;
        }

        public PluginDescription description() { return d; }

        public Furnace server() { return host; }

        public java.util.logging.Logger logger() { return logger; }

        public Path configFolder() { return dir.resolve(d.name()); }

        public Path dataFolder() {
            Path root = settings.dataRoot();
            return root == null ? configFolder() : root.resolve(d.name());
        }

        public Path file() { return file; }

        public ClassLoader classLoader() { return loader; }

        public org.domi.furnace.api.registry.PluginRegistries registries() { return registries; }

        /** 관리자가 이 플러그인에 건 1회 토큰을 쓴다 — setEnabled 머리에서 한 번만 참이다(onEnable 안에서 부른 setEnabled(false) 는 거짓). */
        @Override
        public boolean lifecycleCall() {
            FurnacePlugin t = LIFECYCLE.get();
            if (t == null || t.description() != d) return false;
            LIFECYCLE.remove();
            return true;
        }
    }

    /**
     * 관리자가 지금 setEnabled 를 부르려는 플러그인(1회 토큰). 그 밖의 setEnabled(플러그인 자신·다른 플러그인, onEnable 안의 setEnabled(false)
     * 포함)는 관리자 enable/disable 로 넘어가 자동 정리까지 돈다(A14-08).
     */
    private static final ThreadLocal<FurnacePlugin> LIFECYCLE = new ThreadLocal<>();

    private static void setEnabledByManager(FurnacePlugin p, boolean v) {
        FurnacePlugin was = LIFECYCLE.get();
        LIFECYCLE.set(p);
        try {
            p.setEnabled(v);
        } finally {
            if (was == null) LIFECYCLE.remove();
            else LIFECYCLE.set(was);
        }
    }

    // ------------------------------------------------------------------ 켜기·끄기

    /** loadAll 이 형식 어댑터에게 월드를 감추라고 알렸고 아직 드러내라고 알리지 않았다. */
    private volatile boolean worldsPending;

    /** loadAll 뒤 아직 시작 켜기를 시작하지 않았다(형식 어댑터의 "켜기 직전" 몫을 한 번만 부른다). */
    private volatile boolean enablePending;

    /**
     * 불러온 플러그인을 순서대로 켠다. 형식 어댑터가 "기본 월드 전에 켠다"고 한 플러그인(Bukkit {@code load: STARTUP})을 Bukkit 처럼 먼저
     * 순서대로 켜고, {@link org.domi.furnace.api.plugin.PluginFormat#worldsReady} 를 알린 뒤 나머지를 켠다.
     */
    public void enableAll() {
        try {
            enableBeforeWorlds();
        } finally {
            enableAfterWorlds();
        }
    }

    /**
     * 서버 시작의 앞 절반: 월드 전에 켜는 플러그인(Bukkit {@code load: STARTUP})만 순서대로 켠다. 형식 어댑터는 아직 월드를 감추고 있다 —
     * 그 사이 서버가 기본 월드 생성기를 고르고(T-219 {@link #defaultWorldGeneration}) 스폰 청크를 준비한 뒤 {@link #enableAfterWorlds} 를 부른다.
     */
    public void enableBeforeWorlds() {
        PluginBootstrapper b = boot;
        if (b != null && enablePending) {
            enablePending = false;
            b.beforePluginsEnable(host);   // 형식 어댑터의 "켜기 직전" 몫(Paper permissions.yml 먼저 읽기)
        }
        if (b != null) for (Loaded l : plugins) if (b.enablesBeforeWorlds(l.description())) {
            beforeWorldsTried.add(l);
            enable(l);
        }
    }

    /**
     * 월드 전에 켜려고 한 플러그인. 켜다 실패했거나 스스로 꺼진 것도 뒤 절반에서 다시 켜지 않는다 — Bukkit 은 STARTUP 플러그인을 월드 뒤 차례(POSTWORLD)에
     * 다시 켜지 않는다(두 번 켜면 플러그인이 등록을 두 번 해 중복 오류가 난다 — Terra 바이옴 등록).
     */
    private final java.util.Set<Loaded> beforeWorldsTried = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /** 데이터 팩 /reload 가 끝났음을 형식 어댑터에게 알린다(전역 스레드에서 부른다). */
    public void dataPacksReloaded() {
        PluginBootstrapper b = boot;
        if (b != null) b.dataPacksReloaded(host);
    }

    /**
     * 서버 시작 중 기본 월드 생성기를 고른 뒤, 처음 스폰·스폰 청크 전에 부른다(전역 스레드): 형식 어댑터가 월드를 드러내며 WorldInitEvent 를 보낸다
     * (Paper initWorld). 한 번만 돈다. 부르지 않으면 {@link #enableAfterWorlds} 가 함께 맡는다.
     */
    public void initWorlds() {
        PluginBootstrapper b = boot;
        if (b == null || !worldsPending || worldsInitDone) return;
        worldsInitDone = true;
        b.worldsInit(host);
    }

    private volatile boolean worldsInitDone;

    /** 서버 시작의 뒤 절반: 형식 어댑터가 월드를 드러내고(WorldInitEvent·WorldLoadEvent), 나머지 플러그인을 켠다. */
    public void enableAfterWorlds() {
        PluginBootstrapper b = boot;
        boolean startup = b != null && worldsPending;
        if (startup) {
            worldsPending = false;
            b.worldsPhase(host, false);
        }
        for (Loaded l : plugins) if (!beforeWorldsTried.contains(l)) enable(l);   // 이미 켠 것은 건너뛴다
        if (startup) b.pluginsEnabled(host);   // 형식 어댑터의 "다 켠 뒤" 몫(Bukkit 기본 권한)
        failFastCheck("plugin.stage-enable");
    }

    /**
     * 기본 월드 하나의 생성기·공급자를 형식 어댑터에게 묻는다(T-219, {@link #enableBeforeWorlds} 뒤 전역 스레드). 아무 형식도 맡지 않은 몫은
     * 그 이름의 플러그인이 없거나 다른 형식이라 서버가 알린다.
     */
    public org.domi.furnace.api.worldgen.DefaultWorldGeneration defaultWorldGeneration(org.domi.furnace.api.worldgen.DefaultWorldGeneration.Request r) {
        PluginBootstrapper b = boot;
        var a = b != null ? b.defaultWorldGeneration(host, r)
                : new org.domi.furnace.api.worldgen.DefaultWorldGeneration(null, null, false, false);
        String dim = r.levelKey().substring(r.levelKey().indexOf(':') + 1);
        if (!r.generator().isEmpty() && !a.generatorClaimed()) {
            String name = org.domi.furnace.api.worldgen.DefaultWorldGeneration.Request.pluginOf(r.generator());
            // CraftServer#getGenerator 와 같은 줄(영어 그대로)
            if (findByName(name) == null) log.error("Could not set generator for default world '" + r.worldName() + "': Plugin '" + name + "' does not exist");
            else log.error(Lang.t("world.default-generator-unsupported", r.worldName(), name, dim));
        }
        if (!r.biomeProvider().isEmpty() && !a.providerClaimed()) {
            String name = org.domi.furnace.api.worldgen.DefaultWorldGeneration.Request.pluginOf(r.biomeProvider());
            if (findByName(name) == null) log.error("Could not set biome provider for default world '" + r.worldName() + "': Plugin '" + name + "' does not exist");
            else log.error(Lang.t("world.default-provider-unsupported", r.worldName(), name));
        }
        return a;
    }

    private Loaded findByName(String name) {
        for (Loaded l : plugins) if (l.description().name().replace(' ', '_').equalsIgnoreCase(name.replace(' ', '_'))) return l;
        return null;
    }

    @Override
    public void enable(FurnacePlugin p) {
        Loaded l = find(p);
        if (l != null) enable(l);
    }

    private void enable(Loaded l) {
        FurnacePlugin p = l.plugin();
        if (p.isEnabled()) return;
        p.logger().info("Enabling " + l.description().fullName());
        for (Permission perm : l.description().permissions()) {
            try {
                host.permissionsImpl().register(perm);
            } catch (IllegalArgumentException e) {
                p.logger().warning("Plugin " + l.description().fullName() + " tried to register permission '" + perm.name() + "' but it's already registered");
            }
        }
        Timing timing = host.profiler().timing(p, PluginProfiler.Kind.LIFECYCLE, "onEnable");
        long t0 = timing.start();
        try {
            setEnabledByManager(p, true);
        } catch (Throwable t) {
            log.error("Error occurred while enabling {} (Is it up to date?)", l.description().fullName(), t);
            failures.add(l.description().name());
            disable(p);
            return;
        } finally {
            timing.stop(t0);
        }
        host.eventsImpl().call(new PluginEnableEvent(p));
    }

    /** 켠 순서의 반대로 모두 끈다. */
    public void disableAll() {
        List<Loaded> rev = new ArrayList<>(plugins);
        java.util.Collections.reverse(rev);
        for (Loaded l : rev) disable(l.plugin());
        PluginBootstrapper b = boot;
        if (b != null) b.afterAllDisabled(host);   // 형식 어댑터가 남은 일(Bukkit 비동기 작업 등)을 마무리할 시간
    }

    @Override
    public void disable(FurnacePlugin p) {
        Loaded l = find(p);
        if (l == null) return;
        if (p.isEnabled()) {
            host.eventsImpl().call(new PluginDisableEvent(p));
            p.logger().info("Disabling " + l.description().fullName());
            Timing timing = host.profiler().timing(p, PluginProfiler.Kind.LIFECYCLE, "onDisable");
            long t0 = timing.start();
            try {
                setEnabledByManager(p, false);
            } catch (Throwable t) {
                log.error("Error occurred while disabling {} (Is it up to date?)", l.description().fullName(), t);
            } finally {
                timing.stop(t0);
            }
        }
        host.profiled().retire(p);   // 어느 스케줄러로 건 작업이든 꺼지기 전에 건 것은 다시 켜도 돌지 않는다
        host.eventsImpl().unregisterAll(p);
        host.commandsImpl().unregisterAll(p);
        host.removeAttachments(p);
        host.removeChannels(p);
        host.recipes().removeAll(p);
        host.attributeLimits().removeAll(p);   // 올린 속성 상한
        host.sharedData().removeAll(p);   // 공유 값
        host.brewing().removeAll(p);   // 양조 레시피
        host.customEntities().removeAll(p);   // 사용자 엔티티 종류(붙은 동작은 다음 입구에서 떨어진다)
        host.dispenseBehaviors().removeAll(p);   // 발사기 동작
        host.removeLootEdits(p);   // 코드로 등록·고친 전리품 표
        host.gameRules().unregisterAll(p);
        host.difficulty().unregisterAll(p);
        org.domi.furnace.server.loot.EnchantmentToggles.removeOwner(p.name());   // 이 플러그인이 끈 마법부여
        host.packetsImpl().unregisterAll(p);
        host.services().unregisterAll(p);   // 이 플러그인이 올린 서비스 제공자
        host.translations().unregisterAll(p);   // 이 플러그인이 올린 번역 저장소
        host.enchantmentBehaviors().removeAll(p);   // 마법부여 효과
        host.customItems().removeAll(p);   // 사용자 아이템 종류(있던 스택은 이름·텍스처를 가진 바탕 아이템)
        host.itemBehaviors().removeAll(p);   // 아이템 동작(바닐라로 돌아간다)
        host.blockHooks().removeAll(p);   // 바닐라 블록 걸개
        host.customBlocks().removeAll(p);   // 사용자 블록 종류(놓인 칸은 바탕 상태의 바닐라 블록, 표시는 남는다)
        host.virtualImpl().removeAll(p);   // 가상 엔티티·가짜 탭 줄
        host.entityViewsImpl().removeAll(p);   // 보이기·숨기기·변장 규칙
        host.playerViewsImpl().removeAll(p);   // 가상 블록·바이옴 층, 장비 덮어쓰기, 개인 보더
        try {
            org.domi.furnace.server.config.game.GameSettings.current().pluginRemove(p);   // 플러그인이 정한 furnace.yml 값
            for (var w : host.core().worlds()) w.spawnPolicy().removeFiltersOf(p);   // 스폰 필터(A14-06)
        } catch (RuntimeException e) {
            log.warn(Lang.t("plugin.cleanup-spawn-filter-failed", l.description().name()), e);
        }
        try {
            host.lightSourcesImpl().removeAll(p);   // 가짜 광원
        } catch (RuntimeException e) {
            log.warn(Lang.t("plugin.cleanup-fake-light-failed", l.description().name()), e);
        }
        try {
            host.chunkTicketsImpl().releaseAll(p);   // 청크 티켓
        } catch (RuntimeException e) {
            log.warn(Lang.t("plugin.cleanup-chunk-tickets-failed", l.description().name()), e);
        }
        try {
            host.tickZonesImpl().removeAll(p);   // 틱 구역
        } catch (RuntimeException e) {
            log.warn(Lang.t("plugin.cleanup-tick-zones-failed", l.description().name()), e);
        }
        // 설명 파일의 그 노드가 아직 올라 있을 때만 지운다 — 다른 플러그인이 같은 이름을 갈아 끼웠으면 그것은 남긴다
        for (Permission perm : l.description().permissions()) host.permissionsImpl().unregister(perm);
        PluginBootstrapper b = boot;
        if (b != null) b.forget(l.description().name());   // 플러그인 레지스트리 몫·수명주기 훅
    }

    /** 서버 종료 마지막 — 클래스로더를 닫는다. */
    public void closeAll() {
        HotReload.Watcher w = watcher;
        watcher = null;
        if (w != null) w.stop();
        synchronized (reloadLock) {
            for (Loaded l : plugins) closeQuietly(l.loader());
            plugins.clear();
            PluginBootstrapper b = boot;
            if (b != null) b.closeSharedLibraries();
            if (settings.devMode()) HotReload.clearShadowDir(dir);
        }
    }

    // ------------------------------------------------------------------ 다시 읽기(플러그인 하나·전체, D4 — 개발 모드는 jar 사본·자동 감시만 더한다)

    /** 다시 읽기는 한 번에 하나(전역 스레드 + 종료 경로). */
    private final Object reloadLock = new Object();
    private volatile HotReload.Watcher watcher;
    /** 옛 클래스로더를 닫기까지 기다리는 틱(그 사이 다른 스레드에서 끝나 가는 옛 작업이 클래스를 마저 읽게). 시험은 0. */
    volatile long retireDelayTicks = 100;
    /** 리로드 때 끈 플러그인의 비동기 일을 기다리는 가장 긴 시간(ms) — Paper CraftServer.reload 와 같은 50ms×50 = 2.5초(종료는 5초). 시험은 줄인다. */
    volatile long asyncWaitMillis = 2_500;
    /** 옛 클래스로더가 회수됐는지 볼 때까지의 시간(ms, 음수면 보지 않는다). */
    volatile long leakCheckMillis = 15_000;

    @Override
    public boolean devMode() { return settings.devMode(); }

    @Override
    public CompletableFuture<List<String>> reload(String name) {
        if (name == null || name.isBlank()) return CompletableFuture.failedFuture(new IllegalArgumentException("no plugin name given"));
        // 전역 스레드의 다음 차례에 돈다 — 플러그인이 자기 명령 처리기 안에서 자기를 다시 읽게 해도 자기 코드가 스택에 없을 때 바뀐다
        return host.scheduler().global().submit(() -> reloadNow(name));
    }

    /** 개발 모드 jar 감시를 켠다(plugins.dev-mode.auto-reload). enableAll 뒤에 한 번. */
    public void startWatcher() { startWatcher(1000); }

    void startWatcher(long periodMillis) {
        if (!settings.autoReload() || watcher != null) return;
        HotReload.Watcher w = new HotReload.Watcher(dir, periodMillis, this::jarChanged);
        watcher = w;
        w.start();
        log.info(Lang.t("hotreload.watching"));
    }

    HotReload.Watcher watcher() { return watcher; }

    /** 감시가 알린 jar 변경 → 그 jar 의 플러그인(없어졌으면 그 파일에서 읽었던 플러그인)을 다시 읽는다. */
    private void jarChanged(Path jar) {
        String name = null;
        PluginBootstrapper b = boot;
        if (Files.exists(jar) && b != null) {
            PluginBootstrapper.Candidate c = b.findOnDiskFile(jar);
            if (c != null) name = c.description().name();
        } else {
            for (Loaded l : plugins) if (l.file().equals(jar)) name = l.description().name();
        }
        if (name == null) return;
        String n = name;
        log.info(Lang.t("hotreload.changed", dir.relativize(jar), n));
        reload(n).exceptionally(t -> {
            log.error(Lang.t("hotreload.failed", n), t);
            return List.of();
        });
    }

    /**
     * 지금 스레드에서 다시 읽는다(전역 스레드에서 부른다). 순서: 새 jar 의 설명 파일 확인 → 대상과 기대는 플러그인을 켠 순서의 반대로 끄기
     * (구독·명령·작업·권한·채널·레지스트리·훅·맡긴 자원 자동 정리) → 클래스 찾기 범위에서 빼기 → 켠 순서대로 새 클래스로더로 부트스트랩·onLoad·onEnable
     * → 옛 클래스로더는 retireDelayTicks 뒤에 닫는다.
     */
    List<String> reloadNow(String name) {
        PluginBootstrapper b = boot;
        if (b == null) throw new IllegalStateException("plugins have not been loaded yet");
        synchronized (reloadLock) {
            long t0 = System.nanoTime();
            Loaded target = findLoaded(name);
            PluginBootstrapper.Candidate fresh = b.findOnDisk(name);
            if (target == null && fresh == null) throw new IllegalArgumentException("no such plugin: " + name);
            if (target != null && fresh == null && Files.exists(target.file())) {
                // 덮어쓰는 도중이거나 깨진 jar — 옛 것을 그대로 둔다
                throw new IllegalStateException(target.file().getFileName() + ": cannot read the descriptor of " + name + " - keeping the current one");
            }
            // 1. 다시 읽을 묶음: 대상 + 그것에 (연쇄로) 기대는 플러그인, 켠 순서대로
            List<Loaded> group = target == null ? List.of() : dependentsOf(target);
            List<String> names = new ArrayList<>();
            if (target == null) names.add(fresh.description().name());
            for (Loaded l : group) names.add(l.description().name());
            // 2. 끄기(역순) + 범위에서 빼기 + 남은 비동기 일 기다리기
            unloadGroup(b, group);
            // 3. 다시 읽기(켠 순서). 대상 jar 가 없어졌으면 대상은 내리기만 한다
            List<String> back = new ArrayList<>();
            for (String n : names) {
                PluginBootstrapper.Candidate c = n.equalsIgnoreCase(name) ? fresh : b.findOnDisk(n);
                if (c == null) {
                    log.warn(Lang.t("hotreload.jar-missing", n));
                    continue;
                }
                PluginBootstrapper.Prepared prep = b.reprepare(c);
                if (prep == null) continue;
                Loaded l = load(prep);
                if (l == null) continue;
                enable(l);
                if (l.plugin().isEnabled()) back.add(l.description().name());
            }
            // 4. 옛 클래스로더 정리(늦게 — 다른 스레드에서 끝나 가는 옛 작업이 있을 수 있다)
            for (Loaded l : group) retireLater(l);
            log.info(Lang.t("hotreload.reloaded", names, back, (System.nanoTime() - t0) / 1_000_000));
            return back;
        }
    }

    /** 플러그인 전체를 다시 읽는다(전역 스레드의 다음 차례). plugins/ 에 새로 넣은 jar 도 불러오고 없어진 jar 의 플러그인은 내린다. 결과는 켜진 플러그인 이름(켠 순서). */
    @Override
    public CompletableFuture<List<String>> reloadAll() {
        return host.scheduler().global().submit(this::reloadAllNow);
    }

    /**
     * 지금 스레드에서 전체를 다시 읽는다(전역 스레드에서 부른다). 서버 시작과 같은 순서: 모두 끄기(역순·자동 정리) → 남은 비동기 일 기다리기
     * → jar 를 다시 훑어 순서 정하기 → 모두 준비(서로의 클래스를 찾을 수 있게) → onLoad → 월드 전 플러그인(Bukkit STARTUP) 먼저, 나머지 켜기
     * → 형식 어댑터의 "다 켠 뒤" 몫 → 옛 클래스로더는 retireDelayTicks 뒤에 닫는다.
     */
    List<String> reloadAllNow() {
        PluginBootstrapper b = boot;
        if (b == null) throw new IllegalStateException("plugins have not been loaded yet");
        synchronized (reloadLock) {
            long t0 = System.nanoTime();
            List<Loaded> old = new ArrayList<>(plugins);
            unloadGroup(b, old);
            List<PluginBootstrapper.Prepared> preps = new ArrayList<>();
            for (PluginBootstrapper.Candidate c : b.scanOrdered()) {
                PluginBootstrapper.Prepared prep = b.reprepare(c);
                if (prep != null) preps.add(prep);
            }
            List<Loaded> fresh = new ArrayList<>();
            for (PluginBootstrapper.Prepared prep : preps) {
                Loaded l = load(prep);
                if (l != null) fresh.add(l);
            }
            for (Loaded l : fresh) if (b.enablesBeforeWorlds(l.description())) enable(l);
            for (Loaded l : fresh) if (!b.enablesBeforeWorlds(l.description())) enable(l);
            b.pluginsEnabled(host);
            List<String> back = new ArrayList<>();
            for (Loaded l : fresh) if (l.plugin().isEnabled()) back.add(l.description().name());
            for (Loaded l : old) retireLater(l);
            log.info(Lang.t("hotreload.reloaded-all", old.size(), back, (System.nanoTime() - t0) / 1_000_000));
            return back;
        }
    }

    @Override
    public void unloadAll() {
        PluginBootstrapper b = boot;
        if (b == null) throw new IllegalStateException("plugins have not been loaded yet");
        synchronized (reloadLock) {
            List<Loaded> old = new ArrayList<>(plugins);
            unloadGroup(b, old);
            for (Loaded l : old) retireLater(l);
        }
    }

    @Override
    public void unload(FurnacePlugin p) {
        PluginBootstrapper b = boot;
        if (b == null) return;
        synchronized (reloadLock) {
            Loaded l = find(p);
            if (l == null) return;
            unloadGroup(b, List.of(l));
            retireLater(l);
        }
    }

    /** 켠 순서의 반대로 끄고 등록소·클래스 찾기 범위에서 뺀 뒤, 남은 비동기 일(Bukkit 비동기 작업 등)을 기다린다 — 최대 asyncWaitMillis(Paper reload 의 2.5초, 남으면 Nag). */
    private void unloadGroup(PluginBootstrapper b, List<Loaded> group) {
        List<Loaded> rev = new ArrayList<>(group);
        java.util.Collections.reverse(rev);
        for (Loaded l : rev) {
            disable(l.plugin());
            plugins.remove(l);
            beforeWorldsTried.remove(l);
            host.profiler().forget(l.plugin());   // 프로파일러 구간이 옛 인스턴스를 쥐고 있지 않게
            PluginBootstrapper.Prepared prep = b.find(l.description().name());
            if (prep != null && prep.loader() == l.loader()) b.detach(prep);
        }
        if (!rev.isEmpty()) b.awaitPluginTasks(host, rev.stream().map(Loaded::plugin).toList(), asyncWaitMillis);
    }

    /**
     * jar 하나를 지금 불러온다(Bukkit {@code PluginManager#loadPlugin} — PlugMan 같은 플러그인 관리자가 jar 를 바꿔 끼울 때 쓴다). 켜지 않고 onLoad 도
     * 부르지 않는다. 같은 이름이 꺼진 채 남아 있으면 그것을 내리고 바꾼다. 켜져 있으면 IllegalStateException, 플러그인 jar 가 아니면 IllegalArgumentException,
     * 필수 의존이 없으면 IllegalStateException.
     */
    @Override
    public FurnacePlugin loadFile(Path jar) {
        PluginBootstrapper b = boot;
        if (b == null) throw new IllegalStateException("plugins have not been loaded yet");
        synchronized (reloadLock) {
            PluginBootstrapper.Candidate c = b.findOnDiskFile(jar);
            if (c == null) throw new IllegalArgumentException("not a plugin jar: " + jar);
            PluginDescription d = c.description();
            Loaded same = findLoaded(d.name());
            if (same != null) {
                if (same.plugin().isEnabled()) throw new IllegalStateException("plugin " + d.name() + " is already loaded and enabled");
                unloadGroup(b, List.of(same));
                retireLater(same);
            }
            List<String> missing = new ArrayList<>();
            for (String dep : d.depend()) if (findLoaded(dep) == null) missing.add(dep);
            if (!missing.isEmpty()) throw new IllegalStateException("Unknown/missing dependency plugins: " + missing);
            PluginBootstrapper.Prepared prep = b.reprepare(c);
            if (prep == null) throw new IllegalStateException("could not prepare " + jar.getFileName());
            Loaded l = load(prep, false);
            if (l == null) throw new IllegalStateException("could not load " + jar.getFileName());
            return l.plugin();
        }
    }

    /**
     * 관리자가 아닌 누군가가 플러그인의 클래스로더를 닫았다 — PlugMan 등이 플러그인을 내리는 방법(Bukkit 에서는 목록에서 빼고 로더를 닫는다).
     * 닫힌 로더로는 더 돌 수 없으니 이 플러그인을 내린다(꺼져 있지 않으면 끈다). 관리자 자신의 닫기는 이미 목록에서 뺀 뒤라 아무 일도 없다.
     */
    private void loaderClosed(PluginJarLoader cl) {
        PluginBootstrapper b = boot;
        if (b == null) return;
        synchronized (reloadLock) {
            Loaded l = null;
            for (Loaded x : plugins) if (x.loader() == cl) l = x;
            if (l == null) return;
            unloadGroup(b, List.of(l));
            HotReload.deleteQuietly(cl.shadow());
            log.info(Lang.t("plugin.unloaded-loader-closed", l.description().fullName()));
        }
    }

    /** 대상과, 대상에 (연쇄로) 기대는 불러온 플러그인 — 켠 순서. */
    private List<Loaded> dependentsOf(Loaded target) {
        Set<String> set = new java.util.HashSet<>();
        set.add(key(target.description().name()));
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Loaded l : plugins) {
                String k = key(l.description().name());
                if (set.contains(k)) continue;
                if (reliesOn(l, set)) {
                    set.add(k);
                    grew = true;
                }
            }
        }
        List<Loaded> out = new ArrayList<>();
        for (Loaded l : plugins) if (set.contains(key(l.description().name()))) out.add(l);
        return out;
    }

    /** l 이 set 의 어느 플러그인 뒤에 켜져야 하거나 그 클래스를 쓰는가. */
    private boolean reliesOn(Loaded l, Set<String> set) {
        PluginDescription d = l.description();
        for (String dep : d.depend()) if (set.contains(key(dep))) return true;
        for (String dep : d.softDepend()) if (set.contains(key(dep))) return true;
        for (String s : set) {
            Loaded o = findLoaded(s);
            if (o != null) for (String lb : o.description().loadBefore()) if (key(lb).equals(key(d.name()))) return true;
        }
        for (String borrowed : l.loader().borrowed()) if (set.contains(borrowed)) return true;
        return false;
    }

    private static String key(String name) { return name.toLowerCase(Locale.ROOT); }

    private Loaded findLoaded(String name) {
        for (Loaded l : plugins) if (l.description().name().equalsIgnoreCase(name)) return l;
        return null;
    }

    private void retireLater(Loaded l) {
        String n = l.description().name();
        long delay = retireDelayTicks;
        if (delay <= 0) {
            HotReload.retire(n, l.loader(), leakCheckMillis);
            return;
        }
        host.scheduler().global().executeDelayed(() -> HotReload.retire(n, l.loader(), leakCheckMillis), delay);
    }

    static void closeQuietly(URLClassLoader l) {
        if (l instanceof PluginJarLoader p) p.owner(p.owner(), null);   // 관리자 자신의 닫기 — 이미 목록에서 뺐다
        try {
            l.close();
        } catch (IOException ignored) {
        }
    }

    private Loaded find(FurnacePlugin p) {
        for (Loaded l : plugins) if (l.plugin() == p) return l;
        return null;
    }

    /** 그 클래스를 정의한 플러그인(플러그인 jar 의 클래스·그 안에서 만든 람다). 서버·API·JDK 클래스면 null. */
    static FurnacePlugin pluginOf(Class<?> c) {
        return c.getClassLoader() instanceof PluginJarLoader l ? l.owner() : null;
    }

    // ------------------------------------------------------------------ PluginManager

    @Override
    public Collection<FurnacePlugin> plugins() {
        List<FurnacePlugin> out = new ArrayList<>(plugins.size());
        for (Loaded l : plugins) out.add(l.plugin());
        return out;
    }

    @Override
    public void setLogLevel(String pluginName, Level level) {
        FurnacePlugin p = plugin(pluginName);
        if (p == null) throw new IllegalArgumentException("no such plugin: " + pluginName);
        p.logger().setLevel(level);
    }

    @Override
    public FurnacePlugin plugin(String name) {
        for (Loaded l : plugins) if (l.description().name().equalsIgnoreCase(name)) return l.plugin();
        return null;
    }

    @Override
    public boolean isEnabled(String name) {
        FurnacePlugin p = plugin(name);
        return p != null && p.isEnabled();
    }

    /** 이 클래스로더로 불러온 플러그인 이름(아니면 null). */
    String pluginNameOf(ClassLoader cl) {
        for (Loaded l : plugins) if (l.loader() == cl) return l.description().name();
        return null;
    }

    /** Furnace 플러그인 jar 하나의 클래스로더. 다른 형식(Bukkit)의 플러그인은 형식 어댑터가 준 {@link PluginJarLoader} 를 쓴다. */
    static final class PluginClassLoader extends PluginJarLoader {
        static {
            ClassLoader.registerAsParallelCapable();
        }

        /**
         * true 면 호환 모듈 클래스(org.bukkit.* 등 — {@link CompatPackages})를 부모(서버 jar)에서 찾지 않는다. Furnace 네이티브 플러그인용:
         * 서버 jar 에 호환 모듈이 함께 실려 있어도 네이티브 플러그인에게는 보이지 않아 Furnace API 만 쓰게 되고, 자기 jar 에 같은 이름의 클래스(다른 버전 ASM 등)를 넣어도 서버 것에 가려지지 않는다.
         */
        private final boolean hideCompat;

        PluginClassLoader(Spec spec, boolean hideCompat) throws MalformedURLException {
            super(spec);
            this.hideCompat = hideCompat;
        }

        /** 시험용. */
        PluginClassLoader(Path jar, List<Path> libraries, org.domi.furnace.api.plugin.ClassTransformer transformer) throws MalformedURLException {
            this(new Spec(jar, false, libraries, transformer, PluginHost.class.getClassLoader(), false, null), false);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (hideCompat && CompatPackages.isCompat(name)) {
                // 부모(서버 jar)는 건너뛴다: 자기 jar → 다른 플러그인 jar 에서만 찾는다
                synchronized (getClassLoadingLock(name)) {
                    Class<?> c = findLoadedClass(name);
                    if (c == null) c = findClass(name);
                    if (resolve) resolveClass(c);
                    return c;
                }
            }
            return super.loadClass(name, resolve);
        }
    }
}
