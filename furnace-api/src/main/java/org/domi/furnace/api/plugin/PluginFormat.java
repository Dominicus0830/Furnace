// 다른 서버 소프트웨어의 플러그인 형식(예: Bukkit·Paper 의 plugin.yml)을 읽어 주는 어댑터 SPI.
// 호환 모듈(furnace-compat-paper)이 java.util.ServiceLoader 로 등록한다. 어댑터가 없으면 서버는 Furnace 설명 파일만 읽는다.
// 서버가 어댑터를 부르는 훅은 이 SPI 하나다(설정 값은 다리 Internals#compatOption) — 플러그인이 구현하거나 부를 일은 없다(docs/ops/adapter-boundary.md).
package org.domi.furnace.api.plugin;

import java.util.List;

public interface PluginFormat {

    /** 로그에 쓰는 짧은 이름(예: "bukkit"). */
    String id();

    /** 이 형식의 설명 파일 이름(우선순위 순, jar 루트). */
    List<String> descriptorNames();

    /**
     * 설명 파일을 Furnace 의 PluginDescription 으로 바꾼다(이름, 버전, 메인, 의존 순서, 명령, 권한). 읽을 수 없으면 IllegalArgumentException 을 던진다.
     * api-version 은 이 형식의 것이라서 서버의 ApiVersion 검사에 걸리면 안 된다. 그래서 어댑터가 비워(null) 돌려주고 스스로 검사한다.
     *
     * @param fileName 읽은 설명 파일 이름(descriptorNames 중 하나)
     * @param text     설명 파일 내용(UTF-8)
     */
    PluginDescription readDescriptor(String fileName, String text);

    /**
     * 메인 클래스로 Furnace 플러그인 껍데기를 만든다. 서버는 이것을 다른 플러그인처럼 init·onLoad·onEnable·onDisable 로 다룬다.
     * 메인 클래스가 이 형식의 플러그인 클래스가 아니면 IllegalArgumentException 을 던진다.
     *
     * @param context 이 플러그인의 환경(설명·로거·폴더·jar·클래스로더). 서버가 init 에 넘기는 것과 같은 객체다.
     */
    FurnacePlugin create(PluginContext context, Class<?> main) throws ReflectiveOperationException;

    /**
     * 이 플러그인 jar 의 클래스를 올릴 때 거칠 바이트 변환기다. 서버는 클래스로더를 만들 때 한 번 묻고, 그 jar 에서 읽은 클래스마다 부른다.
     * 여기서 jar 는 플러그인 jar 자체를 뜻하며, 자동으로 받은 {@code libraries} jar 는 아니다. 기본은 null(변환 없음)이다.
     * 서버 옵션 {@code plugins.compat.nms.enabled} 가 꺼져 있으면 서버는 이 메서드를 부르지 않는다(모든 형식의 변환기가 꺼진다).
     *
     * @param description {@link #readDescriptor} 가 돌려준 설명
     * @param jar         플러그인 jar(개발 모드에서는 사본)
     */
    default ClassTransformer transformer(PluginDescription description, java.nio.file.Path jar) { return null; }

    /**
     * {@link #transformer(PluginDescription, java.nio.file.Path)} 에 서버 설정을 더한 것이다. 서버는 이것을 부른다(기본 구현은 설정 없이 위 메서드를 부른다).
     * 이 메서드가 던지는 {@link RuntimeException} 은 그 플러그인을 불러오지 못한 것으로 친다(예: 엄격 모드에서 지원하지 않는 호출이 있을 때).
     *
     * @param settings 서버가 검사한 {@code plugins.compat.*} 설정(접두어 포함 키이며, 기본값과 같은 키는 빠진다. 바꿀 수 없는 보기)
     */
    default ClassTransformer transformer(PluginDescription description, java.nio.file.Path jar, java.util.Map<String, String> settings) {
        return transformer(description, jar);
    }

    /**
     * 위 메서드에 더해, 어댑터가 jar 를 훑다가 "이 jar 는 Spigot 이름 NMS 대응표가 필요하다"고 확인한 때만 서버에 대응표 파일을 묻는 길이다.
     * 서버가 필요 여부를 알려고 jar 를 따로 읽지 않게 하고(jar 를 한 번만 읽는다), 필요 없는 플러그인에는 대응표를 받지도 않게 하려는 것이다.
     * 서버는 이것을 부른다(기본 구현은 묻지 않는 위 메서드를 부른다).
     *
     * @param spigotMappingFiles 부르면 서버가 대응표 파일 세 개(Mojang server.txt, Spigot 클래스 csrg, 멤버 csrg)의 경로를 경로 구분자로 이어 돌려준다.
     *                           서버가 쓰지 않기로 했거나 준비하지 못했으면 null. 같은 플러그인에 대해 여러 번 불러도 서버는 한 번만 받는다
     */
    default ClassTransformer transformer(PluginDescription description, java.nio.file.Path jar, java.util.Map<String, String> settings,
                                         java.util.function.Supplier<String> spigotMappingFiles) {
        return transformer(description, jar, settings);
    }

    /**
     * 서버가 이 형식의 플러그인 부모 로더에 서버 제공 라이브러리 묶음(예 "brigadier")을 붙인 뒤, 그 플러그인 클래스를 올리기 전에 부른다(플러그인마다, 붙인 묶음 전부).
     * 바닐라·Paper 가 서버를 띄울 때 라이브러리에 하는 설정(예 Brigadier 기본 오류 문구)을 어댑터가 따라 하는 자리다. 기본은 아무것도 안 한다.
     *
     * @param groups 지금까지 붙인 묶음 이름(바꿀 수 없는 보기)
     */
    default void sharedLibrariesReady(java.util.Set<String> groups) {}

    /**
     * 이 플러그인을 기본 월드가 "올라오기 전"에 켜야 하는가(Bukkit {@code load: STARTUP}).
     * 서버는 이런 플러그인을 먼저 모두 켜고, 그다음 {@link #worldsReady} 를 알린 뒤 나머지를 켠다(Bukkit {@code POSTWORLD}).
     * 기본은 false. 어댑터를 아직 만들지 않았으면 불리지 않는다.
     */
    default boolean enablesBeforeWorlds(PluginDescription description) { return false; }

    /**
     * 서버 시작에서 플러그인 onLoad 를 부르기 직전에 한 번 불린다(주 스레드. 핫 리로드에서는 불리지 않는다).
     * 이 형식에 월드를 감추는 자리다. Paper 는 플러그인 onLoad 와 {@code load: STARTUP} 의 onEnable 을 월드를 만들기 전에 부르기 때문이다.
     * 짝인 {@link #worldsReady} 가 언제나 뒤따른다.
     */
    default void beforePluginsLoad(org.domi.furnace.api.Furnace server) {}

    /**
     * 서버 시작에서 {@link #enablesBeforeWorlds} 가 참인 플러그인을 다 켜고 기본 월드 생성기를 고른 뒤, 처음 스폰을 찾고 스폰 청크를 만들기 전에
     * 한 번 불린다(전역 스레드). 어댑터가 감춘 월드를 드러내며 자기 형식의 "월드를 만들었다" 이벤트를 보내는 자리다 — Paper initWorld 는
     * WorldInitEvent 를 setInitialSpawn·prepareLevels 앞에서 보낸다(처리기가 생성기를 바꾸면 스폰 청크부터 그 생성기로 만든다).
     * 서버가 이 자리를 부르지 않는 길(핫 리로드 없음·시험 서버)에서는 {@link #worldsReady} 가 맡는다.
     */
    default void worldsInit(org.domi.furnace.api.Furnace server) {}

    /**
     * 서버 시작에서 {@link #enablesBeforeWorlds} 가 참인 플러그인을 다 켠 직후, 나머지 플러그인을 켜기 전에 한 번 불린다(그런 플러그인이 없으면 플러그인 켜기 맨 앞).
     * 어댑터가 감춘 월드를 드러내며 자기 형식의 "월드가 올라왔다" 이벤트를 보내는 자리다.
     * Paper 는 STARTUP 플러그인을 켠 뒤 기본 월드를 만들며 WorldInitEvent 와 WorldLoadEvent 를 보낸다.
     */
    default void worldsReady(org.domi.furnace.api.Furnace server) {}

    /**
     * 서버 시작에서 플러그인을 하나라도 켜기 직전(월드 전 플러그인보다 앞) 한 번 불린다(핫 리로드에서는 불리지 않는다). 어댑터가 자기 형식의
     * "플러그인보다 먼저 올리는 것"을 올리는 자리다 — Paper 는 STARTUP 플러그인을 켜기 전에 서버 권한 파일을 읽는다(설정이 켜져 있으면).
     * 어댑터를 아직 만들지 않았으면 불리지 않는다.
     */
    default void beforePluginsEnable(org.domi.furnace.api.Furnace server) {}

    /**
     * 서버 시작에서 모든 플러그인을 다 켠 직후 한 번 불린다(핫 리로드에서는 불리지 않는다). 어댑터가 자기 형식의 기본 권한 같은
     * "플러그인을 다 켠 뒤 올리는 것"을 올리는 자리다 — Paper 는 POSTWORLD 플러그인을 다 켠 뒤 기본 권한을 올린다.
     * 어댑터를 아직 만들지 않았으면 불리지 않는다.
     */
    default void pluginsEnabled(org.domi.furnace.api.Furnace server) {}

    /**
     * 데이터 팩 /reload 가 끝나 새 데이터가 들어온 뒤, 전역 스레드에서 불린다. 어댑터가 다시 불러 줘야 하는 것(Paper 의 LifecycleEvents.COMMANDS RELOAD)을 올리는 자리다.
     * 서버 시작 때는 불리지 않는다.
     */
    default void dataPacksReloaded(org.domi.furnace.api.Furnace server) {}

    /**
     * 기본 월드 하나의 생성기·바이옴 공급자를 고른다(T-219 — Bukkit {@code bukkit.yml} {@code worlds.<이름>.generator}·{@code biome-provider}).
     * 서버 시작에서 {@link #enablesBeforeWorlds} 가 참인 플러그인을 다 켠 뒤, {@link #worldsReady} 전에, 설정이 있는 기본 월드마다 전역 스레드에서
     * 한 번 불린다. 요청에 적힌 플러그인이 이 형식의 것이면 그 몫을 맡아(claimed) 답하고, 실패 이유(플러그인이 아직 꺼져 있다 등)는 이 형식이 알린다.
     * 이 형식의 플러그인이 아니면 null. 어댑터를 아직 만들지 않았으면 불리지 않는다.
     */
    default org.domi.furnace.api.worldgen.DefaultWorldGeneration defaultWorldGeneration(org.domi.furnace.api.Furnace server,
            org.domi.furnace.api.worldgen.DefaultWorldGeneration.Request request) {
        return null;
    }

    /**
     * 서버 종료 중 모든 플러그인의 onDisable 이 끝난 직후에 한 번 불린다(리로드나 플러그인 하나 끄기에서는 불리지 않는다).
     * 어댑터가 자기 형식의 플러그인이 남긴 일(예: Bukkit 비동기 작업)을 마무리할 시간을 주는 자리다. 오래 붙잡지 말 것(종료가 그만큼 늦어진다).
     * 어댑터를 아직 만들지 않았으면(그 형식의 플러그인이 없었으면) 불리지 않는다.
     */
    default void afterPluginsDisabled(org.domi.furnace.api.Furnace server) {}

    /**
     * 개발 모드 핫 리로드에서 플러그인 몇 개를 끈 직후, 다시 읽기 전에 불린다.
     * 어댑터가 그 플러그인들이 남긴 일(예: Bukkit 비동기 작업)이 끝나기를 최대 {@code maxMillis} 동안 기다리는 자리다.
     * 서버 종료의 {@link #afterPluginsDisabled} 와 같은 규칙을 리로드에도 적용하는 것이다.
     * 전역 스레드에서 불리므로 오래 붙잡지 말 것. 어댑터를 아직 만들지 않았으면 불리지 않는다.
     *
     * @param plugins 방금 끈(그리고 곧 다시 읽을) 플러그인
     */
    default void awaitPluginTasks(org.domi.furnace.api.Furnace server, java.util.Collection<FurnacePlugin> plugins, long maxMillis) {}

    /**
     * 이 형식의 플러그인이 지금까지 밟은 "서버에 없는 것" 표다(T-233). 서버는 운영자가 {@code /furnace compat gaps} 를 부를 때만 묻는다.
     * 계측은 없는 심볼 자리의 덫 안에서만 일어나므로 정상 호출 비용은 0이다. 기본은 빈 목록.
     * 어느 스레드에서 불러도 안전하다(동시 표의 복사본을 돌려준다). 비용은 표 크기(최대 5만 줄)에 비례하는 복사·정렬이다.
     */
    default java.util.List<CompatGap> compatGaps() { return java.util.List.of(); }

    /** 서버가 어댑터에 건네는 라이브러리 받기 길(서버의 Maven Central 해석기·캐시를 그대로 쓴다). */
    interface LibraryHost {
        /**
         * Maven 좌표(group:artifact:version[:classifier])를 풀어(전이 의존 포함) jar 경로를 돌려 준다.
         *
         * @throws Exception 풀지 못했다(그 플러그인은 불러오지 않는다)
         */
        default java.util.List<java.nio.file.Path> resolve(String plugin, java.util.List<String> coordinates) throws Exception {
            return resolve(plugin, coordinates, java.util.List.of());
        }

        /** 위와 같고, Maven Central 에서 못 찾으면 어댑터가 더한 저장소(http·https 주소)를 차례로 시도한다. */
        java.util.List<java.nio.file.Path> resolve(String plugin, java.util.List<String> coordinates, java.util.List<String> extraRepositories) throws Exception;
    }

    /**
     * 클래스로더를 만들기 직전에 부른다. 어댑터가 자기 형식의 "클래스패스 더하기"(Paper paper-plugin.yml 의 {@code loader})를 돌려 더할 jar 를 돌려 주는 자리다.
     * 던지면 그 플러그인은 불러오지 않는다. 기본은 더할 것 없음.
     *
     * @param jar 플러그인 jar(개발 모드에서는 사본이 아닌 원본)
     * @param pluginsDir 플러그인 폴더
     */
    default java.util.List<java.nio.file.Path> loaderLibraries(PluginDescription description, java.nio.file.Path jar, java.nio.file.Path pluginsDir, LibraryHost host) throws Exception {
        return java.util.List.of();
    }

    /** {@link #bootstrapPlugins} 에 넘기는 플러그인 하나(클래스로더는 이미 만들어졌다). */
    record BootstrapEntry(PluginDescription description, java.nio.file.Path jar, java.util.logging.Logger logger, ClassLoader loader) {}

    /**
     * 모든 플러그인의 클래스로더를 만든 뒤, 플러그인을 하나라도 켜기 전에(월드보다 앞) 한 번 부른다. 어댑터가 자기 형식의 부트스트랩 단계
     * (Paper 의 {@code bootstrapper}: 그 순서·스레드 규칙은 어댑터가 정한다)를 도는 자리다. 주 스레드에서 불린다.
     *
     * @param entries 이 형식의 플러그인(서버가 읽은 순서)
     * @param pluginsDir 플러그인 폴더
     * @return 부트스트랩이 실패해 불러오지 않을 플러그인 이름들(없으면 빈 집합)
     */
    default java.util.Set<String> bootstrapPlugins(java.util.List<BootstrapEntry> entries, java.nio.file.Path pluginsDir) { return java.util.Set.of(); }

    /**
     * 레지스트리·태그를 읽는 동안 끼어들 걸이(Paper 의 LifecycleEvents.TAGS·RegistryEvents 자리). 없으면 null(기본). 서버는 데이터를 읽을 때마다
     * 이 값을 다시 묻고, 부트스트랩이 끝난 뒤에만 부른다.
     */
    default org.domi.furnace.api.registry.RegistryEditor registryEditor() { return null; }

    /** 팩 저장소가 팩을 찾을 때마다(시작·/reload·/datapack) 부른다 — Paper 의 LifecycleEvents.DATAPACK_DISCOVERY 자리. 부트스트랩이 끝난 뒤에만. */
    default void discoverDatapacks(org.domi.furnace.api.datapack.DatapackDiscovery discovery) {}

    /**
     * 이 형식 플러그인의 클래스로더. 그 형식의 플러그인이 자기 로더를 정해진 타입으로 보는 경우(Paper 의 {@code ConfiguredPluginClassLoader})에
     * 어댑터가 {@link PluginJarLoader} 를 상속해 준다. null(기본)이면 서버가 기본 로더를 만든다.
     *
     * @param spec 서버가 정한 것(그대로 {@link PluginJarLoader} 생성자에 넘긴다)
     * @param file 플러그인 jar(개발 모드에서는 사본이 아닌 원본)
     */
    default PluginJarLoader classLoader(PluginDescription description, PluginJarLoader.Spec spec, java.nio.file.Path file) throws java.io.IOException { return null; }
}
