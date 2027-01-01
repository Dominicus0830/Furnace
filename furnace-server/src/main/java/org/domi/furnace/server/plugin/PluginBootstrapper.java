// 플러그인 부트스트랩 단계: plugins/*.jar 를 훑어 설명 파일을 읽고 의존 순서를 정한 뒤, 플러그인마다 클래스로더를 만들고
// 설명 파일의 bootstrapper 를 부른다. 서버는 이것을 블록·아이템·동기화 레지스트리와 데이터 팩을 읽기 "전"에 돌린다
// (Paper 부트스트랩과 같은 자리). 메인 클래스 인스턴스·onLoad 는 그 뒤 PluginManagerImpl.loadAll 이 이어서 한다.
// furnace-plugin.(yml|yaml|toml|json) 을 가진 jar 만 Furnace 플러그인이다. Paper/Bukkit 플러그인은 plugins/bukkit-plugins/(또는 Paper 처럼 plugins/)에 넣으면 바로 돈다.
// Bukkit 플러그인이 하나도 없으면 호환 계층은 켜지지 않는다: 어댑터 클래스·호환 jar 꺼내기·서버 제공 라이브러리·Spigot 이름 대응표 모두 손대지 않는다.
package org.domi.furnace.server.plugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import org.domi.furnace.api.ApiVersion;
import org.domi.furnace.api.config.ConfigFormat;
import org.domi.furnace.api.config.ConfigSection;
import org.domi.furnace.api.plugin.PluginDescription;
import org.domi.furnace.api.plugin.PluginFormat;
import org.domi.furnace.api.plugin.PluginJarLoader;
import org.domi.furnace.api.plugin.bootstrap.BootstrapContext;
import org.domi.furnace.api.plugin.bootstrap.PluginBootstrap;
import org.domi.furnace.api.plugin.lifecycle.DatapackRegistrar;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEventManager;
import org.domi.furnace.api.plugin.lifecycle.LifecycleEvents;
import org.domi.furnace.api.registry.PluginRegistries;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.data.PackRepository;
import org.domi.furnace.server.plugin.library.LibraryResolver;
import org.domi.furnace.server.plugin.library.LibrarySettings;
import org.domi.furnace.server.plugin.library.ServerLibraries;
import org.domi.furnace.server.plugin.library.SharedLibraryLoader;
import org.domi.furnace.server.plugin.library.SpigotMappingFiles;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PluginBootstrapper {

    private static final Logger log = LoggerFactory.getLogger("Furnace");
    /** 설명 파일 이름(우선순위 순). */
    static final List<String> DESCRIPTOR_NAMES = List.of("furnace-plugin.yml", "furnace-plugin.yaml", "furnace-plugin.toml", "furnace-plugin.json");
    /** Paper/Bukkit 플러그인 폴더(plugins 아래). */
    public static final String BUKKIT_FOLDER = "bukkit-plugins";

    private final Path dir;
    private final PluginSettings settings;
    /**
     * 다른 서버 소프트웨어 플러그인 형식 어댑터(예: Bukkit plugin.yml). 호환 모듈이 없으면 비어 있다.
     * 어댑터는 Furnace 설명 파일이 없는 jar 를 처음 만날 때까지 만들지 않는다 — Bukkit·Paper 플러그인이 없으면 호환 모듈 클래스는 올라오지 않는다.
     */
    private PluginFormats formats;   // 생성 뒤 한 번만 정한다(embedded 는 이 부트스트래퍼의 로더를 가리켜야 해서)
    /** 찾기·부트스트랩에서 실패한 플러그인(또는 jar) 이름 — plugins.fail-fast 의 근거. */
    private final List<String> failures = new CopyOnWriteArrayList<>();
    private final PluginRegistryStore registries = new PluginRegistryStore();
    private final LifecycleHooks lifecycle = new LifecycleHooks();
    private final GameRegistryStore gameRegistries = new GameRegistryStore();
    private final GenerationHookStore generationHooks = new GenerationHookStore();
    private final StorageStore storage = new StorageStore();
    private volatile boolean storageCollected;
    private volatile boolean generationHooksCollected;
    /** 같은 훅의 데이터 주도 몫(몹 변종·그림·마법부여·태그 더하기). 항목은 시작 때 한 번 모아 데이터 팩과 함께 읽힌다. */
    private final GameRegistryHooks dataRegistries = new GameRegistryHooks();
    private final List<org.domi.furnace.server.data.DynamicRegistries.Contribution> dataEntries = new CopyOnWriteArrayList<>();
    /** 부트스트랩을 마친 플러그인(의존 순서). 클래스로더끼리 서로 찾는 범위이기도 하다. */
    private final List<Prepared> prepared = new CopyOnWriteArrayList<>();

    /** 부트스트랩을 마친 플러그인 하나. bootstrap 은 bootstrapper 가 없으면 null. */
    record Prepared(PluginDescription description, Path file, PluginJarLoader loader, java.util.logging.Logger logger,
                    PluginBootstrap bootstrap, BootstrapContext context, PluginFormat format) {}

    /** 호환 플러그인용 서버 제공 라이브러리 목록(시험은 바꿔 넣는다). */
    private final ServerLibraries serverLibraries;

    private PluginBootstrapper(Path dir, PluginSettings settings, PluginFormats formats, ServerLibraries serverLibraries) {
        this.dir = dir;
        this.settings = settings;
        this.formats = formats;
        this.serverLibraries = serverLibraries;
    }

    /** plugins/ 를 훑어 의존 순서대로 부트스트랩까지 한다. 실패한 플러그인은 로그를 남기고 건너뛴다. */
    public static PluginBootstrapper bootstrap(Path dir) { return bootstrap(dir, PluginSettings.DEFAULT); }

    public static PluginBootstrapper bootstrap(Path dir, PluginSettings settings) { return bootstrap(dir, settings, PluginBootstrapper.class.getClassLoader()); }

    /** source: 호환 모듈 자원(통째로 실린 jar 색인 또는 ServiceLoader 자원)을 찾는 로더 — 시험이 바꿔 넣는다. */
    static PluginBootstrapper bootstrap(Path dir, PluginSettings settings, ClassLoader source) {
        return bootstrap(dir, settings, source, ServerLibraries.DEFAULT);
    }

    static PluginBootstrapper bootstrap(Path dir, PluginSettings settings, ClassLoader source, ServerLibraries libraries) {
        if (!settings.compat()) return bootstrap(dir, settings, PluginFormats.none(), libraries);
        CompatJars embedded = CompatJars.find(source);
        PluginFormats onClasspath = PluginFormats.discover(source);
        if (embedded == null) return bootstrap(dir, settings, onClasspath, libraries);
        if (onClasspath.available()) {
            // 같은 호환 클래스가 서버 로더와 공유 로더에 둘 다 정의되는 일을 구조로 막는다
            throw new IllegalStateException("the compat module is both on the server classpath and bundled whole in the server jar - only one of them may exist");
        }
        PluginBootstrapper b = new PluginBootstrapper(dir, settings, null, libraries);
        b.compatJars = embedded;
        b.formats = PluginFormats.embedded(b::sharedLoaderForAdapter);
        b.run();
        return b;
    }

    /** 형식 어댑터를 직접 정해 시작한다(시험용). */
    public static PluginBootstrapper bootstrap(Path dir, PluginSettings settings, List<PluginFormat> formats) {
        return bootstrap(dir, settings, PluginFormats.of(formats), ServerLibraries.DEFAULT);
    }

    /** 시험용: 서버 제공 라이브러리 목록을 바꿔 넣는다. */
    static PluginBootstrapper bootstrap(Path dir, PluginSettings settings, List<PluginFormat> formats, ServerLibraries serverLibraries) {
        return bootstrap(dir, settings, PluginFormats.of(formats), serverLibraries);
    }

    /** 시험용: 어댑터 손잡이를 직접 넣는다(불러오기 시점 확인). */
    static PluginBootstrapper bootstrap(Path dir, PluginSettings settings, PluginFormats formats, ServerLibraries serverLibraries) {
        PluginBootstrapper b = new PluginBootstrapper(dir, settings, formats, serverLibraries);
        b.run();
        return b;
    }

    /** 찾기·부트스트랩에서 실패한 이름들. */
    List<String> failures() { return failures; }

    PluginSettings settings() { return settings; }

    public Path directory() { return dir; }

    List<Prepared> prepared() { return prepared; }

    PluginRegistryStore registryStore() { return registries; }

    LifecycleHooks lifecycle() { return lifecycle; }

    public GameRegistryStore gameRegistries() { return gameRegistries; }

    /** 플러그인 월드젠 단계 훅(W3). */
    public GenerationHookStore generationHooks() { return generationHooks; }

    /** 월드젠 훅(WORLD_GENERATION)을 돌린다 — 서버 시작 때 게임 레지스트리 다음, 월드를 만들기 전에 한 번. */
    public void collectGenerationHooks() {
        List<GenerationHookStore.Registrar> opened = new ArrayList<>();
        lifecycle.fire(LifecycleEvents.WORLD_GENERATION, owner -> {
            Prepared p = find(owner);
            GenerationHookStore.Registrar r = generationHooks.registrar(owner, p.description().namespace(), p.logger());
            opened.add(r);
            return r;
        });
        opened.forEach(GenerationHookStore.Registrar::close);
        generationHooksCollected = true;
    }

    /** 핫 리로드로 다시 부트스트랩한 플러그인 하나의 월드젠 훅을 돌린다(같은 키를 새 훅으로). */
    private void reregisterGenerationHooks(Prepared p) {
        if (!generationHooksCollected) return;
        GenerationHookStore.Registrar r = generationHooks.registrar(p.description().name(), p.description().namespace(), p.logger());
        try {
            lifecycle.fireOwner(p.description().name(), LifecycleEvents.WORLD_GENERATION, r);
        } finally {
            r.close();
        }
    }

    /** 플러그인 저장 백엔드(점검 묶음 마). */
    public StorageStore storage() { return storage; }

    /** 저장 백엔드 훅(STORAGE)을 돌린다 — 서버 시작 때 월드젠 훅 다음, 월드를 만들기 전에 한 번. */
    public void collectStorage() {
        List<StorageStore.Registrar> opened = new ArrayList<>();
        lifecycle.fire(LifecycleEvents.STORAGE, owner -> {
            Prepared p = find(owner);
            StorageStore.Registrar r = storage.registrar(owner, p.description().namespace(), p.logger());
            opened.add(r);
            return r;
        });
        opened.forEach(StorageStore.Registrar::close);
        storageCollected = true;
    }

    /** 핫 리로드로 다시 부트스트랩한 플러그인 하나의 저장 백엔드를 다시 등록한다(새로 여는 월드부터 새 공급자). */
    private void reregisterStorage(Prepared p) {
        if (!storageCollected) return;
        StorageStore.Registrar r = storage.registrar(p.description().name(), p.description().namespace(), p.logger());
        try {
            lifecycle.fireOwner(p.description().name(), LifecycleEvents.STORAGE, r);
        } finally {
            r.close();
        }
    }

    /**
     * 게임 레지스트리 훅(GAME_REGISTRIES)을 돌려 플러그인 바이옴·차원 타입을 모으고, base(바닐라) 뒤에 붙인 전송용 세트를 돌려 준다.
     * 서버 시작 때 한 번 — 부른 뒤 저장소는 고정되어 새 키는 더할 수 없다.
     */
    public org.domi.furnace.server.net.registry.RegistrySet collectGameRegistries(org.domi.furnace.server.net.registry.RegistrySet base) {
        gameRegistries.begin(base);
        List<GameRegistryStore.Registrar> opened = new ArrayList<>();
        lifecycle.fire(LifecycleEvents.GAME_REGISTRIES, owner -> {
            Prepared p = find(owner);
            GameRegistryStore.Registrar r = gameRegistries.registrar(owner, p.description().namespace(), p.logger())
                    .data(dataRegistries.registrar(p.description(), dataEntries));
            opened.add(r);
            return r;
        });
        opened.forEach(GameRegistryStore.Registrar::close);
        gameRegistries.freeze();
        return gameRegistries.extend(base);
    }

    /** 핫 리로드로 다시 부트스트랩한 플러그인 하나의 게임 레지스트리 훅을 돌린다(이미 있는 자기 키를 갱신·재활성만 한다). */
    private void reregisterGameRegistries(Prepared p) {
        if (!gameRegistries.isFrozen()) return;   // 시작 때 훅이 아직 안 돌았다(그때 한꺼번에 돈다)
        // 데이터 주도 항목은 시작 때 고정이라 버리고(번호가 이미 정해졌다) 태그 더하기만 다시 받는다
        GameRegistryStore.Registrar r = gameRegistries.registrar(p.description().name(), p.description().namespace(), p.logger())
                .data(dataRegistries.registrar(p.description(), new ArrayList<>()));
        try {
            lifecycle.fireOwner(p.description().name(), LifecycleEvents.GAME_REGISTRIES, r);
        } finally {
            r.close();
        }
    }

    /** 그 플러그인에 묶인 레지스트리 보기. */
    PluginRegistries registries(PluginDescription d) { return registries.view(d.name(), d.namespace()); }

    /** 플러그인이 꺼지거나 불러오기에 실패했다 — 레지스트리 몫과 수명주기 훅을 정리한다. */
    void forget(String name) {
        registries.removeOwner(name);
        lifecycle.removeOwner(name);
        gameRegistries.deactivateOwner(name);
        generationHooks.removeOwner(name);   // 그 월드의 새 청크는 바닐라로(월드가 플러그인 클래스를 쥐지 않게)
        storage.removeOwner(name);   // 새로 여는 월드는 그 키를 못 찾는다(이미 연 백엔드는 월드가 쥔다)
        dataRegistries.removeOwner(name);   // 태그 더하기만 빠진다 — 레지스트리 항목은 다음 시작까지 남는다
    }

    /**
     * 서버 종료 중 모든 플러그인이 꺼졌다 — 이미 만들어 둔 형식 어댑터에게 알린다(안 만들었다면 그 형식의 플러그인이 없었으니 클래스도 올리지 않는다).
     * 어댑터 하나가 던져도 나머지와 종료는 계속된다.
     */
    void afterAllDisabled(org.domi.furnace.api.Furnace server) {
        if (!formats.loaded()) return;
        for (PluginFormat f : formats.get()) {
            try {
                f.afterPluginsDisabled(server);
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-shutdown-failed", f.id()), t);
            }
        }
    }

    /** 이 플러그인을 기본 월드 전에 켜야 하는가(만들어 둔 형식 어댑터 중 하나라도 그렇다고 하면). */
    boolean enablesBeforeWorlds(PluginDescription d) {
        if (!formats.loaded()) return false;
        for (PluginFormat f : formats.get()) {
            try {
                if (f.enablesBeforeWorlds(d)) return true;
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-order-failed", f.id()), t);
            }
        }
        return false;
    }

    /** 서버 시작에서 플러그인을 켜기 직전을 만들어 둔 형식 어댑터에게 알린다. 어댑터 하나가 던져도 나머지는 계속된다. */
    void beforePluginsEnable(org.domi.furnace.api.Furnace server) {
        if (!formats.loaded()) return;
        for (PluginFormat f : formats.get()) {
            try {
                f.beforePluginsEnable(server);
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-before-enable-failed", f.id()), t);
            }
        }
    }

    /** 서버 시작에서 플러그인을 다 켠 직후를 만들어 둔 형식 어댑터에게 알린다. 어댑터 하나가 던져도 나머지는 계속된다. */
    void pluginsEnabled(org.domi.furnace.api.Furnace server) {
        if (!formats.loaded()) return;
        for (PluginFormat f : formats.get()) {
            try {
                f.pluginsEnabled(server);
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-enabled-failed", f.id()), t);
            }
        }
    }

    /** 데이터 팩 /reload 가 끝난 뒤를 만들어 둔 형식 어댑터에게 알린다. 어댑터 하나가 던져도 나머지는 계속된다. */
    void dataPacksReloaded(org.domi.furnace.api.Furnace server) {
        if (!formats.loaded()) return;
        for (PluginFormat f : formats.get()) {
            try {
                f.dataPacksReloaded(server);
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-reload-failed", f.id()), t);
            }
        }
    }

    /** 스폰 청크 전 월드 만들기 이벤트 자리({@link PluginFormat#worldsInit})를 형식 어댑터에게 알린다. 어댑터 하나가 던져도 나머지는 계속된다. */
    void worldsInit(org.domi.furnace.api.Furnace server) {
        if (!formats.loaded()) return;
        for (PluginFormat f : formats.get()) {
            try {
                f.worldsInit(server);
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-worlds-failed", f.id()), t);
            }
        }
    }

    /** 플러그인 onLoad 직전(true)·월드 전 플러그인을 다 켠 직후(false)를 만들어 둔 형식 어댑터에게 알린다. 어댑터 하나가 던져도 나머지는 계속된다. */
    void worldsPhase(org.domi.furnace.api.Furnace server, boolean beforeLoad) {
        if (!formats.loaded()) return;
        for (PluginFormat f : formats.get()) {
            try {
                if (beforeLoad) f.beforePluginsLoad(server);
                else f.worldsReady(server);
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-worlds-failed", f.id()), t);
            }
        }
    }

    /**
     * 기본 월드 하나의 생성기·공급자를 형식 어댑터들에게 묻는다(T-219). 앞선 어댑터의 답이 있는 몫은 그대로 두고, 뒤 어댑터의 답으로 빈 몫만 채운다.
     * 어댑터 하나가 던져도 나머지는 계속된다. 어댑터를 만들지 않았으면(그 형식의 플러그인이 없다) 아무도 맡지 않은 답.
     */
    org.domi.furnace.api.worldgen.DefaultWorldGeneration defaultWorldGeneration(org.domi.furnace.api.Furnace server,
            org.domi.furnace.api.worldgen.DefaultWorldGeneration.Request request) {
        org.domi.furnace.api.worldgen.ChunkGenerationHooks hooks = null;
        org.domi.furnace.api.worldgen.BiomeProvider provider = null;
        boolean genClaimed = false, providerClaimed = false;
        if (formats.loaded()) {
            for (PluginFormat f : formats.get()) {
                org.domi.furnace.api.worldgen.DefaultWorldGeneration a;
                try {
                    a = f.defaultWorldGeneration(server, request);
                } catch (Throwable t) {
                    log.warn(Lang.t("plugin.format-worlds-failed", f.id()), t);
                    continue;
                }
                if (a == null) continue;
                if (hooks == null) hooks = a.hooks();
                if (provider == null) provider = a.biomeProvider();
                genClaimed |= a.generatorClaimed();
                providerClaimed |= a.providerClaimed();
            }
        }
        return new org.domi.furnace.api.worldgen.DefaultWorldGeneration(hooks, provider, genClaimed, providerClaimed);
    }

    /**
     * {@code /furnace compat gaps}(T-233): 이미 만들어 둔 형식 어댑터가 모은 "서버에 없는 것" 표. 어댑터를 아직 안 올렸다면 그 형식의 플러그인이
     * 없었으니 빈 목록이다(이 호출 때문에 어댑터를 올리지 않는다). 어댑터 하나가 던져도 나머지는 낸다.
     */
    List<org.domi.furnace.api.plugin.CompatGap> compatGaps() {
        if (!formats.loaded()) return List.of();
        List<org.domi.furnace.api.plugin.CompatGap> out = new ArrayList<>();
        for (PluginFormat f : formats.get()) {
            try {
                out.addAll(f.compatGaps());
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-gaps-failed", f.id()), t);
            }
        }
        return out;
    }

    /**
     * 핫 리로드가 플러그인 몇 개를 끈 직후 — 이미 만들어 둔 형식 어댑터가 그 플러그인의 남은 일을 기다린다(안 만들었다면 그 형식의 플러그인이 없었다).
     * 어댑터 하나가 던져도 나머지와 리로드는 계속된다.
     */
    void awaitPluginTasks(org.domi.furnace.api.Furnace server, java.util.Collection<org.domi.furnace.api.plugin.FurnacePlugin> plugins, long maxMillis) {
        if (!formats.loaded()) return;
        for (PluginFormat f : formats.get()) {
            try {
                f.awaitPluginTasks(server, plugins, maxMillis);
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-reload-failed", f.id()), t);
            }
        }
    }

    /** 불러오기에 실패한 플러그인을 뺀다(정리 + 클래스로더 닫기). */
    void drop(Prepared p) {
        forget(p.description().name());
        prepared.remove(p);
        PluginManagerImpl.closeQuietly(p.loader());
    }

    // ------------------------------------------------------------------ 찾기·순서

    /** 설명 파일을 읽은 후보. */
    record Candidate(Path file, PluginDescription description, PluginFormat format) {}

    /** 읽지 않고 건너뛴 jar 표시(실패로 세지 않는다) — 호환 어댑터를 만들 수 없을 때의 bukkit-plugins/ jar. */
    private static final Candidate SKIPPED = new Candidate(null, null, null);
    private boolean brokenAdapterWarned;

    private void run() {
        try {
            Files.createDirectories(dir);
            Files.createDirectories(dir.resolve(BUKKIT_FOLDER));
        } catch (IOException e) {
            log.error(Lang.t("plugin.folder-create-failed", dir), e);
            return;
        }
        if (settings.devMode()) {
            log.warn(Lang.t("plugin.dev-mode"));
            HotReload.clearShadowDir(dir);
        }
        long bukkit = countJars(dir.resolve(BUKKIT_FOLDER));
        if (bukkit > 0 && !formats.available()) {
            log.warn(Lang.t(settings.compat() ? "plugin.bukkit-skipped-missing" : "plugin.bukkit-skipped-off", BUKKIT_FOLDER, bukkit));
        }
        for (Candidate c : scanOrdered()) prepare(c);
        runFormatBootstraps();
        prefetchCompat();
    }

    /**
     * Paper 는 자기 라이브러리를 늘 갖고 있다: 플러그인이 아직 없어도 첫 시작에 호환 클래스를 만들고 라이브러리를 모두 받아 둔다(그 뒤로는 인터넷 없이 켜진다).
     * 못 받은 것이 있어도 서버는 켜지고 다음 시작에 다시 받는다. 플러그인이 있으면 {@link #prepareShared} 가 같은 일을 이미 했다.
     */
    private synchronized void prefetchCompat() {
        LibrarySettings ls = settings.libraries();
        if (compatJars == null || ls.compat() != LibrarySettings.CompatMode.ALL || ls.offline() || sharedLoader != null) return;
        try {
            compatJars.extract(cacheDir().resolve("compat"), new ShellProvisioner(PluginHost.class.getClassLoader(), Path.of(".")));
        } catch (IOException | RuntimeException e) {
            log.warn(Lang.t("plugin.prefetch-compat-failed", e.getMessage()));
        }
        List<String> missing = new ArrayList<>();
        for (ServerLibraries.Group g : serverLibraries.groups()) {
            if (g.mojang() && !ls.compatMojang()) continue;
            for (ServerLibraries.Artifact a : g.artifacts()) {
                try {
                    resolver().ensurePinned(a);
                } catch (LibraryResolver.LibraryException e) {
                    missing.add(g.id());
                    break;
                }
            }
        }
        if (!missing.isEmpty()) log.warn(Lang.t("plugin.libs-missing", missing));
    }

    private Path cacheDir() {
        LibrarySettings ls = settings.libraries();
        return ls.cache() != null ? ls.cache() : dir.resolve(LibrarySettings.DEFAULT_CACHE_DIR);
    }

    /** plugins/ 의 jar 를 모두 읽어 켜는 순서로 늘어놓는다(시작·전체 다시 읽기). 읽을 수 없는 jar·같은 이름·빠진 의존은 로그를 남기고 뺀다. */
    List<Candidate> scanOrdered() {
        Map<String, Candidate> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, Candidate> paperNames = new HashMap<>();   // Paper ModernPluginLoadingStrategy 의 providerMap(이름은 put, provides 는 putIfAbsent)
        applyUpdates();
        for (Path jar : scanJars()) {
            Candidate c;
            try {
                c = readCandidate(jar, false);
            } catch (Exception e) {
                log.error("Could not load '{}' in folder '{}'", dir.relativize(jar), dir.getFileName(), e);
                failures.add(jar.getFileName().toString());
                continue;
            }
            if (c == SKIPPED) continue;
            if (c == null) {
                failures.add(jar.getFileName().toString());
                continue;
            }
            PluginDescription d = c.description();
            Candidate prev = byName.putIfAbsent(d.name(), c);
            if (prev != null) {
                log.error("Ambiguous plugin name `{}' for files `{}' and `{}' in `{}'", d.name(), prev.file(), jar, dir.getFileName());
                failures.add(d.name());
                continue;
            }
            // Paper 는 다른 플러그인이 provides 로 먼저 잡은 이름을 진짜 이름이 덮어도 둘 다 올린다(오류 줄만 남긴다)
            Candidate replaced = paperNames.put(d.name(), c);
            if (replaced != null) {
                log.error("Ambiguous plugin name '{}' for files '{}' and '{}' in '{}'", d.name(), jar, replaced.file(), dir.getFileName());
            }
            for (String provided : d.provides()) {
                Candidate other = paperNames.putIfAbsent(provided, c);
                if (other != null) {
                    log.warn("`{}' is provided by both `{}' and `{}'", provided, d.name(), other.description().name());
                }
            }
        }
        return order(byName);
    }

    /** 어댑터가 라이브러리를 받는 길: 호환 플러그인 선언 라이브러리와 같은 규칙(plugins.compat.libraries.declared) 을 따른다. */
    private List<Path> resolveForAdapter(String plugin, List<String> coordinates, List<String> repositories) throws Exception {
        LibrarySettings ls = settings.libraries();
        if (!(ls.enabled() || ls.compatDeclared())) throw new IllegalStateException(Lang.t("plugin.libraries-disabled", plugin, coordinates.size(), coordinates, "plugins.compat.libraries.declared=false"));
        List<PluginDescription.Library> libs = new ArrayList<>();
        for (String coord : coordinates) libs.add(new PluginDescription.Library(coord, null));
        List<java.net.URI> repos = new ArrayList<>();
        for (String r : repositories) {
            try { repos.add(java.net.URI.create(r)); } catch (IllegalArgumentException e) { log.warn(Lang.t("plugin.library-repo-invalid", plugin, r)); }
        }
        List<Path> jars = resolver().resolve(plugin, libs, repos);
        log.info(Lang.t("plugin.libraries-attach", plugin, jars.size()));
        return jars;
    }

    /** 형식별 부트스트랩 단계(Paper bootstrapper) — 모든 클래스로더가 선 뒤, 플러그인을 켜기 전에 한 번. 실패한 플러그인은 뺀다. */
    private void runFormatBootstraps() {
        Map<PluginFormat, List<Prepared>> byFormat = new java.util.LinkedHashMap<>();
        for (Prepared p : prepared) if (p.format() != null) byFormat.computeIfAbsent(p.format(), k -> new ArrayList<>()).add(p);
        for (Map.Entry<PluginFormat, List<Prepared>> e : byFormat.entrySet()) {
            List<PluginFormat.BootstrapEntry> entries = new ArrayList<>();
            for (Prepared p : e.getValue()) entries.add(new PluginFormat.BootstrapEntry(p.description(), p.file(), p.logger(), p.loader()));
            Set<String> failed;
            try {
                failed = e.getKey().bootstrapPlugins(entries, dir);
            } catch (Throwable t) {
                log.error(Lang.t("plugin.format-bootstrap-failed", e.getKey().id()), t);
                continue;
            }
            for (Prepared p : e.getValue()) {
                if (failed.contains(p.description().name())) {
                    failures.add(p.description().name());
                    drop(p);
                }
            }
        }
    }

    private static long countJars(Path d) {
        try (Stream<Path> s = Files.list(d)) {
            return s.filter(p -> p.toString().endsWith(".jar")).count();
        } catch (IOException e) {
            return 0;
        }
    }

    private static List<Path> jars(Path d) {
        try (Stream<Path> s = Files.list(d)) {
            return s.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".jar")).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** 업데이트 폴더의 jar 로 같은 플러그인을 바꾼다(Paper). 폴더 이름이 비면 끈다. */
    private void applyUpdates() {
        String folder = settings.updateFolder();
        if (folder.isEmpty()) return;
        PluginUpdates.apply(scanJars(), dir.resolve(folder), jar -> {
            try {
                Candidate c = readCandidate(jar, true);
                return c == null || c == SKIPPED ? null : c.description().name();
            } catch (Exception e) {
                return null;
            }
        }, log);
    }

    /** 찾을 jar: plugins/ 의 jar, 형식 어댑터가 있으면 plugins/bukkit-plugins/ 의 jar 도(이름 순). */
    private List<Path> scanJars() {
        List<Path> out = new ArrayList<>(jars(dir));
        if (formats.available()) out.addAll(jars(dir.resolve(BUKKIT_FOLDER)));
        return out;
    }

    /** jar 하나의 후보. Furnace 설명 파일이 먼저, 없으면 형식 어댑터 순서대로. 없으면(안내 로그 후) null. */
    private Candidate readCandidate(Path jar, boolean quiet) throws IOException {
        try (JarFile jf = new JarFile(jar.toFile())) {
            for (String n : DESCRIPTOR_NAMES) {
                var entry = jf.getEntry(n);
                if (entry == null) continue;
                try (InputStream in = jf.getInputStream(entry)) {
                    ConfigFormat f = ConfigFormat.fromFileName(n).orElse(ConfigFormat.YAML);
                    ConfigSection s = f.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                    return new Candidate(jar, PluginDescription.read(s), null);
                }
            }
            for (PluginFormat format : formats.get()) {   // 처음 여기까지 온 jar(Furnace 설명 파일 없음)에서야 어댑터를 만든다
                for (String n : format.descriptorNames()) {
                    var entry = jf.getEntry(n);
                    if (entry == null) continue;
                    try (InputStream in = jf.getInputStream(entry)) {
                        String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                        return new Candidate(jar, format.readDescriptor(n, text), format);
                    } catch (RuntimeException e) {
                        if (quiet) return null;
                        throw e;
                    }
                }
            }
            if (quiet) return null;
            if (formats.get().isEmpty() && jar.getParent() != null && jar.getParent().getFileName() != null
                    && jar.getParent().getFileName().toString().equals(BUKKIT_FOLDER)
                    && (jf.getEntry("plugin.yml") != null || jf.getEntry("paper-plugin.yml") != null)) {
                // 호환 모듈 자원은 있는데 어댑터를 만들 수 없다(깨진 호환 모듈). 어댑터가 아예 없을 때와 같이 경고만 하고 실패로 세지 않는다.
                if (!brokenAdapterWarned) {
                    brokenAdapterWarned = true;
                    log.warn(Lang.t("plugin.bukkit-adapter-broken", BUKKIT_FOLDER));
                }
                return SKIPPED;
            }
            if (jf.getEntry("plugin.yml") != null || jf.getEntry("paper-plugin.yml") != null) {
                log.error("Could not load '{}' in folder '{}': {}", dir.relativize(jar), dir.getFileName(), Lang.t("plugin.load.bukkit-in-wrong-folder", BUKKIT_FOLDER));
                return null;
            }
            log.error("Could not load '{}' in folder '{}': {}", dir.relativize(jar), dir.getFileName(), Lang.t("plugin.load.no-descriptor", DESCRIPTOR_NAMES.get(0)));
            return null;
        }
    }

    /** depend·softdepend·loadbefore 로 위상 정렬(같은 단계는 이름 순). 빠진 필수 의존·순환은 그 플러그인을 뺀다. */
    private List<Candidate> order(Map<String, Candidate> byName) {
        Map<String, Candidate> ok = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        ok.putAll(byName);
        // 필수 의존이 없는 플러그인을 (연쇄적으로) 뺀다. 다른 플러그인이 provides 로 내놓는 이름도 의존을 채운다(Paper MetaDependencyTree)
        boolean changed = true;
        while (changed) {
            changed = false;
            for (var it = ok.values().iterator(); it.hasNext(); ) {
                Candidate c = it.next();
                List<String> missing = new ArrayList<>();
                for (String dep : c.description().depend()) if (resolveName(ok, dep, c) == null) missing.add(dep);
                if (!missing.isEmpty()) {
                    log.error("Could not load '{}' in folder '{}': Unknown/missing dependency plugins: {}. Please download and install these plugins to run '{}'.",
                            dir.relativize(c.file()), dir.getFileName(), missing, c.description().name());
                    it.remove();
                    failures.add(c.description().name());
                    changed = true;
                }
            }
        }
        // 앞서야 하는 것들
        Map<String, Set<String>> before = new HashMap<>();
        for (Candidate c : ok.values()) {
            String n = c.description().name().toLowerCase(Locale.ROOT);
            Set<String> req = before.computeIfAbsent(n, k -> new HashSet<>());
            for (String d : c.description().depend()) req.add(orderKey(ok, d, c));
            for (String d : c.description().softDepend()) if (resolveName(ok, d, c) != null) req.add(orderKey(ok, d, c));
            for (String lb : c.description().loadBefore()) {
                if (resolveName(ok, lb, c) != null) before.computeIfAbsent(orderKey(ok, lb, c), k -> new HashSet<>()).add(n);
            }
        }
        List<Candidate> out = new ArrayList<>();
        Set<String> done = new HashSet<>();
        Map<String, Candidate> remaining = new LinkedHashMap<>();
        for (Candidate c : ok.values()) remaining.put(c.description().name().toLowerCase(Locale.ROOT), c);
        while (!remaining.isEmpty()) {
            String pick = null;
            // 같은 이름을 provides 로 내놓는 플러그인(FAWE 의 WorldEdit)은 진짜 그 이름 플러그인이 올라간 뒤로 미룬다 —
            // 다른 플러그인이 클래스를 빌릴 때 getPlugin(이름)이 주는 쪽의 클래스를 먼저 만나게 한다(Paper 는 디렉터리 순서에 맡긴다). 미룰 수 없으면 그대로 고른다
            for (int pass = 0; pass < 2 && pick == null; pass++) {
                for (Map.Entry<String, Candidate> e : remaining.entrySet()) {
                    String n = e.getKey();
                    if (!done.containsAll(before.getOrDefault(n, Set.of()))) continue;
                    if (pass == 0 && waitsForNamed(e.getValue(), remaining)) continue;
                    pick = n;
                    break;
                }
            }
            if (pick == null) {
                for (Candidate c : remaining.values()) {
                    log.error("Could not load '{}' in folder '{}': {}", dir.relativize(c.file()), dir.getFileName(), Lang.t("plugin.load.cyclic"));
                    failures.add(c.description().name());
                }
                break;
            }
            out.add(remaining.remove(pick));
            done.add(pick);
        }
        return out;
    }

    /** 켜는 순서 키(소문자 이름)로 쓸 이름: 진짜 이름이면 그 이름, provides 로만 있으면 내놓는 플러그인의 이름. */
    private static String orderKey(Map<String, Candidate> ok, String name, Candidate self) {
        Candidate r = resolveName(ok, name, self);
        return (r != null ? r.description().name() : name).toLowerCase(Locale.ROOT);
    }

    /** 이름을 가진 플러그인(없으면 provides 로 내놓는 첫 플러그인, 자기 자신은 제외). 못 찾으면 null. */
    private static Candidate resolveName(Map<String, Candidate> ok, String name, Candidate self) {
        Candidate real = ok.get(name);
        if (real != null) return real;
        for (Candidate c : ok.values()) {
            if (c == self) continue;
            for (String p : c.description().provides()) if (p.equalsIgnoreCase(name)) return c;
        }
        return null;
    }

    /** c 가 provides 로 내놓는 이름의 진짜 주인이 아직 올라가지 않은 채 남아 있는가. */
    private static boolean waitsForNamed(Candidate c, Map<String, Candidate> remaining) {
        for (String p : c.description().provides()) {
            Candidate real = remaining.get(p.toLowerCase(Locale.ROOT));
            if (real != null && real != c) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 부트스트랩

    private Prepared prepare(Candidate c) {
        PluginDescription d = c.description();
        if (c.format() == null && !apiVersionOk(d, c.file())) {
            failures.add(d.name());
            return null;
        }
        List<String> failed = new ArrayList<>();
        for (String dep : d.depend()) if (find(dep) == null && !providedByPrepared(dep)) failed.add(dep);
        if (!failed.isEmpty()) {
            log.error("Could not load '{}' in folder '{}': {}", dir.relativize(c.file()), dir.getFileName(), Lang.t("plugin.load.dependency-failed", failed));
            failures.add(d.name());
            return null;
        }
        List<Path> libraries = resolveLibraries(c);
        if (libraries == null) {
            failures.add(d.name());
            return null;
        }
        if (c.format() != null) {
            // 형식의 loader 단계(Paper paper-plugin.yml loader): 클래스로더를 만들기 전에 더할 jar 를 받는다. 실패하면 그 플러그인은 올리지 않는다
            try {
                List<Path> more = c.format().loaderLibraries(d, c.file(), dir, this::resolveForAdapter);
                if (more != null && !more.isEmpty()) {
                    libraries = new ArrayList<>(libraries);
                    libraries.addAll(more);
                }
            } catch (Throwable t) {
                log.error("Could not load '{}' in folder '{}'", dir.relativize(c.file()), dir.getFileName(), t);
                failures.add(d.name());
                return null;
            }
        }
        PluginJarLoader loader;
        try {
            Path jar = settings.devMode() ? HotReload.shadowCopy(dir, c.file()) : c.file();
            org.domi.furnace.api.plugin.ClassTransformer transformer = c.format() != null && settings.compatNms() ? c.format().transformer(d, jar, compatOptionsFor(c), () -> spigotMappingFilesFor(c)) : null;
            ClassLoader parent = c.format() != null ? sharedLibrariesFor(c) : null;
            if (c.format() != null) c.format().sharedLibrariesReady(sharedLibraryGroups());
            PluginJarLoader.Spec spec = new PluginJarLoader.Spec(jar, settings.devMode(), libraries, transformer,
                    parent != null ? parent : PluginHost.class.getClassLoader(), c.format() != null, jarHost);
            PluginJarLoader own = c.format() != null ? c.format().classLoader(d, spec, c.file()) : null;
            loader = own != null ? own : new PluginManagerImpl.PluginClassLoader(spec, c.format() == null && !settings.exposeCompatToNative());
        } catch (IOException | RuntimeException e) {
            log.error("Could not load '{}' in folder '{}'", dir.relativize(c.file()), dir.getFileName(), e);
            failures.add(d.name());
            return null;
        }
        java.util.logging.Logger logger = PluginManagerImpl.pluginLogger(d);
        java.util.logging.Level start = settings.levelFor(d.name());
        if (start != null) logger.setLevel(start);
        LifecycleHooks.Registrar hooks = lifecycle.registrar(d.name(), logger);
        Context ctx = new Context(d, c.file(), logger, hooks, registries(d));
        PluginBootstrap boot = null;
        String cls = c.format() == null ? d.bootstrapper() : null;   // 다른 형식의 bootstrapper 는 Furnace PluginBootstrap 이 아니다
        if (cls != null && !cls.isBlank()) {
            try {
                Class<?> type = Class.forName(cls, true, loader);
                if (!PluginBootstrap.class.isAssignableFrom(type)) throw new IllegalArgumentException("the bootstrapper does not implement PluginBootstrap: " + cls);
                boot = (PluginBootstrap) type.getDeclaredConstructor().newInstance();
                logger.info("Bootstrapping " + d.fullName());
                boot.bootstrap(ctx);
            } catch (Throwable t) {
                log.error("Could not bootstrap '{}' in folder '{}'", dir.relativize(c.file()), dir.getFileName(), t);
                failures.add(d.name());
                hooks.close();
                forget(d.name());
                PluginManagerImpl.closeQuietly(loader);
                return null;
            }
        }
        hooks.close();
        Prepared out = new Prepared(d, c.file(), loader, logger, boot, ctx, c.format());
        prepared.add(out);
        return out;
    }

    /** 라이브러리 해석기(plugins.libraries.enabled=true 일 때 처음 필요한 순간에 만든다). */
    private volatile LibraryResolver libraryResolver;

    /**
     * 설명 파일의 libraries 를 받아 jar 경로를 돌려 준다(없거나 꺼져 있으면 빈 목록). 풀지 못하면 로그를 남기고 null — 그 플러그인은 불러오지 않는다.
     */
    private List<Path> resolveLibraries(Candidate c) {
        PluginDescription d = c.description();
        if (d.libraries().isEmpty()) return List.of();
        LibrarySettings ls = settings.libraries();
        // Paper·Spigot 은 plugin.yml 의 libraries 를 기본으로 받는다 — 호환 플러그인은 plugins.compat.libraries.declared(기본 켜짐)를 따른다
        boolean on = c.format() != null ? ls.enabled() || ls.compatDeclared() : ls.enabled();
        if (!on) {
            log.warn(Lang.t("plugin.libraries-disabled", d.fullName(), d.libraries().size(), d.libraries().stream().map(PluginDescription.Library::coordinate).toList(), c.format() != null ? "plugins.compat.libraries.declared=false" : "plugins.libraries.enabled=false"));
            return List.of();
        }
        try {
            List<Path> jars = resolver().resolve(d.name(), d.libraries());
            log.info(Lang.t("plugin.libraries-attach", d.fullName(), jars.size()));
            return jars;
        } catch (LibraryResolver.LibraryException e) {
            log.error("Could not load '{}' in folder '{}': {}", dir.relativize(c.file()), dir.getFileName(), Lang.t("plugin.load.libraries-failed", e.getMessage()));
            return null;
        }
    }

    private LibraryResolver resolver() {
        LibraryResolver r = libraryResolver;
        if (r == null) {
            synchronized (this) {
                r = libraryResolver;
                if (r == null) {
                    LibrarySettings ls = settings.libraries();
                    r = new LibraryResolver(ls, cacheDir(), log);
                    libraryResolver = r;
                }
            }
        }
        return r;
    }

    // ------------------------------------------------------------------ 서버 제공 라이브러리(호환 플러그인, H4 묶음 B)

    /** 호환 플러그인들의 부모 로더(처음 필요할 때 만든다). */
    private SharedLibraryLoader sharedLoader;
    /** 서버 jar 에 실린 호환 모듈 jar(없으면 null — 호환 모듈이 서버 클래스패스에 바로 있다). */
    private CompatJars compatJars;
    /** 꺼내 공유 로더 첫 항목으로 붙인 호환 jar(아직이면 null). */
    private List<Path> compatJarFiles;
    /** 호환 jar 를 꺼내거나 올리다 실패한 원인(다시 부르면 같은 것을 던진다). */
    private IllegalStateException compatFailure;
    /** 호환 계층 자신이 서명·상위 타입에 쓰는 라이브러리 묶음 — 호환 jar 를 표지로 훑어 얻는다. Bukkit 플러그인이 있으면 늘 준비한다. */
    private Set<String> compatCore = Set.of();

    /**
     * 공유 로더를 만든다(있으면 그대로). 서버 jar 에 호환 모듈이 실려 있으면 그 jar 를 꺼내 <b>첫 항목</b>으로 붙인다(N-lib-1) — 호환 계층과 라이브러리가
     * 한 로더에 있어 서로 본다(Paper 처럼). Adventure 는 제공자를 자기 로더로 찾으므로(Services0: ServiceLoader.load(type, type.getClassLoader()))
     * 호환 계층을 자식 로더에 두면 Adventure 가 호환 계층의 제공자를 못 본다.
     */
    private synchronized SharedLibraryLoader sharedLoader() {
        if (sharedLoader != null) return sharedLoader;
        if (compatFailure != null) throw compatFailure;   // 한 번 실패했으면 같은 원인으로 다시 던진다(호환 jar 없는 로더를 돌려주지 않는다)
        SharedLibraryLoader loader = new SharedLibraryLoader(PluginHost.class.getClassLoader());
        if (compatJars != null) {
            List<Path> files;
            Set<String> core = new java.util.TreeSet<>();
            try {
                LibrarySettings ls = settings.libraries();
                files = compatJars.extract(cacheDir().resolve("compat"), new ShellProvisioner(PluginHost.class.getClassLoader(), Path.of(".")));
                for (int i = 0; i < files.size(); i++) {
                    Path j = files.get(i);
                    loader.add(j);
                    // 껍데기 jar 는 훑지 않는다: 껍데기 서명이 닿는 라이브러리(yaml·log4j 등)를 모든 서버가 늘 준비하게 되고, 껍데기는 플러그인이 그 클래스를 쓸 때만 올라간다
                    if (!CompatJars.SHELLS.equals(compatJars.names().get(i))) core.addAll(serverLibraries.scan(j, Set.of()));
                }
                // 훑지 않는 껍데기 중에도 Paper 처럼 정적 로거(LogUtils)를 만드는 것이 있다. 플러그인은 이름만으로 그 클래스를 열어 보므로(dynmap 의
                // PrioritisedQueueExecutorThread) 플러그인 jar 에 표지가 없어도 있어야 한다
                if (compatJars.names().contains(CompatJars.SHELLS)) core.add("mojang-logging");
            } catch (IOException | RuntimeException e) {
                closeQuietly(loader);
                compatFailure = new IllegalStateException("could not extract the Bukkit/Paper compat module jar", e);
                throw compatFailure;
            }
            compatJarFiles = files;
            compatCore = Set.copyOf(core);
            log.info(Lang.t("plugin.compat-jars", compatJars.names(), compatCore));
        }
        sharedLoader = loader;   // 다 만든 뒤에야 필드에 넣는다
        return sharedLoader;
    }

    private static void closeQuietly(SharedLibraryLoader loader) {
        try {
            loader.close();
        } catch (IOException ignored) {
            // 닫기 실패는 원인 보고를 가리지 않는다
        }
    }

    /** 준비를 시도한 묶음(성공·실패 모두 — 실패를 플러그인마다 다시 시도해 경고를 되풀이하지 않는다). */
    private final Set<String> sharedTried = new HashSet<>();
    /** 붙인 묶음. */
    private final Set<String> sharedReady = new java.util.LinkedHashSet<>();
    private boolean sharedOffWarned;

    /** 붙인 서버 제공 라이브러리 묶음 이름(목록 순서가 아니라 붙인 순서). */
    synchronized Set<String> sharedLibraryGroups() { return Set.copyOf(sharedReady); }

    /** 공유 로더에 붙인 호환 jar(통째로 실린 jar 가 아니거나 아직이면 null) — 시험·진단용. */
    synchronized List<Path> compatJarFiles() { return compatJarFiles; }

    /** 호환 계층이 기대는 묶음 — 시험·진단용. */
    synchronized Set<String> compatCoreGroups() { return compatCore; }

    /** 공유 로더(아직 없으면 null) — 시험·진단용. */
    synchronized ClassLoader sharedLibraryLoader() { return sharedLoader; }

    /**
     * 호환 플러그인의 부모 로더. Paper 가 서버 jar 에 싣는 라이브러리 중 이 플러그인이 쓰는 묶음(needed) 또는 전부(all)를 받아 공유 로더에 붙이고 그 로더를
     * 돌려 준다. off 면 null(서버 클래스로더). 준비하지 못한 묶음은 경고만 하고 플러그인은 그대로 올린다 — 그 클래스를 쓰는 순간 NoClassDefFoundError 가 난다.
     */
    private synchronized ClassLoader sharedLibrariesFor(Candidate c) {
        LibrarySettings ls = settings.libraries();
        if (ls.compat() == LibrarySettings.CompatMode.OFF) {
            if (!sharedOffWarned) {
                sharedOffWarned = true;
                log.warn(Lang.t("plugin.compat-libs-off") + (compatCore.isEmpty() ? "" : " " + Lang.t("plugin.compat-libs-off-core", compatCore)));
            }
            return compatJars != null ? sharedLoader() : null;   // 호환 jar 는 공유 로더에 있으므로 그 로더는 늘 부모다
        }
        sharedLoader();
        java.util.Collection<String> want;
        if (ls.compat() == LibrarySettings.CompatMode.ALL) {
            want = serverLibraries.groups().stream().map(ServerLibraries.Group::id).toList();
        } else {
            try {
                Set<String> w = new java.util.TreeSet<>(serverLibraries.scan(c.file(), sharedTried));
                w.addAll(compatCore);   // 호환 계층이 서명·상위 타입에 쓰는 묶음: 반사(getMethod 하나)도 모든 서명을 풀므로 그 플러그인이 안 써도 있어야 한다
                want = w;
            } catch (IOException e) {
                log.warn(Lang.t("plugin.libraries-scan-failed", c.description().fullName(), e.getMessage()));
                return sharedLoader;
            }
        }
        return prepareShared(want, c.description().fullName());
    }

    /**
     * 형식 어댑터를 만들 공유 로더 — 호환 계층이 서명·상위 타입에 쓰는 묶음(compatCore)을 먼저 붙인다. 어댑터 클래스를 검증할 때 JVM 이 Bukkit 타입(Server 는
     * Adventure ForwardingAudience 를 잇는다)을 올리므로, 첫 플러그인을 읽기 전에 그 묶음이 있어야 한다(없으면 어댑터를 못 만들어 모든 Bukkit 플러그인이 빠진다).
     */
    private synchronized ClassLoader sharedLoaderForAdapter() {
        SharedLibraryLoader loader = sharedLoader();
        if (settings.libraries().compat() != LibrarySettings.CompatMode.OFF && !compatCore.isEmpty()) prepareShared(compatCore, Lang.t("plugin.compat-layer"));
        return loader;
    }

    /** want 묶음(의존 묶음 포함) 중 아직 시도하지 않은 것을 받아 공유 로더에 붙인다. requester 는 안내 문구에 쓰는 첫 요청자 이름. */
    /** 공유 로더에서 이미 초기화한 JDBC 드라이버 클래스 이름. */
    private final Set<String> jdbcRegistered = new java.util.HashSet<>();

    private synchronized ClassLoader prepareShared(java.util.Collection<String> want, String requester) {
        LibrarySettings ls = settings.libraries();
        List<ServerLibraries.Group> todo = new ArrayList<>();
        for (ServerLibraries.Group g : serverLibraries.closure(want)) if (!sharedTried.contains(g.id())) todo.add(g);
        if (todo.isEmpty()) return sharedLoader;
        log.info(Lang.t("plugin.server-libs-prepare", todo.stream().map(ServerLibraries.Group::id).toList(), requester, ls.compat().name().toLowerCase(Locale.ROOT)));
        List<String> unreachable = new ArrayList<>();
        for (ServerLibraries.Group g : todo) {
            sharedTried.add(g.id());
            if (g.mojang() && !ls.compatMojang()) {
                log.warn(Lang.t("plugin.server-lib-mojang-only", g.id(), g.description(), requester));
                continue;
            }
            List<Path> jars = new ArrayList<>();
            ServerLibraries.Artifact failed = null;
            String reason = null;
            boolean skipped = false;
            for (ServerLibraries.Artifact a : g.artifacts()) {
                try {
                    jars.add(resolver().ensurePinned(a));
                } catch (LibraryResolver.Unreachable e) {
                    skipped = true;
                    break;
                } catch (LibraryResolver.LibraryException e) {
                    failed = a;
                    reason = e.getMessage();
                    break;
                }
            }
            if (skipped) {
                unreachable.add(g.id());
                continue;
            }
            if (failed != null) {
                LibraryResolver r = resolver();
                log.warn(Lang.t("plugin.server-lib-failed", g.id(), g.description(), failed.coordinate(), reason, requester, r.sourceOf(failed), r.cachedPath(failed), failed.sha256()));
                continue;
            }
            for (Path j : jars) sharedLoader.add(j);
            sharedReady.add(g.id());
        }
        registerJdbcDrivers();
        List<String> missingCore = new ArrayList<>();
        for (ServerLibraries.Group g : todo) if (compatCore.contains(g.id()) && !sharedReady.contains(g.id())) missingCore.add(g.id());
        if (!missingCore.isEmpty()) {
            log.error(Lang.t("plugin.core-lib-failed", missingCore, resolver().cacheRoot()));
        }
        if (!unreachable.isEmpty()) {
            log.warn(Lang.t("plugin.libs-unreachable", unreachable, resolver().cacheRoot()));
        }
        List<String> missing = new ArrayList<>();
        for (ServerLibraries.Group g : todo) if (!sharedReady.contains(g.id()) && !(g.mojang() && !ls.compatMojang())) missing.add(g.id());
        if (!missing.isEmpty()) log.warn(Lang.t("plugin.libs-missing", missing));
        return sharedLoader;
    }

    /**
     * Paper 는 JDBC 드라이버(sqlite-jdbc·mysql-connector-j)를 서버 클래스패스에 두어 DriverManager 가 처음 쓰일 때 ServiceLoader 로 저절로 등록한다 —
     * 플러그인이 Class.forName 없이 {@code DriverManager.getConnection("jdbc:sqlite:…")} 만 불러도 된다. 공유 로더에 붙인 드라이버는 그 자동 등록에
     * 보이지 않으므로, 붙인 뒤 공유 로더의 드라이버 제공자를 한 번 만들어 등록한다(드라이버 클래스의 정적 초기화가 DriverManager 에 스스로 등록한다).
     */
    private void registerJdbcDrivers() {
        try {
            java.util.Iterator<java.util.ServiceLoader.Provider<java.sql.Driver>> it = java.util.ServiceLoader.load(java.sql.Driver.class, sharedLoader).stream().iterator();
            while (it.hasNext()) {
                java.util.ServiceLoader.Provider<java.sql.Driver> p = it.next();
                if (p.type().getClassLoader() != sharedLoader || !jdbcRegistered.add(p.type().getName())) continue;
                try {
                    Class.forName(p.type().getName(), true, sharedLoader);
                } catch (Throwable t) {
                    log.debug("JDBC driver {} could not be initialized", p.type().getName(), t);
                }
            }
        } catch (Throwable t) {
            log.debug("JDBC driver lookup on the shared library loader failed", t);
        }
    }

    // ------------------------------------------------------------------ Spigot 이름 대응표 (H7d, 사용자 결정 9)

    /** furnace.properties 키: download(기본) | files | off. */
    public static final String SPIGOT_MAPPINGS = "plugins.compat.nms.spigot-mappings";
    /** 대응표 재료 세 파일 경로(경로 구분자로 이음) — files 모드에서는 운영자가 적고, download 모드에서는 서버가 채운다. 호환 모듈 CompatFormat.SPIGOT_MAPPING_FILES 와 같은 값. */
    static final String SPIGOT_MAPPING_FILES = "plugins.compat.nms.spigot-mappings.files";
    /** download 모드에서 준비한 세 파일(경로 구분자로 이음). 실패했으면 "" — 플러그인마다 다시 받지 않는다. null 은 아직 시도 안 함. */
    private String spigotMappingFiles;

    /** Spigot 이름 대응표 받기를 시도했는가 — 시험·진단용(Spigot 이름 NMS 플러그인이 없으면 false 여야 한다). */
    synchronized boolean spigotMappingsTried() { return spigotMappingFiles != null; }

    /** 이 호환 플러그인에 넘길 plugins.compat.* 설정. 대응표 재료 경로는 여기 넣지 않는다 — 어댑터가 jar 를 훑어 필요하다고 확인하면 {@link #spigotMappingFilesFor} 로 묻는다. */
    private synchronized Map<String, String> compatOptionsFor(Candidate c) {
        Map<String, String> opts = settings.compatOptions();
        if (!opts.containsKey(SPIGOT_MAPPING_FILES)) return opts;
        Map<String, String> copy = new HashMap<>(opts);
        copy.remove(SPIGOT_MAPPING_FILES);
        return copy;
    }

    /**
     * 어댑터가 "이 jar 는 Spigot 이름 NMS 라 대응표가 필요하다"고 jar 를 훑으며 확인했을 때 부른다(필요 여부를 서버가 따로 jar 를 읽어 알아보지 않는다).
     * download 면 Mojang·Spigot 매핑을 (처음 한 번) 받아서, files 면 운영자가 적은 경로 그대로 돌려준다. off 거나 받지 못했으면 null —
     * 그 플러그인의 Spigot 이름 NMS 호출만 실패한다.
     */
    private synchronized String spigotMappingFilesFor(Candidate c) {
        Map<String, String> opts = settings.compatOptions();
        String mode = opts.getOrDefault(SPIGOT_MAPPINGS, PluginSettings.SPIGOT_MAPPINGS_DEFAULT);
        if (mode.equals("off")) return null;
        if (mode.equals("files")) {
            String v = opts.get(SPIGOT_MAPPING_FILES);
            return v == null || v.isBlank() ? null : v;
        }
        if (spigotMappingFiles == null) {
            LibrarySettings ls = settings.libraries();
            SpigotMappingFiles files = new SpigotMappingFiles(ls, ls.cache() != null ? ls.cache() : dir.resolve(LibrarySettings.DEFAULT_CACHE_DIR), log);
            try {
                spigotMappingFiles = files.ensure().joined();
            } catch (SpigotMappingFiles.Backoff e) {
                spigotMappingFiles = "";
                log.warn(Lang.t("plugin.spigot-mappings-skipped", e.getMessage(), c.description().fullName(), files.directory()));
            } catch (LibraryResolver.LibraryException e) {
                spigotMappingFiles = "";
                log.warn(Lang.t("plugin.spigot-mappings-failed", e.getMessage(), c.description().fullName(), files.directory()));
            }
        }
        return spigotMappingFiles.isEmpty() ? null : spigotMappingFiles;
    }

    /** 서버 종료 — 공유 로더를 닫는다(호환 플러그인 로더를 다 닫은 뒤). 호환 jar 가 붙어 있으면 호환 계층 클래스 자체가 그 로더에 있으므로 끝까지 둔다. */
    synchronized void closeSharedLibraries() {
        if (compatJarFiles != null) return;
        if (sharedLoader == null) return;
        try {
            sharedLoader.close();
        } catch (IOException e) {
            log.debug("Could not close the server-provided library loader", e);
        }
        sharedLoader = null;
        sharedTried.clear();   // 같은 부트스트래퍼를 다시 쓰면 새 로더에 다시 붙인다
        sharedReady.clear();
    }

    /**
     * api-version 검사. 없거나 읽을 수 없으면 경고, 서버보다 새 API(major 가 다르거나 minor 가 큼)를 요구하면 불러오지 않는다,
     * 서버가 받아 주는 가장 오래된 버전보다 낮으면 경고한다.
     */
    private boolean apiVersionOk(PluginDescription d, Path file) {
        if (d.apiVersion() == null) {
            log.warn(Lang.t("plugin.api-version-missing", d.fullName(), ApiVersion.CURRENT));
            return true;
        }
        ApiVersion v = ApiVersion.parse(d.apiVersion());
        if (v == null) {
            log.warn(Lang.t("plugin.api-version-unreadable", d.fullName(), d.apiVersion(), ApiVersion.CURRENT));
            return true;
        }
        if (!ApiVersion.serverSatisfies(v)) {
            log.error("Could not load '{}' in folder '{}': {}", dir.relativize(file), dir.getFileName(), Lang.t("plugin.load.api-too-new", v, ApiVersion.CURRENT));
            return false;
        }
        if (v.compareTo(ApiVersion.OLDEST_SUPPORTED) < 0) {
            log.warn(Lang.t("plugin.api-old", d.fullName(), v, ApiVersion.CURRENT, ApiVersion.OLDEST_SUPPORTED));
        }
        return true;
    }

    // ------------------------------------------------------------------ 핫 리로드(개발 모드)

    /** plugins/ 에서 그 이름의 플러그인 jar 를 찾는다(없으면 null). 다른 jar 의 오류는 로그하지 않는다. */
    Candidate findOnDisk(String name) {
        for (Path jar : scanJars()) {
            Candidate c;
            try {
                c = readCandidate(jar, true);
            } catch (Exception e) {
                continue;
            }
            if (c != null && c.description().name().equalsIgnoreCase(name)) return c;
        }
        return null;
    }

    /** 그 jar 파일 하나의 후보(플러그인이 아니거나 읽을 수 없으면 null). */
    Candidate findOnDiskFile(Path jar) {
        try {
            return readCandidate(jar, true);
        } catch (Exception e) {
            return null;
        }
    }

    /** jar 를 다시 읽어 부트스트랩까지 한다(실패하면 로그 후 null). 의존 플러그인은 이미 준비돼 있어야 한다. */
    Prepared reprepare(Candidate c) {
        Prepared p = prepare(c);
        if (p != null) {
            reregisterGameRegistries(p);
            reregisterGenerationHooks(p);
            reregisterStorage(p);
        }
        return p;
    }

    /** 다시 읽기 전에 빼 둔다: 레지스트리 몫·훅을 정리하고 클래스 찾기 범위에서 뺀다. 클래스로더는 닫지 않는다(호출자가 나중에). */
    void detach(Prepared p) {
        forget(p.description().name());
        prepared.remove(p);
        p.loader().detached();
    }

    Prepared find(String name) {
        for (Prepared p : prepared) if (p.description().name().equalsIgnoreCase(name)) return p;
        return null;
    }

    /** 플러그인 클래스로더가 서버에 묻는 창구. */
    private final PluginJarLoader.Host jarHost = new PluginJarLoader.Host() {
        @Override
        public Class<?> findInOthers(String name, PluginJarLoader asking) { return PluginBootstrapper.this.findInOthers(name, asking); }

        @Override
        public byte[] classFileInOthers(String internalName, PluginJarLoader asking) { return PluginBootstrapper.this.classFileInOthers(internalName, asking); }

        @Override
        public void transformFailed(Path jar, String className, RuntimeException cause, boolean first) {
            if (first) log.warn(Lang.t("plugin.class-transform-failed", jar.getFileName(), className), cause);
            else log.debug("Transforming class {} failed - using the original bytes", className, cause);
        }
    };

    /** 이미 준비된 플러그인 중 provides 로 그 이름을 내놓는 것이 있는가. */
    private boolean providedByPrepared(String name) {
        for (Prepared p : prepared) for (String x : p.description().provides()) if (x.equalsIgnoreCase(name)) return true;
        return false;
    }

    /** {@link #findInOthers} 와 같은 순서로 다른 플러그인 jar(와 그 libraries)의 클래스 파일만 읽는다 — 정의하지 않는다(변환기용). */
    byte[] classFileInOthers(String internalName, PluginJarLoader asking) {
        for (Prepared p : prepared) {
            if (p.loader() == asking) continue;
            byte[] b = p.loader().localClassFile(internalName);
            if (b != null) return b;
        }
        return null;
    }

    /** 다른 플러그인 jar 에서 클래스를 찾는다(의존 플러그인의 API 클래스를 쓰기 위해 — Bukkit 과 같다). */
    Class<?> findInOthers(String name, PluginJarLoader asking) {
        for (Prepared p : prepared) {
            if (p.loader() == asking) continue;
            Class<?> c = p.loader().findLocal(name);
            if (c != null) {
                asking.borrowedFrom(p.description().name());   // 핫 리로드 때 함께 다시 읽을 대상
                return c;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ 데이터 팩 찾기 훅

    /** 데이터 팩 찾기 훅을 돌려 플러그인이 알린 팩을 모은다(팩 저장소가 찾을 때마다 부른다). */
    public List<PackRepository.JarPack> discoverPacks() {
        List<PackRepository.JarPack> out = new ArrayList<>();
        lifecycle.fire(LifecycleEvents.DATAPACK_DISCOVERY, owner -> {
            Prepared p = find(owner);
            return new Datapacks(p.description(), p.file(), out);
        });
        return out;
    }

    /** 형식 어댑터(Paper DATAPACK_DISCOVERY)의 팩 찾기. 어댑터가 던져도 다른 팩은 그대로다. */
    private void discoverFormatPacks(org.domi.furnace.api.datapack.DatapackDiscovery discovery) {
        if (formats == null || !formats.loaded()) return;
        for (PluginFormat f : formats.get()) {
            try {
                f.discoverDatapacks(discovery);
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-datapack-discovery-failed", f.id()), t);
            }
        }
    }

    // ------------------------------------------------------------------ 게임 레지스트리 훅

    /** 만들어 둔 형식 어댑터 중 레지스트리·태그 고치기 걸이를 가진 것(없으면 null). 어댑터가 둘 이상이면 먼저 만든 것만 쓴다. */
    public org.domi.furnace.api.registry.RegistryEditor registryEditor() {
        if (formats == null || !formats.loaded()) return null;
        for (PluginFormat f : formats.get()) {
            try {
                var e = f.registryEditor();
                if (e != null) return e;
            } catch (Throwable t) {
                log.warn(Lang.t("plugin.format-registry-editor-failed", f.id()), t);
            }
        }
        return null;
    }

    /** collectGameRegistries 가 훅을 돌릴 때 플러그인이 더한 데이터 주도 항목(아직 돌지 않았으면 빈 목록). */
    public List<org.domi.furnace.server.data.DynamicRegistries.Contribution> gameRegistryEntries() { return List.copyOf(dataEntries); }

    /** 지금 남아 있는 플러그인 태그 더하기(데이터를 읽을 때마다 부른다). */
    public List<org.domi.furnace.server.data.DataPackManager.TagAddition> tagAdditions() { return dataRegistries.tagAdditions(); }

    /** 데이터 팩 매니저에 넘길 플러그인 훅 묶음. */
    public org.domi.furnace.server.data.DataPackManager.PluginHooks dataPackHooks() {
        return new org.domi.furnace.server.data.DataPackManager.PluginHooks(this::discoverPacks, this::gameRegistryEntries, this::tagAdditions, this::registryEditor,
                this::discoverFormatPacks);
    }

    private record Datapacks(PluginDescription d, Path jar, List<PackRepository.JarPack> out) implements DatapackRegistrar {

        @Override
        public String discover(String pathInJar, String id) { return discover(pathInJar, id, null); }

        @Override
        public String discover(String pathInJar, String id, Text title) {
            if (id == null || !id.matches("[a-z0-9_.-]+")) throw new IllegalArgumentException("invalid data pack id: " + id);
            String prefix = jarPrefix(pathInJar);
            String packId = "plugin/" + d.namespace() + "/" + id;
            out.add(new PackRepository.JarPack(packId, title != null ? title : Text.text(d.name() + "/" + id), jar, prefix));
            return packId;
        }
    }

    /** jar 안 폴더 경로 → "" 또는 "a/b/". '..'·빈 칸은 받지 않는다. */
    static String jarPrefix(String path) {
        if (path == null) throw new NullPointerException("pathInJar");
        String s = path.replace('\\', '/');
        while (s.startsWith("/")) s = s.substring(1);
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        if (s.isEmpty()) return "";
        for (String seg : s.split("/", -1)) {
            if (seg.isEmpty() || seg.equals(".") || seg.equals("..")) throw new IllegalArgumentException("invalid path inside the jar: " + path);
        }
        return s + "/";
    }

    // ------------------------------------------------------------------ 부트스트랩 환경

    private final class Context implements BootstrapContext {
        private final PluginDescription d;
        private final Path file;
        private final java.util.logging.Logger logger;
        private final LifecycleEventManager hooks;
        private final PluginRegistries regs;

        Context(PluginDescription d, Path file, java.util.logging.Logger logger, LifecycleEventManager hooks, PluginRegistries regs) {
            this.d = d;
            this.file = file;
            this.logger = logger;
            this.hooks = hooks;
            this.regs = regs;
        }

        public PluginDescription description() { return d; }

        public java.util.logging.Logger logger() { return logger; }

        public Path configFolder() { return dir.resolve(d.name()); }

        public Path dataFolder() {
            Path root = settings.dataRoot();
            return root == null ? configFolder() : root.resolve(d.name());
        }

        public Path file() { return file; }

        public LifecycleEventManager lifecycle() { return hooks; }

        public PluginRegistries registries() { return regs; }
    }
}
