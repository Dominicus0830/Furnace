// Bukkit·Paper 플러그인 형식(plugin.yml, paper-plugin.yml) 어댑터. 서버의 PluginBootstrapper 가 ServiceLoader 로 찾아 쓴다.
package org.domi.furnace.compat.paper;

import org.domi.furnace.compat.i18n.CompatLang;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.compat.lifecycle.PluginBootstraps;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.plugin.InvalidDescriptionException;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.domi.furnace.api.config.ConfigFormat;
import org.domi.furnace.api.config.ConfigSection;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.plugin.PluginContext;
import org.domi.furnace.api.plugin.PluginDescription;
import org.domi.furnace.api.plugin.PluginFormat;
import org.bukkit.craftbukkit.util.ApiVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CompatFormat implements PluginFormat {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");

    static { org.domi.furnace.compat.log.Log4jServerBridge.prepare(); }   // 플러그인이 log4j 를 처음 켤 때 Furnace 설정·문맥 하나를 쓰게(글자만 정한다)

    /** PaperPluginMeta.MINIMUM: paper-plugin.yml 이 적을 수 있는 가장 낮은 api-version. */
    private static final ApiVersion PAPER_PLUGIN_MINIMUM = ApiVersion.getOrCreateVersion("1.19");

    private final Map<String, PluginDescriptionFile> descriptors = new ConcurrentHashMap<>();

    @Override
    public String id() { return "bukkit"; }

    /** Paper 1.21.1 (Wait-for-Async-Tasks-during-shutdown): 끌 때 돌고 있는 비동기 작업을 최대 5초 기다리고, 남으면 "Nag author(s)" 로그. */
    @Override
    public void afterPluginsDisabled(org.domi.furnace.api.Furnace server) {
        // Bukkit 플러그인을 하나라도 만든 서버만 — 설명 파일 없는 jar 때문에 어댑터만 올라온 서버는 Compat(과 따라오는 Craft* 클래스)를 올리지 않는다
        if (createdPlugin) Compat.awaitAsyncTasksAtShutdown(server, SHUTDOWN_ASYNC_WAIT_MILLIS);
    }

    /** 개발 모드 핫 리로드: 끈 Bukkit 플러그인의 비동기 작업을 종료 때와 같은 규칙으로 기다린다(Compat 은 Bukkit 플러그인이 있을 때만 건드린다). */
    @Override
    public void awaitPluginTasks(org.domi.furnace.api.Furnace server, java.util.Collection<FurnacePlugin> plugins, long maxMillis) {
        if (createdPlugin) Compat.awaitPluginAsyncTasks(server, plugins, maxMillis);
    }

    /** {@code /furnace compat gaps}(T-233): 이 서버 shim 에 없어서 걸린 것·플러그인이 가리키는 것의 표. 덫 안에서만 모은 값이다. */
    @Override
    public java.util.List<org.domi.furnace.api.plugin.CompatGap> compatGaps() {
        return org.domi.furnace.compat.nms.NmsGaps.snapshot();
    }

    private volatile boolean createdPlugin;

    /**
     * Brigadier 묶음이 붙으면 바닐라 SharedConstants 처럼 기본 오류를 게임 번역 문구로 바꾸고 스택 추적을 끈다(NMS shim 5e-3c,
     * {@link net.minecraft.commands.BrigadierExceptions}). 묶음이 없으면 그 클래스를 건드리지 않는다.
     */
    @Override
    public void sharedLibrariesReady(java.util.Set<String> groups) {
        if (groups.contains("brigadier")) net.minecraft.commands.BrigadierExceptions.furnaceInstall();
    }

    /** 호환 계층에서 Brigadier 가 보이는가(묶음이 공유 로더에 붙었거나 시험 classpath). */
    private static boolean brigadierVisible() {
        try {
            Class.forName("com.mojang.brigadier.CommandDispatcher", false, CompatFormat.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** Bukkit {@code load: STARTUP} — Paper 는 월드를 만들기 전에 켠다(paper-plugin.yml 의 {@code load} 도 같은 값). */
    @Override
    public boolean enablesBeforeWorlds(PluginDescription description) {
        PluginDescriptionFile pdf = descriptors.get(key(description.name(), description.main()));
        return pdf != null && pdf.getLoad() == org.bukkit.plugin.PluginLoadOrder.STARTUP;
    }

    /** 플러그인 onLoad·STARTUP onEnable 동안 Bukkit 에 월드를 감춘다(Paper 는 그때 월드를 아직 만들지 않았다). */
    @Override
    public void beforePluginsLoad(org.domi.furnace.api.Furnace server) {
        org.domi.furnace.compat.log.Log4jServerBridge.ensure();   // 플러그인이 log4j-core 를 쓰면 onLoad 전에 서버 로그를 log4j 루트에 잇는다
        Compat.hideWorldsForStartup(server);
        // Paper 처럼 어떤 플러그인 클래스가 올라오기 전에 서버를 정한다. 서버는 메인 클래스를 초기화하며 올리므로(create 보다 앞),
        // 정적 초기화에서 Bukkit 을 부르는 플러그인(WorldEdit PaperLib)이 첫 Bukkit 플러그인이면 여기서 정해 둬야 한다.
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        // Paper 는 켤 때 이미 준비해 둔다. 처음 쓸 때까지 미루면 아이템을 처음 저장·비교하는 순간(끄는 중일 수도 있다) 모든 레지스트리를 그때 만든다
        java.util.Objects.requireNonNull(org.bukkit.craftbukkit.util.CraftMagicNumbers.INSTANCE);
    }

    /** STARTUP 플러그인을 다 켠 뒤, 스폰 청크 전에 Paper initWorld 순서로 월드를 드러내며 WorldInitEvent 를 보낸다. */
    @Override
    public void worldsInit(org.domi.furnace.api.Furnace server) { Compat.initWorldsAfterStartup(server); }

    /** 스폰 청크를 만든 뒤 WorldLoadEvent 를 보낸다(worldsInit 이 아직이면 먼저). */
    @Override
    public void worldsReady(org.domi.furnace.api.Furnace server) {
        try (var primary = org.domi.furnace.compat.thread.PrimaryThread.enter()) {   // Paper: 월드 Init·Load 이벤트는 주 스레드에서
            Compat.revealWorldsAfterStartup(server);
        }
    }

    /** Paper CraftServer.enablePlugins(STARTUP): 설정이 켜져 있으면(기본) 플러그인을 켜기 전에 서버 권한 파일을 읽는다. */
    @Override
    public void beforePluginsEnable(org.domi.furnace.api.Furnace server) {
        if (createdPlugin && CustomPermissions.beforePlugins()) CustomPermissions.load(org.bukkit.Bukkit.getServer());
        if (createdPlugin) PaperConfigBinding.install(server);
    }

    /**
     * Paper CraftServer.enablePlugins(POSTWORLD): 플러그인을 다 켠 뒤 Bukkit·바닐라 기본 권한(bukkit.*·minecraft.*)을 올리고, 설정이 꺼져 있으면
     * 그다음 서버 권한 파일을 읽는다. 플러그인이 먼저 올린 같은 이름은 그대로 둔다.
     */
    @Override
    public void pluginsEnabled(org.domi.furnace.api.Furnace server) {
        if (createdPlugin) Compat.commandMap().registerServerAliases();   // Paper enablePlugins(POSTWORLD): 서버 별칭(commands.yml)
        org.bukkit.util.permissions.DefaultPermissions.registerCorePermissions();
        org.bukkit.craftbukkit.util.permissions.CraftDefaultPermissions.registerCorePermissions();
        if (createdPlugin && !CustomPermissions.beforePlugins()) CustomPermissions.load(org.bukkit.Bukkit.getServer());
        if (createdPlugin) fireCommandsEvent(server, io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent.Cause.INITIAL);
    }

    /** Paper: 데이터 팩 /reload 가 새 명령 트리를 만든 뒤 일반 플러그인 주인의 LifecycleEvents.COMMANDS 를 RELOAD 로 다시 부른다. */
    @Override
    public void dataPacksReloaded(org.domi.furnace.api.Furnace server) {
        if (createdPlugin) fireCommandsEvent(server, io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent.Cause.RELOAD);
    }

    /**
     * Paper MinecraftServer: 플러그인을 다 켠 뒤(도움말 목록·ServerLoadEvent 앞) 일반 플러그인 주인의 LifecycleEvents.COMMANDS 를 cause(시작 때 INITIAL)로 부른다.
     * 처리기가 없으면 Brigadier 를 건드리지 않는다. Brigadier 묶음이 없으면(플러그인이 Brigadier 를 참조하지 않음) 건너뛰고 알린다.
     */
    private void fireCommandsEvent(org.domi.furnace.api.Furnace server, io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent.Cause cause) {
        var type = io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents.COMMANDS;
        if (!org.domi.furnace.compat.lifecycle.LifecycleRunner.hasHandlers(type)) return;
        if (!brigadierVisible()) {
            LOG.warn(CompatLang.t("compat.brigadier-missing", type.name(), org.domi.furnace.compat.lifecycle.LifecycleRunner.ownerNames(type)));
            return;
        }
        try (var ignored = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
            var commands = new org.domi.furnace.compat.command.BrigadierCommands(server);
            // Paper: 부트스트랩 주인은 데이터 읽기(ReloadableServerResources.loadResources) 때, 일반 플러그인은 켠 뒤. Furnace 는 명령을 플러그인에 묶어 올리므로
            // 플러그인이 만들어진 뒤 같은 자리에서 부트스트랩 주인 → 일반 플러그인 순으로 부른다
            if (bootstrapped) org.domi.furnace.compat.lifecycle.LifecycleRunner.callReloadableRegistrarEvent(type, commands, io.papermc.paper.plugin.bootstrap.BootstrapContext.class, cause);
            commands.setValid();   // 사건이 끝나면 등록기가 무효가 된다 — 다음 주인 몫에 다시 켠다(Paper 도 사건마다 켠다)
            org.domi.furnace.compat.lifecycle.LifecycleRunner.callReloadableRegistrarEvent(type, commands, org.bukkit.plugin.Plugin.class, cause);
        }
    }

    /** 기본 월드의 Bukkit 생성기·공급자(T-219, bukkit.yml worlds.<이름>.generator 자리). */
    @Override
    public org.domi.furnace.api.worldgen.DefaultWorldGeneration defaultWorldGeneration(org.domi.furnace.api.Furnace server,
            org.domi.furnace.api.worldgen.DefaultWorldGeneration.Request request) {
        return createdPlugin ? BukkitDefaultWorlds.resolve(request) : null;
    }

    static final long SHUTDOWN_ASYNC_WAIT_MILLIS = 5_000;

    /** paper-plugin.yml 이 있으면 그것을 먼저 읽는다(Paper 와 같다). */
    @Override
    public List<String> descriptorNames() { return List.of("paper-plugin.yml", "plugin.yml"); }

    @Override
    public PluginDescription readDescriptor(String fileName, String text) {
        // 껍데기 참조 틀이 진짜 껍데기를 가리면(로더 순서 깨짐) 손 멤버가 전부 던진다 — Bukkit 플러그인을 하나도 받지 않는다(설계 shell-refs 2.3)
        org.domi.furnace.compat.nms.NmsShellRefCheck.verify();
        Map<String, Object> map;
        try {
            map = ConfigFormat.YAML.parse(text).toMap();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(fileName + " cannot be read: " + e.getMessage(), e);
        }
        PluginBootstraps.Extras extra = null;
        Boolean openClassLoader = null;
        if (fileName.equals("paper-plugin.yml")) {
            extra = PluginBootstraps.extrasOf(map);
            openClassLoader = Boolean.parseBoolean(String.valueOf(map.get("has-open-classloader")));
            Object api = map.get("api-version");
            map = fromPaper(map);
            map.put("api-version", paperApiVersion(api));
        }
        PluginDescriptionFile pdf;
        try {
            pdf = new PluginDescriptionFile(map);
        } catch (InvalidDescriptionException e) {
            throw new IllegalArgumentException(fileName + ": " + (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()), e);
        }
        // Paper SpigotPluginProviderFactory.build: 예약 이름과 공백 든 이름은 불러올 때 거부한다(공백은 getName() 에서 '_' 로 바뀌므로 원래 이름으로 본다)
        String rawName = String.valueOf(map.get("name"));
        if (PluginDescription.RESERVED_NAMES.contains(rawName.toLowerCase(Locale.ROOT)))
            throw new IllegalArgumentException(fileName + ": Restricted name, cannot use " + rawName + " as a plugin name.");
        if (rawName.indexOf(' ') != -1)
            throw new IllegalArgumentException(fileName + ": Restricted name, cannot use 0x20 (space character) in a plugin name.");
        if (extra == null) checkApiVersion(pdf);
        // Furnace 설명으로: api-version 은 Bukkit 의 것이라 서버의 ApiVersion 검사에 넘기지 않고, bootstrapper 는 Furnace 의 PluginBootstrap 이 아니다
        ConfigSection fs = ConfigSection.fromMap(map);
        fs.setLiteral("name", pdf.getName());
        fs.remove("api-version");
        fs.remove("bootstrapper");
        PluginDescription d = PluginDescription.read(fs);
        descriptors.put(key(d.name(), d.main()), pdf);
        if (extra != null && extra.any()) bootstrapExtras.put(key(d.name(), d.main()), extra);
        if (openClassLoader != null) paperPlugins.put(key(d.name(), d.main()), openClassLoader);
        else paperPlugins.remove(key(d.name(), d.main()));
        return d;
    }

    /** Paper {@code PluginFileType#getConfig}: jar 안 설명 파일 하나를 서버가 불러올 때와 같은 규칙으로 읽는다. */
    public static PluginDescriptionFile describe(String fileName, String text) {
        CompatFormat reader = new CompatFormat();
        return reader.bukkitDescription(reader.readDescriptor(fileName, text));
    }

    /** paper-plugin.yml 플러그인 → has-open-classloader. plugin.yml 플러그인은 없다. */
    private final Map<String, Boolean> paperPlugins = new ConcurrentHashMap<>();

    /** Paper 처럼 plugin.yml 은 PluginClassLoader, paper-plugin.yml 은 PaperPluginClassLoader 로 불러온다(플러그인이 자기 로더를 ConfiguredPluginClassLoader 로 쓴다). */
    @Override
    public org.domi.furnace.api.plugin.PluginJarLoader classLoader(PluginDescription d, org.domi.furnace.api.plugin.PluginJarLoader.Spec spec, Path file) throws java.io.IOException {
        PluginDescriptionFile pdf = descriptors.get(key(d.name(), d.main()));
        Boolean open = paperPlugins.get(key(d.name(), d.main()));
        if (open != null) return new io.papermc.paper.plugin.entrypoint.classloader.PaperPluginClassLoader(spec, pdf, open);
        return new org.bukkit.plugin.java.PluginClassLoader(spec, pdf, file.resolveSibling(pdf.getName()).toFile(), file.toFile());
    }

    /** 읽어 둔 Bukkit 설명(시험용). */
    PluginDescriptionFile bukkitDescription(PluginDescription d) { return descriptors.get(key(d.name(), d.main())); }

    /** plugin.yml(CraftMagicNumbers.checkSupported): 이 서버 판보다 새 api-version 은 거절한다. 없으면 레거시 — 켤 때 경고한다. */
    static void checkApiVersion(PluginDescriptionFile pdf) {
        String v = pdf.getAPIVersion();
        if (isNewerThanServerApi(v)) throw new IllegalArgumentException("Unsupported API version " + v + " (this server accepts up to Bukkit API " + ApiVersion.CURRENT + ")");
        // furnace.properties minimum-api(기본 none): 이보다 낮거나 api-version 이 없는 플러그인은 켜지 않는다
        String min = org.domi.furnace.compat.CompatSettings.text("minimum-api", "none");
        if (ApiVersion.getOrCreateVersion(v).isOlderThan(ApiVersion.getOrCreateVersion(min))) {
            throw new IllegalArgumentException("Plugin API version " + v + " is lower than the minimum allowed version. Please update or replace it.");
        }
    }

    /**
     * paper-plugin.yml(PaperPluginMeta): api-version 은 꼭 있어야 하고 1.19 보다 낮으면 거절한다. 서버보다 새것은 Paper 도 막지 않는다
     * (checkSupported 는 plugin.yml 쪽만 부른다). 돌려주는 값은 Paper 처럼 "주.부.수" 모양이다.
     */
    private static String paperApiVersion(Object raw) {
        if (raw == null) throw new IllegalArgumentException("paper-plugin.yml: api-version is required");
        ApiVersion v = ApiVersion.getOrCreateVersion(raw.toString());
        if (v.isOlderThan(PAPER_PLUGIN_MINIMUM)) throw new IllegalArgumentException("paper-plugin.yml: " + v + " is too old for a paper plugin!");
        return v.getVersionString();
    }

    /** api-version 문자열("1.21", "1.20.6")이 이 서버의 Bukkit API 보다 새로운가. 없거나 "none" 이면 아니다. 읽을 수 없으면 IllegalArgumentException. */
    public static boolean isNewerThanServerApi(String v) { return ApiVersion.getOrCreateVersion(v).isNewerThan(ApiVersion.CURRENT); }

    /**
     * paper-plugin.yml → plugin.yml 모양. 의존은 {@code dependencies.server.<이름>.{load: BEFORE|AFTER|OMIT, required}} 로 적는다:
     * BEFORE = 그 플러그인이 먼저 켜진다(required 면 depend, 아니면 softdepend), AFTER = 이 플러그인이 먼저(loadbefore), OMIT = 순서 없음.
     * bootstrap 의존·bootstrapper·loader 는 여기서 지우고 {@link PluginBootstraps#extrasOf} 가 따로 읽어 부트스트랩 단계가 쓴다.
     */
    static Map<String, Object> fromPaper(Map<String, Object> paper) {
        Map<String, Object> out = new LinkedHashMap<>(paper);
        List<String> depend = new ArrayList<>(), soft = new ArrayList<>(), before = new ArrayList<>();
        Object deps = paper.get("dependencies");
        if (deps instanceof Map<?, ?> dm) {
            if (dm.get("server") instanceof Map<?, ?> server) {
                for (Map.Entry<?, ?> e : server.entrySet()) {
                    String name = String.valueOf(e.getKey());
                    String load = "OMIT";
                    boolean required = true;
                    if (e.getValue() instanceof Map<?, ?> cfg) {
                        if (cfg.get("load") != null) load = String.valueOf(cfg.get("load")).toUpperCase(Locale.ROOT);
                        if (cfg.get("required") != null) required = Boolean.parseBoolean(String.valueOf(cfg.get("required")));
                    }
                    if (load.equals("AFTER")) before.add(name);
                    else if (required) depend.add(name);
                    else soft.add(name);
                }
            }
        }
        out.remove("dependencies");
        out.remove("bootstrapper");
        out.remove("loader");
        out.put("depend", depend);
        out.put("softdepend", soft);
        out.put("loadbefore", before);
        return out;
    }

    /** paper-plugin.yml 의 bootstrapper·loader·부트스트랩 의존(있는 플러그인만). */
    private final Map<String, PluginBootstraps.Extras> bootstrapExtras = new java.util.concurrent.ConcurrentHashMap<>();
    private final PluginBootstraps bootstraps = new PluginBootstraps();
    /** 부트스트랩 문맥이 처리기를 건 주인이 하나라도 있는가(COMMANDS 사건을 부를지). */
    private volatile boolean bootstrapped;

    @Override
    public List<Path> loaderLibraries(PluginDescription d, Path jar, Path pluginsDir, LibraryHost host) throws Exception {
        PluginBootstraps.Extras extra = bootstrapExtras.get(key(d.name(), d.main()));
        PluginDescriptionFile pdf = descriptors.get(key(d.name(), d.main()));
        if (extra == null || pdf == null) return List.of();
        return bootstraps.loaderLibraries(pdf, extra, jar, host, pluginsDir);
    }

    @Override
    public Set<String> bootstrapPlugins(List<BootstrapEntry> entries, Path pluginsDir) {
        List<PluginBootstraps.Entry> list = new ArrayList<>();
        for (BootstrapEntry e : entries) {
            PluginBootstraps.Extras extra = bootstrapExtras.get(key(e.description().name(), e.description().main()));
            PluginDescriptionFile pdf = descriptors.get(key(e.description().name(), e.description().main()));
            if (extra != null && pdf != null) list.add(new PluginBootstraps.Entry(pdf, extra, e.jar(), e.logger(), e.loader()));
        }
        if (list.isEmpty()) return Set.of();
        bootstrapped = true;
        Set<String> failed = bootstraps.bootstrap(list, pluginsDir);
        // Paper: 부트스트래퍼가 다 돈 뒤 내장 레지스트리를 채우며 게임 이벤트 사건을 부른다
        org.domi.furnace.compat.lifecycle.PaperRegistryEditor.INSTANCE.fireGameEvents();
        return failed;
    }

    /** 레지스트리·태그 고치기 걸이(Paper 의 LifecycleEvents.TAGS·RegistryEvents): 부트스트래퍼가 처리기를 건 뒤에만 서버가 부른다. */
    @Override
    public org.domi.furnace.api.registry.RegistryEditor registryEditor() {
        return bootstrapped ? org.domi.furnace.compat.lifecycle.PaperRegistryEditor.INSTANCE : null;
    }

    @Override
    public void discoverDatapacks(org.domi.furnace.api.datapack.DatapackDiscovery discovery) {
        if (bootstrapped) org.domi.furnace.compat.lifecycle.PaperDatapackRegistrar.fire(discovery);
    }

    /** 이름이 같은 jar 가 둘일 때(부트스트랩이 하나를 버린다) 버려진 쪽 설명이 덮어쓰지 않게 main 클래스까지 키로 쓴다. */
    private static String key(String name, String main) { return name.toLowerCase(Locale.ROOT) + "|" + main; }

    /** NMS·CraftBukkit 이름 변환(H6): CraftBukkit 버전 접미사 풀기와 리플렉션 이름 다리. 서버는 plugins.compat.nms.enabled=false 면 묻지 않는다. */
    @Override
    public org.domi.furnace.api.plugin.ClassTransformer transformer(PluginDescription description, java.nio.file.Path jar) {
        return transformer(description, jar, Map.of());
    }

    /**
     * H7a: 위에 더해 jar 를 한 번 훑어 NMS 호환 보고를 남기고, shim 에 없는 심볼 호출을 그 자리의 UnsupportedNmsCall 로 바꾼다.
     * {@code plugins.compat.nms.strict=true} 이고 미지원 심볼이 있으면 던진다(플러그인을 불러오지 않는다).
     */
    @Override
    public org.domi.furnace.api.plugin.ClassTransformer transformer(PluginDescription description, java.nio.file.Path jar, Map<String, String> settings) {
        return transformer(description, jar, settings, null);
    }

    /**
     * 위와 같고, Spigot 이름 대응표 파일은 서버가 미리 주지 않는다: 이 jar 가 대응표를 필요로 한다고(Spigot 이름 jar 이고 NMS 이름을 담음) jar 를
     * 훑으면서 확인된 때만 {@code spigotMappingFiles} 로 서버에 물어 세 파일 경로(아래 {@link #SPIGOT_MAPPING_FILES} 형식)를 받는다 — 서버가 필요 여부를
     * 알아보려고 jar 를 또 읽지 않고, 필요 없는 플러그인에는 대응표를 받지도 않는다. null·빈 값이면 바꾸지 않는다.
     */
    @Override
    public org.domi.furnace.api.plugin.ClassTransformer transformer(PluginDescription description, java.nio.file.Path jar, Map<String, String> settings,
                                                                     java.util.function.Supplier<String> spigotMappingFiles) {
        // D1(2026-11-15): 리플렉션으로 찾다 없는 NMS 클래스 알림 방식(summary 기본 | each)
        org.domi.furnace.compat.nms.NmsReflect.missingClassLog(description.name(),
                org.domi.furnace.compat.nms.NmsReflect.MissingClassLog.parse(settings.get(org.domi.furnace.compat.nms.NmsReflect.MISSING_CLASS_LOG_KEY)));
        var options = new org.domi.furnace.compat.nms.NmsClassTransformer.Options(
                Boolean.parseBoolean(settings.getOrDefault("plugins.compat.nms.strict", "false")),
                "versioned".equalsIgnoreCase(settings.getOrDefault("plugins.compat.nms.version-package", "plain")),
                spigotMappings(description.name(), settings.get(SPIGOT_MAPPING_FILES)));
        return org.domi.furnace.compat.nms.NmsClassTransformer.forJar(description.name(), jar, options,
                spigotMappingFiles == null ? null : () -> spigotMappings(description.name(), spigotMappingFiles.get()));
    }

    /**
     * H7d: 서버가 이 jar 에 Spigot 이름 대응표를 쓰기로 했으면(plugins.compat.nms.spigot-mappings=download 이고 준비됨) 세 파일 경로를
     * 경로 구분자({@link java.io.File#pathSeparator})로 이어 이 키에 넣는다: Mojang server.txt, Spigot 클래스 csrg, Spigot 멤버 csrg.
     */
    public static final String SPIGOT_MAPPING_FILES = "plugins.compat.nms.spigot-mappings.files";

    private static org.domi.furnace.compat.nms.SpigotMappings spigotMappings(String plugin, String files) {
        if (files == null || files.isBlank()) return null;
        String[] p = files.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator));
        if (p.length != 3) {
            LOG.warn(CompatLang.t("compat.spigot-files-count", plugin, SPIGOT_MAPPING_FILES));
            return null;
        }
        try {
            return org.domi.furnace.compat.nms.SpigotMappings.load(java.nio.file.Path.of(p[0].strip()), java.nio.file.Path.of(p[1].strip()), java.nio.file.Path.of(p[2].strip()));
        } catch (java.io.IOException | RuntimeException e) {
            LOG.warn(CompatLang.t("compat.spigot-mappings-unreadable", plugin, e.toString()));
            return null;
        }
    }

    @Override
    public FurnacePlugin create(PluginContext context, Class<?> main) throws ReflectiveOperationException {
        if (!JavaPlugin.class.isAssignableFrom(main)) {
            throw new IllegalArgumentException("the main class does not extend org.bukkit.plugin.java.JavaPlugin: " + main.getName());
        }
        createdPlugin = true;
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        org.bukkit.craftbukkit.CraftServer.INSTANCE.furnaceBindConsole();
        PaperChat.install(org.domi.furnace.api.Furnace.server());   // Paper 채팅 단계(꾸밈·새 AsyncChatEvent)
        PluginDescription d = context.description();
        PluginDescriptionFile pdf = descriptors.get(key(d.name(), d.main()));
        if (pdf == null) pdf = new PluginDescriptionFile(d.name(), d.version(), d.main());
        BukkitPluginAdapter adapter = new BukkitPluginAdapter(pdf);
        PluginLoaders.bind(context.classLoader(), adapter);
        PluginInit.expect(new PluginInit(adapter, pdf, context.logger(), context.dataFolder().toFile(), context.file().toFile(), context.classLoader()));
        try {
            io.papermc.paper.plugin.bootstrap.PluginBootstrap boot = bootstraps.bootstrapOf(d.name());
            // 다시 읽은 플러그인: 시작 때의 부트스트래퍼는 옛 클래스로더의 것이라 옛 클래스로 플러그인을 만든다 — 쓰지 않고 메인 클래스로 만든다(가정: Paper 도 다시 읽기 때 부트스트래퍼를 다시 돌리지 않는다)
            if (boot != null && boot.getClass().getClassLoader() != context.classLoader()) boot = null;
            if (boot != null) {
                // Paper PaperServerPluginProvider.createInstance: 부트스트래퍼가 플러그인을 만든다(안 만들면 기본은 메인 클래스)
                JavaPlugin made = boot.createPlugin(bootstraps.providerContext(pdf, context.configFolder().getParent(), context.file(), context.logger()));
                if (!made.getClass().isAssignableFrom(main))
                    context.logger().info("Bootstrap of plugin " + d.name() + " provided a plugin instance of class " + made.getClass().getName() + " which does not match the plugin declared main class");
                adapter.attach(made);
            } else {
                Constructor<?> c = main.getDeclaredConstructor();
                c.setAccessible(true);
                adapter.attach((JavaPlugin) c.newInstance());
            }
        } catch (ReflectiveOperationException | RuntimeException | Error e) {
            PluginLoaders.unbind(adapter);   // 생성자가 터진 플러그인은 서버에 올라가지 않는다 — 묶임을 남기지 않는다
            throw e;
        } finally {
            PluginInit.clear();
        }
        return adapter;
    }
}
